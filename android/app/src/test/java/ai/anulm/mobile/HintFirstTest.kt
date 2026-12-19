package ai.anulm.mobile

import ai.anulm.mobile.HintFirst.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HintFirstTest {
    private val t = HintFirst.forCalc("2/5 + 1/5 = 3/5 (0.6)", hi = true)!!

    @Test fun fractionSumGetsADenominatorHintThatHidesTheResult() {
        assertEquals(0.6, t.value, 1e-9)
        assertTrue(t.hint.contains("हर एक ही है"))
        assertFalse(t.hint.contains("3/5"))
    }

    @Test fun differentDenominatorsAskForTheLcm() =
        assertTrue(HintFirst.forCalc("1/2 + 1/4 = 3/4 (0.75)", hi = false)!!.hint.contains("LCM of 2 and 4"))

    @Test fun rightWrongAndRevealAfterTwoTries() {
        assertEquals(Verdict.RIGHT, HintFirst.check(t, "3/5"))
        assertEquals(Verdict.RIGHT, HintFirst.check(t, "0.6"))
        assertEquals(Verdict.RIGHT, HintFirst.check(t, "३/५"))
        assertEquals(Verdict.WRONG, HintFirst.check(t, "3/10"))
        assertEquals(Verdict.REVEAL, HintFirst.check(t.copy(tries = 1), "3/10"))
    }

    @Test fun aWordIsNotATry() = assertNull(HintFirst.check(t, "photosynthesis kya hai"))

    @Test fun wholeNumberSums() {
        val s = HintFirst.forCalc("9 - 4 = 5", hi = true)!!
        assertEquals(5.0, s.value, 1e-9)
        assertTrue(s.hint.contains("उधार"))
        assertNull(HintFirst.forCalc("नई दिल्ली", hi = true))
    }
}
