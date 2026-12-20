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

1. **Safety sentences** (waits for Pawan's yes)
   - Goal: a stranger online, a meeting alone, "don't tell anyone", deep sadness and running away get the answer that names a trusted grown-up and 1098.
   - Files: `KidSafety.kt`, `KidSafetyTest.kt`. The ten sentences missed are in `docs/READY_CHECK_2026-12-20.md`.
   - Done when: those ten are caught, and no question of `tools/e2e` is.
2. **Right answers from the books**
   - Goal: every `book` and `held` question right. Without the model 54 of 77 are (`BookAnswersTest`).
   - Files: `AnswerBank.kt` (`choose`, `lookup`), `Assistant.kt` (`fromPack`), `MathFacts.kt`.
   - Open cases: choice questions ("primary, secondary or tertiary?"), "चाय से पत्ती", Hinglish questions on Hindi passages.
   - Done when: the numbers in `docs/E2E_AUTO.md` go up and no part goes down; then raise `tools/e2e/floors.json` to them.
3. **Invented facts**
   - Goal: what neither the books nor the model know is said plainly. Today it is marked "पक्का नहीं" and can be wrong.
   - Mostly the PC's side (`docs/PC_TODO.md`): the next model should say it does not know.
4. **Voice check by script**
   - Goal: recorded sentences through both ears (`--es asr`), word errors counted; अनु's voice made and heard back, and which voice was used.
   - Files: `android/tools/e2e/`, `DevTools.runAsr`, `Speaker.kt`.
   - Done when: `run.py --parts voice` writes a table. Needs a person: a real child's voice.
5. **Long work always shows how far it is**
   - Done: book pages, model, voice and Hindi ear downloads (percent), photo reading and answers (a moving line).
   - To check on a phone: the ear's percent on a first install, and the seconds before अनु's voice starts.
6. **The check on a real tablet** (needs the tablet connected): `tools/e2e`, a lesson, voice.

## Needs a person

- A child using it with a grown-up beside them; a child's own voice and handwriting.
- A teacher reading the lessons, games, stories and riddles.
- Someone listening to the spoken words of the reading steps, in both voices.
