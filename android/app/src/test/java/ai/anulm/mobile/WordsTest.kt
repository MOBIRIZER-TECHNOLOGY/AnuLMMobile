package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class WordsTest {
    private val units = Words.parse(File("src/main/assets/words_en_v1.json").readText())

    @Test fun bundledListIsTenUnitsOfEightDistinctWords() {
        assertEquals(10, units.size)
        for (u in units) {
            assertEquals(u.id, 8, u.words.size)
            assertEquals(u.id, 8, u.words.map { it.en }.toSet().size)
            assertEquals(u.id, 8, u.words.map { it.hi }.toSet().size)
            assertTrue(u.id, u.words.all { it.exEn.isNotBlank() && it.exHi.isNotBlank() })
        }
    }

    @Test fun quizAsksEveryWordOnceWithTheRightAnswerAmongThree() {
        val u = units.first()
        val q = Words.quiz(u, seed = 7)
        assertEquals(u.words.toSet(), q.map { it.word }.toSet())
        for (x in q) {
            assertEquals(3, x.choices.toSet().size)
            assertEquals(if (x.toEnglish) x.word.en else x.word.hi, x.choices[x.answer])
        }
        assertTrue(q.any { it.toEnglish } && q.any { !it.toEnglish })
        assertEquals(q, Words.quiz(u, seed = 7))                   // same seed, same quiz
    }

    @Test fun starsAndBestAreKept() {
        assertEquals(3, Words.stars(8, 8)); assertEquals(2, Words.stars(6, 8)); assertEquals(1, Words.stars(2, 8))
        val p = Words.Progress(MapKeyValue())
        assertTrue(p.finished("family", 2))
        assertFalse(p.finished("family", 1))                         // a worse run keeps the best
        assertTrue(p.finished("family", 3))
        assertEquals(3, p.total(units))
    }

    @Test fun wordOfTheDayChangesDaily() {
        val d = LocalDate.of(2026, 12, 18)
        assertEquals(Words.ofTheDay(units, d), Words.ofTheDay(units, d))
        assertTrue(Words.ofTheDay(units, d) != Words.ofTheDay(units, d.plusDays(1)))
    }
}
