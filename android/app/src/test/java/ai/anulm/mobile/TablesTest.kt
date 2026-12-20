package ai.anulm.mobile

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TablesTest {
    @Test fun aLineIsSaidAsInClass() {
        assertEquals("सात तिया इक्कीस।", Tables.say(7, 3, true)); assertEquals("दो एकम दो।", Tables.say(2, 1, true))
        assertEquals("सोलह सत्ते एक सौ बारह।", Tables.say(16, 7, true)); assertEquals("बीस पंजे एक सौ।", Tables.say(20, 5, true)); assertEquals("बीस दहाम दो सौ।", Tables.say(20, 10, true))
        assertEquals("7 threes are 21.", Tables.say(7, 3, false))
    }

    @Test fun everyLineCanBeAsked() {
        val r = Random(5)
        for (n in Tables.ALL) { assertEquals((2..10).toSet(), Tables.round(n, r).toSet())
            for (k in 2..10) repeat(5) { val q = Tables.ask(n, k, r)
                assertEquals("${n * k}", q.answer); assertEquals(3, q.options.toSet().size); assertTrue(q.answer in q.options && q.options.all { it.toInt() > 0 }) } }
    }

    @Test fun aSpokenAnswerIsUnderstood() {
        for (n in Tables.ALL) for (k in 2..10) { val q = Tables.ask(n, k, Random(1)); assertEquals("$n × $k", q.answer, LevelCheck.heard(q, VoiceText.hindi((n * k).toLong()))) }
    }

    @Test fun theWholeLineCanBeSaid() {
        for (n in Tables.ALL) for (k in 2..10) { val q = Tables.ask(n, k, Random(2)); assertEquals(q.answer, Tables.heard(n, q, Tables.say(n, k, true))); assertEquals(q.answer, Tables.heard(n, q, VoiceText.hindi((n * k).toLong()))) }
    }

    /** What the app's ear wrote for lines in अनु's voice (20 Dec 2026). */
    @Test fun aLineHeardALittleWrong() {
        fun h(n: Int, k: Int, said: String) = Tables.heard(n, Tables.ask(n, k, Random(3)), said)
        assertEquals("36", h(9, 4, "नो चौके छतीस")); assertEquals("48", h(6, 8, "छह अठे अतालीस")); assertEquals("33", h(11, 3, "ग्यारह त्या तैतीस"))
        // the 3 of "3 × 2" is not the answer, though it is among the choices
        val q = LevelCheck.Item("t", 0, "", "", "", "", listOf("3", "6", "9"), "6")
        assertNull(Tables.heard(3, q, "तीन दूनी छा")); assertNull(Tables.heard(3, q, "तीन दूनी")); assertEquals("6", Tables.heard(3, q, "तीन दूनी छः"))
    }

    @Test fun theFirstTableWithoutStarsIsNext() {
        assertEquals(2, Tables.next { 0 }); assertEquals(4, Tables.next { if (it < 4) 1 else 0 }); assertNull(Tables.next { 3 })
    }
}
