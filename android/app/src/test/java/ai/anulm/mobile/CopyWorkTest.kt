package ai.anulm.mobile

import ai.anulm.mobile.CopyCheck.Mark
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CopyWorkTest {
    private fun skill(id: String) = Basics.skill(id)!!
    private val sum = Regex("""\d+ [+\-×÷] \d+""")

    @Test fun halfTheSumsAreOfTheSkillToMakeStrong() {
        repeat(50) { i ->
            val a = CopyWork.make(skill("tables"), listOf(skill("place"), skill("add"), skill("sub")), Random(i))
            assertEquals(CopyWork.COUNT, a.toSet().size); assertTrue("$a", a.all(sum::matches))
            assertEquals(4, a.count { '×' in it }); assertTrue("$a", a.takeLast(4).all { '×' in it })
        }
    }

    @Test fun aSkillThatIsNotWrittenAsASumIsLeftOut() {
        assertTrue(CopyWork.make(skill("frac"), listOf(skill("lcm"), skill("div")), Random(1)).all { '÷' in it })
        assertTrue(CopyWork.make(null, emptyList(), Random(1)).all { '+' in it })
    }

    private fun line(t: String, top: Int) = Ocr.Line(t, top, 10, 40, 0.95f, 300)
    private fun page(vararg t: String) = t.mapIndexed { i, x -> line(x, 100 * i) }.let { CopySums.check(it, emptyList()) }

    @Test fun eachSumIsFoundByItself() {
        val r = CopyWork.match(listOf("47 + 38", "52 - 18", "6 × 7", "12 + 11"), page("1) 47 + 38 = 75", "3) 6 x 7 = 42", "2) 52 - 18 = 34", "99 + 1 = 100"))
        assertEquals(listOf(Mark.WRONG, Mark.RIGHT, Mark.RIGHT, Mark.UNCLEAR), r.map { it.mark })
        assertEquals(CopySums.Slip.CARRY, r[0].sum!!.slip); assertNull(r[3].sum)
    }

    /** What the reader gave for a page in a slanting hand (20 Dec 2026); the sixth answer is made the one a forgotten borrow gives. */
    @Test fun aSumReadALittleWrongIsStillFound() {
        val asks = listOf("63 + 22", "46 + 51", "47 - 14", "19 + 73", "48 + 49", "64 - 36", "86 - 37", "12 × 2")
        val read = listOf("1) 63 +22= 85" to 0.66f, "2) 46 t 51 = 10}" to 0.63f, "3) 47 -14 =33" to 0.71f, "4) 19 + j3 =9" to 0.52f, "5) 48 t 49 =97" to 0.57f,
            "6) 64- 36 = 38" to 0.63f, ") 26-37 = 49" to 0.5f).mapIndexed { i, (t, c) -> Ocr.Line(t, 100 * i, 10, 40, c, 300) }
        val r = CopyWork.match(asks, CopySums.check(read, emptyList()), read)
        assertEquals(listOf(Mark.RIGHT, Mark.UNCLEAR, Mark.RIGHT, Mark.UNCLEAR, Mark.RIGHT, Mark.WRONG, Mark.RIGHT, Mark.UNCLEAR), r.map { it.mark })
        assertEquals(CopySums.Slip.BORROW, r[5].sum!!.slip)
    }

    @Test fun aLineThatCouldBeTwoSumsIsNotGuessed() {
        val l = listOf(line("46 + 5 = 97", 0))
        assertTrue(CopyWork.match(listOf("46 + 51", "46 + 57"), CopySums.check(l, emptyList()), l).all { it.mark == Mark.UNCLEAR })
    }

    @Test fun aSecondPhotoKeepsWhatWasRead() {
        val a = listOf("47 + 38", "6 × 7"); val one = CopyWork.match(a, page("47 + 38 = 75")); val two = CopyWork.match(a, page("6 x 7 = 42"))
        assertEquals(listOf(Mark.WRONG, Mark.RIGHT), CopyWork.merge(one, two).map { it.mark })
        assertEquals(Mark.RIGHT, CopyWork.merge(one, CopyWork.match(a, page("47 + 38 = 85")))[0].mark)
    }

    @Test fun theSumDoneAgainCounts() = assertEquals(Mark.RIGHT, CopyWork.match(listOf("47 + 38"), page("47 + 38 = 75", "47 + 38 = 85")).single().mark)

    @Test fun theSumsStayUntilNewOnes() {
        val kv = MapKeyValue(); assertTrue(CopyWork.Store(kv).asks.isEmpty())
        CopyWork.Store(kv).asks = listOf("47 + 38", "6 × 7"); assertEquals(listOf("47 + 38", "6 × 7"), CopyWork.Store(kv).asks)
    }
}
