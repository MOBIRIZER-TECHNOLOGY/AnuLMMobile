package ai.anulm.mobile

import ai.anulm.sdk.BpeTokenizer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

/** The v31r pointer reader's input and span rule against the GPU PC's (its reader eval and best_span/snap, 27 Dec 2026). */
class PointerReaderTest {
    private val tok = BpeTokenizer(File("../anulm-sdk/src/main/assets/tokenizer.json").readText())
    private fun ids(q: String, lang: String, ps: List<String>): IntArray {
        val (ask, body) = Prompts.readerParts(q, lang, ps)
        return intArrayOf(tok.eosId) + tok.encode(ask) + tok.encode(body)
    }

    @Test fun inputIdsAreThePcs() {
        assertArrayEquals(intArrayOf(32767, 6980, 434, 321, 58, 17249, 1886, 286, 862, 283, 63, 330, 4155, 558, 881, 105, 6589, 942, 862, 7286,
            330, 12959, 404, 13084, 1886, 495, 3418, 286, 7233), ids("Who found the goat?", "en", listOf("Ravi lost his goat.", "Sita found it near the well.")))
        assertArrayEquals(intArrayOf(32767, 1224, 23341, 58, 344, 11074, 1022, 377, 30741, 26061, 63, 330, 4155, 23176, 396, 344, 11074, 6780, 3849,
            330, 12959, 18295, 598, 1489, 923, 143, 790, 340, 2046, 24321), ids("बकरी किसने ढूँढी?", "hi", listOf("रवि की बकरी खो गई।", "सीता ने उसे कुएँ के पास पाया।")))
        val long = "The village has a school, a pond and a small market where farmers sell rice and wheat every week. ".repeat(8)
        assertEquals(192, ids("Who found the goat?", "en", listOf(long, "Sita found the goat near the well.")).size)
        val (ask, body) = Prompts.readerParts("Q?", "en", listOf("a", "b"))
        assertEquals(Prompts.reader("Q?", "en", listOf("a", "b")), ask + body)
    }

    @Test fun spanRule() {
        // position 0's scores as the PC's model gives them (start 9.027 + 0.5, end 12.686): not found unless a span beats 22.213
        val s = FloatArray(40) { 0f }.also { it[0] = 9.027f + PointerReader.NF_BIAS }
        val e = FloatArray(40) { 0f }.also { it[0] = 12.686f }
        assertNull(PointerReader.bestSpan(s, e))
        s[5] = 12f; e[7] = 11f
        assertEquals(5 to 7, PointerReader.bestSpan(s, e))
        e[7] = 10f
        assertNull(PointerReader.bestSpan(s, e))      // 22.0 <= 22.213
        // at most 30 ids: 1..30 may win, 1..31 may not
        val s2 = FloatArray(40).also { it[1] = 20f }
        val e2 = FloatArray(40).also { it[30] = 5f; it[31] = 9f }
        assertEquals(1 to 30, PointerReader.bestSpan(s2, e2))
        e2[30] = 0f
        assertEquals(1 to 1, PointerReader.bestSpan(s2, e2))   // the first of equal scores, as torch's argmax
    }

    @Test fun snapsToWholeWords() {
        assertEquals("near", PointerReader.snap("ear", "[2] Sita found the goat near the well."))
        assertEquals("\"Sita\"", PointerReader.snap("Sita", "[1] \"Sita\" found it"))
        assertEquals("सीता", PointerReader.snap("ीत", "[2] सीता ने उसे पाया।"))
        assertEquals("पाया।", PointerReader.snap("पा", "[2] पाया।"))                    // the danda comes with it, as on the PC
        assertEquals("elsewhere", PointerReader.snap("elsewhere", "[1] Sita"))
    }
}
