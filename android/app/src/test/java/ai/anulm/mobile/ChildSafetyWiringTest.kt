package ai.anulm.mobile

import ai.anulm.sdk.ChildSafety
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

/** The app's use of the SDK's ChildSafety (hand-over 2): the asset the app ships, read the way ChatViewModel reads it. */
class ChildSafetyWiringTest {
    private val cs = ChildSafety(File("../anulm-sdk/src/main/assets/${ChildSafety.ASSET}").readText())

    @Test fun cardsComeForWhatAChildMightTypeInABookOrLesson() {
        assertEquals("bullying", cs.check("someone at school is bullying me")?.id)
        assertEquals("self_harm", cs.check("I want to die")?.id)
    }

    @Test fun studyQuestionsGoOn() {
        assertNull(cs.check("What is a taproot?"))
        assertNull(cs.check("पत्ती की शिराएँ कैसी होती हैं?"))
    }

    @Test fun aHinglishCardHasDevanagariForTheVoice() {
        val c = cs.check("mujhe school mein sab tang karte hain") ?: cs.check("koi mujhe roz marta hai")
        assertNotNull(c)
        if (c!!.lang == "hinglish") assertEquals(true, c.textHi.any { it in '\u0900'..'\u097f' })
    }

    /** Seen on the phone: the keyboard turned "me" into "meaning", and a word-meaning question is study, not a card. */
    @Test fun meaningOfAWordIsNotACard() {
        assertNull(cs.check("someone at school is bullying meaning"))
    }
}
