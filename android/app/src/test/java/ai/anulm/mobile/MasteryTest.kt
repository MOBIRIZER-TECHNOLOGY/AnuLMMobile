package ai.anulm.mobile

import ai.anulm.mobile.Mastery.Level
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MasteryTest {
    private fun after(vararg r: Boolean) = r.fold(Mastery.Skill()) { s, x -> Mastery.update(s, x) }

    @Test fun newUntilAnswered() = assertEquals(Level.NEW, Mastery.Skill().level)

    @Test fun threeRightInARowIsStrong() {
        assertEquals(Level.LEARNING, after(true, true).level)
        assertEquals(Level.STRONG, after(true, true, true).level)
    }

    @Test fun aMissResetsTheRun() {
        val s = after(true, true, false, true)
        assertEquals(1, s.run)
        assertTrue(s.level != Level.STRONG)
    }

    @Test fun twoMissesIsWeak() = assertEquals(Level.WEAK, after(false, false).level)

    @Test fun rightAnswersRaiseTheEstimate() {
        assertTrue(after(true).p > Mastery.P_INIT)
        assertTrue(after(false).p < after(true).p)
    }

    @Test fun storeKeepsSkillsAndForgets() {
        val st = Mastery.Store(MapKeyValue())
        st.answered("class6_maths:c1", true); st.answered("class6_maths:c1", true); st.answered("words:family", false)
        assertEquals(listOf("class6_maths:c1", "words:family"), st.ids())
        assertEquals(2, st.get("class6_maths:c1").run)
        st.forget("words:family")
        assertEquals(listOf("class6_maths:c1"), st.ids())
        st.forget(null)
        assertTrue(st.all().isEmpty())
    }
}
