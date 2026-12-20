package ai.anulm.mobile

/**
 * "छूटे हुए सवाल": the questions got wrong in the chapter practice, kept until they are right. Only where a question comes from
 * is kept; its words are made again from the class pack (Practice.fromChapter gives the same set each time). Pure: MissedQuestionsTest.
 */
object MissedQuestions {
    const val ROUND = 8
    private const val KEPT = 60
    private const val KEY = "missed_questions"

    data class Ref(val packId: String, val chapterNo: Int, val lang: String, val q: String) {
        fun line() = listOf(packId, "$chapterNo", lang, q).joinToString("\t")
    }
    private fun flat(q: String) = q.replace(Regex("\\s+"), " ").trim()
    fun ref(packId: String, chapterNo: Int, lang: String, q: Practice.Q) = Ref(packId, chapterNo, lang, flat(q.q))
    private fun read(line: String): Ref? = line.split('\t').takeIf { it.size == 4 }?.let { (p, c, l, q) -> c.toIntOrNull()?.let { Ref(p, it, l, q) } }

    class Store(private val kv: KeyValue) {
        val all: List<Ref> get() = kv.getString(KEY).orEmpty().split('\n').mapNotNull(::read)
        private fun save(refs: List<Ref>) = kv.putString(KEY, refs.takeLast(KEPT).joinToString("\n") { it.line() })
        /** The marks of a set: what is right leaves, what is wrong comes again. [retry]: the right answers were just shown, so nothing leaves. */
        fun mark(marks: Map<Ref, Boolean>, retry: Boolean = false) = save(WeakWords.after(all, if (retry) marks.filterValues { !it } else marks))
        fun forget(gone: Collection<Ref>) = save(all - gone.toSet())
    }

    /** The questions of [refs] as a set, the longest waiting first, with where each one is from; and those no longer in their chapter (a newer pack). */
    class Round(val qs: List<Practice.Q>, val from: Map<Int, Ref>, val gone: List<Ref>)
    fun round(refs: List<Ref>, pack: (String) -> StudyPack?): Round {
        val sets = HashMap<Triple<String, Int, String>, Map<String, Practice.Q>>(); val found = ArrayList<Pair<Ref, Practice.Q>>(); val gone = ArrayList<Ref>()
        for (r in refs) {
            if (found.size == ROUND) break
            val p = pack(r.packId) ?: continue
            val q = sets.getOrPut(Triple(r.packId, r.chapterNo, r.lang)) { Practice.fromChapter(p, r.chapterNo, r.lang).associateBy { flat(it.q) } }[r.q]
            if (q == null) gone += r else found += r to q
        }
        return Round(found.mapIndexed { i, (_, q) -> q.renumber(i + 1) }, found.withIndex().associate { (i, f) -> i + 1 to f.first }, gone)
    }
}
