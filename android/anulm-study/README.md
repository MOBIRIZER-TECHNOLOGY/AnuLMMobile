# Event log (`:anulm-study`)

What the app did, kept on the phone: which class was chosen, which chapter was opened, how long an answer
took, what failed. Never what the child typed, said, photographed or was answered. It depends on neither
the model nor the app.

- `Events.kt`: `EventType`, `EventKey` (every detail an event may carry), `EventLog` (writes on its own
  thread; a failing sink never reaches the caller), `FileEventSink` (JSON lines, at most about 1 MB).
- `DeviceEvents.kt`: the app's one log, `DeviceEvents.get(context)`: logcat (tag `AnuLMStudy`) plus
  `no_backup/events/events.jsonl`, and crash capture from first use.
- `EventsView.kt`: the list the child or a parent sees in Settings › Activity on this phone, with "Delete all".

Nothing is sent off the phone.

| Event | When | Details | Logged in |
|---|---|---|---|
| `CLASS_CHOSEN` | onboarding is finished | class | `KidViewModel.finishOnboarding` |
| `CLASS_CHANGED` | the class is changed in Settings | class | `KidViewModel.save` |
| `PACK_LOADED` | the subject list is read | class, duration | `KidViewModel` |
| `LESSON_OPENED` | a chapter or a word topic is opened | class, lesson (`<pack>:<chapter>` or `words:<topic>`) | `KidViewModel.markOpened`, `wordsOpened` |
| `LESSON_FINISHED` | a word topic is finished | lesson (`words:<topic>`), stars | `KidViewModel.wordsFinished` |
| `MODEL_LOADED` | the model is ready | size, duration | `ChatViewModel.loadModel` |
| `QUESTION_ASKED` | a question is sent | length, source (typed, voice, or `own_after_book`: "अनु, अपनी तरफ़ से बताओ" after a book-only "not in the book") | `ChatViewModel.ask`, `ChatViewModel.askOwn` |
| `ANSWER_SHOWN` | an answer is complete | source (answer kind), duration | `ChatViewModel.ask` |
| `VOICE_USED` | the microphone or hands-free voice starts | where (`mic`, `live`) | `ChatViewModel` |
| `SAFETY` | a question stopped by the guardrails (KidSafety.kt) | where (the category only, never the question) | `ChatViewModel.ask` |
| `ERROR` | a handled failure | where (`catalog`, `model`, `answer`), error type | `KidViewModel`, `ChatViewModel` |
| `CRASH` | an uncaught exception | where, error type | `DeviceEvents` |

Read on a test phone: `adb logcat -s AnuLMStudy`, or
`adb shell run-as ai.anulm.mobile cat no_backup/events/events.jsonl` (debug builds).

Tests: `./gradlew :anulm-study:testDebugUnitTest`
