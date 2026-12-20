package ai.anulm.mobile

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.sqrt

/**
 * मेरी किताबें (Pawan, 19 Dec: "कॉन्टेक्स्ट यूजर को खुद देना होगा, क्योंकि हर का बुक अलग अलग होता है"; docs/review/AI_FIRST_PLAN.md).
 * A source the child brought: pages of a book, a chapter, notes or homework, read on the phone from a PDF, photos or the
 * camera. Its text is the only ground अनु teaches from: chapters are found in it, its key words are its tags, and every
 * utility (summary, quiz, viva, ask) is built from its own sentences, each with its page number. Nothing is made up by
 * the model, and the book stays on this phone (the app's private no-backup folder; never uploaded, never in a pack).
 */
data class BookPage(val no: Int, val text: String)

/** Pages [from]..[to] (page numbers, both included). */
data class BookChapter(val title: String, val from: Int, val to: Int)

/** Found on the phone from the text: the likely subject (null: not sure), the main language, the key words. */
data class BookTags(val subject: String?, val lang: String, val terms: List<String>)

data class Book(val id: String, val title: String, val kind: String, val created: Long, val saved: Boolean,
                val pages: List<BookPage>, val chapters: List<BookChapter>, val tags: BookTags,
                /** Best stars of अनु's lesson on each part (part number from 1 → stars; BookLesson). */
                val stars: Map<Int, Int> = emptyMap()) {
    fun chapterPages(c: BookChapter): List<BookPage> = pages.filter { it.no in c.from..c.to }

    fun toJson(): JSONObject = JSONObject().put("id", id).put("title", title).put("kind", kind).put("created", created).put("saved", saved)
        .put("pages", JSONArray(pages.map { JSONObject().put("no", it.no).put("text", it.text) }))
        .put("chapters", JSONArray(chapters.map { JSONObject().put("title", it.title).put("from", it.from).put("to", it.to) }))
        .put("tags", JSONObject().put("subject", tags.subject ?: JSONObject.NULL).put("lang", tags.lang).put("terms", JSONArray(tags.terms)))
        .put("stars", JSONObject().apply { stars.forEach { (k, v) -> put(k.toString(), v) } })

    companion object {
        const val PDF = "pdf"; const val PHOTOS = "photos"; const val SCAN = "scan"; const val SAMPLE = "sample"

        /** A book from its pages: chapters and tags found here. */
        fun of(id: String, title: String, kind: String, pages: List<BookPage>, created: Long = System.currentTimeMillis(), saved: Boolean = false): Book {
            val all = pages.joinToString("\n") { it.text }
            return Book(id, title, kind, created, saved, pages, BookChapters.split(pages), BookTagger.tag(all))
        }

        fun fromJson(o: JSONObject): Book {
            val ps = o.getJSONArray("pages").let { a -> (0 until a.length()).map { a.getJSONObject(it).let { p -> BookPage(p.getInt("no"), p.getString("text")) } } }
            val cs = o.getJSONArray("chapters").let { a -> (0 until a.length()).map { a.getJSONObject(it).let { c -> BookChapter(c.getString("title"), c.getInt("from"), c.getInt("to")) } } }
            val t = o.getJSONObject("tags")
            val terms = t.getJSONArray("terms").let { a -> (0 until a.length()).map { a.getString(it) } }
            return Book(o.getString("id"), o.getString("title"), o.getString("kind"), o.getLong("created"), o.getBoolean("saved"), ps, cs,
                BookTags(if (t.isNull("subject")) null else t.getString("subject"), t.getString("lang"), terms),
                o.optJSONObject("stars")?.let { s -> s.keys().asSequence().mapNotNull { k -> k.toIntOrNull()?.let { it to s.getInt(k) } }.toMap() }.orEmpty())
        }
    }
}

/** Chapters in a book's pages: a page that starts with "अध्याय 3", "पाठ 2", "Chapter 4", "Lesson 5" or "Unit 1" starts one. */
object BookChapters {
    private val HEAD = Regex("""^\s*(अध्याय|पाठ|इकाई|भाग|chapter|lesson|unit)\s*[-–:.]?\s*([0-9०-९]+|[ivxlc]+)\b\s*[-–:.]?\s*(.*)$""", RegexOption.IGNORE_CASE)
    /** Pages per part when a long source has no chapter headings. */
    const val PART = 5

