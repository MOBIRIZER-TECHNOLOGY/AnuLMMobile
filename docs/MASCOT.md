# अनु, the mascot, and the lite look (research point 10, 19 Dec 2026)

## अनु (`Anu.kt`)

The app icon's tile (indigo → purple → saffron) grown into a small friend: a cream face, a sprout on top
("learning grows"), short arms and feet, a floor shadow that shrinks when it jumps (the 2.5D lift). Drawn with
Compose `Canvas` from shapes, so it needs no library and no image files, is sharp at any size, and is the team's own.

| Mood | Where | What it does |
| --- | --- | --- |
| HELLO | onboarding (each step), level result below class | waves, bobs, blinks |
| THINK | chat "सोच रहा है…", hint card before a try | looks up, three dots light in turn |
| OOPS | hint card after a wrong try | tilts, scratches its head, small mouth |
| CHEER | level result at class level | jumps, eyes closed in a smile, sparks around |
| IDLE | (spare) | stands and breathes |

With the phone's "Remove animations" or the lite look it is drawn still (one frame).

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

## Rive or Lottie

Not added and not measured: both play files a designer makes, and we have none yet. The drawn अनु covers the moods
the app uses now. When a designer delivers the character, measure the same screens the same way with the file in
Rive and in Lottie (frames, jank, APK size added, memory), and keep the drawn अनु as the lite look's still frame.
