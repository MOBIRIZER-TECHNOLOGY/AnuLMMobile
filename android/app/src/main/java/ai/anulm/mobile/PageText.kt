package ai.anulm.mobile

/**
 * A photographed book page as context for questions (page scan). The words come from the phone's own text
 * recognition (Ocr); here they become readable pieces, and the pieces that best fit a question are found.
 * The page stays on the phone, only for this chat: it is never saved for training and never shown again
 * beyond what the student photographed (book text is not ours to store or show).
 */
object PageText {
    /** OCR lines -> paragraphs -> pieces of about [size] characters, cut at a sentence end (। . ? !). */
    fun pieces(lines: List<String>, size: Int = 420): List<String> {
        val text = lines.map { fixDanda(it.trim()) }.filter { it.isNotEmpty() }
            .joinToString(" ") { it.removeSuffix("-") }
            .replace(Regex("\\s+"), " ").trim()
        if (text.isEmpty()) return emptyList()
        val sentences = Regex("""(?<=[।.!?])\s+""").split(text).filter { it.isNotBlank() }
        val out = ArrayList<String>()
        val cur = StringBuilder()
        for (s in sentences) {
            if (cur.isNotEmpty() && cur.length + s.length > size) { out.add(cur.toString()); cur.clear() }
            if (cur.isNotEmpty()) cur.append(' ')
            cur.append(s)
        }
        if (cur.isNotEmpty()) out.add(cur.toString())
        return out
    }

    private val STOP = setOf("the", "a", "an", "is", "are", "of", "in", "to", "and", "what", "which", "how", "why",
        "does", "do", "on", "for", "it", "this", "that", "by", "with", "be", "was", "were",
        "का", "की", "के", "है", "हैं", "में", "से", "को", "और", "क्या", "कौन", "कैसे", "क्यों", "यह", "वह", "पर", "एक", "होता", "होती", "होते")

    /** The Devanagari search words of [t], as [words] makes them (NFC, no vowel signs, no stop words), into [out]: a plain loop over the
     *  letters, for the books' whole word list (BookSearch.vocab), which [words] made in 12 s on the OPPO and this in a fraction. */
    fun hindiWords(t: String, out: MutableSet<String>) {
        val raw = StringBuilder(); val bare = StringBuilder(); var mixed = false
        fun flush() {
            if (!mixed && raw.length > 1 && raw.toString() !in STOP && bare.isNotEmpty()) out += bare.toString()
            raw.setLength(0); bare.setLength(0); mixed = false
        }
        for (c in t) {
            when {
                c == '\u200C' || c == '\u200D' || c == '\uFEFF' -> {}                 // zero-width: removed, not a break
                c in '\u0958'..'\u095F' -> { val b = NUKTA_BASE[c - '\u0958']; raw.append(b).append('\u093C'); bare.append(b) }
                c in '\u0900'..'\u097F' && c != '\u0964' && c != '\u0965' -> {
                    raw.append(c)
                    if (!(c in '\u093A'..'\u094F' || c in '\u0955'..'\u0957' || c in '\u0900'..'\u0903')) bare.append(c)
                }
                // a letter, digit or mark of another script is part of the word ("21वीं"), which is then not a Hindi word
                Character.isLetterOrDigit(c) || Character.getType(c).let { it == Character.NON_SPACING_MARK.toInt() ||
                    it == Character.COMBINING_SPACING_MARK.toInt() || it == Character.ENCLOSING_MARK.toInt() } -> { raw.append(c); mixed = true }
                else -> flush()
            }
        }
        flush()
    }
    private val NUKTA_BASE = "कखगजडढफय"

    /** Hindi vowel signs and the virama. OCR of a printed page often puts ि after the wrong letter
     *  ("नयिम" for नियम, "वदियुत" for विद्युत), so words are matched on their letters without these. */
    private val SIGNS = Regex("""[\u093A-\u094F\u0955-\u0957\u0900-\u0903]""")

    private val WORD_RX = Regex("""[\p{L}\p{M}\p{N}]+""")   // once: compiled on every call it cost seconds over the banks (OPPO)
    fun words(t: String): Set<String> = WORD_RX.findAll(t.lowercase())
        .map { it.value }.filter { it.length > 1 && it !in STOP }.map { it.replace(SIGNS, "") }.filter { it.isNotEmpty() }.toSet()

    /** "V =। x R": a capital I read as the danda "।" next to "=" or a times sign. */
    fun fixDanda(line: String): String = line
        .replace(Regex("""(?<==)\s*।"""), " I")
        .replace(Regex("""।(?=\s*[x×*=])"""), "I")

    /** The [k] pieces sharing most words with the question (ties: page order); empty when none shares any. */
    fun best(question: String, pieces: List<String>, k: Int = 2): List<String> {
        val q = words(question)
        return pieces.mapIndexed { i, p -> Triple(i, p, words(p).count { it in q }) }
            .filter { it.third > 0 }.sortedWith(compareByDescending<Triple<Int, String, Int>> { it.third }.thenBy { it.first })
            .take(k).sortedBy { it.first }.map { it.second }
    }
}
