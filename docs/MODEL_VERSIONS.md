# Phone model versions

The model files are not in this repo. Each version is a folder on Hugging Face `toonist/AnuLM-Omni-400M`.
Copy `anulm.pte` and `anulm.json` to the phone's `Android/data/ai.anulm.mobile/files/`.

| version | HF folder | date | reasoning (val) | tool choice (val) | phone checks | note |
|---|---|---|---|---|---|---|
| v24 | `v24/` (commit fa19120) | 20 Dec 2026 | 99.1% | 96.6% over five sets (v23: 94.1%, v17: 66.5%) | **not yet run on a phone** | all marks passed; word-problem gate 92.0%; timers repaired (96.8% on the set v23 failed); export parity passes; the app still downloads v17 |
| v23 | `v23/` (commit 6ec85e8) | 20 Dec 2026 | 99.5% | 94.1% over five sets (v17: 66.5%) | **not yet run on a phone** | test release; word-problem gate 91.3% (v17: 38.9%); weak: countdown timers (80.5% on the hardest set); export parity passes; the app still downloads v17 |
| v17 | `v17/` (commit 0a5868b) | 18 Dec 2026 | 99.1% | 93.6% (Hinglish 88.8%) | see below | best; export parity 100%; **the app's Offline-mode download since 19 Dec** |
| v16 | `v16/` (commit cb223ac) | 18 Dec 2026 | 98.9% (638/645) | 87.0% (Hinglish 71.6%) | all pass on the OPPO | previous |
| v11 | `phone/` | 16 Dec 2026 | - | - | - | older; the Offline-mode download until 19 Dec |

v17 vs v16 on the same validation sets: tool choice 87.0 -> 93.6%, Hinglish 71.6 -> 88.8%, timers 83.3 -> 99.2%,
reasoning 98.9 -> 99.1%. Still wrong: some study questions answered as "unsupported", and new Hinglish timer
wordings ("... minute ka countdown") taken as reminders. v17 is on HF in `v17/` (commit 0a5868b, sha256 of anulm.pte 003d464c...ba774450). Every new phone model goes in its own `v<N>/` folder of this repo; older folders stay unchanged.
Scores are on validation sets, never on test sets.

v24 (20 Dec 2026): `anulm.pte` 508,447,872 bytes, sha256 `9689eaa74f640cafb7903ed88424ad95a176defd148a5e2883ad64c43cb2cbb8`; `anulm.json` 1,040 bytes, sha256
`0573922dc45ec4847ce4e6d99207608d48467a1bb9373f1526cbe2812466aaa4`. It needs the same calculator fixes in the app as v23 (below). Use v24 in place of v23.

**App change needed for Hindi sums** ("मेरे पास बारह आम थे, मैंने पाँच खा लिए, कितने बचे?" answered "दस"): copy `NumWords.kt` and its three lines in
`Assistant.kt` from the AnuLM repo, branch `backup/edtech-2026-12-15`, commit 4fcbc46. Number words become digits before `CalcSteps.isWordProblem` and
`reason()`. On the PC all 7 number-word test sums are then right with v23, and 6 of 7 with v24. If the digit version still says "यह मुझे नहीं पता" on the
phone, `reason()` did not run or returned null: please send the logged model text.

v23 (20 Dec 2026, for testers, Pawan's yes): `anulm.pte` 508,447,872 bytes, sha256 `393dc5bf62ab63a9fa4a2645642dd2b814c2ad7add0f08b91ff908d2092b7d3c`; `anulm.json` 1,040
bytes, sha256 `89bb55c6263f9733729c0e249535ac11fced755bb65505e329041266bba0a719`. The v23 scores include two calculator fixes made after v17: "1 15" for 115 is joined, and a
number that is not in the question is put back. The app needs the same change in its CalcSteps.kt (AnuLM repo, branch `backup/edtech-2026-12-15`, commit e4c3fdd) to
match them. Without the book v23 gets 8.8% of Class 6 and 4.0% of Class 9-10 school questions right, so school answers must come from the book packs.

## What the app downloads (Offline mode)

`android/app/src/main/assets/model_manifest.json` names the files a phone downloads when it has no model. Since
19 Dec 2026 (Pawan's yes) it is **v17**: `v17/anulm.pte` and `v17/anulm.json` at commit
`0a5868b37c17e7d41e6202bb3384a7b72eafd91a`.

| file | size | sha256 |
|---|---|---|
| anulm.pte | 508,447,872 | 003d464cb11e77047a1763caf1f551a65f6f4d71d0d069ac619e75ecba774450 |
| anulm.json | 1,040 | 214b3b287f2e3a0428d72645f50f0cee08d0582f9e8f4bf724fc60ac1221e1d8 |

The hashes match the v17 files already on the OPPO, and the Hugging Face URLs answer 200 with this size and etag.
How to change it again: README §5.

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

## Voice and automatic uploads (20 December 2026)

- **Kokoro v1.0 voice** is in the same repository, folder `voices/kokoro-v1/`, commit `a6f0ea7`: `model.int8.onnx`, `voices.bin`, `tokens.txt`, `lexicon-us-en.txt`, `LICENSE` (Apache 2.0), README. The four files have the checksums of the app's `kokoro_manifest.json`, so only the addresses in it need to change. There is no `latest.json` for the voice.
- **v25 to v28** are published by the training PC itself, each in its own folder, if they pass every mark and no tool-choice set is lower than in the newest public version. The folder's README has the scores. Such a version has not been on a phone: try it on the OPPO before the app uses it.
