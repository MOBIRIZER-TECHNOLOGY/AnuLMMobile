package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceTextTest {
    private val lex = mapOf("plants" to "plˈænts", "make" to "mˈAk", "food" to "fˈud", "n" to "ˈɛn", "c" to "sˈi")

    @Test fun numbersBecomeWordsInTheSentencesLanguage() {
        assertEquals("पैंतीस", VoiceText.numbers("35", "hi"))
        assertEquals("तीन बटा चार", VoiceText.numbers("3/4", "hi"))
        assertEquals("दो दशमलव पाँच", VoiceText.numbers("2.5", "hi"))
        assertEquals("एक लाख बीस हज़ार", VoiceText.numbers("1,20,000", "hi"))
        assertEquals("thirty five percent", VoiceText.numbers("35%", "en"))
        assertEquals("one hundred and five", VoiceText.numbers("105", "en"))
        assertEquals("सात", VoiceText.numbers("७", "hi"))
    }

    @Test fun sentencesKeepTheirStopsAndEveryWord() {
        val s = VoiceText.sentences("पौधे भोजन बनाते हैं। Plants make food.", "hi") { lex[it] }
        assertEquals(2, s.size)
        assertTrue(s[0].phonemes.endsWith("."))
        assertEquals(listOf("पौधे", "भोजन", "बनाते", "हैं"), s[0].words)
        assertEquals("plˈænts mˈAk fˈud.", s[1].phonemes)
    }

    @Test fun anEnglishWordNotInTheLexiconIsSpeltNotSkipped() {
        val s = VoiceText.sentences("NC food", "en") { lex[it] }
        assertEquals("ˈɛn sˈi fˈud", s[0].phonemes)
    }
}

class VoiceTextQuickStartTest {
    private val none: (String) -> String? = { null }

    @Test fun aLongFirstSentenceIsCutAtItsCommaShortOnesStay() {
        val s = VoiceText.sentences("पौधे अपना भोजन ख़ुद बनाते हैं, और इसके लिए उन्हें धूप पानी और हवा चाहिए। ठीक है।", "hi", none)
        val q = VoiceText.quickStart(s, "hi", none)
        assertEquals(3, q.size)
        assertEquals(listOf("पौधे", "अपना", "भोजन", "ख़ुद", "बनाते", "हैं"), q[0].words)
        assertEquals("और", q[1].words.first())
        assertEquals(s.drop(1), q.drop(2))
        val short = VoiceText.sentences("पौधे भोजन बनाते हैं।", "hi", none)
        assertEquals(short, VoiceText.quickStart(short, "hi", none))
    }

    @Test fun withNoCommaItIsCutAfterTheSixthWord() {
        val s = VoiceText.sentences("एक दो तीन चार पाँच छह सात आठ नौ दस।", "hi", none)
        val q = VoiceText.quickStart(s, "hi", none)
        assertEquals(6, q[0].words.size)
        assertEquals(4, q[1].words.size)
    }
}
