package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AnuTalkTest {
    @Test fun openVowelsOpenTheMouthMost() {
        assertEquals(1f, AnuLines.mouthFor("राम"), 0f)
        assertEquals(1f, AnuLines.mouthFor("water"), 0f)
        assertTrue(AnuLines.mouthFor("तीन") < AnuLines.mouthFor("राम"))
        assertTrue(AnuLines.mouthFor("मेरे") > AnuLines.mouthFor("तीन"))
        assertEquals(0.3f, AnuLines.mouthFor(" "), 0f)
    }

    @Test fun greetsByNameAndRemembersYesterday() {
        val g = AnuLines.greeting("Riya", 9, "hi", "भिन्न", 1, 2, "दशमलव", false, doneToday = false)
        assertTrue(g, g.startsWith("सुप्रभात Riya!"))
        assertTrue(g, "कल तुमने भिन्न का पाठ पढ़ा था।" in g)
        assertTrue(g, "2 पुराने पाठ आज दोहराने हैं" in g)
        assertTrue(g, "आज का पाठ: दशमलव। चलो शुरू करें!" in g)
    }

    @Test fun firstTimeIntroducesItselfAndInvitesABook() {
        val g = AnuLines.greeting("", 15, "en", null, null, 0, null, false, doneToday = false)
        assertEquals("Hello, friend! I'm Anu, your study friend. What shall we study? Show me a book page or ask anything.", g)
    }

    @Test fun aLongGapIsWelcomedNotScolded() {
        val g = AnuLines.greeting("Aman", 19, "hi", "पौधे", 12, 0, "पौधे", true, doneToday = false)
        assertTrue(g, g.startsWith("शुभ संध्या Aman!"))
        assertTrue(g, "बहुत दिन बाद मिले" in g)
        assertTrue(g, "चलो, पहले पौधे दोहराते हैं!" in g)
        assertFalse(g, "streak" in g.lowercase())
    }

    @Test fun theSameChapterIsNotNamedTwice() {
        val g = AnuLines.greeting("Riya", 9, "hi", "भिन्न", 0, 0, "भिन्न", false, doneToday = true)
        assertEquals("सुप्रभात Riya! आज तुमने भिन्न का पाठ पढ़ा, बढ़िया! चलो, इसी में आगे बढ़ते हैं!", g)
    }

    @Test fun aLessonOnlyOpenedIsNotPraised() {
        val g = AnuLines.greeting("Riya", 9, "hi", "भिन्न", 0, 0, "भिन्न", false, doneToday = false)
        assertEquals("सुप्रभात Riya! आज तुमने भिन्न का पाठ शुरू किया। चलो, इसी में आगे बढ़ते हैं!", g)
    }

    @Test fun aStudyDayWithNoChapterIsStillRemembered() {
        val g = AnuLines.greeting("Riya", 9, "hi", null, 1, 0, null, false, doneToday = false)
        assertTrue(g, "कल तुमने पढ़ाई की थी।" in g)
        assertFalse(g, "मैं अनु हूँ" in g)
    }

    @Test fun daysSinceTheLastStudyDay() {
        val today = LocalDate.of(2026, 12, 19)
        assertNull(AnuLines.daysSince(emptySet(), today))
        assertEquals(0, AnuLines.daysSince(setOf(today, today.minusDays(3)), today))
        assertEquals(3, AnuLines.daysSince(setOf(today.minusDays(3), today.minusDays(9)), today))
    }

    /** The mouth over a made-up sentence: shut in the pause, wide in the loud word, less in the soft one; a quiet recording the same. */
    @Test fun theMouthFollowsTheSound() {
        val rate = 24_000; val w = rate / 30
        fun tone(secs: Double, amp: Float) = FloatArray((rate * secs).toInt()) { amp * kotlin.math.sin(2 * Math.PI * 200 * it / rate).toFloat() }
        val pcm = tone(0.5, 0.6f) + tone(0.3, 0f) + tone(0.5, 0.2f)
        val m = AnuLines.loudness(pcm, w)
        assertEquals(39, m.size)
        assertTrue(m.slice(2..12).all { it > 0.9f })
        assertTrue(m.slice(16..22).all { it == 0f })
        assertTrue(m.slice(26..36).all { it in 0.25f..0.45f })
        val soft = AnuLines.loudness(FloatArray(pcm.size) { pcm[it] * 0.05f }, w)
        for (i in m.indices) assertEquals(m[i], soft[i], 0.01f)
        assertTrue(AnuLines.loudness(FloatArray(5000), w).all { it == 0f })
        assertEquals(0, AnuLines.loudness(FloatArray(0), w).size)
    }
}
