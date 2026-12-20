package ai.anulm.mobile

import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WordPlayTest {
    private val english = WordPlay.parse(File("src/main/assets/word_play_en_v1.json").readText())
    private val steps = WordPlay.parse(File("src/main/assets/word_play_hi_v1.json").readText())

    @Test fun everyWordHasThreeChoicesThatSoundDifferent() {
        assertEquals(listOf("opposite", "same", "number", "gender", "idiom", "riddle"), steps.map { it.id })
        for (s in steps) {
            assertTrue("${s.id} ${s.words.size}", s.words.size >= 2 * WordPlay.ROUND)
            assertEquals(s.words.size, s.words.map { it.word }.toSet().size); assertEquals(s.words.size, s.words.map { it.answer }.toSet().size)
            for (w in s.words) {
                val all = w.wrong + w.answer + w.word
                assertEquals("$all", 4, all.toSet().size); assertEquals("$all", 3, (w.wrong + w.answer).map(LevelCheck::bare).toSet().size)
                assertTrue("$all", (all.joinToString("") + w.eg).none { it in 'a'..'z' || it in 'A'..'Z' }); assertEquals(s.id == "idiom", w.eg.isNotEmpty())
                for (t in listOf(s.ask(w), s.why(w))) assertTrue(t, (w.word in t || s.id == "riddle") && '{' !in t); assertTrue(w.word in s.ask(w) && w.answer in s.why(w))
            }
        }
    }

    /** No wrong choice may be right too: not a pair that this very list teaches. */
    @Test fun noWrongChoiceIsRight() {
        for (s in steps) { val pairs = s.words.flatMap { listOf(it.word to it.answer, it.answer to it.word) }.toSet(); for (w in s.words) for (x in w.wrong) assertTrue("${w.word} $x", (w.word to x) !in pairs) }
        val same = steps.first { it.id == "same" }.words.associate { it.word to it.answer }
        for (w in steps.first { it.id == "opposite" }.words) for (x in w.wrong) assertTrue("${w.word}: $x means ${w.answer}", same[x] != w.answer && same[w.answer] != x)
    }

    @Test fun aRoundHasDifferentWords() {
        for (s in steps + english + india("hi")) repeat(50) { k -> val r = WordPlay.round(s, r = Random(k)); assertEquals(WordPlay.ROUND, r.toSet().size); for (w in r) WordPlay.item(s, w, Random(k)).let { assertTrue(it.answer in it.options && it.options.size == 3) } }
    }

    @Test fun everyEnglishWordHasOneRightChoice() {
        assertEquals(listOf("opposite", "many", "article", "pronoun", "past", "riddle"), english.map { it.id })
        for (s in english) {
            assertTrue("${s.id} ${s.words.size}", s.words.size >= 2 * WordPlay.ROUND); assertEquals(s.words.size, s.words.map { it.word }.toSet().size)
            for (w in s.words) {
                val all = w.wrong + w.answer
                assertEquals("$all", 3, all.map { it.lowercase() }.toSet().size); assertTrue("$all", (all.joinToString("") + w.word + w.eg + s.why(w)).none { it in 'ऀ'..'ॿ' })
                for (t in listOf(s.ask(w), s.ask(w, "en"), s.why(w))) assertTrue(t, '{' !in t); assertTrue(w.word in s.ask(w, "en") && w.answer in s.why(w))
                assertTrue(s.ask(w, "en"), s.ask(w, "en").none { it in 'ऀ'..'ॿ' })
            }
        }
        for (w in english.first { it.id == "article" }.words) { val vowel = w.word[0] in "aeiou" && w.word !in listOf("uniform", "university") || w.word == "hour"; assertEquals((if (vowel) "an " else "a ") + w.word, w.answer) }
        val opp = english.first { it.id == "opposite" }.words; for (w in opp) for (x in w.wrong) assertTrue("${w.word} $x", opp.none { it.word == w.word && it.answer == x || it.word == x && it.answer == w.word })
    }

    private fun india(of: String) = WordPlay.parse(File("src/main/assets/india_${of}_v1.json").readText())

    @Test fun theFactsStandInBothLanguages() {
        val hi = india("hi"); val en = india("en"); assertEquals(listOf("capital", "symbol", "people", "home"), hi.map { it.id }); assertEquals(hi.map { it.id }, en.map { it.id })
        for ((a, b) in hi zip en) {
            assertEquals(a.words.size, b.words.size); assertTrue(a.words.size >= 2 * WordPlay.ROUND)
            for (s in listOf(a, b)) { assertEquals(s.words.size, s.words.map { it.word }.toSet().size); for (w in s.words) { assertEquals("${w.word} ${w.wrong}", 3, (w.wrong + w.answer).toSet().size)
                assertTrue(s.ask(w), '{' !in s.ask(w) && s.ask(w).endsWith("?")); assertTrue(s.why(w), '{' !in s.why(w) && (s.id == "symbol" || s.why(w).contains(w.answer, ignoreCase = true))) } }
            for (w in a.words) assertTrue(w.word, (w.word + w.answer + w.eg).none { it in 'a'..'z' }); for (w in b.words) assertTrue(w.word, (w.word + w.answer + w.eg).none { it in 'ऀ'..'ॿ' })
        }
        // no state has the capital of another one as its own
        assertEquals(hi[0].words.size, hi[0].words.map { it.answer }.toSet().size)
    }
}
