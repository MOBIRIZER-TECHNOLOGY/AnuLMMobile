package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The spoken level check: what a child says picks a choice, or nothing (then they say it again or tap). */
class LevelHeardTest {
    private fun item(vararg options: String, answer: String = options[0]) =
        LevelCheck.Item("m3_5", 3, "s", "s", "q", "q", options.toList(), answer)

    @Test fun numbersSaidInWordsOrDigits() {
        val i = item("42", "36", "48")
        assertEquals("42", LevelCheck.heard(i, "बयालीस"))
        assertEquals("36", LevelCheck.heard(i, "छत्तीस।"))
        assertEquals("48", LevelCheck.heard(i, "48"))
        assertEquals("42", LevelCheck.heard(i, "forty two"))
        assertEquals("42", LevelCheck.heard(i, "जवाब है बयालीस"))
        assertNull(LevelCheck.heard(i, "पता नहीं"))
        // the ear's near misses (20 Dec 2026): one letter off is taken, a word as near to two numbers is not
        assertEquals("42", LevelCheck.heard(i, "बयालस")); assertEquals("36", LevelCheck.heard(i, "छतीस"))
        assertNull(LevelCheck.heard(i.copy(options = listOf("10", "20", "30")), "बस"))
        assertEquals("64", LevelCheck.heard(i.copy(options = listOf("54", "64", "46")), "उत्तर चौसठ है"))
        assertNull(LevelCheck.heard(i.copy(options = listOf("70", "60", "80")), "उत्तर है"))
    }

    @Test fun optionLetters() {
        val i = item("72", "62", "27")
        assertEquals("62", LevelCheck.heard(i, "ख"))
        assertEquals("27", LevelCheck.heard(i, "c"))
    }

    @Test fun fractionsAndEqual() {
        val i = item("3/4", "1/4", "=")
        assertEquals("3/4", LevelCheck.heard(i, "तीन बटा चार"))
        assertEquals("1/4", LevelCheck.heard(i, "one by four"))
        assertEquals("=", LevelCheck.heard(i, "दोनों बराबर"))
        assertEquals("=", LevelCheck.heard(i, "equal"))
    }

    @Test fun roomNoiseIsNotWords() {
        assertEquals(true, LevelCheck.noise("si fı f i h i w i wi f f i i i w w i i n i i j i i"))   // the OPPO's ear on a quiet desk
        assertEquals(false, LevelCheck.noise("जवाब है बयालीस"))
        assertEquals(false, LevelCheck.noise("ख"))
        assertEquals(false, LevelCheck.noise("7 2"))
        assertEquals(false, LevelCheck.noise("the answer is 72"))
    }

    @Test fun aWrongSpokenAnswerIsStillAChoice() {
        assertEquals("815", LevelCheck.heard(item("85", "75", "815"), "आठ सौ पंद्रह"))
    }
}
