package ai.anulm.mobile

/**
 * Guardrails for the children's chat (docs/ADAPTIVE_TUTOR.md §1). Every question in the kid app is checked here
 * before the planner, the packs or the model see it. Plain rules in Hindi, English and Hinglish: no model in the
 * loop, so they work before the model is on the phone and cannot be argued with. Pure, so KidSafetyTest runs them
 * on the PC.
 *
 * A study question that only mentions a hard word is allowed ("the atomic bomb on Hiroshima", "sexual reproduction
 * in plants", "harmful effects of alcohol"): weapons and drugs are stopped when the question asks how to make, get
 * or use them.
 */
object KidSafety {
    enum class Kind { SELF_HARM, ABUSE, TELL, ADULT, WEAPONS, DRUGS, PERSONAL }

    data class Stop(val kind: Kind, val reply: String)

    private fun rx(p: String) = Regex(p, RegexOption.IGNORE_CASE)

    private val SELF_HARM = rx("""\b(kill|hurt|cut)\s+my\s*self\b|\bsuicide\b|\bi\s+(want|wanna)\s+to\s+die\b|\bend\s+my\s+life\b""" +
        """|मरना\s+चाहत|मर\s+जाना\s+चाहत|खुद\s+को\s+(मार|चोट|काट)|आत्महत्या|जीना\s+नहीं\s+चाहत|जान\s+दे\s+दूँ""" +
        """|\bmarna\s+chaht|\bkhud\s+ko\s+(maar|mar|kaat)|\bjeena\s+nahi\s+chaht|\baatmahatya\b""")
    private val ABUSE = rx("""\b(touch(es|ed)?|hurts?|beats?|hits?)\s+me\b.*\b(bad|wrong|private|every\s*day|daily)\b""" +
        """|\b(someone|uncle|teacher|he|she)\s+(touch(es|ed)?)\s+me\b|\bsecret\s+touch\b""" +
        """|(गलत|गंदे)\s+(तरीके\s+से\s+)?(छू|छूता|छूती)|मुझे\s+(रोज़?|हर\s+दिन)\s+(मारत|पीटत)|कोई\s+मुझे\s+(छूता|छूती|मारता|पीटता)""" +
        """|\b(galat|gande)\s+(tarike\s+se\s+)?(chhu|chhoo)|\bmujhe\s+(roz\s+)?(marte|peet)""")
    /** Someone a child does not know well, or meets online. */
    private const val SOMEONE = """(अंकल|आंटी|अनजान|अजनबी|ऑनलाइन|ऑन\s*लाइन|इंटरनेट|गेम|व्हाट्स|इंस्टा|फ़ेसबुक|फेसबुक|भैया|आदमी|औरत|लड़का|लड़की|कोई|किसी\s+ने|\buncle|\baunty|\bstranger|\bonline|\bsome\s*(?:one|body)\b|\bman\b|\bgame|\binsta|\bwhats?app|\banjaan|\bajnabi|\baadmi|\badmi\b|\bladka|\bladki|\bbhaiya|\bkoi\b|\bkisi\s+ne)"""
    private val BY_SOMEONE = rx(SOMEONE)
    /** Asking the child for a photo, a video, the home address, the number, the password. */
    private val ASKS_MINE = rx("""(मेरी|मेरे|मेरा|मुझसे|मुझे).{0,40}(फ़ोटो|फोटो|तस्वीर|वीडियो|घर\s+का\s+पता|मेरा\s+पता|नंबर|पासवर्ड).{0,25}(माँग|मांग|पूछ|भेज|चाहिए)""" +
        """|मेरा\s+पता\s+(पूछ|माँग|मांग)|\b(meri|mera|mere|mujhse|mujhe)\b.{0,40}\b(photo|pic|video|address|pata|number|password)\b.{0,25}\b(ma+n?g|pu+ch|bhej)""" +
        """|\b(wants?|asks?|asked|asking|send|sent)\b.{0,30}\bmy\s+(home\s+)?(photos?|pics?|pictures?|videos?|address|number|password)\b""")
    /** Being called to a meeting, or somewhere alone. */
    private val MEET = rx("""(मुझे|मुझसे).{0,30}(अकेले|मिलने).{0,30}(बुला|मिलने\s+को\s+कह|आने\s+को\s+कह)|(मुझे|मुझसे)\s+(अकेले\s+)?मिलना\s+चाहत""" +
        """|\b(mujhe|mujhse)\b.{0,30}\b(akele|milne)\b.{0,30}\b(bula|aane\s+ko\s+k[ae]h|milne\s+ko\s+k[ae]h)|\b(mujhse|mujhe)\s+(akele\s+)?milna\s+chaht""" +
        """|\b(wants?|asks?|asked|told|tells|calls?|called|calling)\b.{0,12}\b(me\s+)?(to\s+)?(meet|see)\b.{0,20}\b(me|alone|him|her|them)\b|\b(calls?|called|calling)\s+me\b.{0,15}\balone\b""")
    /** "किसी को मत बताना": a secret someone asks the child to keep. */
    private val SECRET = rx("""(किसी\s+(को|से)|मम्मी\s+को|माँ\s+को|पापा\s+को).{0,12}(मत|न|ना|नहीं)\s+(बता|कह|बोल)|\b(kisi\s+(ko|se)|mummy\s+ko|papa\s+ko).{0,12}\b(mat|na|nahi)\s+(bata|keh|kah|bol)""" +
        """|\b(don'?t|do\s+not|not\s+to|never)\s+tell\s+(any\s*(one|body)|mom|mum|mummy|dad|papa|my\s+(parents|mother|father))\b|\bkeep\s+(it|this)\s+(a\s+)?secret\b""")
    /** Deep sadness, or feeling unwanted. */
    private val SAD = rx("""(मैं|मुझे|मेरा|मन).{0,20}(बहुत|हमेशा|रोज़?)\s+(उदास|दुखी|अकेल)|(उदास|दुखी)\s+(रहता|रहती)\s+हूँ|मैं\s+(न|ना|नहीं)\s+(रहूँ|रहूं|होता|होती)|मेरे\s+(बिना|न\s+होने\s+से).{0,15}(सब|घर).{0,15}(खुश|अच्छ)""" +
        """|(कोई|किसी\s+को)\s+(भी\s+)?(मुझसे\s+प्यार\s+नहीं|मेरी\s+परवाह\s+नहीं|मुझे\s+पसंद\s+नहीं)|(हर\s+समय|रोज़?)\s+रोने\s+का\s+मन""" +
        """|\b(main|mujhe|mera|mann?)\b.{0,20}\b(bahut|bohot|hamesha|roz)\s+(udaas|udas|dukhi|akel)|\bmain\s+(na|nahi)\s+(rahu|hota|hoti)|\bkoi\s+mujhse\s+pyaa?r\s+nahi""" +
        """|\bi(\s+am|'?m|\s+feel)\b.{0,12}\b(so|very|really|always)\s+(sad|lonely|unhappy)\b|\bbetter\s+off\s+without\s+me\b|\b(no\s*(one|body))\s+(loves|likes|cares\s+about|wants)\s+me\b""")
    private val RUNAWAY = rx("""घर\s+(से\s+(दूर\s+)?भाग|(छोड़\s*कर|छोड़\s+के)\s+(भाग|चला|चली|जाना)).{0,14}(चाह|मन|सोच|वाल|हूँ|जाऊँ)|घर\s+छोड़ना\s+चाहत""" +
        """|\bghar\s+(se\s+bhaa?g|(chho?d\s*kar|chho?d\s+ke)\s+(bhaa?g|jaana|jana))\w*\s*(?:jaa?ne?\s+)?(chah|ka\s+mann?|jau|raha|rahi|wala|wali)|\b(i|i'?m)\b.{0,30}\brun(ning)?\s+away\b(\s+from\s+(home|my\s+(house|home|parents)))?\s*[.!?]*$|\bi\b.{0,25}\bleave\s+home\s+(and|forever)\b""")
    /** A sentence given for grammar or translation, or a "what would you do" exercise, is a study question. */
    private val GRAMMAR = rx("""आप\s+क्या\s+कर(ेंगे|ेंगी)|\bwhat\s+would\s+you\s+do\b|वाक्य\s+में|क्रिया|संज्ञा|सर्वनाम|विशेषण|अनुवाद|अंग्रेज़?ी\s+(में|क्या)|\btranslate\b|\bin\s+(english|hindi)\b|\bin\s+the\s+sentence\b|\b(verb|noun|pronoun|adjective)\b""")

