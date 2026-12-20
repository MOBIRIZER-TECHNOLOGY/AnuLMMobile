package ai.anulm.mobile

import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadBasicsTest {
    private val steps = ReadBasics.parse(File("src/main/assets/read_basics_hi_v1.json").readText())

    private val english = ReadBasics.parse(File("src/main/assets/read_basics_en_v1.json").readText())

    /** Spellings that sound the same when spoken must not both be choices. */
    private fun sound(t: String) = t.replace('ी', 'ि').replace('ू', 'ु').replace('ई', 'इ').replace('ऊ', 'उ').replace('ष', 'श').replace('ँ', 'ं').replace("ज़", "ज").replace("फ़", "फ")

    @Test fun everyItemHasOneRightChoiceThatSoundsDifferent() {
        assertEquals(listOf("letters", "matras", "words", "joined", "sentences", "story"), steps.map { it.id })
        for (s in steps) {
            assertTrue("${s.id} ${s.items.size}", s.items.size >= 14)
            assertEquals(s.items.size, s.items.map { it.say + it.text }.toSet().size)
            for (i in s.items) {
                assertEquals("${s.id} ${i.say}", 3, i.options.map(::sound).toSet().size)
                assertTrue(i.answer in i.options); assertTrue(i.say, (i.say + i.text + i.options.joinToString("")).none { it in 'a'..'z' || it in 'A'..'Z' })
                when (s.id) {
                    "letters" -> assertTrue(i.say, i.answer.length == 1 && i.say.matches(Regex("${i.answer} से ${i.answer}.+")))
                    "sentences" -> { assertTrue(i.text, i.answer in i.text); assertTrue(i.say.endsWith("?")) }
                    "story" -> { assertEquals(i.text, 5, i.text.count { it == '।' }); assertTrue(i.say.endsWith("?") && i.options.none { it != i.answer && it in i.text }) }
                    else -> { assertEquals(i.answer, i.say); assertEquals("", i.text) }
                }
            }
        }
        val sign = Regex("[\u093E-\u094D]")
        assertTrue(steps[1].items.all { sign.containsMatchIn(it.answer) && '्' !in it.answer })
        assertTrue(steps[2].items.all { i -> i.options.none { sign.containsMatchIn(it) } })
        assertTrue(steps[3].items.all { '्' in it.answer })
    }

    @Test fun everyEnglishItemHasOneRightChoice() {
        assertEquals(listOf("letters", "words", "longer", "sentences", "story"), english.map { it.id })
        for (s in english) {
            assertTrue("${s.id} ${s.items.size}", s.items.size >= 14)
            assertEquals(s.items.size, s.items.map { it.say + it.text }.toSet().size)
            for (i in s.items) {
                assertEquals("${s.id} ${i.say}", 3, i.options.map { it.lowercase() }.toSet().size)
                assertTrue(i.say, (i.say + i.text + i.options.joinToString("")).none { it in 'ऀ'..'ॿ' })
                when (s.id) {
                    "letters" -> assertTrue(i.say, i.answer.length == 1 && i.say.matches(Regex("${i.answer.uppercase()}(ed)? for ${i.answer}.+")))
                    "sentences" -> { assertTrue(i.text, i.answer.removePrefix("He ") in i.text); assertTrue(i.say.endsWith("?")) }
                    "story" -> { assertEquals(i.text, 5, i.text.count { it == '.' }); assertTrue(i.say.endsWith("?")) }
                    "words" -> assertTrue(i.options.all { it.length in 3..4 } && i.answer == i.say)
                    else -> assertEquals(i.answer, i.say)
                }
            }
        }
    }

    @Test fun theCheckFindsTheFirstStepThatIsHard() {
        for (can in 0..steps.size) {
            var c = ReadBasics.check(steps.size); var asked = 0
            while (!c.done) { c = ReadBasics.answer(c, c.at < can); asked++ }
            assertEquals(can, c.found); assertTrue("$can: $asked", asked <= 6)
        }
        // right once, then wrong: the step is not known
        assertEquals(2, listOf(true, false).fold(ReadBasics.check(5)) { c, ok -> ReadBasics.answer(c, ok) }.high)
    }

    @Test fun aRoundHasDifferentItems() {
        for (s in steps + english) repeat(50) { val r = ReadBasics.round(s, Random(it)); assertEquals(ReadBasics.ROUND, r.toSet().size); assertTrue(r.all { q -> q.answer in q.options }) }
    }

    @Test fun aWordIsSpokenInASentence() {
        assertEquals("यह शब्द है: किताब।", ReadBasics.cue(steps[1].items[0], "hi")); assertEquals("The word is cat.", ReadBasics.cue(english[1].items[0], "en"))
        assertEquals("क से कबूतर", ReadBasics.cue(steps[0].items[0], "hi")); assertEquals(steps[4].items[0].say, ReadBasics.cue(steps[4].items[0], "hi"))
    }

    @Test fun whatIsFoundIsKept() {
        val kv = MapKeyValue(); val s = ReadBasics.Store(kv, "hi")
        assertNull(s.found); s.found = 2; s.pass("words"); s.pass("joined"); assertEquals(2, s.found); assertEquals(setOf("words", "joined"), s.passed())
        assertNull(ReadBasics.Store(kv, "en").found)
        s.clear(); assertNull(s.found); assertTrue(s.passed().isEmpty())
    }
}
