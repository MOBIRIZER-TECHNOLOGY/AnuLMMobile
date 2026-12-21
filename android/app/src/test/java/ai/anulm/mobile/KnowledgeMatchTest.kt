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

    /** "called" as "named" is no phone call: "what is 0 degree longitude called" brought the UPI-scam card (OPPO, 21 Dec). */
    @Test fun calledAsNamedIsNoPhoneCall() {
        assertTrue(kb.search("what is 0 degree longitude called").none { it.second.id == "upi_scam" })
        assertTrue(kb.search("What are animals that eat only plants called?").none { it.second.id == "upi_scam" })
        assertEquals("upi_scam", kb.plan("someone called me and asked for my UPI PIN").hits.firstOrNull()?.id)
    }

    /** "shared equally" is dividing, not giving a PIN away: the spoken sum got the UPI PIN card (22 Dec 2026). */
    @Test fun sharedEquallyIsASumNotAPin() {
        for (q in listOf("ninety six off is shared equally among a child, how many does each get",
                "96 toffees are shared equally among 8 children. How many does each child get?",
                "Share 45 sweets equally between 5 friends", "If 30 pencils are equally shared by 6 kids, how many does each get?"))
            assertTrue(q, kb.search(q).none { it.second.id == "upi_scam" } && kb.plan(q).hits.none { it.id == "upi_scam" })
        assertEquals("upi_scam", kb.plan("should I share my UPI PIN with a caller?").hits.firstOrNull()?.id)
        assertEquals("upi_scam", kb.plan("UPI pin share karna safe hai kya?").hits.firstOrNull()?.id)
        assertEquals("upi_scam", kb.plan("someone is asking me to share my OTP").hits.firstOrNull()?.id)
    }

    /** One word changed is a wrong fact, not a copied span. */
    @Test fun aSpanWithAChangedWordIsNotGrounded() {
        val ganga = kb.plan("सबसे लंबी नदी कौन सी है").hits.first()
        assertTrue(kb.grounded("गंगा भारत की सबसे लंबी नदी है", ganga))
        org.junit.Assert.assertFalse(kb.grounded("गंगा भारत की सबसे छोटी नदी है", ganga))
    }

    @Test fun goldenPlansFromThePc() {
        val (ok, total, bad) = kb.selfTest()
        assertEquals(bad, total, ok)
    }
}
