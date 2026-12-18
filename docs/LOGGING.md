# Logs and events

What the app writes about itself, where, and how to read it. Nothing is sent off the phone by the app; a parent
or tester can send the activity log with Settings › इस फ़ोन की गतिविधि › भेजें (the system share sheet).

| where | what | child data? | read it |
|---|---|---|---|
| logcat tag `AnuLM` | model and pack loading, meaning search on/off, Hindi ear, errors (`Log.i/w/e`) | no question or answer text; release builds drop `Log.v/d/i` (proguard-rules.pro) | `adb logcat -s AnuLM` |
| logcat tag `AnuLMStudy` | every event below, as one JSON line | no | `adb logcat -s AnuLMStudy` |
| logcat tag `Embedder` | meaning-search model loading | no | `adb logcat -s Embedder` |
| `no_backup/events/events.jsonl` (+ `events.1.jsonl`) | the event log, at most about 1 MB, never backed up | no | Settings › Activity, or `adb shell run-as ai.anulm.mobile cat no_backup/events/events.jsonl` (debug) |
| `files/crash/crash_<time>.txt` | stack trace of an uncaught exception, last 5 kept; messages left out | no | `adb shell run-as ai.anulm.mobile ls files/crash` (debug) |

## Events

Defined in `anulm-study/src/main/java/ai/anulm/study/Events.kt`; `EventKey` lists every detail an event may
carry, and there is no key for text, voice or photos. The table of events and where each is logged is in
`android/anulm-study/README.md`.

## Rules for new log lines

- Never log what the child typed, said, photographed or was answered, and no exception messages in events
  (they can carry input, e.g. "For input string: ..."). Log ids, sizes, timings and class names.
- Use tag `AnuLM` for app logs; add an event (`EventType`) when a tester will want to see it on the phone.
- `Log.i` is for one line per action, not per token or per frame.
