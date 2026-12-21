package ai.anulm.mobile

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The same cases as the Python twin (tests/num_words.jsonl in the AnuLM repo). */
class NumWordsTest {
    @Test fun cases() {
        val f = File("src/test/resources/num_words.jsonl")
        val rows = f.readLines().filter { it.isNotBlank() }.map { JSONObject(it) }
        assertTrue(rows.size >= 18)
        for (r in rows) assertEquals(r.getString("a"), NumWords.toDigits(r.getString("q")))
    }

    @Test fun reportedQuestionGoesToTheCalculator() {
        val q = "मेरे पास बारह आम थे, मैंने पाँच खा लिए, कितने बचे?"
        assertTrue(!CalcSteps.isWordProblem(q) && CalcSteps.isWordProblem(NumWords.toDigits(q)))
    }

    @Test fun sumCommands() {
        assertEquals("50 में से 17 घटाओ", NumWords.sumCommand("पचास में से सत्रह घटाओ"))
        assertEquals("50 - 17", Agent.wordsToOps(NumWords.sumCommand(Spoken.spoken("पचास में से सत्रह घटाओ"))))
        assertEquals("मुझे दो किताबें दो", NumWords.sumCommand("मुझे दो किताबें दो"))   // no sum verb: unchanged
    }
}
