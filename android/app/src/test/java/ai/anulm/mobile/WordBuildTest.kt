package ai.anulm.mobile

import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WordBuildTest {
    private fun steps(of: String) = ReadBasics.parse(File("src/main/assets/read_basics_${of}_v1.json").readText())

    @Test fun aHindiWordIsCutWhereAChildWritesIt() {
        assertEquals(listOf("कि", "ता", "ब"), WordBuild.pieces("किताब"))
        assertEquals(listOf("बि", "ल्ली"), WordBuild.pieces("बिल्ली"))
        assertEquals(listOf("घो", "ड़ा"), WordBuild.pieces("घोड़ा"))
        assertEquals(listOf("च", "श्मा"), WordBuild.pieces("चश्मा"))
        assertEquals(listOf("c", "a", "t"), WordBuild.pieces("cat"))
    }

    @Test fun everyWordCanBeBuiltAndHasTilesTooMany() {
        val r = Random(3)
        for (of in listOf("hi", "en")) for (s in steps(of)) if (s.id !in setOf("letters", "sentences", "story")) for (i in s.items) repeat(5) {
            val p = WordBuild.puzzle(i, r)
            assertEquals(i.answer, p.pieces.joinToString("")); val left = p.tiles.toMutableList(); assertTrue(p.pieces.all(left::remove))
            assertTrue("${i.answer} $left", left.size in 1..2 && left.none { it in p.pieces })
            assertTrue(p.tiles.take(p.pieces.size) != p.pieces)
        }
    }

    @Test fun theRoundKeepsToWhatTheChildReads() {
        val easy = steps("hi")[1].items.map { it.answer }
        for (found in listOf(null, 0, 1)) assertTrue(WordBuild.round(steps("hi"), found, Random(2)).let { r -> r.size == WordBuild.ROUND && r.all { it.word in easy } })
        assertTrue((0..40).flatMap { WordBuild.round(steps("hi"), 5, Random(it)) }.any { '्' in it.word })
    }

    @Test fun thePlacesThatAreRight() {
        val p = WordBuild.puzzle(steps("en")[1].items[0], Random(1))
        assertEquals(listOf(true, false, true), WordBuild.right(p, listOf("c", "u", "t")))
    }
}
