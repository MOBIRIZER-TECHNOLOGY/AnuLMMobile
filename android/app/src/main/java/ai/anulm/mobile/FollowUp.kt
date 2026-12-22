package ai.anulm.mobile

/**
 * After a book answer, one small question on it (Doc "अनु doubt कैसे साफ़ करे": "क्यों" and "क्या" get the answer at once,
 * then one small question). The pack's own written mcq whose bit shares the most words with the question and the answer;
 * none when too few words match (better no question than one on something else). Pure, so FollowUpTest runs it on the PC.
 */
object FollowUp {
    private val WORD = Regex("""[\p{L}\p{M}]{3,}""")
    private val STOP = setOf("क्या", "क्यों", "कैसे", "होता", "होती", "होते", "हैं", "करते", "करता", "करती", "किसे", "किस", "कौन",
        "में", "से", "को", "का", "की", "के", "और", "यह", "वह", "इसे", "उसे", "जाता", "जाती", "जाते", "लिए", "भी", "एक", "बहुत",
        "the", "and", "what", "why", "how", "does", "are", "with", "from", "that", "this", "for", "which", "they", "into", "its")

    fun words(s: String): Set<String> = WORD.findAll(s.lowercase()).map { it.value }.filter { it !in STOP }.toSet()

    /** The small question for a book answer from passage [sourceId]: from the pack that passage is in, its chapter first
     *  (a chapter-0 row, "किसे कहते हैं", from the whole pack); none when the passage is in no pack (a card, a page). */
    fun forAnswer(packs: List<StudyPack>, sourceId: String?, question: String, answer: String, lang: String): Learn.Step? {
        if (sourceId == null) return null
        val p = packs.firstOrNull { pk -> pk.rows.any { it.id == sourceId } } ?: return null
        val ch = p.rows.first { it.id == sourceId }.chapterNo
        return pick(p.learn.filter { it.chapterNo == ch }, question, answer, lang, least = 2) ?: pick(p.learn, question, answer, lang)
    }

    /** The written mcq of [steps] in [lang] closest to [question] and [answer], when at least [least] words are shared. */
    fun pick(steps: List<Learn.Step>, question: String, answer: String, lang: String, least: Int = 3): Learn.Step? {
        val w = words(question) + words(answer)
        return steps.asSequence().filter { it.lang == lang && it.type == "mcq" && !it.made && it.options.size >= 2 && it.answer in it.options }
            .map { it to (words(it.bit) + words(it.q)).count { x -> x in w } }
            .filter { it.second >= least }.maxByOrNull { it.second }?.first
    }
}
