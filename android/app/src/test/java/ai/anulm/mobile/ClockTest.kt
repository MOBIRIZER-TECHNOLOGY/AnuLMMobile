package ai.anulm.mobile

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockTest {
    private fun t(h: Int, m: Int) = h % 12 * 60 + m

    @Test fun aTimeIsNamedAsItIsSaid() {
        for ((time, name) in listOf(t(3, 0) to "3 बजे", t(3, 30) to "साढ़े 3 बजे", t(1, 30) to "डेढ़ बजे", t(2, 30) to "ढाई बजे", t(12, 15) to "सवा 12 बजे", t(12, 45) to "पौने 1 बजे", t(11, 45) to "पौने 12 बजे", t(3, 5) to "3:05"))
            assertEquals(name, Clock.name(time, true))
        assertEquals("quarter to 4", Clock.name(t(3, 45), false)); assertEquals("half past 12", Clock.name(t(12, 30), false))
    }

    @Test fun theReasonTellsTheHands() {
        assertEquals("छोटी सुई 3 और 4 के बीच, बड़ी सुई 6 पर: साढ़े 3 बजे।", Clock.why(t(3, 30), true))
        assertEquals("छोटी सुई 12 पर, बड़ी सुई 12 पर: 12 बजे।", Clock.why(0, true))
        assertEquals("छोटी सुई 12 और 1 के बीच, बड़ी सुई 4 पर: 12 बजकर 20 मिनट।", Clock.why(t(12, 20), true))
    }

    @Test fun everyQuestionHasThreeDifferentChoices() {
        val r = Random(7)
        for (s in Clock.STEPS) repeat(200) { Clock.round(s, r).let { tasks ->
            assertEquals(Clock.ROUND, tasks.map { it.time }.toSet().size)
            for (k in tasks) for (hi in listOf(true, false)) { val q = Clock.inLang(k, hi); assertTrue(k.time % 60 in s.minutes)
                assertEquals("${q.options}", 3, q.options.toSet().size); assertTrue(q.answer in q.options) } } }
    }

    @Test fun aSpokenTimeIsUnderstood() {
        fun q(vararg times: Int) = LevelCheck.Item("c", 0, "", "", "", "", times.map { Clock.name(it, true) }, "")
        val a = q(t(3, 30), t(4, 30), t(3, 0))
        for (s in listOf("साढ़े तीन", "साढे तीन बजे हैं", "3:30", "तीन बजकर तीस मिनट", "half past three", "three thirty")) assertEquals(s, "साढ़े 3 बजे", Clock.heard(a, s))
        assertEquals("3 बजे", Clock.heard(a, "तीन बजे")); assertNull(Clock.heard(a, "पौने तीन")); assertNull(Clock.heard(a, "पता नहीं"))
        val b = q(t(1, 30), t(2, 30), t(12, 45))
        assertEquals("डेढ़ बजे", Clock.heard(b, "डेढ़ बजा है")); assertEquals("ढाई बजे", Clock.heard(b, "ढाई")); assertEquals("पौने 1 बजे", Clock.heard(b, "पौने एक"))
        val c = q(t(3, 20), t(4, 15), t(2, 20))
        assertEquals("3:20", Clock.heard(c, "तीन बजकर बीस मिनट")); assertEquals("सवा 4 बजे", Clock.heard(c, "quarter past four"))
        assertEquals("साढ़े 5 बजे", Clock.heard(q(t(5, 30), t(6, 30)), "साढ़े पाच बजे")); assertEquals("6 बजे", Clock.heard(q(t(6, 0), t(5, 0)), "छः बजे"))
        assertEquals("3:45", "पौने 4 बजे", Clock.heard(q(t(3, 45)), "three forty five"))
    }
}
