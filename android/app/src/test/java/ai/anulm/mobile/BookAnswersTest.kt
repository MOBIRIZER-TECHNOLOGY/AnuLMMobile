package ai.anulm.mobile

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** What a child asks in their own words, answered from the books with no model: AnswerBank.choose over the packs the app
 *  ships, and MathFacts. The questions are those of android/tools/e2e, which asks them on a phone with the model. */
class BookAnswersTest {
    private val packs = File("src/main/assets/packs").listFiles { f -> f.name.endsWith(".pack") }!!.sortedBy { it.name }
        .map { f -> f.inputStream().use { StudyPack.read(it) } }
    private fun answer(q: String): String? {
        val lang = if (q.any { it in 'ऀ'..'ॿ' }) "hi" else "en"
        return MathFacts.solve(q, lang == "hi") ?: Calc.solve(q) ?: Calc.solve(Agent.wordsToOps(Spoken.spoken(q)))
            ?: AnswerBank.choose(q, lang, packs)?.let { AnswerBank.told(q, it.second) }
    }
    private fun has(q: String, piece: String) = answer(q).let { assertTrue("$q -> $it", it != null && piece in it) }

    @Test fun theAnswerIsFoundInARowWithAnotherQuestion() {
        has("गेहूँ की जड़ कैसी होती है?", "झकड़ा")
        has("वर्ग में कितनी सममिति रेखाएँ होती हैं?", "वर्ग में 4")
        has("विटामिन सी की कमी से कौन सी बीमारी होती है?", "स्कर्वी")
        has("BCE का मतलब क्या होता है?", "ईसा पूर्व")
        has("क्या चाँद अपनी रोशनी से चमकता है?", "अपनी रोशनी नहीं")
        has("आँखों का तारा मुहावरे का अर्थ क्या है?", "बहुत प्यारा")
    }

    @Test fun nothingIsMadeUpForWhatTheBooksDoNotHave() {
        assertNull(answer("ताजमहल किसने बनवाया था?"))
        assertNull(answer("बिहार की राजधानी क्या है?"))
    }

    @Test fun factorsAndTheBiggerOfTwo() {
        has("36 के सभी गुणनखंड बताओ", "1, 2, 3, 4, 6, 9, 12, 18, 36")
        assertNull(MathFacts.solve("36 के अभाज्य गुणनखंड बताओ", true))
        assertNull(MathFacts.solve("100 के कुल कितने गुणनखंड हैं?", true))
        assertTrue(MathFacts.solve("-3 और 2 में कौन बड़ा है?", true)!!.startsWith("2 बड़ा है"))
        assertTrue(MathFacts.solve("Which is smaller, 3/8 or 1/4?", false)!!.startsWith("1/4 is smaller"))
        assertTrue(MathFacts.solve("0.5 और 0.45 में कौन बड़ा है", true)!!.startsWith("0.5 बड़ा है"))
        assertNull(MathFacts.solve("राम के पास 5 और श्याम के पास 7 आम हैं, किसके पास ज़्यादा हैं?", true))
        assertNull(MathFacts.solve("Which is bigger, 3 km or 2000 m?", false))
    }

    /** A floor for the whole list: without the model at least this many are right. */
    @Test fun mostQuestionsAreAnsweredFromTheBooks() {
        val rows = File("../tools/e2e/questions.jsonl").readLines().filter { it.isNotBlank() }.map { JSONObject(it) }.filter { it.getString("part") in setOf("book", "held") }
        fun JSONObject.rx(k: String) = getJSONArray(k).let { a -> (0 until a.length()).map { Regex(a.getString(it)) } }
        val t0 = System.nanoTime()
        val wrong = rows.filter { r -> val a = answer(r.getString("q")); a == null || !r.rx("all").all { it.containsMatchIn(a) } || r.rx("none").any { it.containsMatchIn(a) } }
        println("BOOK ${rows.size - wrong.size} of ${rows.size}, ${(System.nanoTime() - t0) / 1_000_000 / rows.size} ms each; by part ${rows.groupBy { it.getString("part") }.mapValues { (_, v) -> v.count { it !in wrong } }}")
        assertEquals(77, rows.size)
        assertTrue("only ${rows.size - wrong.size} right, wrong: ${wrong.map { it.getString("id") }}", rows.size - wrong.size >= 50)
    }
}
