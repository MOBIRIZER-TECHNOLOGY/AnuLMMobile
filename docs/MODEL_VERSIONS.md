# Phone model versions

The model files are not in this repo. Each version is a folder on Hugging Face `toonist/AnuLM-Omni-400M`.
Copy `anulm.pte` and `anulm.json` to the phone's `Android/data/ai.anulm.mobile/files/`.

| version | HF folder | date | reasoning (val) | tool choice (val) | phone checks | note |
|---|---|---|---|---|---|---|
| v23 | `v23/` (commit 6ec85e8) | 20 Dec 2026 | 99.5% (calculator) | 94.1% | by voice on the OPPO: docs/PHONE_CHECK_V23_VOICE_2026-12-20.md | word problems 91.3%, unseen verbs 85.3%; weak: timers, school answers without the book; **the app's Offline-mode download since 20 Dec** |
| v17 | `v17/` (commit 0a5868b) | 18 Dec 2026 | 99.1% | 93.6% (Hinglish 88.8%) | see below | export parity 100%; the download 19–20 Dec |
| v16 | `v16/` (commit cb223ac) | 18 Dec 2026 | 98.9% (638/645) | 87.0% (Hinglish 71.6%) | all pass on the OPPO | previous |
| v11 | `phone/` | 16 Dec 2026 | - | - | - | older; the Offline-mode download until 19 Dec |

v17 vs v16 on the same validation sets: tool choice 87.0 -> 93.6%, Hinglish 71.6 -> 88.8%, timers 83.3 -> 99.2%,
reasoning 98.9 -> 99.1%. Still wrong: some study questions answered as "unsupported", and new Hinglish timer
wordings ("... minute ka countdown") taken as reminders. v17 is on HF in `v17/` (commit 0a5868b, sha256 of anulm.pte 003d464c...ba774450). Every new phone model goes in its own `v<N>/` folder of this repo; older folders stay unchanged.
Scores are on validation sets, never on test sets.

## What the app downloads (Offline mode)

`android/app/src/main/assets/model_manifest.json` names the files a phone downloads when it has no model. Since
20 Dec 2026 (Pawan: "B23 डाल दो") it is **v23**: `v23/anulm.pte` and `v23/anulm.json` at commit
`6ec85e8507c27360f5239821dff0c69f50b63b6b`. (v17 from 19 Dec: commit `0a5868b`, anulm.pte `003d464c…ba774450`.)

| file | size | sha256 |
|---|---|---|
| anulm.pte | 508,447,872 | 393dc5bf62ab63a9fa4a2645642dd2b814c2ad7add0f08b91ff908d2092b7d3c |
| anulm.json | 1,040 | 89bb55c6263f9733729c0e249535ac11fced755bb65505e329041266bba0a719 |

The hashes match the v23 files on the OPPO, and the Hugging Face URLs answer 200 with this size and etag.
A phone that already has v17 is offered v23 only through `latest.json` (not on HF yet) or by deleting the model.
How to change it again: README §5.

### A newer model on phones that already have one (20 Dec 2026, Pawan: "नया मॉडल आ गया … अपग्रेड")

- The chat shows "✨ अनु का नया दिमाग़ आया है (vN)" with the size, **अपग्रेड करो** and **बाद में** (hidden 3 days).
  The old model keeps answering while the new one downloads into `no_backup/model_dl_next`; when both checksums
  pass, it takes `model_dl`'s place between answers and अनु reloads (`ModelUpdate.kt`).
- A newer model reaches phones two ways: an app update with a higher `version` in `model_manifest.json`, or, with
  no app update, a manifest of the same form at the `latest` url
  (`https://huggingface.co/toonist/AnuLM-Omni-400M/resolve/main/latest.json`), which the app reads at most once a day
  while it is open. **That file does not exist yet**: the PC puts it there when a model passes (for example v23),
  with Pawan's yes. A phone whose model was copied in by hand (adb, like the OPPO) is never offered an upgrade.
- Checked on the 2 GB emulator on 20 Dec: an older model in `model_dl`, a "v18" manifest served from the Mac; the card
  showed, the download came in, the folders swapped, the model reloaded in 0.4 s, and the card went away.

### Download checked on the OPPO (19 Dec 2026)

- **From the Mac:** the Hugging Face URL answers 200, 508,447,872 bytes, etag = the manifest's sha256. The file
  downloaded from it hashes to `003d464c…ba774450`.
- **On the phone:** the phone's DNS was down that night (no name resolved, though 8.8.8.8 answered).
  - The app said "इंटरनेट नहीं मिल रहा…" and kept what it had. That is correct.
  - To still run the app's own downloader, the same v17 files were served from the Mac through `adb reverse`, using the debug-only developer manifest.
  - The download finished, both checksums passed, the files landed in `no_backup/model_dl`, and the model loaded.
- **Questions on the downloaded v17:**
  - "What is photosynthesis?" was answered from the knowledge pack.
  - "A shop has 45 mangoes. It sells 18. How many are left?" got **"45 / 18 = 2.5"**. Wrong: it should be 45 − 18 = 27.
  - "Tell me a short story about a brave girl in a village" got a story that does not hang together.
  - Both were marked "Not sure · model's guess". For the PC: v17's word-problem operation choice and its free writing need work.
- Screenshots: `docs/review/screens/model_v17/`.