    /** The heading at the top of [text] ("पाठ 2 · पौधों को जानिए"), or null. A bare "पाठ 2" takes the next line as its name. */
    fun heading(text: String): String? {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }.take(4)
        for ((i, l) in lines.withIndex()) {
            val m = HEAD.find(l) ?: continue
            if (l.length > 70) continue
            val head = "${m.groupValues[1]} ${m.groupValues[2]}".replaceFirstChar { it.uppercase() }
            val name = m.groupValues[3].trim().ifEmpty { lines.getOrNull(i + 1)?.takeIf { it.length in 3..60 && HEAD.find(it) == null }.orEmpty() }
            return if (name.isEmpty()) head else "$head · $name"
        }
        return null
    }

    fun split(pages: List<BookPage>): List<BookChapter> {
        if (pages.isEmpty()) return emptyList()
        val starts = pages.mapNotNull { p -> heading(p.text)?.let { p.no to it } }
        val first = pages.first().no; val last = pages.last().no
        if (starts.isNotEmpty()) {
            val out = ArrayList<BookChapter>()
            // pages before the first heading (a cover, contents) form their own part
            if (starts.first().first > first) out.add(BookChapter("शुरुआत", first, starts.first().first - 1))
            for ((k, s) in starts.withIndex()) out.add(BookChapter(s.second, s.first, starts.getOrNull(k + 1)?.first?.minus(1) ?: last))
            return out
        }
        if (pages.size <= PART + 1) return listOf(BookChapter("पूरा पाठ", first, last))
        return pages.chunked(PART).map { c -> BookChapter("पन्ने ${c.first().no}–${c.last().no}", c.first().no, c.last().no) }
    }
}

/** Tags found on the phone: the subject by its common words, the language by its letters, key words by how often they come. */
object BookTagger {
    private val SUBJECT = mapOf(
        "maths" to listOf("संख्या", "भिन्न", "गुणा", "भाग", "जोड़", "घटा", "समीकरण", "क्षेत्रफल", "परिमाप", "कोण", "त्रिभुज", "दशमलव", "बीजगणित",
            "number", "fraction", "equation", "area", "perimeter", "angle", "triangle", "decimal", "algebra", "multiply", "divide", "sum"),
        "science" to listOf("कोशिका", "पौधे", "पौधों", "जंतु", "भोजन", "ऊर्जा", "बल", "प्रकाश", "विद्युत", "चुंबक", "पदार्थ", "जल", "वायु", "अम्ल",
            "cell", "plant", "plants", "animal", "energy", "force", "light", "electric", "magnet", "matter", "water", "air", "acid", "experiment"),
        "social" to listOf("इतिहास", "राजा", "साम्राज्य", "सरकार", "संविधान", "नदी", "पर्वत", "जलवायु", "मानचित्र", "लोकतंत्र", "व्यापार", "किसान",
            "history", "king", "empire", "government", "constitution", "river", "mountain", "climate", "map", "democracy", "trade", "farmers"),
        "english" to listOf("poem", "story", "grammar", "noun", "verb", "adjective", "tense", "sentence", "paragraph", "letter", "comprehension"),
        "hindi" to listOf("कविता", "कहानी", "व्याकरण", "संज्ञा", "सर्वनाम", "क्रिया", "विशेषण", "मुहावरे", "पत्र", "निबंध", "लेखक", "कवि"),
    )
    private val STOP = setOf("के", "का", "की", "को", "में", "से", "है", "हैं", "और", "पर", "एक", "यह", "वह", "भी", "था", "थी", "थे", "तो", "जो", "कि",
        "हो", "होता", "होती", "होते", "इस", "उस", "लिए", "कर", "करते", "करती", "किया", "गया", "गई", "ने", "तथा", "अपने", "अपनी", "जाता", "जाती",
        "सकते", "रहे", "रही", "वे", "इन", "उन", "कुछ", "सभी", "अधिक", "बहुत", "क्या", "कैसे", "क्यों", "कहते", "नहीं", "हम", "आप",
        "the", "and", "for", "are", "was", "were", "this", "that", "with", "from", "have", "has", "had", "they", "their", "them", "which",
        "what", "when", "where", "into", "also", "been", "will", "would", "can", "could", "there", "these", "those", "its", "our", "your",
        "you", "his", "her", "she", "him", "but", "not", "all", "any", "one", "two", "more", "some", "such", "than", "then", "very", "each",
        "page", "chapter", "lesson", "exercise", "अध्याय", "पाठ", "अभ्यास", "प्रश्न", "उत्तर", "चित्र",
        "दूसरे", "दूसरा", "दूसरी", "यानी", "जैसे", "जैसा", "जैसी", "ऐसा", "ऐसे", "ऐसी", "प्रायः", "होती", "होता", "हमेशा", "सबसे", "होकर", "करके", "इसलिए", "लेकिन", "अगर", "जब", "तब", "वाले", "वाली", "वाला",
        "other", "others", "close", "like", "each", "always", "every", "about", "because", "while", "same", "many", "much", "most", "only",
        "just", "even", "here", "there", "being", "does", "done", "make", "made", "take", "used", "using", "called", "known", "look", "see")
    private val WORD = Regex("""[\p{L}\p{M}]+""")

