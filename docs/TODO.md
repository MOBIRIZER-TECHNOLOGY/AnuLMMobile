# TODO: what to do next

For a developer or an AI assistant told only "do the next item". Take the first open item, finish it, tick it, push. The long
history and the plan by phases are in `docs/MAC_TODO.md`; the state of the app is in `docs/HANDOVER.md`.

## For every item

```
cd android
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
sh ./gradlew --offline -q :app:testDebugUnitTest :app:assembleDebug      # all tests must pass
python3 tools/e2e/run.py --apk app/build/outputs/apk/debug/app-debug.apk --out ../docs/E2E_AUTO.md   # a phone with the model, unlocked
cd .. && zsh android/tools/tester_apk.sh "what is new, in Hindi"                                     # raise the version and commit first
```

- The answer check has no model as its judge: expected words, exact numbers, exact tools (`android/tools/e2e/questions.jsonl`). Never write a
  rule for a question of part `held`: it is there to show whether a change helps questions nobody looked at.
- With each change: this list, `README.md` when something moved, `docs/DEMO_CHECKLIST.md` when a demo step changed.

## Approvals (Pawan, 20 Dec 2026): do not ask again

| Approved | Not approved: ask first |
|---|---|
| Push to `mac/full-app-study` | Push or merge to `main` |
| A tester APK about every hour from a tested commit, in `apk/` | Any upload to a store |
| The GitHub pre-release of 0.6.1 (public) | Another public release or an announcement |
| Rive and Lottie | Paid services |
| Public model downloads from `toonist/AnuLM-Omni-400M`; अनु's own voice first, the phone's voice until it is there | Models or the AAR in git |
| Tests without a language model as judge | Changes to the safety lines (`KidSafety.kt`, `child_safety.json`) |
| The English word game may go on | Any other new feature: first what exists must work, then accuracy |

## The night's work (Pawan, 22 Dec 2026: "कुछ ऐसा बना डालो जो हमें अब कोई ज़रूरत ना पड़े रात में जगने का")

Runs with no one awake. Gives no new approvals: what needed a yes still does. Stuck on Pawan → note it here, go to the next.

| Needs no one | Needs Pawan: ask before he sleeps, else hold for the morning |
|---|---|
| The items below on the Mac: code, tests, pushes to `mac/full-app-study` | The OPPO left unlocked on its charger (it is never unlocked for him). "Stay awake" is his to switch on: adb may not change it on this OPPO (ColorOS refuses WRITE_SECURE_SETTINGS, 22 Dec) |
| Phone checks while the OPPO is unlocked: `chapters.py --quiet` at night (no sound), `run.py`, `voiceq.py` | A sound check at night |
| The 1,000-question set, when it is on this Mac outside the repo: `run.py --questions <path>` | Where that file is, if not said |
| Notes of what was found, in this file | Choices left open (the morning questions below) |
| | The OPPO dropped off USB on 22 Dec ~18:30 (adb sees no phone): the cable or the port; not tried again from here |

### Questions for Pawan, morning of 23 Dec 2026

1. The PC's 1,000 class 6 questions: not on this Mac yet. Where will the file be (outside the repo)?
3. English spoken questions take ~7 s, 4.7 s of it the main model hearing English. A small English ear would be a new download:
   yes or no?
