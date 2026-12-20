# Demo checklist (Android, OPPO CPH2681)

Pawan, 20 Dec 2026: "फीचर को फ्रीज कर लो" and "अब डेमो रेडी करो। हमें ना बेसिक डेमो अब दिखाना है।"
No new features from here on; only bugs, speed, stability and this demo. Kept up to date as fixes land.

## Before the demo (on the phone)

| what | state |
|---|---|
| App | debug build of `mac/full-app-study` (install: `adb install -r app/build/outputs/apk/debug/app-debug.apk`; the child's data stays) |
| Model | **v23** in `Android/data/ai.anulm.mobile/files/anulm.pte` (sha256 `393dc5bf…7d3c`, checked on the phone). A new phone downloads v23 itself (since 24dac88). |
| अनु's voice (Kokoro) | `files/tts/kokoro/` on the OPPO (148 MB, copied by adb). Not downloadable yet: needs the files on HF (asked Pawan). Without them the phone's own voice speaks. |
| Hindi ear | IndicConformer, on the OPPO (`files/asr_hi_conformer/`, 137 MB). A new phone downloads it the first time (needs the internet once). |
| Class packs | in the APK (class 6 maths, science, English, Hindi; class 10 maths Hindi). |
| Phone | charged; sound on (silent mode mutes the lesson sounds by design); unlocked by Pawan. To show "no internet", Pawan turns on airplane mode himself. |

## The demo flow (about 6 minutes)

Each step: what to tap, what should happen, and where it was last checked.

| # | step | what to show | checked |
|---|---|---|---|
| 0 | First start, by voice (optional: open with `adb shell am start -n ai.anulm.mobile/.MainActivity --es kid onboarding`) | अनु asks aloud and the mic opens by itself: language, name (said back: "तो तुम्हारा नाम … है, सही?"), लड़का/लड़की, class, board, hardest subject; the child only speaks. Big buttons if the ear doesn't get it. Then a buddy and home |  20 Dec, spoken to from a speaker: language, "हाँ", "लड़का" and the board heard right; the name आरव came back as "आरम" (say "नहीं" and repeat); "छठी कक्षा" missed, so tapped. Needs a quiet room |
| 1 | Open the app | अनु waves on home; today's lesson card near the top; streak and goals |  ✓ 20 Dec |
| 2 | Today's lesson › "आज का पाठ शुरू करो" | Learn: guess first, then short steps with the moving picture, read aloud in अनु's voice |  ✓ 20 Dec (steps open; the sound not judged) |
| 3 | Answer a step right, then one wrong | star, "शाबाश!" and the sound; a hint and the soft "try again" |  ✓ 20 Dec ("शाबाश! ⭐", hint "लगभग! …") |
| 4 | Finish the chapter | confetti, trophy, stars; today's card ticks the step |  ✓ 20 Dec (trophy, 5/5, today's card done) |
| 5 | Practice on the chapter | answer a few; "मेरे उत्तर जाँचो" asks about the blanks; marks, "बाकी करो" / "फिर से करो" |  ✓ 20 Dec ("अभी 9 सवाल बाकी हैं", marks, both buttons) |
| 6 | Chat (typed, Hindi) | a suggested class 6 question: the answer from the book with its source, read aloud |  ✓ 20 Dec (class 6 science, with the source) |
| 7 | Chat by voice (hands-free) | ask "पौधे अपना भोजन कैसे बनाते हैं?": the Hindi ear writes it, v23 answers, अनु speaks |  ✓ 20 Dec: heard exactly, answer 5.5 s after the question. In a noisy room it also takes the room's talk as questions |
| 8 | Chat: a question not in the book | "किताब + मेरी जानकारी": the model's own answer with the amber "पक्का नहीं" badge |  ✓ 20 Dec, after a fix ("moon" had matched "moong"): "Not sure · Anu's guess" |
| 9 | English › Words | pick a word, hear it; Family topic |  ✓ 20 Dec (Family opens, 8 words) |
| 10 | English › Speak | say a sentence, get the pronunciation check |  not yet (needs a quiet room) |
| 11 | Reading speed | read a Hindi story for a minute: words per minute |  not yet (needs a quiet room) |
| 12 | Me › Goals and Diary | a daily goal; today's diary filled in by itself |  ✓ 20 Dec |
| 13 | Parents (gate) | the child's map: what is strong, what needs work |  ✓ 20 Dec (the gate; not opened inside) |
| 14 | Settings › किसकी आवाज़ | अनु / अनु 2 / फ़ोन की, each says "नमस्ते!" |  ✓ 20 Dec (the three voices listed; not switched) |
| 15 | Airplane mode (Pawan) | everything above still works: the model, ear and voice are on the phone |  Pawan |

## Known weak spots (say them, or steer around them)

- **Voice reply speed:** अनु's own voice (Kokoro) takes 2–3× the length of the speech to make it on this phone. The
  first words now come after a short first piece, but a long answer still has pauses. The phone's voice is quicker.
- **Hindi word problems:** v23 (and v17) get Hindi sums wrong: "मेरे पास बारह आम थे, मैंने पाँच खा लिए, कितने बचे?" →
  "दस" (with digits: "यह मुझे नहीं पता"). The English one is right with the calculator step ("12 - 5 = 7"). Show
  maths in English, or a book question in Hindi. Point for the PC: Hindi word problems through the calculator step.
- **Hindi ear:** IndicConformer now (half the errors of the old ear); it can still miss a word now and then.
- **English by voice** uses the model's own ear: weak on short words ("attract" → "trac").
- **v23:** timers are weaker than v17; school answers are good only from the book packs (keep "किताब + मेरी जानकारी").
- **Camera flows** (page scan, कॉपी जाँचो) need a printed or written page; check them by hand before the demo.

## Left before the demo

- [ ] UI pass C6–C100 (an agent is fixing them; C1–C5 and the gender lines are done)
- [ ] Walk steps 1–14 on the emulator (phone and tablet sizes), then on the OPPO when Pawan unlocks it
- [ ] Tablet layout check (8" and 10")