    fun words(text: String): List<String> = WORD.findAll(text.lowercase()).map { it.value }.toList()

    /** A rough stem, only to tell two forms of one word apart: English plural s/es, Hindi endings े ों ो ा ी. */
    fun stem(w: String): String = when {
        w.length > 4 && (w.endsWith("ses") || w.endsWith("xes") || w.endsWith("ches") || w.endsWith("shes")) -> w.dropLast(2)
        w.length > 3 && w.endsWith("s") -> w.dropLast(1)
        w.length > 3 && (w.endsWith("ों") || w.endsWith("ें") || w.endsWith("ीं")) -> w.dropLast(2)
        w.length > 2 && w.last() in "ेोाीं" -> w.dropLast(1)
        else -> w
    }

    fun lang(text: String): String {
        val dev = text.count { it in 'ऀ'..'ॿ' }; val lat = text.count { it in 'a'..'z' || it in 'A'..'Z' }
        return if (dev >= lat) "hi" else "en"
    }

    fun tag(text: String, nTerms: Int = 8): BookTags {
        val ws = words(text)
        val set = ws.groupingBy { it }.eachCount()
        // "magnets" counts for "magnet": a key word counts every word it begins (keys of 4 letters or more)
        val scores = SUBJECT.mapValues { (_, keys) -> keys.sumOf { k -> if (k.length >= 4) set.entries.sumOf { (w, n) -> if (w.startsWith(k)) n else 0 } else set[k] ?: 0 } }
        val best = scores.maxByOrNull { it.value }
        val second = scores.values.sortedDescending().getOrElse(1) { 0 }
        // a subject only when its words clearly lead: a page about rivers is not science because it says "water" once
        val subject = best?.takeIf { it.value >= 3 && it.value >= 2 * second }?.key
        val terms = set.filter { (w, n) -> n >= 2 && w.length >= 4 && w !in STOP && w.none { it.isDigit() } }
            .entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { ws.indexOf(it.key) })
            .map { it.key }
        // one form of a word: "pole" and "poles", "पौधे" and "पौधों" are one key word (the more frequent, listed first, stays)
        val kept = ArrayList<String>()
        for (t in terms) if (kept.none { k -> stem(k) == stem(t) }) kept.add(t)
        return BookTags(subject, lang(text), kept.take(nTerms))
    }
}

/**
 * The utilities, all built from the source's own sentences (the model is not asked for facts: a small on-device model
 * gets them wrong). Each item keeps the page it came from, so the screen can say "पन्ना 3".
 */
object BookStudy {
    data class Line(val text: String, val page: Int)
    data class Quiz(val question: String, val options: List<String>, val answer: String, val sentence: String, val page: Int)
    data class Viva(val question: String, val expected: String, val page: Int)
    enum class Verdict { GOOD, PART, MISS }
    data class Judged(val verdict: Verdict, val covered: Float, val missing: List<String>)

