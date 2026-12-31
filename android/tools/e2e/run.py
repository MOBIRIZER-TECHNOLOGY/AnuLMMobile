#!/usr/bin/env python3
"""End-to-end check of the answers on a real phone, with no model as the judge.

  python3 android/tools/e2e/run.py [--serial S] [--apk app-debug.apk] [--parts book,held,sum,tool] [--out docs/E2E_AUTO.md]
                                   [--questions other.jsonl]

Asks every row of questions.jsonl through the app's own path (debug build, `--es script`) and marks each by rule:
  book, held, fresh  every regex of "all" is in the answer and none of "none" ("held" and "fresh" questions are never used to write
              rules; "fresh": 43 written on 22 Dec 2026 after the fixes of that night, to see whether they hold on questions nobody looked at)
  sum, hinum  the last number of the answer is "number" (hinum: our own Hindi sums in number words, आधा डेढ़ ढाई सवा साढ़े, 26 Dec 2026)
  tool        the tools fired are exactly "tools", in order, and the values are in what the app shows
`--parts voice` runs voice.py instead (the voices and the ears; its own table, no floor).
Writes a pass/fail table. Exit 0: passed, 1: a part is below its floor (floors.json), 2: not run (no free phone). It does not touch a phone that is
locked or shows another app, and changes nothing of the child's: the script mode keeps no chat.
"""
import argparse, json, os, re, subprocess, sys, time
from pathlib import Path

HERE = Path(__file__).resolve().parent
PKG = "ai.anulm.mobile"
FILES = f"/sdcard/Android/data/{PKG}/files"
MODEL = []   # --model: the Gemma test app's chat model (["--es", "chatmodel", "gemma"])


def not_run(why):
    print(f"not run: {why}", file=sys.stderr)
    sys.exit(2)


def adb(serial, *args, check=False):
    return subprocess.run(["adb", "-s", serial, *args], capture_output=True, text=True, check=check).stdout


def free_to_use(serial):
    """The screen is unlocked and our app (or the Gemma test app) or the home screen is in front (an install closes the app)."""
    window = adb(serial, "shell", "dumpsys", "window")
    if re.search(r"(mDreamingLockscreen|mShowingLockscreen|isKeyguardShowing)=true", window):
        return False
    top = [l for l in adb(serial, "shell", "dumpsys", "activity", "activities").splitlines() if "topResumedActivity" in l]
    return any("ai.anulm.mobile" in l or "launcher" in l.lower() for l in top)   # either of our apps, or home


def mark(row):
    """(passed, reason) for one answered row."""
    if row.get("error"):
        return False, row["error"][:80]
    answer = str(row.get("answer", ""))
    if "number" in row:   # sum, hinum
        numbers = re.findall(r"\d+(?:\.\d+)?", answer.replace(",", ""))
        return bool(numbers) and float(numbers[-1]) == float(row["number"]), f"wants {row['number']}"
    if row["part"] == "tool" and row.get("tools_fired", []) != row["tools"]:
        return False, f"fired {row.get('tools_fired') or 'nothing'}, wants {row['tools'] or 'nothing'}"
    missing = [x for x in row.get("all", []) if not re.search(x, answer)]
    bad = [x for x in row.get("none", []) if re.search(x, answer)]
    return not missing and not bad, "; ".join([f"no {x}" for x in missing] + [f"has {x}" for x in bad])


def ask(serial, rows):
    """Runs the rows in the app and returns them with the answers."""
    local = Path(os.environ.get("TMPDIR", "/tmp")) / "e2e.jsonl"
    # "tools" is also what the app writes back, so the wanted ones stay here
    sent = [{k: r[k] for k in ("id", "q", "study", "own") if k in r} for r in rows]
    local.write_text("\n".join(json.dumps(r, ensure_ascii=False) for r in sent) + "\n", encoding="utf-8")
    result = f"{FILES}/e2e.jsonl.out.jsonl"
    adb(serial, "shell", "rm", "-f", result)
    adb(serial, "push", str(local), f"{FILES}/e2e.jsonl", check=True)
    adb(serial, "shell", "am", "start", "-W", "-S", "-n", f"{PKG}/ai.anulm.mobile.MainActivity", *MODEL, "--es", "script", "e2e.jsonl")
    count, last = 0, time.time()
    while count < len(rows):
        time.sleep(2)
        seen = adb(serial, "shell", f"wc -l < {result} 2>/dev/null || echo 0").split()
        if not seen:
            sys.exit(f"the phone dropped off after {count} of {len(rows)} questions")
        now = int(seen[0])
        if now > count:
            count, last = now, time.time()
        if time.time() - last > 120:
            sys.exit(f"the app stopped after {count} of {len(rows)} questions")
    answers = {a["id"]: a for a in map(json.loads, adb(serial, "shell", "cat", result).splitlines())}
    adb(serial, "shell", "rm", "-f", result, f"{FILES}/e2e.jsonl")
    for r in rows:
        a = answers[r["id"]]
        r.update(answer=a.get("answer", ""), error=a.get("error"), ms=a.get("ms", 0), mode=a.get("mode", ""), tools_fired=a.get("tools", []),
                 source=(a.get("passages") or [""])[0], model_answer=a.get("model_answer", ""))
    return rows


