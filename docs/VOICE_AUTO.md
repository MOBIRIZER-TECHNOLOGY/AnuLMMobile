# Voices and ears checked by script

Written by `android/tools/e2e/voice.py`; do not edit. 21 Dec 2026 23:17, CPH2681, commit 490d306.

## The voices

Time to make a sentence against its length (below 1 keeps up with itself), on the phone.

| Voice | Language | Made | Median make time | Median length | Median ratio | Voice used |
|---|---|---|---|---|---|---|
| anu | hi | 8 of 8 | 6.6 s | 2.5 s | 2.68 | kokoro: speaker 31 |
| anu | en | 6 of 6 | 6.3 s | 2.4 s | 2.64 | kokoro: speaker 31 |
| anu2 | hi | 8 of 8 | 6.1 s | 2.2 s | 2.73 | kokoro: speaker 32 |
| anu2 | en | 6 of 6 | 5.9 s | 2.1 s | 2.86 | kokoro: speaker 32 |
| phone | hi | 8 of 8 | 0.4 s | 2.7 s | 0.17 | phone: hi-in-x-hia-local |
| phone | en | 6 of 6 | 0.4 s | 2.4 s | 0.20 | phone: en-gb-x-gba-local |

## Heard back

Each clip through the app's ear: Hindi through the Hindi ear, English through the model's own ear.

| Speaker | Language | Clips | Word errors | WER | Right word for word | Median ear time |
|---|---|---|---|---|---|---|
| anu | hi | 8 | 2 of 47 | 4% | 6 of 8 | 0.3 s |
| anu | en | 6 | 3 of 39 | 8% | 4 of 6 | 2.4 s |
| anu2 | hi | 8 | 4 of 47 | 9% | 5 of 8 | 0.2 s |
| anu2 | en | 6 | 4 of 39 | 10% | 2 of 6 | 2.1 s |
| phone | hi | 8 | 3 of 47 | 6% | 6 of 8 | 0.3 s |
| phone | en | 6 | 8 of 39 | 21% | 2 of 6 | 2.4 s |
| mac | hi | 8 | 5 of 47 | 11% | 4 of 8 | 0.3 s |
| mac | en | 6 | 2 of 39 | 5% | 5 of 6 | 2.3 s |

## English speaking practice

Each English clip scored against the sentence it says (most words should be clear) and against another sentence (most should not).
A word is clear at a score of -6.2 or more (Pron.THRESHOLD).

| Speaker | Clear words, own sentence | Clear words, another sentence | Clips told apart |
|---|---|---|---|
| anu | 38 of 39 (97%) | 22 of 39 (56%) | 6 of 6 |
| anu2 | 39 of 39 (100%) | 24 of 39 (62%) | 6 of 6 |
| phone | 38 of 39 (97%) | 22 of 39 (56%) | 6 of 6 |
| mac | 39 of 39 (100%) | 22 of 39 (56%) | 6 of 6 |

## Not heard word for word

| Clip | Said | Heard | Errors |
|---|---|---|---|
| hv05.anu | मेरी बहन रोज़ किताब पढ़ती है। | मेरी बहन रोज़ किताब पछती है | 1 of 6 |
| hv05.anu2 | मेरी बहन रोज़ किताब पढ़ती है। | मेरी बहन रोज़ किताब पढ़ती हैं | 1 of 6 |
| hv06.anu2 | सूरज पूरब में उगता है। | सूरजपरव में उगता है | 2 of 5 |
| hv06.phone | सूरज पूरब में उगता है। | सूरजपरब में उगता है | 2 of 5 |
| hv07.anu | भारत की राजधानी नई दिल्ली है। | भारत की राजधानी नई देिल्ली है | 1 of 6 |
| hv07.anu2 | भारत की राजधानी नई दिल्ली है। | भारत की राजधानी नई देल्ली है | 1 of 6 |
| hv08.phone | मुझे यह सवाल समझ नहीं आया। | मुझे ये सवाल समझ नहीं आया | 1 of 6 |
| ev01.anu2 | How do plants make their own food? | how do plants make their own souvenir | 1 of 7 |
| ev01.phone | How do plants make their own food? | how to plants make their own food | 1 of 7 |
| ev02.anu | A magnet has two poles. | emagnet has two poles | 2 of 5 |
| ev02.anu2 | A magnet has two poles. | a magnate has two poles | 1 of 5 |
| ev02.phone | A magnet has two poles. | a magnets have two poles | 2 of 5 |
| ev03.phone | Water turns into ice when it freezes. | waterer tones interice when it freezes | 4 of 7 |
| ev04.anu | Why should we eat a balanced diet? | why should we eat a balance diet | 1 of 7 |
| ev04.anu2 | Why should we eat a balanced diet? | why should we eat a balance diet | 1 of 7 |
| ev04.phone | Why should we eat a balanced diet? | why should we eat a balance diet | 1 of 7 |
| ev05.anu2 | My sister reads a book every day. | my sister read a book every day | 1 of 7 |
| hv01.mac | पौधे अपना भोजन कैसे बनाते हैं? | गे अपना भोजन कैसे बनाते हैं | 1 of 6 |
| hv02.mac | चुंबक के दो ध्रुव होते हैं। | चुंबक के दो ध्रुण होते हैं | 1 of 6 |
| hv03.mac | पानी जमकर बर्फ़ बन जाता है। | पानी जम कर बर्फ बन जाता है | 2 of 6 |
| hv06.mac | सूरज पूरब में उगता है। | सूरज पूरब में होता है | 1 of 5 |
| ev02.mac | A magnet has two poles. | a magnate has to poles | 2 of 5 |
