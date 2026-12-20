package ai.anulm.mobile

import java.time.LocalDate
import java.time.YearMonth
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DayCalendarTest {
    private fun all(id: String, hi: Boolean) = (0 until 300).flatMap { DayCalendar.round(DayCalendar.step(id)!!, Random(it), hi, 2026) }

    @Test fun everyQuestionHasThreeDifferentChoices() {
        for (s in DayCalendar.STEPS) for (hi in listOf(true, false)) for (k in 0 until 300) {
            val round = DayCalendar.round(s, Random(k), hi, 2026)
            assertEquals(DayCalendar.ROUND, round.map { it.item.q }.toSet().size)
            for (t in round) { assertEquals("${t.item}", 3, t.item.options.toSet().size); assertTrue("${t.item}", t.item.answer in t.item.options && t.item.answer in t.why) }
        }
    }

    @Test fun theAnswersAreRight() {
        val q = DayCalendar.STEPS.flatMap { all(it.id, true) }.associateBy({ it.item.q }, { it.item.answer })
        for ((ask, answer) in listOf("आज सोमवार है। कल कौन सा दिन होगा?" to "मंगलवार", "आज रविवार है। कल कौन सा दिन था?" to "शनिवार", "आज शुक्रवार है। परसों कौन सा दिन होगा?" to "रविवार",
            "आज मंगलवार है। परसों कौन सा दिन था?" to "रविवार", "दिसंबर के बाद कौन सा महीना आता है?" to "जनवरी", "जनवरी से पहले कौन सा महीना आता है?" to "दिसंबर",
            "अगस्त में कितने दिन होते हैं?" to "31", "सितंबर में कितने दिन होते हैं?" to "30", "फ़रवरी में कितने दिन होते हैं?" to "28")) assertEquals(ask, answer, q[ask])
        for (m in 1..12) assertEquals("${YearMonth.of(2026, m).lengthOfMonth()}", q["${DayCalendar.month(m - 1, true)} में कितने दिन होते हैं?"])
    }

    /** Each answer about a page is counted again here, day by day. */
    @Test fun thePageIsReadRight() {
        val nth = listOf("first", "second", "third", "fourth"); var n = 0
        for (t in all("page", false)) {
            val m = t.page!!; val dates = (1..m.lengthOfMonth()).groupBy { m.atDay(it).dayOfWeek.name.lowercase().replaceFirstChar(Char::uppercase) }; val w = t.item.q.trimEnd('?').split(' ')
            val want = when { "What day" in t.item.q -> dates.entries.first { w[3].toInt() in it.value }.key; "On which" in t.item.q -> "${dates[w[6]]!![nth.indexOf(w[5])]}"
                "How many" in t.item.q -> "${dates[w[2].removeSuffix("s")]!!.size}"; else -> "${w.last().toInt() + 7}".also { assertTrue(it.toInt() < m.lengthOfMonth()) } }
            assertEquals(t.item.q + " $m", want, t.item.answer); n++
        }
        assertEquals(1800, n)
    }

    @Test fun bothLanguagesAskTheSame() {
        for (s in DayCalendar.STEPS) assertEquals(DayCalendar.round(s, Random(5), true, 2026).map { it.item.id }, DayCalendar.round(s, Random(5), false, 2026).map { it.item.id })
        assertEquals("रविवार, 20 दिसंबर", DayCalendar.today(LocalDate.of(2026, 12, 20), true)); assertEquals("Sunday, 20 December", DayCalendar.today(LocalDate.of(2026, 12, 20), false))
    }

    /** What the ear wrote for अनु's voice (20 Dec 2026): the right choice, or none; never a wrong one. */
    @Test fun aSpokenNameIsUnderstood() {
        fun q(vararg o: String) = LevelCheck.Item("c", 0, "", "", "", "", o.toList(), "")
        val days = q("गुरुवार", "शुक्रवार", "रविवार"); val end = q("सितंबर", "नवंबर", "दिसंबर"); val start = q("जनवरी", "फ़रवरी", "मार्च")
        for ((item, said, want) in listOf(Triple(days, "शुक्रवा", "शुक्रवार"), Triple(days, "उत्तर रविवार है", "रविवार"), Triple(days, "बृहस्पतिवार", "गुरुवार"), Triple(days, "इतवार है", "रविवार"),
            Triple(end, "सितंबरें", "सितंबर"), Triple(end, "उत्तर दिसम्बर है", "दिसंबर"), Triple(end, "उत्तर नवंबर है", "नवंबर"), Triple(start, "उत्तर जनफरी है", "जनवरी"), Triple(start, "उत्तर फरवरी है", "फ़रवरी"),
            Triple(start, "उत्तर माच है", "मार्च"))) assertEquals(said, want, DayCalendar.heard(item, said))
        for ((item, said) in listOf(days to "तझे विवा", days to "सोमवार", end to "न फम भरें", start to "उत्तरमय है", start to "पता नहीं")) assertNull(said, DayCalendar.heard(item, said))
    }
}
