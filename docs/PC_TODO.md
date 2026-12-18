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
| 2 | ~22:00 -> 00:30 | **Language learning data** for the app: English and Hindi practice for Classes 6-12 (unseen passages with questions, grammar items, letter and essay prompts with model answers, word meanings), written by us with qwen3; Classes 1-5 short readers | yes | set + review; the Mac gets the format in docs/LANGUAGE_PACKS.md |
| 3 | ~00:30 -> 01:30 | Pronunciation: the owed numbers on the speechocean762 test (our score against human scores, word level) | yes | numbers in the pronunciation plan |
| 4 | ~01:30 -> 02:00 | v18 data: fixes for what v17 still gets wrong (study questions taken as "unsupported", Hinglish countdown taken as a reminder or alarm); checked against every eval set | no | data + review |
| 5 | ~02:00 -> 07:00 | v18 adapter training overnight | yes | checkpoint; scored on validation sets in the morning |
| 6 | morning | v18 vs v17 on validation; if v18 wins: export + parity, HF `v18/`, MODEL_VERSIONS.md | yes | row in MODEL_VERSIONS.md |
| beside ✓ | 19:50 | SDK logging `AnuLog` in `anulm-sdk` (levels, tags, a shareable log file, no child data); docs/SDK_LOGGING.md | no | LogTest 8/8, pushed |
| beside | all night | Class 10/12 search packs from the mapped open passages, with CC BY-SA credits | no | packs + manifests |
| beside | all night | Per-class held-out eval sets and PC scores for Classes 6, 10, 12 | small | docs/CLASS_SCORES.md |

Pronunciation step 2 (the phoneme adapter) runs the next night, if CMUdict is approved.

## Waits for the OPPO phone

- v17 install and phone checks; Class 6 accuracy run on the phone; Class 10/12 runs on the phone.

## Waits for the owner's yes

- CMUdict download (about 3.5 MB, public domain / BSD): needed for pronunciation step 2.
- Common Voice Hindi (several GB; Mozilla terms must be accepted by the owner): for Hindi speech tests.
