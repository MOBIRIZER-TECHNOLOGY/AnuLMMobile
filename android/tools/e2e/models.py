#!/usr/bin/env python3
"""AnuLM and Gemma through the app's one model interface (TextModel), on a real phone, with no model as the judge.

  python3 android/tools/e2e/models.py [--serial S] [--models anulm,gemma] [--parts book,held,fresh,sum,tool] [--limit N]
                                      [--out docs/MODELS_AUTO.md]

Both run in the test app beside the app (ai.anulm.mobile.gemma, `assembleGemma`), from its own anulm.pte and gemma.litertlm
copied by cable; the installed app and its model are not touched. Each is started with `--es modelbench` and `--ez nomodel true` (the app's own AnuLM is not
loaded beside it), one model at a time. Per model: whether it loads, the load time, memory (the app's PSS before, after the load
and the peak), and per question the time to the first word, tokens a second and the answer. Questions are questions.jsonl's:
answers asked of the model alone (no books: the model's own knowledge), marked by run.py's rules; tool rows ask for one tool
call, right when its tool is the row's first wanted tool (`answer` for none). Plays no sound; does not touch a phone that is
locked or shows another app. Exit 0: ran, 2: not run.
"""
import argparse, json, os, re, subprocess, sys, time
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from run import adb, free_to_use, mark, not_run  # noqa: E402

# Both in the test app (its own copies of anulm.pte and gemma.litertlm): the installed app and its v24 stay as they are
TEST_APP = "ai.anulm.mobile.gemma"
DEVA = re.compile(r"[\u0900-\u097F]")


def rows_for(parts, limit):
    rows = [json.loads(l) for l in (HERE / "questions.jsonl").read_text(encoding="utf-8").splitlines() if l.strip()]
    rows = [r for r in rows if r["part"] in parts]
    if limit:
        per = {}
        rows = [r for r in rows if per.setdefault(r["part"], []).append(r) or len(per[r["part"]]) <= limit]
    return rows


def run_model(serial, model, rows, wait):
    pkg = TEST_APP
    files = f"/sdcard/Android/data/{pkg}/files"
    name = "models.jsonl"
    local = Path(os.environ.get("TMPDIR", "/tmp")) / f"models.{model}.jsonl"
    sent = [{"id": r["id"], "kind": "tool" if r["part"] == "tool" else "answer", "q": r["q"],
             "lang": "hi" if DEVA.search(r["q"]) else "en"} for r in rows]
    local.write_text("\n".join(json.dumps(r, ensure_ascii=False) for r in sent) + "\n", encoding="utf-8")
    out = f"{files}/{name}.{model}.out.jsonl"
    adb(serial, "shell", "rm", "-f", out)
    adb(serial, "push", str(local), f"{files}/{name}")
    adb(serial, "shell", "am", "force-stop", pkg)
    adb(serial, "shell", "am", "start", "-W", "-n", f"{pkg}/ai.anulm.mobile.MainActivity", "--es", "modelbench", name,
        "--es", "model", model, "--ez", "nomodel", "true")
    t0, lines = time.time(), []
    while time.time() - t0 < wait:
        time.sleep(5)
        lines = [json.loads(l) for l in adb(serial, "shell", "cat", out).splitlines() if l.startswith("{")]
        if any(l.get("done") for l in lines):
            break
        if not adb(serial, "shell", "pidof", pkg).strip() and lines and not any(l.get("done") for l in lines):
            lines.append({"done": True, "crashed": True}); break
    adb(serial, "shell", "am", "force-stop", pkg)
    adb(serial, "shell", "rm", "-f", f"{files}/{name}", out)
    return lines


