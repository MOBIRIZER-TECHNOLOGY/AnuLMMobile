# Reading-speed meter, पढ़ने की रफ़्तार (research point 7, 19 Dec 2026)

**Where:** भाषा tab › पढ़ने की रफ़्तार. Results also appear in बड़ों के लिए (map and list).

## How it works

1. **Pick a story.** The child gets one of our own Hindi stories at their level (`assets/read_meter_hi_v1.json`,
   two per level):

   | Level | Words |
   | --- | --- |
   | Class 1 | 21-25 |
   | Class 2 | 45-49 |
   | Class 3 | 68-72 |
   | Class 4+ | 82-83 |

   A Class 3 story is longer than a minute at the target, so the minute decides.
2. **Read aloud.** The child taps the mic and reads aloud. The reading ends after 3 s of quiet, at 60 s, or on
   "बस, पढ़ लिया".
3. **Listen.** The Hindi ear (indic-lekhan, sherpa-onnx) turns the reading into text on the phone. The big model is
   not needed.
4. **Match.** `ReadAloud.reached` finds how far the child got: the prefix of the story that the heard words fit best.
   `ReadAloud.check` then lines up the heard words with that prefix. A word counts as right when it is close (the ear
   spells Hindi loosely).
5. **Score.** WCPM is the words right × 60 ÷ the seconds from the first sound to the last. Accuracy is the words right
   ÷ the words reached.
6. **Band.**
   - Class 1 has no speed target, so accuracy decides the band.
   - Other classes:

     | Band | Rule | Mascot |
     | --- | --- | --- |
     | Met | WCPM at or above the target | CHEER |
     | Growing | WCPM at or above half the target | HELLO |
     | Start | below half the target | OOPS |

7. **Keep.** The last 30 results are kept on the phone (`reading_log` in the kid preferences).

## Targets

The targets are NIPUN Bharat's oral reading fluency goals (Ministry of Education, 2021):

| Class | Target (words read correctly per minute, with comprehension) |
| --- | --- |
| 2 | at least 45 |
| 3 | at least 60 |
| 4 and up | 60, kept as the floor (NIPUN covers only up to Class 3) |

The screen says "निपुण भारत". Pawan should check these numbers against the official document before showing
them to schools.

## Checked on the OPPO CPH2681 (19 Dec)

The readings are Mac TTS (Lekha) of the "प्यासा पौधा" story, fed through the debug `--es readwav`.

| Reading | WCPM | Words right | Mascot |
| --- | --- | --- | --- |
| Slow, stops after 45 words (46.6 s) | 55 | 43 of 45 (95 %) | "अच्छा!" |
| Whole story (25.8 s) | 151 | 65 of 72 (90 %) | "शाबाश!" |

The words the ear heard differently were underlined: पत्तियाँ, झुक, जड़ में.

**Bug found and fixed.** The Hindi ear stopped every recording at 20 s (the live-mode cap), so a longer reading or
spoken question came back empty. `hearHindi` now listens to the whole recording.

## Not yet

- A child reading into the mic. The path is the same Recorder as the chat; it needs a person with the phone.
- English stories.
- Questions after the story (the "with comprehension" part).
- A trend per week in the parents' section.
