#!/usr/bin/env python3
"""The voices and the ears on a real phone, with no person needed (and with a person's recordings when there are some).

  python3 android/tools/e2e/voice.py [--serial S] [--apk app-debug.apk] [--voices anu,anu2,phone] [--no-mac] [--rec DIR] [--out docs/VOICE_AUTO.md]
  (or: python3 android/tools/e2e/run.py --parts voice ...)

Every sentence of voice.jsonl is
  1. spoken on the phone in each voice (`--es ttswords`): अनु and अनु 2 (Kokoro) and the phone's own voice, with the time it took to make
     against the time it plays (below 1 it keeps up with itself) and the voice the phone actually used;
  2. spoken by the Mac (Lekha for Hindi, Rishi for English), a voice the app did not make;
  3. taken from DIR/<id>.<speaker>.wav when --rec is given: real recordings, e.g. a child reading the sentences (16-bit WAV, any rate);
and every clip goes through the app's ears (`--es asr`): Hindi through the Hindi ear, English through the model's own ear.
Word errors (WER) are counted against the sentence. Needs the debug build; exit 0 when it ran, 2 when it did not (no free phone).
There is no floor yet: the numbers are for comparing voices, ears and builds.
"""
import argparse, json, re, shutil, statistics, subprocess, sys, tempfile, time, unicodedata
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from run import FILES, PKG, adb, free_to_use, not_run  # noqa: E402

MAC_VOICE = {"hi": "Lekha", "en": "Rishi"}
PUNCT = re.compile(r"[।॥.,!?;:'\"“”‘’()\-–—…]")


def words(t):
    """Words to compare: lower case, no punctuation, the dot below and the moon sign not counted (बर्फ़ = बर्फ, आँख = आंख)."""
    t = unicodedata.normalize("NFC", t).lower().replace("\u093c", "").replace("\u0901", "\u0902")
    t = unicodedata.normalize("NFC", unicodedata.normalize("NFD", t).replace("\u093c", ""))
    return PUNCT.sub(" ", t).split()


def errors(ref, hyp):
    """Word edit distance (substitutions, deletions, insertions)."""
    row = list(range(len(hyp) + 1))
    for i, r in enumerate(ref, 1):
        prev, row[0] = row[0], i
        for j, h in enumerate(hyp, 1):
            prev, row[j] = row[j], min(row[j] + 1, row[j - 1] + 1, prev + (r != h))
    return row[-1]


def wait_lines(serial, path, want, idle=180):
    """Waits until the phone's file at [path] has [want] lines; stops after [idle] seconds with no new line."""
    count, last = -1, time.time()
    while count < want:
        time.sleep(2)
        now = int((adb(serial, "shell", f"wc -l < {path} 2>/dev/null || echo 0").split() or ["0"])[0])
        if now > count:
            count, last = now, time.time()
        if time.time() - last > idle:
            sys.exit(f"the app stopped: {max(count, 0)} of {want} lines in {path}")
    return [json.loads(l) for l in adb(serial, "shell", "cat", path).splitlines() if l.strip()]


def push_jsonl(serial, rows, name, tmp):
    f = tmp / name
    f.write_text("".join(json.dumps(r, ensure_ascii=False) + "\n" for r in rows), encoding="utf-8")
    adb(serial, "push", str(f), f"{FILES}/{name}", check=True)


def speak_on_phone(serial, sentences, voices, tmp):
    # "phone:<name>": one named voice of the phone's engine, used only for its own language (hi-in-x-… for Hindi); ':' is kept
    # out of the file names
    rows = [{"id": f"{s['id']}.{v.replace(':', '_')}", "say": s["text"], "lang": s["lang"], "voice": v, "options": []}
            for s in sentences for v in voices if not v.startswith("phone:") or v[6:8] == s["lang"]]
    adb(serial, "shell", "rm", "-f", f"{FILES}/vtts.jsonl.out.jsonl")
    push_jsonl(serial, rows, "vtts.jsonl", tmp)
    adb(serial, "shell", "am", "start", "-W", "-S", "-n", f"{PKG}/.MainActivity", "--es", "ttswords", "vtts.jsonl")
    # the file is written once, at the end
    t0 = time.time()
    while not adb(serial, "shell", f"ls {FILES}/vtts.jsonl.out.jsonl 2>/dev/null").strip():
        time.sleep(3)
        if time.time() - t0 > 60 * len(rows):
            sys.exit("the voices made nothing (is the debug build installed, and अनु's voice downloaded?)")
    time.sleep(1)
    return [json.loads(l) for l in adb(serial, "shell", "cat", f"{FILES}/vtts.jsonl.out.jsonl").splitlines() if l.strip()]


