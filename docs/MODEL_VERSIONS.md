# Phone model versions

The model files are not in this repo. Each version is a folder on Hugging Face `toonist/AnuLM-Omni-400M`.
Copy `anulm.pte` and `anulm.json` to the phone's `Android/data/ai.anulm.mobile/files/`.

| version | HF folder | date | reasoning (val) | tool choice (val) | phone checks | note |
|---|---|---|---|---|---|---|
| v17 | `v17/` (commit 0a5868b) | 18 Dec 2026 | 99.1% | 93.6% (Hinglish 88.8%) | waits for the phone | best; export parity 100% |
| v16 | `v16/` (commit cb223ac) | 18 Dec 2026 | 98.9% (638/645) | 87.0% (Hinglish 71.6%) | all pass on the OPPO | in use until v17 is on the phone |
| v11 | `phone/` | 16 Dec 2026 | - | - | - | older |

v17 vs v16 on the same validation sets: tool choice 87.0 -> 93.6%, Hinglish 71.6 -> 88.8%, timers 83.3 -> 99.2%,
reasoning 98.9 -> 99.1%. Still wrong: some study questions answered as "unsupported", and new Hinglish timer
wordings ("... minute ka countdown") taken as reminders. v17 is on HF in `v17/` (commit 0a5868b, sha256 of anulm.pte 003d464c...ba774450). Every new phone model goes in its own `v<N>/` folder of this repo; older folders stay unchanged.
Scores are on validation sets, never on test sets.
