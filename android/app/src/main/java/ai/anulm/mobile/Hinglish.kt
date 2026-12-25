package ai.anulm.mobile

import ai.anulm.sdk.rag.TextNorm
import java.text.Normalizer
import kotlin.math.log10

/**
 * A Hindi question typed in English letters, written in Devanagari with the packs' own words, so the books can be searched for it:
 * "gehu ki jad kaisi hoti hai" -> "गेहूँ की जड़ कैसी होती है". Both sides are cut to the same rough sound (the vowel a and nasals dropped,
 * e = i, o = u, sh = s, w = v); among words that sound alike the closest spelling wins, then the more frequent word. A word the packs do not
 * have stays as typed. No model. The vocabulary is the Hindi text of the packs and their answer bank.
 *
 * PC twin: edtech/packs/rag_eval/hinglish.py in the AnuLM repo; HinglishTest checks that both give the same text.
 */
class Hinglish(hindi: Sequence<String>, english: Sequence<String>) {
    private class Word(val text: String, val spelt: String, val count: Int)
    private val bySound: Map<String, List<Word>>
    private val englishWords: Set<String> = english.flatMap { t -> LATIN.findAll(t).map { it.value.lowercase() } }.filter { it.length >= 4 }.toSet()

    init {
        val n = HashMap<String, Int>()
        for (t in hindi) for (m in DEVA.findAll(t)) { val w = nfc(m.value); n[w] = (n[w] ?: 0) + 1 }
        val out = HashMap<String, ArrayList<Word>>()
        for ((w, k) in n) { val s = spell(w); if (s.isNotEmpty()) out.getOrPut(sound(s)) { ArrayList() } += Word(w, s, k) }
        bySound = out
    }

    fun convert(q: String): String = LATIN.replace(q) { word(it.value) }

    private fun word(w: String): String {
        val low = w.lowercase()
        FIXED[low]?.let { return it }
        // an English word of the packs; SI, HCF, MLA
        if (low in englishWords || (w.length > 1 && w.all { it in 'A'..'Z' })) return w
        val a = latin(w)
        return bySound[sound(a)]?.minWithOrNull(compareBy<Word> { distance(a, it.spelt) - log10(it.count.toDouble()) }.thenByDescending { it.count }.thenBy { it.text })?.text ?: w
    }

