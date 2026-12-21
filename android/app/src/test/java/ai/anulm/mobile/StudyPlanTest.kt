package ai.anulm.mobile

import ai.anulm.mobile.StudyPlan.Ch
import ai.anulm.mobile.StudyPlan.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StudyPlanTest {
    private val chs = listOf(
        Ch("sci", "विज्ञान", 1, "a", done = 1f, practised = true),
        Ch("sci", "विज्ञान", 2, "b", done = 0.25f, weak = true),
        Ch("mat", "गणित", 1, "c", done = 0f),
        Ch("mat", "गणित", 2, "d", done = 1f),
    )
    private val mon = LocalDate.of(2026, 12, 21)

    @Test fun hardSubjectAndWeakChaptersComeFirst() {
        assertEquals(listOf("mat:1", "mat:2", "sci:2", "sci:1"), StudyPlan.order(chs, "mat").map { "${it.packId}:${it.no}" })
        assertEquals("sci:2", StudyPlan.order(chs, null).first().let { "${it.packId}:${it.no}" })
    }

    @Test fun minutesSetTasksPerDayPlusOneWordTopic() {
        val p = StudyPlan.make(chs, null, 20, false, listOf("परिवार", "रंग"), mon)
        assertEquals(7, p.size)
        assertEquals(3, p[0].tasks.size)                                  // 2 study tasks + words
        assertEquals(Kind.WORDS, p[0].tasks.last().kind)
        assertEquals("रंग", p[1].tasks.last().words)
        assertEquals(2, StudyPlan.make(chs, null, 10, false, listOf("x"), mon)[0].tasks.size)
    }

    @Test fun aWeakChapterIsLearntThenPractised() {
        val p = StudyPlan.make(chs, null, 30, false, emptyList(), mon)
        assertEquals(listOf(Kind.LEARN, Kind.PRACTICE), p[0].tasks.take(2).map { it.kind })
    }

    @Test fun textHasOneLinePerDay() {
        val t = StudyPlan.text(StudyPlan.make(chs, "sci", 10, true, listOf("परिवार"), mon), hi = true)
        assertEquals(7, t.lines().size)
        assertTrue(t.lines()[0], t.lines()[0].startsWith("आज (सोम): सीखो विज्ञान अध्याय 2"))
        assertTrue(t.lines()[1], t.lines()[1].startsWith("कल (मंगल): "))
        assertTrue(t.lines()[2], t.lines()[2].startsWith("बुध: "))
    }

    @Test fun theHardSubjectLeadsEachDayAndOthersFollow() {
        val p = StudyPlan.make(chs, "mat", 20, false, emptyList(), mon)
        assertTrue(p.all { it.tasks[0].ch!!.packId == "mat" })
        assertTrue(p.all { it.tasks[1].ch!!.packId == "sci" })
    }

    @Test fun basicsBelowClassLevelComeFirstEachDay() {
        val p = StudyPlan.make(chs, null, 10, false, listOf("x"), mon, foundation = "भाग")
        assertTrue(p.all { it.tasks[0].kind == Kind.FOUNDATION })
        assertTrue(StudyPlan.text(p, hi = true).lines()[0].contains("बुनियाद: भाग"))
    }

    @Test fun savedForTheHomeCardDayByDay() {
        val p = StudyPlan.make(chs, "sci", 20, false, listOf("परिवार"), mon)
        val saved = StudyPlan.encode(p)
        // chapter tasks only (words and basics are not lessons)
        assertEquals(p[1].tasks.filter { it.ch != null }.map { Triple(it.kind, it.ch!!.packId, it.ch.no) }, StudyPlan.tasksOn(saved, mon.plusDays(1)))
        assertTrue(StudyPlan.tasksOn(saved, mon.plusDays(7)).isEmpty())
        assertTrue(StudyPlan.tasksOn(null, mon).isEmpty() && StudyPlan.tasksOn("junk", mon).isEmpty())
    }

    /** The kept copy is read on later days: no "आज"/"कल" in it, only the weekdays (the plan as saved and as shown). */
    @Test fun keptPlanNamesWeekdaysOnly() {
        assertEquals("शनि: सीखो विज्ञान अध्याय 2; रवि: शब्द: शरीर; सोम: सीखो गणित अध्याय 1",
            StudyPlan.undated("आज (शनि): सीखो विज्ञान अध्याय 2; कल (रवि): शब्द: शरीर; सोम: सीखो गणित अध्याय 1"))
        assertEquals("Sat: Learn Science Ch 2\nSun: Words: Body", StudyPlan.undated("Today (Sat): Learn Science Ch 2\nTomorrow (Sun): Words: Body"))
        val text = StudyPlan.text(StudyPlan.make(chs, null, 20, false, listOf("x"), mon), hi = true)
        assertTrue(text.startsWith("आज (सोम)"))
        assertTrue(StudyPlan.undated(text).let { it.startsWith("सोम: ") && "आज" !in it && "कल" !in it })
    }

    @Test fun noChaptersNoPlan() = assertTrue(StudyPlan.make(emptyList(), null, 20, false, listOf("x"), mon).isEmpty())
}
