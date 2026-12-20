package ai.anulm.mobile

import ai.anulm.mobile.DayLog.Entry
import ai.anulm.mobile.DayLog.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DayReportTest {
    private val practice = Entry(10, Kind.PRACTICE, "m:2", "भिन्न", "Fractions", 4, 10)
    private val basics = Entry(10, Kind.BASICS, "add", "जोड़", "Adding", 5, 5)

    @Test fun aDayWithWork() {
        val t = DayReport.text("Riya", listOf(practice, basics), 25, 20, 3, yesterday = false, hi = true)
        assertEquals("नमस्ते! यह Riya की आज की रिपोर्ट है। 25 मिनट पढ़ाई हुई, रोज़ का लक्ष्य पूरा। लगातार 3 दिन से पढ़ाई हो रही है। अभ्यास: भिन्न, 10 में से 4 सही। " +
            "गणित की बुनियाद: जोड़, 5 में से 5 सही। शाबाशी दीजिए: जोड़ बहुत अच्छा रहा। इसे साथ बैठकर एक बार दोहराइए: भिन्न।", t)
        val en = DayReport.text("", listOf(practice), 1, 0, 1, yesterday = true, hi = false)
        assertEquals("Hello! Here is the report for your child, yesterday. 1 minute of study. Practice: Fractions, 4 of 10 right. Go over this once together: Fractions.", en)
    }

    @Test fun aDayWithNothing() {
        assertTrue(DayReport.text("", emptyList(), 0, 20, 0, yesterday = false, hi = true).contains("आज अभी पढ़ाई नहीं हुई।"))
        assertFalse(DayReport.text("", emptyList(), 0, 20, 0, yesterday = true, hi = true).contains("साथ बैठकर"))
    }

    @Test fun onlyThreeLinesAreRead() {
        val many = (1..5).map { Entry(10, Kind.WORDS, "w$it", "विषय $it", "Topic $it", 3, 0) }
        val t = DayReport.text("", many, 10, 0, 1, yesterday = false, hi = true)
        assertTrue(t, "विषय 5" in t && "विषय 2" !in t && "इसके अलावा 2 काम और।" in t)
    }

    @Test fun gamesDoNotHideTheLesson() {
        val day = listOf(DayLog.Entry(1, DayLog.Kind.LESSON, "l", "भिन्न", "Fractions", 3, 4)) + (2..5).map { DayLog.Entry(1, DayLog.Kind.GAME, "table_$it", "$it का पहाड़ा", "the table of $it", 9, 9) }
        val t = DayReport.text("", day, 20, 0, 0, false, true)
        assertTrue(t, "पाठ: भिन्न" in t && "5 का पहाड़ा" in t && "2 का पहाड़ा, 9" !in t && "2 काम और" in t)
    }

    @Test fun theLogKeepsOneLinePerWorkAndTwoWeeks() {
        val log = DayLog(MapKeyValue())
        log.add(practice); log.add(practice.copy(right = 9)); log.add(basics)
        assertEquals(listOf(9, 5), log.all().map { it.right })
        log.add(basics.copy(day = 10L + DayLog.KEEP_DAYS))
        assertEquals(1, log.all().size)
        log.clear(); assertTrue(log.all().isEmpty())
    }

    @Test fun theWeek() {
        val days = (4L..10L).map { it to if (it >= 9) 15 else 0 }
        val log = listOf(practice.copy(day = 2, key = "old", hi = "पुराना", right = 0), practice.copy(day = 8, right = 1), practice.copy(right = 9, hi = "भिन्न"), basics.copy(right = 2))
        assertEquals("पिछले 7 दिन में Riya की पढ़ाई 3 दिन हुई, कुल 30 मिनट। 2 अलग-अलग काम पूरे हुए। सबसे अच्छा रहा: भिन्न। इस पर थोड़ा और अभ्यास चाहिए: जोड़।", DayReport.week("Riya", log, days, true))
        assertEquals("No study by your child in the last 7 days. Start with ten minutes a day.", DayReport.week("", emptyList(), days.map { it.first to 0 }, false))
        assertTrue(DayReport.week("", listOf(basics), days, false).endsWith("What went best: Adding. A little every day is remembered best."))
    }

    @Test fun daysInARow() {
        val d = LocalDate.of(2026, 12, 20)
        assertEquals(3, DayReport.streak(setOf(d, d.minusDays(1), d.minusDays(2), d.minusDays(4)), d))
        assertEquals(0, DayReport.streak(setOf(d.minusDays(1)), d))
    }

    @Test fun thePinIsHashedAndWaitsAfterFiveWrong() {
        var t = 1_000_000L
        val kv = MapKeyValue(); val p = ParentPin(kv) { t }
        assertFalse(p.isSet); assertFalse(p.set("12")); assertFalse(p.set("12a4")); assertTrue(p.set("4821"))
        assertFalse("4821" in kv.getString("parent_pin")!!)
        assertTrue(p.ok("4821")); repeat(5) { assertFalse(p.ok("0000")) }
        assertEquals(60, p.wait); assertFalse(p.ok("4821"))
        t += 60_000; assertEquals(0, p.wait); assertTrue(p.ok("4821"))
        p.clear(); assertFalse(p.isSet); assertFalse(p.ok("4821"))
    }
}
