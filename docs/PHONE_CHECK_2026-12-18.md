# Phone check, 18 Dec 2026 (OPPO CPH2681, v17)

Debug build of `mac/full-app-study`, model v17 (HF `v17/`, 0a5868b, sha256 checked), Class 6 packs, keyword search
(the meaning-search model is not on the phone). Run with `adb shell am start -n ai.anulm.mobile/.MainActivity --es script c6_check.jsonl`.
Model load 3.3 s; answers 1.4-5.4 s at 15-18 tokens/s.

App bugs found and fixed in this run: `2/5 और 1/5 को जोड़ो` answered `2/5 = 2/5` (now `3/5`); `How many legs does an insect have?` matched a
Hindi grammar passage on the words "many" and "have" (now no passage; the model answers). An empty `answer` below means the app showed
the source passage instead of the model's span, by design.

| id | question | mode | ms | answer | expected | ok |
|---|---|---|---|---|---|---|
| sci_hi_1 | आम की पत्ती की शिराएँ कैसी दिखती हैं? | read | 8310 | पत्ती को ध्यान से देखो। गुड़हल या आम की पत्ती में शिराएँ जाल की तरह फैली होती हैं (जालिकावत शिराविन्यास), जबकि घास या गेहूँ की पत्ती में वे एक-दूसरे के समानांतर | जाल जैसी (जालिकावत) | yes |
| sci_hi_2 | मूसला जड़ और झकड़ा जड़ में क्या अंतर है? | read | 2303 | मूसला जड़ में एक मोटी मुख्य जड़ होती है जो ज़मीन में गहराई तक जाती है, और उससे पतली छोटी जड़ें निकलती हैं, जैसे सरसों और आम में। झकड़ा जड़ में तने के निचले सिरे | मूसला: एक मोटी मुख्य जड़; झकड़ा: एक जैसी पतली जड़ों का गुच्छा | yes |
| sci_en_1 | What is photosynthesis? | read | 5996 |  | plants make food from sunlight, water, CO2; give out oxygen | yes (passage) |
| sci_hing_1 | photosynthesis kya hota hai? | free | 3546 | Photosynthesis is a process by which plants use the sun's energy to convert sunlight into glucose. | same as sci_en_1, in Hinglish or Hindi | no: model |
| mat_hi_1 | 2/5 और 1/5 को जोड़ो | calc | 7 | 2/5 + 1/5 = 3/5 (0.6) | 3/5 | yes |
| mat_en_1 | What is a pattern in maths? | free | 3422 | A pattern is a set of numbers that can be used to represent a sequence of numbers. It is a way to show the order of things and how they are related. | a rule that repeats (shapes or numbers) | weak: model |
| soc_hi_1 | भारत की राजधानी क्या है? | read | 3475 | नई दिल्ली | नई दिल्ली | yes |
| eng_en_1 | What is a noun? Give two examples. | read | 1444 | A singular noun names one person or thing, and a plural noun names more than one. Singular: book, bus. Plural: books, buses. Most nouns add -s to become plural, | a naming word (person, place, thing); two examples | partly (plural, not noun) |
| hin_hi_1 | संज्ञा किसे कहते हैं? | read | 2810 | किसी व्यक्ति, वस्तु, स्थान या भाव के नाम को संज्ञा कहते हैं। संज्ञा के तीन मुख्य भेद हैं। | नाम बताने वाले शब्द | yes |
| sci_en_2 | How many legs does an insect have? | free | 2528 | An insect has two legs, one on the abdomen and one on the wings. | six legs | no: model |
| act_hing_1 | kal subah 6 baje alarm laga do | act | 1565 | Alarm tomorrow 6:00 | alarm tomorrow 6:00 | yes |

## For the PC (model)

- `photosynthesis kya hota hai?` (Hinglish, free): says plants make "energy for the production of light and heat". Expected food (glucose) and oxygen.
- `How many legs does an insect have?` (free): "two legs". Expected six.
- `What is a pattern in maths?` (free): vague and repeats itself.
- `What is a noun?` matched the singular/plural passage, not the definition: the Class 6 English pack may want a chunk that defines a noun.