def judge(rows, lines):
    got = {l["id"]: l for l in lines if "id" in l}
    marked = []
    for r in rows:
        g = got.get(r["id"], {"error": "no reply"})
        if r["part"] == "tool":
            want = (r["tools"] or ["answer"])[0]
            ok = not g.get("error") and g.get("call", "") == want or (want == "answer" and g.get("call", "") in ("", "answer"))
            why = "" if ok else f"called {g.get('call') or g.get('text', '')[:40] or 'nothing'}, wants {want}"
        else:
            ok, why = mark(dict(r, answer=g.get("text", ""), error=g.get("error")))
        marked.append((r, g, ok, why))
    return marked


def report(results, serial):
    model_name = adb(serial, "shell", "getprop", "ro.product.model").strip()
    out = [f"# AnuLM and Gemma on the phone\n\nWritten by `android/tools/e2e/models.py`; do not edit. {time.strftime('%d %b %Y %H:%M')}, "
           f"{model_name}. The model alone through TextModel (no books), greedy.\n",
           "| | " + " | ".join(results) + " |", "|---|" + "---|" * len(results)]
    def row(label, f):
        out.append(f"| {label} | " + " | ".join(f(m, d) for m, d in results.items()) + " |")
    def load(d): return next((l for l in d["lines"] if "load" in l), {})
    def done(d): return next((l for l in d["lines"] if l.get("done")), {})
    def answered(d): return [g for _, g, _, _ in d["marked"] if "text" in g]
    def med(xs): xs = sorted(xs); return xs[len(xs) // 2] if xs else 0
    row("loads", lambda m, d: "yes" if load(d).get("load") == "ok" else ("no: " + load(d).get("error", "no reply")[:60]))
    row("load time", lambda m, d: f"{load(d).get('ms', 0) / 1000:.1f} s" if load(d).get("ms") else "")
    row("memory after load / peak (PSS)", lambda m, d: f"{load(d).get('afterMb', '?')} / {done(d).get('peakMb', '?')} MB")
    row("crashed", lambda m, d: "yes" if done(d).get("crashed") else "no")
    row("first word, median", lambda m, d: f"{med([g['firstMs'] for g in answered(d) if g.get('firstMs')]) / 1000:.1f} s")
    row("speed, median", lambda m, d: f"{med([g['tokens'] * 1000 / g['decodeMs'] for g in answered(d) if g.get('decodeMs')]):.1f} tok/s")
    parts = sorted({r["part"] for d in results.values() for r, *_ in d["marked"]})
    for p in parts:
        row(p, lambda m, d: f"{sum(ok for r, _, ok, _ in d['marked'] if r['part'] == p)} of {sum(r['part'] == p for r, *_ in d['marked'])}")
    for m, d in results.items():
        out += [f"\n## {m}: not right\n", "| Id | Question | Reply | Why |", "|---|---|---|---|"]
        for r, g, ok, why in d["marked"]:
            if not ok:
                t = (g.get("text") or g.get("error") or "").replace("|", "/").replace("\n", " ")[:120]
                out.append(f"| {r['id']} | {r['q'][:50]} | {t} | {why[:60]} |")
    return "\n".join(out) + "\n"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--serial"), ap.add_argument("--models", default="anulm,gemma"), ap.add_argument("--out")
    ap.add_argument("--parts", default="book,held,fresh,sum,tool"), ap.add_argument("--limit", type=int, default=0)
    ap.add_argument("--wait", type=int, default=1800)
    a = ap.parse_args()
    phones = [l.split()[0] for l in subprocess.run(["adb", "devices"], capture_output=True, text=True).stdout.splitlines()[1:] if l.endswith("device")]
    serial = a.serial or (phones[0] if phones else not_run("no phone connected"))
    if not free_to_use(serial):
        not_run("the phone is locked or shows another app: not touched")
    rows = rows_for(set(a.parts.split(",")), a.limit)
    results = {}
    for m in a.models.split(","):
        lines = run_model(serial, m, rows, a.wait)
        results[m] = {"lines": lines, "marked": judge(rows, lines)}
    text = report(results, serial)
    if a.out:
        Path(a.out).write_text(text, encoding="utf-8")
    print(text)


if __name__ == "__main__":
    main()
