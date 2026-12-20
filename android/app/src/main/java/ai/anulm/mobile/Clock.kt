package ai.anulm.mobile

import ai.anulm.mobile.LevelCheck.bare
import kotlin.random.Random

/**
 * "घड़ी देखो": reading a clock with hands, in four steps: full hours, साढ़े (with डेढ़ and ढाई), सवा and पौने, then minutes.
 * A time is minutes from 0:00 to 11:59; twelve is said for hour 0. Pure: ClockTest.
 */
object Clock {
    const val ROUND = 6
    private const val DAY = 12 * 60

    class Step(val id: String, val emoji: String, val hi: String, val en: String, val minutes: List<Int>) { fun name(lang: String) = tr(lang, en, hi) }
    val STEPS = listOf(
        Step("hours", "🕒", "पूरे घंटे", "Full hours", listOf(0)),
        Step("half", "🕞", "साढ़े, डेढ़, ढाई", "Half past", listOf(30)),
        Step("quarter", "⏰", "सवा और पौने", "Quarter past and to", listOf(15, 45)),
        Step("minutes", "⏱️", "घंटे और मिनट", "Hours and minutes", listOf(5, 10, 20, 25, 35, 40, 50, 55)))
    fun step(id: String?) = STEPS.firstOrNull { it.id == id }

    private fun hour(t: Int) = (t / 60 % 12).let { if (it == 0) 12 else it }
    private fun at(h: Int, m: Int) = ((h * 60 + m) % DAY + DAY) % DAY

    /** "साढ़े 3 बजे", "डेढ़ बजे", "half past 3"; minutes that have no such name as "3:20". */
    fun name(t: Int, hi: Boolean): String {
        val h = hour(t); val next = hour(t + 60)
        return when (t % 60) {
            0 -> if (hi) "$h बजे" else "$h o'clock"
            15 -> if (hi) "सवा $h बजे" else "quarter past $h"
            30 -> if (!hi) "half past $h" else when (h) { 1 -> "डेढ़ बजे"; 2 -> "ढाई बजे"; else -> "साढ़े $h बजे" }
            45 -> if (hi) "पौने $next बजे" else "quarter to $next"
            else -> digits(t)
        }
    }
    private fun digits(t: Int) = "${hour(t)}:${"%02d".format(java.util.Locale.ROOT, t % 60)}"

    /** Where the hands are, for the eyes of a screen reader and as the reason for the answer. */
    fun hands(t: Int, hi: Boolean): String {
        val h = hour(t); val next = hour(t + 60); val m = t % 60; val big = if (m == 0) 12 else m / 5
        return if (hi) "छोटी सुई ${if (m == 0) "$h पर" else "$h और $next के बीच"}, बड़ी सुई $big पर" else "The short hand is ${if (m == 0) "at $h" else "between $h and $next"}, the long hand at $big"
    }

    /** The reason, to read and to hear: the hands, then the time. */
    fun why(t: Int, hi: Boolean): String {
        val m = t % 60
        val time = if (m % 15 == 0) name(t, hi) else if (hi) "${hour(t)} बजकर $m मिनट" else "$m minutes past ${hour(t)}"
        return "${hands(t, hi)}: $time" + if (hi) "।" else "."
    }

    class Task(val time: Int, val item: LevelCheck.Item)

    /** The wrong choices are the usual misreadings: the next or last hour, सवा for पौने, the two hands taken for each other. */
    fun task(s: Step, r: Random, seen: Set<Int> = emptySet()): Task {
        var t: Int; do t = at(r.nextInt(12), s.minutes.random(r)) while (t in seen)
        val h = t / 60; val m = t % 60
        val near = listOf(at(h + 1, m), at(h + 11, m))
        val mixed = when { m == 0 -> near; m == 30 -> near + at(h, 0); m % 15 == 0 -> listOf(at(h, 60 - m), at(h + 1, 60 - m)) + near; else -> listOf(at(m / 5, h * 5)) + near }
        val wrong = mixed.filter { it != t && (s.id == "minutes" || it % 60 % 15 == 0) }.distinct().let { w -> listOf(w.first()) + w.drop(1).shuffled(r).take(1) }
        // one language at a time is shown, so the choices carry both: see [inLang]
        return Task(t, LevelCheck.Item("clock:$t", 0, s.en, s.hi, "What time is it?", "घड़ी में कितने बजे हैं?", (wrong + t).shuffled(r).map { "$it" }, "$t"))
    }

    /** The task's question with its choices named in the child's language. */
    fun inLang(t: Task, hi: Boolean) = t.item.copy(options = t.item.options.map { name(it.toInt(), hi) }, answer = name(t.time, hi))

    fun round(s: Step, r: Random = Random.Default): List<Task> {
        val out = ArrayList<Task>(); repeat(ROUND) { out += task(s, r, out.map { it.time }.toSet()) }; return out
    }

    // ---------------------------------------------------------------- the spoken answer
    private val FILLER = "बजे बजा बजकर बसकर बज कर मिनट है हैं घड़ी में समय o'clock oclock clock o minutes minute past it's it is the time".split(' ').map(::bare).toSet()
    private val TENS = mapOf("twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50)
    private val NUMBER = Answers.HI_0_99.take(60).withIndex().associate { bare(it.value) to it.index } + ("छ" to 6) +
        "one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen".split(' ').withIndex().associate { it.value to it.index + 1 } + TENS

    /** "साढ़े तीन बजे हैं" and "half past three" as [word, number]: the words that matter, numbers as digits. */
    private fun plain(said: String): List<String> {
        val out = ArrayList<String>(); var tens = false
        for (w in bare(said).split(Regex("""[\s:.,?!।-]+"""))) {
            if (w.isEmpty() || w in FILLER) continue
            val n = NUMBER[w] ?: w.toIntOrNull()
            if (tens && n != null && n < 10) { out[out.lastIndex] = "${out.last().toInt() + n}"; tens = false; continue }
            tens = w in TENS; out += n?.toString() ?: w
        }
        return out
    }

    private fun forms(t: Int): Set<List<String>> {
        val h = hour(t); val next = hour(t + 60); val m = t % 60
        val all = listOf(name(t, true), name(t, false), digits(t)) + when (m) { 0 -> listOf("$h"); 30 -> listOf("साढ़े $h"); else -> listOf("$m past $h", "${60 - m} to $next") }
        return all.map(::plain).toSet()
    }

    /** The choice of [q] (named by [name]) that was said, or null when it is none of them. */
    fun heard(q: LevelCheck.Item, said: String): String? {
        val p = plain(said)
        return (0 until DAY step 5).filter { p in forms(it) }.flatMap { listOf(name(it, true), name(it, false)) }.firstOrNull { it in q.options }
    }
}
