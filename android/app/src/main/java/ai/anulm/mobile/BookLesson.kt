package ai.anulm.mobile

/**
 * "किताब दो, अनु पढ़ाए + quiz" (Phase 2): a part of the child's own book as a lesson, on the same screen as a pack's
 * lesson (LearnScreen: one or two sentences at a time, a question on each, the hint ladder, stars, अनु). Every bit and
 * every answer is the book's own text, with its page number; nothing is made up. Pure, so BookLessonTest runs it on the PC.
 *
 * A book lesson's "pack id" is [BOOK] + the book's id and its "chapter number" is the part's index + 1, so the lesson
 * screen and its route need nothing new. It is kept out of the pack progress, the skill map and the review plan, which
 * are about the class's own subjects; the book keeps its own best stars per part (Book.stars).
 */
object BookLesson {
    const val BOOK = "book:"
    private const val MAX = 6

    fun packId(bookId: String) = BOOK + bookId
    /** The book's id for a book lesson's pack id, else null. */
    fun bookId(packId: String): String? = packId.takeIf { it.startsWith(BOOK) }?.removePrefix(BOOK)

    /** Steps for part [part] (0-based) of [b]: up to [MAX], made from its pages' sentences. Choice questions where
     *  the part has at least two other key words to offer as wrong choices (Hindi typing is hard at 8), else a blank. */
    fun steps(b: Book, part: Int): List<Learn.Step> {
        val c = b.chapters.getOrNull(part) ?: return emptyList()
        val pages = b.chapterPages(c)
        val all = pages.joinToString("\n") { it.text }
        val lang = BookTagger.lang(all)
        val terms = BookTagger.tag(all, 16).terms.ifEmpty { b.tags.terms }
        // a page as a chunk: its clean sentences, the part's key words; the chunk id carries the page number
        val chunks = pages.mapNotNull { p ->
            val text = BookStudy.sentences(p.text).joinToString(" ").ifBlank { return@mapNotNull null }
            StudyPack.Chunk("p${p.no}", c.title, "", lang, text, terms.joinToString(" "), "page ${p.no}", part + 1)
        }
        val made = Learn.fromChunks(chunks, chunks, MAX)
        val hi = lang == "hi"
        return made.mapIndexed { i, s ->
            val page = s.chunk.removePrefix("p").toIntOrNull() ?: 0
            val asked = s.answer.lowercase()
            val opts = s.options.ifEmpty {
                val others = terms.filter { t -> t != asked && !Regex("""(?<![\p{L}\p{M}])${Regex.escape(t)}(?![\p{L}\p{M}])""", RegexOption.IGNORE_CASE).containsMatchIn(s.bit) }
                if (others.size < 2) emptyList()
                else (others.shuffled(java.util.Random(b.id.hashCode().toLong() * 31 + i)).take(2) + s.answer)
                    .shuffled(java.util.Random(i.toLong() + s.id.hashCode()))
            }
            Learn.Step("book_${b.id}_${part + 1}_${i + 1}", part + 1, c.title, lang, i + 1, s.chunk, s.bit,
                if (opts.isNotEmpty()) "mcq" else "blank", s.q, opts, s.answer, s.accept,
                if (hi) "पन्ना $page फिर से पढ़ो: जवाब उसी में है।" else "Read page $page again: the answer is in it.",
                if (hi) "पन्ना $page पर लिखा है: ${s.bit}" else "Page $page says: ${s.bit}", made = true)
        }
    }
}
