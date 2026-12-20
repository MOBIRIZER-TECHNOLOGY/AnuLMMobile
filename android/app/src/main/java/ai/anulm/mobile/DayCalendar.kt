package ai.anulm.mobile

import java.time.LocalDate
import java.time.YearMonth
import kotlin.random.Random

/**
 * "कैलेंडर देखो": the days (कल, परसों), the months and how many days they have, then reading a month's page. The same
 * [Random] gives the same questions in both languages. Pure: DayCalendarTest.
 */
object DayCalendar {
    const val ROUND = 6

    class Step(val id: String, val emoji: String, val hi: String, val en: String) { fun name(lang: String) = tr(lang, en, hi) }
    val STEPS = listOf(
        Step("days", "🌞", "दिन: कल और परसों", "Days of the week"),
        Step("months", "🌦️", "साल के महीने", "Months of the year"),
        Step("page", "📅", "महीने का पन्ना", "A month's page"))
    fun step(id: String?) = STEPS.firstOrNull { it.id == id }

    private val DAYS_HI = "रविवार सोमवार मंगलवार बुधवार गुरुवार शुक्रवार शनिवार".split(' ')
    private val DAYS_EN = "Sunday Monday Tuesday Wednesday Thursday Friday Saturday".split(' ')
    private val MONTHS_HI = "जनवरी फ़रवरी मार्च अप्रैल मई जून जुलाई अगस्त सितंबर अक्टूबर नवंबर दिसंबर".split(' ')
    private val MONTHS_EN = "January February March April May June July August September October November December".split(' ')
    private val LENGTH = listOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)

    /** 0 is Sunday, as on the calendars that hang on the wall here. */
    fun day(i: Int, hi: Boolean) = (if (hi) DAYS_HI else DAYS_EN)[Math.floorMod(i, 7)]
    /** 0 is January. */
    fun month(i: Int, hi: Boolean) = (if (hi) MONTHS_HI else MONTHS_EN)[Math.floorMod(i, 12)]
    /** The column of the [date] of [m] on its page. */
    fun column(m: YearMonth, date: Int) = m.atDay(date).dayOfWeek.value % 7
    fun today(d: LocalDate, hi: Boolean) = "${day(d.dayOfWeek.value % 7, hi)}, ${d.dayOfMonth} ${month(d.monthValue - 1, hi)}"

    /** A question with its reason; [page] is the month to show and [mark] the date it asks about. */
    class Task(val item: LevelCheck.Item, val why: String, val page: YearMonth? = null, val mark: Int? = null)

    private fun item(id: String, s: Step, q: String, options: List<String>, answer: String, r: Random) =
        LevelCheck.Item("calendar:$id", 0, s.en, s.hi, q, q, options.shuffled(r), answer)

    /** [by] days from today; the wrong choices go the other way or one day too far or too short. */
    private fun dayTask(s: Step, by: Int, r: Random, hi: Boolean): Task {
        val now = r.nextInt(7); val wrong = if (by == 1 || by == -1) listOf(-by, 2 * by) else listOf(by / 2, -by)
        val ask = when (by) { 1 -> tr(hi, "What day is tomorrow?", "कल कौन सा दिन होगा?"); -1 -> tr(hi, "What day was yesterday?", "कल कौन सा दिन था?")
            2 -> tr(hi, "What day is the day after tomorrow?", "परसों कौन सा दिन होगा?"); else -> tr(hi, "What day was the day before yesterday?", "परसों कौन सा दिन था?") }
        val way = (if (by > 0) 0..by else 0 downTo by).map { day(now + it, hi) }
        val why = if (by > 0) tr(hi, "Going forward: ", "आगे गिनो: ") else tr(hi, "Going back: ", "पीछे गिनो: ")
        return Task(item("$now:$by", s, tr(hi, "Today is ${day(now, hi)}. ", "आज ${day(now, hi)} है। ") + ask, (wrong + by).map { day(now + it, hi) }, day(now + by, hi), r),
            why + way.joinToString(", ") + tr(hi, ".", "।"))
    }

    /** [kind] 1: the month after, -1: the one before, 0: how many days it has. */
    private fun monthTask(s: Step, kind: Int, r: Random, hi: Boolean): Task {
        val m = r.nextInt(12); val name = month(m, hi)
        if (kind == 0) {
            val leap = if (m == 1) tr(hi, ", and 29 in a leap year", ", और लीप वर्ष में 29") else ""
            return Task(item("$m:0", s, tr(hi, "How many days does $name have?", "$name में कितने दिन होते हैं?"), listOf("28", "30", "31"), "${LENGTH[m]}", r),
                tr(hi, "$name has ${LENGTH[m]} days$leap.", "$name में ${LENGTH[m]} दिन होते हैं$leap।"))
        }
        val other = month(m + kind, hi)
        return Task(item("$m:$kind", s, if (kind > 0) tr(hi, "Which month comes after $name?", "$name के बाद कौन सा महीना आता है?") else tr(hi, "Which month comes before $name?", "$name से पहले कौन सा महीना आता है?"),
            listOf(m + kind, m - kind, m + 2 * kind).map { month(it, hi) }, other, r),
            if (kind > 0) tr(hi, "First $name, then $other.", "पहले $name, फिर $other।") else tr(hi, "First $other, then $name.", "पहले $other, फिर $name।"))
    }

    private val NTH_HI = listOf("पहला", "दूसरा", "तीसरा", "चौथा"); private val NTH_EN = listOf("first", "second", "third", "fourth")

    /** [kind] 0: the day of a date, 1: the date of the second Monday, 2: a week later, 3: how many Sundays. */
    private fun pageTask(s: Step, kind: Int, r: Random, hi: Boolean, year: Int): Task {
        val m = YearMonth.of(year, 1 + r.nextInt(12)); val last = m.lengthOfMonth(); val d = r.nextInt(7); val name = month(m.monthValue - 1, hi)
        val first = 1 + Math.floorMod(d - column(m, 1), 7); val id = "$m:$kind"; val dayName = day(d, hi)
        return when (kind) {
            0 -> { val date = 1 + r.nextInt(last); val c = column(m, date)
                Task(item("$id:$date", s, tr(hi, "What day is $date $name?", "$date $name को कौन सा दिन है?"), listOf(c, c + 1, c - 1).map { day(it, hi) }, day(c, hi), r),
                    tr(hi, "Look up from $date: ${day(c, hi)}.", "$date से ऊपर देखो: ${day(c, hi)}।"), m, date) }
            1 -> { val n = r.nextInt(4); val date = first + 7 * n; val beside = if (date < last) date + 1 else date - 1
                Task(item("$id:$d:$n", s, tr(hi, "On which date is the ${NTH_EN[n]} $dayName?", "${NTH_HI[n]} $dayName किस तारीख़ को है?"), listOf(date, if (n == 0) date + 7 else date - 7, beside).map { "$it" }, "$date", r),
                    tr(hi, "Go down the $dayName column: ", "$dayName की सीध में नीचे गिनो: ") + (0..n).joinToString(", ") { "${first + 7 * it}" } + tr(hi, ".", "।"), m) }
            2 -> { val date = 1 + r.nextInt(last - 8)
                Task(item("$id:$date", s, tr(hi, "Which date comes exactly one week after the date $date?", "$date तारीख़ के ठीक एक हफ़्ते बाद कौन सी तारीख़ होगी?"), listOf(date + 7, date + 6, date + 8).map { "$it" }, "${date + 7}", r),
                    tr(hi, "A week has 7 days: $date + 7 = ${date + 7}.", "एक हफ़्ते में 7 दिन: $date + 7 = ${date + 7}।"), m, date) }
            else -> { val dates = (first..last step 7).toList()
                Task(item("$id:$d", s, tr(hi, "How many ${dayName}s are in this month?", "इस महीने में कितने $dayName हैं?"), listOf("3", "4", "5"), "${dates.size}", r),
                    "$dayName: ${dates.joinToString(", ")}" + tr(hi, ". That is ${dates.size}.", "। कुल ${dates.size}।"), m) }
        }
    }

    /** [ROUND] different questions, every kind of the step among them. */
    fun round(s: Step, r: Random, hi: Boolean, year: Int): List<Task> {
        val kinds = when (s.id) { "days" -> listOf(1, -1, 2, -2); "months" -> listOf(1, -1, 0); else -> listOf(0, 1, 2, 3) }
        val out = ArrayList<Task>()
        for (k in List(ROUND) { kinds[it % kinds.size] }.shuffled(r)) {
            var t: Task
            do t = when (s.id) { "days" -> dayTask(s, k, r, hi); "months" -> monthTask(s, k, r, hi); else -> pageTask(s, k, r, hi, year) } while (out.any { it.item.q == t.item.q })
            out += t
        }
        return out
    }
    private fun tr(hi: Boolean, e: String, h: String) = if (hi) h else e

    private val OTHER = mapOf("बृहस्पतिवार" to "गुरुवार", "वीरवार" to "गुरुवार", "इतवार" to "रविवार", "संडे" to "रविवार", "मंडे" to "सोमवार", "ट्यूसडे" to "मंगलवार", "वेडनेसडे" to "बुधवार",
        "थर्सडे" to "गुरुवार", "फ्राइडे" to "शुक्रवार", "सैटरडे" to "शनिवार").mapKeys { LevelCheck.bare(it.key) }

    /** The choice of [q] that was said: another name of the day counts, and one letter heard wrong when no other choice is as near. */
    fun heard(q: LevelCheck.Item, said: String): String? {
        LevelCheck.heard(q, said)?.let { return it }
        val words = LevelCheck.bare(said).split(Regex("""[\s,.?!।]+""")).filter { it.length >= 3 }
        words.firstNotNullOfOrNull { w -> OTHER[w]?.takeIf { it in q.options } }?.let { return it }
        return q.options.filter { o -> val b = LevelCheck.bare(o); b.length >= 3 && b.none(Char::isDigit) && words.any { it[0] == b[0] && Learn.edits(it, b) <= 1 } }.singleOrNull()
    }
}
