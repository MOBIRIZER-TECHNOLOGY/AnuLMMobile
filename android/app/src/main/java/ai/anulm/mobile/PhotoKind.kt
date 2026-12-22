package ai.anulm.mobile

/**
 * What a photo from the first screen's camera is, guessed from its read lines, for the child to confirm with one
 * tap (the design doc: no mode to pick before the photo). A book page is kept to ask from (and can go to मेरी
 * किताबें); a printed question gets a hint first (HintFirst, for a sum); written work is matched by its last answer.
 */
enum class PhotoKind(val key: String, private val en: String, private val hi: String) {
    PAGE("photo:page", "A page of my book", "मेरी किताब का पन्ना"),
    QUESTION("photo:question", "A question", "एक सवाल"),
    WORK("photo:work", "My written answer: match it", "मेरा लिखा जवाब: जवाब मिलाओ");

    fun label(lang: String) = if (lang == "hi") hi else en

    companion object {
        const val KEY = "photo:"
        const val BOOKS = "photo:books"
        /** After a page is kept: open मेरी किताबें. */
        const val OPEN = "photo:open"
        fun of(key: String): PhotoKind? = entries.firstOrNull { it.key == key }

        private val ASKS = Regex("""\?|ज्ञात\s*कीजिए|ज्ञात\s*करो|हल\s*कीजिए|हल\s*करो|कितन[ाेी]|क्या\s|\b(find|solve|calculate|how many|how much|what is|why|explain)\b""", RegexOption.IGNORE_CASE)
        private val SUM_LINE = Regex("""^[\d\s+\-−×x*/÷=.,()]+$""")

        /** Mostly lines of sums: written work; a few lines that ask something: a question; else a page. */
        fun guess(lines: List<String>): PhotoKind {
            val ls = lines.map { it.trim() }.filter { it.isNotEmpty() }
            if (ls.isEmpty()) return PAGE
            if (ls.count { SUM_LINE.matches(it) && it.any(Char::isDigit) } * 2 >= ls.size) return WORK
            if (ls.size <= 5 && ASKS.containsMatchIn(ls.joinToString(" "))) return QUESTION
            return PAGE
        }

        /** The guess first, then the others in their usual order. */
        fun order(first: PhotoKind): List<PhotoKind> = listOf(first) + entries.filter { it != first }
    }
}
