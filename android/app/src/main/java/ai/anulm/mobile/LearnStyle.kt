package ai.anulm.mobile

/**
 * How the child likes answers (docs/ADAPTIVE_TUTOR.md §5), chosen in Settings: the whole answer, short and
 * direct, or step by step. Done in the app, not by asking the model (a 400M model does not follow style
 * instructions reliably). Pure, so LearnStyleTest runs it on the PC.
 */
object LearnStyle {
    const val FULL = ""; const val SHORT = "short"; const val STEPS = "steps"
    val ALL = listOf(FULL, SHORT, STEPS)

    /** Sentences of [t]: split after । ? ! or a full stop that ends a word (not inside 3.14 or "e.g."). */
    fun sentences(t: String): List<String> =
        Regex("""(?<=[।?!])\s+|(?<=[a-zA-Z\u0900-\u097F)\]"'][.])\s+""").split(t.trim()).map { it.trim() }.filter { it.isNotEmpty() }

    /** [text] in [style]: SHORT keeps the first two sentences; STEPS numbers the sentences one per line. A text with
     *  a worked sum, a list or one sentence is left as it is. */
    fun apply(text: String, style: String): String {
        if (style == FULL || '\n' in text || "=" in text) return text
        val s = sentences(text)
        if (s.size < 2) return text
        return when (style) {
            SHORT -> s.take(2).joinToString(" ")
            STEPS -> s.mapIndexed { i, x -> "${i + 1}. $x" }.joinToString("\n")
            else -> text
        }
    }
}
