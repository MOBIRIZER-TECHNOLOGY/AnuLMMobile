package ai.anulm.mobile

import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DictationTest {
    private val words = WordBuild.words(ReadBasics.parse(File("src/main/assets/read_basics_hi_v1.json").readText()), 1)

    @Test fun aRoundHasDifferentWordsAndTheMissedOnesFirst() {
        val weak = words.map { it.answer }.distinct().takeLast(5)
        repeat(50) { seed -> val r = Dictation.round(words, weak, Random(seed)).map { it.answer }
            assertEquals(Dictation.COUNT, r.toSet().size); assertEquals(weak.take(3), r.take(3)); assertTrue(r.drop(3).none { it in weak }) }
        assertEquals(Dictation.COUNT, Dictation.round(words, listOf("कोई और शब्द"), Random(1)).size)
    }

    @Test fun aWordLeavesWhenItIsWrittenRight() {
        assertEquals(listOf("घर", "नल"), Dictation.weak(listOf("कमल", "घर"), mapOf("कमल" to true, "नल" to false, "बस" to true)))
        // missed again: it waits behind the others
        assertEquals(listOf("घर", "कमल"), Dictation.weak(listOf("कमल", "घर"), mapOf("कमल" to false)))
    }

    @Test fun theMissedWordsAreKept() {
        val kv = MapKeyValue(); Dictation.Store(kv, "hi").weak = listOf("घर", "नल")
        assertEquals(listOf("घर", "नल"), Dictation.Store(kv, "hi").weak); assertTrue(Dictation.Store(kv, "en").weak.isEmpty())
    }
}
