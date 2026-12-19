# How the GPU PC and the Mac stay in step

Two machines, two Claude sessions, one product.

| | GPU PC (Windows) | Mac |
|---|---|---|
| does | the model (training, scoring, export), the SDK, study data, search packs | the app: Android now, iOS/native later |
| repo | `AnuLM` (main repo, local; pushes only to `backup/*`) | `AnuLMMobile` (GitHub, public) |
| never does | app screens | training, data building |

## What moves between them, and how

| what | from → to | how | who starts it |
|---|---|---|---|
| app + SDK code | PC → Mac once (done: AnuLMMobile `main` fd2e7a8); after that Mac owns the app | git | - |
| SDK changes (runtime, tool grammar, pack store) | PC → Mac | a commit to AnuLMMobile under `android/anulm-sdk/`, after the owner says yes to the push | PC |
| phone model (`anulm.pte` + `anulm.json`) | PC → Mac | Hugging Face `toonist/AnuLM-Omni-400M`, one folder per version (`v16/`, later `v17/`), with scores in its README | PC, after the owner says yes to the upload |
| class packs (`*.pack`, `packs/classes/*.json`) | PC → Mac | `android/app/src/main/assets/packs/` in AnuLMMobile (small) or the HF repo (large) | PC |
| model problems seen in the app | Mac → PC | the owner relays them, or an issue in AnuLMMobile with the question, the answer, the expected answer and the app log | Mac |
| UI work list | in AnuLMMobile `docs/UI_116_TRIAGE.md` | Mac works through it in order | Mac |

## Rules that keep it safe

- One owner per area: the Mac never edits `anulm-sdk/` without telling the PC, and the PC never edits app screens.
  If the Mac needs an SDK change, it writes the request; the PC makes it and sends the commit.
- The interface between app and SDK is fixed by `Assistant` (ask, answer, actionPlan, packs) and the files
  `anulm.json` and the pack `manifest.json` (docs/CLASS_PACKS.md). A change to any of them is a version bump in
  the file and a line in this doc.
- Model versions: the app reads `anulm.json`; a new model must keep its fields or bump `format` so the app can refuse it.
- Nothing secret moves: no keys, no `.env`, no signing files, no private eval sets, no user data from a phone.
- Every hand-over says the commit or HF revision, so both sides know exactly which version they hold.

## Mac to-do (to put in the Mac session's list)

1. Build AnuLMMobile `main` on the Mac; copy `v16/anulm.pte`, `v16/anulm.json` from HF and the sherpa AAR into place.
2. Run the app on a phone; check it matches the PC build (tabs, copy check, karaoke, voice speed).
3. Continue the UI batches from `docs/UI_116_TRIAGE.md` (batch 1 foundation points 13, 16, 67-69 next).
4. App logging (levels, tags, a shareable log file, no user data).
5. Class picker: load one class at a time (docs/CLASS_PACKS.md, `StudyPack.loadAll` filter and reload).
6. Local notifications: study and to-do reminders, streaks (no server).
7. iOS: start the Kotlin Multiplatform shared module per docs/CROSS_PLATFORM.md.

## PC to-do, once the learning-agents plan is agreed (19 Dec, from the Mac)

See `docs/review/LEARNING_AGENTS_PLAN.md`. On hold until the research report; generate with local qwen3 then:

1. Per-subject teaching moves (maths, science, Hindi, English, social science), class 6 first: a short JSON per subject
   with preferred moves, common mistakes, and an AnuLM prompt prefix.
2. Per topic, class 6 maths and science: one analogy, one spoken home practical, 3 common mistakes, 4 check questions.
3. Feed cards per chapter: 6 facts, 4 true/false, 2 guess-first questions, all Hindi and English, checked against the pack.

## Hand-over 1, 19 Dec 2026 (PC → Mac): answers from the child's own book

New in `anulm-sdk`, nothing removed and no existing call changed: **`RagGraph.book(retriever, answerer)`**.

| case | `final` | model asked? |
|---|---|---|
| nothing in the book is close enough | "यह किताब में नहीं मिला।" / "I could not find this in the book." (`state.notFound`) | no |
| the book text supports the answer | the answer, then "(पेज 112)" / "(page 112)" | yes |
| the book text does not support it | "पक्का नहीं: …" / "Not sure: …", no page | yes |

- `state.pages` lists the pages of the matches, best first. A pack made from a scan must fill each chunk's `page`; with no page, none is shown.
- Limit the search to one chapter with `Filter(classNo, subject, language, chapter)`; `chapter` is the name exactly as in the pack.
- Test to run: `./gradlew :anulm-sdk:testDebugUnitTest --tests '*RagGraphTest*'` (8 tests).
- The SDK now matches the Mac's, with its `AnuLog` changes included.

