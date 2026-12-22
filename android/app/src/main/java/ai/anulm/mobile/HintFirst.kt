package ai.anulm.mobile

import kotlin.math.abs

/**
 * Hint first, answer later (research point 1, docs/ADAPTIVE_TUTOR.md): for a sum the app works out, the child
 * first gets a hint and tries; the worked answer shows after a right try, after two wrong tries, or when the
 * child taps "हल दिखाओ". (An unguarded tutor that hands over answers raised practice scores but lowered exam
 * scores in the Bastani et al. study, PNAS 2025; a hint-giving one did not.) Pure, so HintFirstTest runs it on the PC.
 */
object HintFirst {
    /** A sum waiting for the child's own answer. [value] is the right result; [tries] wrong answers so far. */
    data class Tutor(val hint: String, val value: Double, val tries: Int = 0, val revealed: Boolean = false,
                     /** A sum the doubt flow can take (Doubt): asks where the child is stuck, hints by step, then a new sum. */
                     val sum: Doubt.Sum? = null, val hints: Int = 0,
                     /** The new sum done without help: only this one right clears the doubt. */
                     val check: Boolean = false)

    enum class Verdict { RIGHT, WRONG, REVEAL }

    /** The tutor for a calculator answer "E = R" or "E = a/b (d)" to [q], or null when there is nothing to try. */
    fun forCalc(answer: String, hi: Boolean, doubt: Boolean = false): Tutor? {
        val m = Regex("""^(.*?)\s*=\s*([-\d./]+)(?:\s*\(([-\d.]+)\))?\s*$""").find(answer.trim()) ?: return null
        val expr = m.groupValues[1]
        val value = (m.groupValues[3].ifEmpty { null } ?: m.groupValues[2]).let(::number) ?: return null
        val sum = if (doubt) Doubt.parse(expr)?.takeIf { abs(it.value.n.toDouble() / it.value.d - value) < 1e-3 } else null
        return if (sum != null) Tutor((if (hi) "यही सवाल है? " else "Is this the question? ") + sum.shown, value, sum = sum)
            else Tutor(hintFor(expr, hi), value)
    }

    /** The new sum like [s], to do without help. */
    fun checkOf(s: Doubt.Sum, hi: Boolean) = Tutor((if (hi) "अब बिना मदद के: " else "Now without help: ") + s.shown,
        s.value.n.toDouble() / s.value.d, sum = s, check = true)

    /** A number or a fraction the child typed ("3/5", "0.6", "३/५"), or null. */
    fun number(s: String): Double? {
        val t = Agent.normDigits(s).trim().trimEnd('।', '.').replace(" ", "")
        Regex("""^(-?\d+)/(\d+)$""").find(t)?.let { val d = it.groupValues[2].toDouble(); return if (d == 0.0) null else it.groupValues[1].toDouble() / d }
        return t.toDoubleOrNull()
    }

    /** What the child's [reply] means for [t]. */
    fun check(t: Tutor, reply: String): Verdict? {
        val v = number(reply) ?: return null
        return when {
            abs(v - t.value) < 1e-6 -> Verdict.RIGHT
            t.tries + 1 >= 2 -> Verdict.REVEAL
            else -> Verdict.WRONG
        }
    }

    private val FRAC = Regex("""(\d+)\s*/\s*(\d+)""")

    /** A first hint for [expr], by its operation; it never gives the result. */
    fun hintFor(expr: String, hi: Boolean): String {
        fun t(en: String, h: String) = if (hi) h else en
        val fr = FRAC.findAll(expr).map { it.groupValues[2] }.toList()
        return when {
            fr.size >= 2 && ('+' in expr || '-' in expr) && fr.toSet().size == 1 ->
                t("Both fractions have the same denominator (${fr[0]}). Add or take away only the numerators, and keep the denominator.",
                  "दोनों भिन्नों का हर एक ही है (${fr[0]})। सिर्फ़ अंश जोड़ो या घटाओ, हर वही रहेगा।")
            fr.size >= 2 && ('+' in expr || '-' in expr) ->
                t("First make the denominators the same: find the LCM of ${fr.joinToString(" and ")}. Then add or take away the numerators.",
                  "पहले दोनों भिन्नों के हर एक जैसे बनाओ: ${fr.joinToString(" और ")} का LCM निकालो। फिर अंश जोड़ो या घटाओ।")
            '%' in expr -> t("Per cent means out of 100: divide by 100, then multiply.", "प्रतिशत का मतलब है 100 में से: पहले 100 से भाग दो, फिर गुणा करो।")
            '*' in expr || '×' in expr || 'x' in expr -> t("Write it in your copy and multiply step by step, ones place first.",
                "इसे कॉपी में लिखो और एक-एक अंक गुणा करो, पहले इकाई से।")
            '/' in expr || '÷' in expr -> t("How many times does the second number go into the first? Try it in your copy.",
                "दूसरी संख्या पहली में कितनी बार जाती है? कॉपी में करके देखो।")
            '-' in expr -> t("Take away column by column, starting from the ones; borrow if the top digit is smaller.",
                "इकाई से शुरू करके एक-एक कॉलम घटाओ; ऊपर का अंक छोटा हो तो उधार लो।")
            else -> t("Add column by column, starting from the ones, and carry when it is 10 or more.",
                "इकाई से शुरू करके एक-एक कॉलम जोड़ो; 10 या ज़्यादा हो तो हासिल आगे ले जाओ।")
        }
    }
}
