package ai.anulm.mobile

/**
 * A chat model (Gemma, the test app) answering from the book (Pawan, 24 Dec 2026: typed chat with Gemma, from the book): the
 * passages the books' search found go in with the question, and the reply is kept only when its words are the book's.
 * Its numbers, in digits or words, must all be in the passages or the question: "एक मीटर में दस सेंटीमीटर" was Gemma's own
 * (models check, OPPO 24 Dec 2026), and a wrong number is the slip a child cannot see.
 */
object BookRead {
    const val NONE = "NOT_IN_BOOK"

    /** The least share of the reply's content words found in the passages or the question. */
    const val SHARE = 0.75

    fun system(lang: String) = "You are Anu, a kind tutor for Indian school children. Answer the question using only the book " +
        "passages given, in one to three short sentences, keeping the book's own words where you can. Add nothing that the passages " +
        "do not say. " + (if (lang == "hi") "Reply in simple Hindi (Devanagari)." else "Reply in simple British English.") +
        " If the passages do not answer the question, reply with exactly $NONE and nothing else."

    fun user(q: String, passages: List<String>) =
        "Book passages:\n" + passages.mapIndexed { i, p -> "[${i + 1}] ${p.trim()}" }.joinToString("\n") + "\n\nQuestion: ${q.trim()}"

    private val DIGITS = Regex("""\d+(?:[.,]\d+)*""")
    private val WORD = Regex("""[\p{L}\p{M}]+""")

    /** The model read the passages and said they do not answer the question. */
    fun none(reply: String) = reply.contains(NONE, ignoreCase = true) || reply.replace(' ', '_').contains(NONE, ignoreCase = true) ||
        SAYS_NOT.containsMatchIn(reply)

    /** The same said in words: "The passages do not say why plants need sunlight." (OPPO, 25 Dec 2026: shown as the answer twice in 160). */
    private val SAYS_NOT = Regex("(?i)\\b(passages?|text|book)\\s+(do|does)\\s*(n't|not)\\s+(say|mention|tell|explain|give|answer|state)|" +
        "\\bnot\\s+(mentioned|given|stated|explained)\\s+in\\s+the\\s+(passages?|text|book)|" +
        "(अनुच्छेद|गद्यांश|पाठ|किताब|पैसेज)\\S*\\s+(में\\s+)?(यह\\s+|इसके\\s+बारे\\s+में\\s+)?(नहीं\\s+(बताया|दिया|लिखा)|कुछ\\s+नहीं)")

    /** The reply as one paragraph, or null: the model said the passages do not answer, or words or numbers of its own. */
    fun check(reply: String, passages: List<String>, q: String): String? {
        val a = reply.replace("**", "").lines().map { it.trim().removePrefix("- ").removePrefix("* ") }.filter { it.isNotEmpty() }
            .joinToString(" ").trim()
        if (a.isEmpty() || none(a)) return null
        val src = (passages + q).joinToString("\n")
        val bookNums = DIGITS.findAll(src).map { it.value.replace(",", "") }.toSet()
        if (DIGITS.findAll(a).any { it.value.replace(",", "") !in bookNums }) return null
        val bookWords = WORD.findAll(src).map { it.value.lowercase() }.toSet()
        if (WORD.findAll(a).map { it.value.lowercase() }.any { NumWords.isWord(it) && it !in bookWords }) return null
        val book = passages.flatMap { StudyPack.tokens(it) }.toSet() + StudyPack.tokens(q)
        val words = StudyPack.tokens(a).filter { !AnswerBank.light(it) }
        if (words.isEmpty() || words.count { it in book } < words.size * SHARE) return null
        // and it speaks of what was asked: "कपड़े का बहुवचन" for "'लड़का' का बहुवचन", a passage on evaporation for "पानी जमकर क्या बनता है?"
        if (!AnswerBank.covers(q, a)) return null
        return a
    }
}