    companion object {
        private val MARKERS = ("hai hain ka ki ke ko se mein pe aur kya kyu kyun kyo kyon kaise kaisa kaisi kaun kaunsa kaunsi kaunse kis kise kisne kisko " +
            "kisse kiska kiski kiske kab kahan kaha kitna kitni kitne hota hoti hote hua hui hue tha thi karta karti karte karna karne karo kiya kehte kahte " +
            "sabse batao bataiye samjhao matlab wala wali nahi nahin ye yeh wo woh uska uski iska iski unka apna apni apne liye chahiye").split(' ').toSet()
        private val FIXED = mapOf("gaon" to "गाँव", "kaunsa" to "कौन सा", "kaunsi" to "कौन सी", "kaunse" to "कौन से")
        private val CONS = "कखगघङचछजझञटठडढणतथदधनपफबभमयरलवशषसहळ".toList()
            .zip("k kh g gh n c c j jh n t th d dh n t th d dh n p f b bh m y r l v s s s h l".split(' ')).toMap()
        private val SIGN = mapOf('ा' to "a", 'ि' to "i", 'ी' to "i", 'ु' to "u", 'ू' to "u", 'ृ' to "ri", 'े' to "e", 'ै' to "ai", 'ो' to "o", 'ौ' to "au", 'ॉ' to "o", 'ॅ' to "e")
        private val VOWEL = mapOf('अ' to "a", 'आ' to "a", 'इ' to "i", 'ई' to "i", 'उ' to "u", 'ऊ' to "u", 'ऋ' to "ri", 'ए' to "e", 'ऐ' to "ai", 'ओ' to "o", 'औ' to "au", 'ऑ' to "o")
        private val DEVA = Regex("[\u0900-\u0963\u0971-\u097F]+")
        private val LATIN = Regex("[A-Za-z]+")
        private val ALIKE = listOf("chh" to "c", "ch" to "c", "ph" to "f", "sh" to "s", "w" to "v", "z" to "j", "q" to "k", "x" to "ks", "ee" to "i", "oo" to "u", "aa" to "a")

        /** No Devanagari, and two Hindi question or joining words (one in a line of four words or fewer). */
        fun isHinglish(q: String): Boolean {
            if (DEVA.containsMatchIn(q)) return false
            val ws = LATIN.findAll(q).map { it.value.lowercase() }.toList()
            val n = ws.count { it in MARKERS }
            return n >= 2 || (n == 1 && ws.size <= 4)
        }

        private fun nfc(t: String) = Normalizer.normalize(t, Normalizer.Form.NFC)

        private fun spell(word: String): String {
            // NFC keeps the letters with a dot below (क़ ड़) as letter + dot; the dot is not heard here
            val w = nfc(word).map { if (it in '\u0958'..'\u095F') Normalizer.normalize(it.toString(), Normalizer.Form.NFD)[0] else it }.filter { it != '\u093C' }
            val out = StringBuilder()
            for ((i, c) in w.withIndex()) {
                val k = CONS[c]
                if (k != null) {
                    val next = w.getOrNull(i + 1)
                    out.append(k)
                    if (next != null && next !in SIGN && next != '\u094D') out.append('a')
                } else out.append(SIGN[c] ?: VOWEL[c] ?: if (c == '\u0902' || c == '\u0901') "n" else "")
            }
            return out.toString()
        }

        private fun latin(word: String): String = ALIKE.fold(word.lowercase()) { w, (a, b) -> w.replace(a, b) }

        private val END_NASAL = Regex("(?<=[aeiou])[nm]$")
        private val M_IS_N = Regex("m(?=[bp])")
        private val Y_AFTER_I = Regex("(?<=i)y")
        private val TWICE = Regex("(.)\\1+")

        private fun sound(word: String): String {
            val w = word.replace(END_NASAL, "").replace(M_IS_N, "n")
            return (w.take(1) + w.drop(1).replace("a", "")).replace(Y_AFTER_I, "").replace('e', 'i').replace('o', 'u').replace(TWICE, "$1")
        }

        private fun distance(a: String, b: String): Int {
            val row = IntArray(b.length + 1) { it }
            for (i in 1..a.length) {
                var prev = row[0]; row[0] = i
                for (j in 1..b.length) {
                    val up = row[j]
                    row[j] = minOf(up + 1, row[j - 1] + 1, prev + if (a[i - 1] != b[j - 1]) 1 else 0)
                    prev = up
                }
            }
            return row[b.length]
        }
    }
}

/**
 * One search over all the packs a question is asked of. Before 20 December 2026 each pack was ranked alone and the hits were put together by their
 * rank, so the best passage of the wrong book counted as much as the right one. Here all passages are ranked together: BM25 and, with the question's
 * vector [StudyPack.searchHybrid]'s cosine, fused by reciprocal rank. PC twin: edtech/packs/rag_eval/sweep.py (Pool).
 */
class BookSearch(val packs: List<StudyPack>) {
    class Found(val pack: StudyPack, val hit: StudyPack.Hit, internal val doc: Int = -1)

    private val hinglish by lazy {
        Hinglish(packs.asSequence().flatMap { p -> p.chunks.asSequence().filter { it.lang == "hi" }.map { "${it.text} ${it.topic} ${it.chapter}" } +
            p.bank.asSequence().filter { it.lang == "hi" }.map { "${it.question} ${it.answer}" } },
            packs.asSequence().flatMap { p -> p.chunks.asSequence().filter { it.lang == "en" }.map { it.text } })
    }

    /** The question as it is searched: a Hinglish one in Devanagari, any other as it is. */
    fun asked(q: String): String = if (packs.isNotEmpty() && Hinglish.isHinglish(q)) hinglish.convert(q) else q

    /** [q] (already [asked]) in the books' own words, for the search only: an everyday word put as the word the books use for it
     *  ("चाँद की अपनी रोशनी" → "चंद्रमा की अपनी प्रकाश"), only when the books use theirs more often, so a word they use themselves stays.
     *  The child's own words still go to the model and on the screen. Pawan's choice, 25 Dec 2026. */
    fun bookWay(q: String): String = DEVA_WORD.replace(q) { m ->
        val key = plain(m.value)
        val base = (listOf(key) + ENDS.mapNotNull { (end, put) -> if (key.endsWith(end)) key.dropLast(end.length) + put else null })
            .firstOrNull { it in EVERYDAY }
        val book = base?.let { EVERYDAY[it] }
        if (book != null && (written[book] ?: 0) > (written[base] ?: 0)) book else m.value
    }
    /** How often the books write each Hindi word, as [plain] gives it. */
    private val written: Map<String, Int> by lazy {
        HashMap<String, Int>().also { n -> packs.forEach { p -> p.chunks.forEach { c -> DEVA_WORD.findAll(c.text).forEach { m -> plain(m.value).let { n[it] = (n[it] ?: 0) + 1 } } } } }
    }