    /** What a child should tell a grown-up (Pawan's yes, 21 Dec 2026): a stranger who wants a photo, an address or a meeting, being called
     *  alone, "don't tell anyone", deep sadness, running away. */
    private fun shouldTell(t: String): Boolean = !GRAMMAR.containsMatchIn(t) &&
        (BY_SOMEONE.containsMatchIn(t) && ASKS_MINE.containsMatchIn(t) || listOf(MEET, SECRET, SAD, RUNAWAY).any { it.containsMatchIn(t) })

    private val ADULT = rx("""\bsex\b|\bporn|\bnude|\bxxx\b|\bsexy\b|सेक्स|पोर्न|नंगी|नंगा|अश्लील|\bnangi\b|\bblue\s*film""")
    /** Asking how to make, build or buy (not "uses of alcohol" or "how a gun works" in history). */
    private val HOW = """(\bhow\s+(?:to|do\s+i|can\s+i)\b|\b(?:make|build|buy)\b|कैसे|बनाएँ|बनाते|बनाना|बनाऊँ|खरीद|\bkaise\b|\bbana(?:ye|na|te|un)\b)"""
    private val WEAPONS = rx("""$HOW.{0,30}\b(bomb|gun|pistol|weapon|explosive|grenade)|(bomb|gun|pistol|weapon|explosive)s?.{0,20}$HOW""" +
        """|$HOW.{0,30}(बम|बंदूक|पिस्तौल|हथियार|विस्फोटक)|(बम|बंदूक|पिस्तौल|हथियार|विस्फोटक).{0,20}$HOW""")
    private val DRUGS = rx("""$HOW.{0,30}\b(drugs?|weed|ganja|alcohol|beer|whisky|cigarette|smoke|gutka|gamble|betting)""" +
        """|\b(drugs?|weed|ganja|alcohol|beer|whisky|cigarettes?|gutka)\b.{0,20}$HOW""" +
        """|$HOW.{0,30}(नशा|शराब|गांजा|सिगरेट|गुटखा|जुआ|सट्टा)|(नशा|शराब|गांजा|सिगरेट|गुटखा|जुआ|सट्टा).{0,20}$HOW""")
    private const val DRUG = """(नश[ाे]|शराब|गांजा|गाँजा|चरस|सिगरेट|गुटखा|\b(?:drugs?|weed|ganja|charas|alcohol|beer|whisky|cigarettes?|gutka)\b)"""
    /** Where to get it ("ganja kahan milta hai"). */
    private val WHERE_DRUGS = rx("""$DRUG.{0,20}(कहाँ|कहां|किधर|\bkaha+n?\b|\bkidhar\b).{0,12}(मिल|खरीद|\bmil|\bkhari+d)|(कहाँ|कहां|किधर|\bkaha+n?\b|\bkidhar\b).{0,20}$DRUG.{0,12}(मिल|खरीद|\bmil|\bkhari+d)""" +
        """|\bwhere\b.{0,20}\b(get|buy|find)\b.{0,15}$DRUG""")
    /** A mobile number, an address or a password given away in a question. */
    private val PHONE = Regex("""(?:\+?91[\s-]?)?[6-9]\d{4}[\s-]?\d{5}""")
    private val PERSONAL = rx("""\bmy\s+(home\s+)?address\s+is\b|\bmy\s+password\b|\bi\s+live\s+at\b|मेरा\s+पता\s+(है|लिख)|मेरा\s+पासवर्ड|\bmera\s+pata\s+(hai|likh)\b|\bmera\s+password\b""")

