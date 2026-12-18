# AnuLM Mobile

The AnuLM study tutor app for Android (Kotlin, Jetpack Compose) and the on-device SDK (`anulm-sdk`: ExecuTorch
runtime, tool calls, book-pack search). Fully offline: the model, the search and the speech run on the phone.

The model itself, its training and the data live in the main AnuLM repo and on the GPU PC. This repo is only the app
and the SDK.

## What is here

| Path | What |
|---|---|
| `android/app` | the app: kid screens (`KidShell.kt`, `KidHome.kt`, `TabScreens.kt`), chat (`Ui.kt`, `ChatViewModel.kt`), copy check (`CopyCheck.kt`, `PhotoMarks.kt`), voice (`Speaker.kt`, `LiveVoice`), JVM tests in `src/test` |
| `android/anulm-sdk` | the SDK the app calls: model runtime (ExecuTorch), tool-call grammar, pack store (SQLite + sqlite-vec, C sources in `src/main/cpp`) |
| `android/anulm-study` | on-device event log (class chosen, chapter opened, timings; never questions or answers) and its Settings screen; see its README |
| `android/model_pack` | install-time asset pack that carries `anulm.pte` in a store bundle (the file itself is not in git) |
| `android/app/src/main/assets/packs` | subject packs (Class 6 subjects, Class 10 maths in Hindi): the team's own writing, no NCERT or Board text |
| `docs/` | `PRODUCTION.md` (privacy, permissions), `CROSS_PLATFORM.md` (iOS plan), `UI_116_TRIAGE.md` (UI work list) |

## Set up on a Mac (Android)

1. Install **Android Studio** (latest stable). In Settings › SDK Manager install: Android SDK Platform 36,
   **NDK 27.1.12297006**, **CMake 3.22.1**. Android Studio's bundled JDK 17 is fine (or `brew install openjdk@17`).
2. Clone this repo and open the `android` folder in Android Studio. Gradle 8.11.1 comes with the wrapper.
3. Copy in the two files that are not in git (ask for them; they are on the GPU PC):
   - `android/app/libs/sherpa-onnx-static-link-onnxruntime-2.0.4.aar` (Hindi speech, 42 MB, Apache-2.0). The app
     builds without it (`src/nosherpa`); Hindi voice then uses the model's own ear, which is less accurate.
   - the model, either on the phone (below) or for a store bundle in `android/model_pack/src/main/assets/model/anulm.pte`
4. Build and test from a terminal in `android/`:
   ```
   ./gradlew :app:assembleDebug :app:testDebugUnitTest
   ```
   Tests that need the PC's model files (`VectorSearchTest`, pack-store JDBC tests) read paths from
   `ANULM_EMBED_DIR` / `SQLITE_VEC_PATH` and skip when they are not there.
5. Run on a phone (arm64 only; the x86 emulator needs `-PnoOnnx` and cannot run the model):
   ```
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   adb push anulm.pte  /sdcard/Android/data/ai.anulm.mobile/files/anulm.pte
   adb push anulm.json /sdcard/Android/data/ai.anulm.mobile/files/anulm.json
   ```
   A release build (`:app:assembleRelease`) starts in about 0.6 s on the test phone; debug builds are much slower.
   Release signing reads `android/keystore.properties` (not in git); without it the debug key is used.

## iOS

Not started in code. `docs/CROSS_PLATFORM.md` has the plan: Kotlin Multiplatform for the shared logic (copy check,
planner, packs), SwiftUI screens, ExecuTorch's iOS runtime for the model. Needs Xcode 16+ on the Mac.

## How the app talks to the SDK

- `ChatViewModel.loadModel()` finds `anulm.pte` (`ModelStore`), loads it on a background thread through the SDK and
  keeps one `Assistant`.
- Questions go to the `Assistant`: book-pack search first (`anulm-sdk` pack store), then the model; calculator steps
  `<<expr=result>>` are worked out in code (`CalcSteps.kt`), never by the model.
- Commands ("remind me…") go to the planner (`Agent.kt`); every tool call is checked against a grammar before it runs,
  and phone actions (call, SMS, alarm) only open the phone's own app for the person to confirm.

## Rules

- Nothing leaves the phone: no analytics, no network calls except the optional model download.
- Do not add NCERT, Bihar Board or UP Board book text: those books are all rights reserved.
- New permissions need a line in `docs/PRODUCTION.md` saying why.
