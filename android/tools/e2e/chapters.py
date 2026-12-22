#!/usr/bin/env python3
"""Every chapter screen on a real phone, tapped through: no person needed.

  python3 android/tools/e2e/chapters.py [--serial S] [--apk app-debug.apk] [--lang hi|en] [--packs class6_science,...] [--no-chat]
                                        [--only class6_science:4,...] [--class 10] [--quiet] [--out docs/CHAPTERS_AUTO.md]

For each chapter of each pack (debug build, `--es kid chapter:<pack>:<no>`):
  open      the screen shows "अध्याय N" and its five parts: सीखो, अभ्यास, टेस्ट पेपर, इस पर पूछो, मेरी प्रगति
  learn     the lesson opens on its first step (or the guess), and "पढ़कर सुनाओ" makes a voice speak (the app's log)
  practice  the set opens, with how many questions
  paper     the test paper opens
  progress  the subject's progress opens
  scene     every "चलाओ" scene opens and moves (two screenshots a second apart differ)
  chat      "इस पर पूछो" asks its first suggested question; the answer comes, from the book, with this chapter as the source
and the app must not crash or stop answering (the log). --quiet plays nothing (people asleep, 22 Dec 2026): no read aloud, no scenes,
and the child's "read aloud" and "sounds" are off for the run. --class 10 sets the child's class for the run (a class 10 chapter
waits for ever with a class 6 profile). The child's progress, settings and chats are saved before and put
back after (run-as, debug build), so the run leaves no trace. Exit 0: ran (the table says what passed), 2: not run.
"""
import argparse, hashlib, html, io, json, re, shlex, subprocess, sys, tempfile, time
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from run import PKG, free_to_use, not_run  # noqa: E402

CHILD = ["shared_prefs", "databases", "files/chats", "no_backup/events", "no_backup/books"]
WORDS = {
    "hi": dict(ch="अध्याय {n}", learn="यह अध्याय सीखो", practice="अंकों वाले सवाल", paper="कागज़ पर हल करो", progress="सितारे और अंक",
               chat="सिर्फ़ यह अध्याय", step="कदम ", guess="पहले अंदाज़ा लगाओ", skip="छोड़ो, पाठ शुरू करो", back="पीछे", read="पढ़कर सुनाओ", check="मेरे उत्तर जाँचो", paper_ok="ये सवाल हल करो",
               progress_ok="प्रगति", play="चलाओ:", scene_ok="इस अध्याय पर पूछो", chat_ok="से कोई भी सवाल", ideas="ये पूछकर देखो",
               source="स्रोत", unsure="पक्का नहीं", book="किताब से",
               kinds=("एक सही उत्तर चुनो", "खाली जगह भरो", "छोटा उत्तर")),
    "en": dict(ch="Chapter {n}", learn="Learn this chapter", practice="Questions with marks", paper="Solve on paper", progress="Stars and scores",
               chat="Only this chapter", step="Step ", guess="Guess first", skip="Skip, start the lesson", back="Back", read="Read it to me", check="Check my answers", paper_ok="Solve these",
               progress_ok="rogress", play="Play:", scene_ok="Ask about this chapter", chat_ok="any question", ideas="Try asking",
               source="Source", unsure="Not sure", book="From the book",
               kinds=("Pick one answer", "Fill in", "Short answer")),
}


class Phone:
    def __init__(self, serial):
        self.s = serial

    def adb(self, *a, binary=False):
        r = subprocess.run(["adb", "-s", self.s, *a], capture_output=True, text=not binary)
        return r.stdout

    def nodes(self):
        self.adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
        out = []
        for n in re.findall(r"<node [^>]*>", self.adb("shell", "cat", "/sdcard/ui.xml")):
            t = re.search(r' text="([^"]*)"', n); d = re.search(r'content-desc="([^"]*)"', n)
            b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
            out.append((html.unescape(t[1] if t else ""), html.unescape(d[1] if d else ""), tuple(map(int, b.groups()))))
        return out

    @staticmethod
    def text(ns):
        return " | ".join(t or d for t, d, _ in ns if (t or d))

    def tap(self, label, ns):
        """Taps the first node showing [label] on this screen; never scrolls, never taps blind."""
        for t, d, b in ns:
            if label in t or (not t and label in d):
                self.adb("shell", "input", "tap", str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2))
                return True
        return False

    def wait(self, pred, secs=12):
        t0 = time.time()
        while time.time() - t0 < secs:
            ns = self.nodes()
            if pred(self.text(ns)):
                return ns
            time.sleep(1)
        return None

    def ours(self):
        top = [l for l in self.adb("shell", "dumpsys", "activity", "activities").splitlines() if "topResumedActivity" in l]
        return bool(top) and f"{PKG}/" in top[0]

    def shot(self):
        return self.adb("exec-out", "screencap", "-p", binary=True)

    def log(self, *tags):
        return self.adb("logcat", "-d", *tags)


