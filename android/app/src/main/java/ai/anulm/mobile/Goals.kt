package ai.anulm.mobile

import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * The child's goals (Pawan, 19 Dec: "the child's goal setting", on the phone, offline). Two kinds:
 *  - a daily goal in minutes the child picks ([DAILY]), counted only on the study screens while the child is there
 *    (KidShell); home shows "12 of 20 minutes" and cheers once a day when it is reached. Minutes, not lessons:
 *    today's lesson differs in size from day to day, and the parents' weekly card and time cap
 *    (docs/review/PLAY_AND_REWARDS_PLAN.md, idea 12) count minutes too. Missing it costs nothing: no warning, no
 *    lost streak (the habit rules in that plan).
 *  - up to [MAX_OPEN] goals of their own, in their words ("learn the 12 times table"), by the end of this week,
 *    this month or no date; shown with the date, never as a countdown.
 * Plain functions over [Own] and the day → seconds map, so they are tested on the PC; [GoalStore] reads and writes.
 */
object Goals {
    /** The daily goals a child can pick, in minutes. */
    val DAILY = listOf(10, 20, 30)
    /** Three open goals at a time: more is a list to feel behind on. */
    const val MAX_OPEN = 3
    const val MAX_LEN = 120
    /** Days of study time kept (the week view needs 7; the parents' card a few weeks). */
    const val KEEP_DAYS = 60

    enum class By { WEEK, MONTH, NONE }

    data class Own(val id: Long, val text: String, val dueDay: Long? = null, val at: Long = 0,
                   val done: Boolean = false, val doneAt: Long = 0)

    /** The last day of "this week" (Sunday) or "this month", or null. */
    fun dueDay(by: By, today: LocalDate): Long? = when (by) {
        By.WEEK -> today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).toEpochDay()
        By.MONTH -> today.with(TemporalAdjusters.lastDayOfMonth()).toEpochDay()
        By.NONE -> null
    }

    fun openCount(goals: List<Own>) = goals.count { !it.done }

    /** Adds a goal (trimmed, at most [MAX_LEN] letters); blank, a repeat of an open goal, or a fourth open one is
     *  ignored (the screen says why before it gets here). */
    fun add(goals: List<Own>, text: String, by: By, today: LocalDate, now: Long): List<Own> {
        val t = text.trim().replace(Regex("\\s+"), " ").take(MAX_LEN)
        if (t.isEmpty() || openCount(goals) >= MAX_OPEN || goals.any { !it.done && it.text.equals(t, ignoreCase = true) }) return goals
        return goals + Own((goals.maxOfOrNull { it.id } ?: 0) + 1, t, dueDay(by, today), now)
    }

    fun toggle(goals: List<Own>, id: Long, now: Long): List<Own> =
        goals.map { if (it.id == id) it.copy(done = !it.done, doneAt = if (it.done) 0 else now) else it }

    fun remove(goals: List<Own>, id: Long): List<Own> = goals.filter { it.id != id }

    /** Open goals first (soonest date first, undated last, then in the order added), then done ones, latest first. */
    fun view(goals: List<Own>): List<Own> =
        goals.filter { !it.done }.sortedWith(compareBy<Own>({ it.dueDay ?: Long.MAX_VALUE }, { it.id })) +
            goals.filter { it.done }.sortedByDescending { it.doneAt }

    fun parse(json: String?): List<Own> = try {
        val a = JSONArray(json ?: "[]")
        List(a.length()) { a.getJSONObject(it) }.map { o ->
            Own(o.getLong("id"), o.getString("text"), if (o.has("due")) o.getLong("due") else null, o.optLong("at"),
                o.optBoolean("done"), o.optLong("doneAt"))
        }
    } catch (_: Exception) { emptyList() }

    fun write(goals: List<Own>): String = JSONArray().apply {
        goals.forEach { g -> put(JSONObject().put("id", g.id).put("text", g.text).put("at", g.at).put("done", g.done).put("doneAt", g.doneAt)
            .apply { g.dueDay?.let { put("due", it) } }) }
    }.toString()

    /** The screens whose time counts towards the daily goal: learning, practice, words, reading, a scene, a book,
     *  questions to अनु. Menus (home, a subject, a chapter's page, settings) do not. */
    fun counts(r: Route): Boolean = when (r) {
        is Route.Learn, is Route.Practice, is Route.SheetCheck, is Route.Scene, is Route.Book, Route.Chat, Route.Reading, Route.LevelCheck, Route.CopyWork, is Route.Dictation -> true
        is Route.Words -> r.topic != null
        is Route.Basics -> r.skill != null
        is Route.Games -> r.game != null
        is Route.ReadBasics -> r.id != null
        else -> false
    }

    /** Study time: seconds per day (epoch day), the last [KEEP_DAYS] days. */
    fun addSeconds(time: Map<Long, Int>, day: Long, secs: Int): Map<Long, Int> =
        (time + (day to (time[day] ?: 0) + secs)).filterKeys { it > day - KEEP_DAYS }

    fun parseTime(json: String?): Map<Long, Int> = try {
        val o = JSONObject(json ?: "{}")
        o.keys().asSequence().mapNotNull { k -> k.toLongOrNull()?.let { it to o.getInt(k) } }.toMap()
    } catch (_: Exception) { emptyMap() }

    fun writeTime(time: Map<Long, Int>): String = JSONObject().apply { time.forEach { (d, s) -> put(d.toString(), s) } }.toString()

    /** Whole minutes in a day (a minute begun but not finished does not count yet). */
    fun minutes(time: Map<Long, Int>, day: Long): Int = (time[day] ?: 0) / 60

    /** The minutes of the [days] days ending [today], oldest first (the week strip). */
    fun lastDays(time: Map<Long, Int>, today: Long, days: Int = 7): List<Pair<Long, Int>> =
        (today - days + 1..today).map { it to minutes(time, it) }
}

/** The goals and the study time, in the kid's key-value store (small: a few hundred bytes). */
class GoalStore(private val kv: KeyValue) {
    /** The daily goal in minutes, or 0 before the child picks one. */
    var daily: Int
        get() = kv.getInt(DAILY, 0)
        set(v) = kv.putInt(DAILY, v)

    fun time(): Map<Long, Int> = Goals.parseTime(kv.getString(TIME))
    fun addSeconds(day: Long, secs: Int): Map<Long, Int> = Goals.addSeconds(time(), day, secs).also { kv.putString(TIME, Goals.writeTime(it)) }

    fun own(): List<Goals.Own> = Goals.parse(kv.getString(OWN))
    fun update(change: (List<Goals.Own>) -> List<Goals.Own>): List<Goals.Own> = change(own()).also { kv.putString(OWN, Goals.write(it)) }

    /** The day the daily goal was last cheered (once a day). */
    var cheered: Long
        get() = kv.getString(CHEERED)?.toLongOrNull() ?: -1
        set(v) = kv.putString(CHEERED, v.toString())

    /** The parents' "clear what the app knows": the goals and the study time go; the daily goal's choice too. */
    fun clear() { listOf(DAILY, TIME, OWN, CHEERED).forEach { kv.putString(it, null) } }

    private companion object {
        const val DAILY = "goal_daily_min"; const val TIME = "study_secs"; const val OWN = "goals_own"; const val CHEERED = "goal_cheered_day"
    }
}
