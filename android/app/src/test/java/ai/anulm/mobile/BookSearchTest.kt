package ai.anulm.mobile

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** One search over the five Class 6 packs, and Hinglish questions in Devanagari: the same text and passages as on the PC (edtech/packs/rag_eval), and
 *  how often the right passage comes first. */
class BookSearchTest {
    private val search = BookSearch(File("src/main/assets/packs").listFiles { f -> f.name.startsWith("class6_") && f.name.endsWith(".pack") }!!
        .sortedBy { it.name }.map { f -> f.inputStream().use { StudyPack.read(it) } })
    private val rows = File("src/test/resources/rag_eval.jsonl").readLines().filter { it.isNotBlank() }.map { JSONObject(it) }
    private val vecs = VecMath.readF16(File("src/test/resources/rag_eval_vecs.f16").readBytes(), rows.size, 256)
    private fun vec(i: Int) = vecs.copyOfRange(i * 256, (i + 1) * 256)
    private fun topic(id: String) = id.split("_").let { "${it[0].drop(2)}_${it[2]}_${it[3]}" }

    @Test fun hinglishIsWrittenAsOnThePc() =
        assertEquals(rows.map { it.getString("asked") }, rows.map { search.asked(it.getString("q")) })

    @Test fun samePassagesAsOnThePc() {
        val other = rows.indices.filter { i ->
            val want = rows[i].getJSONArray("top").let { a -> (0 until 3).map { a.getString(it) } }
            search.hits(rows[i].getString("asked"), vec(i)).take(3).map { it.hit.chunk.id } != want
        }
        assertTrue("other passages for " + other.map { rows[it].getString("q") }, other.size <= 2)       // float rounding may swap near ties
    }

    @Test fun theRightPassageComesFirst() {
        val mine = rows.indices.filter { rows[it].getJSONArray("gold").length() > 0 }
        val first = mine.count { i ->
            val gold = rows[i].getJSONArray("gold").let { a -> (0 until a.length()).map { a.getString(it) } }
            topic(search.hits(rows[i].getString("asked"), vec(i)).first().hit.chunk.id) in gold
        }
        assertTrue("$first of ${mine.size}", first >= mine.size * 0.9)
    }

    @Test fun nearPassagesAreMostlyNotTakenForAnswers() {
        fun sure(i: Int) = search.hits(rows[i].getString("asked"), vec(i)).first().let { BookSearch.sure(it.hit, rows[i].getString("asked")) }
        val (covered, not) = rows.indices.partition { rows[it].getJSONArray("gold").length() > 0 }
        val kept = covered.count(::sure); val caught = not.count { !sure(it) }
        assertTrue("kept $kept of ${covered.size}, caught $caught of ${not.size}", kept >= 68 && caught >= 59)
    }

    @Test fun withoutVectorsWordsAloneStillFindIt() =
        assertEquals("c6mat_hi_06_01", search.hits(search.asked("varg ka parimap kaise nikalte hain"), null).first().hit.chunk.id)
}
