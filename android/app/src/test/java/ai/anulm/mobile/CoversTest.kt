package ai.anulm.mobile

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

/** AnswerBank.covers on the real Class 6 passages: the questions asked on the OPPO on 20 Dec. */
class CoversTest {
    private val chunks = File("src/main/assets/packs").listFiles()!!.filter { it.name.startsWith("class6_") }
        .flatMap { f -> f.inputStream().use { StudyPack.read(it) }.chunks }.associateBy { it.id }
    private fun covers(q: String, id: String) = chunks.getValue(id).let { AnswerBank.covers(q, "${it.chapter} ${it.text}") }

    @Test fun answeredByThePassage() {
        val want = listOf(
            "गीले कपड़े धूप में क्यों सूख जाते हैं?" to "c6sci_hi_08_01", "चुंबक के दो उत्तर ध्रुव पास लाएँ तो क्या होगा?" to "c6sci_hi_04_01",
            "नमक और रेत मिल गए हैं, अलग कैसे करूँ?" to "c6sci_hi_09_02", "Is the Sun a planet or a star?" to "c6sci_en_12_01",
            "समकोण कितने डिग्री का होता है?" to "c6mat_hi_02_01", "Which were the famous cities of the Harappan civilisation?" to "c6sst_en_06_01",
            "नौ दो ग्यारह होना का मतलब क्या है?" to "c6hin_hi_08_01", "Who flew the red kite?" to "c6eng_en_10_01",
            "Koyla renewable hai ya non-renewable?" to "c6sci_en_11_01")
        assertEquals(emptyList<String>(), want.filterNot { covers(it.first, it.second) }.map { it.first })
    }

    @Test fun onlyNear() {
        val near = listOf("भारत का राष्ट्रीय पक्षी कौन सा है?" to "c6sst_hi_08_01", "When do we use an instead of a?" to "c6eng_en_02_01")
        assertEquals(emptyList<String>(), near.filter { covers(it.first, it.second) }.map { it.first })
    }
}
