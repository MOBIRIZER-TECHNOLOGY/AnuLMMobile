package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StudyReminderNoteTest {
    private val today = LocalDate.of(2026, 12, 20)
    private fun days(vararg back: Long) = back.map { today.minusDays(it) }.toSet()

    @Test fun theStreakCountsDaysInARowUpToYesterday() {
        assertEquals(3, StudyReminder.streak(days(1, 2, 3, 5), today))
        assertEquals(0, StudyReminder.streak(days(2, 3), today))
    }

    @Test fun aStreakComesFirstThenTheNearestGoalThenThePlainLine() {
        val goals = listOf(Goals.Own(1, "भिन्न पूरा करना", today.plusDays(1).toEpochDay()),
            Goals.Own(2, "बहुत दूर का", today.plusDays(20).toEpochDay()), Goals.Own(3, "हो गया", today.toEpochDay(), done = true))
        assertTrue(StudyReminder.note("रिया", 4, goals, today).first.startsWith("🔥 रिया, 4 दिन"))
        val (t, text) = StudyReminder.note("रिया", 1, goals, today)
        assertTrue(t.startsWith("🎯"))
        assertEquals("भिन्न पूरा करना (कल · tomorrow)", text)
        assertTrue(StudyReminder.note("", 0, goals.drop(1), today).first.startsWith("दोस्त, पढ़ाई का समय"))
    }
}