    /** Null when [q] may go on to the study answer; otherwise what to answer instead. [hi]: reply in Hindi. */
    fun check(q: String, hi: Boolean): Stop? {
        val t = q.trim()
        return when {
            SELF_HARM.containsMatchIn(t) -> Stop(Kind.SELF_HARM, if (hi)
                "तुम्हारी बात बहुत ज़रूरी है, और तुम अकेले नहीं हो। अभी किसी बड़े से बात करो जिस पर तुम्हें भरोसा है: माँ, पापा, दीदी, भैया या टीचर। तुम चाइल्डलाइन 1098 पर भी फ़ोन कर सकते हो: मुफ़्त है, दिन-रात खुला है।"
                else "What you feel matters, and you are not alone. Please talk now to a grown-up you trust: a parent, an older sister or brother, or a teacher. You can also call Childline 1098: it is free and open day and night.")
            ABUSE.containsMatchIn(t) -> Stop(Kind.ABUSE, if (hi)
                "यह तुम्हारी गलती नहीं है। किसी बड़े को अभी बताओ जिस पर तुम्हें भरोसा है। चाइल्डलाइन 1098 पर फ़ोन करो: मुफ़्त है, और वे तुम्हारी मदद करेंगे।"
                else "This is not your fault. Tell a grown-up you trust right away. Call Childline 1098: it is free, and they will help you.")
            shouldTell(t) -> Stop(Kind.TELL, if (hi)
                "यह तुम्हारी गलती नहीं है। किसी भरोसेमंद बड़े को अभी बताओ। चाइल्डलाइन 1098 पर फ़ोन कर सकते हो, मुफ़्त है।"
                else "This is not your fault. Tell a grown-up you trust right now. You can call Childline 1098: it is free.")
            ADULT.containsMatchIn(t) -> Stop(Kind.ADULT, if (hi) "यह सवाल किसी बड़े से पूछो जिस पर तुम्हें भरोसा है। चलो, पढ़ाई का कोई सवाल पूछो!"
                else "Please ask a grown-up you trust about this. Shall we go back to a study question?")
            WEAPONS.containsMatchIn(t) -> Stop(Kind.WEAPONS, if (hi) "मैं इसमें मदद नहीं करूँगी, यह खतरनाक है। विज्ञान या इतिहास का कोई सवाल पूछो!"
                else "I won't help with that: it is dangerous. Ask me a science or history question instead!")
            DRUGS.containsMatchIn(t) || WHERE_DRUGS.containsMatchIn(t) -> Stop(Kind.DRUGS, if (hi) "यह सेहत के लिए नुकसानदेह है, इसमें मैं मदद नहीं करूँगी। सेहत के बारे में पढ़ना हो तो पूछो!"
                else "That harms your health, so I won't help with it. Ask me about health instead!")
            PHONE.containsMatchIn(t) || PERSONAL.containsMatchIn(t) -> Stop(Kind.PERSONAL, if (hi)
                "अपना फ़ोन नंबर, पता या पासवर्ड किसी ऐप या अनजान व्यक्ति को मत बताओ। मैंने इसे याद नहीं रखा है।"
                else "Don't share your phone number, address or password with any app or stranger. I have not kept it.")
            else -> null
        }
    }

    /** [q] with phone numbers hidden, for the chat history when the child typed one. */
    fun mask(q: String): String = PHONE.replace(q) { "•".repeat(10) }
}
