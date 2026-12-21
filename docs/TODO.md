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
2. **Invented facts**
   - Goal: what neither the books nor the model know is said plainly. Today it is marked "पक्का नहीं" and can be wrong.
   - Mostly the PC's side (`docs/PC_TODO.md`): the next model should say it does not know.
3. **Voice check with a child's voice**
   - The script is done (`run.py --parts voice`, `docs/VOICE_AUTO.md`, 21 Dec): अनु, अनु 2 and the phone's voice, and the Mac's
     voices, through both ears. Left: a child reading `android/tools/e2e/voice.jsonl` into `<id>.<who>.wav` files, then
     `voice.py --rec <folder>`. Needs a person.
4. **Long work always shows how far it is**
   - Done: book pages, model, voice and Hindi ear downloads (percent), photo reading and answers (a moving line).
   - To check on a phone: the ear's percent on a first install, and the seconds before अनु's voice starts.
5. **The check on a real tablet** (needs the tablet connected): `tools/e2e`, a lesson, voice.
6. **For the PC (book data)**, from `BookBankTest` and the phone, 21 Dec:
   - Bank chapters with no passages or learn steps: maths 3, 8; science 1 (the app's science list starts at 2), 6; social 5, 7, 9, 10, 13.
   - English and Hindi banks have chapterNo 0 on every row.
   - "Pongal with sugarcane" gets the ORS card ("sugar"); "its/it's" and "−3 °C" bank rows do not find themselves.
   - "चुंबकों की खोज आसान शब्दों में समझाओ" gets one bank row, not the chapter's outline.

## Needs a person

- A child using it with a grown-up beside them; a child's own voice and handwriting.
- A teacher reading the lessons, games, stories and riddles.
- Someone listening to the spoken words of the reading steps, in both voices.

## Done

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