def table(rows, floors, about):
    parts = list(dict.fromkeys(r["part"] for r in rows))
    out = ["# Answers checked by script", "", "Written by `android/tools/e2e/run.py`; do not edit. " + about, "",
           "| Part | Right | Floor | |", "|---|---|---|---|"]
    ok = True
    for p in parts:
        mine = [r for r in rows if r["part"] == p]
        right = sum(r["pass"] for r in mine)
        good = right >= floors.get(p, 0)
        ok &= good
        out.append(f"| {p} | {right} of {len(mine)} | {floors.get(p, 0)} | {'pass' if good else '**fail**'} |")
    ms = sorted(r["ms"] for r in rows)
    out += ["", f"Time for an answer: median {ms[len(ms) // 2] / 1000:.1f} s, slowest {ms[-1] / 1000:.1f} s.", "", "## Not right", "",
            "| Id | Question | Answer | Why |", "|---|---|---|---|"]
    cell = lambda t, n: re.sub(r"\s+", " ", str(t)).replace("|", "/")[:n]
    out += [f"| {r['id']} | {cell(r['q'], 90)} | {cell(r['answer'], 160)} | {cell(r['why'], 70)} |" for r in rows if not r["pass"]]
    return "\n".join(out) + "\n", ok


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--serial"), ap.add_argument("--apk"), ap.add_argument("--parts"), ap.add_argument("--out"), ap.add_argument("--json")
    # a set kept outside the repo (the class 6 set of 1,000 is not committed): same row format as questions.jsonl
    ap.add_argument("--questions", default=str(HERE / "questions.jsonl"))
    # the Gemma test app (ai.anulm.mobile.gemma) with its chat on this model; the installed app is not touched
    ap.add_argument("--model", choices=["gemma", "anulm"])
    ap.add_argument("--gpu", action="store_true", help="with --model gemma: Gemma on the phone's GPU (else the CPU)")
    ap.add_argument("--calcsteps", choices=["on", "off", "file"],
                    help="word problems by the model's calculator steps, or not; kept by the app until 'file' (as anulm.json says)")
    ap.add_argument("--reader", choices=["off", "judge", "span"],
                    help="the reader file anulm_reader.pte beside the model: off, judge (book sentences shown) or span; kept by the app")
    a = ap.parse_args()
    if a.model:
        global PKG, FILES
        PKG = "ai.anulm.mobile.gemma"
        FILES = f"/sdcard/Android/data/{PKG}/files"
        MODEL[:] = ["--es", "chatmodel", a.model, "--ez", "gemmagpu", "true" if a.gpu else "false"]
    if a.reader:
        MODEL.extend(["--es", "reader", a.reader])
    if a.calcsteps:
        MODEL.extend(["--es", "calcsteps", a.calcsteps])
    if a.parts == "voice":
        import voice
        sys.exit(voice.main(a.serial, a.out, a.apk, argv=[]))
    phones = [l.split()[0] for l in subprocess.run(["adb", "devices"], capture_output=True, text=True).stdout.splitlines()[1:]
              if l.strip().endswith("device") and not l.startswith("emulator")]
    serial = a.serial or (phones[0] if phones else not_run("no phone connected (the emulator cannot run the model)"))
    if not free_to_use(serial):
        not_run("the phone is locked or shows another app: not touched. Unlock it and open AnuLM")
    if a.apk:
        print(adb(serial, "install", "-r", "-d", a.apk).strip().splitlines()[-1])
    rows = [json.loads(l) for l in Path(a.questions).read_text(encoding="utf-8").splitlines() if l.strip()]
    if a.parts:
        rows = [r for r in rows if r["part"] in a.parts.split(",")]
    for r in ask(serial, rows):
        r["pass"], r["why"] = mark(r)
    model = adb(serial, "shell", "getprop", "ro.product.model").strip()
    commit = subprocess.run(["git", "-C", str(HERE), "rev-parse", "--short", "HEAD"], capture_output=True, text=True).stdout.strip()
    text, ok = table(rows, json.loads((HERE / "floors.json").read_text()), f"{time.strftime('%d %b %Y %H:%M')}, {model}, commit {commit}" + (f", the test app's chat on {a.model}{' (GPU)' if a.gpu else ''}." if a.model else "."))
    if a.json:
        Path(a.json).write_text("\n".join(json.dumps(r, ensure_ascii=False) for r in rows), encoding="utf-8")
    if a.out:
        Path(a.out).write_text(text, encoding="utf-8")
    print(text)
    sys.exit(0 if ok else 1)


if __name__ == "__main__":
    main()
