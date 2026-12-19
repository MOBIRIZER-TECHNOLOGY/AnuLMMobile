# अनु, the mascot, and the lite look (research point 10, 19 Dec 2026)

## अनु (`Anu.kt`, `assets/lottie/anu.json`)

The app icon's tile (indigo → purple → saffron) grown into a small friend: a cream face, a sprout on top
("learning grows"), short arms and feet, a floor shadow that shrinks when it jumps (the 2.5D lift).

Since 19 Dec it is a **Lottie** file, `anu.json` (92 KB), made from code by `android/tools/lottie/make_lottie.py`
with the same shapes and sizes as the Canvas drawing it replaced: our own art, remade on any machine with
`python3 tools/lottie/make_lottie.py` (from `android/`, no packages), reviewed as a diff. Each mood is a **marker**
in the file and loops on its own; `Anu(mood)` plays that marker, so every screen kept its call.

| Mood (marker) | Where | What it does |
| --- | --- | --- |
| HELLO (`hello`) | onboarding (each step), home card, level result below class | waves, bobs, blinks |
| THINK (`think`) | chat "सोच रहा है…", hint card before a try, guess-first | looks up, three dots light in turn |
| OOPS (`oops`) | hint card after a wrong try | leans, scratches its head, small frown |
| CHEER (`cheer`) | level result at class level, book quiz | jumps (shadow shrinks), eyes shut in a smile, sparks |
| LISTEN (`listen`) | the side dock while the microphone is open | hand to the ear, sound arcs come in |
| SPEAK (`speak`) | the side dock and home card while the voice reads | talks and gestures; the mouth follows the words |
| IDLE (`idle`) | (spare) | stands, breathes, blinks |

**The mouth while speaking.** The group `speak_mouth` is scaled from code each frame (Lottie dynamic properties,
`LottieArt.mouthScale`): when the voice reports a word, the mouth opens to that word's sound, as before; between
words, or with a voice that reports none, the file's own talking loop runs.

**A designer's file** can replace `anu.json` if it keeps the seven marker names and the `speak_mouth` group;
`LottieArtTest` checks exactly that (and that no state's layers show through another's loop).

With the phone's "Remove animations" or the lite look, अनु is one still frame (the marker's first frame): nothing
is drawn after that. MainActivity loads the file at start, so अनु is there on the first frame of home.

## Effects (`Celebrate.kt`, `assets/lottie/star.json`, `trophy.json`)

Made by the same script. The confetti and sparks stay drawn in code.

| Effect | When |
| --- | --- |
| `star.json`: a star pops in turning, rays shoot out, sparkles twinkle (1.2 s) | a right answer (`CelebrateKind.STAR`) |
| `trophy.json`: a trophy drops in and squashes on landing, a burst of light turns behind it, sparkles (2 s) | a goal met (`TROPHY`: the daily goal, an own goal ticked) and a chapter finished (`PARTY`, above the message card) |

None of it plays with reduced motion or the lite look (as before).

## Lite look (`Lite.kt`)

On: no looping motion (अनु, floating pictures, list entrances, the splash's drift) and no depth shadows.
Settings › चमक-दमक: अपने-आप (default), पूरी, हल्की. Auto turns it on when Android says the phone is low-RAM or it
has under 2.5 GB in total (that is the "2 GB" class; "3 GB" phones report about 2.8 GB and stay full).

## Measured on the OPPO CPH2681 (4 GB), 19 Dec, `dumpsys gfxinfo`, 10 s still on the screen

| Screen | Look | Frames | Janky | p50 / p90 |
| --- | --- | --- | --- | --- |
| Onboarding, अनु waving | full | 607 | 0 | 12 / 17 ms |
| Onboarding | lite | 0 (nothing moves) | 0 | n/a |
| Home | full | 608 | 0 | 14 / 17 ms |
| Home | lite | 0 | 0 | n/a |

## Rive or Lottie (decided 19 Dec; both were approved by Pawan)

**Lottie now** (`com.airbnb.android:lottie-compose:6.7.1`, Apache-2.0, a 0.43 MB library, plain Java/Kotlin):
its files are JSON, so we make them ourselves from code until a designer delivers, and a designer's After Effects
or LottieFiles export drops in later.

**Rive waits for a designer's `.riv`**: a `.riv` can only be made in the Rive editor (the paid-plan question is still
open in the plan doc), and the library is 14 MB of native code for four CPU types. Nothing to play yet, so adding it
would only make the APK bigger. If a designer makes अनु in Rive with a state machine, measure it the same way.

### Lottie against the drawing, OPPO CPH2681 (4 GB), 19 Dec, home with अनु waving, full look, 10 s idle × 3

| Build | Frames | Janky | p50 / p90 | GPU p50 / p90 |
| --- | --- | --- | --- | --- |
| Drawn अनु (Canvas, build of 18:14) | 605, 604, 604 | 0, 0, 1 (0.17 %) | 16-17 / 17-34 ms | 3-4 / 4-20 ms |
| Lottie अनु | 565*, 605, 605 | 11*, 0, 0 | 15-16 / 17-18 ms | 3 / 4 ms |

\* the first run straight after installing (the app is still being compiled then); the next two are like the drawing.
APK: +0.43 MB library before shrinking, +118 KB of JSON. Memory with the model loaded read 502 MB against 487 MB
before, within the run-to-run noise of a loaded model; worth a closer look on a 2 GB phone (where the lite look shows
one still frame anyway).