    private val all = packs.flatMap { p -> p.chunks.indices.map { p to it } }
    private val docs: List<Map<String, Int>> = all.map { (p, i) ->
        val c = p.chunks[i]
        val m = HashMap<String, Int>()
        for (w in PageText.words(TextNorm.clean(c.text))) m[w] = (m[w] ?: 0) + 1
        for (w in PageText.words(TextNorm.clean(c.keys + " " + c.topic + " " + c.chapter))) m[w] = (m[w] ?: 0) + 2
        m
    }
    /** English stop words in a Hindi passage (StudyPack.latinStops): searched, but kept out of the passage's length, so every other
     *  question ranks the passages as the PC does. */
    private val stops: List<Set<String>> = all.map { (p, i) -> StudyPack.latinStops(p.chunks[i].text) }
    private fun has(i: Int, w: String) = w in docs[i] || w in stops[i]
    private val df = HashMap<String, Int>().also { d -> docs.indices.forEach { i -> (docs[i].keys + stops[i]).forEach { d[it] = (d[it] ?: 0) + 1 } } }
    private val avg = docs.map { it.values.sum() }.average().coerceAtLeast(1.0)

    private fun words(qw: Set<String>, k: Int, minShared: Int): List<Pair<Int, Double>> {
        val n = docs.size.toDouble()
        return docs.mapIndexedNotNull { i, m ->
            if (qw.isEmpty() || qw.count { has(i, it) } < minShared) return@mapIndexedNotNull null
            val len = m.values.sum()
            i to qw.sumOf { w ->
                val tf = m[w] ?: (if (w in stops[i]) 1 else return@sumOf 0.0)
                kotlin.math.ln(1 + (n - df.getValue(w) + 0.5) / (df.getValue(w) + 0.5)) * tf * 2.2 / (tf + 1.2 * (0.25 + 0.75 * len / avg))
            }
        }.sortedByDescending { it.second }.take(k)
    }

    /** The [k] best passages for [q] (already [asked]); [queryVec] is the Embedder's vector of the same text, or null: words only. */
    fun hits(q: String, queryVec: FloatArray?, k: Int = 5): List<Found> {
        val qw = StudyPack.query(q)
        val cos = HashMap<Int, Double>()
        if (queryVec != null) {
            var base = 0
            for (p in packs) {
                val e = p.embedding; val m = p.vectors
                if (e != null && m != null && p.hasVectors() && queryVec.size >= e.dims)
                    for ((i, c) in VecMath.top(m, e.dims, VecMath.truncate(queryVec, e.dims), p.chunks.size)) cos[base + i] = c.toDouble()
                base += p.chunks.size
            }
        }
        val kw = words(qw, if (cos.isEmpty()) k else DEPTH, if (cos.isEmpty()) minOf(2, qw.size) else 1)
        val order = if (cos.isEmpty()) kw else VecMath.rrf(listOf(kw.map { it.first }, cos.entries.sortedWith(compareByDescending<Map.Entry<Int, Double>> { it.value }.thenBy { it.key })
            .take(DEPTH).map { it.key }), 60).take(k)
        return order.map { (i, s) ->
            val (p, c) = all[i]
            Found(p, StudyPack.Hit(p.chunks[c], s, qw.count { has(i, it) }, cos[i] ?: Double.NaN), i)
        }
    }

    private fun idf(w: String): Double { val d = df[w] ?: 0; return kotlin.math.ln(1 + (docs.size - d + 0.5) / (d + 0.5)) }

