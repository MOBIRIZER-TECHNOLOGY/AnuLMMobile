package ai.anulm.mobile

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MeasureTest {
    private fun all(id: String, lang: String) = (0 until 300).flatMap { Measure.round(Measure.step(id)!!, Random(it), lang) }

    @Test fun everyQuestionHasThreeDifferentChoices() {
        for (s in Measure.STEPS) for (lang in listOf("hi", "en")) for (k in 0 until 300) {
            val round = Measure.round(s, Random(k), lang)
            assertEquals(Measure.ROUND, round.map { it.item.id }.toSet().size)
            for (t in round) { assertEquals("${t.item}", 3, t.item.options.toSet().size); assertTrue("${t.item}", t.item.answer in t.item.options); assertTrue("${t.item} ${t.why}", t.item.answer in t.why) }
        }
    }

    @Test fun unitsAreChangedRight() {
        val q = all("change", "hi").associateBy({ it.item.q }, { it.item.answer })
        for ((ask, answer) in listOf("3 मीटर में कितने सेंटीमीटर होते हैं?" to "300", "5 किलोग्राम में कितने ग्राम होते हैं?" to "5000", "7000 मिलीलीटर में कितने लीटर होते हैं?" to "7",
            "पाव किलोग्राम में कितने ग्राम होते हैं?" to "250", "डेढ़ लीटर में कितने मिलीलीटर होते हैं?" to "1500", "ढाई किलोग्राम में कितने ग्राम होते हैं?" to "2500")) assertEquals(ask, answer, q[ask])
        val en = all("change", "en").map { it.item.q }
        for (ask in listOf("How many grams are in half a kilogram?", "How many grams are in one and a half kilograms?", "400 centimetres is how many metres?")) assertTrue(ask, ask in en)
    }

    @Test fun thePictureGivesTheAnswer() {
        for (t in all("read", "hi")) { val l = t.look!!; assertEquals(t.why, "${l.to - l.from}", t.item.answer); assertTrue(if (l.jug) l.to in 100..900 else l.to in 3..10) }
        assertTrue(all("read", "hi").any { it.why == "2 से 7 तक: 7 - 2 = 5 सेंटीमीटर।" })
    }

    @Test fun bothLanguagesAskTheSame() {
        for (s in Measure.STEPS) assertEquals(Measure.round(s, Random(5), "hi").map { it.item.id }, Measure.round(s, Random(5), "en").map { it.item.id })
    }

    /** What the ear wrote for अनु's voice (20 Dec 2026): the right choice, or none; never a wrong one. */
    @Test fun aSpokenAnswerIsUnderstood() {
        fun heard(said: String, vararg o: String) = LevelCheck.heard(LevelCheck.Item("m", 0, "", "", "", "", o.toList(), ""), said)
        assertEquals("सेंटीमीटर", heard("उत्तर सेंटीमीटर है", "सेंटीमीटर", "किलोमीटर", "किलोग्राम")); assertEquals("ग्राम", heard("उत्तर ग्राम है", "ग्राम", "किलोग्राम", "मीटर"))
        assertEquals("मीटर", heard("उत्तर मीटर है", "मीटर", "किलोमीटर", "लीटर")); assertEquals("मिलीलीटर", heard("उत्तर मिलिलीचर है", "मिलीलीटर", "लीटर", "किलोमीटर"))
        assertTrue(heard("उत्तर मीचर है", "मीटर", "किलोमीटर", "लीटर") in listOf("मीटर", null))
        for ((said, want) in listOf("उत्तर दो सौ पचास है" to "250", "उत्तर एक हजार पांच सौ है" to "1500", "उत्तर दो हजार पाँच सौ है" to "2500", "उत्तर पाच हजार है" to "5000")) assertEquals(said, want, heard(said, want, "500", "50"))
    }
}
