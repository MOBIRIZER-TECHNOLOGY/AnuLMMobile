package ai.anulm.mobile

import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom

/** What the child finished each day, for the grown-ups' daily report: kept on this phone only, the last [KEEP_DAYS] days.
 *  Scores and names of lessons, nothing the child said or wrote. */
class DayLog(private val kv: KeyValue) {
    enum class Kind { LESSON, PRACTICE, BASICS, WORDS, TALK, READING, GAME, LETTERS }
    /** [right] of [of]; for READING [right] is words a minute and [of] is 0. */
    data class Entry(val day: Long, val kind: Kind, val key: String, val hi: String, val en: String, val right: Int, val of: Int)

    fun all(): List<Entry> = try {
        JSONArray(kv.getString(KEY) ?: "[]").let { a -> (0 until a.length()).mapNotNull { i -> a.getJSONObject(i).let { o ->
            val k = Kind.entries.firstOrNull { it.name == o.getString("kind") } ?: return@mapNotNull null
            Entry(o.getLong("day"), k, o.getString("key"), o.getString("hi"), o.getString("en"), o.getInt("right"), o.getInt("of")) } } }
    } catch (_: org.json.JSONException) { emptyList() }

    /** Adds [e]; the same lesson or practice again on the same day replaces the earlier line. */
    @Synchronized fun add(e: Entry) {
        val rest = all().filter { it.day > e.day - KEEP_DAYS && !(it.day == e.day && it.kind == e.kind && it.key == e.key) }
        kv.putString(KEY, JSONArray().apply { (rest + e).forEach { put(JSONObject().put("day", it.day).put("kind", it.kind.name).put("key", it.key)
            .put("hi", it.hi).put("en", it.en).put("right", it.right).put("of", it.of)) } }.toString())
    }
    fun add(kind: Kind, key: String, hi: String, en: String, right: Int, of: Int) =
        add(Entry(java.time.LocalDate.now().toEpochDay(), kind, key, hi, en, right, of))
    fun clear() = kv.putString(KEY, null)

    companion object { private const val KEY = "day_log"; const val KEEP_DAYS = 14 }
}

/** The short daily report a grown-up reads or hears: from [DayLog] and the study minutes, by rule, no model. */
object DayReport {
    private const val SHOWN = 3

    /** [yesterday]: the report is for the day before. [streak]: days in a row with study, up to that day. [goal]: minutes, 0 if none. */
    fun text(name: String, entries: List<DayLog.Entry>, minutes: Int, goal: Int, streak: Int, yesterday: Boolean, hi: Boolean): String {
        val who = name.trim().ifBlank { if (hi) "बच्चे" else "your child" }
        val day = if (hi) (if (yesterday) "कल" else "आज") else if (yesterday) "yesterday" else "today"
        val out = ArrayList<String>()
        out += if (hi) "नमस्ते! यह $who की $day की रिपोर्ट है।" else "Hello! Here is the report for $who, $day."
        if (entries.isEmpty() && minutes == 0) {
            out += if (hi) (if (yesterday) "कल पढ़ाई नहीं हुई।" else "आज अभी पढ़ाई नहीं हुई। पाँच मिनट साथ बैठकर शुरू करवाइए।")
                else if (yesterday) "There was no study yesterday." else "No study yet today. Sit together for five minutes to get started."
            return out.joinToString(" ")
        }
        if (minutes > 0) out += if (hi) "$minutes मिनट पढ़ाई हुई" + (if (goal in 1..minutes) ", रोज़ का लक्ष्य पूरा।" else "।")
            else "$minutes ${if (minutes == 1) "minute" else "minutes"} of study" + if (goal in 1..minutes) ", the daily goal is met." else "."
        if (streak >= 2) out += if (hi) "लगातार $streak दिन से पढ़ाई हो रही है।" else "That makes $streak days in a row."
        // lessons and practice before games: three games after a lesson must not hide it
        val (games, study) = entries.partition { it.kind == DayLog.Kind.GAME }
        (study.takeLast(SHOWN) + games.takeLast((SHOWN - study.size).coerceAtLeast(0))).forEach { out += line(it, hi) }
        (entries.size - SHOWN).takeIf { it > 0 }?.let { out += if (hi) "इसके अलावा $it काम और।" else "And $it more." }
        val (best, weak) = bestAndWeak(entries)
        if (best != null) out += if (hi) "शाबाशी दीजिए: ${best.hi} बहुत अच्छा रहा।" else "Say well done: ${best.en} went very well."
        if (weak != null) out += if (hi) "इसे साथ बैठकर एक बार दोहराइए: ${weak.hi}।" else "Go over this once together: ${weak.en}."
        return out.joinToString(" ")
    }

    private fun share(e: DayLog.Entry) = e.right.toDouble() / e.of
    /** The work that went best (8 of 10 or more) and the one to go over (under 6 of 10). */
    private fun bestAndWeak(entries: List<DayLog.Entry>): Pair<DayLog.Entry?, DayLog.Entry?> = entries.filter { it.of >= 3 }.let { s ->
        s.filter { it.right * 10 >= it.of * 8 }.maxByOrNull(::share) to s.filter { it.right * 10 < it.of * 6 }.minByOrNull(::share) }

