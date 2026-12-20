package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class KnowledgeMatchTest {
    private val kb = Knowledge(File("src/main/assets/knowledge.json").readText())

    /** "moon" is not the beginning of "moong": the Zaid crops answered "who walked on the moon first" (OPPO, 20 Dec). */
    @Test fun aShorterWordIsNotAnotherWord() {
        assertEquals("free", kb.plan("who walked on the moon first").mode)
        assertTrue(kb.search("when is the moon full").none { "moong" in it.second.text })
    }

    /** Endings and compounds still match. */
    @Test fun endingsStillMatch() {
        assertTrue(kb.search("what do zaid crops need").any { it.second.title == "Zaid season" })
        assertTrue(kb.search("is moong a zaid crop").any { it.second.title == "Zaid season" })
    }

    @Test fun goldenPlansFromThePc() {
        val (ok, total, bad) = kb.selfTest()
        assertEquals(bad, total, ok)
    }
}
