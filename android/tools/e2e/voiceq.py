#!/usr/bin/env python3
"""Spoken questions through the whole voice path on a real phone: ear -> अनु -> answer -> voice, marked like typed ones.

  python3 android/tools/e2e/voiceq.py [--serial S] [--apk app-debug.apk] [--parts book,sum] [--rec DIR] [--out docs/VOICEQ_AUTO.md]

Each question of questions.jsonl (parts book, story and sum; not tool, which would open real actions; not the ones typed in English letters,
which the Mac's Hindi voice cannot read) is spoken by the Mac (Lekha, Rishi) to a 16 kHz WAV, or taken from DIR/<id>.wav (a child's
recording), and given to the app as if heard by the mic (debug build, `--es voiceq`). The log line "VOICEQ ANSWER" gives what the ear
heard, the answer and the time; the answer is marked by run.py's rules. The child's data is saved before and put back after.
Exit 0: ran, 2: not run.
"""
import argparse, json, re, shutil, subprocess, sys, tempfile, time
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from run import FILES, PKG, free_to_use, mark, not_run  # noqa: E402
from chapters import Phone, restore_child, save_child  # noqa: E402
from voice import errors, words  # noqa: E402

LATIN = re.compile(r"[A-Za-z]")
# a big spoken sum is asked for in writing or as a photo of the copy (HomeVoice.writeIt, Pawan 22 Dec 2026): that reply is right
WRITE_IT = re.compile(r"लिखकर ज़्यादा ठीक|easier to get right in writing")
SUBJECTS = [("sci", "science"), ("soc", "social science"), ("mat", "maths"), ("eng", "English"), ("hin", "Hindi"), ("out", "outside the books"),
            ("st", "stories"), ("s", "sums"), ("h", "held"), ("f", "fresh"),
            ("n", "Hindi number words"), ("g", "greetings")]


def subject(rid):
    return next((name for pre, name in SUBJECTS if re.fullmatch(pre + r"\d+", rid)), rid)
DEVA = re.compile(r"[\u0900-\u097F]")


