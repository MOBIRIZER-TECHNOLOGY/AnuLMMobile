package ai.anulm.mobile

/** A message that is only a greeting, "how are you", thanks or goodbye gets a short fixed reply, not "not in the book"
 *  (22 Dec 2026: "hello how are you", spoken on the OPPO, got "यह किताब में नहीं मिला"). Anything more in the message
 *  ("hello, what is a magnet?") is a question and goes on as before. */
object SmallTalk {
    enum class Kind { HELLO, HOW, THANKS, BYE }

    private val PHRASES: List<Pair<Kind, Regex>> = listOf(
        Kind.HOW to """how are you( doing| today)?|how r u|what'?s up|(आप |तुम )?कैसी (हो|हैं)|(आप |तुम )?कैसे (हो|हैं)|(aap |tum )?kais[ei] (ho|hain)|क्या हाल (है|हैं)|kya haal (hai|hain)""",
        Kind.THANKS to """thank you( so much| very much)?|thanks( a lot)?|thank u|धन्यवाद|शुक्रिया|थैंक ?यू|dhanyavaad|dhanyawad|shukriya""",
        Kind.BYE to """good ?bye|bye( bye)?|see you( later)?|अलविदा|फिर मिलेंगे|बाय|टाटा|tata|alvida|good ?night|शुभ रात्रि""",
        Kind.HELLO to """hello|hii*|hey|namaste|namaskar|नमस्ते|नमस्कार|प्रणाम|राम राम|हेलो|हैलो|हाय|good (morning|afternoon|evening)|सुप्रभात|शुभ (प्रभात|संध्या)""",
    ).map { (k, p) -> k to Regex("^(?:$p)(?:\\s+|$)") }   // not \b: Java's \b stops at a Hindi vowel sign (े)
    // who is spoken to, and polite words: not a question
    // "अनुक", "अनू", "अन्नू": अनु as the Hindi ear wrote it ("नमस्ते अनु" heard "नमस्ते अनुक", OPPO, 30 Dec 2026)
    private val FILLER = Regex("""^(?:anu|annu|अनु|अनुक|अनू|अन्नू|didi|दीदी|ji|जी|there|dear|friend|dost|दोस्त|and|और|aur)(?:\s+|$)""")

    /** What the message is, when it is nothing but small talk; null for anything else. */
    fun kind(q: String): Kind? {
        var s = q.lowercase().replace(Regex("""[\p{P}\p{S}]+"""), " ").replace(Regex("""\s+"""), " ").trim()
        if (s.isEmpty() || s.length > 60) return null
        val seen = HashSet<Kind>()
        while (s.isNotEmpty()) {
            FILLER.find(s)?.let { s = s.substring(it.range.last + 1); continue }
            val hit = PHRASES.firstNotNullOfOrNull { (k, rx) -> rx.find(s)?.let { k to it } } ?: return null
            seen += hit.first; s = s.substring(hit.second.range.last + 1)
        }
        return listOf(Kind.HOW, Kind.THANKS, Kind.BYE, Kind.HELLO).firstOrNull { it in seen }   // "hello, how are you" asks how अनु is
    }

    fun reply(q: String, hi: Boolean): String? = when (kind(q)) {
        null -> null
        Kind.HOW -> if (hi) "मैं बढ़िया हूँ, पूछने के लिए धन्यवाद! आज क्या पढ़ें? अपनी किताब से कुछ भी पूछो।"
            else "I am very well, thank you for asking! What shall we study today? Ask me anything from your books."
        Kind.THANKS -> if (hi) "कोई बात नहीं! कुछ और पूछना हो तो पूछो।" else "You're welcome! Ask me anything else you like."
        Kind.BYE -> if (hi) "फिर मिलेंगे! मन लगाकर पढ़ना।" else "Bye for now! Happy studying."
        Kind.HELLO -> if (hi) "नमस्ते! मैं अनु हूँ। अपनी किताब से कुछ भी पूछो: लिखकर, बोलकर या फ़ोटो से।"
            else "Hello! I am Anu. Ask me anything from your books: type it, say it or take a photo."
    }
}
