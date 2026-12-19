package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Test

class LearnStyleTest {
    private val hi = "मूसला जड़ में एक मोटी मुख्य जड़ होती है। उससे पतली जड़ें निकलती हैं। झकड़ा जड़ में एक जैसी कई जड़ें होती हैं।"
    private val en = "Alcohol is dangerous to humans. It can damage the brain. It can also cause death."

    @Test fun shortKeepsTwoSentences() {
        assertEquals("मूसला जड़ में एक मोटी मुख्य जड़ होती है। उससे पतली जड़ें निकलती हैं।", LearnStyle.apply(hi, LearnStyle.SHORT))
        assertEquals("Alcohol is dangerous to humans. It can damage the brain.", LearnStyle.apply(en, LearnStyle.SHORT))
    }

    @Test fun stepsNumbersEachSentence() =
        assertEquals("1. Alcohol is dangerous to humans.\n2. It can damage the brain.\n3. It can also cause death.", LearnStyle.apply(en, LearnStyle.STEPS))

    @Test fun sumsListsAndOneSentenceStayAsTheyAre() {
        assertEquals("2/5 + 1/5 = 3/5 (0.6)", LearnStyle.apply("2/5 + 1/5 = 3/5 (0.6)", LearnStyle.STEPS))
        assertEquals("नई दिल्ली", LearnStyle.apply("नई दिल्ली", LearnStyle.SHORT))
        assertEquals("pi is 3.14 roughly", LearnStyle.apply("pi is 3.14 roughly", LearnStyle.STEPS))
        assertEquals(en, LearnStyle.apply(en, LearnStyle.FULL))
    }
}
