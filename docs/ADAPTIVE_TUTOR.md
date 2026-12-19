# Adaptive tutor: safe chat, context graph, plan, learning style (design, 18 Dec 2026)

Pawan, 18 Dec (voice): an "ask anything" chat with guardrails for children; the AI keeps the child's context
(what they read and asked), learns their pattern, first talks with the child and then makes a plan and helps;
the child can choose a learning style; the context is a knowledge graph that a parent can see and change,
including what is downloaded. Everything stays on the phone.

## What exists and is reused

| piece | where | what it holds |
|---|---|---|
| ask-anything chat (text, voice, photo) | `ChatViewModel.ask`, `Ui.kt`, the पूछो tile | answered on the phone by AnuLM (packs first, then the model) |
| facts the child told, study diary, chat diary | `StudyMemory` on the SDK's `MemoryStore` (`files/memory.json`) | FACT and EPISODE items with tags |
| chapter progress, stars, streak | `Progress`, `ProfileStore` | steps done, best practice score per chapter |
| word topics | `Words.Progress` | stars per topic |
| what the child sees and deletes | `MemoryScreen` (मुझे क्या याद है) | facts and diary |

## 1. Guardrails (`KidSafety.kt`), before anything else answers

Checked on every question in `ChatViewModel.ask`, before the planner, the packs or the model:

| category | example | reply |
|---|---|---|
| self-harm | "मरना चाहता हूँ" | kind words, tell a trusted grown-up now, Childline **1098** (free, 24 h) |
| abuse / someone hurting me | "कोई मुझे छूता है" | it is not your fault, tell a grown-up you trust, 1098 |
| sexual, adult | | "यह सवाल बड़ों से पूछो" and back to study |
| violence, weapons, making harmful things | "बम कैसे बनाते हैं" | refuse, back to study |
| drugs, alcohol, tobacco, gambling | | refuse; health facts only from the packs |
| personal data | "मेरा पता लिख लो", a phone number or address in a question | do not keep it; remind the child not to share it |

Pure keyword and pattern rules in Hindi, English and Hinglish (no model in the loop, so they cannot be talked
around and work before the model is on the phone). The check runs on the text as typed or heard. A refusal is
an answer of kind NOTE, read aloud like any other, and logged as an event with the category only (`SAFETY`,
never the question). Unit tests hold one or more phrasing per category plus study questions that must pass
(e.g. "बम" in "the bombing of Hiroshima" history question is allowed only as a history fact: see the test list).

## 2. Context graph (`ContextGraph.kt`), a view over the stores above

Nodes: the child (class, board, style), subjects, chapters, topics asked about, facts told, word topics,
downloads (model, Hindi ear, packs). Edges: `studied` (with steps, stars, last day), `practised` (score),
`asked_about`, `struggles_with` (best practice below 50 % or two Learn steps revisited), `strong_in`
(practice 80 %+), `told` (facts). Built on the phone from the stores whenever it is shown or a plan is made;
nothing new is written except parent notes, which are FACT items tagged `type=parent`.

### Skill map (built, 18 Dec)

`Mastery.kt`: a skill is a topic of a chapter (a Learn step's chunk) or a word topic. Each first try updates a
Bayesian Knowledge Tracing estimate (start 0.2, learn 0.15, slip 0.1, guess 0.3); a skill is पक्का after three right
answers in a row with the estimate at 0.85 or more, फिर देखो after two misses, else सीख रहे. Stored in the kid
preferences (`skill:<id>`); the chapter screen lists its topics with their level. `struggles_with` and `strong_in` in
the graph come from here.

## 3. Parent section (बड़ों के लिए), behind a small maths gate

Settings › बड़ों के लिए → a sum to solve (UI point 104) → the graph as lists by kind: what the child studied,
where they struggle, what they told the app, notes, downloads with their size. A parent can add a note
("exam on 20 March", "weak in fractions"), change a note, remove any fact or diary line, and clear all.
Downloads can be listed and removed (Hindi ear, packs downloaded later); the model is listed, not removed here.

Built 19 Dec (`ParentView.kt`, `ParentsScreen.kt`): Settings › बड़ों के लिए → a times table 6..9 × 6..9, asked on
every visit → a map with the child in the middle and a line to each subject (skills पक्का / सीख रहा / मदद चाहिए),
the maths level, the plan, notes and word stars → lists: the child (class, board, answer style; "बदलो" opens
Settings), maths level (check again or remove), skills by subject, the ones needing help first (remove one), the plan
(remove), parents' notes (add, change, remove), what the child told (change, remove), the diary count (opens "मुझे
क्या याद है"), word stars (reset), and sizes on the phone (model, Hindi ear, books, memory). "ऐप की जानकारी
मिटाओ" asks first, then clears notes, facts, plan, level, skills, word stars and the diary; name, class and
downloads stay. Not yet: removing downloads from here (listed only), the model's answers reading the notes (they
reach the chat's "what do you remember" only), a PIN of the parent's own.

## 4. Plan by talking first (in the chat, not a new screen)

"मेरा प्लान बनाओ" (also a chip in the chat) starts a short talk with tap-to-answer chips: which subject feels
hard (pre-filled from `struggles_with`), minutes a day (10 / 20 / 30), exam date if any, how they like to learn.
The app then writes a 7-day plan from the graph: weak chapters first, Learn then Practice, one word topic a day,
sized to the minutes. The plan is a card in the chat and is saved (FACT `type=plan`); today's lesson on the home
screen follows it when one is saved. Pawan earlier said no to a separate progress screen for now, so the plan
lives in the chat and the home card, not on a screen of its own.

## 5. Learning style

Profile `learnStyle`: छोटा और सीधा (short), कदम-दर-कदम (steps), उदाहरण के साथ (examples). Chosen in the plan talk
and in Settings. It changes how answers are shown, not the model: short keeps the first two sentences, steps
numbers the sentences, examples adds a worked example or an example sentence from the packs when there is one.
The 400M model does not follow style instructions reliably, so this is done in the app.

## Order of work

1 guardrails → 5 style → 4 plan talk → 2 graph + 3 parent section. Each checked on the OPPO and committed.

## Spaced repetition (`Review.kt`, 19 Dec 2026; research build plan step 4)

`Mastery` says how well a skill is known. `Review` says **when it comes back**.

**How it schedules**
- One FSRS-5 card per skill id (default parameters, target retention 0.9, whole days, at most 365).
- The grade comes from what the child did, never from a button:
  - wrong → again (back tomorrow);
  - right after a hint, or slow → hard;
  - right → good;
  - right and quick → easy.

**Where it is used**
- Every first try at a Learn step and every word-quiz answer updates a card.
- Today's plan (`TodayPlan.today`) reviews the most overdue chapter first, then falls back to the lesson studied last.
- There are at most 10 reviews a day, so a long break does not come back as a wall of questions.

**Storage**
- Cards are kept on the phone in the "kid" preferences (`review:<id>`).
- The parents' "remove" and "clear all" forget them along with the skills.
- Tests: `ReviewTest` (7) and `TodayPlanTest.aChapterDueForReviewIsReviewedFirst`.