    private val SPLIT = Regex("""(?<=[।.!?])\s+|\n+""")

    /** Sentences of a page: whole, not too short to mean something, not so long they are a paragraph; no questions. */
    fun sentences(text: String): List<String> = SPLIT.split(PageText.fixDanda(text).replace(Regex("""-\n"""), ""))
        .map { it.replace(Regex("""\s+"""), " ").trim() }
        .filter { it.length in 25..240 && !it.endsWith("?") && BookChapters.heading(it) == null && it.count { c -> c.isLetter() || Character.getType(c).let { t -> t == Character.NON_SPACING_MARK.toInt() || t == Character.COMBINING_SPACING_MARK.toInt() } } > it.length / 2 }

    private fun lines(pages: List<BookPage>) = pages.flatMap { p -> sentences(p.text).map { Line(it, p.no) } }

    /** The [k] sentences that carry the most of the source's frequent words, in page order: a summary in its own words. */
    fun summary(pages: List<BookPage>, k: Int = 5): List<Line> {
        val ls = lines(pages).distinctBy { it.text }
        if (ls.size <= k) return ls
        val freq = ls.flatMap { BookTagger.words(it.text).filter { w -> w.length >= 3 } }.groupingBy { it }.eachCount()
        fun score(l: Line): Double { val ws = BookTagger.words(l.text).filter { it.length >= 3 }; return ws.sumOf { (freq[it] ?: 0) - 1.0 } / sqrt(ws.size.coerceAtLeast(1).toDouble()) }
        return ls.withIndex().sortedByDescending { score(it.value) }.take(k).sortedBy { it.index }.map { it.value }
    }

    /** Fill-in questions: a sentence with one key word blanked, that word and two other key words to choose from. */
    fun quiz(pages: List<BookPage>, terms: List<String>, n: Int = 5): List<Quiz> {
        val ls = lines(pages)
        val out = ArrayList<Quiz>()
        val used = HashSet<String>()
        for ((i, t) in terms.withIndex()) {
            if (out.size >= n) break
            val l = ls.firstOrNull { it.text !in used && Regex("""(?<![\p{L}\p{M}])${Regex.escape(t)}(?![\p{L}\p{M}])""", RegexOption.IGNORE_CASE).findAll(it.text).count() == 1 } ?: continue
            val o = terms.filter { it != t }
            if (o.size < 2) continue
            val others = listOf(o[i % o.size], o[(i + 1) % o.size]).distinct()
            if (others.size < 2) continue
            val q = l.text.replace(Regex("""(?<![\p{L}\p{M}])${Regex.escape(t)}(?![\p{L}\p{M}])""", RegexOption.IGNORE_CASE), "_____")
            // the right answer's place moves from question to question
            val opts = others.toMutableList().apply { add(i % 3, t) }
            out.add(Quiz(q, opts, t, l.text, l.page)); used.add(l.text)
        }
        return out
    }

    private val HI_CALLED = Regex("""(?<![\p{L}\p{M}])को\s+([\p{L}\p{M}][\p{L}\p{M} ]{1,30}?)\s+कहते\s+हैं""")
    private val EN_IS = Regex("""^(?:The |A |An )?([A-Za-z][A-Za-z -]{1,30}?) (?:is|are) (?:a|an|the|called|known as)\b""")
    private val EN_CALLED = Regex("""\bis called (?:a |an |the )?([A-Za-z][A-Za-z -]{1,30}?)[.,]""")

