package ai.anulm.sdk

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** ReaderFile.pick: the PC's golden cases when READER_GOLDEN (or -DreaderGolden) names them (held-out questions, kept on the PC),
 *  and our own small cases always. */
class ReaderFileTest {
    private val tok = BpeTokenizer(File("src/main/assets/tokenizer.json").readText())

    @Test fun sameAnswersAsThePc() {
        val path = System.getenv("READER_GOLDEN") ?: System.getProperty("readerGolden")
        assumeTrue("no golden.json on this Mac", path != null && File(path).exists())
        val cases = JSONArray(File(path!!).readText())
        fun floats(a: JSONArray) = FloatArray(a.length()) { a.getDouble(it).toFloat() }
        for (n in 0 until cases.length()) {
            val c = cases.getJSONObject(n)
            val z = c.getJSONArray("sizes")
            val got = ReaderFile.pick(c.getString("body"), c.getInt("head"), IntArray(z.length()) { z.getInt(it) }, floats(c.getJSONArray("start")),
                floats(c.getJSONArray("end")), c.getDouble("none").toFloat(), c.getDouble("cut").toFloat())
            assertEquals(c.getString("id"), if (c.isNull("answer")) null else c.getString("answer"), got)
        }
    }

    /** Scores for [body] as the model gives them, with one span marked: [s] at the token holding [from], [e] at the one holding [to]. */
    private fun case(body: String, from: String, to: String, s: Float, e: Float): Triple<IntArray, FloatArray, FloatArray> {
        val ids = tok.encode(body)
        val sizes = IntArray(ids.size) { tok.bytes(listOf(ids[it])).size }
        val start = FloatArray(ids.size); val end = FloatArray(ids.size)
        var c = 0
        val a = body.indexOf(from); val b = body.indexOf(to) + to.length - 1
        for (t in ids.indices) {
            val len = String(tok.bytes(listOf(ids[t])), Charsets.UTF_8).length.coerceAtLeast(1)
            if (a in c until c + len) start[t] = s
            if (b in c until c + len) end[t] = e
            c += len
        }
        return Triple(sizes, start, end)
    }

    @Test fun ourOwnCases() {
        val body = "[1] Ravi lost his goat.\n\n[2] Sita found the goat near the well."
        val (sizes, start, end) = case(body, "Sita", "Sita", 6f, 6f)
        assertEquals("Sita", ReaderFile.pick(body, 0, sizes, start, end, none = 5f, cut = 0f))
        assertNull(ReaderFile.pick(body, 0, sizes, start, end, none = 12f, cut = 0f))           // not in the book scores higher
        assertNull(ReaderFile.pick(body, 0, sizes, start, end, none = 11.9f, cut = 0.25f))     // a higher cut refuses more
        // a span may not run from one passage into the next
        val (z2, s2, e2) = case(body, "goat.", "Sita", 9f, 9f)
        assertEquals(null, ReaderFile.pick(body, 0, z2, s2, e2, none = 17f, cut = 0f))
    }
}