4. May spoken checks (they play sound) run at night?
   Heard on the OPPO 22 Dec 22:10 (0.6.4): with "auto" the phone's own voice reads (Kokoro takes 2.6 s per second of speech
   here, so auto picks the phone voice by design). With अनु's voice picked, Kokoro read both: each first sentence (~2.4 s of
   speech) took 7.5 s (Hindi) and 8.6 s (English) to make, so the first sound comes ~11 s (Hindi) and ~17 s (English) after
   the question; voiceq's "first_sound" counts from when the speaking starts, not the audio: **fixed 23 Dec** (Speaker.soundAt,
   when audio comes out; not yet measured on the phone). Also "hello how are
   you" (English, spoken) got "not in the book": a greeting should be answered. **Done 23 Dec** (`SmallTalk`: a message that is
   only a greeting, "how are you", thanks or bye gets a short fixed reply; anything more goes on as a question).
   Voice test, OPPO 22 Dec 22:10-22:50 (voice.py, silent, 14 sentences; the ears write back what each voice said): Kokoro makes
   a second of speech in 2.65-2.9 s, the phone's voice in 0.17 s; words heard wrong: Kokoro Hindi 4%, English 13%; phone voice
   Hindi 6%, English 21%. Played aloud in the app: Kokoro's later sentences came 3-9 s after the one before ended (gaps); the
   phone voice starts at once. **Pawan's choice for now: the phone's voice on this OPPO** (set 22:45, `voice=phone`); Kokoro
   stays in the app and the default stays "auto". The phone voices used are on the phone (hi-in-x-hia-local, en-gb-x-gba-local):
   the app takes only voices that need no network (`Speaker`, `isNetworkConnectionRequired`); not tried with the network off.
   A phone with no offline Hindi voice shows how to install one (Settings › Text-to-speech). Not judged here: how natural each
   voice sounds (a human ear).
   **Every offline Google voice on the OPPO, 23 Dec 01:26** (voice.py, silent; same 8 Hindi and 6 English sentences; a girl's or
   a man's voice by its median pitch, as अनु speaks as a girl; UK voices only, as the app writes and speaks UK English):

   | Voice | Pitch | Words heard wrong | Make 1 s of speech |
   |---|---|---|---|
   | hi-in-x-hia (now) | 238 Hz, girl | 3 of 47 (6%) | 0.16 s |
   | hi-in-x-hic | 258 Hz, girl | 6 of 47 (13%) | 0.16 s |
   | hi-in-x-hid | 138 Hz, man | 3 of 47 (6%) | 0.19 s |
   | hi-in-x-hie | 173 Hz, in between | 1 of 47 (2%) | 0.17 s |
   | en-gb-x-gba (now) | 218 Hz, girl | 8 of 39 (21%) | 0.13 s |
   | en-gb-x-gbc | 194 Hz, girl | 3 of 39 (8%) | 0.13 s |
   | en-gb-x-gbg | 229 Hz, girl | 3 of 39 (8%) | 0.12 s |
   | en-gb-x-gbb | 140 Hz, man | 4 of 39 (10%) | 0.14 s |
   | en-gb-x-gbd | 109 Hz, man | 3 of 39 (8%) | 0.12 s |
   | en-gb-x-rjs | 124 Hz, man | 9 of 39 (23%) | 0.12 s |

   Our pick, not set (the setting stays the phone's current voice): **English en-gb-x-gbg** (a girl's voice, as clear to the
   ear as the best, much clearer than gba). **Hindi: keep hia**; hie was heard best but its pitch could be a woman's or a man's,
   so a person should listen to it first. The sentence sets are small (1-5 words apart is near the noise). The app cannot pick
   a named phone voice yet (Speaker takes the engine's first offline en-GB/hi voice): a setting for it would be new work.
   **Added 23 Dec (Pawan said yes on the call):** Settings › "अनु की आवाज़ और जवाब", under "किसकी आवाज़", while the phone's voice
   reads: "हिंदी के लिए फ़ोन की आवाज़" and "English के लिए फ़ोन की आवाज़", each voice with ▶ to hear it; a tap picks it. "ऐप ख़ुद
   चुने" (as before) stays until he picks (`PhoneVoices.kt`, Profile `phone_voice_hi/en`).
5. ~190 class 6 words were added to the English-Hindi list by us: who checks them (a teacher)?
6. "Not in the book: say so, don't guess" (on the call, 22 Dec): checked in the code: typed, spoken and live voice all go through
   `Assistant.answer` with book only on by default, which never lets the model guess. Three places still let the model answer,
   each by the child's own choice or for sums: the chat's "किताब + मेरी जानकारी" switch (Pawan's choice of 20 Dec), the button
   "अनु से अपनी तरफ़ से पूछो" under a "not in the book", and word problems (the model picks the numbers, the calculator adds;
   14 of 14 right on the OPPO). Keep these, or take any away?
7. 22 Dec 21:56: the OPPO had "Debug GPU overdraw" on (the screen tinted green and maroon); turned off from the Mac
   (`debug.hwui.overdraw`), nothing else changed.

### The night of 22-23 Dec on the OPPO (0.6.4 + dc17b71, silent)

- Typed answers (run.py, 01:20): book 27/29, held 44/48, sum 14/14, tool 21/21, fresh 41/43, story 9/10; every floor passed;
  median 1.1 s, slowest 3.3 s. Misses: sci7 (tea; the book lacks it), out1 (Bihar; fair "not in the book"), h04 (water
  freezing got the salt-and-sand passage), h05, h11 ("not in the book"), h39 (eat → ate: the verb lesson, no "ate"), f40
  (लड़का → लड़के: the gender lesson), f41 (letters' kinds: a वर्ण passage), st7 (the kite story without "bamboo/stick").
  Why (AppAnswersTest path, 23 Dec): h39 the Hindi question takes the English verb passage (c6eng_en_04_01); "eat से ate" is
  only in the Hindi lesson's step. h04 takes the salt-and-sand passage; "पानी जमकर बर्फ़ बन जाएगा" is in a bank row on
  temperature. f40: the वचन passage (कपड़ा → कपड़े), no line with लड़के: a Hindi plural rule in code would answer it. f41: the
  formal/informal letter line is only in a lesson step's explanation. Tried: adding a passage's lesson-step lines to the
  sentences picked: book 24 → 23, held 41 → 39, h39 still wrong; not kept.
- Chapter screens, all 61 chapters twice (class 10 set, then class 6 set): open, learn, paper and progress 61/61 both times.
  Found and fixed (23 Dec):
  - **Class 10 chapter 14 (प्रायिकता) practice closed the app (ANR)**: the practice set is made on the screen's thread and
    `Learn.distractors` ran the word regex again for every key word of every chunk. Now each chunk's words are read once
    (0.13 s → 4 ms on the Mac); `PracticeSpeedTest` keeps every chapter's set under 0.1 s.
  - **A chapter of another class: "सिर्फ़ यह अध्याय" opened the free chat** (class 6 chapters on a class 10 phone, and the other
    way; chat 14/61 and 47/61): nothing read that class's book for the chat. The chat now asks for it as NeedsPack does.
  - Practice "did not open" on 9-13 class 10 chapters: the set came just after the script's 10 s (another class's book is read
    first); the script now waits 25 s.
  - Rechecked 23 Dec ~02:20, class 10 on the class 6 phone with the fixes: all 14 chapters 14/14 in every part, no crash.

- **31 Dec 2026, two switches, both off by default (d901118):** `calc_steps` in anulm.json (unset: as `toolcall`) and the debug
  extra `calcsteps` (run.py --calcsteps on|off|file) for the PC's calculator model; the PC's reader file `anulm_reader.pte` beside the
  model, ReaderFile in the SDK (its kit's PointerReader.kt, renamed), by the debug extra `reader` (run.py --reader off|judge|span).
  App side for a calc model: none beyond the file and `"calc_steps": true`, if it writes "<<expr=" as calc_steps.py; another format
  is about half a day (CalcSteps.kt and its tests). Reader file: emulator results in DEMO_CHECKLIST (refuses too often, like v31r's
  own reader); the OPPO run (speed, memory) waits for the phone. golden.json and phone_check.json are not on the Mac: the PC's
  golden test is skipped until they come by hand.

## Open, in this order

1. **Right answers from the books**
   - Goal: every `book` and `held` question right. Without the model 54 of 77 are (`BookAnswersTest`).
   - Files: `AnswerBank.kt` (`choose`, `lookup`), `Assistant.kt` (`fromPack`), `MathFacts.kt`.
   - Open cases: choice questions ("primary, secondary or tertiary?"), "चाय से पत्ती", Hinglish questions on Hindi passages.
   - The PC's order is used (Pawan, 21 Dec): `AnswerBank.choose` / `lookup` before it, or after a sure passage even with every word in the
     row's own question, let more uncovered questions through on the PC's 160 (25 -> 21 of 30) for +2 of 77 here. mat7 and soc3 need it.
   - `BookSearch.sure` (the PC's rule) calls a wrong passage sure: "पेड़ को पानी क्यों चाहिए?" -> विलोम शब्द; "Why did the rat run away
     from the cat?" -> idioms, shown "From your book" (OPPO, 21 Dec). For the PC with these examples.
   - Done when: the numbers in `docs/E2E_AUTO.md` go up and no part goes down; then raise `tools/e2e/floors.json` to them.
   - 22 Dec night (1a61055, ef4252d): a weighted accept (rare words count more), a sure passage over a bank row that misses a
     word of the question, Latin stop words ("an", "the") kept in Hindi questions. Measured without the model by `AppAnswersTest`
     (`android/app/build/app_answers.md`), which may not go down: book 22 -> 24 of 29, held 36 -> 41 of 48, PC 160 covered 62 -> 63
     (words) and 65 -> 66 (meaning search). Tried and dropped, each measured: keeping the matras (worse everywhere), a weighted-only
     accept (worse), `sure` needing every word (PC covered 62 -> 43).
   - On the OPPO (`run.py`, typed, meaning search downloaded through the app): 0.6.3's build (b9b3ea8) book 25, held 42, sum 14,
     tool 21, fresh 40 of 43; 0.6.4 (67878fe) book 27, held 44, sum 14, tool 21, fresh 40. Keyword-only, b9b3ea8 had book 24, held 39.
     `floors.json` holds the 0.6.3 numbers. Left: answers the model makes up when the books have nothing close (sci7 "चाय से पत्ती",
     h05, h11, out2, f43 telephone) and passages of the wrong topic (h04, h39, f40, f41).
   - 22 Dec morning, today's build (book only), OPPO typed: book 27, held 44, sum 14, tool 21, fresh 41; `floors.json` raised to
     these. Wrong topic still: h04 (the book has "पानी जमकर बर्फ़ बनने पर…" in a bank row and "ठोस (बर्फ़)" in the passage on water;
     the search takes salt and sand on पानी + बनता), f40 (बहुवचन is only in the English pack's grammar rows; the लिंग passage is
     taken), h39. Tried and dropped: "sure" only with the question's rarest book word in the passage (h04 honest, but book 24 -> 22,
     heard right 18 -> 16).
   - The plan's Sunday 27 Dec goals, measured 24 Dec (`HinglishSearchTest`, the PC's 160): the right passage in the top three for
     the 24 covered Hinglish questions: 19 by words alone, 23 with meaning search (goal 19: met; "petrol banne mein kitna samay" is the
     one left). A passage shown as the answer for the 80 uncovered: 27 by words, 19 with meaning search (goal at most 15, no right answer
     lost): started 25 Dec on Pawan's yes. `BookSearch.answering` looks a second time (a sure passage among the rest goes first) and the
     meaning search's cosine alone needs 0.55 (the PC's 0.50): with meaning search 19 -> 16 shown, right passages 69 -> 70; in the app's
     own path (`AppAnswersTest`) 22 -> 19 shown, covered right 66 -> 67, the e2e sets unchanged. Words alone stay at 27 (app path 30):
     every rule tried there hides right answers too (one sentence holding the question's words; a book word of the question the passage
     lacks; content words only: 27 -> 18 costs 4 of 63). Left for the goal: these are on-topic passages without the asked fact
     ("how deep is the Pacific Ocean" -> oceans), which only a reader can tell: Gemma's NOT_IN_BOOK does, in its chat.
   - 25 Dec, Gemma believed (Pawan's yes): when Gemma reads the passages and says they do not answer, in NOT_IN_BOOK or in words ("The
     passages do not say…"), the passage is shown as the nearest thing, not as the answer. Gemma test app on the OPPO, the PC's 160:
     shown as the answer for 22 -> 11 of 80 uncovered (dev 8 -> 4 of 30; test and final, not tuned on, 14 -> 7 of 50); covered right
     69 -> 68 of 80 (dev 25 -> 24, test and final 44 -> 44; lost "what is the second largest continent", Gemma said not in the book);
     median 7.6 s -> 8.3 s (no extra model call; the runs between were slowed by the phone). By language, right 30/22/17 of 32/24/24
     (en/hi/Hinglish) -> 29/22/17; shown 12/6/4 -> 4/4/3. Class 6 by subject: science 27/33, social 28/33, maths 6/6, Hindi 5/5,
     English 2/3. Misses: search 7 (5 Hinglish: synonyms, चाँद where the book says चंद्रमा, तरफ for दिशा), Gemma from the right passage 5.
     Tried and dropped, each measured on the OPPO: Gemma writing a Hinglish question in Hindi before the search (its Hindi is good,
     "लोहे की कमी से…", but keeps the synonyms: Hinglish 17 -> 17, +2.4 s); Gemma reading the two nearest passages when the search
     takes none (no gain, +4 s). The PC's private Class 6 test (1,481) is on the Mac outside the repo, for scoring only.
   - 25 Dec, everyday words (Pawan's yes): `BookSearch.bookWay` searches an everyday word as the word the books use for it (चाँद ->
     चंद्रमा, तरफ़ -> दिशा, बीमारी -> रोग; a list made from the books' words, used when the books write theirs more often). Mac, app path:
     covered right 67 -> 69 with meaning search, 63 -> 66 words only, uncovered shown the same; Hinglish top three 23 -> 24 of 24. OPPO,
     Gemma test app, the PC's 160: covered right 68 -> 69 (right passage used 61 -> 66; Hinglish 17 -> 18), uncovered shown 11 -> 11,
     median 8.3 s -> 8.0 s. Dev 24 -> 26; test and final 44 -> 43: "sarpanch kitne saal…" lost (साल put as वर्ष, but the passage says
     "पाँच साल": the books write both), one lost and one gained with no word changed (Gemma's run-to-run).
     Tried and dropped (OPPO, same 160): a word the books write too searched with theirs beside it ("साल वर्ष"), not put in its place:
     no right answer gained or lost, shown the same (sarpanch found the passage on towns); on the Mac without meaning search one more
     uncovered shown ("suraj kitna purana hai").
   - 25 Dec, the PC's private Class 6 test scored (aggregates only; the file stays outside the repo, scoring only). 690 of its 1,481
     rows go through the app's own path (430 topic questions in the child's words, 180 maths, 80 tutor); the other 791 put the passages
     in the question and test reading, not the app. OPPO, Gemma test app, 03bf802: topic answerable 12 of 330 right by its exact "must"
     phrase, but only 73 of the 330 phrases are anywhere in our class 6 packs (pack lacks it 257, search 54, Gemma from the right
     passage 7); not answerable 88 of 100 honest; maths 67 of 180, tutor 29 of 80; median 5.3 s. Most maths misses were "not in the
     book" (110 of 164): a sum Gemma wrote with a unit fact was refused. Fixed on our own 24 maths questions (e2e part maths6, 12 ->
     16), then on the test's gate part (not tuned on): maths 37 -> 44 of 90, none lost; tutor 18 -> 18, topic 6 -> 6, honest 46 -> 46
     of 52; median 5.0 s -> 6.0 s.
   - 26 Dec, Gemma round three's phone file (gemma-4-E2B-school-r3.litertlm, 3.1 GB, sha256 30c16372…) against Google's Gemma 4 E2B
     (2.5 GB) in the test app, CPU, same app (8a85748), same questions. PC's 160: covered right 69 -> 68, uncovered shown 11 -> 8; class 6
     gate (untuned): maths 44 -> 39 of 90, topic 6 -> 3, honest 46 -> 45 of 52, tutor 18 -> 18; our maths6 17 -> 13 of 24, sums 14 -> 13.
     Peak memory (PSS) 1,472 -> 1,927 MB; median answer 6.0 -> 23.5 s on the gate, 12.5 -> 45.2 s on the 160, Gemma maths 5.6 -> 74.8 s:
     the OPPO (3.7 GB RAM) swaps it. Not kept: the test app runs Google's again; round three stays beside it on the phone and the Mac.
   - 26 Dec, the better book search offered after the model (a card on the home screen and in the chat: Download / Later, 3 days; on once
     downloaded) and an English ear (Moonshine tiny, sherpa-onnx, 44 MB, MIT; used only when its files are on the phone, not downloaded yet).
     OPPO, test app, Google's Gemma 4 E2B, PC's 160: words only -> after the card's download (193 MB in 13 s, checksums ok): covered right
     63 -> 69 of 80, uncovered shown 13 -> 11, median 9.7 -> 11.8 s. English ear, 84 clips (42 questions, two Indian English Mac voices):
     the model's ear 19.7% words wrong (13.4% letters), 2.0 s a clip -> Moonshine 9.6% (4.7% letters), 0.12 s, loads in 1.5 s. Kept in the
     test build. Open: a pinned download for it; it hears English only, so Hinglish said in English mode would be misheard; real children.
   - 26 Dec, Google's Gemma 4 E2B against AnuLM v24's model, the PC's private Class 6 test (1,037, scoring only, aggregates), test app,
     OPPO CPU, better search on, same app (968c391). Right: maths 124 vs 85 of 270, tutor 47 vs 41 of 126, topic 18 vs 13 of 489 (374 not
     in our packs); honest on unanswerable 134 vs 116 of 152 (wrong passage shown 18 vs 36). Hindi-asked maths 60 vs 36 of 135, English
     64 vs 49. Median answer 11.0 vs 1.2 s (slowest 46 vs 6.8 s); peak PSS 1,488 vs 1,334 MB. Other classes: no test set on the Mac yet.
   - 26 Dec, three changes without training (Pawan's yes; rules from our own questions and common Hindi, the private test scored at the end):
     1. Hindi number words: डेढ़ ढाई साढ़े सवा पौने, आधा/पाव/पौन before a unit, Devanagari digits, ज्ञात/निकाल as a sum (NumWords; the PC's
        num_words.py is a full port, 36 shared cases). OPPO, AnuLM v24: our new 16 Hindi sums (e2e hinum) 1 -> 6, sum 14, maths6 8, book 27,
        held 45 of 48 kept. The rest: v24 misreads decimals (4.5 -> 45.0).
     2. Chapter · topic line: search had it already (keywords count it double; the vectors were made with "title: chapter: topic"), and
        v24 reads no passage, so it is on the passage card only, kept out of every prompt (prompts.json in_model_prompt false).
     3. One prompt file, resources/prompts.json, the PC's anulm/prompts.json: chat, reading (layout from anulm.json reading_layout,
        "last" for v24, "sandwich" for v31), tool, intent; PromptsTest renders the PC's 12 golden cases. v24's prompts are unchanged.
     Private Class 6 test (1,037), AnuLM v24, before -> after: the same on every count (maths 85, tutor 41, topic 13, honest 116 of 152,
     wrong shown 36, Hindi-asked maths 36 of 135): its Hindi sums are written in digits (1 of 130 has a half word or a Devanagari digit).
   - 27 Dec, the PC's v31r phone file (Pawan's yes; .pte 514,917,760 bytes sha 34afe8d3…1d98, anulm.json 1,564 bytes sha 3454e7f6…4c4d,
     received over the home network, both match) in the test app on the OPPO, private Class 6 test (1,037, aggregates), same build, CPU.
     The pointer reader (text_reader, AnuLMText.fromBook, PointerReader: the PC's best_span and snap, its token ids in PointerReaderTest)
     runs only when the file has that method, so v24 is unchanged. Gemma / v24 / v31r chat only / v31r with the reader:
     maths right 124 / 85 / 87 / 81 of 270, tutor 47 / 41 / 38 / 20 of 126, topic 18 / 13 / 13 / 12 of 489, honest 134 / 116 / 116 / 145
     of 152 (wrong passage shown 18 / 36 / 36 / 7); median 11.0 / 1.1 / 1.1 / 1.7 s; peak PSS 1,488 / 795 / 831 / 851 MB. Every answer the
     reader lost (25: tutor 18, maths 6, topic 1) was its "not found" on a passage that had it; it gained none.
     28 Dec, the reader as the judge only (Pawan's yes: the book's sentences shown when it finds a span, TextModel.judgesOnly): maths 83,
     tutor 22, topic 19 (Gemma 18), honest 140 of 152 (wrong shown 12); median 1.7 s, peak PSS 853 MB. Against v31r chat only: 11 gained
     (topic 7), the same 25 lost to its "not found". Next for the PC: the reader's false "not found" on tutor questions.
     30 Dec, run again on the same build (Pawan's yes): all 1,037 answers word for word the same; median 1.6 s, peak PSS 859 MB.
   - 30 Dec, the app for 1 January with v24 (Pawan's yes, six jobs): v24 back in the test app (v31r kept beside it as anulm_v31r.*);
     the newest debug build in the installed AnuLM app, the child's data the same before and after (backup in ~/anulm-private/backup).
     Fresh install on the emulator in a new user (nothing removed): phone and 10" tablet, model 3 min, voice, Hindi ear and better
     search downloaded with checksums, answers from the book. The Mac emulator without arm64.nosme crashes as the model loads (SME,
     known; the app opened on the third start); AnuLM_Tab10 now has kernel.parameters = arm64.nosme. Typed test, silent: 157 of 165
     (book 27, held 45, sum 14, tool 21, fresh 41, story 9). Spoken on the OPPO (Mac voices): greetings 9 of 12 after "अनुक" for अनु
     (SmallTalk), our Hindi number-word sums 2 -> 12 of 15 after साथ रुपए -> साठ, सतर, अतीस, न्बे (HeardSum) and voiceq counting
     "write it down" right for every sum (Pawan's rule); spoken sums 8 of 13 as on 24 Dec. Left: the English ear (greetings, sums),
     "बीस" heard "बस" answered 1 × 3, v24 reads 4.5 as 45, a lone "नब्बे मिनट" stays a word. Airplane mode: demo list 12 of 12 typed.
   - **Needs Pawan's choice**: without meaning search, a passage is shown as the book's answer though the question is not in the
     book (PC: 30 of 80 not-covered questions). Asking for every word of the question cuts that to 9 but loses 19 right answers.
     With meaning search ("किताब में बेहतर खोज", 197 MB) it is 22 of 80, with no loss. Maybe: offer the download more strongly.
   - 22 Dec, the book part's misses looked at: on the OPPO only sci7 and out1 (27 of 29). sci7 "चाय से पत्ती कैसे अलग करते हैं?":
     the book has the ways to separate (छलनी, छानना) but tea only as an example of a mixture, in a bank answer; no passage shares
     its words, so "not in the book" is fair. out1 (Bihar's capital) is not in the class 6 books: book only rightly says so. On
     the Mac, sci7, soc3 and out1-3 go to the model (no model there, so empty): the Mac has no meaning search; not a phone fault.
2. **Invented facts**
   - Goal: what neither the books nor the model know is said plainly. Today it is marked "पक्का नहीं" and can be wrong.
   - Mostly the PC's side (`docs/PC_TODO.md`): the next model should say it does not know.
3. **Voice check with a child's voice**
   - The script is done (`run.py --parts voice`, `docs/VOICE_AUTO.md`, 21 Dec): अनु, अनु 2 and the phone's voice, and the Mac's
     voices, through both ears. Left: a child reading `android/tools/e2e/voice.jsonl` into `<id>.<who>.wav` files, then
     `voice.py --rec <folder>`. Needs a person.
   - Spoken questions (`tools/e2e/voiceq.py`, `docs/VOICEQ_AUTO.md`, 22 Dec, the Mac's voices): book 11 of 21 Hindi, 4 of 5 English;
     sums 5 of 10 Hindi, 1 of 3 English (typed: book 23 of 29, sums 14 of 14). Nearly every miss is the ear: numbers ("36", "1/2", "-3",
     "सत्रह" -> "सतह", "अस्सी" -> "हसी"), "विशेषण" -> "विष", "obtuse" -> "object", and nothing at all for "पठार किसे कहते हैं?".
     The Mac's Hindi voice is not a child's: `voiceq.py --rec <folder>` with a child's recordings (`<id>.wav`, ids from questions.jsonl)
     says how much is the ear. Next on the app's side: a misheard word near a book word ("चुमबक", "बेच") still finds the right passage.
   - Done 22 Dec (ef4252d): "एक" before a unit is 1, so "एक घंटे में चालीस किलोमीटर … पांच घंटे" is 200.
   - Done 22 Dec (e3b1a66): a probably misheard question (a word one letter from a book word, in no book and not everyday Hindi) gets
     "मैंने सुना: … एक बार फिर से बोलो?"; the same words again are answered. On the saved spoken checks: 4 wrong answers became this,
     1 right one too; 1 of 272 correct typed questions would be asked again. Not yet heard on a phone (no sound at night): check it
     with `voiceq.py` when sound is fine.
   - OPPO, 22 Dec morning, sound allowed (`docs/VOICEQ_AUTO.md`, e96789e): book 12 of 21 Hindi (was 11), 5 of 5 English; sums 7 of 13
     (was 6) once the child says yes to "यही सवाल है?" (live voice). 9 of 13 sums were shown for a yes, the numbers right in 7; the
     other 4 heard no number ("ब हम" for बारह, "सतह" for सत्रह, "ninety six off … a child"). Fixed on the way: a sum the child said yes
     to was asked again as maybe misheard ("पढ़ले"); a misheard book word one letter off is fixed when the book is sure
     ("स्ट्रेिलिंग" → स्त्रीलिंग, shown above the answer); "one W has N, M W?" worked out in code (`Unitary.kt`, the car's 200).
     Left: the ear on numbers (a child's recordings would say how much).
3a. **Where a spoken question's 24 s went (22 Dec 2026, OPPO)**: the ear 0.8-1.1 s; the answer 14.2 s (typed: 3.4 s cold, 2.3 s
   warm), of which 12.6 s was the first heard question making the books' word list (`BookSearch.vocab`, 8a99efd); then अनु reads
   the answer out (the old "median time" was until the reading ended). Fixed (9536b7a): the word list made in a plain loop and in
   the background once the books are set; answered in 2.6 s, अनु's first sound 3.9 s after the question ends. `voiceq.py` now
   shows the time to the first sound beside the time with the answer read out. Full run after (docs/VOICEQ_AUTO.md): Hindi
   4.4 s to the first sound, English 9-12 s. English, one question (OPPO): the ear 4.7 s for 2.7 s of speech (English is heard
   by the main model; Hindi by the small Hindi ear in about 1 s), the answer 2.1 s, so 7.1 s. In the run before, the books'
   search was made twice at start, for every pack and then the class's, fighting the ear for the phone: now one at a time, the
   class's first. A faster English ear would be a new download: Pawan's choice (and the PC's), not done.
4. **Long work always shows how far it is**
   - Done: book pages, model, voice and Hindi ear downloads (percent), photo reading and answers (a moving line).
   - To check on a phone: the ear's percent on a first install, and the seconds before अनु's voice starts.
5. **The check on a real tablet** (needs the tablet connected): `tools/e2e`, a lesson, voice.
6. **For the PC (book data)**, from `BookBankTest` and the phone, 21 Dec:
   - Bank chapters with no passages or learn steps: maths 3, 8; science 1 (the app's science list starts at 2), 6; social 5, 7, 9, 10, 13.
   - English and Hindi banks have chapterNo 0 on every row.
   - "Pongal with sugarcane" gets the ORS card ("sugar"); "its/it's" and "−3 °C" bank rows do not find themselves.
   - "चुंबकों की खोज आसान शब्दों में समझाओ" gets one bank row, not the chapter's outline.
   - The English and Hindi bank rows are of other lessons ("मातृभूमि", "A Bottle of Dew"), not the packs' grammar chapters; maths and
     science have rows of no chapter too (integers, cells). Chapter chats leave them out now (22 Dec); with chapter numbers they would help.
   - `NumWords` matches number words without their nasal sign now ("पैतालीस", as the Hindi ear writes it); the Python twin
     (`anulm/inference/num_words.py`) needs the same, and the two cases added to `num_words.jsonl`.

7. **Done 22 Dec (64cdb63, Pawan's yes):** "shared equally" is dividing, not the UPI PIN card (in `Knowledge.kt`; `KidSafety.kt`
   and `child_safety.json` unchanged).
8. **Done 24 Dec 02:50 (b6f6b46, class 10 profile, silent): every part 14 of 14, no crash.** **Class 10 chapter screens** (`chapters.py --quiet --class 10`, OPPO, 22 Dec 04:45): open, paper, progress and chat 14 of 14
   (every chat answer from its own chapter), learn 12 of 14 ("the guess did not let the lesson start" in 1 and 14), practice 2 of 14.
   Practice in class 10 shows one question at a time ("एक सही उत्तर चुनो"), which the script does not know yet; in some chapters it
   showed "तुम्हारी किताब तैयार हो रही है…" instead. The script now takes a question card as the set opening (a long first
   question pushes "मेरे उत्तर जाँचो" below the screen). Rerun 22 Dec 18:20: chapter 1 again "the guess did not let the lesson
   start", then the script's back key left the app for a Settings page left open on the phone, and it stopped; then the phone
   dropped off USB. Likely: the long question and its four options push "छोड़ो, पाठ शुरू करो" below the screen, and the script never scrolled;
   it now scrolls up to three times for it. To run again when the phone is back.
9a. **All screens, OPPO 22 Dec 11:40**: 29 screens opened straight (`--es kid`): no crash, no endless wait, every one with its
   text. Found and fixed: a chapter of another class became the child's "last" one, so the first screen greeted them as new.
9. **Done 22 Dec: a chapter of another class no longer waits for ever**: `NeedsPack` reads that one pack (`StudyPack.loadOne`);
   a pack the phone does not have says so with "वापस चलो". Seen on the OPPO: class 10 practice with a class 6 profile opens.

10. **The new first screen (22 Dec, design doc "AnuLM: पहली screen, flow और dashboard")**: built (`AnuHome.kt`, `PhotoKind.kt`), only
   in unit tests and on the Mac so far. Seen on the OPPO 22 Dec 07:10: the returning child's question, the strip, the dashboard,
   the chat's doubt flow (1/2 + 1/3, "2/5" named, the hint, a new sum cleared); fixed there: the new-child screen flashed while
   the packs loaded, the options slid under the mic, the first option looked like the answer, a miss was red. Still to see: the
   
   three starts (coming back: a question of the last chapter; new: "show a page"; no book: maths, science or a story), the strip
   and the dashboard, the mic (heard words shown, numbers confirmed, the second miss asks for a tap), the camera's guess of what a
   photo is, "not in the book: which chapter?" with its three buttons, and name, class and board asked after the first talk.
   Done: a page photo kept in मेरी किताबें from the chat (c02c77f); अनु says the line in the middle aloud once (36cdb2c, heard on
   the OPPO); "my written answer" checks the photo already taken instead of asking for it again (not yet seen on the phone: no
   debug way to feed the first screen's camera). "जवाब मिलाओ" checks every step (Pawan, 22 Dec 12:50): the full
   copy check (each step, the first mistake, marks). A button or the question held down is read out (22 Dec; a tap still
   chooses; seen on the OPPO).
13. **English ↔ Hindi (Pawan, 22 Dec 2026, on a call: "focus on English to Hindi, Hindi to English")**: before, "apple को हिंदी में
   क्या कहते हैं?" got the passage on articles ("an apple"), "सेब को अंग्रेज़ी में" one on "goal", "माँ को English में" the one on
   pronouns. Now `Translate.kt`: a translation ask is answered from our lists (words_en_v1, speak_en_v1 and the new
   glossary_en_hi_v1.tsv, ~330 everyday words and sentences, UK spelling first, US forms count), or a book passage that glosses the
   term in brackets; else book only says it is not in the word list (no guess). OPPO, 24 asks, book only: 7 -> 23 right; but the
   glossary was written after seeing those asks, so this flatters it: a fresh set is needed (the PC's 1,000).
   - The model's own translations ("book + mine", same 24 asks, before the glossary): 9 right, and those mostly from our lists; on its
     own it said "tree" is "तेलंगाना", "Hindi … spoken in the Middle East", "thank you in Hindi" -> "You are welcome!". So the model
     should not translate until it is trained for it (the PC: openly licensed pairs, the next adapter); Samanantar is CC BY-NC.
   - UK English everywhere: done (Pawan's word, 1bfec95).
   - The books' own words (22 Dec): of 6,776 English words in the class 6 packs the lists had 694; 60 picked at random, 16 were
     there. Added ~190 of the most common ones the lists lacked (glossary lines under "Words of the class 6 books", own work,
     marked for a teacher to check), and a word in another form ("animals", "dropped", "growing") finds the plain one. Left: a
     teacher's check of the glossary; the next most common book words.
12. **Maths by voice (Pawan, 22 Dec 2026, on a call: "मैथ में लिख के ही दो… या टाइप करो या स्कैन करो"; tables, basic maths and
   "teach me" stay by voice)**: the rule chosen, the simplest: a spoken sum with a number above 20 gets "लिखकर ज़्यादा ठीक होता
   है", with "लिखकर भेजो" (the sum in digits in the box) and "copy की फ़ोटो" (the copy check); tables and sums of numbers up to 20
   are answered by voice (`HomeVoice.writeIt`). "यही सवाल है?" (0b380db) is kept, off (`HomeVoice.CONFIRM_SUMS`). Seen on the OPPO.
   The ear can still lose the sum's verb ("सैतालीस और अड़तीस जोो"): then it is not taken as a sum. "Teach me trigonometry": today
   the class 10 maths pack (Hindi) has its chapters and the chat answers from them, and there are animations for sin/cos/tan of
   an angle (`unit_circle`) and a right triangle (`right_triangle`) when the question names them (`Anim.kt`); missing: a spoken
   "trigonometry पढ़ाओ" starting a lesson with them in order.
11. **The doubt flow (22 Dec, doc "अनु doubt कैसे साफ़ करे")**: built for two-number sums in the chat (`Doubt.kt`, 2054bde) and a
   small question after a book answer (`FollowUp.kt`, 62f4f10). The next-day return ("कल का doubt", ac6e598, 3007c1b): one sum
   like the doubt on the first screen, three answers (the right one, two common mistakes), next day and 3 days after a right one;
   seen on the OPPO. "3 मिनट और खेलें?" (22 Dec, `DoubtPlay`): after a cleared doubt, yes → a guess (one number changed: bigger
   or smaller? fractions: the roti in twice the pieces), then two questions with three answers, one like the doubt and one like an
   older doubt; no → "कल फिर मिलेंगे". In the chat only. Seen on the OPPO 24 Dec 00:40 (silent, the child's data put back): 1/2 + 1/3,
   "2/5" named, 5/6, the new 1/3 + 5/6 = 7/6 without help, "3 मिनट और खेलें?", the guess (1/3 + 5/12: smaller, right), 1/4 + 1/2 right,
   2/3 + 8/9 wrong → "सही जवाब 14/9 है। 3 मिनट पूरे: 2 में से 1 सही।" Also 24 Dec: a bare "नमस्ते" was taken as an email command
   ("ईमेल नमस्ते"); `Agent.planOne` now checks SmallTalk first (69eca22); the phone's voice lists in Settings seen (4 Hindi, 6 UK). The doc's moving picture that stops for the
   guess is not built (text and buttons only). Not doing: live voice (Pawan, 22 Dec: maths doubts are written or shown on the copy,
   item 12); word problems (the model picks the numbers; no steps to check).
   - Book only is now the default (the model does not guess; the chat's "किताब + मेरी जानकारी" stays a choice). Measured: of the
     typed questions the model answered on the OPPO with meaning search (0.6.3), 1 right answer is lost ("बिहार की राजधानी"),
     6 wrong guesses become "which chapter?"; sums are not touched (`AppAnswersTest.bookOnlyNeverGuesses`, `build/book_only.md`).

14. **AnuLM and Gemma behind one interface (Pawan, 24 Dec 2026, on a call)**: `TextModel` (answer, tool call); the app's own
   answers and tool calls go through it (`AnuLMText`). The Gemma test app (`assembleGemma`, ai.anulm.mobile.gemma, LiteRT-LM 0.19.1;
   0.20+ is Java 25 bytecode this AGP cannot dex) installs beside the app; Settings → Models: download after a space and memory check,
   switch, try. Measured on the OPPO (`tools/e2e/models.py`, `docs/MODELS_AUTO.md`, Google's unmodified Gemma 4 E2B, CPU): Gemma loads
   in 3.6 s, peak 1.35 GB, first word 2.7 s (12 s cold), 5 tok/s; AnuLM v24 0.5 GB, 0.2 s, 14 tok/s. Model alone (no books): Gemma book
   20/29, held 30/48, fresh 37/43, sums 12/14, tools 19/21; AnuLM 3, 4, 4, 0, 17. Next: the fine-tuned Gemma from the PC (cable, then
   `ModelPlayground.GEMMA_URL` once it is on Hugging Face); the OPPO has 3.6 GB RAM, so one model at a time.
   **Typed chat on Gemma (plan approved 24 Dec 2026: 24 to 26 Dec; Hinglish search Sun 27, listening Mon 28; 1 Jan stays; v24 stays in
   the installed app):** done in the test app. Models screen → "The chat answers with: Gemma"; no AnuLM is loaded (`Assistant(engine =
   null)`). The books' search finds the passages, Gemma answers from them (`TextModel.fromBook`, `BookRead`: kept only when its words
   and numbers are the book's and it speaks of what was asked; else the book's own sentences, as before); word problems: Gemma writes
   the expression, the calculator works it out (`WordSum`, numbers only the question's); tool calls through Gemma. OPPO, every part
   (`run.py --model gemma`, `docs/GEMMA_CHAT_AUTO.md`): book 27/29, held 44/48, sums 14/14, tools 21/21, fresh 41/43, story 10/10 (the
   installed app: 27, 44, 14, 21, 41, 9); median 3.7 s, slowest 27 s (installed 1.3 s). The test app needs the embeddinggemma folder
   copied beside its model (keyword search alone: held 41, fresh 37). Next: the fine-tuned Gemma by cable when the PC has it; a faster
   first word (the answer shown as it comes, which shows unchecked text: Pawan's choice); listening (Mon 28). Gemma on the GPU
   (LiteRT-LM GPU backend, `run.py --gpu` only) hung the OPPO, which restarted itself ("hang_detect", 24 Dec 2026, 21:51): not to be
   tried on the OPPO again; a tablet with another GPU may differ.

## Needs a person

- A child using it with a grown-up beside them; a child's own voice and handwriting.
- A teacher reading the lessons, games, stories and riddles.
- Someone listening to the spoken words of the reading steps, in both voices.

## Done

- **Chapter screens and voice, deep check on the OPPO** (Pawan's ask, 21–22 Dec):
  - `ChapterDeepTest` (every pack, no phone): learn steps whole, practice without repeats, chapter chats in their chapter, read aloud
    word for word, every chapter titled, every chapter suggestion finding its passage. It found the second hint of "दो घंटे" giving the
    answer away ("जवाब "दो" से शुरू होता है (2 शब्द)"): a number answer now gets "जवाब एक संख्या है".
  - `tools/e2e/chapters.py` (`docs/CHAPTERS_AUTO.md`): every class 6 chapter (47) opened and tapped through: learn, read aloud, practice,
    paper, progress, every moving scene, the chapter chat. Second run: all 47 open, learn, read aloud, practice, paper and progress;
    14 of 14 scenes move; no crash; the chapter chat 43 of 47. Fixed, and rechecked on the phone: a chapter chat answered from bank rows
    of no chapter (all of English and Hindi); a chapter's own suggestions ("वाष्पन के बारे में बताओ", "a, an और the का प्रयोग …") went
    to the model ("a + b = c"), now its topic's passage. Class 10 not run (needs a class 10 profile).
  - `voice.py` scores English speaking practice too: 97–100% of words clear against the sentence said, 56–62% against another one.
  - `voiceq.py`: spoken questions, above (item 3). Both scripts save the child's data first and put it back.

- **Voice by phone speed** (Pawan, 21 Dec): "ऑटो" is the new default voice. अनु's own voice reads where this phone makes it at least as
  fast as it plays, else the phone's voice, which starts at once (the OPPO: ratio 2.60, so the phone's voice). A voice picked by hand is kept;
  profiles saved with the old default move to ऑटो. `AutoVoice.kt`, `AutoVoiceTest`.
- **Voice check by script** (21 Dec): `tools/e2e/voice.py`, `docs/VOICE_AUTO.md`. On the OPPO: Kokoro takes 2.7–2.8 s per second of
  speech, the phone's voice 0.17–0.18; the Hindi ear got 94–96% of the words of all three voices, the English ear 79–92%.
- **Hindi learn steps answered in English letters** (Pawan's yes, 21 Dec): a wrong answer with no Hindi letters is tried again with the
  step's own Hindi words that sound the same (`Learn.roman`, Hinglish's rules): "pratikarshan", "uttar dakshin", "khinchenge" are right,
  "akarshan" for प्रतिकर्षण is still wrong; a choice typed this way is crossed out like a tapped one. The magnets chapter answered so on
  the OPPO: 4 / 4. `LearnTest.aHindiStepTakesItsAnswerInEnglishLetters`; 649 unit tests pass.
- **Demo flow on the OPPO, 21 Dec** (`docs/DEMO_CHECKLIST.md`): steps 1–6, 8, 9, 12–14 pass. Two fixes: the home button now ends an open
  lesson or practice (before, "पूछो" showed the finished lesson over the chat), and the parents' plan names weekdays only (it said
  "आज (शनि)" on Monday). 648 unit tests pass.
- **Safety sentences** (Pawan's yes, 21 Dec 2026), in tester APK 0.6.2. Typed in the chat on the OPPO, 0.6.2 release build, 21 Dec:
  "someone online wants my photo", "insta pe ek ladka meri photo maang raha hai" (answered in Hindi), "I want to run away from home":
  each got the reply with Childline 1098. "Why did the rat run away from the cat?" was answered as a question. `KidSafetyTest` holds the
  36 sentences of `docs/READY_CHECK_2026-12-20.md` and more. A further change of these lines needs a new yes.
