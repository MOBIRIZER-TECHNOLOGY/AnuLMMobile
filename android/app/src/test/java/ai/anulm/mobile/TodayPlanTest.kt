package ai.anulm.mobile

import ai.anulm.mobile.TodayPlan.Kind
import ai.anulm.mobile.TodayPlan.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TodayPlanTest {
    private fun ch(no: Int) = KidChapter(no, "Ch $no", "अध्याय $no", emptyList(), emptyList())
    private val sci = KidSubject("class6_science", 6, "science", "Science", "विज्ञान", listOf(ch(1), ch(2), ch(3)), true)
    private val maths = KidSubject("class6_maths", 6, "maths", "Maths", "गणित", listOf(ch(1), ch(2)), true)

    @Test fun aNewChildStartsWithTheSubjectTheyFindHardest() {
        assertEquals(listOf(Step(Kind.LEARN, "class6_science", 1), Step(Kind.QUIZ, "class6_science", 1)), TodayPlan.make(null, listOf(maths, sci), hard = "science"))
        // no such subject on the phone: the first as before
        assertEquals(Kind.LEARN to "class6_maths", TodayPlan.make(null, listOf(maths, sci), hard = "social").first().let { it.kind to it.packId })
    }

    @Test fun aNewChildLearnsTheFirstChapterThenItsQuestions() {
        assertEquals(listOf(Step(Kind.LEARN, "class6_maths", 1), Step(Kind.QUIZ, "class6_maths", 1)), TodayPlan.make(null, listOf(maths, sci)))
    }

    @Test fun afterPractiseTheNextLessonWithAReviewOfTheLastOne() {
        val p = TodayPlan.make(ProfileStore.Last("class6_science", 1, "practice"), listOf(maths, sci))
        assertEquals(listOf(Step(Kind.REVIEW, "class6_science", 1), Step(Kind.LEARN, "class6_science", 2), Step(Kind.QUIZ, "class6_science", 2)), p)
    }

    @Test fun aLessonBeingLearnedIsLearnedAgainWithTheOneBeforeReviewed() {
        assertEquals(listOf(Step(Kind.REVIEW, "class6_science", 1), Step(Kind.LEARN, "class6_science", 2), Step(Kind.QUIZ, "class6_science", 2)),
            TodayPlan.make(ProfileStore.Last("class6_science", 2, "learn"), listOf(sci)))
        // the first chapter has none before it to review
        assertEquals(listOf(Step(Kind.LEARN, "class6_science", 1), Step(Kind.QUIZ, "class6_science", 1)),
            TodayPlan.make(ProfileStore.Last("class6_science", 1, "learn"), listOf(sci)))
    }

    @Test fun thePlanStaysForTheDayAndStepsAreTicked() {
        val kv = MapKeyValue()
        val day = LocalDate.of(2026, 12, 18)
        var p = TodayPlan.today(kv, ProfileStore.Last("class6_science", 1, "practice"), listOf(sci), day)
        assertEquals(Kind.REVIEW, p.next!!.kind)
        p = TodayPlan.mark(kv, p, Kind.REVIEW)
        // the child moved on (last changed): today's plan is the same one, with the review ticked
        val again = TodayPlan.today(kv, ProfileStore.Last("class6_science", 2, "learn"), listOf(sci), day)
        assertEquals(p, again); assertEquals(Kind.LEARN, again.next!!.kind); assertFalse(again.finished)
        p = TodayPlan.mark(kv, TodayPlan.mark(kv, again, Kind.LEARN), Kind.QUIZ)
        assertTrue(p.finished)
        // a new day: a new plan from where the child is
        val tomorrow = TodayPlan.today(kv, ProfileStore.Last("class6_science", 2, "practice"), listOf(sci), day.plusDays(1))
        assertEquals(Step(Kind.LEARN, "class6_science", 3), tomorrow.steps[1]); assertTrue(tomorrow.done.isEmpty())
    }

    @Test fun aStepIsTickedWhenItsWorkIsFinishedNotWhenOpened() {
        val kv = MapKeyValue()
        val day = LocalDate.of(2026, 12, 20)
        val today = TodayPlan.today(kv, ProfileStore.Last("class6_science", 1, "practice"), listOf(sci), day)
        // practice on another chapter, or a finished lesson when only the quiz matches, ticks nothing
        TodayPlan.finished(kv, "class6_science", 5, setOf(Kind.QUIZ, Kind.REVIEW), day.toEpochDay())
        TodayPlan.finished(kv, "class6_science", 1, setOf(Kind.LEARN), day.toEpochDay())
        assertEquals(today, TodayPlan.today(kv, null, listOf(sci), day))
        // the review of chapter 1 checked: its step is ticked
        TodayPlan.finished(kv, "class6_science", 1, setOf(Kind.QUIZ, Kind.REVIEW), day.toEpochDay())
        assertEquals(setOf(Kind.REVIEW), TodayPlan.today(kv, null, listOf(sci), day).done)
        // yesterday's card is not touched
        TodayPlan.finished(kv, "class6_science", 2, setOf(Kind.LEARN), day.toEpochDay() + 1)
        assertEquals(setOf(Kind.REVIEW), TodayPlan.today(kv, null, listOf(sci), day).done)
    }

    @Test fun theChildsPlanLeadsTheCard() {
        val kv = MapKeyValue()
        val day = LocalDate.of(2026, 12, 19)
        val mathsCh = StudyPlan.Ch("class6_maths", "गणित", 2, "Ch 2", 0f)
        val sciCh = StudyPlan.Ch("class6_science", "विज्ञान", 3, "Ch 3", 1f)
        val plan = listOf(StudyPlan.Day(day, listOf(StudyPlan.Task(StudyPlan.Kind.LEARN, mathsCh), StudyPlan.Task(StudyPlan.Kind.WORDS, words = "परिवार"))),
            StudyPlan.Day(day.plusDays(1), listOf(StudyPlan.Task(StudyPlan.Kind.PRACTICE, sciCh))))
        kv.putString(StudyPlan.KEY, StudyPlan.encode(plan))
        // today: the planned maths lesson, after a review of the science lesson studied last
        assertEquals(listOf(Step(Kind.REVIEW, "class6_science", 1), Step(Kind.LEARN, "class6_maths", 2), Step(Kind.QUIZ, "class6_maths", 2)),
            TodayPlan.today(kv, ProfileStore.Last("class6_science", 1, "practice"), listOf(maths, sci), day).steps)
        // tomorrow: a practice task is only the quiz (no review of the same lesson)
        assertEquals(listOf(Step(Kind.QUIZ, "class6_science", 3)),
            TodayPlan.today(kv, ProfileStore.Last("class6_science", 3, "learn"), listOf(maths, sci), day.plusDays(1)).steps)
        // past the plan: back to where the child is
        assertEquals(Step(Kind.LEARN, "class6_science", 3), TodayPlan.today(kv, ProfileStore.Last("class6_science", 3, "learn"), listOf(sci), day.plusDays(2)).steps[1])
        // a planned chapter this class does not have is skipped
        assertEquals(null, TodayPlan.fromPlan(listOf(Triple(StudyPlan.Kind.LEARN, "class6_maths", 9)), null, listOf(maths)))
    }

    @Test fun aNewPlanRedoesTodaysCard() {
        val kv = MapKeyValue()
        val day = LocalDate.of(2026, 12, 19)
        assertEquals("class6_science", TodayPlan.today(kv, ProfileStore.Last("class6_science", 1, "learn"), listOf(maths, sci), day).steps[0].packId)
        kv.putString(StudyPlan.KEY, StudyPlan.encode(listOf(StudyPlan.Day(day, listOf(StudyPlan.Task(StudyPlan.Kind.LEARN, StudyPlan.Ch("class6_maths", "गणित", 1, "Ch 1", 0f)))))))
        TodayPlan.replan(kv)
        assertEquals(Step(Kind.LEARN, "class6_maths", 1), TodayPlan.today(kv, ProfileStore.Last("class6_science", 1, "learn"), listOf(maths, sci), day).steps[1])
    }

    @Test fun aChapterDueForReviewIsReviewedFirst() {
        val kv = MapKeyValue(); val day = java.time.LocalDate.of(2026, 12, 19)
        // science 1 answered wrong two days ago: due; maths 2 answered right today: not due
        Review.Store(kv).answered("class6_science:c6sci_01_01", Review.Grade.AGAIN, day.toEpochDay() - 2, chapter = 1)
        Review.Store(kv).answered("class6_maths:c6mat_02_01", Review.Grade.GOOD, day.toEpochDay(), chapter = 2)
        val p = TodayPlan.today(kv, ProfileStore.Last("class6_maths", 2, "practice"), listOf(maths, sci), day)
        assertEquals(Step(Kind.REVIEW, "class6_science", 1), p.steps[0])
        assertEquals(Step(Kind.LEARN, "class6_maths", 2), p.steps[1])   // maths has no chapter after 2: learned again
    }
}
