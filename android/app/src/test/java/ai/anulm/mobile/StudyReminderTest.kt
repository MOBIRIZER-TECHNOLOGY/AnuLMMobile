package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class StudyReminderTest {
    private val day = LocalDate.of(2026, 12, 18)

    @Test fun nextIsTodayAtFiveUntilFiveThenTomorrow() {
        assertEquals(day.atTime(17, 0), StudyReminder.nextAt(day.atTime(9, 30)))
        assertEquals(day.plusDays(1).atTime(17, 0), StudyReminder.nextAt(day.atTime(17, 0)))
        assertEquals(day.plusDays(1).atTime(17, 0), StudyReminder.nextAt(LocalDateTime.of(day, java.time.LocalTime.of(23, 59))))
    }

    @Test fun notShownOnAStudyDay() {
        assertFalse(StudyReminder.shouldShow(setOf(day), day))
        assertTrue(StudyReminder.shouldShow(setOf(day.minusDays(1)), day))
    }

    @Test fun settingIsKeptAndOffByDefault() {
        val st = ProfileStore(MapKeyValue())
        assertFalse(st.load().studyReminder)
        st.save(Profile(studyReminder = true))
        assertTrue(st.load().studyReminder)
    }
}