def ask(phone, wav_name, lang, secs=240):
    phone.adb("logcat", "-c")
    phone.adb("shell", "am", "start", "-S", "-W", "-n", f"{PKG}/.MainActivity", "--es", "lang", lang, "--es", "voiceq", wav_name)
    t0 = time.time()
    while time.time() - t0 < secs:
        time.sleep(3)
        m = re.search(r"VOICEQ ANSWER (\{.*\})", phone.log("-s", "AnuLM"))
        if m:
            return json.loads(m[1])
    return {"error": f"no answer in {secs} s"}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--serial"), ap.add_argument("--apk"), ap.add_argument("--out"), ap.add_argument("--json"), ap.add_argument("--rec")
    ap.add_argument("--parts", default="book,story,sum")
    ap.add_argument("--questions", default=str(HERE / "questions.jsonl"), help="greet.jsonl: spoken greetings, part greet")
    a = ap.parse_args()
    phones = [l.split()[0] for l in subprocess.run(["adb", "devices"], capture_output=True, text=True).stdout.splitlines()[1:]
              if l.strip().endswith("device") and not l.startswith("emulator")]
    serial = a.serial or (phones[0] if phones else not_run("no phone connected"))
    if not free_to_use(serial):
        not_run("the phone is locked or shows another app: not touched. Unlock it and open AnuLM")
    phone = Phone(serial)
    if a.apk:
        print(phone.adb("install", "-r", "-d", a.apk).strip().splitlines()[-1])
    rows = [json.loads(l) for l in Path(a.questions).read_text(encoding="utf-8").splitlines() if l.strip()]
    rows = [r for r in rows if r["part"] in a.parts.split(",") and not (DEVA.search(r["q"]) and LATIN.search(r["q"]))
            and not (not DEVA.search(r["q"]) and re.search(r"\b(kya|hai|ka|ki|ke|kaise|kitna|kitne)\b", r["q"]))]
    if not a.rec and not (shutil.which("say") and shutil.which("afconvert")):
        not_run("no Mac voice (say) and no recordings")
    saved = Path(tempfile.mkdtemp(prefix="anulm-child-")) / "child.tar"
    save_child(phone, saved)
    tmp = Path(tempfile.mkdtemp(prefix="voiceq-"))
    try:
        for i, r in enumerate(rows, 1):
            if not phone.ours() and not free_to_use(serial):
                print("the phone was taken for something else: stopped"); break
            lang = "hi" if DEVA.search(r["q"]) else "en"
            wav = tmp / f"vq_{r['id']}.wav"
            rec = Path(a.rec) / f"{r['id']}.wav" if a.rec else None
            if rec and rec.exists():
                shutil.copy(rec, wav); r["speaker"] = "recorded"
            else:
                aiff, txt = tmp / "q.aiff", tmp / "q.txt"
                txt.write_text(r["q"], encoding="utf-8")   # from a file: "-3 और 2 …" as an argument is read as an option
                # the Mac's say once wrote the file and never exited (30 Dec 2026, 80 minutes): a time limit, then one more try
                for left in (1, 0):
                    try:
                        subprocess.run(["say", "-v", "Lekha" if lang == "hi" else "Rishi", "-o", str(aiff), "-f", str(txt)], check=True, timeout=60)
                        break
                    except subprocess.TimeoutExpired:
                        if not left:
                            raise
                subprocess.run(["afconvert", "-f", "WAVE", "-d", "LEI16@16000", "-c", "1", str(aiff), str(wav)], check=True)
                r["speaker"] = "Mac"
            phone.adb("push", str(wav), f"{FILES}/{wav.name}")
            got = ask(phone, wav.name, lang)
            phone.adb("shell", "rm", "-f", f"{FILES}/{wav.name}")
            r.update(heard=got.get("heard", ""), confirm=got.get("confirm", ""), answer=got.get("answer", ""), error=got.get("error"), ms=got.get("total_ms", 0), answer_ms=got.get("answer_ms", 0), voice=got.get("voice", ""))
            ref = words(r["q"])
            r["heard_err"] = errors(ref, words(r["heard"])); r["heard_n"] = len(ref)
            r["pass"], r["why"] = (True, "asked in writing") if "number" in r and WRITE_IT.search(r["answer"]) else mark(r)
            print(f"{i}/{len(rows)} {r['id']} heard={r['heard']!r}{' (shown: ' + repr(r['confirm']) + ', yes)' if r['confirm'] else ''} pass={r['pass']} {r['why']} {r.get('answer_ms', 0)} ms to the answer, {r['ms']} ms with it read", flush=True)
    finally:
        if restore_child(phone, saved):
            print("child's data put back"); saved.unlink(); saved.parent.rmdir()
        else:
            print("COULD NOT PUT THE CHILD'S DATA BACK; it is in " + str(saved))
        phone.adb("shell", "am", "force-stop", PKG)
        shutil.rmtree(tmp, ignore_errors=True)
    done = [r for r in rows if "pass" in r]
    model = phone.adb("shell", "getprop", "ro.product.model").strip()
    commit = subprocess.run(["git", "-C", str(HERE), "rev-parse", "--short", "HEAD"], capture_output=True, text=True).stdout.strip()
    cell = lambda t, n: re.sub(r"\s+", " ", str(t)).replace("|", "/")[:n]
    out = ["# Spoken questions checked by script", "", f"Written by `android/tools/e2e/voiceq.py`; do not edit. {time.strftime('%d %b %Y %H:%M')}, "
           f"{model}, commit {commit}. Each question spoken, heard by the app's ear, answered, and marked as a typed one is.", "",
           "| Part | Language | Right | Heard word for word | Word errors in what was heard | Median time, end of question to अनु's first sound | Median, to the answer read out |",
           "|---|---|---|---|---|---|---|"]
    for p in dict.fromkeys(r["part"] for r in done):
        for lang in ("hi", "en"):
            mine = [r for r in done if r["part"] == p and (DEVA.search(r["q"]) is not None) == (lang == "hi")]
            if mine:
                e, n = sum(r["heard_err"] for r in mine), sum(r["heard_n"] for r in mine)
                ms = sorted(r["ms"] for r in mine)
                first = sorted(r.get("answer_ms", 0) for r in mine)
                out.append(f"| {p} | {lang} | {sum(r['pass'] for r in mine)} of {len(mine)} | {sum(r['heard_err'] == 0 for r in mine)} of {len(mine)} | "
                           f"{e} of {n} ({100 * e / max(n, 1):.0f}%) | {first[len(first) // 2] / 1000:.1f} s | {ms[len(ms) // 2] / 1000:.1f} s |")
    out += ["", "By subject:", "", "| Subject | Right | Median time to the first sound |", "|---|---|---|"]
    for name in dict.fromkeys(subject(r["id"]) for r in done):
        mine = [r for r in done if subject(r["id"]) == name]
        ms = sorted(r.get("answer_ms", 0) for r in mine)
        out.append(f"| {name} | {sum(r['pass'] for r in mine)} of {len(mine)} | {ms[len(ms) // 2] / 1000:.1f} s |")
    out += ["", "## Not right", "", "| Id | Asked | Heard | Answer | Why |", "|---|---|---|---|---|"]
    out += [f"| {r['id']} | {cell(r['q'], 60)} | {cell(r['heard'], 60)} | {cell(r['answer'], 110)} | {cell(r['why'], 50)} |" for r in done if not r["pass"]]
    text = "\n".join(out) + "\n"
    if a.out:
        Path(a.out).write_text(text, encoding="utf-8")
    if a.json:
        Path(a.json).write_text(json.dumps(done, ensure_ascii=False, indent=1), encoding="utf-8")
    print(text)
    return 0


if __name__ == "__main__":
    sys.exit(main())