def speak_on_mac(serial, sentences, tmp):
    if not shutil.which("say") or not shutil.which("afconvert"):
        return []
    made = []
    for s in sentences:
        cid = f"{s['id']}.mac"
        aiff, wav = tmp / f"{cid}.aiff", tmp / f"{cid}.wav"
        (tmp / "say.txt").write_text(s["text"], encoding="utf-8")   # from a file: a text starting "-" is read as an option
        subprocess.run(["say", "-v", MAC_VOICE[s["lang"]], "-o", str(aiff), "-f", str(tmp / "say.txt")], check=True)
        subprocess.run(["afconvert", "-f", "WAVE", "-d", "LEI16@16000", "-c", "1", str(aiff), str(wav)], check=True)
        adb(serial, "push", str(wav), f"{FILES}/{cid}.wav", check=True)
        made.append({"id": cid, "voice_used": f"Mac: {MAC_VOICE[s['lang']]}"})
    return made


def recordings(serial, sentences, folder):
    known = {s["id"] for s in sentences}
    made = []
    for f in sorted(Path(folder).glob("*.wav")):
        sid, _, who = f.stem.partition(".")
        if sid in known and who:
            cid = f"{sid}.rec-{re.sub(r'[^A-Za-z0-9_-]', '', who)}"
            adb(serial, "push", str(f), f"{FILES}/{cid}.wav", check=True)
            made.append({"id": cid, "voice_used": f"recorded: {who}"})
    return made


def hear(serial, clips, by_id, tmp):
    rows = [{"id": c["id"], "wav": f"{c['id']}.wav", **({"ear": "hindi"} if by_id[c["id"].split(".")[0]]["lang"] == "hi" else {})} for c in clips]
    # English speaking practice (Pron): each English clip scored against its own sentence and against the next one
    en = [s for s in by_id.values() if s["lang"] == "en"]
    for c in clips:
        s = by_id[c["id"].split(".")[0]]
        if s["lang"] == "en" and len(en) > 1:
            other = en[(en.index(s) + 1) % len(en)]
            rows += [{"id": c["id"] + "~own", "wav": f"{c['id']}.wav", "target": s["text"]},
                     {"id": c["id"] + "~other", "wav": f"{c['id']}.wav", "target": other["text"]}]
    out = f"{FILES}/vasr.jsonl.out.jsonl"
    adb(serial, "shell", "rm", "-f", out)
    push_jsonl(serial, rows, "vasr.jsonl", tmp)
    adb(serial, "shell", "am", "start", "-W", "-S", "-n", f"{PKG}/.MainActivity", "--es", "asr", "vasr.jsonl")
    return {r["id"]: r for r in wait_lines(serial, out, len(rows))}


def source(cid):
    """'anu', 'anu2', 'phone', 'mac' or 'rec-<who>'."""
    return cid.split(".", 1)[1]


def report(sentences, made, heard, about):
    by_id = {s["id"]: s for s in sentences}
    cell = lambda t, n=70: re.sub(r"\s+", " ", str(t)).replace("|", "/")[:n]
    out = ["# Voices and ears checked by script", "", "Written by `android/tools/e2e/voice.py`; do not edit. " + about, "",
           "## The voices", "", "Time to make a sentence against its length (below 1 keeps up with itself), on the phone.", "",
           "| Voice | Language | Made | Median make time | Median length | Median ratio | Voice used |", "|---|---|---|---|---|---|---|"]
    phone_made = [m for m in made if "make_ms" in m or "error" in m]
    for v in dict.fromkeys(source(m["id"]) for m in phone_made):
        for lang in ("hi", "en"):
            mine = [m for m in phone_made if source(m["id"]) == v and by_id[m["id"].split(".")[0]]["lang"] == lang]
            ok = [m for m in mine if "make_ms" in m]
            if not mine:
                continue
            if not ok:
                out.append(f"| {v} | {lang} | 0 of {len(mine)} | | | | {cell(mine[0].get('error', ''))} |")
                continue
            med = lambda k: statistics.median(m[k] for m in ok)
            used = ", ".join(sorted({m.get("voice_used", "") for m in ok}))
            out.append(f"| {v} | {lang} | {len(ok)} of {len(mine)} | {med('make_ms') / 1000:.1f} s | {med('audio_s'):.1f} s | {med('rtf'):.2f} | {cell(used)} |")
    out += ["", "## Heard back", "", "Each clip through the app's ear: Hindi through the Hindi ear, English through the model's own ear.", "",
            "| Speaker | Language | Clips | Word errors | WER | Right word for word | Median ear time |", "|---|---|---|---|---|---|---|"]
    rows = []
    pron = {cid: h for cid, h in heard.items() if "~" in cid}
    heard = {cid: h for cid, h in heard.items() if "~" not in cid}
    for cid, h in heard.items():
        s = by_id[cid.split(".")[0]]
        ref, hyp = words(s["text"]), words(h.get("hyp", ""))
        rows.append({"id": cid, "src": source(cid), "lang": s["lang"], "said": s["text"], "heard": h.get("hyp", ""),
                     "err": errors(ref, hyp) if not h.get("error") else len(ref), "n": len(ref), "s": h.get("seconds", 0),
                     "why": h.get("error") or ("the Hindi ear is not on the phone" if h.get("ear") == "missing" else "")})
    for src in dict.fromkeys(r["src"] for r in rows):
        for lang in ("hi", "en"):
            mine = [r for r in rows if r["src"] == src and r["lang"] == lang]
            if not mine:
                continue
            e, n = sum(r["err"] for r in mine), sum(r["n"] for r in mine)
            exact = sum(r["err"] == 0 for r in mine)
            out.append(f"| {src} | {lang} | {len(mine)} | {e} of {n} | {100 * e / n:.0f}% | {exact} of {len(mine)} | "
                       f"{statistics.median(r['s'] for r in mine):.1f} s |")
    if pron:
        out += ["", "## English speaking practice", "",
                "Each English clip scored against the sentence it says (most words should be clear) and against another sentence (most should not).",
                "A word is clear at a score of -6.2 or more (Pron.THRESHOLD).", "",
                "| Speaker | Clear words, own sentence | Clear words, another sentence | Clips told apart |", "|---|---|---|---|"]
        def clear(h):
            ws = h.get("pron") or []
            return sum(w["lp"] >= -6.2 for w in ws), len(ws)
        for src in dict.fromkeys(source(c.split("~")[0]) for c in pron):
            own = [clear(h) for c, h in pron.items() if c.endswith("~own") and source(c.split("~")[0]) == src]
            oth = [clear(h) for c, h in pron.items() if c.endswith("~other") and source(c.split("~")[0]) == src]
            apart = sum(1 for c, h in pron.items() if c.endswith("~own") and source(c.split("~")[0]) == src and
                        (lambda o, x: o[1] and x[1] and o[0] / o[1] > x[0] / x[1])(clear(h), clear(pron.get(c[:-4] + "~other", {}))))
            pct = lambda xs: f"{sum(a for a, _ in xs)} of {sum(b for _, b in xs)} ({100 * sum(a for a, _ in xs) / max(1, sum(b for _, b in xs)):.0f}%)"
            out.append(f"| {src} | {pct(own)} | {pct(oth)} | {apart} of {len(own)} |")
    out += ["", "## Not heard word for word", "", "| Clip | Said | Heard | Errors |", "|---|---|---|---|"]
    out += [f"| {r['id']} | {cell(r['said'])} | {cell(r['why'] or r['heard'])} | {r['err']} of {r['n']} |" for r in rows if r["err"]]
    return "\n".join(out) + "\n", rows


