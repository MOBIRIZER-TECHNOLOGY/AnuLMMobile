package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HintLadderTest {
    private fun step(type: String, answer: String, accept: List<List<String>> = listOf(listOf(answer)), options: List<String> = emptyList(), lang: String = "en") =
        Learn.Step("s", 1, "Ch", lang, 1, "c", "bit", type, "q ____", options, answer, accept, "HINT.", "WHY.")

    @Test fun firstLetterKeepsMatrasAndHalfLetters() {
        assertEquals("प्र", HintLadder.firstLetter("प्रतिकर्षण"))
        assertEquals("क्षे", HintLadder.firstLetter("क्षेत्र"))
        assertEquals("चि", HintLadder.firstLetter("चित्र"))
        assertEquals("W", HintLadder.firstLetter("Water"))
    }

    @Test fun aWordGetsItsFirstLetterBeforeTheAnswer() {
        var l = Lesson("p", "T", "hi", 1, "Ch", listOf(step("blank", "प्रतिकर्षण", lang = "hi")))
        l = l.answer("आकर्षण"); assertEquals(Lesson.Kind.RETRY, l.feedback!!.kind); assertTrue(l.feedback!!.text.contains("HINT."))
        l = l.answer("खिंचाव"); assertEquals(Lesson.Kind.RETRY, l.feedback!!.kind); assertTrue(l.feedback!!.text.contains("\"प्र\" से शुरू"))
        assertFalse(l.feedback!!.text.contains("प्रतिकर्षण"))                // the clue never gives the word away
        l = l.answer("धक्का"); assertEquals(Lesson.Kind.REVEAL, l.feedback!!.kind); assertTrue(l.feedback!!.text.contains("प्रतिकर्षण"))
        assertEquals(listOf(0), l.results)
    }

    @Test fun aNumberGetsBiggerOrSmaller() {
        var l = Lesson("p", "T", "en", 1, "Ch", listOf(step("short", "48")))
        l = l.answer("40"); l = l.answer("50")
        assertTrue(l.feedback!!.text.contains("too big"))
        l = l.answer("48"); assertEquals(Lesson.Kind.RIGHT, l.feedback!!.kind); assertEquals(listOf(2), l.results)   // right at the third try: a star
    }

    @Test fun aLongAnswerGetsOneWordItMustHave() {
        val s = step("short", "Ramu has three goats", accept = listOf(listOf("Ramu"), listOf("three", "3"), listOf("goats")))
        assertEquals("Your answer must have \"Ramu\" in it. Now write it all.", HintLadder.clue(s, "x", emptyList(), "en"))
    }

    @Test fun choicesAreCrossedOutWhileTwoAreLeft() {
        val four = step("mcq", "Water", options = listOf("Sand", "Water", "Oil", "Salt"))
        var l = Lesson("p", "T", "en", 1, "Ch", listOf(four))
        l = l.answer("Sand"); assertEquals(Lesson.Kind.RETRY, l.feedback!!.kind); assertEquals(listOf("Sand"), l.struck)
        l = l.answer("Oil"); assertEquals(Lesson.Kind.RETRY, l.feedback!!.kind); assertEquals(listOf("Sand", "Oil"), l.struck)
        l = l.answer("Salt"); assertEquals(Lesson.Kind.REVEAL, l.feedback!!.kind)
        assertTrue(l.next().struck.isEmpty())                                  // the next step starts clean
        // three choices: after two wrong ones only the answer is left, so the second wrong try shows it
        var t = Lesson("p", "T", "en", 1, "Ch", listOf(step("mcq", "Water", options = listOf("Sand", "Water", "Oil"))))
        t = t.answer("Sand"); t = t.answer("Oil"); assertEquals(Lesson.Kind.REVEAL, t.feedback!!.kind)
        // two choices: no second try at all (the one left is the answer)
        var two = Lesson("p", "T", "en", 1, "Ch", listOf(step("mcq", "Yes", options = listOf("Yes", "No"))))
        two = two.answer("No"); assertEquals(Lesson.Kind.REVEAL, two.feedback!!.kind)
    }

    @Test fun noClueForAOneLetterAnswer() {
        assertNull(HintLadder.clue(step("blank", "a"), "b", emptyList(), "en"))
    }

    /** "दो घंटे" (accepted as "दो" or "2"): "जवाब "दो" से शुरू होता है (2 शब्द)" gave it away twice (class6_hindi 10_3, 21 Dec). */
    @Test fun aNumberInWordsIsNotGivenAwayByItsClue() {
        val hi = Learn.Step("s", 10, "Ch", "hi", 3, "c", "सबने मिलकर दो घंटे में पूरा किनारा साफ़ कर दिया।", "short",
            "पूरा किनारा साफ़ करने में कितना समय लगा?", emptyList(), "दो घंटे", listOf(listOf("दो", "2")), "hint", "explain")
        assertEquals("जवाब एक संख्या है। ऊपर का हिस्सा फिर से पढ़ो।", HintLadder.clue(hi, "एक घंटा", emptyList(), "hi"))
        val en = Learn.Step("s", 10, "Ch", "en", 3, "c", "They cleaned it in two hours.", "short",
            "How long did they take?", emptyList(), "Two hours", listOf(listOf("two", "2", "दो")), "hint", "explain")
        assertEquals("The answer is a number. Read the bit above again.", HintLadder.clue(en, "one hour", emptyList(), "en"))
    }
}
