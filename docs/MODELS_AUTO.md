# AnuLM and Gemma on the phone

Written by `android/tools/e2e/models.py`; do not edit. 24 Dec 2026 07:38, CPH2681. The model alone through TextModel (no books), greedy.

Tool rows rerun at 07:58 after Gemma's call lines were mended (a slot not in the message dropped, not the call; "volume, {…}"
read): Gemma 19 of 21 (t19 "चुंबक क्या होता है?" and t20 "12 times 15" called calculator); AnuLM 17 of 21 as before. The tool
rows of "gemma: not right" below are from the first run.

| | gemma | anulm |
|---|---|---|
| loads | yes | yes |
| load time | 3.6 s | 6.9 s |
| memory after load / peak (PSS) | 642 / 1351 MB | 490 / 557 MB |
| crashed | no | no |
| first word, median | 2.7 s | 0.2 s |
| speed, median | 5.1 tok/s | 14.4 tok/s |
| book | 20 of 29 | 3 of 29 |
| fresh | 37 of 43 | 4 of 43 |
| held | 30 of 48 | 4 of 48 |
| sum | 12 of 14 | 0 of 14 |
| tool | 19 of 21 (rerun 07:58) | 17 of 21 |

## gemma: not right

| Id | Question | Reply | Why |
|---|---|---|---|
| sci2 | गेहूँ की जड़ कैसी होती है? | गेहूँ की जड़ें मोटी और फैली हुई होती हैं ताकि वह मिट्टी से अच्छी तरह पकड़ बना सके। ये जड़ें पानी और पोषक तत्वों को मिट्ट | no झकड़ा |
| sci4 | एक मीटर में कितने सेंटीमीटर होते हैं? | एक मीटर में दस सेंटीमीटर होते हैं। यानी, एक मीटर में 10 सेंटीमीटर होते हैं। | no 100 |
| sci6 | क्या चाँद अपनी रोशनी से चमकता है? | नहीं, चाँद अपनी रोशनी से नहीं चमकता है। चाँद खुद रोशनी नहीं देता, बल्कि वह सूरज की रोशनी को अपने पास से परावर्तित (refle | no सूर्य |
| sci7 | चाय से पत्ती कैसे अलग करते हैं? | चाय की पत्ती को अलग करने के लिए, आप उसे पानी में भिगोकर उसका रंग और स्वाद देखते हैं। जो पत्तियाँ रंग बदलती हैं, वे चाय क | no छान |
| mat1 | What is an obtuse angle? | An obtuse angle is an angle that is wider than a right angle, which measures 90 degrees. Think of it like a wide-open do | no 180 |
| mat3 | 4 और 6 का LCM क्या है? | 4 और 6 का लघुत्तम समापवर्त्य (LCM) 12 है। यह वह सबसे छोटी संख्या है जो 4 और 6 दोनों से पूरी तरह विभाजित हो जाती है। | no = 12 |
| mat4 | 1/2 और 1/4 को जोड़ो | नमस्ते प्यारे बच्चों! $\frac{1}{2}$ और $\frac{1}{4}$ को जोड़ने के लिए, हमें एक ही संख्या के नीचे (denominator) लाना होगा | no 3/4 |
| soc3 | BCE का मतलब क्या होता है? | BCE का मतलब होता है "Before Common Era"। यह एक समय का तरीका है जिससे हम यह बताते हैं कि कोई घटना कब हुई थी। | no ईसा पूर्व |
| soc4 | नगर निगम क्या काम करता है? | नगर निगम शहर की सफाई, पानी, सड़क और अन्य ज़रूरी चीज़ों का ध्यान रखता है। वे शहर को साफ और व्यवस्थित रखने के लिए काम करते | no सफ़ाई|कूड़ा|पानी की आपूर्ति |
| h01 | झकड़ा जड़ किन पौधों में होती है? | झकड़ा जड़ें मुख्य रूप से **जड़ी-बूटियों** और **कुछ प्रकार की फसलों** में पाई जाती हैं। ये जड़ें पौधों को मिट्टी में मजबू | no घास|गेहूँ|केल|धान|मक्का |
| h02 | चुंबक के समान ध्रुव पास लाने पर क्या होता है? | जब चुंबक के समान ध्रुव पास लाते हैं, तो वे एक-दूसरे को **आकर्षित** करते हैं। इससे वे एक-दूसरे के करीब आ जाते हैं। | no प्रतिकर्ष|दूर |
| h03 | आयोडीन की कमी से क्या होता है? | आयोडीन की कमी से थायराइड ग्रंथि ठीक से काम नहीं करती है। इससे बच्चों में थायराइड की समस्याएं हो सकती हैं। | no घेंघा |
| h05 | गीले बाल पंखे के नीचे जल्दी क्यों सूखते हैं? | गीले बाल पंखे के नीचे जल्दी सूखते हैं क्योंकि पंखा हवा को बालों पर तेज़ी से फेंकता है। इससे हवा बालों की नमी को जल्दी उड | no वाष्प |
| h06 | नमक को पानी से वापस कैसे निकालें? | नमक को पानी से वापस निकालने के लिए आप छानने का इस्तेमाल कर सकते हैं। पहले नमक वाले पानी को किसी महीन कपड़े या छन्नी से छ | no वाष्प |
| h11 | पेट्रोल दोबारा क्यों नहीं बन सकता? | पेट्रोल को दोबारा नहीं बनाया जा सकता क्योंकि यह एक रासायनिक प्रक्रिया है जिसमें बहुत ऊर्जा लगती है। इसे बनाने के लिए बहु | no लाखों|करोड़ों |
| h12 | Why do we sieve flour? | We sieve flour to remove any lumps and make sure the flour is very fine. This helps in making things like cakes and brea | no (impurit|bran|bigger|larg|different size) |
| h14 | What is evaporation? | Evaporation is when a liquid turns into a gas, like water turning into steam. This happens when the liquid gets warm and | no vapour |
| h21 | 2/3 और 3/4 में कौन सी भिन्न बड़ी है? | नमस्ते बच्चों! यह सवाल बहुत अच्छा है।  $\frac{2}{3}$ और $\frac{3}{4}$ में से $\frac{3}{4}$ बड़ी भिन्न है। क्योंकि जब हम  | no 3/4 |
| h22 | वृत्त में कितनी सममिति रेखाएँ होती हैं? | वृत्त में एक ही सममिति रेखा होती है, जिसे व्यास (diameter) कहते हैं। | no अनगिनत|अनंत |
| h25 | How many degrees are there in a straight angle? | There are exactly 90 degrees in a straight angle. This is a very important concept in geometry! | no 180 |
| h26 | 3/5 और 1/5 का जोड़ क्या है? | नमस्ते प्यारे बच्चों! $\frac{3}{5}$ और $\frac{1}{5}$ का जोड़ $\frac{4}{5}$ होता है।  क्योंकि दोनों भिन्नों का अंश (ऊपर व | no 4/5 |
| h28 | महासागर कितने हैं? नाम बताओ | भारत के आस-पास कई महासागर हैं, जैसे कि हिंद महासागर, प्रशांत महासागर, अटलांटिक महासागर और आर्कटिक महासागर। | no पाँच|5 |
| h33 | इतिहास जानने के स्रोत क्या हैं? | इतिहास जानने के कई स्रोत हैं, जैसे कि पुरानी लिखावट, चित्र, और पुरातात्विक साक्ष्य। हम इन स्रोतों से अतीत के बारे में जा | no (सिक्क|अभिलेख|शिलालेख|पांडुलिपि|इमारत) |
| h34 | दुकानदार का काम प्राथमिक है या तृतीयक? | दुकानदार का काम **प्राथमिक** (Primary) है।  क्योंकि दुकानदार सीधे तौर पर लोगों की ज़रूरतें पूरी करता है, जैसे कि सामान ब | no तृतीयक |
| h39 | eat का past tense क्या है? | "Eat" का भूतकाल (past tense) "Ate" होता है। इसका मतलब है कि किसी ने खाना खाया था। | no ate |
| h43 | सर्वनाम किसे कहते हैं? | नमस्ते प्यारे बच्चों! सर्वनाम का मतलब होता है 'नाम'। यह संज्ञा (Noun) के स्थान पर प्रयोग होता है ताकि वाक्य आसान हो जाए। | no (संज्ञा के (स्थान|बदले|जगह)|की जगह) |
| h47 | mitti mein kaunsi jadein phailti hain, ghas ki? | Mitti mein ghas ki jadain phailti hain. Yeh jadain mitti ko pakadti hain aur usse paani aur khana absorb karti hain. | no झकड़ा|jhakda|fibrous |
| s05 | मेरे पास बारह आम थे मैंने पाँच खा लिए कितने बचे | तुम्हारे पास बारह आम थे और तुमने पाँच खा लिए, तो तुम्हारे पास सात आम बचे। | wants 7 |
| s12 | पचास में से सत्रह घटाओ | पचास में से सत्रह घटाने पर तीस बचते हैं। | wants 33 |
| t08 | Remind me to drink water at 4 pm | set_reminder {"text": "drink water", "time": "4 pm", "date": "today"} | called set_reminder {"text": "drink water", "ti, wants set_r |
| t09 | shaam 6 baje padhai yaad dilana | set_reminder {"text": "पढाई", "time": "shaam 6 baje", "date": "आज"} | called set_reminder {"text": "पढाई", "time": "s, wants set_r |
| t12 | aawaz kam karo | volume, {"direction": "kam"} | called volume, {"direction": "kam"}, wants volume |
| t13 | Turn the volume up | volume, {"direction": "up"} | called volume, {"direction": "up"}, wants volume |
| t14 | नोट लिखो: कल विज्ञान की कॉपी लानी है | add_note {"text": "कल विज्ञान की कॉपी लानी है", "list": []} | called add_note {"text": "कल विज्ञान की कॉपी ला, wants add_n |
| t15 | Note: buy a geometry box | add_note {"text": "buy a geometry box", "list": []} | called add_note {"text": "buy a geometry box", , wants add_n |
| t16 | mere notes dikhao | show_notes {"list": []} | called show_notes {"list": []}, wants show_notes |
| t18 | Call 9876500000 | call, {"contact": "9876500000"} | called call, {"contact": "9876500000"}, wants call |
| t19 | चुंबक क्या होता है? | unsupported | called unsupported, wants answer |
| t21 | 10 मिनट का टाइमर लगाओ और टॉर्च जलाओ | set_timer {"duration": "10 मिनट"} flashlight {"state": "on"} | called set_timer {"duration": "10 मिनट"} flashl, wants set_t |
| f07 | namak aur ret ko kaise alag karte hain? | Namak aur ret ko alag karne ke liye, aap unhe haath se check kar sakte hain. Namak chhota aur crystalline hota hai, jabk | no घोल|घुल|छान|निस्यंदन|वाष्प|[Ff]ilt|ghol|ghul|chhaan|vashp |
| f17 | What is the smallest prime number? | The smallest prime number is two. A prime number is a whole number greater than one that has only two divisors: one and  | no \b2\b |
| f22 | samkon kitne degree ka hota hai? | I'm sorry, I don't know what you mean by "samkon kitne degree ka hota hai." Could you please explain your question in a  | no 90 |
| f27 | gram panchayat ka mukhiya kaun hota hai? | The Mukhiya is the head of the Gram Panchayat. He is the elected representative of the village council. | no सरपंच|[Ss]arpanch|प्रधान|[Pp]radhan |
| f30 | kheti kaun si aarthik gatividhi hai? | Farming is an economic activity because it involves producing goods and services for a living or for trade. It helps peo | no प्राथमिक|[Pp]rimary|prathmik |
| f31 | नगर निगम का प्रमुख कौन होता है? | नगर निगम का प्रमुख **अध्यक्ष** होता है। वह निगम के सभी कामों को संभालता है। | no महापौर|मेयर |

## anulm: not right

| Id | Question | Reply | Why |
|---|---|---|---|
| sci1 | चुंबक को बीच से तोड़ दें तो क्या होगा? | curling | no दो(नों)? (ध्रुव|टुकड़) |
| sci2 | गेहूँ की जड़ कैसी होती है? | Wheat germ | no झकड़ा |
| sci3 | विटामिन सी की कमी से कौन सी बीमारी होती है? | Vitamin C की कमी से शरीर में कई तरह की बीमारियां हो सकती हैं। | no स्कर्वी |
| sci4 | एक मीटर में कितने सेंटीमीटर होते हैं? | एक मीटर में दो बार से अधिक पानी नहीं होता है। | no 100 |
| sci6 | क्या चाँद अपनी रोशनी से चमकता है? | light अपनी प्रकाशता से चमकता है। | no (अपनी|अपना).{0,25}नहीं; no सूर्य |
| sci7 | चाय से पत्ती कैसे अलग करते हैं? | चाय से पत्ती बनाने के लिए सबसे पहले एक बर्तन में पानी को उबालें। इसमें एक चुटकी हल्दी पाउडर मिलाएं। इस पानी को उबलते हुए | no छान; has हल्दी |
| mat1 | What is an obtuse angle? | An obtuse angle is a angle that is taken from the center of a circle. It is a common angle, but it can also be used to d | no 90; no 180 |
| mat2 | 36 के सभी गुणनखंड बताओ | 324 | no \b12\b; no \b18\b; no \b9\b |
| mat3 | 4 और 6 का LCM क्या है? | 4 और 6 का LHO एक ही है। | no = 12 |
| mat4 | 1/2 और 1/4 को जोड़ो | 2/4 और 1/4 को जोड़ो | no 3/4 |
| mat5 | आयत का क्षेत्रफल कैसे निकालते हैं? | आयत का invoice भरने के लिए सबसे पहले आपको आयत का_locations (lists) को क्लिक करना है और फिर अपनी पर्सनालिटी डिटेल्स (list | no लंबाई × चौड़ाई |
| mat6 | -3 और 2 में कौन बड़ा है? | -2 | no (^|[^0-9−-])2\b.{0,12}बड़ |
| mat7 | वर्ग में कितनी सममिति रेखाएँ होती हैं? | वर्ग में समहति के लिए दो मुख्य प्रणाली हैं - वर्ग और वर्ग। | no वर्ग.{0,14}4 |
| soc1 | सबसे बड़ा महाद्वीप कौन सा है? | उत्तर: उत्तर भारत | no एशिया |
| soc2 | पठार किसे कहते हैं? | पठार भारत के उत्तराखण्ड राज्य में स्थित एक नगर है। यह नगर उत्तराखण्ड राज्य की राजधानी देहरादून से लगभग 4 किमी दूर है। | no समतल |
| soc3 | BCE का मतलब क्या होता है? | BCE या BCE (BSE) एक प्रकार की इन्टरनेट सेफ्टी और सुरक्षा है जो कि यूज़र्स को ऑनलाइन और ऑफलाइन दोनों ही तरह की सुरक्षा की | no ईसा पूर्व |
| soc4 | नगर निगम क्या काम करता है? | निगम का मुख्यालय शहर के केंद्र में स्थित होता है। यह निगम निगम की सभी कार्यशालाओं को संचालित करता है। | no सफ़ाई|कूड़ा|पानी की आपूर्ति |
| soc5 | What does a farmer do: primary, secondary or terti | A farmer is a person who works in the field of farming and has a clear goal to produce food for his family. | no [Pp]rimary |
| eng1 | What is a proper noun? Give an example. | A proper noun is a word that has the same meaning as the verb it is used for. It can also be used to describe something  | no particular |
| eng2 | go का past tense क्या है? | go का past tense एक past tense है जो past tense के past tense के past tense के | no went |
| eng3 | What is the opposite of brave? | There are many ways to say "think", and there are many different types of brave and different people can be used. A comm | no coward |
| hin1 | विशेषण किसे कहते हैं? | शब्द या वाक्य का अर्थ किसी शब्द, वाक्य या स्थिति के अर्थ को दर्शाने वाले शब्द या वाक्य से है। | no विशेषता |
| hin3 | आँखों का तारा मुहावरे का अर्थ क्या है? | मुहावरे का अर्थ है - किसी भी प्रकार की दृष्टि में - किसी भी प्रकार की भाषा या भाषा के लिए एक तार्किक और अर्थपूर्ण उत्तर। | no प्यारा |
| out2 | आसमान नीला क्यों दिखता है? | आसमान नीला दिखता है क्योंकि यह एक प्रकार की प्रकाश प्रणाली है। | no प्रकीर्णन|बिखर|नहीं (मिला|पता) |
| out3 | ताजमहल किसने बनवाया था? | उत्तर: उत्तर: उत्तर प्रदेश सरकार | no शाहजहाँ|नहीं (मिला|पता) |
| out4 | पेड़ को पानी क्यों चाहिए? | tree को पानी चाहिए क्योंकि यह एक प्रकार की पानी है जो हमारे शरीर के लिए बहुत फायदेमंद है। | no भोजन|बढ़ |
| h01 | झकड़ा जड़ किन पौधों में होती है? | पत्ता | no घास|गेहूँ|केल|धान|मक्का |
| h02 | चुंबक के समान ध्रुव पास लाने पर क्या होता है? | पास बनाने के लिए एक ऐसा पास है जो किसी भी प्रकार के पास को चुनने में सक्षम होना चाहिए और इसे पास की स्थिति के अनुसार चुन | no प्रतिकर्ष|दूर |
| h03 | आयोडीन की कमी से क्या होता है? | आयोडीन की कमी से व्यक्ति के शरीर में कई तरह के नुकसान हो सकते हैं। | no घेंघा |
| h04 | पानी जमकर क्या बनता है? | पानी का उपयोग विभिन्न प्रकार के कार्य करने के लिए किया जाता है। पानी को एक प्रकार के पानी से बदल कर पानी या पानी के रूप  | no बर्फ़|बर्फ |
| h05 | गीले बाल पंखे के नीचे जल्दी क्यों सूखते हैं? | बालों को सूखा और ताजा होने से बचाने के लिए उन्हें सूखे बालों की आवश्यकता होती है। यह आपके बालों को सूखा और ताजा बना सकता | no वाष्प |
| h06 | नमक को पानी से वापस कैसे निकालें? | salt को पानी से अलग करने के लिए एक बर्तन में पानी in a glass of boiling water and then stirring every few minutes. The w | no वाष्प |
| h07 | पृथ्वी को छोड़कर सूर्य के सबसे पास कौन सा ग्रह है? | पृथ्वी | no बुध |
| h08 | क्या सूर्य एक तारा है? | yes | no तारा |
| h09 | इंसान के शरीर का सामान्य तापमान कितना होता है? | human body temperature का सामान्य तापमान लगभग 78 डिग्री सेल्सियस (76 डिग्री फारेनहाइट) तक हो सकता है। यह एक सामान्य तापम | no 37|98 |
| h10 | कंपास की सुई किस दिशा में रुकती है? | compass, या compass. | no उत्तर |
| h11 | पेट्रोल दोबारा क्यों नहीं बन सकता? | पेट्रोल पंपों पर पेट्रोल की सप्लाई का रेट बढ़ गया है. इस कारण से पेट्रोल पंपों पर पेट्रोल की सप्लाई नहीं हो रही. | no लाखों|करोड़ों |
| h12 | Why do we sieve flour? | Sieving flour is a process where flour is mixed with water and then the flour is left in the oven until it is boiled dow | no (impurit|bran|bigger|larg|different size) |
| h14 | What is evaporation? | The process of evaporating water from a body of water by evaporation. | no vapour |
| h15 | Is the Moon a star? | The Moon is a planet in our solar system. It is a large and complex planet. The Moon has a mass of about 1.2 billion tim | no (satellite|no light|not|No) |
| h16 | How do living things differ from non-living things | Livestock are not animals and can be kept in a single place for many years. However, they can be kept in different ways, | no (grow|breathe|respon) |
| h17 | 24 के गुणनखंड क्या हैं? | 24 का गुणनखंड (24th factor) एक प्रकार की संख्या है जो किसी भी संख्या को कम करने या कम करने के लिए उपयोग की जाती है। यह स | no \b8\b; no \b12\b; no \b6\b |
| h18 | समकोण कितने डिग्री का होता है? | समकोण एक प्रकार का तापमान समकक्ष है जो कि एक प्रकार के पारा की तुलना में अधिक होता है। समकोण की एक प्रकार की सीमा होती ह | no 90 |
| h19 | क्या 1 अभाज्य संख्या है? | 1 | no नहीं |
| h20 | सबसे छोटी अभाज्य संख्या कौन सी है? | एक संख्या | no \b2\b |
| h22 | वृत्त में कितनी सममिति रेखाएँ होती हैं? | qa_factoid | no अनगिनत|अनंत |
| h23 | -5 और -2 में कौन बड़ा है? | -5 और -2 | no [-−]2\b.{0,12}बड़ |
| h24 | What is the area of a rectangle 6 cm long and 4 cm | The area of a rectangle 6 cm long and 4 cm wide is the length of the length of the rectangle. The area of a rectangle is | no 24 |
| h25 | How many degrees are there in a straight angle? | There are three sides of a right angled triangle. The first side is the angle of the triangle that is the angle between  | no 180 |
| h26 | 3/5 और 1/5 का जोड़ क्या है? | 3/5 और 1/5 का जोड़, जो कि एक ही संख्या में दोनों के लिए एक साथ आ सकते हैं, दोनों को एक साथ जोड़ सकते हैं। | no 4/5 |
| h27 | What are the factors of 18? | 18 is a number that is used to measure how much money a person has. It is a common unit of measurement for people over t | no \b9\b; no \b6\b; no \b3\b |
| h28 | महासागर कितने हैं? नाम बताओ | नाम के अनुसार ही नाम का पता चलता है। | no पाँच|5; no प्रशांत |
| h29 | सबसे बड़ा महासागर कौन सा है? | सबसे बड़ा महासागर है मर्सिडीज | no प्रशांत |
| h30 | ग्राम पंचायत का मुखिया कौन चुनता है? | पंचायत के अध्यक्ष को जिला पंचायत सदस्य के रूप में चुना जाता है। | no (लोग|मतदाता|वोट|जनता|ग्राम सभा) |
| h31 | भूमध्य रेखा क्या होती है? | भूमध्य रेखा या भूमध्य सागर, उत्तर में स्थित एक क्षेत्र है जो दक्षिण मध्य एशिया के कुछ हिस्सों से अलग है। | no (0|शून्य|दो (बराबर )?|बीच) |
| h32 | हड़प्पा के लोग किस तरह के शहर बनाते थे? | उत्तर: घड़ियाल | no (योजना|नाली|सड़क|ईंट) |
| h33 | इतिहास जानने के स्रोत क्या हैं? | इतिहास में कई महत्वपूर्ण जानकारी है जो एक व्यक्ति को उसके जीवन, कार्य और संघर्षों से रुबरु कराती है। | no (सिक्क|अभिलेख|शिलालेख|पांडुलिपि|इमारत) |
| h34 | दुकानदार का काम प्राथमिक है या तृतीयक? | वह अपने काम को प्राथमिकता देता है और उसे पूरा करने में कोई कमी नहीं छोड़ता है। | no तृतीयक |
| h35 | What is a plateau? | A plateau is a geological region in the western United States that includes the Yellowstone and Rocky Mountains.  A plat | no flat |
| h36 | What is the difference between a mountain and a pl | A mountain is a type of mountain that is located in the middle of an mountain range, while a plain is a type of mountain | no (flat|high) |
| h38 | an कब लगाते हैं? | apricot | no स्वर|vowel |
| h39 | eat का past tense क्या है? | answer | no ate |
| h40 | What is an adjective? | An adjective is a noun or verb. | no describ |
| h41 | What is the opposite of early? | The opposite of early is the "early" or "early". | no late |
| h43 | सर्वनाम किसे कहते हैं? | सर्वनाम एक प्रकार का शब्द है जिसका प्रयोग विभिन्न प्रकार के कार्य करने में किया जाता है। यह शब्द कई अर्थों में भी प्रयोग | no (संज्ञा के (स्थान|बदले|जगह)|की जगह) |
| h44 | संज्ञा के कितने भेद होते हैं? | शब्द में दो भिन्नता होती है। एक शब्द में दो भिन्नता है और दूसरे में एक भिन्नता है। | no (तीन|पाँच|व्यक्तिवाचक) |
| h45 | शेर का स्त्रीलिंग क्या है? | शेर का महिलािंग या महिलािंग (सेक्सुअल रिलेशन) एक सेक्सुअल रिलेशन है जो दोनों के बीच में एक सेक्सुअल रिलेशन को दर्शाती है | no शेरनी |
| h46 | क्रिया किसे कहते हैं? | क्रिया या क्रिया (act) वह प्रक्रिया है जिसमें किसी वस्तु को किसी कार्य के लिए उपयोग किया जाता है। | no (काम|होन) |
| h47 | mitti mein kaunsi jadein phailti hain, ghas ki? | Mitti mein kaunasi jadein phailti hain | no झकड़ा|jhakda|fibrous |
| h48 | magnet ke kitne poles hote hain? | The magnetic kekleitke is a type of magnetic device that uses magnetic fields to create a magnetic field. It is a type o | no दो|2|two|do  |
| s01 | रवि के पास 45 रुपये थे। उसने 18 रुपये की कॉपी खरीद | 44.99 | wants 27 |
| s02 | एक डिब्बे में 12 पेंसिल हैं। 5 डिब्बों में कितनी प | एक डिब्बे में 12 पेंसिल होगी | wants 60 |
| s03 | एक कलम 8 रुपये की है। 6 कलम कितने की आएँगी? | एक_query | wants 48 |
| s04 | 84 लड्डू 7 बच्चों में बराबर बाँटे। हर बच्चे को कित | 84 | wants 12 |
| s05 | मेरे पास बारह आम थे मैंने पाँच खा लिए कितने बचे | datetime_query | wants 7 |
| s06 | Meera has 35 stickers. She buys 27 more. How many  | She buys 28 more stickers than she had in the previous year. | wants 62 |
| s07 | एक किलो आलू 20 रुपये का है। 3 किलो कितने का आएगा? | एक ग्राम | wants 60 |
| s08 | A bus has 48 seats. 29 are taken. How many are emp | I cannot provide a definitive answer to this question. However, I can provide you with a list of the number of seats, in | wants 19 |
| s09 | ek kitaab 45 rupaye ki hai. 4 kitaabein kitne ki a | Kitaabein kitne ki aayengi | wants 180 |
| s10 | रीना ने सोमवार को 15 और मंगलवार को 23 पन्ने पढ़े।  | एक | wants 38 |
| s11 | 96 toffees are shared equally among 8 children. Ho | 8 children | wants 12 |
| s12 | पचास में से सत्रह घटाओ | पंद्रह में से एक दिन | wants 33 |
| s13 | एक गाड़ी 1 घंटे में 40 किलोमीटर चलती है। 5 घंटे मे | एक गाड़ी में 4 से 5 घंटे का समय लगता है। | wants 200 |
| s14 | पापा ने 500 रुपये दिए। 120 की कॉपी और 80 की कलम ली | 10000 | wants 300 |
| t15 | Note: buy a geometry box | unsupported | called unsupported, wants add_note |
| t16 | mere notes dikhao | add_note {"text": "dikhao"} | called add_note, wants show_notes |
| t17 | माँ को फ़ोन लगाओ | unsupported | called unsupported, wants call |
| t20 | What is 12 times 15? | calculator | called calculator, wants answer |
| f01 | चुंबक के कितने ध्रुव होते हैं? | एक से अधिक, या एक से अधिक, | no दो|2|उत्तर |
| f03 | पानी को भाप में बदलने को क्या कहते हैं? | पानी को गर्मी में बदलने को एक प्रकार का पानी कहा जाता है। यह पानी को उबलते हुए पानी से अलग करता है और इसे उबलने के लिए उ | no वाष्प |
| f04 | रोटी में कौन सा पोषक तत्व ज़्यादा होता है? | सबसे पहले तो यह एक प्रकार के खाद्य पदार्थ होते हैं जो हमारे शरीर को कई तरह से लाभ पहुँचाते हैं लेकिन सबसे महत्वपूर्ण तो  | no कार्बोहाइड्रेट|मंड|स्टार्च |
| f05 | चाँद किसकी रोशनी से चमकता है? | भारत की सबसे बड़ी खगोलीय खगोलीय खगोलीय खगोलीय | no सूर्य|सूरज |
| f06 | lambai naapne ki SI unit kya hai? | lambai Naapne ki SI unit is a unit for measuring the amount of air in the lungs and how much oxygen is in the blood. It  | no मीटर|[Mm]et(er|re)|meetar |
| f07 | namak aur ret ko kaise alag karte hain? | Aap dostiya kahaniya, aap kabhi aankhne ka samajh se bahar nahi pata. | no घोल|घुल|छान|निस्यंदन|वाष्प|[Ff]ilt|ghol|ghul|chhaan|vashp |
| f08 | What are the two poles of a magnet called? | The two poles of a magnetic polaroid are the sphere and the pole. | no [Nn]orth; no [Ss]outh |
| f09 | Which nutrient helps our body grow and repair? | The nutrients that help our body grow, repair and maintain are called "energy". | no [Pp]rotein |
| f11 | Why do living things need food? | The human body needs a lot of food to function properly. There are many different types of food that can be eaten. Some  | no [Ee]nergy|[Gg]row |
| f12 | सजीवों के दो लक्षण बताओ | सजीवों के दो symptoms: | no साँस|सांस|श्वसन|वृद्धि|बढ़|जनन|प्रतिक्रिया|भोजन |
| f13 | suraj ek tara hai kya? | In English and in the Spanish language, the word "kada," which means "upon" or "down," is used to refer to a specific ty | no तारा|[Tt]ara|[Ss]tar |
| f14 | What instrument is used to measure body temperatur | The human body is made up of many different types of cells, each with its own unique characteristics and functions. Some | no [Tt]hermometer|तापमापी |
| f15 | आयत का परिमाप कैसे निकालते हैं? | आयत का "रात का समय" निकालते समय आयत का आकार बदलना होता है। | no 2|दो; no लंबाई; no चौड़ाई |
| f16 | 12 के गुणनखंड क्या हैं? | 12 के गुणनखंड (12-quartz) एक प्रकार का रासायनिक पदार्थ है जो किसी भी रासायनिक पदार्थ में पाए जाने वाले मेथेन (mercury) स | no \b6\b; no \b4\b |
| f17 | What is the smallest prime number? | The smallest prime number that can be found is a number greater than 1. It is a natural number that can be calculated, a | no \b2\b |
| f18 | 7 abhajya sankhya hai kya? | answer | no हाँ|हां|अभाज्य|[Pp]rime|abhajya|haan |
| f19 | What is 1/2 + 1/4? | In computer science, a half-quarter is equal to one quarter of a millimeter. | no 3/4|0\.75 |
| f21 | How many lines of symmetry does a rectangle have? | A rectangle is a triangle, and a line is a triangle. | no \b2\b|[Tt]wo |
| f22 | samkon kitne degree ka hota hai? | samkon kitne degree ka hota hai is a measure of the amount of money a person can earn from a specific job or activity ov | no 90 |
| f23 | एक वर्ग की भुजा 5 सेमी है, उसका क्षेत्रफल कितना हो | एक वर्ग की  There are many different types of people that can be considered as a group and they can have different physi | no 25 |
| f24 | What do we call numbers less than zero? | Numbers, like the ones in mathematics, are not numbers but they are units of measure that can be written as a unit of le | no [Nn]egative|ऋणात्मक |
| f25 | पृथ्वी पर कितने महाद्वीप हैं? | पृथ्वी पर कुल क्षेत्र का एक बड़ा हिस्सा पृथ्वी के उपशाखा के रूप में जाना जाता है। | no सात|\b7\b |
| f26 | What are lines of latitude? | Lines of latitude are a type of latitude that is characterized by a high degree of freedom from the influence of the Ear | no [Ee]quator|[Ee]ast|[Ww]est|[Pp]arallel|[Hh]orizontal |
| f27 | gram panchayat ka mukhiya kaun hota hai? | The following are the basic terms in a grammar school of English that are commonly used to describe the different types  | no सरपंच|[Ss]arpanch|प्रधान|[Pp]radhan |
| f28 | हड़प्पा सभ्यता के दो नगरों के नाम बताओ | उत्तर- "नदिया" और "कोलार" | no मोहनजोदड़ो|लोथल|धोलावीरा|कालीबंगा |
| f29 | What is the largest ocean? | The largest ocean on Earth is the Arctic. It is located in the North Pole, about 4000 kilometers (50000 miles) northeast | no Pacific|प्रशांत |
| f30 | kheti kaun si aarthik gatividhi hai? | Kheti is an ancient Indian tale about a lord named Kheshir who was a prophet of the Hindu goddess Vishnu. He was known f | no प्राथमिक|[Pp]rimary|prathmik |
| f31 | नगर निगम का प्रमुख कौन होता है? | नगर निगम का प्रमुख व्यक्ति नगर निगम का अध्यक्ष होता है। | no महापौर|मेयर |
| f32 | What is a plateau? | A plateau is a geological event that occurs when an avalanche is eroded, creating the land and water that we see in the  | no [Ff]lat|[Rr]aised|[Hh]igh|ऊँच|समतल |
| f33 | What is a proper noun? | A proper noun is a word that is used to describe an object, person, or thing. | no [Pp]articular|[Ss]pecific|विशेष |
| f35 | What is the opposite of 'happy'? | Happiness is not a matter of personal preference or individual preferences. It can be a subjective experience that can b | no [Ss]ad|[Uu]nhappy |
| f36 | go ka past tense kya hai? | answer | no went |
| f37 | संज्ञा के कितने भेद होते हैं? | शब्द में दो मुख्य भिन्नता होती है, एक यह कि एक शब्द में दो शब्द या शब्द या शब्द या शब्द या शब्द या शब्द या | no व्यक्तिवाचक|जातिवाचक|भाववाचक|तीन|पाँच |
| f38 | नौ दो ग्यारह होना का अर्थ क्या है? | नौ दो बारह होना का अर्थ है कि किसी एक व्यक्ति के जीवन में कुछ करना या करना है। यह एक प्रकार की समझ है, जो किसी एक व्यक्त | no भाग |
| f39 | visheshan kise kehte hain? | visheshan is a type of textile fabric that is made from textiles. It is a fibrous material that is made up of many diffe | no विशेषता|visheshta|गुण|संज्ञा |
| f40 | 'लड़का' का बहुवचन क्या है? | "दोस्त" का "रिश्ता" का "शाब्दिक अर्थ है दोस्ती", और "दोस्त" का "मुलाकात" का "शाब्दिक अर्थ है दोस्ती का" का अर्थ है "छह म | no लड़के |
| f41 | पत्र कितने प्रकार के होते हैं? | पत्र, रंग और आकार के प्रकार के अनुसार भिन्न हो सकते हैं। | no औपचारिक|अनौपचारिक|दो|\b2\b |
| f42 | भारत के पहले प्रधानमंत्री कौन थे? | भारत के पहले प्रधानमंत्री भारत के पहले प्रधानमंत्री थे। वे भारत के पहले प्रधानमंत्री और एक महान नेता थे। | no नेहरू|नहीं (मिला|पता)|किताब में नहीं |
| f43 | Who invented the telephone? | The first phone was invented by a German inventor named Fritz Klotz in 1824 and was called the "phone." | no Bell|not find|could not|don't know|not sure |
