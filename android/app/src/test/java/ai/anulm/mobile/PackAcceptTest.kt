package ai.anulm.mobile

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PackAcceptTest {
    private val packs = File("src/main/assets/packs").listFiles { f -> f.name.startsWith("class6") }!!.map { f -> f.inputStream().use { StudyPack.read(it) } }
    private fun accepted(q: String) = packs.flatMap { p -> p.searchHybrid(q, null, k = 3).filter { p.accept(it, q) }.map { it.chunk.id } }

    @Test fun questionWordsAloneDoNotMatchAPassage() =
        assertTrue(accepted("How many legs does an insect have?").none { it.startsWith("c6hin") })

    @Test fun aRealTopicStillMatches() = assertFalse(accepted("मूसला जड़ और झकड़ा जड़ में क्या अंतर है?").isEmpty())
}
