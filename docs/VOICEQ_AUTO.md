# Spoken questions checked by script

Written by `android/tools/e2e/voiceq.py`; do not edit. 22 Dec 2026 10:07, CPH2681, commit 9139382. Each question spoken, heard by the app's ear, answered, and marked as a typed one is.

| Part | Language | Right | Heard word for word | Word errors in what was heard | Median time, end of question to answer done |
|---|---|---|---|---|---|
| book | hi | 12 of 21 | 8 of 21 | 28 of 128 (22%) | 23.7 s |
| book | en | 5 of 5 | 1 of 5 | 7 of 35 (20%) | 22.0 s |
| sum | hi | 2 of 10 | 0 of 10 | 34 of 123 (28%) | 14.6 s |
| sum | en | 0 of 3 | 0 of 3 | 18 of 40 (45%) | 16.4 s |
| story | hi | 5 of 5 | 3 of 5 | 5 of 38 (13%) | 37.0 s |
| story | en | 4 of 5 | 2 of 5 | 4 of 40 (10%) | 24.5 s |

By subject:

| Subject | Right | Median time |
|---|---|---|
| science | 4 of 7 | 25.6 s |
| maths | 3 of 6 | 24.5 s |
| social science | 3 of 4 | 22.0 s |
| English | 2 of 2 | 25.9 s |
| Hindi | 2 of 3 | 23.8 s |
| outside the books | 3 of 4 | 23.2 s |
| sums | 2 of 13 | 14.7 s |
| stories | 9 of 10 | 25.8 s |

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
| s01 | रवि के पास 45 रुपये थे। उसने 18 रुपये की कॉपी खरीदी। कितने र | रविवार के पास पैतालीस रुपये थे उसने अठारह रुपये की कॉपी खरीद |  | wants 27 |
| s04 | 84 लड्डू 7 बच्चों में बराबर बाँटे। हर बच्चे को कितने मिले? | चौरासी लधु सात बच्चों में बराबर गांते हर बच्चे को कितने मिले |  | wants 12 |
| s05 | मेरे पास बारह आम थे मैंने पाँच खा लिए कितने बचे | मेरे पास ब हम थे मैंने पांच खा लिए कितने बचे | यह किताब में नहीं मिला। कौन सा पाठ पढ़ें? | wants 7 |
| s06 | Meera has 35 stickers. She buys 27 more. How many stickers d | mira has thirty five stickers she buys twenty seven more how |  | wants 62 |
| s07 | एक किलो आलू 20 रुपये का है। 3 किलो कितने का आएगा? | एक किलो आलो बस रुप का है तीन किलो कितने का आएगा | 1 * 3 = 3. उत्तर 3 है। | wants 60 |
| s08 | A bus has 48 seats. 29 are taken. How many are empty? | abbus has forty eight seats. how many are empty | I could not find this in the book. Which chapter shall we read? | wants 19 |
| s10 | रीना ने सोमवार को 15 और मंगलवार को 23 पन्ने पढ़े। कुल कितने  | रीना ने सोमवार को पंद्रह और मंगलवार को तेईस पन्ने पढ़ले कुल  |  | wants 38 |
| s11 | 96 toffees are shared equally among 8 children. How many doe | ninety six off is shared equally among a child how many does | I could not find this in the book. Which chapter shall we read? | wants 12 |
| s12 | पचास में से सत्रह घटाओ | पचास में से सतह घटाओ | मैंने सुना: “पचास में से सतह घटाओ”। शायद ठीक से नहीं सुन पाई। एक बार फिर से बोलो? | wants 33 |
| s13 | एक गाड़ी 1 घंटे में 40 किलोमीटर चलती है। 5 घंटे में कितना चल | एक गाड़ी एक घंटे में चालीस किलोमीटर चलती है पांच घंटे में कि |  | wants 200 |
| s14 | पापा ने 500 रुपये दिए। 120 की कॉपी और 80 की कलम ली। कितने रु | पापा ने पांच सौ रूपये दिए एक सौ बीस की कॉपी और हसी की कलम ली |  | wants 300 |
| st7 | What did Mohan bring to get the kite down? | what did mohen bring to get the kite down | Our short story 'The Red Kite': Asha flew her new red kite on a windy Sunday afternoon. Suddenly the string sn | no (bamboo/stick) |

## Sums again, with the build that records "type it or photo" (same day)

In the run above the phone had a build whose runner did not record that reply (empty answers). A spoken sum with a number above 20 is now asked for in writing (HomeVoice.writeIt): that counts as right.

| Part | Language | Right | Heard word for word | Word errors in what was heard | Median time, end of question to answer done |
|---|---|---|---|---|---|
| sum | hi | 7 of 10 | 0 of 10 | 34 of 123 (28%) | 14.9 s |
| sum | en | 1 of 3 | 0 of 3 | 18 of 40 (45%) | 17.7 s |


| Subject | Right | Median time |
|---|---|---|
| sums | 8 of 13 | 15.2 s |

## Not right

| Id | Asked | Heard | Answer | Why |
|---|---|---|---|---|
| s05 | मेरे पास बारह आम थे मैंने पाँच खा लिए कितने बचे | मेरे पास ब हम थे मैंने पांच खा लिए कितने बचे | यह किताब में नहीं मिला। कौन सा पाठ पढ़ें? | wants 7 |
| s07 | एक किलो आलू 20 रुपये का है। 3 किलो कितने का आएगा? | एक किलो आलो बस रुप का है तीन किलो कितने का आएगा | 1 * 3 = 3. उत्तर 3 है। | wants 60 |
| s08 | A bus has 48 seats. 29 are taken. How many are empty? | abbus has forty eight seats. how many are empty | I could not find this in the book. Which chapter shall we read? | wants 19 |
| s11 | 96 toffees are shared equally among 8 children. How many doe | ninety six off is shared equally among a child how many does | I could not find this in the book. Which chapter shall we read? | wants 12 |
| s12 | पचास में से सत्रह घटाओ | पचास में से सतह घटाओ | मैंने सुना: “पचास में से सतह घटाओ”। शायद ठीक से नहीं सुन पाई। एक बार फिर से बोलो? | wants 33 |