    /** Viva (mock interview) questions: "X किसे कहते हैं?" / "What is X?" from the source's own definitions, then
     *  "X के बारे में बताओ" for key words that have no definition. [expected]: the sentence a good answer covers. */
    fun viva(pages: List<BookPage>, terms: List<String>, n: Int = 5): List<Viva> {
        val ls = lines(pages)
        val out = ArrayList<Viva>()
        for (l in ls) {
            if (out.size >= n) break
            val hi = HI_CALLED.find(l.text)
            val en = if (hi == null) EN_CALLED.find(l.text) ?: EN_IS.find(l.text) else null
            when {
                hi != null -> out.add(Viva("${hi.groupValues[1].trim()} किसे कहते हैं?", l.text, l.page))
                en != null -> out.add(Viva("What is ${en.groupValues[1].trim().lowercase()}?", l.text, l.page))
            }
        }
        for (t in terms) {
            if (out.size >= n) break
            if (out.any { it.question.contains(t, ignoreCase = true) }) continue
            val l = ls.firstOrNull { it.text.contains(t, ignoreCase = true) && out.none { o -> o.expected == it.text } } ?: continue
            out.add(Viva(if (BookTagger.lang(l.text) == "hi") HindiAsk.about(t) + "।" else "Tell me about $t.", l.text, l.page))
        }
        return out.take(n)
    }

    /** A spoken or typed answer against the source sentence: how much of the sentence's words it covers. */
    fun judge(answer: String, expected: String): Judged {
        val want = PageText.words(expected)
        if (want.isEmpty()) return Judged(Verdict.MISS, 0f, emptyList())
        val got = PageText.words(answer)
        val covered = want.count { it in got }.toFloat() / want.size
        val verdict = when { covered >= 0.5f -> Verdict.GOOD; covered >= 0.25f -> Verdict.PART; else -> Verdict.MISS }
        // the missing words, shown as the source writes them, longest (most telling) first
        val missing = BookTagger.words(expected).filter { it.length >= 4 && PageText.words(it).firstOrNull()?.let { w -> w !in got && w in want } == true }
            .distinct().sortedByDescending { it.length }.take(3)
        return Judged(verdict, covered, missing)
    }

    /** The source's sentences that best answer [question], with their pages; empty when the source does not say. */
    fun ask(question: String, pages: List<BookPage>, k: Int = 2): List<Line> {
        val q = PageText.words(question)
        if (q.isEmpty()) return emptyList()
        val pieces = pages.flatMap { p -> PageText.pieces(p.text.lines(), 300).map { Line(it, p.no) } }
        return pieces.mapIndexed { i, l -> Triple(i, l, PageText.words(l.text).count { it in q }) }
            .filter { it.third >= minOf(2, q.size) }
            .sortedWith(compareByDescending<Triple<Int, Line, Int>> { it.third }.thenBy { it.first })
            .take(k).sortedBy { it.first }.map { it.second }
    }
}

/**
 * Books on this phone: one JSON file each in [dir] (the app's no-backup folder: not in cloud backups). A book that was
 * not saved lives only for the session it was added in; [clearUnsaved] removes those when a new session starts.
 */
class BookStore(private val dir: File) {
    init { dir.mkdirs() }
    companion object { fun of(ctx: android.content.Context) = BookStore(File(ctx.noBackupFilesDir, "books")) }
    private fun file(id: String) = File(dir, "${id.filter { it.isLetterOrDigit() || it == '_' || it == '-' }}.json")

    fun save(b: Book) { file(b.id).writeText(b.toJson().toString()) }
    fun load(id: String): Book? = runCatching { Book.fromJson(JSONObject(file(id).readText())) }.getOrNull()
    fun all(): List<Book> = dir.listFiles { f -> f.name.endsWith(".json") }.orEmpty()
        .mapNotNull { runCatching { Book.fromJson(JSONObject(it.readText())) }.getOrNull() }.sortedByDescending { it.created }
    fun delete(id: String) { file(id).delete() }
    fun keep(id: String, title: String? = null) { load(id)?.let { save(it.copy(saved = true, title = title?.trim()?.ifEmpty { null } ?: it.title)) } }
    fun rename(id: String, title: String) { if (title.isNotBlank()) load(id)?.let { save(it.copy(title = title.trim())) } }
    /** Keeps [n] as part [part]'s stars when it beats the best so far. */
    fun stars(id: String, part: Int, n: Int) { load(id)?.let { b -> if (n > (b.stars[part] ?: -1)) save(b.copy(stars = b.stars + (part to n))) } }
    /** Drops every book that was not saved, except [except] (the one in use). */
    fun clearUnsaved(except: String? = null) { all().filter { !it.saved && it.id != except }.forEach { delete(it.id) } }
}
