# Spoken questions checked by script

Written by `android/tools/e2e/voiceq.py`; do not edit. 22 Dec 2026 08:42, CPH2681, commit bcdf480. Each question spoken, heard by the app's ear, answered, and marked as a typed one is.

| Part | Language | Right | Heard word for word | Word errors in what was heard | Median time, end of question to answer done |
|---|---|---|---|---|---|
| book | hi | 12 of 21 | 8 of 21 | 28 of 128 (22%) | 23.6 s |
| book | en | 5 of 5 | 1 of 5 | 7 of 35 (20%) | 24.1 s |

## Not right

| Id | Asked | Heard | Answer | Why |
|---|---|---|---|---|
| sci1 | चुंबक को बीच से तोड़ दें तो क्या होगा? | चुमबक को बेच से तोड़ दे तो क्या होगा | मैंने सुना: “चुमबक को बेच से तोड़ दे तो क्या होगा”। शायद ठीक से नहीं सुन पाई। एक बार फिर से बोलो? | no दो(नों)? (ध्रुव/टुकड़) |
| sci6 | क्या चाँद अपनी रोशनी से चमकता है? | क्या चाद अपनी रोशनी से चमकता है | इसका सीधा जवाब किताब में नहीं मिला। किताब में इससे मिलती-जुलती बात यह है: सूर्य एक तारा है, गरम गैसों का बहुत  | has सीधा जवाब |
| sci7 | चाय से पत्ती कैसे अलग करते हैं? | चाय से पत्ती कैसे अलग करते हैं | यह किताब में नहीं मिला। कौन सा पाठ पढ़ें? | no छान |
| mat2 | 36 के सभी गुणनखंड बताओ | के सभी गुण बताओ | यह किताब में नहीं मिला। कौन सा पाठ पढ़ें? | no \b12\b; no \b18\b; no \b9\b |
| mat4 | 1/2 और 1/4 को जोड़ो | एक दो और एक चार को जोड़ो | इसका सीधा जवाब किताब में नहीं मिला। किताब में इससे मिलती-जुलती बात यह है: हर बराबर हों तो केवल अंशों को जोड़ें | no 3/4 |
| mat6 | -3 और 2 में कौन बड़ा है? | क है | मैंने सुना: “क है”। शायद ठीक से नहीं सुन पाई। एक बार फिर से बोलो? | no (^/[^0-9−-])2\b.{0,12}बड़ |
| soc2 | पठार किसे कहते हैं? |  |  | no समतल |
| hin1 | विशेषण किसे कहते हैं? | विष कि कहते हैं | इसका सीधा जवाब किताब में नहीं मिला। किताब में इससे मिलती-जुलती बात यह है: भाषा की सबसे छोटी ध्वनि, जिसके और टु | no विशेषता |
| out1 | बिहार की राजधानी क्या है? | बिहार की राजधानी क्या है | यह किताब में नहीं मिला। कौन सा पाठ पढ़ें? | no पटना |

## Sums (same day, e96789e)

In live voice a heard sum waits for "यही सवाल है?" (0b380db). This run says yes to what was shown (the `confirm` field), as a child would.


| Part | Language | Right | Heard word for word | Word errors in what was heard | Median time, end of question to answer done |
|---|---|---|---|---|---|
| sum | hi | 6 of 10 | 2 of 10 | 16 of 123 (13%) | 15.1 s |
| sum | en | 1 of 3 | 0 of 3 | 14 of 40 (35%) | 17.4 s |

## Not right

| Id | Asked | Heard | Answer | Why |
|---|---|---|---|---|
| s05 | मेरे पास बारह आम थे मैंने पाँच खा लिए कितने बचे | मेरे पास ब हम थे मैंने पांच खा लिए कितने बचे | यह किताब में नहीं मिला। कौन सा पाठ पढ़ें? | wants 7 |
| s07 | एक किलो आलू 20 रुपये का है। 3 किलो कितने का आएगा? | 1 किलो आलो बस रुप का है, 3 किलो कितने का आएगा? | 1 * 3 = 3. उत्तर 3 है। | wants 60 |
| s08 | A bus has 48 seats. 29 are taken. How many are empty? | abbus has forty eight seats. how many are empty | I could not find this in the book. Which chapter shall we read? | wants 19 |
| s11 | 96 toffees are shared equally among 8 children. How many doe | ninety six off is shared equally among a child how many does | I could not find this in the book. Which chapter shall we read? | wants 12 |
| s12 | पचास में से सत्रह घटाओ | पचास में से सतह घटाओ | मैंने सुना: “पचास में से सतह घटाओ”। शायद ठीक से नहीं सुन पाई। एक बार फिर से बोलो? | wants 33 |
| s14 | पापा ने 500 रुपये दिए। 120 की कॉपी और 80 की कलम ली। कितने रु | पापा ने 500 रूपये दिए, 120 की कॉपी और हसी की कलम ली, कितने र | 500 - 120 - 120 = 260. 260 रुपये बचे। | wants 300 |
