# Phone check, 20 Dec 2026 (OPPO CPH2681, 720x1604, 4 GB)

Debug build of `mac/full-app-study` at e6a3d2b, installed over the old one (the child's data kept), model v17 on the
phone. Pawan unlocked the phone and asked for the tests the emulator could not do; nothing in the phone's settings
was changed. Screens in `docs/review/screens/oppo_20dec/` (status bar cut off).

## Passed

| what | result |
| --- | --- |
| New look (type roles, corners) | home, subject, chapter, lesson, practice, chat, goals, diary, Me: as on the emulator, nothing cut or overlapping |
| Demo path | home › Science › chapter 3 › Learn (guess first, 5 steps) › chapter done › Practice › "इस पर पूछो" |
| Lesson: right answer | Lottie star, green tick, "शाबाश!", the "right" sound |
| Lesson: wrong typed answer | hint card, the soft "try again" sound; the choices step gets no sound |
| Chapter done | confetti, trophy and the "⭐ 2 / 5" card, then अनु cheering above the stars; the "done" sound |
| Practice score card | अनु by stars (thinking at 0 stars), totals, "मेरे उत्तर जाँचो" off until something is answered |
| Chat, cold start | a suggested Hindi question: answer from the Class 6 pack with its source in 17 s, model load included |
| Chat, typed English | "Why do we need protein?": pack answer in 5 s, read aloud with the word lit up |
| Goals | daily-goal chips, the week's bars, अनु in "no own goals yet", Hindi and English |
| Diary | today's study filled in by itself (9 min, 2 lines), mood faces, starters, Hindi and English |
| अनु | all 7 moods move (gallery, two frames 0.4 s apart); the phone gets the full look (4 GB) |
| Sounds | 6 plays in the lesson run, as expected (system player log) |
| Smoothness | home scroll, 6 swipes: 2.56 % janky frames, median 15 ms, 90th 18 ms (18 Dec: 2.8 %); PSS 541 MB with the model loaded |

## Fixed in this run

- Practice: a question left empty was marked like a wrong answer (red border, "0/1 ✗") while the score card above
  said "अभी बाकी". It now stays plain and says "अभी बाकी" / "not tried yet".

## Seen, not changed

- Today's lesson card on home: the three step rows do not respond to a tap; only "आज का पाठ शुरू करो" starts the
  lesson. A child may tap a row first.

## Needs a person

- Hindi voice input (the mic in Learn and chat, "बोलकर पूछो"), hands-free voice.
- Page scan and "कॉपी जाँचो" with the camera on a printed or written page.
- How the three sounds sound, and their loudness: the log shows them playing; with the phone on silent or vibrate
  they stay quiet by design.
- Voice speed and the Hindi read-aloud voice.
