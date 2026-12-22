package ai.anulm.mobile

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Live voice: a heard sum waits for "यही सवाल है?" (HomeVoice.isSum, confirms); other questions go straight to the answer.
 *  Saved text only: the e2e sums and questions, and what the ear wrote for the Mac voices (no sound is played). */
class LiveSumTest {
    private fun rows(f: String) = File(f).readLines().filter { it.isNotBlank() }.map { JSONObject(it) }

    @Test fun sumsWaitOtherQuestionsDoNot() {
        assertTrue(HomeVoice.isSum("साठ में से बीस घटाओ"))
        assertTrue(HomeVoice.isSum("250 plus 175"))
        assertTrue(HomeVoice.isSum("बारह आम थे, पाँच खा लिए, कितने बचे?"))
        assertFalse(HomeVoice.isSum("पौधे भोजन कैसे बनाते हैं"))
        assertFalse(HomeVoice.isSum("चुंबक को बीच से तोड़ दें तो क्या होगा"))
        val e2e = rows("../tools/e2e/questions.jsonl")
        val sums = e2e.filter { it.getString("part") == "sum" }
        val missed = sums.filterNot { HomeVoice.isSum(it.getString("q")) }.map { it.getString("q") }
        assertTrue("sums that would be answered unchecked:\n" + missed.joinToString("\n"), missed.isEmpty())
        // the book's questions go straight through; its maths questions wait like sums ("24 के गुणनखंड", "1/2 + 1/4", the ear's
        // "एक किलो आलो बस रुप का है…"): on 22 Dec all 25 that waited were maths, 24 of them sums or number facts
        val asked = e2e.filter { it.getString("part") in setOf("book", "held", "fresh") }.map { it.getString("q") } +
            rows("src/test/resources/heard_voiceq_2026-12-22.jsonl").map { it.getString("heard") }
        val held = asked.filter { HomeVoice.isSum(it) }
        println("live voice: ${sums.size} sums wait for a yes; ${held.size} of ${asked.size} other questions also wait:\n" + held.joinToString("\n"))
        assertTrue(held.joinToString("\n"), held.size <= 25)
        for (q in listOf("पेट्रोल दोबारा क्यों नहीं बन सकता?", "हड़प्पा के लोग किस तरह के शहर बनाते थे?", "चाँद किसकी रोशनी से चमकता है?"))
            assertFalse(q, HomeVoice.isSum(q))
    }

    @Test fun theChildsReply() {
        assertEquals(true, HomeVoice.confirms("हाँ"))
        assertEquals(true, HomeVoice.confirms("हां सही है"))
        assertEquals(true, HomeVoice.confirms("yes"))
        assertEquals(false, HomeVoice.confirms("नहीं"))
        assertEquals(false, HomeVoice.confirms("no"))
        assertNull(HomeVoice.confirms("सत्तर में से बीस घटाओ"))
        assertNull(HomeVoice.confirms("नहीं साठ नहीं सत्तर में से बीस घटाओ"))   // a long reply is a new question
    }

    @Test fun bigSpokenSumsAreTypedOrPhotographedTablesAndSmallOnesSpoken() {
        for (q in listOf("सैंतालीस और अड़तीस जोड़ो", "84 भाग 7 कितना होता है", "what is 23 times 14", "12 आम 5 रुपये के, 40 आम कितने के?"))
            assertTrue(q, HomeVoice.writeIt(q))
        for (q in listOf("सात का पहाड़ा सुनाओ", "table of 12", "पाँच और तीन कितने होते हैं", "what is 7 plus 8",
                "त्रिकोणमिति पढ़ाओ", "प्रकाश संश्लेषण क्या है", "पानी 100 डिग्री पर उबलता है क्या"))
            assertTrue(q, !HomeVoice.writeIt(q))
    }
}
