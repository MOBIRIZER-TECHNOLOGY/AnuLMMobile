# GPU PC to-do (model and SDK)

The GPU PC owns the model, the training data and the SDK; the Mac owns the app (docs/PC_MAC_SYNC.md).
Work is pushed on branch `pc/sdk-model`. New phone models go to Hugging Face `toonist/AnuLM-Omni-400M`, each in
its own `v<N>/` folder (docs/MODEL_VERSIONS.md). Everything runs on local models, with no paid APIs.

## Done (18 Dec 2026)

- [x] v17 adapter trained and picked over v16 on validation sets: tool choice 87.0 -> 93.6% (Hinglish 71.6 -> 88.8%),
      reasoning with calculator steps 98.9 -> 99.1%.
- [x] v17 exported for the phone (export parity 100%) and uploaded to HF `v17/` (commit 0a5868b).
- [x] Class 1-12 syllabus (CBSE + Bihar Board, 689 topics) and the passage-to-class mapper; class pack format in
      docs/CLASS_PACKS.md.

## Overnight plan (18 Dec 19:45 -> 19 Dec morning)

The GPU runs one job at a time; CPU work runs beside it. There are no stops between steps: each one starts when
the last one ends.

| # | when | task | GPU | done when |
|---|---|---|---|---|
| 1 | now -> ~22:00 | Class 12 maths + Class 10/12 Hindi-medium science and maths questions (local qwen3), already running | yes | set + review + licence check, local commit |
| 2 ▶ | started 19:56 (beside 1) | **Language learning data** for the app: English and Hindi practice for Classes 6-12 (unseen passages with questions, grammar items, letter and essay prompts with model answers, word meanings), written by us with qwen3; Classes 1-5 short readers | yes | set + review; the Mac gets the format in docs/LANGUAGE_PACKS.md |
| 3 ✓ | 20:00 | Pronunciation numbers on the speechocean762 test, written up: word AUC 0.86 vs the app's 0.80; half the clearly bad words caught at 10% false alarms | - | in docs/PLAN_AUDIO_PRONUNCIATION.md (PC repo) |
| 4 ✓ | 20:00 | v18 data (538 new rows, leak-checked against v16/v17 validation and every eval set): fixes for what v17 still gets wrong (study questions taken as "unsupported", Hinglish countdown taken as a reminder or alarm); checked against every eval set | no | data + review |
| 5 | when the GPU is free (~22:30) -> ~03:30 | v18 adapter training (tool choice only, so its effect is measured alone; study data goes in v19) | yes | checkpoint; scored on validation sets in the morning |
| 6 | morning | v18 vs v17 on validation; if v18 wins: export + parity, HF `v18/`, MODEL_VERSIONS.md | yes | row in MODEL_VERSIONS.md |
| beside ✓ | 19:50 | SDK logging `AnuLog` in `anulm-sdk` (levels, tags, a shareable log file, no child data); docs/SDK_LOGGING.md | no | LogTest 8/8, pushed |
| beside ✓ | 20:00 | Class 10/12 packs from the mapped open passages (10 packs, 0.01-0.71 MB, credits per document; 35 of 40 hand-checked links right) | no | data/packs/classes on the PC; format of docs/CLASS_PACKS.md |
| beside ▶ | | Per-class held-out eval sets: Class 12 written (60, by hand, private); PC scores for Classes 6, 10, 12 when the GPU is free | small | docs/CLASS_SCORES.md |

Pronunciation step 2 (the phoneme adapter) runs the next night, if CMUdict is approved.

## Waits for the OPPO phone

- v17 install and phone checks; Class 6 accuracy run on the phone; Class 10/12 runs on the phone.

## Waits for the owner's yes

- CMUdict download (about 3.5 MB, public domain / BSD): needed for pronunciation step 2.
- Common Voice Hindi (several GB; Mozilla terms must be accepted by the owner): for Hindi speech tests.

## 20:35 update: owner's new priority, Classes 1-10 first

- Class 11-12 work is paused. Class 10, then 7, 8, 9, then 1-5, for both CBSE and Bihar Board.
- Class packs are built for Classes 6-10 (25 packs, data/packs/classes on the PC): `cbse_6..8_*` and `both_9..10_*`.
  Bihar Board 6-8 is CBSE-only until the Bihar syllabus is checked.
- Classes 1-5 have **no packs**: no open book material fits that level. Teacher-training items were dropped.
  The full list is in docs/OPEN_BOOK_GAPS.md.
- Language learning data (language_v1) now runs Classes 6-10, then 5 down to 1. Class 11-12 is left for later.
- Class 10, 7-9 and 1-5 question sets come next, from the local qwen3.
- v18 training is unchanged and starts when the GPU is free.
- CMUdict was downloaded with the owner's yes. Pronunciation step 2 data is ready: 81,514 LibriSpeech sentences
  in phonemes.

## 19 Dec, 07:30 update

- Merged `mac/full-app-study` into this branch (no conflicts). The three learning-agents jobs in docs/PC_MAC_SYNC.md
  stay on hold until the research report.
- v18 training stopped at step 2,600 of 3,000 when the PC's session closed. It resumed from step 2,500 and is
  running. Next: v18 vs v17 on the validation sets.
- Study question sets: every Class 7-10 row was read. 191 of 1,127 rows (17%) were wrong, garbled or above level and
  were dropped; 936 are left (Class 10: 370, Classes 7-9: 566). Classes 1-5 wait for the quality check on the GPU.
- StoryWeaver story text needs a sign-in, so nothing was downloaded (docs/OPEN_BOOK_GAPS.md).

## Future scope (Pawan, 20 Dec 2026: do these on 21-22 Dec, not now)

Three ideas from Koog, JetBrains' agent library. Koog itself is not added: it is heavy, and its on-device part is for LiteRT, not our ExecuTorch. It is said to be
Apache 2.0: check that before copying any code, and keep its licence notice. File names and sizes below come from another session's reading; not checked here.

- [ ] **Fewer tools per screen** (about half a day). Each screen offers the model only the tools that make sense there, built on our existing off-list.
  Measure on the tool-choice bench, Hinglish included. (Koog: `AIAgentSubgraph.kt`, `ToolSelectionStrategy`)
- [ ] **Check, then one retry** (about 1 day). A fixed rule, not the model, checks the result; if a needed detail is missing or the answer is not from the book page,
  try the next-best option once. (Koog: `SubgraphWithRetry.kt`)
- [ ] **Test kit from wrong phone answers** (about 1 day). Each wrong answer seen on a phone becomes a test with the model's output faked, so it cannot come back. (Koog: `agents-test`, `getMockExecutor`)
