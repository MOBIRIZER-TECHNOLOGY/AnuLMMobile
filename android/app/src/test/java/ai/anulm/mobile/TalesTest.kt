package ai.anulm.mobile

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TalesTest {
    private val json = File("src/main/assets/tales_v1.json").readText()

    @Test fun everyTaleHasThreeQuestionsInBothLanguages() {
        val hi = Tales.parse(json, "hi"); val en = Tales.parse(json, "en")
        assertEquals(hi.map { it.id }, en.map { it.id }); assertEquals(hi.size, hi.map { it.id }.toSet().size); assertTrue(hi.size >= 8)
        for (t in hi + en) {
            assertEquals(t.title, 3, t.asks.size); assertTrue(t.title, t.text.length in 150..700 && t.moral.isNotBlank())
            for (q in Tales.items(t)) { assertEquals("${q.q} ${q.options}", 3, q.options.toSet().size); assertTrue(q.answer in q.options && q.q.endsWith("?")) }
        }
        for (t in hi) assertTrue(t.title, (t.title + t.text + t.moral + t.asks.joinToString { it.q + it.answer + it.wrong }).none { it in 'a'..'z' })
        for (t in en) assertTrue(t.title, (t.title + t.text + t.moral + t.asks.joinToString { it.q + it.answer + it.wrong }).none { it in 'ऀ'..'ॿ' })
    }
}