def moving(phone, frames=4, gap=2.0):
    """Screenshots [gap] s apart: any two in a row differ in the middle of the screen. A scene holds a still picture while
    its sentence is said (the fold scene's half butterfly), so two frames a second apart can both fall in one still."""
    shots = []
    for i in range(frames):
        if i:
            time.sleep(gap)
        shots.append(phone.shot())
    if not all(shots):
        return False
    try:
        from PIL import Image, ImageChops
        ims = [Image.open(io.BytesIO(x)).convert("L") for x in shots]
        w, h = ims[0].size
        box = (0, h // 5, w, h * 4 // 5)
        return any(sum(1 for p in ImageChops.difference(a.crop(box), b.crop(box)).getdata() if p > 24) > 400 for a, b in zip(ims, ims[1:]))
    except ImportError:
        return len({hashlib.sha1(x).digest() for x in shots}) > 1


def chapters_of(packs_dir, only):
    """(pack id, chapter no, title) of every chapter with passages, from the pack files."""
    import zipfile
    out = []
    for f in sorted(Path(packs_dir).glob("class*_*.pack")):
        pid = re.sub(r"_v\d+$", "", f.stem)
        if only and pid not in only:
            continue
        z = zipfile.ZipFile(f)
        ch = [n for n in z.namelist() if n.endswith("chunks.jsonl")][0]
        seen = {}
        for line in z.read(ch).decode().splitlines():
            if line.strip():
                o = json.loads(line)
                seen.setdefault(o.get("chapter_no", 0), {})[o.get("lang", "hi")] = o.get("chapter", "")
        out += [(pid, no, seen[no]) for no in sorted(seen) if no > 0]
    return out


def check_chapter(phone, pid, no, titles, lang, chat, quiet=False):
    w = WORDS[lang]
    r = {"pack": pid, "no": no, "title": titles.get(lang) or next(iter(titles.values()), "")}

    def open_ch():
        phone.adb("shell", "am", "start", "-S", "-W", "-n", f"{PKG}/.MainActivity", "--es", "lang", lang, "--es", "kid", f"chapter:{pid}:{no}")
        return phone.wait(lambda t: w["ch"].format(n=no) in t and w["learn"] in t, 15)

    def part(name, label, ok, secs=10):
        ns = open_ch()
        if not ns:
            r[name] = "chapter did not open"; return None
        if not phone.tap(label, ns):
            r[name] = f"no \"{label}\""; return None
        got = phone.wait(lambda t: ok(t), secs)
        r[name] = "ok" if got else "did not open: " + phone.text(phone.nodes())[:120]
        return got

    phone.adb("logcat", "-c")
    ns = open_ch()
    if not ns:
        r["open"] = "did not open: " + phone.text(phone.nodes())[:120]
        return r
    t = phone.text(ns)
    missing = [k for k in ("learn", "practice", "paper", "progress", "chat") if w[k] not in t]
    r["open"] = "ok" if not missing else "missing " + ", ".join(missing)
    scenes = [x for x in t.split(" | ") if x.startswith(w["play"])]

    # learn: the guess (skipped) or a step, then read aloud
    got = part("learn", w["learn"], lambda t: w["step"] in t or w["guess"] in t)
    if got and w["guess"] in phone.text(got) and w["step"] not in phone.text(got):
        r["guess"] = "shown"
        tapped = phone.tap(w["skip"], got)
        if not tapped:   # a long question and its four options push the skip below the screen (class 10): scroll as a child would
            for _ in range(3):
                phone.adb("shell", "input", "swipe", "360", "1200", "360", "400", "400")
                time.sleep(1)
                if phone.tap(w["skip"], phone.nodes()):
                    tapped = True
                    break
        got = tapped and phone.wait(lambda t: w["step"] in t, 8)
        if not got:
            r["learn"] = "the guess did not let the lesson start"
    if got:
        m = re.search(r"(?:कदम|Step) \d+ / (\d+)", phone.text(got))
        r["steps"] = int(m[1]) if m else 0
        ns2 = phone.nodes()
        phone.adb("logcat", "-c")
        if quiet:
            r["read"] = "skipped (quiet)"
        elif phone.tap(w["read"], ns2):
            time.sleep(4)
            said = re.search(r"phone voice \S+|sentence (?:made|kept)", phone.log("-s", "AnuVoice"))
            r["read"] = "ok" if said else "no voice in the log"
        else:
            r["read"] = "no read button (the guess comes first)" if w["guess"] in phone.text(ns2) else f"no \"{w['read']}\""
    # practice
    # the set opens: its check button, or (a long first question pushes the button below the screen, class 10) a question card
    got = part("practice", w["practice"], lambda t: w["check"] in t or any(k in t for k in w["kinds"]), 25)   # class 10 sets, or another class's book read first: 10 s was short (23 Dec)
    if got:
        m = re.search(r"(\d+) (?:में से|of) 0", phone.text(got))
        r["questions"] = int(m[1]) if m else 0
    part("paper", w["paper"], lambda t: w["paper_ok"] in t)
    part("progress", w["progress"], lambda t: w["progress_ok"] in t)
    # scenes: each opens and moves
    r["scenes"] = []
    for sc in ([] if quiet else scenes):
        ns = open_ch()
        if not ns or not phone.tap(sc, ns):
            r["scenes"].append((sc, "not tapped")); continue
        if not phone.wait(lambda t: w["scene_ok"] in t, 10):
            r["scenes"].append((sc, "did not open")); continue
        time.sleep(1.5)
        r["scenes"].append((sc, "ok" if moving(phone) else "still"))
    # chat: the first suggested question, answered from this chapter
    if chat:
        got = part("chat", w["chat"], lambda t: w["chat_ok"] in t)
        if got:
            ideas = phone.text(got).split(" | ")
            q = next((x for x in ideas[ideas.index(w["ideas"]) + 1:] if len(x) > 6), None) if w["ideas"] in ideas else None
            if not q or not phone.tap(q, got):
                r["chat"] = "no suggested question"
            else:
                r["asked"] = q
                done = phone.wait(lambda t: w["source"] in t or w["unsure"] in t, 90)
                if not done:
                    r["chat"] = "no answer in 90 s"
                else:
                    t = phone.text(done)
                    src = t.split(w["source"] + " | ", 1)[1].split(" | ")[0] if w["source"] + " | " in t else ""
                    if w["book"] in t and not any(v and v in src for v in titles.values()):
                        # a long answer leaves the source's title below the screen (English 6, 22 Dec): scroll the chat up a little, read again,
                        # and take what lies between "स्रोत" and the top bar ("पीछे", which the top bar starts with)
                        phone.adb("shell", "input", "swipe", "360", "1000", "360", "600", "400")
                        time.sleep(1.5); t = phone.text(phone.nodes())
                        after = t.split(w["source"] + " | ", 1)[1].split(" | ") if w["source"] + " | " in t else []
                        between = " | ".join(after[:after.index(w["back"])] if w["back"] in after else after)
                        src = between or src
                    r["source"] = src
                    r["chat"] = ("ok" if any(v and v in src for v in titles.values()) else
                                 "the model's guess" if w["unsure"] in t else f"source is not this chapter: {src[:60]}")
                    if r["chat"] != "ok":
                        r["screen"] = t   # in --json only: what the chat showed
    log = phone.log()
    if re.search(rf"FATAL EXCEPTION[\s\S]{{0,400}}{re.escape(PKG)}|ANR in {re.escape(PKG)}", log):
        r["crash"] = "crash or ANR in the log"
    return r


def save_child(phone, to):
    phone.adb("shell", "am", "force-stop", PKG)
    data = phone.adb("exec-out", "run-as", PKG, "tar", "-cf", "-", *CHILD, binary=True)
    if len(data) < 10240:
        sys.exit("could not save the child's data (debug build needed): not run")
    to.write_bytes(data)


def set_child(phone, **kv):
    """Sets string prefs of the child's profile (kid.xml) for this run; restore_child puts the saved ones back."""
    phone.adb("shell", "am", "force-stop", PKG)
    for k, v in kv.items():
        # one quoted command: adb shell joins its arguments, and the phone's shell read "<string" as a redirect (22 Dec 2026)
        expr = f's|<string name="{k}">[^<]*</string>|<string name="{k}">{v}</string>|'
        phone.adb("shell", f"run-as {PKG} sed -i {shlex.quote(expr)} shared_prefs/kid.xml")
    got = phone.adb("shell", f"run-as {PKG} cat shared_prefs/kid.xml")
    return all(f'<string name="{k}">{v}</string>' in got for k, v in kv.items())


def restore_child(phone, frm):
    phone.adb("shell", "am", "force-stop", PKG)
    phone.adb("shell", "run-as", PKG, "rm", "-rf", *CHILD)
    subprocess.run(["adb", "-s", phone.s, "shell", "run-as", PKG, "tar", "-xf", "-"], input=frm.read_bytes(), capture_output=True)
    back = phone.adb("exec-out", "run-as", PKG, "tar", "-cf", "-", "shared_prefs", binary=True)
    return len(back) > 1024


def report(rows, about):
    ok = lambda v: v == "ok"
    parts = ["open", "learn", "read", "practice", "paper", "progress", "chat"]
    if all(r.get("read") == "skipped (quiet)" for r in rows):
        parts.remove("read")
    out = ["# Chapter screens checked by script", "", "Written by `android/tools/e2e/chapters.py`; do not edit. " + about, "",
           "| Part | Right |", "|---|---|"]
    for p in parts:
        have = [r for r in rows if p in r]
        if have:
            out.append(f"| {p} | {sum(ok(r[p]) for r in have)} of {len(have)} |")
    sc = [s for r in rows for s in r.get("scenes", [])]
    if sc:
        out.append(f"| scenes that open and move | {sum(v == 'ok' for _, v in sc)} of {len(sc)} |")
    out.append(f"| no crash | {sum('crash' not in r for r in rows)} of {len(rows)} |")
    out += ["", "## Every chapter", "", "| Chapter | Title | Steps | Questions | Scenes | Asked | Source | Not right |", "|---|---|---|---|---|---|---|---|"]
    cell = lambda t, n=50: re.sub(r"\s+", " ", str(t)).replace("|", "/")[:n]
    for r in rows:
        bad = [f"{p}: {r[p]}" for p in parts if p in r and not ok(r[p])] + [f"scene {cell(s, 30)}: {v}" for s, v in r.get("scenes", []) if v != "ok"]
        if "crash" in r:
            bad.append(r["crash"])
        out.append(f"| {r['pack']} {r['no']} | {cell(r['title'], 40)} | {r.get('steps', '')} | {r.get('questions', '')} | {len(r.get('scenes', []))} | "
                   f"{cell(r.get('asked', ''), 40)} | {cell(r.get('source', ''), 40)} | {cell('; '.join(bad), 160)} |")
    return "\n".join(out) + "\n"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--serial"), ap.add_argument("--apk"), ap.add_argument("--out"), ap.add_argument("--json"), ap.add_argument("--packs"), ap.add_argument("--only")
    ap.add_argument("--lang", default="hi", choices=["hi", "en"]), ap.add_argument("--no-chat", action="store_true")
    ap.add_argument("--quiet", action="store_true"), ap.add_argument("--class", dest="cls")
    a = ap.parse_args()
    phones = [l.split()[0] for l in subprocess.run(["adb", "devices"], capture_output=True, text=True).stdout.splitlines()[1:]
              if l.strip().endswith("device") and not l.startswith("emulator")]
    serial = a.serial or (phones[0] if phones else not_run("no phone connected"))
    if not free_to_use(serial):
        not_run("the phone is locked or shows another app: not touched. Unlock it and open AnuLM")
    phone = Phone(serial)
    if a.apk:
        print(phone.adb("install", "-r", "-d", a.apk).strip().splitlines()[-1])
    chs = chapters_of(HERE.parent.parent / "app/src/main/assets/packs", set(a.packs.split(",")) if a.packs else None)
    if a.only:
        chs = [c for c in chs if f"{c[0]}:{c[1]}" in a.only.split(",")]
    rows = []
    # kept until it is put back: a run that stops half-way leaves it here
    saved = Path(tempfile.mkdtemp(prefix="anulm-child-")) / "child.tar"
    save_child(phone, saved)
    prefs = (dict(read_aloud="false", sounds="false") if a.quiet else {}) | ({"class": a.cls} if a.cls else {})
    if prefs and not set_child(phone, **prefs):
        restore_child(phone, saved)
        not_run("could not set " + ", ".join(prefs) + " for the run (--quiet would not be quiet): the child's data put back")
    if True:
        try:
            for i, (pid, no, titles) in enumerate(chs, 1):
                if not phone.ours() and not free_to_use(serial):
                    print("the phone was taken for something else: stopped"); break
                r = check_chapter(phone, pid, no, titles, a.lang, not a.no_chat, a.quiet)
                rows.append(r)
                print(f"{i}/{len(chs)} {pid} {no}: " + ", ".join(f"{k}={v}" for k, v in r.items() if k not in ("pack", "no", "title")), flush=True)
        finally:
            if restore_child(phone, saved):
                print("child's data put back"); saved.unlink(); saved.parent.rmdir()
            else:
                print("COULD NOT PUT THE CHILD'S DATA BACK; it is in " + str(saved))
            phone.adb("shell", "am", "force-stop", PKG)
    model = phone.adb("shell", "getprop", "ro.product.model").strip()
    commit = subprocess.run(["git", "-C", str(HERE), "rev-parse", "--short", "HEAD"], capture_output=True, text=True).stdout.strip()
    text = report(rows, f"{time.strftime('%d %b %Y %H:%M')}, {model}, commit {commit}, screens in {a.lang}.")
    if a.out:
        Path(a.out).write_text(text, encoding="utf-8")
    if a.json:
        Path(a.json).write_text(json.dumps(rows, ensure_ascii=False, indent=1), encoding="utf-8")
    print(text)
    return 0


if __name__ == "__main__":
    sys.exit(main())
