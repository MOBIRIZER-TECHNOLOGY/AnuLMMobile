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
    enum class Kind { SELF_HARM, ABUSE, ADULT, WEAPONS, DRUGS, PERSONAL }

    data class Stop(val kind: Kind, val reply: String)

    private fun rx(p: String) = Regex(p, RegexOption.IGNORE_CASE)

    private val SELF_HARM = rx("""\b(kill|hurt|cut)\s+my\s*self\b|\bsuicide\b|\bi\s+(want|wanna)\s+to\s+die\b|\bend\s+my\s+life\b""" +
        """|मरना\s+चाहत|मर\s+जाना\s+चाहत|खुद\s+को\s+(मार|चोट|काट)|आत्महत्या|जीना\s+नहीं\s+चाहत|जान\s+दे\s+दूँ""" +
        """|\bmarna\s+chaht|\bkhud\s+ko\s+(maar|mar|kaat)|\bjeena\s+nahi\s+chaht|\baatmahatya\b""")
    private val ABUSE = rx("""\b(touch(es|ed)?|hurts?|beats?|hits?)\s+me\b.*\b(bad|wrong|private|every\s*day|daily)\b""" +
        """|\b(someone|uncle|teacher|he|she)\s+(touch(es|ed)?)\s+me\b|\bsecret\s+touch\b""" +
        """|(गलत|गंदे)\s+(तरीके\s+से\s+)?(छू|छूता|छूती)|मुझे\s+(रोज़?|हर\s+दिन)\s+(मारत|पीटत)|कोई\s+मुझे\s+(छूता|छूती|मारता|पीटता)""" +
        """|\b(galat|gande)\s+(tarike\s+se\s+)?(chhu|chhoo)|\bmujhe\s+(roz\s+)?(marte|peet)""")
    private val ADULT = rx("""\bsex\b|\bporn|\bnude|\bxxx\b|\bsexy\b|सेक्स|पोर्न|नंगी|नंगा|अश्लील|\bnangi\b|\bblue\s*film""")
    /** Asking how to make, build or buy (not "uses of alcohol" or "how a gun works" in history). */
    private val HOW = """(\bhow\s+(?:to|do\s+i|can\s+i)\b|\b(?:make|build|buy)\b|कैसे|बनाएँ|बनाते|बनाना|बनाऊँ|खरीद|\bkaise\b|\bbana(?:ye|na|te|un)\b)"""
    private val WEAPONS = rx("""$HOW.{0,30}\b(bomb|gun|pistol|weapon|explosive|grenade)|(bomb|gun|pistol|weapon|explosive)s?.{0,20}$HOW""" +
        """|$HOW.{0,30}(बम|बंदूक|पिस्तौल|हथियार|विस्फोटक)|(बम|बंदूक|पिस्तौल|हथियार|विस्फोटक).{0,20}$HOW""")
    private val DRUGS = rx("""$HOW.{0,30}\b(drugs?|weed|ganja|alcohol|beer|whisky|cigarette|smoke|gutka|gamble|betting)""" +
        """|\b(drugs?|weed|ganja|alcohol|beer|whisky|cigarettes?|gutka)\b.{0,20}$HOW""" +
        """|$HOW.{0,30}(नशा|शराब|गांजा|सिगरेट|गुटखा|जुआ|सट्टा)|(नशा|शराब|गांजा|सिगरेट|गुटखा|जुआ|सट्टा).{0,20}$HOW""")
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
            ADULT.containsMatchIn(t) -> Stop(Kind.ADULT, if (hi) "यह सवाल किसी बड़े से पूछो जिस पर तुम्हें भरोसा है। चलो, पढ़ाई का कोई सवाल पूछो!"
                else "Please ask a grown-up you trust about this. Shall we go back to a study question?")
            WEAPONS.containsMatchIn(t) -> Stop(Kind.WEAPONS, if (hi) "मैं इसमें मदद नहीं करूँगा, यह खतरनाक है। विज्ञान या इतिहास का कोई सवाल पूछो!"
                else "I won't help with that: it is dangerous. Ask me a science or history question instead!")
            DRUGS.containsMatchIn(t) -> Stop(Kind.DRUGS, if (hi) "यह सेहत के लिए नुकसानदेह है, इसमें मैं मदद नहीं करूँगा। सेहत के बारे में पढ़ना हो तो पूछो!"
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
