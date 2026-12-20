# Mac to-do (Android app first, iOS after)

The Mac owns the app; the GPU PC owns the model and the SDK (docs/PC_MAC_SYNC.md). Work happens on branch
`mac/full-app-study`, checked on the `AnuLM_Demo` emulator with screenshots. Model files and the Hindi speech
AAR stay out of git (`android/.gitignore`). Estimates are hours.

## Now (20 Dec 2026)

**The next items, in order, are in [`docs/TODO.md`](TODO.md).** This page is the history and the long plan.

Tester APKs go out about every hour from a tested commit (`android/tools/tester_apk.sh`, list in `apk/CHANGELOG.md`).
The order of the open work is in docs/HANDOVER.md, "Open work".

**First (Pawan, 20 Dec, night), before any new feature but the English word game:**

- [x] Tester APK 0.6.1, README and this list pushed
- [x] The same APK as a GitHub pre-release (`v0.6.1-tester`)
- [x] "Ready to teach children?": **no, not for a child alone** (`docs/READY_CHECK_2026-12-20.md`)
- [x] Safety: strangers online, meetings, secrets, deep sadness, running away, where to get drugs (Pawan's yes, 21 Dec)
- [ ] Chat: the books' answers are now searched too, not only their questions (`AnswerBank.choose`); invented facts are open
- [ ] A try with real children and a teacher's reading of the content (needs people)
- [ ] The check on a real tablet

- [x] Level check, then teaching at the child's level in maths: "मेरी बुनियाद" (0.5.0)
- [x] Word problems in "मेरी बुनियाद": the last two questions of a round, with how to tell which sum it is
- [x] Reading Hindi at the child's level: a check of about 2 minutes, then letters, matras, easy words, joined letters, sentences (बोलो tab)
- [x] The same for reading English: letters, short words, longer words, sentences
- [ ] Hear every spoken word of the reading steps once on a real phone, in both voices
- [x] Talking अनु: the mouth follows the sound of her own voice, she thinks while a sentence is being made, and she is there in hands-free talk and onboarding
- [x] Copy check from a photo: sums on lines and in columns with no question typed, the likely slip named (carry, borrow, table, sign)
- [x] "कॉपी में हल करो": 8 sums at the child's level for the notebook, each found on the photo and checked
- [x] इमला: 6 words said by अनु, written in the notebook, compared by the child; missed words come again
- [ ] The same with a real child's handwriting (needs a page and a person)
- [x] English सीखो: the child's answer said better with the reason in Hindi, stars and sentences to remember, 14 conversations
- [x] The parent's short daily report, read aloud, on the phone, behind the parent's own PIN
- [x] Class 10 maths with the app in English: lessons and practice open in Hindi, the test paper is made from the pack's questions (both were dead ends)
- [x] छूटे हुए सवाल: practice questions got wrong wait on the home page until they are right (`MissedQuestions.kt`)
- [x] आकृतियाँ: names, sides and corners, the coloured part as a fraction, perimeter and area (`Shapes.kt`)
- [x] कहानी सुनो: eight old fables told by अनु with the spoken word lit, three questions and the moral (`Tales.kt`)
- [x] Every question of a game round is read aloud, with a button to hear it again
- [x] What was missed in a dictation or a word game comes first the next time (`WeakWords.kt`)
- [x] "आज का खेल" on the home page and on खेल: the game not played for longest
- [x] Games: सिखाओ गुरुजी को (the child explains, अनु asks about what is missing), रहस्य कहानी (9 stories, each clue a small question), शब्द बनाओ (hear a word, build it from tiles, Hindi and English), पहाड़े (tables 2 to 20: heard as said in class, then asked by tap or voice), घड़ी देखो (full hours, साढ़े/डेढ़/ढाई, सवा/पौने, minutes), कैलेंडर देखो (कल/परसों, months, a month's page), नाप-तौल (units, पाव/डेढ़/ढाई, a ruler and a jug to read), शब्दों का खेल (विलोम, पर्यायवाची, वचन, लिंग, मुहावरे, पहेलियाँ), अंग्रेज़ी शब्दों का खेल (opposites, plurals, a/an, pronouns, the past, riddles), भारत को जानो (capitals, national symbols and days, people, animal homes), दुकान (pay the exact price with notes and coins, then count the change)

## The agreed plan (19 Dec 2026): work in this phase order

Source: Pawan's plan doc "AnuLM Study App — पूरा Plan (19 Dec 2026)" (https://claude.ai/artifact/1e1Ft1CwPVdKvrvZm55UrG).
It replaces the older lists below where they disagree. A phase starts only when the previous phase's gate passes;
no Phase 3 work before Phase 2 is done. PC pushes `pc/sdk-model`, Mac pushes `mac/full-app-study`, never main;
no model or AAR in the repo; handoffs go in docs/PC_MAC_SYNC.md with a version, a commit and a small test.

**Phase 1: fix the base (target ~22 Dec)**
- PC: v18 training (maths word problems: code/tool does the sums, the model only reads the question and calls the tool), RAG fix
  (book/chapter filter, score threshold, "किताब में नहीं मिला", page number under the answer), JSON-schema constrained tool calls, eval harness.
- Mac: the 118 remaining UI issues (docs/review/UI_ISSUES.md), class symbols, splash, v17 offline download switch (done, b511622).
- PC → Mac: v18 in HF `v18/`, a note on SDK API changes. Mac → PC: the errors found on the OPPO.
- Gate: v18 passes the maths word-problem eval set; reasoning 90%+ and tool choice 90%+ (Hindi/Hinglish counted apart).

**Phase 2: "किताब दो, अनु पढ़ाए + quiz" (target ~31 Dec)**
- Class 3–8, Hindi and English.
- Child scans a chapter or gives a PDF → on-device OCR, auto-tag (class, subject, chapter) → अनु teaches at the child's age →
  quiz, hint ladder (a wrong answer gets a hint first, never the answer straight away).
- A 5-minute spoken level check, so a weaker child starts lower.
- अनु avatar v1 (idle, listening, thinking, speaking) and the first A/B of a better voice.
- PC: Class 3–8 KB pack (NCERT topics in our own words, Gurukul), Hindi + English teaching data, OCR + chunking in the SDK, level-check questions.
- Mac: scan/PDF flow, chapter screen, teach + quiz screen, hint ladder, level check UI, avatar v1, voice A/B.
- PC → Mac: KB pack format, `teach()` / `quiz()` SDK calls, voice samples. Mac → PC: flow logs (test phone only).
- Gate: the whole flow runs on the OPPO with no internet; on 3 real chapters (Hindi + English) answers come from the right page.

**Phase 3: the rest of the scope (from January)**
- मेरी किताबें's other utilities: summary, flashcards, mock interview, audio overview.
- Daily plan "चलो आज इस पे बात करते हैं" + topic-wise progress; open-book and topic search.
- Agents per subject, quiz and animation agents; the three memories; skills templates; agents and skills on/off in Settings.
- A symbol per class, LKG–12 generic levels (no CBSE / Bihar Board branding), parents mode (LKG/UKG inside it).
- Class 11–12 data, then more Indian languages. iOS after Android is solid.
- Also from Pawan's call (19 Dec, 08:03 IST, relayed): Android phones **and Android tablets** first (tablet layouts), the
  child's goal setting and a daily diary (on the phone, offline). Fitted into Phase 3; tablet layouts are done (see the table);
  each UI batch is checked on a tablet too where cheap.
- Pawan, 20 Dec (voice): **target only phones and tablets with 4 GB RAM or more** for now; no 2 GB test, no smaller
  model. Keep the focus on tablets as well as phones. Below 4 GB the app is not blocked, only not targeted.
- PC → Mac: agent/skill registry API. Mac → PC: sample skill templates.
- Mac → PC: `assets/anim/engine.html` changed on the Mac (batch 19): words under the buttons (en/hi), a `dark` scene flag, magnet `h`, bigger magnets. Copy it back to the PC engine before the next engine change there.

### Where the Mac stands (19 Dec, 08:10 IST)

| Item | Phase | Status |
|---|---|---|
| v17 offline download switch | 1 | done, tested on the OPPO (b511622) |
| 118 remaining UI issues | 1 | **now**: 230 of 232 fixed (batch 23); the two left are not app code (A21 content in the PC packs, A33 by design); child-safety hand-over 2 applied (ebfc70a), all 19 high fixed |
| 8" and 10" tablet layouts | 3 (asked first) | done 19 Dec: `Adaptive.kt` (width classes 600/840 dp), tabs down the side from 840 dp, content centred at 760 dp (reading) or 960 dp (hubs), grids grow 1.5×/2× without a lone last tile, home in two columns on a wide screen, scene player kept to the screen height. Checked on two emulators (AnuLM_Tab8 1200×1920 @280 dpi = 686 dp, AnuLM_Tab10 @240 dpi = 800 dp), both ways up, and the phone unchanged: `docs/review/screens/tablet/` |
| Child's goals and daily diary | 3 (asked first) | done 19 Dec: **मेरे लक्ष्य** (`Goals.kt`, `GoalsScreen.kt`): the child picks a daily goal of 10, 20 or 30 minutes (none until picked), today's bar and a 7-day strip; only active time on study screens counts (lessons, practice, a word topic, scene, reading, chat, level check), not after 2 minutes without a touch or Anu talking or listening; up to 3 own goals ("by Sunday", "by month end" or no date) with tick, delete and undo; one confetti a day when the goal is met; no countdowns, no "you missed it". **मेरी डायरी** (`Diary.kt`, `DiaryScreen.kt`): one page a day (how it felt: 5 faces; what I learned; what was hard; tomorrow), sentence starters that put the cursor after them, today's study shown above for something to write; only today's page can change, older pages can be read and deleted. The diary stays on the phone and is the child's own: the grown-ups' page shows only "written on N of the last 7 days", with the daily goal, this week's minutes and the open goals. Home: a 🎯 chip (pick a goal / 3/10 min / done) and, after study, a 📔 "write today's diary" chip until the page is written; both are rows on the मेरा tab too. The grown-ups' "clear everything" also clears both. 11 unit tests (`GoalsDiaryTest`); screens in `docs/review/screens/goals/` |
| अनु avatar and effects in Lottie (Rive/Lottie approved by Pawan) | 2-3 | done 19 Dec: अनु is now `assets/lottie/anu.json`, made from code by `android/tools/lottie/make_lottie.py` (same shapes as the drawing), one marker per state: idle, hello, **listen** (hand to the ear, sound arcs; the dock while the mic is open), think, **speak** (the mouth follows the spoken words through a dynamic property; the dock and home card), cheer, oops; every `Anu(mood)` call kept. Effects from the same script: `star.json` (right answer) and `trophy.json` (goals met, chapter done; new `CelebrateKind.TROPHY`). Lite look and reduced motion: one still frame, no effects. OPPO, home idle: 0 janky frames in the warm runs, as with the drawing; APK +0.43 MB library +118 KB JSON. Rive not added: no `.riv` exists and its library is 14 MB (docs/MASCOT.md). `LottieArtTest` (4); screens in `docs/review/screens/anu/`. Debug: `--ez anugallery true` shows every state |
| Class symbols (Class 1 बस्ता, Class 5 साइकिल, Class 10 बड़ा विद्यार्थी…) | 1 | done (7c80516): 🎒 🖍️ 🪁 🌻 🚲 🧭 🔬 🧩 🚀 🧑‍🎓 🧬 🎓, also on home's class pill |
| Splash | 1 | done: अनु on the system splash and the opening, "AnuLM" and "पढ़ो · पूछो · सीखो" (UI_ISSUES A1); अनु there is the Lottie one since 19 Dec |
| अनु avatar v1: talking mouth, glow, listening ring, side dock, home greeting | 2 | built early (19011dc); moved to Lottie with seven states on 19 Dec (row below) |
| मेरी किताबें: PDF / photos / shared PDF → pages → chapters → tags; quiz; ask with page numbers | 2 | first version built early; **20 Dec: teach + quiz on the child's own book**: "अनु से यह भाग पढ़ो" on each part turns its pages into a lesson on the lesson screen (`BookLesson.kt`: a sentence or two at a time from the book, a question on a key word with choices from the part's other key words, hints that name the page, the hint ladder, stars kept with the book); the book quiz crosses out a wrong choice and names the page before it shows the answer. **Camera scanner** (20 Dec): "कैमरे से पन्ने स्कैन करो": the camera app takes a page (no camera permission), अनु reads it at once and lists it, then "अगला पन्ना" or "हो गया: मेरी किताब बनाओ"; each photo deleted after reading. Checked on the emulator up to the camera's empty room; reading a real page by camera needs a person with a book |
| Spoken level check (Phase 2, ~5 min) | 2 | 20 Dec: the maths check takes a spoken answer too ("उत्तर बोलकर बताओ": "बयालीस", "ख", "तीन बटा चार", "दोनों बराबर" pick a choice, `LevelCheck.heard`; what was heard is shown; room noise and silence get "साफ़ सुनाई नहीं दिया"); its result leads into reading aloud (the reading meter), so maths + reading is about 5 minutes; home's card says so until the first check. Checked on the OPPO (the ear on, a quiet desk). Still on our own Class 2–6 maths items: the PC's level-check questions are not in yet |
| Proactive chat ("कुछ भी पूछो") | 2 | 20 Dec (Pawan: "the chat should be proactive"): under the latest study answer, "अनु: आगे क्या करें?" (`NextSteps.kt`). From a class-pack chapter: a short quiz on it, the chapter's next topic, the whole lesson (opened over the chat). Otherwise two of the chat's suggested book questions, turning with each answer. No questions made up for the model: on the OPPO an "explain with an example" chip got a word repeated over and over, and an "example" from a pack returned the same passage. Checked on the OPPO (`docs/review/screens/phase2/chat_next_hi.jpg`) |
| 2 GB phone check | 2 | 20 Dec, `docs/PHONE_CHECK_2GB_2026-12-20.md`: without the model the app fits a 2 GB phone (170–190 MB, no low-memory kills, survives the camera; lite look on by itself). With the model (emulator with SME hidden): chat, quiz and scan ran, app 490–620 MB, about 350 MB left free, 4 background apps stopped by the low-memory killer as it loaded, AnuLM never. Pawan (20 Dec, later): the real 2 GB test is dropped for now; **the stated minimum is a 4 GB RAM phone** (README, store listing, download screen); `android/tools/phone_check/mem_check.sh` stays ready. Found and fixed: a model that crashes while loading took the app down at every start (`ModelGuard.kt`) |
| अनु's own voice (Kokoro) | 2 | 20 Dec (Pawan: "कोकोरो V1 … लेडीज का आवाज", "अभी लगा दो ना दोनों में"): Kokoro v1.0 hf_alpha reads Hindi and English; Settings → किसकी आवाज़: अनु, अनु 2 (hf_beta), फ़ोन की. The phone's voice is the fallback. On the OPPO it is about 3× slower than speech (an answer starts 4–6 s late; repeated lines are kept and play at once); 148 MB of files, copied with adb for now; Apache-2.0. `docs/VOICE_KOKORO.md` |
| New model offer | 2 | 20 Dec (Pawan: "नया मॉडल आ गया … अपग्रेड"): "✨ अनु का नया दिमाग़ आया है" in the chat, the old model answering until the new one is in. From an app update or the manifest's `latest` url (not on HF yet). Checked on the 2 GB emulator. `docs/MODEL_VERSIONS.md` |
| Study notifications | 2 | 20 Dec (Pawan: "पुश नोटिफिकेशन"): on-phone only, no server. The study reminder's hour is the child's (4, 5 or 7 pm) and its note carries the streak ("🔥 3 दिन से लगातार!") or the nearest goal ("🎯 … (कल)"). Checked on the 2 GB emulator (`--es studynote 1`) |
| Summary and viva (mock interview) on a book | 3 | a rules-only first cut came with the books screen before the plan arrived; no further work until Phase 3 |
| Voice A/B (neural Hindi TTS evaluation) | 2 | evaluation done (docs/VOICE_TTS_EVAL.md, samples in docs/review/voice_samples/index.html): Supertonic 3 int8 leads (Hindi WER 1.3%, 129 MB, ~450 MB RAM, phone speed borderline); needs Pawan's ear, a licence check (OpenRAIL-M) and a 15-min speed test on the OPPO before wiring in Phase 2 |
| FSRS spaced repetition (Review.kt) | 3 (daily plan) | built 18–19 Dec before the plan (3cd147a) |

## Done (18 Dec 2026)

- [x] Full app from `main`; builds without the speech AAR (`src/nosherpa`) and with it (`app/libs`, git-ignored).
- [x] Class picker 1-12 (`ClassGrid`: onboarding, Settings, home sheet); "soon" for classes without packs.
- [x] On-device event log `:anulm-study` (no question/answer text) and Settings › Activity on this phone.
- [x] Home class switcher pill; "coming soon" card offers "change class".
- [x] v16 model and AAR from HF `toonist/AnuLM-Omni-400M` cb223ac/v16, sha256 checked.

## Next, in order

| # | task | UI point | est. |
|---|---|---|---|
| 1 ✓ | Lighter home: drop the English and tasks cards that repeat the बोलो / मेरा tabs; continue card first | 16 | 1 |
| 2 ✓ | One-tap Home on deep screens (chapter, learn, practice); chapter and learn headers already carry the subject › chapter line | 13, 14 | 2 |
| 3 ✓ | Respect the phone's "remove animations" setting | 100 | 1 |
| 4 ✓ | Even maths digits (tabular figures) in sums, marks and progress | 73 | 1 |
| 5 ✓ | Plain "phone is full" message instead of an exception name | 85 | 1 |
| 6 ✓ | Streak with one rest day a week (56). Daily goal (57) waits: today's lesson is review → learn → quiz, so "N steps" needs a design choice first | 56, 57 | 3 |
| 7 ✓ | Daily study reminder, default 5 pm, off switch in Settings (no new permission) | 62 | 2 |
| 8 ✓ | Load only the chosen class's packs; reload on class change without reloading the model (unit-tested; the reload with the model loaded waits for the phone) | CLASS_PACKS §5 | 3 |
| 9 ✓ | App logging (docs/LOGGING.md; Share on the activity screen): levels, tags, a shareable log file with no child data; document every tag | PC_MAC_SYNC 4 | 2 |
| 10 ✓ | Class 6 demo pass (Learn and Practice now work without the model): every Class 6 screen in Hindi and English, screenshots in `docs/demo_class6/` | demo | 2 |
| 11 ✓ | Font sizes down to the 5 type roles; corner tokens (20 Dec: `Tokens.kt` `Corner` and `Glyph`; spacing stays on the 4 dp grid, see UI_116_TRIAGE 68) | 67, 68 | 3 |
| 12 ✓ | Contrast audit of white text on subject colours, fixes (done in the UI_ISSUES B-items) | 69 | 1 |
| 13 | Hindi speech: check the sherpa ear end to end once a phone is attached (emulator has no SME-safe runtime, see below) | - | 1 |
| 14 | iOS: Kotlin Multiplatform shared module plan per docs/CROSS_PLATFORM.md (only after Android is done) | - | later |

## Night plan (18-19 Dec), in this order, without stopping between tasks

Pawan, 18 Dec 19:35: add language learning to the app; plan the whole night and keep going. Upload, deploy,
money and pushes to `main` still wait for his yes; pushing `mac/full-app-study` is allowed.

| # | task | est. |
|---|---|---|
| L1 ✓ | Word lists of our own (`assets/words_en_v1.json`): 10 topics x 8 words, Hindi ↔ English, an example sentence each | 1.5 |
| L2 ✓ | `Words.kt`: units, a quiz from a unit (Hindi→English and English→Hindi, 3 choices from the same unit), stars kept per unit; unit tests | 1.5 |
| L3 ✓ | "शब्द सीखो" screen: unit grid with stars, a card per word (hear it with the phone's voice), choices, feedback, end of unit | 2 |
| L4 ✓ | The बोलो tab becomes "भाषा सीखो": words, speaking, conversations, word of the day; works without the model | 1.5 |
| L5 ✓ | Events for words (unit opened, unit finished), screenshots in Hindi and English, docs | 1 |
| 11, 12 | Type roles and tokens; contrast audit (above) | 4 |
| - | Every 2-3 tasks: all unit tests, build, emulator check, commit, push the branch, progress note | - |

## UI first (Pawan, 18 Dec 20:35): effects for children, splash, tour

- [x] Bottom tab bar checked on the phone: four tabs, पढ़ो · जाँचो · भाषा · मेरा; kept as it is ("ऐसे ही रहने दो").
- [x] 2.5D (`Depth.kt`): every card tilts toward the finger and springs back; subject, hero and today cards lifted on a
      shadow of their own colour; pictures on cards float in layers. Off with "Remove animations".
- [x] Opening (`Welcome.kt` AppSplash): the अ tile drops in and swings round in depth, circles drift behind; 1.1-2.2 s,
      once per cold start; the system splash is the same indigo, so there is no flash.
- [x] First-run tour (`Welcome.kt` KidTour): one page per tab, tiles that turn in depth as the page is swiped; once after
      onboarding, again from Settings › ऐप का टूर.
- [x] Checked on the OPPO (4 GB, debug build): home scroll 2.8 % janky frames, median 9 ms.
- [x] UI 116 batch items in order (type roles and tokens, contrast), a moving mascot on empty and done screens,
      gentle sounds for right/wrong (no new permission): 20 Dec, `Tokens.kt`, `Sounds.kt`, docs/MASCOT.md.

## Research order to 1 Jan (research doc "AnuLM स्टडी ऐप को वर्ल्ड-क्लास बनाने की रिसर्च")

- [x] 1 Hint first, answer later: sums in the chat (HintFirst.kt). Next: the copy check shows the wrong line first.
- [x] 5 Guardrails, first layer (KidSafety.kt). Next: a second check on answers, a growing test set of risky questions.
- [x] 3 Skill mastery (Mastery.kt): one skill per topic and per word topic, BKT estimate, पक्का after three right in a row; shown per chapter. Next: the context graph reads it (with 9).
- [x] Plan by talking first (StudyPlan.kt): "मेरा प्लान बनाओ" in the chat asks hard subject, minutes, exam; makes a 7-day plan from progress and the skill map; saved with the facts.
- [x] 2 Teach at the child's level, first form (LevelCheck.kt): a maths check Classes 2-6 (15 own questions, read aloud, tap to answer), staircase from two below the class, level and first missed skill saved; the plan puts that skill first each day. Missing: practice content for the basics (Class 2-5), Hindi and other subjects, answers by voice.
- [x] 9 Parents' section (ParentsScreen.kt): behind a times-table check, the context map (child, subjects with skill levels, maths level, plan, notes, words), then each part to see, add, change or remove, sizes of what is on the phone, and clear all; data on the phone only. Missing: removing downloads from here, the model reading parents' notes (needs the PC's prompt), a parent's own PIN.
- [x] 10 Our own mascot अनु (Anu.kt, drawn in code: hello, think, oops, cheer) in onboarding, the chat, the hint card and the level result; the lite look (Lite.kt: no motion or shadows, auto under 2.5 GB, Settings › चमक-दमक). OPPO: 0 janky frames full, 0 frames drawn idle in lite (docs/MASCOT.md). Lottie since 19 Dec (`anu.json` from code, seven states); Rive waits for a designer's `.riv`.
- [x] 7 Reading-speed meter (ReadingMeter.kt, ReadingScreen.kt; भाषा tab › पढ़ने की रफ़्तार): our own Hindi stories for Classes 1-4+, up to a minute read aloud, the Hindi ear (no model needed), words right per minute against NIPUN Bharat (45 in Class 2, 60 in Class 3), words heard differently underlined, last results as bars and in the parents' section. OPPO with recorded Hindi readings: 55 and 151 a minute. Missing: a child reading into the phone's mic (needs a person), English passages, comprehension questions after the story.

## Review of 19 Dec (docs/review/APP_REVIEW_2026-12-19.md)

- [x] Every screen screenshotted on the OPPO and checked; top 5 fixes done and checked on the phone (182d4a5).
- [ ] Chapter numbers skip in the Class 6 demo packs (science 1 and 6, maths 3 missing): content, for the PC's packs.
- [x] Plan as a card in the chat (PlanCard.kt): today coloured, each task with its icon and chapter name. Next: tap a line to open it.

## Needs Pawan (left undone on purpose)
- **Voice (docs/VOICE_TTS_EVAL.md):** pick by ear in docs/review/voice_samples/index.html (blind mode). Supertonic 3's
  weights are OpenRAIL-M: commercial use allowed, but its use rules (say the voice is machine-made, no harm to minors)
  must go into the app's terms with the licence text; a quick legal check is advised. +129 MB download. Its English is
  not Indian-accented.

- Copy check with a real child's handwriting and the camera; reading meter with a child at the phone's mic.
- NIPUN Bharat targets (45 / 60 words a minute) to be checked against the official document.
- Daily goal (decided on the Mac, 19 Dec, for Pawan to overrule): minutes, not lessons (a lesson's steps vary in length); the child
  picks 10/20/30, and there is no goal until they do. The diary is private to the child; the grown-ups see only how many days.
- Any new Gradle dependency (screenshot tests) or permission. Lottie was added 19 Dec (approved); Rive only once a designer delivers a `.riv` (the Rive paid-plan question in the plan doc is still Pawan's).
- Merging `mac/full-app-study` to `main`, any upload, release or deploy.

- Model download switched to v17 on 19 Dec (Pawan's yes): `assets/model_manifest.json`, docs/MODEL_VERSIONS.md.
- Pooled analytics across children (which teaching method works per topic): designed in `docs/review/LEARNING_AGENTS_PLAN.md`, nothing leaves the phone without Pawan's yes and a privacy note.
- Swipe feed, tutor, subject/test agents, learning profile: on hold until the research report (Pawan, 19 Dec: "सोचो ना, लगो नहीं").

## Waits for the OPPO phone

The emulator on this Mac (Apple M5) cannot run the model: ExecuTorch takes its SME path (`rdsvl`) because the
guest CPU reports SME, and the emulator faults on it (SIGILL in `AnuLMEngine.<init>`). Real phones are not affected.

- [x] Install the debug APK, push v17 (was v16) `anulm.pte` + `anulm.json`, check the model loads and answers (Class 6 questions in Hindi and English).
- [x] Change class with the model loaded: logcat `study packs for class N` shows only that class's packs, answers come from them.
- [x] Chat answer mode (Pawan, 20 Dec): the child picks "किताब + मेरी जानकारी" (default) or "सिर्फ़ किताब से" on the empty chat; book only says "यह किताब में नहीं मिला।" with a one-question "अनु, अपनी तरफ़ से बताओ" (docs/PHONE_CHECK_2026-12-20.md). The SDK's page numbers wait for packs with pages.
- [x] 20 Dec OPPO run of the new look, goals and diary, अनु in Lottie, sounds and the Class 6 demo path: passed, one practice bug fixed (docs/PHONE_CHECK_2026-12-20.md).
- [x] Hindi ear (sherpa) works, 0.25 s a clip (docs/PHONE_CHECK_2026-12-18.md). Still to do with a person: hands-free voice; copy check with the camera; read-aloud karaoke; voice speed.
- [ ] Start-up time and memory of a release build; compare with the PC's phone checks in docs/MODEL_VERSIONS.md.
- [x] Two unit tests failed on `main` too (`ChatDiaryTest.byDayAndByTopic`, `StudyMemoryTest.diaryByDay`): the JVM's `\b` and Devanagari; fixed 19 Dec (c559e6c).

## Engagement research build plan (18 steps, Doc "AnuLM study app: engagement research"), 19 Dec

| Step | What | Status |
|---|---|---|
| 1 | Data layer (Room `StudyDb`) | Not started. Needs a new dependency (Room); today the same data sits in prefs and JSON files |
| 2 | Profiles and resume | Partly: one profile; a lesson resumes where it stopped |
| 3 | Learner model | Partly: BKT mastery (`Mastery.kt`); Elo/θ not yet |
| 4 | Scheduler (FSRS) | **Done**: `Review.kt`, wired to lessons, words and today's plan |
| 5–6 | Tactic bandit, orchestrator | Not started |
| 7 | Placement down to Class 2–5 | Next: maths level check today starts at Class 2 items, so the ASER ladder is to be extended |
| 8–9 | 8-card pack, predict-then-reveal | Predict-then-reveal partly (पहले अंदाज़ा लगाओ) |
| 10 | Parametric scenes | Not started |
| 11 | Verifier and hint ladder | Partly: `HintFirst` for sums, `Learn.judge`; **ladder done 20 Dec** (`HintLadder.kt`): the step's hint, then a narrower clue (wrong choices crossed out, the first letter "प्र…", bigger/smaller for a number, one word a long answer must have), only then the answer |
| 12 | अनु को सिखाओ | Not started |
| 13 | पढ़ो साथी | Partly: reading meter |
| 14 | Rewards | Not started |
| 15 | Session cap | Not started |
| 16 | Parent section | Partly: बड़ों के लिए; nightly voice summary next |
| 17 | Events | Partly: anulm-study event log |
| 18 | Device test | Not started |

Needs Pawan:
- ~~The plan's rule "no network permission in the app" conflicts with the Offline-mode model download.~~ Decided 19 Dec (plan doc): INTERNET stays, for downloads only (model, voices, ASR, knowledge packs, open books); a child's data never leaves the phone. Written in README §9 and docs/PRODUCTION.md.
