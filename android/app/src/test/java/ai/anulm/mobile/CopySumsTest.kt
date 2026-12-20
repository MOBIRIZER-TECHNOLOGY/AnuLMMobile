package ai.anulm.mobile

import ai.anulm.mobile.CopyCheck.Mark.RIGHT
import ai.anulm.mobile.CopyCheck.Mark.UNCLEAR
import ai.anulm.mobile.CopyCheck.Mark.WRONG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CopySumsTest {
    private fun w(t: String, left: Int, top: Int, conf: Float = 0.95f) = Ocr.Line(t, top, left, 40, conf, t.length * 24)
    private fun rows(vararg t: String, conf: Float = 0.95f) = t.mapIndexed { i, s -> w(s, 60, 100 + i * 80, conf) }
    private fun show(s: List<CopySums.Sum>) = s.map { it.text to it.mark }

    @Test fun sumsOnLinesNeedNoQuestion() {
        val s = CopySums.check(rows("47 + 38 = 85", "62 - 27 = 45", "७ × ८ = ५६", "56 ÷ 8 = 7", "रोल नंबर 12"), emptyList())
        assertEquals(listOf("47 + 38 = 85" to RIGHT, "62 - 27 = 45" to WRONG, "7 × 8 = 56" to RIGHT, "56 ÷ 8 = 7" to RIGHT), show(s))
        assertEquals(CopySums.Slip.BORROW, s[1].slip)
    }

    /** Two sums side by side in columns: the reader mixes their rows, the places on the page tell them apart. */
    @Test fun sumsInColumnsSideBySide() {
        val words = listOf(w("47", 100, 100), w("62", 400, 102), w("+", 50, 160), w("38", 100, 158), w("-27", 376, 160), w("75", 100, 240), w("35", 400, 238))
        val s = CopySums.check(emptyList(), words)
        assertEquals(listOf("47 + 38 = 75" to WRONG, "62 - 27 = 35" to RIGHT), show(s).sortedBy { it.first })
        assertEquals(CopySums.Slip.CARRY, s.first { it.mark == WRONG }.slip)
    }

    @Test fun threeNumbersAndDigitsWrittenApart() {
        val words = listOf(w("120", 100, 100), w("+ 45", 76, 160), w("+ 30", 76, 220), w("1", 100, 300), w("9", 130, 300), w("5", 160, 300))
        assertEquals(listOf("120 + 45 + 30 = 195" to RIGHT), show(CopySums.check(emptyList(), words)))
    }

    @Test fun anUnsureReadingIsNeverCalledWrong() {
        assertEquals(listOf(UNCLEAR), CopySums.check(rows("47 + 38 = 35", conf = 0.5f), emptyList()).map { it.mark })
        assertEquals(listOf("45 + 10 = 56" to UNCLEAR), show(CopySums.check(rows("4S + 10 = 56"), emptyList())))
        assertEquals(listOf("45 + 10 = 55" to RIGHT), show(CopySums.check(rows("4S + 1O = 55"), emptyList())))
    }

    @Test fun aDigitEasilyMisreadGetsTheBenefitOfTheDoubt() {
        // 38 read as 33 makes it false; "75" for 85 is no misread of one digit, so the child's carry is what is missing
        assertEquals(listOf(UNCLEAR, WRONG), CopySums.check(rows("47 + 33 = 85", "47 + 38 = 75", conf = 0.7f), emptyList()).map { it.mark })
        // a lost digit and a ÷ read as +: no slip a child makes, so unclear when faint, wrong when read surely
        assertEquals(listOf(UNCLEAR, UNCLEAR), CopySums.check(rows("47 + 38 = 5", "56 + 8 = 6", conf = 0.7f), emptyList()).map { it.mark })
        assertEquals(listOf(WRONG, WRONG), CopySums.check(rows("47 + 38 = 5", "56 + 8 = 6"), emptyList()).map { it.mark })
        assertEquals(listOf("47 + 38 = 85" to RIGHT), show(CopySums.check(rows("47 + 3৪ = ৪5"), emptyList())))
    }

    /** The photo lost the sign of a column: the one that makes it true is meant; with none, it is only shown. */
    @Test fun aColumnWithItsSignLost() {
        fun col(vararg t: String) = t.mapIndexed { i, s -> w(s, 200 - s.length * 24, 100 + i * 90) }
        assertEquals(listOf("62 - 27 = 35" to RIGHT), show(CopySums.check(emptyList(), col("62", "27", "35"))))
        assertEquals(listOf("62 □ 27 = 45" to UNCLEAR), show(CopySums.check(emptyList(), col("62", "27", "45"))))
        assertTrue(CopySums.check(emptyList(), col("12", "27", "35", "44", "51")).isEmpty())   // a list of numbers
    }

    @Test fun slipsAreNamed() {
        assertEquals(CopySums.Slip.CARRY, CopySums.slip(47, '+', 38, 75))
        assertEquals(CopySums.Slip.CARRY, CopySums.slip(47, '+', 38, 715))
        assertEquals(CopySums.Slip.BORROW, CopySums.slip(62, '-', 27, 45))
        assertEquals(CopySums.Slip.SIGN, CopySums.slip(62, '-', 27, 89))
        assertEquals(CopySums.Slip.TABLE, CopySums.slip(7, '×', 8, 49))
        assertEquals(CopySums.Slip.OTHER, CopySums.slip(47, '+', 38, 91))
    }

    @Test fun theReportHintsButNeverTellsTheAnswer() {
        val s = CopySums.check(rows("47 + 38 = 75", "20 + 5 = 25"), emptyList())
        for (hi in listOf(true, false)) for (t in listOf(CopySums.report(s, hi), CopySums.spoken(s, hi))) assertFalse(t, "85" in t)
        assertTrue(CopySums.report(s, true).startsWith("अच्छी कोशिश! 2 में से 1 सवाल सही।"))
        assertEquals("शाबाश! सारे 1 सवाल सही हैं।", CopySums.spoken(s.filter { it.mark == RIGHT }, true))
    }

    @Test fun otherPagesGiveNoSums() {
        assertTrue(CopySums.check(rows("पौधे अपना खाना बनाते हैं।", "2x + 3 = 11", "x = 4"), rows("15", "अगस्त", "1947")).isEmpty())
        assertEquals("2x + 3 = 11", CopySums.equation(rows("हल करो", "2x + 3 = 11", "2x = 8")))
        assertEquals(null, CopySums.equation(rows("47 + 38 = 85")))
        assertEquals(null, CopySums.equation(rows("47 + 3 = S")))
    }
}
