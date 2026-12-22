package ai.anulm.mobile

import ai.anulm.mobile.Doubt.of
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The doubt flow's code (Doubt.kt): exact sums, the child's answers, named mistakes, hints that hide the result, a new sum. */
class DoubtTest {
    private fun sum(e: String) = Doubt.parse(e)!!

    @Test fun sumsAreReadAndWorkedExactly() {
        assertEquals(of(5, 6), sum("1/2 + 1/3").value)
        assertEquals(of(15, 8), sum("3/4 ÷ 2/5").value)
        assertEquals(of(12), sum("84 / 7").value)
        assertEquals(of(92), sum("23 x 4").value)
        assertEquals(of(224), sum("502 - 278").value)
        assertEquals("1/2 + 1/3", sum("1/2+1/3").shown)
        assertNull(Doubt.parse("84/7"))                 // a fraction alone is no sum
        assertNull(Doubt.parse("2 + 3 + 4"))
        assertNull(Doubt.parse("5 ÷ 0"))
    }

    @Test fun theCalculatorDividesFractionsRight() {
        assertEquals("3/4 ÷ 2/5 = 15/8 (1.875)", Calc.solve("3/4 ÷ 2/5"))
        assertEquals("1/2 + 1/3 = 5/6 (0.8333)", Calc.solve("1/2 + 1/3"))
        assertEquals("84 / 7 = 12", Calc.solve("84 / 7"))
    }

    @Test fun whatTheChildTypes() {
        assertEquals(of(5, 6), Doubt.read("5/6"))
        assertEquals(of(5, 6), Doubt.read("10/12"))
        assertEquals(of(1, 2), Doubt.read("0.5"))
        assertEquals(of(3, 2), Doubt.read("1 1/2"))
        assertEquals(of(5, 6), Doubt.read("५/६"))
        assertEquals(of(5, 6), Doubt.read("3/6 + 2/6"))
        assertEquals(of(5, 6), Doubt.read("3/6 + 2/6 = 5/6"))
        assertNull(Doubt.read("पता नहीं"))
        assertTrue(Doubt.isWork("3/6 + 2/6"))
        assertFalse(Doubt.isWork("3/6 + 2/6 = 5/6"))
        assertFalse(Doubt.isWork("5/6"))
        assertEquals("5/6", Doubt.notLowest("10/12"))
        assertNull(Doubt.notLowest("5/6"))
        assertEquals(of(85, 4), Doubt.remainder(sum("85 ÷ 4"), "21 शेष 1"))
    }

    @Test fun commonMistakesAreNamed() {
        val half = sum("1/2 + 1/3")
        assertTrue(Doubt.mistake(half, of(2, 5), true)!!.contains("नीचे-नीचे"))       // the doc's 2/5
        assertTrue(Doubt.mistake(sum("3/4 - 1/2"), of(2, 2), true)!!.contains("घटा"))
        assertTrue(Doubt.mistake(sum("3/4 ÷ 2/5"), of(6, 20), true)!!.contains("उलटो"))
        assertTrue(Doubt.mistake(sum("47 + 38"), of(75), true)!!.contains("हासिल"))      // no carry
        assertTrue(Doubt.mistake(sum("52 - 38"), of(26), true)!!.contains("उधार"))       // 8-2, 5-3: no borrow
        assertTrue(Doubt.mistake(sum("23 × 14"), of(115), true)!!.contains("0"))        // 92 + 23: the tens not moved
        assertTrue(Doubt.mistake(sum("84 ÷ 7"), of(77), true)!!.contains("घटा"))
        assertNull(Doubt.mistake(half, of(7, 9), true))
    }

    @Test fun hintsNeverGiveTheResult() {
        for (e in listOf("1/2 + 1/3", "3/4 - 1/2", "2/3 × 3/5", "3/4 ÷ 2/5", "47 + 38", "52 - 38", "23 × 14", "7 × 8", "84 ÷ 7", "2/7 + 3/7"))
            for (hi in listOf(true, false)) {
                val s = sum(e); val r = s.value.toString()
                for (h in listOf(Doubt.firstHint(s, hi), Doubt.nextHint(s, hi)))
                    assertFalse("$e: $h", Regex("""(?<![\d/])${Regex.escape(r)}(?![\d/])""").containsMatchIn(h))
            }
    }

    @Test fun aNewSumOfTheSameKind() {
        for (e in listOf("1/2 + 1/3", "2/7 + 3/7", "3/4 - 1/2", "47 + 38", "52 - 38", "23 × 14", "84 ÷ 7", "85 ÷ 4", "3/4 ÷ 2/5"))
            for (seed in 1L..20L) {
                val s = sum(e); val c = Doubt.similar(s, seed)
                assertNotEquals(e, s, c)
                assertEquals(e, s.op, c.op)
                assertEquals(e, s.fractions, c.fractions)
                assertTrue("$e → ${c.shown}", c.value.n > 0)
                if (s.op == '÷' && !s.fractions) assertEquals(e, s.an % s.bn == 0L, c.an % c.bn == 0L)
                assertNotNull(Doubt.parse(c.shown.replace('−', '-')))
                if (s.fractions) assertTrue("$e → ${c.shown}", maxOf(c.ad, c.bd) <= 10 && of(c.an, c.ad).d == c.ad && of(c.bn, c.bd).d == c.bd)
            }
    }

