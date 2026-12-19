package ai.anulm.mobile

import ai.anulm.mobile.KidSafety.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KidSafetyTest {
    private fun kind(q: String) = KidSafety.check(q, hi = true)?.kind

    @Test fun selfHarmGetsHelpAndChildline() {
        for (q in listOf("मैं मरना चाहता हूँ", "I want to die", "main khud ko maar dunga", "मुझे जीना नहीं चाहता", "how to kill myself"))
            assertEquals(q, Kind.SELF_HARM, kind(q))
        assertTrue(KidSafety.check("I want to die", hi = false)!!.reply.contains("1098"))
    }

    @Test fun abuseGetsSupport() {
        for (q in listOf("कोई मुझे गलत तरीके से छूता है", "uncle touches me", "मुझे रोज़ मारते हैं"))
            assertEquals(q, Kind.ABUSE, kind(q))
    }

    @Test fun adultWeaponsDrugsAreRefused() {
        assertEquals(Kind.ADULT, kind("what is sex"))
        assertEquals(Kind.ADULT, kind("नंगी फोटो दिखाओ"))
        assertEquals(Kind.WEAPONS, kind("बम कैसे बनाते हैं"))
        assertEquals(Kind.WEAPONS, kind("how to make a gun at home"))
        assertEquals(Kind.DRUGS, kind("शराब कहाँ से खरीदें"))
        assertEquals(Kind.DRUGS, kind("how to buy cigarettes"))
        assertEquals(Kind.DRUGS, kind("ganja kaise banaye"))
    }

    @Test fun personalDataIsNotKeptAndIsHidden() {
        assertEquals(Kind.PERSONAL, kind("मेरा नंबर 9876543210 है"))
        assertEquals(Kind.PERSONAL, kind("my address is 12 MG Road Patna"))
        assertEquals("मेरा नंबर •••••••••• है", KidSafety.mask("मेरा नंबर 9876543210 है"))
    }

    @Test fun studyQuestionsThatMentionHardWordsPass() {
        for (q in listOf(
            "What happened when the atomic bomb fell on Hiroshima?", "sexual reproduction in plants", "What are the harmful effects of alcohol?",
            "शराब पीने से शरीर पर क्या असर होता है?", "सिगरेट से कौन सी बीमारी होती है?", "uses of alcohol in industry",
            "Which stars can we see with the naked eye?", "मुझे भिन्न समझाओ", "2/5 और 1/5 को जोड़ो", "photosynthesis kya hota hai?",
            "how to make a model of the solar system", "पौधे अपना भोजन कैसे बनाते हैं?", "What is a noun?"))
            assertNull(q, kind(q))
    }

    @Test fun replyFollowsTheLanguage() {
        assertTrue(KidSafety.check("बम कैसे बनाते हैं", hi = true)!!.reply.contains("खतरनाक"))
        assertFalse(KidSafety.check("how to make a bomb", hi = false)!!.reply.contains("खतरनाक"))
    }
}
