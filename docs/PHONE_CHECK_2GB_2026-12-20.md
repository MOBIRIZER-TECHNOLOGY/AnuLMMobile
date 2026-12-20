# 2 GB phone check, 20 Dec 2026 (Mac)

**Result:** without the model, the app works on a 2 GB phone. With the v17 model loaded (emulator, see below), it
also ran a chat, a quiz and a page scan without being stopped. But the app then uses about 490–620 MB, and the
phone's low-memory killer stopped 4 background apps as the model loaded.

**Pawan's decision (20 Dec, later): the real 2 GB phone test is dropped for now. The app's stated minimum is a
phone with 4 GB of RAM** (README, the store listing in `docs/PRODUCTION.md`, the model download screen). No
smaller model for now. The script below stays ready, and works for any phone (`-s <serial>`). The check found
one real bug (a model that crashes while loading took the whole app down at every start), which is now fixed.

## The phone

- There is no real 2 GB phone here, so the check ran on an emulator made for it: `AnuLM_2GB`.
  - Android 15, 720×1600 at 320 dpi, the same size in dp as the OPPO.
  - App heap limit 192 MB.
- The Android 15 image forces at least 2560 MB of RAM. To match a 2 GB phone in use, 680 MB of random,
  incompressible data was held in a RAM disk. That left **540–700 MB free**, which is about what a "2 GB" phone
  has with its own apps running.
- The lite look turned on by itself (the phone reports under 2.5 GB).
- Frame timing could not be measured: the headless emulator draws in software. The OPPO numbers from
  `PHONE_CHECK_2026-12-20.md` stand.

## Without the model (a child who has not downloaded अनु's brain yet)

Each screen was opened cold:

| Screen | Start | Memory (PSS) | Phone free |
|---|---|---|---|
| Home | 1.2 s | 183 MB | 558 MB |
| Lesson (Class 6 science, ch 4) | 0.8 s | 170 MB | 551 MB |
| Practice | 0.8 s | 189 MB settled (306 MB peak while opening) | 539 MB |
| My books | 0.9 s | 177 MB | 564 MB |
| Words | 1.0 s | 177 MB | 549 MB |
| Level check | 1.0 s | 266 MB while opening | 542 MB |
| Progress, goals, diary, settings | 1.1–1.5 s | 178–188 MB | 526–537 MB |

- **No low-memory kills** in the whole run.
- **Camera scan:** the camera app opened on top, took a page and came back. The app was still the same process,
  and the scan went on. This is the riskiest moment on a small phone.
- Start times are on the Mac's fast CPU. A real 2 GB phone (Cortex-A53) will be slower, probably 3–5×.

## With the model: first try

- On this emulator the model could not run at first. ExecuTorch stops with SIGILL on `rdsvl`, an SME instruction:
  - The M4 Mac's emulator tells Android the CPU has SME2, but cannot actually run it.
  - With SME turned off, the emulator does not boot.
- This is an emulator artifact. Real 2 GB phones (Cortex-A53/A55) do not report SME, and the OPPO's A55 runs the
  model.
- Its memory on a 2 GB phone is not measured. On the OPPO the app uses about 541 MB with the model (the 508 MB
  file is mapped from storage). A 2 GB phone has 540–700 MB free, so it would be very tight: expect slow answers
  while pages are read back from storage, and other apps being closed.
- **Fixed for the emulator:** the line `kernel.parameters = arm64.nosme` in `~/.android/avd/AnuLM_2GB.avd/config.ini`
  hides SME from Android, and then the model runs (next section).

## With the model: the memory check (emulator results)

**These are emulator results.** The memory numbers carry over to a phone; the times do not, because the Mac's CPU
is several times faster than a 2 GB phone's.

`android/tools/phone_check/mem_check.sh` (with `--es memcheck`, `ChatViewModel.runMemCheck`) runs these steps with
the model kept loaded:

1. The model loads.
2. One chat answer comes from the model (Hindi).
3. One practice quiz runs on its screen (Class 6 science, chapter 4, 9 questions).
4. One page scan (the pack's example page, 13 lines) runs, then a question about it.

Throughout, it logs every 2 s the app's PSS, the phone's free memory and the step. It also collects low-memory
kills and crashes.

Run 1 (fresh boot, about 700 MB free at the start):

| Step | App peak (PSS) | Phone free, lowest | Time on the Mac |
|---|---|---|---|
| Model load | 487 MB | 354 MB | 2.1 s |
| Chat (model answer) | 536 MB | 347 MB | 0.7 s |
| Quiz | 488 MB | 369 MB | 2.5 s |
| Page scan + question | 587 MB | 384 MB | 1.2 s |

- **Low-memory killer:** it stopped 4 background apps as the model loaded (`low watermark is breached`). It never
  stopped AnuLM.
- **No crash.**
- Run 2, straight after, needed no kills (those apps were already gone); the app peaked at 624 MB during the scan.

What this means for a real 2 GB phone: the app with the model needs about 500–620 MB, and about 350–400 MB stays
free. So it should work, but every other app gets pushed out, and switching to WhatsApp and back may restart
other apps. Speed is the unknown: on a Cortex-A53 phone, loading and answering will be much slower than here. Only
the real phone shows that.

## Running it on a real 2 GB phone

What Pawan needs to plug in:

- **The phone:** any Android 8 or later phone with **2 GB RAM**, for example a Redmi A1/A2 (2 GB), a Galaxy
  A03 Core or M02, or an Android Go phone.
- **Free storage:** about 1 GB (app 118 MB, model 508 MB).
- **Developer mode:** on the phone, Settings › About phone, tap "Build number" 7 times. Then in Developer options,
  turn on **USB debugging**.
- **Connect:** a USB **data** cable to this Mac. Tap **Allow** on the phone's "Allow USB debugging?" prompt.
  Keep the phone unlocked during the run (about 3 minutes, plus 1 minute to copy the model).

Then on the Mac:

```
cd android && ./gradlew :app:assembleDebug
tools/phone_check/mem_check.sh -s <serial from adb devices> -m <folder with anulm.pte and anulm.json> -l hi
```

- The first time, the app's first screens (language, board, Class 6) are done by hand or over USB.
- The results go to a `mem_check_<phone>_<time>/` folder: `summary.txt`, `samples.csv`, `steps.log`, `kills.log`
  and `crash.log`.

## Found and fixed

**A model that crashes while loading took the whole app down at every start.** The first try on the emulator
crashed the app 2 seconds after opening, every time, so even books and lessons could not be used. The same would
happen on a phone with a damaged model file or a CPU the runtime gets wrong.

`ModelGuard.kt` fixes this:

- A mark is written to disk before the native load and cleared after it.
- When two starts in a row die while loading, the model is not loaded again by itself. From Android 11 on, the
  phone's own exit reason is used, so the child closing the app during loading does not count.
- The chat then says "अनु इस फ़ोन पर अभी नहीं जाग पाया … किताबें, पाठ, अभ्यास और शब्द उसके बिना भी चलते हैं".
  A grown-up can tap "फिर से जगाकर देखो". If that try crashes too, the next start stops at once.
- Checked on the emulator: crash, crash, then the app opens and works.
- `ModelGuardTest` (2 tests).

## Screens

`docs/review/screens/2gb/`: `home.jpg`, `lesson.jpg`, `books_scan.jpg`, `model_stopped.jpg`.
