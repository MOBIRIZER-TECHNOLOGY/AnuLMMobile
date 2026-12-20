# Hindi ear: IndicConformer against indic-lekhan (20 Dec 2026)

Pawan (20 Dec): open models for everything but the LLM, and "और भी देखना कैसे ऑप्टिमाइज कर सकते हैं सबको".

## Result

| | indic-lekhan (the ear until now) | **IndicConformer (the ear from now)** |
|---|---|---|
| words wrong, FLEURS Hindi dev (239 clips of real voices, 43 min) | 23.6% | **11.9%** |
| characters wrong, same clips | 11.9% | **5.7%** |
| our 7 spoken questions (OPPO) | "खा लिए" → "खाली", "किसे" → "किसी", "पौधे" → "क्योंकि" | "पाँच खा लिए", "किसे", "पौधे" right (2 of 7 still have one wrong word) |
| time per question on the OPPO (2–4 s of speech) | ~0.25 s | 0.2–0.6 s |
| load on the OPPO | ~0.6 s | 1.6 s |
| memory added on the OPPO | | ~110 MB PSS (the phone swaps, so this varies) |
| download | 28 MB | 137 MB (once, on first Hindi voice use) |
| kind | streaming transducer (sherpa-onnx) | one-pass CTC Conformer (ONNX Runtime, already in the app) |
| licence | CC BY 4.0 | Apache-2.0 (pack `nmukthap/vertexvoice-indic` hi/, from AI4Bharat IndicConformer, MIT) |

IndicConformer makes half the word errors, and is still fast enough for a spoken question: it runs once on the
whole recording, which is how the app uses the ear (a question, or a minute of reading).

## In the app

- `IndicConformer.kt`: the engine behind the same `AsrEngine` seam; NeMo's log-mel featurizer written out in Kotlin
  (radix-2 FFT, 512 points), greedy CTC. The Kotlin features were checked against a plain DFT (unit test) and give
  the same transcripts on the phone as the Python reference on the Mac.
- Which ear loads: IndicConformer if its files are on the phone (`files/asr_hi_conformer/`), else indic-lekhan if
  that is (older installs), else IndicConformer is downloaded (`assets/asr_conformer_manifest.json`, pinned to HF
  commit 10c4d4b, sha256 per file).
- ONNX Runtime's weight prepacking stays on: without it, the first question took 1.7 s and memory did not clearly drop.

## How it was measured

Mac: `scratchpad/asrtools/eval_hi.py` (both ears, the same clips and the same normalising: punctuation dropped, ँ/ं
and nukta treated alike). FLEURS (CC BY 4.0) is read speech by adults; children's speech is likely harder for both.
Phone: `adb shell am start -n ai.anulm.mobile/.MainActivity --es asr asr_hi_only.jsonl` with the clips in the
app's files dir; results in `<file>.out.jsonl`.
