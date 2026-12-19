package ai.anulm.mobile

import ai.anulm.mobile.Review.Grade
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewTest {
    @Test fun gradeComesFromWhatTheChildDid() {
        assertEquals(Grade.AGAIN, Review.grade(right = false))
        assertEquals(Grade.HARD, Review.grade(right = true, hinted = true))
        assertEquals(Grade.HARD, Review.grade(right = true, seconds = 60))
        assertEquals(Grade.EASY, Review.grade(right = true, seconds = 5))
        assertEquals(Grade.GOOD, Review.grade(right = true, seconds = 20))
        assertEquals(Grade.GOOD, Review.grade(right = true))
    }

    @Test fun retentionPointIsTheStability() {
        assertEquals(0.9, Review.retrievability(10.0, 10.0), 1e-9)
        assertEquals(10, Review.interval(10.0))
        assertEquals(1, Review.interval(0.2))
    }

    @Test fun aNewRightSkillComesBackAfterDaysThenFurtherApart() {
        var c = Review.next(null, Grade.GOOD, 100)
        assertEquals(103L, c.due)                       // FSRS-5 first "good": about 3 days
        val gaps = mutableListOf<Long>()
        repeat(4) { c = Review.next(c, Grade.GOOD, c.due).also { gaps += it.due - c.due } }
        assertTrue("gaps grow: $gaps", gaps.zipWithNext().all { (a, b) -> b > a })
        assertTrue(gaps.first() > 3)
    }

    @Test fun wrongComesBackTomorrowAndLowersStability() {
        val good = Review.next(Review.next(null, Grade.GOOD, 100), Grade.GOOD, 103)
        val lapse = Review.next(good, Grade.AGAIN, good.due)
        assertEquals(good.due + 1, lapse.due)
        assertTrue(lapse.stability < good.stability)
        assertEquals(1, lapse.lapses)
        assertTrue(lapse.difficulty > good.difficulty)
    }

    @Test fun easierGradesMeanLongerGaps() {
        val start = Review.next(null, Grade.GOOD, 0)
        val hard = Review.next(start, Grade.HARD, start.due)
        val good = Review.next(start, Grade.GOOD, start.due)
        val easy = Review.next(start, Grade.EASY, start.due)
        assertTrue(hard.due <= good.due && good.due < easy.due)
    }

    @Test fun dueListIsCappedAndMostOverdueFirst() {
        val cards = (1..15).associate { "s$it" to Review.Card(2.0, 5.0, due = 100L - it, last = 90) } + ("later" to Review.Card(2.0, 5.0, 200, 100))
        val due = Review.due(cards, 100)
        assertEquals(Review.DAILY_LIMIT, due.size)
        assertEquals("s15", due.first())
        assertTrue("later" !in due)
    }

    @Test fun storeKeepsCardsAndForgets() {
        val st = Review.Store(MapKeyValue())
        st.answered("class6_science:c1", Grade.GOOD, 10)
        st.answered("words:family", Grade.AGAIN, 10)
        assertEquals(listOf("words:family"), st.due(11))
        assertEquals(2, st.all().size)
        assertEquals(Review.decode(Review.encode(st.get("class6_science:c1")!!)), st.get("class6_science:c1"))
        st.forget("words:family"); assertEquals(listOf("class6_science:c1"), st.ids())
        st.forget(null); assertTrue(st.all().isEmpty())
    }
}
