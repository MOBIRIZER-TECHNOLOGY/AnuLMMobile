package ai.anulm.mobile

/**
 * What अनु's own voice (Kokoro, [TtsEngine]) is given to say: the answer cut into sentences, each with its
 * phonemes. Numbers become words first, in the sentence's language (35 → पैंतीस / thirty-five, 3/4 → तीन बटा चार /
 * three by four, 2.5 → दो दशमलव पाँच); Devanagari words go through [HindiG2p]; English words are looked up in
 * Kokoro's own lexicon ([english]), and a word it lacks is spelt letter by letter, so no word is skipped.
 * Pure apart from the lexicon, so VoiceTextTest runs it on the PC.
 */
object VoiceText {
    /** One sentence: its text, its phonemes, and its words with their share of the time (for the word highlight). */
    class Sentence(val text: String, val phonemes: String, val words: List<String>, val weights: List<Int>)

    private val SENTENCE_END = Regex("""(?<=[।.!?])\s+|\n+""")
    // Devanagari words (not ।, ॥ or the digits, which are made words first), English words, and the punctuation
    // Kokoro pauses at
    private val TOKEN = Regex("""[\u0900-\u0963\u0970-\u097F]+|[A-Za-z]+(?:'[A-Za-z]+)?|[,;:!?.।—…]""")

    fun sentences(text: String, lang: String, english: (String) -> String?): List<Sentence> =
        SENTENCE_END.split(numbers(text, lang)).map { it.trim() }.filter { it.isNotEmpty() }.mapNotNull { s ->
            val words = ArrayList<String>(); val weights = ArrayList<Int>()
            val sb = StringBuilder()
            for (m in TOKEN.findAll(s)) {
                val t = m.value
                val ph = when {
                    HindiG2p.isHindi(t[0]) -> HindiG2p.word(t)
                    t[0].isLetter() -> english(t.lowercase()) ?: spell(t, english)
                    t == "।" -> "."
                    else -> t
                }
                if (ph.isEmpty()) continue
                if (t[0].isLetter() || HindiG2p.isHindi(t[0])) {
                    if (sb.isNotEmpty()) sb.append(' ')
                    words.add(t); weights.add(ph.count { it.isLetter() }.coerceAtLeast(1))
                }
                sb.append(ph)
            }
            if (words.isEmpty()) null else Sentence(s, sb.toString(), words, weights)
        }

    /**
     * The first sentence cut in two when it is long (more than [QUICK_WORDS] words): at its first comma between the
     * 3rd and 10th word, else after the 6th word. A slow voice (Kokoro makes a second of speech in about 3 on the
     * OPPO) then starts speaking after the first few words are made, not the whole sentence.
     */
    fun quickStart(parts: List<Sentence>, lang: String, english: (String) -> String?): List<Sentence> {
        val first = parts.firstOrNull() ?: return parts
        if (first.words.size <= QUICK_WORDS) return parts
        val words = WORD.findAll(first.text).toList()
        val comma = (2 until minOf(10, words.size - 2)).firstOrNull { i ->
            first.text.substring(words[i].range.last + 1, words[i + 1].range.first).contains(',') }
        val cut = words[comma ?: 5].range.last + 1
        val head = sentences(first.text.substring(0, cut), lang, english)
        val tail = sentences(first.text.substring(cut).trimStart(',', ' '), lang, english)
        if (head.isEmpty() || tail.isEmpty()) return parts
        return head + tail + parts.drop(1)
    }
    const val QUICK_WORDS = 8
    private val WORD = Regex("""[\u0900-\u0963\u0970-\u097F]+|[A-Za-z]+(?:'[A-Za-z]+)?""")

    /** A word the lexicon lacks, letter by letter ("NCERT" → en si i ar ti). */
    private fun spell(w: String, english: (String) -> String?) =
        w.lowercase().mapNotNull { english(it.toString()) }.joinToString(" ")

    // ---------------------------------------------------------------- numbers to words
    private val FRACTION = Regex("""(\d+)\s*/\s*(\d+)""")
    private val DECIMAL = Regex("""(\d+)\.(\d+)""")
    private val NUMBER = Regex("""\d[\d,]*""")

    fun numbers(text: String, lang: String): String {
        val hi = lang == "hi"
        var t = text.map { if (it in '०'..'९') '0' + (it - '०') else it }.joinToString("").replace("%", if (hi) " प्रतिशत" else " percent").replace("°C", if (hi) " डिग्री सेल्सियस" else " degrees Celsius")
            .replace("°", if (hi) " डिग्री" else " degrees")
        t = FRACTION.replace(t) { m -> "${say(m.groupValues[1], hi)} ${if (hi) "बटा" else "by"} ${say(m.groupValues[2], hi)}" }
        t = DECIMAL.replace(t) { m -> "${say(m.groupValues[1], hi)} ${if (hi) "दशमलव" else "point"} " +
            m.groupValues[2].map { say(it.toString(), hi) }.joinToString(" ") }
        t = NUMBER.replace(t) { m -> say(m.value, hi) }
        return t
    }

    private fun say(digits: String, hi: Boolean): String {
        val n = digits.replace(",", "").toLongOrNull() ?: return digits
        return if (hi) hindi(n) else english(n)
    }

    /** 0 to 99,99,99,999 in Hindi words, the Indian way (लाख, करोड़). */
    fun hindi(n: Long): String {
        if (n < 100) return Answers.HI_0_99[n.toInt()]
        val parts = ArrayList<String>()
        var r = n
        for ((size, name) in listOf(10_000_000L to "करोड़", 100_000L to "लाख", 1000L to "हज़ार", 100L to "सौ")) {
            if (r >= size) { parts.add("${hindi(r / size)} $name"); r %= size }
        }
        if (r > 0) parts.add(Answers.HI_0_99[r.toInt()])
        return parts.joinToString(" ")
    }

    private val EN_SMALL = listOf("zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven",
        "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen")
    private val EN_TENS = listOf("", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")

    fun english(n: Long): String = when {
        n < 20 -> EN_SMALL[n.toInt()]
        n < 100 -> EN_TENS[(n / 10).toInt()] + if (n % 10 > 0) " " + EN_SMALL[(n % 10).toInt()] else ""
        n < 1000 -> EN_SMALL[(n / 100).toInt()] + " hundred" + if (n % 100 > 0) " and " + english(n % 100) else ""
        n < 1_000_000 -> english(n / 1000) + " thousand" + if (n % 1000 > 0) " " + english(n % 1000) else ""
        n < 1_000_000_000 -> english(n / 1_000_000) + " million" + if (n % 1_000_000 > 0) " " + english(n % 1_000_000) else ""
        else -> n.toString().map { EN_SMALL[it - '0'] }.joinToString(" ")
    }
}

/** Kokoro's English lexicon (lexicon-gb-en.txt, UK; "word p h o n e s"), read once; a word → its phonemes. */
class KokoroLexicon(file: java.io.File) {
    private val map: Map<String, String> = HashMap<String, String>(200_000).also { m ->
        file.forEachLine { line ->
            val sp = line.indexOf(' ')
            if (sp > 0) m.putIfAbsent(line.substring(0, sp), line.substring(sp + 1).replace(" ", ""))
        }
    }
    operator fun get(word: String): String? = map[word]
}
