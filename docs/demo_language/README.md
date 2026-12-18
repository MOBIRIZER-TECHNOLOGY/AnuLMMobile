# भाषा सीखो: language learning (18 Dec 2026)

The भाषा tab (was बोलो): English for Hindi-speaking children, offline, no model needed for words.

- **शब्द सीखो**: 10 topics × 8 everyday words (`android/app/src/main/assets/words_en_v1.json`, the team's own
  list, no textbook text), each with an example sentence in English and Hindi. A topic is a quiz: every word
  once, Hindi → English and English → Hindi in turn, three choices from the same topic; the phone's own voice
  says the English word and the sentence. Up to three stars per topic, best kept (`Words.kt`, `WordsScreen.kt`).
- **आज का शब्द**: one word a day on the tab; tap to hear it.
- **बोलकर अभ्यास** and **बातचीत**: the existing spoken practice (SpeakEnglish.kt); these need the microphone and
  the model's ear or the Hindi ear, so they are checked on the phone.
- Events: `LESSON_OPENED` / `LESSON_FINISHED` with `words:<topic>` and the stars.

| file | screen |
|---|---|
| `hi_01_language_tab.jpg`, `en_01_language_tab.jpg` | the tab: word of the day, words, speaking |
| `hi_02_topics.jpg` | the 10 topics |
| `hi_03_question.jpg`, `en_02_question.jpg` | a question |
| `hi_04_right.jpg` | a right answer with its example sentence |
| `hi_05_done.jpg` | end of a topic: 8 of 8, three stars |
| `hi_06_topics_stars.jpg` | the topic keeps its stars |
