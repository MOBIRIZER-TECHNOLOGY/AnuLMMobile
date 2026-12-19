package ai.anulm.mobile

/**
 * "पढ़ने की रफ़्तार" (research point 7): the child reads a Hindi passage aloud for up to a minute and the app
 * counts the words read right per minute (WCPM, oral reading fluency), the measure NIPUN Bharat sets targets in:
 * Class 2 at least 45, Class 3 at least 60 (docs/READING_METER.md). The passages are the team's own, one level per
 * class 1..4 (assets/read_meter_hi_v1.json). What the Hindi ear heard is lined up with the passage by
 * [ReadAloud.check]; the score counts only up to the word the child reached ([ReadAloud.reached]), so stopping
 * early is not a mistake. Results are kept on the phone (the "kid" preferences) for the child and the parents' section. Pure apart
 * from loading the passages, so ReadingMeterTest runs it on the PC.
 */
object ReadingMeter {
    data class Passage(val id: String, val level: Int, val title: String, val text: String)

    fun parse(json: String): List<Passage> {
        val a = org.json.JSONObject(json).getJSONArray("items")
        return (0 until a.length()).map { a.getJSONObject(it) }.map { Passage(it.getString("id"), it.getInt("level"), it.getString("title"), it.getString("text")) }
    }
    fun load(ctx: android.content.Context): List<Passage> =
        runCatching { parse(ctx.assets.open("read_meter_hi_v1.json").bufferedReader().readText()) }.getOrDefault(emptyList())

    const val LEVELS = 4
    /** The passage level for a class: its own up to Class 4, then the hardest. */
    fun levelFor(classNo: Int) = classNo.coerceIn(1, LEVELS)

    /** NIPUN Bharat's words-correct-per-minute target for a class: 45 in Class 2, 60 from Class 3 (the last
     *  foundational class; later classes keep it as the floor); none in Class 1, where the target is words, not speed. */
    fun target(classNo: Int): Int? = when { classNo <= 1 -> null; classNo == 2 -> 45; else -> 60 }

    /** The next passage of [level] after [lastId], round the list. */
    fun next(all: List<Passage>, level: Int, lastId: String?): Passage? {
        val mine = all.filter { it.level == level }.ifEmpty { return all.firstOrNull() }
        val i = mine.indexOfFirst { it.id == lastId }
        return mine[(i + 1) % mine.size]
    }

    enum class Band { START, GROWING, MET }

    /** [words] are lined up as matched (folded: no nukta, no punctuation); [shown] are the same words as the
     *  passage prints them, with their punctuation, for the screen. */
    class Score(val wcpm: Int, val accuracy: Int, val right: Int, val reached: Int, val seconds: Double,
                val words: List<ReadAloud.Word>, val shown: List<String>, val target: Int?, val band: Band)

    /** The passage's words as printed, punctuation kept: the same split as [ReadAloud.words], one for one. */
    fun printed(passage: String): List<String> = passage.split(Regex("""\s+""")).filter { ReadAloud.words(it).isNotEmpty() }

    /** The score for [heard] against [passage], read in [seconds] (first sound to last), for a child in [classNo].
     *  Null when too little was read to score (under 3 s or no word right). */
    fun score(passage: String, heard: String, seconds: Double, classNo: Int): Score? {
        if (seconds < 3.0) return null
        val reached = ReadAloud.reached(passage, heard)
        if (reached == 0) return null
        val r = ReadAloud.check(ReadAloud.words(passage).take(reached).joinToString(" "), heard, seconds)
        val right = r.words.count { it.mark == ReadAloud.Mark.RIGHT }
        if (right == 0) return null
        val wcpm = (60.0 * right / seconds).toInt()
        val accuracy = 100 * right / reached
        val t = target(classNo)
        val band = when {
            t == null -> if (accuracy >= 90) Band.MET else if (accuracy >= 60) Band.GROWING else Band.START
            wcpm >= t -> Band.MET
            wcpm * 2 >= t -> Band.GROWING
            else -> Band.START
        }
        val shown = printed(passage).take(reached).takeIf { it.size == r.words.size } ?: r.words.map { it.text }
        return Score(wcpm, accuracy, right, reached, seconds, r.words, shown, t, band)
    }

    /** One saved result. */
    data class Entry(val day: Long, val level: Int, val wcpm: Int, val accuracy: Int) {
        fun encode() = "$day|$level|$wcpm|$accuracy"
        companion object {
            fun decode(t: String): Entry? = t.split('|').takeIf { it.size == 4 }?.let { p ->
                Entry(p[0].toLongOrNull() ?: return null, p[1].toIntOrNull() ?: return null, p[2].toIntOrNull() ?: return null, p[3].toIntOrNull() ?: return null)
            }
        }
    }

    /** The results on the phone, oldest first, the last [KEEP]; the parents' section can clear them. */
    class Log(private val kv: KeyValue) {
        fun all(): List<Entry> = kv.getString(KEY).orEmpty().split('\n').mapNotNull { Entry.decode(it) }
        fun add(e: Entry) = kv.putString(KEY, (all() + e).takeLast(KEEP).joinToString("\n") { it.encode() })
        fun clear() = kv.putString(KEY, null)
        fun last(): Entry? = all().lastOrNull()
        private companion object { const val KEY = "reading_log"; const val KEEP = 30 }
    }
}