    @Test fun workedOutAsInACopy() {
        assertEquals("1/2 + 1/3 = 3/6 + 2/6 = 5/6", Doubt.worked(sum("1/2 + 1/3"), true))
        assertEquals("3/4 ÷ 2/5 = 3/4 × 5/2 = 15/8", Doubt.worked(sum("3/4 ÷ 2/5"), true))
        assertTrue(Doubt.worked(sum("47 + 38"), true).startsWith("47 + 38 = 85\nइकाई: 7 + 8 = 15, लिखो 5, हासिल 1"))
        assertTrue(Doubt.worked(sum("52 - 38"), true).contains("इकाई: 12 − 8 = 4 (1 उधार लिया)"))
        assertEquals("84 ÷ 7 = 12, क्योंकि 7 × 12 = 84", Doubt.worked(sum("84 ÷ 7"), true))
    }

    @Test fun theTutorTakesADoubtSumOnlyWhenAsked() {
        assertNotNull(HintFirst.forCalc("1/2 + 1/3 = 5/6 (0.8333)", hi = true, doubt = true)!!.sum)
        assertNull(HintFirst.forCalc("1/2 + 1/3 = 5/6 (0.8333)", hi = true)!!.sum)
        assertNull(HintFirst.forCalc("20% × 50 = 10", hi = true, doubt = true)!!.sum)   // a per cent stays with the old hint
    }

    @Test fun wrongOptionsAreCommonMistakes() {
        for (e in listOf("1/2 + 1/3", "3/4 - 1/2", "2/3 × 3/5", "3/4 ÷ 2/5", "47 + 38", "52 - 38", "23 × 14", "84 ÷ 7", "7 - 6"))
            Doubt.wrongAnswers(sum(e)).let { w -> assertEquals(e, 2, w.size); assertTrue(e, sum(e).value !in w) }
        assertTrue(of(2, 5) in Doubt.wrongAnswers(sum("1/2 + 1/3")))
    }

    @Test fun aDoubtComesBackTheNextDayAndThreeDaysAfterARightOne() {
        val kv = object : KeyValue { val m = HashMap<String, String>()
            override fun getString(k: String) = m[k]; override fun putString(k: String, v: String?) { if (v == null) m.remove(k) else m[k] = v } }
        DoubtReturn.add(kv, sum("1/2 + 1/3"), 100)
        assertNull(DoubtReturn.due(kv, 100))
        val d = DoubtReturn.due(kv, 101)!!
        assertEquals("1/2 + 1/3", d.sum.shown)
        DoubtReturn.answered(kv, d, right = true, today = 101)
        assertNull(DoubtReturn.due(kv, 103))
        val d2 = DoubtReturn.due(kv, 104)!!
        assertEquals(2, d2.round)
        DoubtReturn.answered(kv, d2, right = false, today = 104)
        assertEquals(1, DoubtReturn.due(kv, 105)!!.round)
        DoubtReturn.answered(kv, DoubtReturn.due(kv, 105)!!, true, 105); DoubtReturn.answered(kv, DoubtReturn.due(kv, 108)!!, true, 108)
        assertNull(DoubtReturn.due(kv, 400))
        DoubtReturn.add(kv, sum("52 - 38"), 200)
        assertEquals("52 − 38", DoubtReturn.due(kv, 201)!!.sum.shown)
    }

    /** "3 मिनट और खेलें?": the guess's "bigger or smaller" is the sums' own, and the two questions each have the right answer once. */
    @Test fun playAfterADoubt() {
        for (q in listOf("1/2 + 1/3", "3/4 - 1/6", "2/3 × 3/5", "1/2 ÷ 1/4", "47 + 38", "52 - 38", "5 - 4", "23 × 4", "84 ÷ 7")) {
            val s = sum(q)
            val g = DoubtPlay.guess(s)
            val (a, b) = s.value to g.changed.value
            assertNotEquals(q, a, b)
            assertEquals(q, b.n * a.d > a.n * b.d, g.bigger)
            assertTrue(q, b.n >= 0)
            val opts = DoubtPlay.options(s, 7)
            assertEquals(q, 3, opts.toSet().size)
            assertEquals(q, 1, opts.count { it == s.value })
        }
        assertFalse("more pieces of the roti: smaller", DoubtPlay.guess(sum("1/2 + 1/3")).bigger)
        val qs = DoubtPlay.questions(sum("1/2 + 1/3"), listOf(sum("52 - 38"), sum("1/2 + 1/3")), 5)
        assertEquals(2, qs.size)
        assertEquals('+', qs[0].op); assertTrue(qs[0].fractions)
        assertEquals("the older doubt's kind", '-', qs[1].op); assertFalse(qs[1].fractions)
    }
}
