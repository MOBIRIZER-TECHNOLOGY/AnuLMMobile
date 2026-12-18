package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Test

/** Found on the OPPO with v17 (18 Dec): "2/5 और 1/5 को जोड़ो" answered "2/5 = 2/5 (0.4)". */
class CalcWordsTest {
    private fun ask(q: String) = Calc.solve(q) ?: Calc.solve(Agent.wordsToOps(Spoken.spoken(q)))

    @Test fun hindiAddOfTwoFractions() = assertEquals("2/5 + 1/5 = 3/5 (0.6)", ask("2/5 और 1/5 को जोड़ो"))
    @Test fun hindiAddWithTheOtherNuktaSpelling() = assertEquals("3 + 4 = 7", ask("3 और 4 को जो\u095Cो"))
    @Test fun englishAdd() = assertEquals("1/2 + 1/4 = 3/4 (0.75)", ask("add 1/2 and 1/4"))
    @Test fun hindiSubtract() = assertEquals("9 - 4 = 5", ask("9 में से 4 घटाओ"))
    @Test fun englishSubtractReadsFromRight() = assertEquals("9 - 4 = 5", ask("subtract 4 from 9"))
    @Test fun aSumWrittenOutStillWorks() = assertEquals("1/2 + 1/8 = 5/8 (0.625)", ask("1/2 + 1/8"))
    @Test fun aLoneDivisionStillWorks() = assertEquals("10/4 = 5/2 (2.5)", ask("10/4"))
}
