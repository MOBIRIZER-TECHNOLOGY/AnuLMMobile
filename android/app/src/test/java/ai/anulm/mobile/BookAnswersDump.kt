package ai.anulm.mobile

import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** Writes what the book path answered before and after 20 Dec 2026 for each question of rag_eval.jsonl (build/rag_dump.jsonl), without the model:
 *  the answer bank, else the passages' sentences. Read by edtech/packs/rag_eval/answers.py in the AnuLM repo; runs only when the vectors are there. */
class BookAnswersDump {
    @Test fun dump() {
        val raw = File("build/rag_raw_vecs.f16"); assumeTrue(raw.exists())
        val packs = File("src/main/assets/packs").listFiles { f -> f.name.startsWith("class6_") }!!.sortedBy { it.name }.map { f -> f.inputStream().use { StudyPack.read(it) } }
        val rows = File("src/test/resources/rag_eval.jsonl").readLines().filter { it.isNotBlank() }.map { JSONObject(it) }
        val old = VecMath.readF16(raw.readBytes(), rows.size, 256)
        val new = VecMath.readF16(File("src/test/resources/rag_eval_vecs.f16").readBytes(), rows.size, 256)
        val search = BookSearch(packs)
        fun bank(q: String, v: FloatArray): JSONObject? {
            val lang = if (q.any { it in 'ऀ'..'ॿ' }) "hi" else "en"
            val m = packs.mapNotNull { AnswerBank.best(q, lang, it.bank) }.maxByOrNull { it.score }?.let { it to "words" }
                ?: packs.mapNotNull { p -> p.bankEmbedding?.let { e -> AnswerBank.byMeaning(q, v, lang, p.bank, e) } }.maxByOrNull { it.score }?.let { it to "meaning" } ?: return null
            return JSONObject().put("by", m.second).put("score", m.first.score).put("used", m.second == "words" || m.first.score >= AnswerBank.BOOK_COSINE).put("q", m.first.qa.question).put("a", m.first.qa.answer).put("id", m.first.qa.id)
        }
        File("build/rag_dump.jsonl").writeText(rows.indices.joinToString("\n") { i ->
            val q = rows[i].getString("q"); val asked = rows[i].getString("asked")
            val vo = old.copyOfRange(i * 256, i * 256 + 256); val vn = new.copyOfRange(i * 256, i * 256 + 256)
            val o = packs.flatMap { p -> p.searchHybrid(q, vo, k = 3).filter { p.accept(it, q) } }.sortedByDescending { it.score }.firstOrNull()
            val n = search.hits(asked, vn).firstOrNull { it.pack.accept(it.hit, asked) }?.hit
            JSONObject().put("q", q).put("asked", asked).put("oldBank", bank(q, vo)).put("newBank", bank(asked, vn))
                .put("oldId", o?.chunk?.id).put("old", o?.let { AnswerBank.sentences(q, it.chunk.text) })
                .put("newId", n?.chunk?.id).put("new", n?.let { AnswerBank.sentences(asked, it.chunk.text, 3) }).put("sure", n?.let { BookSearch.sure(it, asked) } ?: false).toString()
        })
    }
}
