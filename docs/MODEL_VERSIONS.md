# Phone model versions

The model files are not in this repo. Each version is a folder on Hugging Face `toonist/AnuLM-Omni-400M`.
Copy `anulm.pte` and `anulm.json` to the phone's `Android/data/ai.anulm.mobile/files/`.

| version | HF folder | date | reasoning (val) | tool choice (val) | phone checks | note |
|---|---|---|---|---|---|---|
| v16 | `v16/` (commit cb223ac) | 18 Dec 2026 | 98.9% (638/645) | 87.0% (Hinglish 71.6%) | all pass on the OPPO | current |
| v11 | `phone/` | 16 Dec 2026 | - | - | - | older |

v17 is training on the PC; it gets a row here when it is scored against v16 on the same validation sets.
Scores are on validation sets, never on test sets.
