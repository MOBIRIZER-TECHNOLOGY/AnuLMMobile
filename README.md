# AnuLM Mobile

AnuLM is a study tutor for Indian school children (Hindi first, Classes 1–12, starting with Class 6). It runs
**fully offline on an Android phone**: the language model, book search, Hindi speech and photo reading all run on
the device.

This repo holds the Android app and the on-device SDK. The model, its training and its data live in the main AnuLM
repo and on the GPU PC. This README is the developer handover; the documents it links go deeper.

**What to do next: [`docs/TODO.md`](docs/TODO.md)** (open items in order, how to check each, what is already approved).

**Continuing this work? Start with [`docs/HANDOVER.md`](docs/HANDOVER.md)**: the state today, what is open and in which order, known
bugs. For people who only try the app: [`docs/TESTERS.md`](docs/TESTERS.md). Demo steps: [`docs/DEMO_CHECKLIST.md`](docs/DEMO_CHECKLIST.md).
Tester APKs: the one for everybody is the newest pre-release on [GitHub Releases](https://github.com/MOBIRIZER-TECHNOLOGY/AnuLMMobile/releases); every build is in `apk/` on the Mac
(`apk/AnuLM-latest.apk`; list in [`apk/CHANGELOG.md`](apk/CHANGELOG.md)). It is a test build, not a store release.

**Contents**
- [1. Quick start](#1-quick-start-mac-or-linux-android)
- [2. Repository map](#2-repository-map)
- [3. Architecture](#3-architecture)
- [4. App code, file by file](#4-app-code-file-by-file)
- [5. The model: getting it, changing its version](#5-the-model-getting-it-changing-its-version)
- [6. Study packs and other content](#6-study-packs-and-other-content)
- [7. Tests and on-phone checks](#7-tests-and-on-phone-checks)
- [8. Logs and observability](#8-logs-and-observability)
- [9. Privacy and safety rules (must keep)](#9-privacy-and-safety-rules-must-keep)
- [10. Branches, commits, what never goes in git](#10-branches-commits-what-never-goes-in-git)
- [11. iOS](#11-ios)
- [12. Where to read more](#12-where-to-read-more)

---

## 1. Quick start (Mac or Linux, Android)

**What you need**
- **Android Studio** (latest stable). In SDK Manager, install Android SDK Platform 36, **NDK 27.1.12297006** and
  **CMake 3.22.1**. The JDK 17 bundled with Android Studio is fine.
- An **arm64 Android phone or tablet**, Android 8.0 or newer (minSdk 26, targetSdk 36), with **at least 4 GB of
  RAM** (Pawan, 20 Dec 2026: only 4 GB and up are targeted, phones and tablets alike). The test phone is an OPPO CPH2681 (sold as 4 GB; Android reports
  3.5 GB, so a "4 GB" phone shows about 3.5–3.8 GB). With the model the app uses about 500–620 MB
  (`docs/PHONE_CHECK_2GB_2026-12-20.md`).
  The x86 emulator can build with `-PnoOnnx`, but it cannot run the model.

**Files that are not in git.** Ask for them; they are on the GPU PC.

| File | Where it goes | Without it |
|---|---|---|
| `sherpa-onnx-static-link-onnxruntime-2.0.4.aar` (Hindi speech, 42 MB, Apache-2.0) | `android/app/libs/` | Still builds (`src/nosherpa`); Hindi voice uses the model's own ear, which is less accurate |
| `anulm.pte` + `anulm.json` (the model) | on the phone, see §5 | App runs. Study screens work; the chat asks to download the model |

**Build, test, install** (from `android/`):

```
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"   # Mac
./gradlew :app:testDebugUnitTest :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Some tests need the PC's model files: `VectorSearchTest` and the pack-store JDBC tests. They read paths from
`ANULM_EMBED_DIR` / `SQLITE_VEC_PATH` and skip themselves when those are not set.

**Open a screen directly** (debug builds). Useful for screenshots and checks:

```
adb shell am force-stop ai.anulm.mobile
adb shell am start -n ai.anulm.mobile/.MainActivity --es kid <route> --es lang hi
```

Routes:
- tabs and screens: `home`, `onboarding`, `settings`, `chat`, `english`, `words`, `words:family`, `reading`, `level`, `memory`, `me`, `todo`, `progress`, `check`, `parents`;
- subject: `subject:<pack>`;
- chapter: `chapter:<pack>:<n>`, `learn:<pack>:<n>`, `practice:<pack>:<n>`, `scene:<pack>:<n>:0`;
- test paper: `sheet:<pack>`.

Pack ids look like `class6_science` (`Nav.kt`).

**Release and store builds**

| Build | Command | Notes |
|---|---|---|
| Release | `./gradlew :app:assembleRelease` | Signed with `android/keystore.properties`, which is not in git; without it the debug key is used. Starts in about 0.6 s on the test phone |
| Answers on a phone | `python3 android/tools/e2e/run.py --apk <debug apk> --out docs/E2E_AUTO.md` | 112 fixed questions (books, sums, phone tools) marked by rule, no model as judge. The phone must be unlocked |
| Tester APK | `zsh android/tools/tester_apk.sh "what is new"` (from the repo folder) | Tests, the answers on a free phone, release build, copy in `apk/` with a changelog line. Raise the version first |
| Store bundle | `./gradlew copyModel :app:bundleRelease` (`-PanulmModel=<path to .pte>`) | `app-release.aab` carries the model in the install-time asset pack `model_pack` |
| Bundle on a phone | `./gradlew copyModel installBundle` | Installs it the way Play would |

## 2. Repository map

| Path | What |
|---|---|
| `android/app` | The app: kid screens, chat, copy check, voice, Learn/Practice, parents' section. JVM tests are in `src/test` (over 500 tests) |
| `android/anulm-sdk` | The SDK the app calls: ExecuTorch model runtime (`AnuLMEngine`), tool-call grammar (`decode/`), graph runner (`graph/`), pack store (SQLite FTS5 + sqlite-vec, C in `src/main/cpp`, `rag/`), `MemoryStore`, `ModelDownloader` |
| `android/anulm-study` | On-device event log (class chosen, chapter opened, timings; never questions or answers) and its Settings screen. See its README |
| `android/model_pack` | Install-time asset pack that carries `anulm.pte` in a store bundle. The file itself is not in git |
| `android/app/src/main/assets` | Study packs, word lists, level check, reading passages, animation engine, the model manifest (§6) |
| `docs/` | Design and process documents (§12) |
| `docs/review/` | App review, UI issue list, play-and-rewards and learning-agents plans, screenshots |

## 3. Architecture

```
MainActivity
 └─ KidShell (Nav.kt: a stack of Routes; 4 bottom tabs: पढ़ो · जाँचो · भाषा · मेरा)
     ├─ kid screens (KidHome, SubjectScreen, ChapterScreen, LearnUi, ProgressScreen, ...)  ── KidViewModel (Nav.kt)
     │        profile, progress, mastery, today's plan: on the phone (SharedPreferences / private files)
     └─ chat (Ui.kt AnuApp)  ── ChatViewModel: one background thread owns the model
              │
              ├─ KidSafety      every child question first: pattern rules, no model, cannot be talked around
              ├─ Agent          planner: rules → safety card → exact arithmetic → model intent label → steps
              ├─ Assistant      one question → one answer: study packs first (pack store search), then the model
              │     └─ CalcSteps / HintFirst   sums are worked out in code; the child gets a hint before the answer
              └─ Tools          a step runs; calls, SMS, alarms only open Android's own screen for the person to finish
anulm-sdk: AnuLMEngine (ExecuTorch .pte) · ToolCallGrammar · Graph/AgentGraph/RagGraph · PackStore · MemoryStore · ModelDownloader
```

**Principles behind the code**
- **Offline first.** The study screens work with no model at all, because packs carry lessons, questions and answers. The model adds the free chat, its own explanations, and the voice tutor.
- **The model never does what code can do exactly.** Arithmetic (`CalcSteps`), tool arguments such as times and numbers (rules in `Agent`), and answer checking (`Learn.judge`) are all done in code.
- **One state holder per area.** `KidViewModel` holds the kid app's state and `ChatViewModel` holds the model, voice and lessons. Composables only read state and call these view models.
- **Ports keep the PC reference.** `Agent`, `MultiStep`, `ToolCall`, `CalcSteps`, `SpeechGate` and `Knowledge` are ports of Python files in the main repo. Each one's unit test replays the Python's golden cases.

## 4. App code, file by file

All app code is in `android/app/src/main/java/ai/anulm/mobile/`. Every file opens with a doc comment saying what it
is; the list below is the map.

**Shell and navigation**
- `MainActivity`
- `KidShell` (the kid app)
- `Nav.kt` (routes, `KidViewModel`, debug routes)
- `TabScreens` (the जाँचो and मेरा tabs)
- `VoiceOnboarding` + `OnboardHear` (the first start, by voice), `Onboarding` (class grid, buddies), `Welcome` (splash and tour)
- `Permissions` (says why before Android's own box)

**Kid screens**
- `KidHome`, `SubjectScreen`, `ChapterScreen`, `ProgressScreen`, `SettingsScreen`, `MemoryScreen`, `TodoScreen`, `ParentsScreen`
- `EnglishScreen`, `WordsScreen`, `ReadingScreen`, `LevelCheckScreen`
- `AnimPlayer` (moving pictures), `PlanCard`

**Shared UI**
- `KidUi` (cards, chips, rings, top bar, `.fit()` for Hindi line height, `soft()`/`onSoft()` colours)
- `Theme`, `Brand`, `ClassArt` (each class's tile), `SubjectArt`
- `Anu` (the mascot अनु and its moods), `Celebrate`, `Depth`, `Lite` (lighter look on low-memory phones)

**Learning**
- `Learn` (lesson steps, answer judging, "guess first") and `LearnUi` (Learn, Practice, test paper check)
- `Practice`, `CopyCheck`, `PointCheck`, `PhotoMarks`, `PhotoQuality`, `Ocr`, `PageText`
- `Mastery` (per-skill level), `Progress`, `TodayPlan`, `StudyPlan`, `LevelCheck`, `ReadingMeter`, `ReadAloud`, `Words`, `SpeakEnglish`, `Pron`

**Chat and agent**
- `Ui.kt` (chat screen)
- `ChatViewModel`
- `Assistant`, `Agent`, `AgentPrefs`, `AgentCheck`
- `MultiStep`, `ToolCall`, `Tools`, `CalcSteps`, `HintFirst`, `KidSafety`, `Knowledge`, `AnswerBank`, `Roman` (Hinglish), `Spoken` and `NumWords` (number words)

**Memory and parents**
- `StudyMemory` (facts, diary, plan, parent notes on the SDK's `MemoryStore`)
- `ParentView`, `Memory`, `ChatStore`, `Profile`, `Todo`, `Reminders`, `StudyReminder`

**Voice**
- `Speaker` (TTS, karaoke via `Karaoke`), `Recorder`, `LiveVoice`, `Vad`, `SpeechGate`, `HeardCheck`
- `IndicConformer` (Hindi ear, ONNX Runtime), `StreamingAsr` (the older one, sherpa-onnx)
- `NeuralSpeech`, `TtsEngine`, `HindiG2p`, `VoiceText` (अनु's own voice, Kokoro)

**Search**
- `StudyPack` (packs)
- `Embedder` + `GemmaTokenizer` + `GemmaQueryEmbedder` (EmbeddingGemma meaning search, ONNX Runtime)
- `VecMath`, `NotesSearch`

**Developer only**
- `DevTools` (adb benchmarks, logcat tag `AnuLMBench`)
- `DevRagBench`, `CrashLog` (local only)

## 5. The model: getting it, changing its version

The phone model is **AnuLM-Omni-400M**, exported to ExecuTorch. It is two files: `anulm.pte` (about 508 MB) and
`anulm.json` (its config). They are published on Hugging Face in the public repo `toonist/AnuLM-Omni-400M`, with one
folder per version (`docs/MODEL_VERSIONS.md` has scores and dates).

`ModelStore.kt` looks for the model in this order:

1. **The app's external files folder.** This is for developers:
   ```
   adb push anulm.pte  /sdcard/Android/data/ai.anulm.mobile/files/anulm.pte
   adb push anulm.json /sdcard/Android/data/ai.anulm.mobile/files/anulm.json
   ```
   The "Choose model file" option in the chat menu writes the same place.
2. **The install-time asset pack** (`model_pack`), when the app came from the store bundle (§1).
3. **Offline-mode download.** When there is no model, the chat shows "अनु को डाउनलोड करो".
   - It is one tap, not automatic. It warns on mobile data and resumes after a break.
   - The SDK's `ModelDownloader` fetches exactly the files in `app/src/main/assets/model_manifest.json` and checks each one's size and SHA-256.
   - The manifest is pinned to one Hugging Face commit, so the files cannot change under the checksums.
   - After the download, everything runs offline.

**What the manifest points at today:** **v24**, folder `v24/` at commit `fa19120`. `anulm.pte` sha256 is `9689eaa7…`; the full table is in `docs/MODEL_VERSIONS.md`. It was v11 until 19 Dec 2026.

**To change the model version that phones download:**
1. Find the version's folder and commit on Hugging Face (`docs/MODEL_VERSIONS.md`).
2. Get each file's size and SHA-256. The Hugging Face tree API gives the LFS `oid`, which is the SHA-256:
   `curl -s https://huggingface.co/api/models/toonist/AnuLM-Omni-400M/tree/<commit>/<folder>`.
   You can also download a file and run `shasum -a 256` on it.
3. Edit `assets/model_manifest.json`:
   - `version`;
   - each file's `url`, as `https://huggingface.co/toonist/AnuLM-Omni-400M/resolve/<full commit>/<folder>/<file>`;
   - each file's `size` and `sha256`;
   - the `note`.
4. Check it on a phone: clear the app's data, open the chat, download, and ask a few questions. Then add a line to `docs/MODEL_VERSIONS.md` and `docs/PC_MAC_SYNC.md`.
5. Debug builds read `files/model_manifest.json` on the phone instead, if it is there. Use it to try a manifest without rebuilding.

**Other downloads**
- The Hindi ear (IndicConformer, 137 MB, Apache-2.0) downloads the first time Hindi voice is used. Its manifest is `assets/asr_conformer_manifest.json`.
- अनु's voice (Kokoro, 148 MB, Apache-2.0) follows the model on Wi-Fi, or from Settings › किसकी आवाज़. Its manifest is `assets/kokoro_manifest.json`.
- The meaning-search model is listed in `assets/embed_manifest.json`.

## 6. Study packs and other content

| Asset | What | Made by |
|---|---|---|
| `assets/packs/*.pack` | One class and subject each: chapters, learn steps (mcq / short / blank, hints, explanations), practice questions, answer keys, scenes | `edtech/packs/build_pack.py` in the main repo. The team's own writing; **no NCERT or Board text** (`docs/CLASS_PACKS.md`) |
| `words_en_v1.json`, `speak_en_v1.json`, `talk_en_v1.json` | English for Hindi speakers | The team |
| `level_maths_v1.json` | Maths level check | The team |
| `read_meter_hi_v1.json` | Hindi passages for the reading-speed meter | The team |
| `practice_v1.json` | Practice sets | The team |
| `knowledge.json` | Health, money-safety and government-service answers (full assistant mode) | The team |
| `anim/engine.html` + scenes | The offline animation engine and scenes | The team |
| `lottie/anu.json`, `star.json`, `trophy.json` | अनु (one marker per mood) and the star and trophy celebrations | The team, from code: `android/tools/lottie/make_lottie.py` (`docs/MASCOT.md`) |
| `res/raw/snd_right.wav`, `snd_wrong.wav`, `snd_done.wav` | The short sounds for right, try again and done | The team, from code: `android/tools/sounds/make_sounds.py` (`docs/MASCOT.md`) |
| `licenses/` | Third-party licences | — |

Packs and content come from the PC side; the hand-over format is in `docs/PC_MAC_SYNC.md`.

## 7. Tests and on-phone checks

**Unit tests:** `./gradlew :app:testDebugUnitTest`. That is over 650 JVM tests, all green on `mac/full-app-study`; 2 are skipped when the PC's files are missing. They cover:
- the agent's golden plans, the multi-step loop and the tool-call grammar;
- calculator steps;
- answer judging, mastery, progress, today's plan and study plan;
- copy check, child safety, memory and Hinglish;
- the app's whole answer path without the model (`AppAnswersTest`): the e2e questions, the PC's 160 (keyword search and
  meaning search) and the saved spoken questions. It writes `android/app/build/app_answers.md`, and a change may not lower its floors.

**On-phone checks**
- Typed answers: `python3 android/tools/e2e/run.py` (silent). `questions.jsonl` has the parts book, held, fresh (never used to
  write rules), sum and tool. Results go to `docs/E2E_AUTO.md`.
- Chapter screens: `python3 android/tools/e2e/chapters.py [--quiet] [--class 10]`. `--quiet` plays nothing: no read aloud, no scenes.
- `DevTools.kt` has adb entry points (agent replay, benchmarks); results go to logcat tag `AnuLMBench`.
- UI changes are checked on the OPPO with screenshots. Before/after screenshots are in `docs/review/screens/`.
- Open UI issues are listed in `docs/review/UI_ISSUES.md`.

**Rules**
- Keep tests green before every commit.
- A new behaviour gets a unit test.
- A Python port keeps replaying its golden file.

## 8. Logs and observability

All of this stays on the phone (`docs/LOGGING.md`, `docs/SDK_LOGGING.md`):

| What | Where | How to read |
|---|---|---|
| App logs | logcat tag `AnuLM` (model and pack loading, Hindi ear, errors). Release builds drop v/d/i | `adb logcat -s AnuLM` |
| Events | Class chosen, chapter opened, timings. One JSON line each in logcat tag `AnuLMStudy`, and in `no_backup/events/events.jsonl` (about 1 MB max, never backed up) | Settings › इस फ़ोन की गतिविधि. A parent can share it from there with the system share sheet |
| Crashes | `files/crash/crash_<time>.txt` (last 5) | `adb shell run-as ai.anulm.mobile ls files/crash` (debug) |
| Events schema | `anulm-study/src/main/java/ai/anulm/study/Events.kt` | — |

**Never log** what a child typed, said, photographed or was answered, and never put exception messages in events.

## 9. Privacy and safety rules (must keep)

- **The INTERNET permission stays, for downloads only** (Pawan's decision, 19 Dec 2026; plan doc "AnuLM Study App — पूरा Plan"):
  the model, voices, speech (ASR), knowledge packs and open books. A child's data (what they type, say, photograph or scan,
  their books and progress) never leaves the phone. No account, no Gmail, no sign-in of any kind.

**Nothing leaves the phone**
- No analytics, no server, no accounts.
- The only network use is downloading the model, the Hindi ear, अनु's voice and the meaning-search model, all named in manifests and checked by SHA-256.
- Pooled analytics across children is designed but **not built**. Anything that would send data off the phone needs Pawan's yes and a privacy note first.

**Child data stays on the device**
- Profile, progress, memory, chats, to-dos and events are all in the app's private storage.
- `allowBackup="false"`.
- The child can see and delete what the app remembers (मुझे क्या याद है). Parents see everything behind a grown-up check (बड़ों के लिए).

**Safety**
- `KidSafety` checks every child question before anything else.
- It refuses or redirects by category: self-harm, abuse, a stranger or a secret, deep sadness, running away, sexual, violence, drugs, personal data. For harm it points to a trusted grown-up and Childline 1098.

**The agent cannot act on its own**
- There is no CALL_PHONE or SEND_SMS permission.
- Phone actions open Android's own screen for the person to finish.
- New permissions need a line in `docs/PRODUCTION.md` saying why.

**Content and assets**
- No NCERT, Bihar Board or UP Board book text: those books are all rights reserved.
- Pictures and sounds must be our own or openly licensed, with the licence in `assets/licenses/`.

## 10. Branches, commits, what never goes in git

**Branches**

| Branch | What |
|---|---|
| `main` | Release line. Merged only after Pawan agrees |
| `mac/full-app-study` | The Mac's current work: kid app, study module, UI review |
| `mac/study-module` | Older Mac branch |
| `pc/sdk-model` | The PC's SDK and model integration |

**Never in git**
- the model (`*.pte`);
- the sherpa AAR;
- `keystore.properties` and signing keys;
- `local.properties`;
- any `.env` or token;
- any data from a child's phone.

**Commits:** small, with a message that says what changed and why. Run the tests before pushing.

## 11. iOS

Not started in code. `docs/CROSS_PLATFORM.md` has the plan:
- Kotlin Multiplatform for the shared logic (packs, judging, copy check, planner);
- SwiftUI screens;
- ExecuTorch's iOS runtime for the model.

It needs Xcode 16+ on a Mac.

## 12. Where to read more

| Doc | About |
|---|---|
| `docs/HANDOVER.md`, `docs/TESTERS.md` | Where the work stands and what is next; the guide for testers |
| `docs/E2E_CHECK_2026-12-20.md` | The end-to-end check on the OPPO: ears, voice, relevance of answers |
| `docs/PRODUCTION.md` | Privacy, permissions, store build, release checklist |
| `docs/ADAPTIVE_TUTOR.md` | Safe chat, context graph, plan, learning style, parents' section |
| `docs/CLASS_PACKS.md`, `docs/LANGUAGE_PACKS.md` | Pack format and how a class is loaded |
| `docs/MODEL_VERSIONS.md` | Model versions, scores, Hugging Face folders |
| `docs/PC_MAC_SYNC.md` | What moves between the PC and the Mac, and how |
| `docs/LOGGING.md`, `docs/SDK_LOGGING.md` | Logs and events |
| `docs/MASCOT.md`, `docs/branding/` | अनु, the icon and how it is generated |
| `docs/READING_METER.md` | Reading-speed meter |
| `docs/CROSS_PLATFORM.md` | iOS plan |
| `docs/MAC_TODO.md`, `docs/PC_TODO.md` | Work lists, including **Needs Pawan** |
| `docs/review/APP_REVIEW_2026-12-19.md` | Full app review with screenshots |
| `docs/review/UI_ISSUES.md` | Every UI issue found and its status |
| `docs/review/PLAY_AND_REWARDS_PLAN.md`, `docs/review/LEARNING_AGENTS_PLAN.md` | Plans for habit, games, the swipe feed and teaching agents |
