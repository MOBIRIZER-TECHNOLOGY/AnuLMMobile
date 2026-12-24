package ai.anulm.mobile

import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The plan's Sunday numbers (27 Dec 2026) on the PC's 160 questions (edtech/packs/rag_eval): the right passage in the top three for the
 *  24 covered Hinglish questions (the plan's goal 19), and a passage shown as the answer ("sure", no "the nearest in your book") for the
 *  80 the books do not cover (the goal at most 15, no right answer lost). Measured 24 Dec 2026: Hinglish 19 by words alone, 23 with the
 *  meaning search; shown 27 and 19, 27 and 16 after BookSearch.answering's second look and the cosine at 0.55, while the covered keep
 *  63 and 70 (69 before). None may go down. */
class HinglishSearchTest {
    private val search = BookSearch(File("src/main/assets/packs").listFiles { f -> f.name.startsWith("class6_") && f.name.endsWith(".pack") }!!
        .sortedBy { it.name }.map { f -> f.inputStream().use { StudyPack.read(it) } })
    private val rows = File("src/test/resources/rag_eval.jsonl").readLines().filter { it.isNotBlank() }.map { JSONObject(it) }
    private val vecs = VecMath.readF16(File("src/test/resources/rag_eval_vecs.f16").readBytes(), rows.size, 256)
    private fun vec(i: Int) = vecs.copyOfRange(i * 256, (i + 1) * 256)
    private fun topic(id: String) = id.split("_").let { "${it[0].drop(2)}_${it[2]}_${it[3]}" }
    private fun gold(i: Int) = rows[i].getJSONArray("gold").let { a -> (0 until a.length()).map { a.getString(it) } }

    @Test fun hinglishFindsItAndUncoveredQuestionsAreNotAnswered() {
        val hl = rows.indices.filter { rows[it].getString("lang") == "hl" && gold(it).isNotEmpty() }
        val not = rows.indices.filter { gold(it).isEmpty() }
        for (v in listOf(false, true)) {
            fun hits(i: Int) = rows[i].getString("q").let { q -> search.asked(q).let { a -> a to search.hits(a, if (v) vec(i) else null) } }
            val top3 = hl.filter { i -> hits(i).second.take(3).any { topic(it.hit.chunk.id) in gold(i) } }
            fun shown(i: Int) = search.asked(rows[i].getString("q")).let { a -> search.answering(a, if (v) vec(i) else null).firstOrNull()?.takeIf { BookSearch.sure(it.hit, a) } }
            val sure = not.count { shown(it) != null }
            val kept = rows.indices.count { i -> gold(i).isNotEmpty() && shown(i)?.let { topic(it.hit.chunk.id) in gold(i) } == true }
            val missed = (hl - top3.toSet()).map { rows[it].getString("q") + " -> " + search.asked(rows[it].getString("q")) }
            assertTrue("vectors=$v: top3 ${top3.size}, missed $missed", top3.size >= if (v) 23 else 19)
            assertTrue("vectors=$v: shown as the answer for $sure uncovered", sure <= if (v) 16 else 27)
            assertTrue("vectors=$v: the right passage as the answer for $kept covered", kept >= if (v) 70 else 63)
        }
    }
}
