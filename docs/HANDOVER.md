# Handover: the Android app (20 Dec 2026)

For a developer or another AI assistant who continues this app. Read this page, then `README.md` (how the code is laid
out) and `docs/MAC_TODO.md` (history and the long plan). The model, its training and its data are the PC's side:
`docs/PC_HANDOVER.md` on branch `pc/sdk-model`.

## Where things are

| What | Where |
|---|---|
| Code | branch `mac/full-app-study` of MOBIRIZER-TECHNOLOGY/AnuLMMobile (public). Push only there, never `main` |
| Public tester APK | [GitHub Releases](https://github.com/MOBIRIZER-TECHNOLOGY/AnuLMMobile/releases), as a pre-release (Pawan, 20 Dec 2026). Each upload waits for his yes |
| All tester APKs | `apk/` in the repo folder on the Mac (`AnuLM-latest.apk` is the newest; the list is `apk/CHANGELOG.md`). APKs are not in git |
| Guide for testers | `docs/TESTERS.md` |
| Is it ready for children? | `docs/READY_CHECK_2026-12-20.md`: not for a child alone, and why |
| Demo steps and what was checked | `docs/DEMO_CHECKLIST.md` |
| Every UI issue and its state | `docs/review/UI_ISSUES.md` |

**Not in git, needed to build all of it:** `android/app/libs/sherpa-onnx-static-link-onnxruntime-2.0.4.aar` (42 MB), from
`v16/` of the Hugging Face repo `toonist/AnuLM-Omni-400M`. Without it the app builds, but without अनु's own voice and the old Hindi ear.

## Build, run, test

```
cd android
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"   # Mac
sh ./gradlew :app:testDebugUnitTest          # all JVM tests; must pass before every commit
sh ./gradlew :app:assembleDebug              # app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n ai.anulm.mobile/.MainActivity --es kid home --es lang hi   # opens one screen (debug only)
cd .. && zsh android/tools/tester_apk.sh "what is new"                            # a tester APK in apk/
```

- **Signing:** without `android/keystore.properties` the release APK carries this Mac's debug key
  (`~/.android/debug.keystore`). That is fine for testers, not for a store. **Keep that file:** an APK built with another
  key does not install over the old one.
- **The emulator** on an Apple-silicon Mac cannot run the model; use it for screens (`--ez nomodel true`) and a real
  phone for answers, ears and voice.
- **Checks by script on a phone** (debug): `--es script <jsonl>` asks rows `{"id","q","study":true}`, `--es voiceq <wav>` asks a
  recorded question, `--es asr <jsonl>` runs the ears. Results are `<file>.out.jsonl` in the app's external files folder.

## Models and where they come from

All are fetched by the app from a pinned commit and checked by SHA-256. The first two need a tap; the voice follows the model on Wi-Fi.

| What | Manifest in `assets/` | Source | Size | Licence |
|---|---|---|---|---|
| The model | `model_manifest.json` | Hugging Face `toonist/AnuLM-Omni-400M`, folder per version | 508 MB | ours |
| Hindi ear, IndicConformer | `asr_conformer_manifest.json` | `nmukthap/vertexvoice-indic` `hi/` | 137 MB | Apache-2.0 |
| अनु's voice, Kokoro v1.0 int8 | `kokoro_manifest.json` | `csukuangfj/kokoro-int8-multi-lang-v1_0` | 148 MB | Apache-2.0 |
| Meaning search (optional) | `embed_manifest.json` | see the manifest | 193 MB | see the manifest |

A new model version: `README.md` §5. Scores and hashes: `docs/MODEL_VERSIONS.md`.

## Rules that must not be broken

1. What a child types, says or photographs never leaves the phone. No account, no analytics, no server.
2. No NCERT, Bihar Board or UP Board text in the app. Packs are our own writing.
3. The safety lines (`KidSafety.kt`) change only with Pawan's yes (last one: 21 Dec 2026, strangers, secrets, sadness, running away, drugs).
4. Never in git: models, the AAR, APKs, keys, anything from a child's phone. The repo is public.
5. `main`, stores and any upload wait for Pawan's yes.

## What works

Voice-first onboarding; lessons, practice, test papers and copy check for the bundled class packs; today's plan, goals,
diary, stars; chat by text and voice with answers from the book and their source; sums through a calculator step; words,
speaking and reading speed in English and Hindi; the child's own books from photos or PDF; level check in maths, then the missing basics taught
from there up (`Basics.kt`: 15 skills, Class 2–6, a worked example and 5 fresh questions each); the
grown-ups' page; tablets.

## Open work, in this order

1. **Feedback from testers:** crashes and broken flows first.
2. Teaching at the child's level: maths is in (level check, then "मेरी बुनियाद"). The last two questions of a round are word problems (`BasicsStories.kt`). Reading: a check, then six steps in Hindi and five in English, short stories last (`ReadBasics.kt`, `assets/read_basics_<hi|en>_v1.json`).
3. The talking अनु (Lottie): the mouth follows the sound of her own voice, or the words of the phone's voice. Rive waits for a designer's `.riv`.
4. Copy check from a photo: a page of sums (on lines or in columns) needs no question typed (`CopySums.kt`); a sum read unsurely is shown
   as unclear, never as wrong. "कॉपी में हल करो" (`CopyWork.kt`) gives 8 sums and looks for each on the page. "इमला" (`Dictation.kt`) needs no photo: the child compares the words and marks them. Tried on nine pages made with handwriting fonts, never yet on a child's own page.
5. English speaking practice: 14 conversations, usual slips said better by rule (`BetterEnglish.kt`). Next: a score per sound.
6. The parent's daily report in voice behind their own PIN: done, with the week's (`DayReport.kt`).
7. Games (listed in `GameList.kt`, which also picks "आज का खेल": the one not played for longest; `Games.kt`): "सिखाओ गुरुजी को", nine mystery stories, eight fables told by अनु with three questions each (`Tales.kt`), "शब्द बनाओ" (`WordBuild.kt`, the words of the reading steps), "पहाड़े" (`Tables.kt`), "घड़ी देखो" (`Clock.kt`), "कैलेंडर देखो" (`DayCalendar.kt`), "नाप-तौल" (`Measure.kt`), "आकृतियाँ" (`Shapes.kt`), "शब्दों का खेल" (`WordPlay.kt`, 123 Hindi words, idioms and riddles in `assets/word_play_hi_v1.json`; its English twin is `word_play_en_v1.json`, and "भारत को जानो" is `india_<hi|en>_v1.json`) and "दुकान" (`Shop.kt`) are in; the last six share one question round (`Drill.kt`). In अनु's own voice (no child yet) the ear led to the right choice for 84 of 99 whole table lines, 23 of 46 lone numbers and 53 of 56 clock times, and never to a wrong one; so the tables ask for the whole line. The same for a number: alone 44 of 99 were understood, "उत्तर … है" 87, "… रुपये वापस मिलेंगे" 97, so the microphone button asks for the sentence. Next: more stories (`assets/mystery_v1.json`) and questions with key points for other classes.
8. More class packs (from the PC); the iPhone app (`docs/CROSS_PLATFORM.md`).
9. `mobile/knowledge/knowledge.py` on the PC needs the two matching rules of commit 908cc8c (`Knowledge.kt`: "moon" is not "moong"; "first" counts only with "aid").

10. "छूटे हुए सवाल" (`MissedQuestions.kt`): practice questions got wrong come again from the home page until they are right. Games keep their own misses (`WeakWords.kt`).

## Known bugs and limits

- Sums from a unit price ("एक किलो 20 का, तीन किलो कितने का?") often subtract. For the next model; so is a sum without punctuation (`HeardSum` adds it).
- Hands-free talk takes other people's talk in the room for questions.
- The Hindi ear misses some short answers ("छठी", a lone "गणित") and can get a name wrong; onboarding asks back, has buttons, and asks for the class as "… कक्षा", which the ear got right for all ten.
- English by voice goes through the model's own ear, which is weak on short words.
- अनु's voice takes 2–3 times the length of the speech to make on the OPPO.
- Without the book packs the model hardly knows school subjects; such answers are marked "पक्का नहीं".
- Facts outside the books are often invented ("Who invented the telephone?" got a wrong name on v23 and on v24). They are marked "पक्का नहीं".
- A question can find a nearby passage instead of its own ("When do we use an instead of a?" finds pronouns, not articles). The answer then
  says it is only the nearest thing in the book (`AnswerBank.covers`).
