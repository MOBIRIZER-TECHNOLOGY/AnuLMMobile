package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NextStepsTest {
    private val ch = ChapterInfo(4, "Light", "प्रकाश", listOf("Shadows", "Reflection", "Mirrors"), listOf("छाया", "परावर्तन", "दर्पण"))

    @Test fun fromAChapterItOffersAQuizTheNextTopicAndTheLesson() {
        val s = NextSteps.after("छाया कैसे बनती है?", NextSteps.From("class6_science", ch, "छाया"), "hi")
        assertEquals(listOf(NextSteps.Go.Quiz("class6_science", 4), NextSteps.Go.Ask("परावर्तन के बारे में बताओ"),
            NextSteps.Go.Learn("class6_science", 4)), s.map { it.go })
        assertEquals("➡️ आगे: परावर्तन", s[1].label)
    }

    @Test fun theLastTopicHasNoNextStep() {
        val s = NextSteps.after("What is a mirror?", NextSteps.From("p", ch, "Mirrors"), "en")
        assertEquals(listOf(NextSteps.Go.Quiz("p", 4), NextSteps.Go.Learn("p", 4)), s.map { it.go })
    }

    @Test fun anAnswerBankRowWithNoTopicGetsATopicTheQuestionDidNotName() {
        val s = NextSteps.after("छाया के बारे में बताओ", NextSteps.From("p", ch, ""), "hi")
        assertEquals(NextSteps.Go.Ask("परावर्तन के बारे में बताओ"), s[1].go)
    }

    @Test fun anAnswerFromNoChapterOffersOtherSuggestedQuestionsNeverAMadeUpOne() {
        val more = listOf("मेरा प्लान बनाओ", "छाया के बारे में बताओ", "स्वर और व्यंजन के बारे में बताओ")
        val s = NextSteps.after("छाया के बारे में बताओ", null, "hi", more)
        assertEquals(listOf(NextSteps.Go.Ask("मेरा प्लान बनाओ"), NextSteps.Go.Ask("स्वर और व्यंजन के बारे में बताओ")), s.map { it.go })
        // the next answer offers others first
        assertEquals("➡️ मेरा प्लान बनाओ", NextSteps.after("x", null, "hi", more, turn = 1)[1].label)
        assertTrue(NextSteps.after("इंद्रधनुष क्यों बनता है?", null, "hi").isEmpty())
    }

    @Test fun hindiTopicsTakeTheObliqueBeforeKe() {
        assertEquals("त्रिकोणीय और वर्ग संख्याओं के बारे में बताओ", HindiAsk.about("त्रिकोणीय और वर्ग संख्याएँ"))
        assertEquals("जड़ और पत्ती की शिराओं के बारे में बताओ", HindiAsk.about("जड़ और पत्ती की शिराएँ"))
        assertEquals("पत्तियों के बारे में बताओ", HindiAsk.about("पत्तियाँ"))
        assertEquals("छाया के बारे में बताओ", HindiAsk.about("छाया"))
    }
}