    /** The last seven days: [days] with the minutes of each (Goals.lastDays). A thing done again later counts as it went the last time. */
    fun week(name: String, entries: List<DayLog.Entry>, days: List<Pair<Long, Int>>, hi: Boolean): String {
        val first = days.first().first
        val work = entries.filter { it.day >= first }
        val studied = days.count { (d, m) -> m > 0 || work.any { it.day == d } }; val minutes = days.sumOf { it.second }
        val who = name.trim().ifBlank { if (hi) "बच्चे" else "your child" }
        if (studied == 0) return if (hi) "पिछले 7 दिन में $who की पढ़ाई नहीं हुई। रोज़ दस मिनट से शुरू करवाइए।" else "No study by $who in the last 7 days. Start with ten minutes a day."
        val out = arrayListOf(if (hi) "पिछले 7 दिन में $who की पढ़ाई $studied दिन हुई, कुल $minutes मिनट।" else "In the last 7 days there was study by $who on $studied ${if (studied == 1) "day" else "days"}, $minutes minutes in all.")
        val last = work.sortedBy { it.day }.associateBy { it.kind to it.key }.values.toList()
        if (last.isNotEmpty()) out += if (hi) "${last.size} अलग-अलग काम पूरे हुए।" else "${last.size} different ${if (last.size == 1) "thing was" else "things were"} finished."
        val (best, weak) = bestAndWeak(last)
        if (best != null) out += if (hi) "सबसे अच्छा रहा: ${best.hi}।" else "What went best: ${best.en}."
        if (weak != null) out += if (hi) "इस पर थोड़ा और अभ्यास चाहिए: ${weak.hi}।" else "Needs a little more practice: ${weak.en}."
        else if (studied < 4) out += if (hi) "रोज़ थोड़ा-थोड़ा पढ़ना ज़्यादा याद रहता है।" else "A little every day is remembered best."
        return out.joinToString(" ")
    }

    private fun line(e: DayLog.Entry, hi: Boolean): String {
        val score = if (e.of > 0) (if (hi) ", ${e.of} में से ${e.right} सही" else ", ${e.right} of ${e.of} right") else ""
        return when (e.kind) {
            DayLog.Kind.LESSON -> if (hi) "पाठ: ${e.hi}$score।" else "Lesson: ${e.en}$score."
            DayLog.Kind.PRACTICE -> if (hi) "अभ्यास: ${e.hi}$score।" else "Practice: ${e.en}$score."
            DayLog.Kind.BASICS -> if (hi) "गणित की बुनियाद: ${e.hi}$score।" else "Maths basics: ${e.en}$score."
            DayLog.Kind.WORDS -> if (hi) "अंग्रेज़ी शब्द: ${e.hi}।" else "English words: ${e.en}."
            DayLog.Kind.TALK -> if (hi) "अंग्रेज़ी बातचीत: ${e.hi}$score।" else "English conversation: ${e.en}$score."
            DayLog.Kind.LETTERS -> if (hi) "पढ़ना सीखा: ${e.hi}$score।" else "Learning to read: ${e.en}$score."
            DayLog.Kind.GAME -> if (hi) "खेल: ${e.hi}$score।" else "Game: ${e.en}$score."
            DayLog.Kind.READING -> if (hi) "हिंदी पढ़ने की रफ़्तार: एक मिनट में ${e.right} शब्द।" else "Hindi reading speed: ${e.right} words a minute."
        }
    }

    /** Days in a row with study that end on [day]. */
    fun streak(days: Set<java.time.LocalDate>, day: java.time.LocalDate): Int = generateSequence(day) { it.minusDays(1) }.takeWhile { it in days }.count()
}

/** A grown-up's own 4-digit PIN for the grown-ups' page. Kept salted and hashed; after [TRIES] wrong ones a minute's wait. */
class ParentPin(private val kv: KeyValue, private val now: () -> Long = System::currentTimeMillis) {
    val isSet: Boolean get() = kv.getString(KEY) != null
    /** Seconds still to wait after too many wrong tries, else 0. */
    val wait: Int get() = ((kv.getString(UNTIL)?.toLongOrNull() ?: 0L) - now()).let { if (it <= 0) 0 else ((it + 999) / 1000).toInt().coerceAtMost(WAIT_SECS) }

    fun set(pin: String): Boolean {
        if (!valid(pin)) return false
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }.hex()
        kv.putString(KEY, "$salt:${hash(salt, pin)}"); forgive()
        return true
    }
    fun ok(pin: String): Boolean {
        val (salt, h) = kv.getString(KEY)?.split(':')?.takeIf { it.size == 2 } ?: return false
        if (wait > 0) return false
        if (hash(salt, pin) == h) { forgive(); return true }
        val n = kv.getInt(WRONG, 0) + 1
        if (n >= TRIES) { kv.putString(UNTIL, "${now() + WAIT_SECS * 1000L}"); kv.putInt(WRONG, 0) } else kv.putInt(WRONG, n)
        return false
    }
    fun clear() { kv.putString(KEY, null); forgive() }
    private fun forgive() { kv.putString(WRONG, null); kv.putString(UNTIL, null) }
    private fun hash(salt: String, pin: String) = MessageDigest.getInstance("SHA-256").digest("$salt$pin".toByteArray()).hex()
    private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }

    companion object {
        fun valid(pin: String) = pin.length == 4 && pin.all { it in '0'..'9' }
        const val TRIES = 5; const val WAIT_SECS = 60
        private const val KEY = "parent_pin"; private const val WRONG = "parent_pin_wrong"; private const val UNTIL = "parent_pin_until"
    }
}
