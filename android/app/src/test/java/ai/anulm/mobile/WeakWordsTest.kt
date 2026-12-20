package ai.anulm.mobile

import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeakWordsTest {
    private val all = ('a'..'l').map { "$it" }

    @Test fun theMissedOnesComeFirstAndTheRoundIsAlwaysFull() {
        for (n in 0..all.size) repeat(20) { seed -> val weak = all.take(n); val r = WeakWords.round(all, weak, 6, Random(seed)) { it }
            assertEquals(6, r.toSet().size); assertEquals(weak.take(3), r.take(minOf(n, 3))); if (n <= 9) assertTrue(r.drop(3).none { it in weak }) }
        assertEquals(6, WeakWords.round(all, listOf("gone"), 6, Random(1)) { it }.size)
    }

    @Test fun oneLeavesWhenItIsRight() {
        assertEquals(listOf("b", "n"), WeakWords.after(listOf("a", "b"), mapOf("a" to true, "n" to false, "c" to true)))
        // missed again: it waits behind the others
        assertEquals(listOf("b", "a"), WeakWords.after(listOf("a", "b"), mapOf("a" to false)))
    }

    @Test fun theyAreKept() {
        val kv = MapKeyValue(); WeakWords.Store(kv, "x").mark(mapOf("घर" to false, "नल" to true, "Reena is my sister. … is tall." to false))
        assertEquals(listOf("घर", "Reena is my sister. … is tall."), WeakWords.Store(kv, "x").weak); assertTrue(WeakWords.Store(kv, "y").weak.isEmpty())
        // the sign between the kept words is in none of them
        for (f in listOf("word_play_hi", "word_play_en", "india_hi", "india_en")) assertTrue(WordPlay.parse(File("src/main/assets/${f}_v1.json").readText()).all { s -> s.words.none { '|' in it.word } })
    }
}