def main(serial=None, out=None, apk=None, argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--serial"), ap.add_argument("--apk"), ap.add_argument("--out"), ap.add_argument("--json"), ap.add_argument("--rec")
    ap.add_argument("--voices", default="anu,anu2,phone"), ap.add_argument("--no-mac", action="store_true")
    a = ap.parse_args(argv)
    serial = serial or a.serial
    if not serial:
        phones = [l.split()[0] for l in subprocess.run(["adb", "devices"], capture_output=True, text=True).stdout.splitlines()[1:]
                  if l.strip().endswith("device") and not l.startswith("emulator")]
        serial = phones[0] if phones else not_run("no phone connected")
    if not free_to_use(serial):
        not_run("the phone is locked or shows another app: not touched. Unlock it and open AnuLM")
    if apk or a.apk:
        print(adb(serial, "install", "-r", "-d", apk or a.apk).strip().splitlines()[-1])
    sentences = [json.loads(l) for l in (HERE / "voice.jsonl").read_text(encoding="utf-8").splitlines() if l.strip()]
    by_id = {s["id"]: s for s in sentences}
    with tempfile.TemporaryDirectory() as t:
        tmp = Path(t)
        made = speak_on_phone(serial, sentences, [v for v in a.voices.split(",") if v], tmp)
        print(f"voices: {sum('make_ms' in m for m in made)} of {len(made)} made")
        clips = [m for m in made if "make_ms" in m]
        if not a.no_mac:
            clips += speak_on_mac(serial, sentences, tmp)
        if a.rec:
            clips += recordings(serial, sentences, a.rec)
        heard = hear(serial, clips, by_id, tmp)
    adb(serial, "shell", f"rm -f {FILES}/vtts.jsonl* {FILES}/vasr.jsonl* " + " ".join(f"{FILES}/{c['id']}.wav" for c in clips) +
        f" {FILES}/{clips[0]['id']}.mel.f32" if clips else "true")
    model = adb(serial, "shell", "getprop", "ro.product.model").strip()
    commit = subprocess.run(["git", "-C", str(HERE), "rev-parse", "--short", "HEAD"], capture_output=True, text=True).stdout.strip()
    text, rows = report(sentences, made, heard, f"{time.strftime('%d %b %Y %H:%M')}, {model}, commit {commit}.")
    out = out or a.out
    if out:
        Path(out).write_text(text, encoding="utf-8")
    if a.json:
        Path(a.json).write_text(json.dumps({"made": made, "heard": rows}, ensure_ascii=False, indent=1), encoding="utf-8")
    print(text)
    return 0


if __name__ == "__main__":
    sys.exit(main())
