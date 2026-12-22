package ai.anulm.mobile

import org.json.JSONObject

/**
 * English ↔ Hindi asks ("apple को हिंदी में क्या कहते हैं?", "how do I say मुझे भूख लगी है in English?", "brave का मतलब क्या है?").
 * Answered from the app's own lists (words_en_v1: words with an example; speak_en_v1: everyday sentences), and a book passage only
 * when it has the asked words themselves: before this, "apple को हिंदी में" got the passage on articles and "सेब को अंग्रेज़ी में"
 * one on the word "goal" (22 Dec 2026).
 */
object Translate {
    /** [term] to be said in Hindi ([toHindi]) or in English. */
    data class Ask(val term: String, val toHindi: Boolean)
    /** One English–Hindi pair, with an example each way when the list has one. */
    data class Entry(val en: String, val hi: String, val exEn: String = "", val exHi: String = "")

    private const val LANG = """(हिंदी|हिन्दी|अंग्रेज़ी|अंग्रेजी|इंग्लिश|english|hindi)"""
    private fun rx(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    // term first, then the language: "X को English में क्या कहते हैं", "X का हिंदी क्या है", "X की English बताओ"
    private val HI_FORMS = listOf(
        rx("""^(.+?)\s+(?:को|के लिए)\s+$LANG\s+(?:में|मे)\s+(?:क्या|कैसे)(?:\s.*)?$"""),
        rx("""^(.+?)\s+(?:का|की|के)\s+$LANG(?:\s+(?:शब्द|word|मतलब|अर्थ))?\s+(?:क्या|बताओ|बताइए|बोलो)(?:\s.*)?$"""))
    // "X का मतलब क्या है": an English word's meaning is asked in Hindi
    private val MEANING = rx("""^(.+?)\s+(?:का|की|के)\s+(?:मतलब|अर्थ|meaning)\s+(?:क्या|बताओ|बताइए)(?:\s.*)?$""")
    // language first or last, in English
    private val EN_FORMS = listOf(
        rx("""^(?:what\s+is|what's|tell\s+me)\s+(?:the\s+)?$LANG\s+(?:word\s+)?(?:for|of)\s+(.+?)$""") to true,
        rx("""^(?:what\s+is|what's)\s+(.+?)\s+(?:in|called\s+in)\s+$LANG$""") to false,
        rx("""^how\s+(?:do|can|should|would)\s+(?:i|you|we)\s+say\s+(.+?)\s+in\s+$LANG$""") to false,
        rx("""^what\s+does\s+(.+?)\s+mean(?:\s+in\s+$LANG)?$""") to false,
        rx("""^translate\s+(.+?)\s+(?:in|into|to)\s+$LANG$""") to false)
    private val QUOTES = Regex("""^[\s'"‘’“”]+|[\s'"‘’“”]+$""")
    private val DEVA = Regex("""[ऀ-ॿ]""")

    private fun toHindi(lang: String) = lang.lowercase().let { it.startsWith("h") || it.startsWith("ह") }

    /** The translation asked for, or null when [q] is not one. */
    fun ask(q: String): Ask? {
        val s = q.trim().trimEnd('?', '？', '।', '.', '!').trim()
        fun made(term: String, to: Boolean?) = term.replace(QUOTES, "").trim().takeIf { it.isNotEmpty() && it.split(Regex("""\s+""")).size <= 12 }
            ?.let { t -> Ask(t, to ?: !DEVA.containsMatchIn(t)) }
        HI_FORMS.firstNotNullOfOrNull { it.matchEntire(s) }?.let { m -> return made(m.groupValues[1], toHindi(m.groupValues[2])) }
        // a Hindi word's meaning is a Hindi word question, not a translation: only an English word here
        MEANING.matchEntire(s)?.let { m -> return made(m.groupValues[1], null)?.takeIf { it.toHindi } }
        for ((r, langFirst) in EN_FORMS) {
            val m = r.matchEntire(s) ?: continue
            val (term, lang) = if (langFirst) m.groupValues[2] to m.groupValues[1] else m.groupValues[1] to m.groupValues.getOrElse(2) { "" }
            return made(term, lang.takeIf { it.isNotEmpty() }?.let(::toHindi))
        }
        return null
    }

    private fun norm(t: String) = t.lowercase().replace(Regex("""[^\p{L}\p{M}\p{N}\s]"""), " ").replace(Regex("""\s+"""), " ").trim()
    // "कल (आने वाला)": the word without its note
    private fun plain(hi: String) = norm(hi.substringBefore('('))

    /** The list's entry for [a]: the term as one side of a pair, whole. */
    fun lookUp(a: Ask, entries: List<Entry>): Entry? {
        val t = norm(a.term)
        entries.firstOrNull { e -> if (a.toHindi) norm(e.en) == t else plain(e.hi) == t || norm(e.hi) == t }?.let { return it }
        // a word of the book in another form ("animals", "dropped", "growing"): the list has the plain word, shown as it is
        if (!a.toHindi || ' ' in t) return null
        val forms = bareForms(t)
        return forms.firstNotNullOfOrNull { f -> entries.firstOrNull { norm(it.en) == f } }
    }

    /** The plain words an English word may come from by its ending, most likely first; [w] itself is not among them. */
    internal fun bareForms(w: String): List<String> {
        val out = ArrayList<String>()
        fun ends(x: String) = w.length > x.length + 2 && w.endsWith(x)
        if (ends("ies")) out += w.dropLast(3) + "y"
        if (ends("ing")) { val b = w.dropLast(3); out += b; out += b + "e"; if (b.length > 2 && b.last() == b[b.length - 2]) out += b.dropLast(1) }
        if (ends("ed")) { val b = w.dropLast(2); out += b; out += w.dropLast(1); if (b.length > 2 && b.last() == b[b.length - 2]) out += b.dropLast(1); if (b.endsWith("i")) out += b.dropLast(1) + "y" }
        if (ends("es")) out += w.dropLast(2)
        if (ends("s") && !w.endsWith("ss")) out += w.dropLast(1)
        return out.distinct()
    }

    /** Does a book passage gloss the asked words, the other language beside them in brackets ("आम के पेड़ (mango tree)", "बहादुर
     *  (brave)")? Only then may it answer: "an apple" in the passage on articles says nothing of what apple is in Hindi (OPPO). */
    fun has(text: String, a: Ask): Boolean {
        val t = norm(a.term).takeIf { it.isNotEmpty() } ?: return false
        return Regex("""\(([^()]{1,60})\)""").findAll(text).any { m ->
            val inside = norm(m.groupValues[1])
            val before = norm(text.substring(maxOf(0, m.range.first - 60), m.range.first))
            fun hindi(x: String) = DEVA.containsMatchIn(x)
            val lastWord = before.substringAfterLast(' ')
            (" $inside ".contains(" $t ") && lastWord.isNotEmpty() && hindi(lastWord) != hindi(t)) ||
                (" $before".endsWith(" $t") && inside.isNotEmpty() && hindi(inside) != hindi(t))
        }
    }

    fun reply(a: Ask, e: Entry, hi: Boolean): String {
        val (from, to) = if (a.toHindi) e.en to e.hi else e.hi to e.en
        val ex = listOf(e.exEn, e.exHi).filter { it.isNotBlank() }.joinToString("\n")
        return (if (hi) "“$from” को ${if (a.toHindi) "हिंदी" else "English"} में “$to” कहते हैं।"
            else "“$from” in ${if (a.toHindi) "Hindi" else "English"} is “$to”.") + if (ex.isEmpty()) "" else "\n\n" + (if (hi) "उदाहरण:\n" else "Example:\n") + ex
    }

    /** Not in the lists, and book only: said plainly, with no guess. */
    fun notInList(a: Ask, hi: Boolean): String =
        if (hi) "“${a.term}” मेरी शब्द-सूची में नहीं है, इसलिए अंदाज़ा नहीं लगाऊँगी। English में “शब्द” वाले हिस्से में रोज़ के शब्द सीख सकते हो।"
        else "“${a.term}” is not in my word list, so I won't guess. The Words part of English has everyday words to learn."

    /** The pairs of words_en_v1.json (with examples), speak_en_v1.json (each English form of a sentence counts) and
     *  glossary_en_hi_v1.tsv ("colour/color<TAB>रंग": every form counts; the answer shows them all). */
    fun entries(wordsJson: String?, speakJson: String?, glossaryTsv: String? = null): List<Entry> {
        val out = ArrayList<Entry>()
        wordsJson?.let { j -> Words.parse(j).forEach { u -> u.words.forEach { w -> out += Entry(w.en, w.hi, w.exEn, w.exHi) } } }
        speakJson?.let { j ->
            val items = JSONObject(j).getJSONArray("items")
            for (i in 0 until items.length()) {
                val it = items.getJSONObject(i)
                val en = it.getJSONArray("en")
                for (k in 0 until en.length()) out += Entry(en.getString(k), it.getString("hi"))
            }
        }
        glossaryTsv?.lineSequence()?.filter { it.isNotBlank() && !it.startsWith("#") }?.forEach { line ->
            val (en, hi) = line.split('\t').takeIf { it.size == 2 }?.map { side -> side.split('/').map { it.trim() }.filter { it.isNotEmpty() } } ?: return@forEach
            en.forEach { e -> out += Entry(e, hi.joinToString(" / ")) }      // asked in English: every Hindi word
            hi.forEach { h -> out += Entry(en.joinToString(" / "), h) }      // asked in Hindi: every English form
        }
        return out
    }
}
