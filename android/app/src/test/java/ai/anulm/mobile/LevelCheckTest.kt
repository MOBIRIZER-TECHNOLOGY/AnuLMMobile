package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LevelCheckTest {
    private val items = LevelCheck.parse(File("src/main/assets/level_maths_v1.json").readText())

    /** Runs the check for a child who knows everything up to [knows] (and nothing above). */
    private fun run(classNo: Int, knows: Int): Pair<LevelCheck.Result, Int> {
        var s = LevelCheck.start(classNo); var n = 0
        while (true) {
            val q = LevelCheck.next(items, s) ?: break
            s = LevelCheck.answer(s, q, if (q.level <= knows) q.answer else "wrong"); n++
        }
        return LevelCheck.result(items, s) to n
    }

    @Test fun listHasThreeQuestionsPerLevelWithTheAnswerAmongTheOptions() {
        for (l in 2..6) assertEquals(3, items.count { it.level == l })
        assertTrue(items.all { it.answer in it.options })
    }

    @Test fun classSixStartsAtLevelFour() = assertEquals(4, LevelCheck.start(6).level)

    @Test fun findsTheRealLevel() {
        assertEquals(3, run(6, knows = 3).first.level)
        assertEquals(6, run(6, knows = 6).first.level)
        assertEquals(1, run(6, knows = 1).first.level)
        assertEquals(4, run(6, knows = 4).first.level)
    }

    @Test fun shortCheck() = assertTrue(run(6, knows = 3).second <= 8)

    @Test fun firstMissedSkillIsReported() {
        val r = run(6, knows = 3).first
        assertEquals("गुणा|Multiplying", r.missedSkill)
        assertNull(run(6, knows = 6).first.missedSkill)
    }

    /** As the ear wrote अनु's voice (20 Dec 2026): another spelling of one choice is that choice, a likeness is not. */
    @Test fun anotherSpellingIsTheSameChoice() {
        fun heard(said: String, vararg o: String) = LevelCheck.heard(LevelCheck.Item("s", 0, "", "", "", "", o.toList(), ""), said)
        for ((said, want) in listOf("उत्तर जवाहर लाल नेहरू है" to "जवाहरलाल नेहरू", "उत्तर भीमराव आम्बेडकर है" to "भीमराव आंबेडकर", "उत्तर सावित्री बाई फुले हैं" to "सावित्रीबाई फुले", "उत्तर छता है" to "छत्ता", "उत्तर बर्गद है" to "बरगद", "उत्तर कुत्ता घर है" to "कुत्ताघर"))
            assertEquals(said, want, heard(said, want, "सरदार पटेल", "घोंसला"))
        for (said in listOf("उत्तर बल हैं", "उत्तर जला है", "उत्तर है", "उत्तर बाग है")) assertNull(said, heard(said, "बिल", "जाला", "बाघ"))
    }
}
