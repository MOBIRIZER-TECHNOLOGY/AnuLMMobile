# 2 GB phone check, 20 Dec 2026 (Mac)

**Result:** without the model, the app works on a 2 GB phone. The model itself could not be tried on the
emulator. Its memory on a real 2 GB phone is still unknown, and it is the main open question. The check found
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

## With the model

- On this emulator the model cannot run. ExecuTorch stops with SIGILL on `rdsvl`, an SME instruction:
  - The M4 Mac's emulator tells Android the CPU has SME2, but cannot actually run it.
  - With SME turned off, the emulator does not boot.
- This is an emulator artifact. Real 2 GB phones (Cortex-A53/A55) do not report SME, and the OPPO's A55 runs the
  model.
- Its memory on a 2 GB phone is not measured. On the OPPO the app uses about 541 MB with the model (the 508 MB
  file is mapped from storage). A 2 GB phone has 540–700 MB free, so it would be very tight: expect slow answers
  while pages are read back from storage, and other apps being closed.
- **Needs:** one real 2 GB phone (for example a Redmi A-series or Galaxy A03 Core) to measure load time,
  answer time and memory. Or the PC can decide on a smaller model for phones under 3 GB.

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