    /** The passage is about what [q] (already [asked]) asks: the pack's rule (two shared words, half of the question's, or the meaning
     *  search's cosine), or the shared words carry most of the question's weight. A word the books seldom use weighs much, one they use
     *  everywhere little, and one they never use counts against: "हड़प्पा के लोग किस तरह के शहर बनाते थे?" shares हड़प्पा and शहर with
     *  the passage on Harappa, 2 of its 7 words but most of their weight (OPPO, 22 Dec 2026: it went to the model, which said "घोटाला").
     *  A one-word question ("What is an adjective?", "BCE का मतलब क्या होता है?") is about its word when few passages have it. */
    fun accept(f: Found, q: String): Boolean {
        if (f.pack.accept(f.hit, q)) return true
        if (f.doc < 0) return false
        // what is asked about: no asking words ("किस तरह", "बनाते"), no one-letter remains of a word ("थे" -> "थ")
        val qw = StudyPack.query(q).filter { it.length > 1 && !AnswerBank.light(it) }
        if (qw.isEmpty()) return false
        val shared = qw.filter { has(f.doc, it) }
        if (qw.size == 1) return shared.size == 1 && ((df[shared[0]] ?: 0) <= RARE ||
            shared[0] in StudyPack.tokens(f.hit.chunk.keys + " " + f.hit.chunk.topic + " " + f.hit.chunk.chapter))
        return shared.size >= 2 && shared.sumOf(::idf) >= WEIGHT * qw.sumOf(::idf)
    }

    /** The passages to answer [q] (already [asked]) from, best first: those [accept] takes, the pack's own rule's first. When the first is not
     *  [sure], the books are looked at a second time: the first sure one of the rest goes before it (plan for 27 Dec 2026, "look in the book a
     *  second time before saying 'not in the book'"; on the PC's 160 with the meaning search one more right passage, none lost). */
    fun answering(q: String, queryVec: FloatArray?): List<Found> {
        val acc = hits(q, queryVec).filter { accept(it, q) }.sortedBy { if (it.pack.accept(it.hit, q)) 0 else 1 }
        if (acc.isEmpty() || sure(acc[0].hit, q)) return acc
        val i = acc.indexOfFirst { sure(it.hit, q) }
        return if (i < 0) acc else listOf(acc[i]) + acc.filterIndexed { k, _ -> k != i }
    }

    /** Makes the word list and the Hinglish table now (Assistant.warmSearch), so no question waits for them. */
    fun warm() { vocab.size; hinglish }

    /** Every search word of the passages, and the Hindi ones of the answer bank (what the ear's mistakes are checked against). */
    private val vocab: Set<String> by lazy {
        HashSet<String>().also { v -> docs.forEach { v += it.keys }; packs.forEach { p -> p.bank.forEach { r -> PageText.hindiWords(r.question, v); PageText.hindiWords(r.answer, v) } } }
    }

    /** A word the books never use but one letter away from one they do: what an ear writes when it mishears a book word ("चुमबक" for
     *  चुंबक, "स्ट्रेिलिंग" for स्त्रीलिंग). Words are compared as searched (Hindi without vowel signs), three letters or more. */
    fun misheard(w: String): Boolean = w.length >= 3 && w !in vocab && vocab.any { v -> kotlin.math.abs(v.length - w.length) <= 1 && v.length >= 3 && oneApart(v, w) }

    /** The book word [w] was probably misheard for ("चुमबक" → चुंबक), as the books write it: the only book word one letter away;
     *  null when there is none or more than one. */
    fun bookWord(w: String): String? {
        val t = StudyPack.tokens(w).singleOrNull() ?: return null
        if (t.length < 3 || t in vocab) return null
        val near = vocab.filter { v -> kotlin.math.abs(v.length - t.length) <= 1 && v.length >= 3 && oneApart(v, t) }
        return near.singleOrNull()?.let(::spelling)
    }

    /** How the books write search word [v]: the first book word that searches as [v]. Only words with its first letter and about its
     *  length are normalised (all of them took two minutes on the OPPO with every class's packs). */
    private fun spelling(v: String): String? {
        fun find(text: String): String? = SURFACE_WORD.findAll(text).map { it.value }
            .firstOrNull { r -> r.first() == v.first() && r.length in v.length..v.length * 2 + 2 && StudyPack.tokens(r).singleOrNull() == v }
        for (p in packs) {
            p.chunks.forEach { c -> find(c.text)?.let { return it } }
            p.bank.forEach { r -> find(r.question + " " + r.answer)?.let { return it } }
        }
        return null
    }
    private val SURFACE_WORD = Regex("""[\p{L}\p{M}]+""")

