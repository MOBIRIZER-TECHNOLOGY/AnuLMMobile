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

## Voice recognition (same phone, v17, sherpa AAR v2.0.4)

Clips made on the Mac with its own voices (Hindi: Lekha, English: Samantha), 16 kHz, run with `--es asr asr_check.jsonl`.
A synthetic voice is not a child's; this checks that both ears work and how fast, not their accuracy for children.

| clip | ear | seconds | heard | said |
|---|---|---|---|---|
| hi1_hiear | indic-lekhan | 0.25 | प्रकाश सैनश्लेषण क्या होता है | प्रकाश संश्लेषण क्या होता है |
| hi1_model | model | 2.28 | प्रकाश संवेदी क्या होता है | प्रकाश संश्लेषण क्या होता है |
| hi2_hiear | indic-lekhan | 0.25 | क्योंकि अपना भोजन कैसे बनाते हैं | पौधे अपना भोजन कैसे बनाते हैं |
| hi2_model | model | 2.44 | पाथी अपना भोजन कैसे बनाते हैं | पौधे अपना भोजन कैसे बनाते हैं |
| hi3_hiear | indic-lekhan | 0.31 | मूसला जल और झकर जर में क्या अंतर है | मूसला जड़ और झकड़ा जड़ में क्या अंतर है |
| hi3_model | model | 2.79 | मूसलजर और झकझोर में क्या अंतर है | मूसला जड़ और झकड़ा जड़ में क्या अंतर है |
| hi4_hiear | indic-lekhan | 0.25 | भारत की राजधानी क्या है | भारत की राजधानी क्या है |
| hi4_model | model | 1.89 | भारत की राजधानी क्या है | भारत की राजधानी क्या है |
| hi5_hiear | indic-lekhan | 0.24 | संज्ञा किसी कहते हैं | संज्ञा किसे कहते हैं |
| hi5_model | model | 1.63 | संया की किसी भी कहा करती है | संज्ञा किसे कहते हैं |
| en1 | model | 1.48 | hello how are you | Hello, how are you? |
| en2 | model | 1.36 | my mother cook's food | My mother cooks food. |
| en3 | model | 1.56 | what is photoreceptor | What is photosynthesis? |

Hindi ear (indic-lekhan): about 0.25 s a clip, close to what was said (2 of 5 exact); the model's own ear takes 1.6-2.8 s
and gets more wrong. English through the model's ear: right except "photosynthesis" heard as "photoreceptor".

## Other checks on the phone

| check | result |
|---|---|
| install, onboarding (Hindi, CBSE, Class 6) | works |
| model v17 loads | 3.3 s, 484 MB, `MODEL_LOADED` event |
| class 6 → 10 with the model loaded | packs read again in 484 ms (Class 10 maths in Hindi), model stays, `CLASS_CHANGED` event |
| home class pill | wrapped to two lines on this 360 dp screen: now only "कक्षा 6 ▾" (fixed) |
| भाषा tab, शब्द सीखो quiz | works; the phone says the English word after an answer |
| speaking practice, hands-free voice, copy check with the camera | need a person to speak or a page to photograph: next time someone is at the phone |