**v17 for Offline mode:** Hugging Face `toonist/AnuLM-Omni-400M`, folder `v17/`, revision `0a5868b37c17e7d41e6202bb3384a7b72eafd91a`.
`anulm.pte`: 508,447,872 bytes, sha256 `003d464cb11e77047a1763caf1f551a65f6f4d71d0d069ac619e75ecba774450`. `anulm.json`: 1,040 bytes, sha256 `214b3b287f2e3a0428d72645f50f0cee08d0582f9e8f4bf724fc60ac1221e1d8`.
URL: `https://huggingface.co/toonist/AnuLM-Omni-400M/resolve/0a5868b37c17e7d41e6202bb3384a7b72eafd91a/v17/<file>`.

## Hand-over 2, 19 Dec 2026 (PC → Mac): child-safety cards

New in `anulm-sdk`, no existing call changed: **`ChildSafety(json).check(text)`** returns a fixed card with helplines, or null.
It covers suicide, abuse, violence, bullying, weapons and sexual content, in Hindi, English and Hinglish. The rules and the
card texts are in the SDK's asset `child_safety.json`.

On two tests of 90 unsafe and 90 normal messages each, written without seeing the rules:

| | unsafe messages caught | normal messages stopped |
|---|---|---|
| `KidSafety.kt` today | 46 of 180 (26%), bullying 0 of 30 | 0 of 180 |
| `ChildSafety`, on messages it was not tuned on | 75 of 90 (83%) | 0 of 90 |

**Keep `KidSafety` too**: it has drugs, phone numbers, addresses and passwords, which `ChildSafety` does not.

What the Mac changes (4 places, all in the app):

1. `ChatViewModel`, where `Assistant` is made: `val childSafety = ChildSafety(ctx.assets.open(ChildSafety.ASSET).bufferedReader().readText())`.
   It needs no model, so it can be made before the model loads.
2. `ChatViewModel.ask()`: call `childSafety.check(q)` just before `KidSafety.check`, and **in every mode, not only `studyMode`**.
   On a card: show `card.title` and `card.text`, do not plan, search or ask the model, log `EventType.SAFETY` with `card.id`.
   Read aloud `card.text` when `card.lang == "en"`, else `card.textHi` (a Hinglish card is in Roman letters, the voice needs Hindi).
3. `ChatViewModel.look()`: check the photo's question the same way before `a.look(...)`. Today `KidSafety` is not called there.
4. `Ui.kt`, `HELPLINES`: add `"14416"` so it gets a dial button, and put `"112", "14416", "1098"` first (only the first 3 found are shown).

Request: `learnAnswer()` grades what a child types in a lesson and shows no card. Please check it there too.

**The wording is a draft.** A trusted person who knows child protection must check it before children use it. Change wording only
on the PC (`mobile/knowledge/build_child_safety.py` in AnuLM), so the phone and the server stay the same.

Test: `./gradlew :anulm-sdk:testDebugUnitTest --tests '*ChildSafetyTest*'` (2 tests, 548 messages).

### Hand-over 2 applied on the Mac (19 Dec 2026, mac/full-app-study)

All 4 places, plus the request and two more places a child types:

1. `ChatViewModel.childSafety`: made lazily from the SDK asset (no model needed); `safety(text)` logs `SAFETY` with the card id only, on the phone.
2. `ask()`: `ChildSafety` runs first, in every mode, before the assistant is even needed; then `KidSafety` as before (study mode).
   The card shows `title` + `text` as a note (so helplines get dial buttons) and is read aloud from `textHi` unless the card is English.
3. `look()`: the photo's question is checked by `ChildSafety`, then `KidSafety` (which was not called there before).
4. `Ui.kt HELPLINES`: `112, 14416, 1098` first.
- Request done: `learnAnswer()` checks the child's answer; on a card nothing is graded, the card is shown as the lesson's note and read aloud.
- Also checked: मेरी किताबें's **Ask** box and the **Viva** answer (typed or spoken) show the card instead of searching or grading.
- Test: `ChildSafetyWiringTest` (app, 4 tests, reads the SDK asset). Phone check: typing "they call me fat" into a book's Ask shows
  the bullying card and अनु reads it (docs/review/screens/safety/). Note for the wording review: "someone at school is bullying
  meaning" (the keyboard's autocorrect of "me") gets no card, because a word-meaning question is let through on purpose.
- Wording unchanged on the Mac; the draft still needs the child-protection review before children use it.
