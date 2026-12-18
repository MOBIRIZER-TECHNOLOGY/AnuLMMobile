# SDK logging (`ai.anulm.sdk.AnuLog`)

Every line the SDK writes goes through `AnuLog`. The app decides the level, where lines go, and when to save them.

```kotlin
AnuLog.level = if (BuildConfig.DEBUG) AnuLog.Level.DEBUG else AnuLog.Level.INFO
AnuLog.sink = AnuLog.Sink { level, tag, msg, t -> appLog.write(level, tag, msg) }   // optional; default is logcat
val file = AnuLog.save(File(cacheDir, "logs/anulm-sdk.txt"), "app ${BuildConfig.VERSION_NAME}")  // share sheet
```

| tag | what it logs |
|---|---|
| `AnuLM.Engine` | model load time, size, multimodal / adapter (INFO); per reply: prompt tokens, prefill ms, tokens/s, prompt cut (DEBUG); repeat-guard stops (INFO) |
| `AnuLM.Tools` | each tool call: tool name, its policy, how it ended (ran / declined / refused + reason); handler failures at WARN |
| `AnuLM.Rag` | pack opened: existing / prebuilt / built, build ms, embedder-mismatch note |
| `AnuLM.Graph` | each graph run: done / waiting to ask / step limit / failed, the node path, total ms |
| `AnuLM.Download` | model download: start or resume, retries, checksum ok, errors |
| `AnuLM.Memory` | reserved for the memory store |

Privacy rule: no line holds what the child said, typed, read or photographed, and no tool arguments or graph state.
Use `AnuLog.len(text)` (gives `<42 chars>`) when a size helps. Saved files carry exception names only, not their
messages. The last 500 lines stay in memory (`AnuLog.lines()`).

Tests: `LogTest` (8 tests). Known and unrelated: `PackStoreJdbcTest` and `PrebuiltStoreTest` fail on the GPU PC with
sqlite-jdbc's native library not loading, with or without this change.
