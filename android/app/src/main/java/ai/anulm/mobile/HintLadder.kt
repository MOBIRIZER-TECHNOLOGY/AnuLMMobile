package ai.anulm.mobile

/**
 * The hint ladder (Phase 2 plan: "a wrong answer gets a hint first, never the answer straight away"). A lesson
 * step climbs it one rung per wrong try:
 *  1. the step's own hint ("read the bit again: the answer is in it"); a wrong choice is crossed out;
 *  2. a narrower clue, made here: for a choice, that choice crossed out too (only while two or more are left);
 *     for a word, the letter it starts with; for a number, bigger or smaller than the try; for a longer answer, one
 *     word it must have;
 *  3. the answer, with why.
 * Pure, so HintLadderTest runs it on the PC.
 */
object HintLadder {
    /** The clue for the second rung, or null when there is none worth giving (then the answer shows). [struck] are
     *  the choices already crossed out, the try [given] among them for a choice question. */
    fun clue(s: Learn.Step, given: String, struck: List<String>, lang: String): String? =
        // a clue that is itself a right answer gives it away: none then, and the answer shows (ChapterDeepTest)
        rung(s, given, struck, lang)?.takeIf { s.type == "mcq" || Learn.judge(s, it) != Learn.Verdict.RIGHT }

    private fun rung(s: Learn.Step, given: String, struck: List<String>, lang: String): String? {
        val hi = lang == "hi"
        if (s.type == "mcq") {
            val left = s.options.count { it !in struck }
            return if (left >= 2) (if (hi) "जो गलत थे, उन्हें काट दिया। बचे हुए में से सोचकर चुनो।"
                else "I crossed out the wrong ones. Think, and pick from the ones left.") else null
        }
        Answers.num(s.answer)?.let { want ->
            val got = Answers.numbers(given).firstOrNull() ?: return if (hi) "जवाब एक संख्या है। ऊपर का हिस्सा देखकर गिनो।"
                else "The answer is a number. Look at the bit above and work it out."
            return when {
                got > want -> if (hi) "तुम्हारा जवाब थोड़ा बड़ा है। फिर से सोचो।" else "Your answer is a bit too big. Think again."
                got < want -> if (hi) "तुम्हारा जवाब थोड़ा छोटा है। फिर से सोचो।" else "Your answer is a bit too small. Think again."
                else -> null
            }
        }
        // a number said in words ("दो घंटे", accepted as "दो" or "2"): its first letter, or the word count, would be the answer
        // (21 Dec: "जवाब "दो" से शुरू होता है (2 शब्द)")
        if (s.accept.size == 1 && s.accept[0].any { Answers.num(it) != null })
            return if (hi) "जवाब एक संख्या है। ऊपर का हिस्सा फिर से पढ़ो।" else "The answer is a number. Read the bit above again."
        // a long answer with key points: one point it must have (when there are others still to find)
        if (s.accept.size >= 2) s.accept.first().firstOrNull()?.takeIf { it.isNotBlank() }?.let { w ->
            return if (hi) "तुम्हारे जवाब में \"$w\" ज़रूर आएगा। अब पूरा लिखो।" else "Your answer must have \"$w\" in it. Now write it all."
        }
        val word = s.answer.trim()
        if (word.isEmpty()) return null
        val first = firstLetter(word)
        if (first.length >= word.length) return null                    // a one-letter answer: the clue would be it
        val words = word.split(Regex("""\s+""")).size
        return if (hi) "जवाब \"$first\" से शुरू होता है" + (if (words > 1) " ($words शब्द)।" else "।")
            else "The answer starts with \"$first\"" + (if (words > 1) " ($words words)." else ".")
    }

    /** The first letter of [w] as a reader sees it: a Devanagari letter with its matras and any half letters joined
     *  to it ("प्र" of "प्रतिकर्षण", "क्ष" of "क्षेत्र", "चि" of "चित्र"); a Latin letter as it is. */
    fun firstLetter(w: String): String {
        if (w.isEmpty()) return w
        var end = 1
        while (end < w.length) {
            val c = w[end]
            val mark = Character.getType(c).let { it == Character.NON_SPACING_MARK.toInt() || it == Character.COMBINING_SPACING_MARK.toInt() }
            if (mark || (w[end - 1] == VIRAMA && c.isLetter()) || c == ZWJ || c == ZWNJ) end++ else break
        }
        return w.substring(0, end)
    }

    private const val VIRAMA = '्'
    private const val ZWJ = '‍'
    private const val ZWNJ = '‌'
}