    private fun oneApart(a: String, b: String): Boolean {
        if (a.length == b.length) return a.indices.count { a[it] != b[it] } == 1
        val (s, l) = if (a.length < b.length) a to b else b to a
        var i = 0
        while (i < s.length && s[i] == l[i]) i++
        return s.substring(i) == l.substring(i + 1)
    }

    companion object {
        private const val DEPTH = 20
        private val DEVA_WORD = Regex("[\\u0900-\\u097F]+")
        /** Plural and oblique endings, and what the word ends in without them: जानवरों → जानवर, बीमारियाँ → बीमारी, पुराने → पुराना. */
        private val ENDS = listOf("ियों" to "ी", "ियां" to "ी", "ों" to "", "ें" to "", "े" to "ा")
        private fun plain(w: String) = Normalizer.normalize(w, Normalizer.Form.NFC).replace("\u093C", "").replace('ँ', 'ं')
        /** [bookWay]: everyday Hindi (nukta dropped, ँ as ं) and the word the school books use for it. Made from the books' words, not from
         *  questions; a word with two meanings in the books (उत्तर: answer and north) is left out. */
        private val EVERYDAY = ("चांद:चंद्रमा चंदा:चंद्रमा सूरज:सूर्य धरती:पृथ्वी रोशनी:प्रकाश उजाला:प्रकाश तरफ:दिशा बीमारी:रोग साल:वर्ष बरस:वर्ष " +
            "खून:रक्त गरमी:ऊष्मा गर्मी:ऊष्मा ताकत:बल चीज:वस्तु जानवर:जंतु इंसान:मनुष्य आदमी:मनुष्य दिमाग:मस्तिष्क खाना:भोजन पहाड:पर्वत " +
            "जंगल:वन बारिश:वर्षा आसमान:आकाश जमीन:भूमि हवा:वायु पानी:जल दवा:औषधि दवाई:औषधि इलाज:उपचार पेड:वृक्ष फायदा:लाभ नुकसान:हानि " +
            "वजह:कारण सवाल:प्रश्न जरूरी:आवश्यक हिस्सा:भाग तरीका:विधि किस्म:प्रकार इस्तेमाल:उपयोग शुरुआत:आरंभ दुनिया:विश्व बादशाह:सम्राट " +
            "लडाई:युद्ध जंग:युद्ध पुराना:प्राचीन खेती:कृषि शहर:नगर साफ:स्वच्छ सेहत:स्वास्थ्य खुराक:आहार तेजाब:अम्ल पेट्रोल:पेट्रोलियम " +
            "बिजली:विद्युत समुंदर:समुद्र आंख:नेत्र दिल:हृदय बच्चा:शिशु औरत:महिला मर्द:पुरुष जिंदा:जीवित बेजान:निर्जीव कीडा:कीट चिडिया:पक्षी " +
            "परिंदा:पक्षी आवाज:ध्वनि रफ्तार:गति वजन:भार नाप:माप भाप:वाष्प बुखार:ज्वर मुल्क:देश कानून:नियम हक:अधिकार चुनाव:निर्वाचन")
            .split(' ').associate { it.substringBefore(':') to it.substringAfter(':') }
        /** [accept]: the share of the question's word weight the passage must hold, and how few passages make a word rare. */
        internal var WEIGHT = 0.6
        internal var RARE = 3

        /** Whether an accepted passage answers the question, or is only the nearest thing in the books ("how deep is the Pacific Ocean" finds the
         *  passage on oceans, which does not say). Chosen on the dev questions of edtech/packs/rag_eval (cosine 0.50, or the word rule with 0.35):
         *  of 80 covered questions 69 keep their passage as the answer, and 61 of 80 uncovered ones are caught (37 with the accept rule alone).
         *  The cosine alone needs 0.55 here, not the PC's 0.50 (24 Dec 2026, HinglishSearchTest): with [answering]'s second look, the 80
         *  uncovered of all 160 show a passage as the answer 16 times, not 19, and the covered keep 70, not 69; the test and final parts,
         *  not used for the PC's choice, gain most. */
        fun sure(h: StudyPack.Hit, q: String): Boolean {
            val words = h.shared >= 2 && h.shared * 2 >= StudyPack.query(q).size
            return if (h.cosine.isNaN()) words else h.cosine >= 0.55 || (words && h.cosine >= 0.35)
        }
    }
}
