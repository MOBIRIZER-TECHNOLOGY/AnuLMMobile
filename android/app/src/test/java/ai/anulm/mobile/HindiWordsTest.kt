package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class HindiWordsTest {
    /** The fast word list makes exactly the Devanagari search words StudyPack.tokens makes, on every bank row of the books. */
    @Test fun sameWordsAsTheSearch() {
        val packs = File("src/main/assets/packs").listFiles { f -> f.name.endsWith(".pack") }!!.map { f -> f.inputStream().use { StudyPack.read(it) } }
        var rows = 0
        for (p in packs) for (r in p.bank) for (t in listOf(r.question, r.answer)) {
            val fast = HashSet<String>().also { PageText.hindiWords(t, it) }
            val slow = StudyPack.tokens(t).filter { w -> w.all { it in 'ऀ'..'ॿ' } }.toSet()
            assertEquals(t, slow, fast)
            rows++
        }
        assert(rows > 4000)
        assertEquals(setOf("ज़मन".replace("़", "")), HashSet<String>().also { PageText.hindiWords("ज़मीन", it) })
    }
}
