package ai.anulm.mobile

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GamesTest {
    private val stories = Games.stories(File("src/main/assets/mystery_v1.json").readText())

    @Test fun everyStoryHasOneAnswerAndRightSums() {
        assertEquals(9, stories.size)
        for (s in stories) {
            assertEquals(s.id, s.clues.size, s.clues.map { it.out }.toSet().size)
            assertTrue(s.clues.all { c -> s.suspects.any { it.id == c.out } })
            assertEquals(s.suspects.size - 1, s.clues.size); s.culprit
            for (c in s.clues) {
                assertEquals(3, c.options.map { it.en }.toSet().size)
                c.calc?.let { assertEquals("${s.id}: $it", CopyCheck.value(it)!!, c.options[c.answer].en.toDouble(), 1e-9) }
                // the question itself never gives the answer away
                assertFalse("${s.id} ${c.q.en}", Regex("\\b${Regex.escape(c.options[c.answer].en)}\\b").containsMatchIn(c.tale.en + c.q.en))
                for (t in listOf(c.tale, c.q, c.why)) assertTrue(t.hi.any { it in 'ऀ'..'ॿ' } && t.en.none { it in 'ऀ'..'ॿ' })
            }
            assertTrue(s.end.en.isNotBlank() && s.intro.hi.isNotBlank())
        }
        assertEquals(listOf("monkey", "gardener", "tree", "salma", "firefly", "tara", "ravi", "sun", "kabir"), stories.map { it.culprit.id })
        assertEquals(listOf(3, 2, 2, 1), listOf(0, 1, 2, 3).map(Games::stars))
    }

    private val q = StudyPack.Question("x", "c", "hi", 3, "भूमध्य रेखा और प्रधान मध्याह्न रेखा क्या हैं?", emptyList(), emptyList(), "…",
        listOf(listOf("अक्षांश"), listOf("देशांतर"), listOf("ग्रीनविच", "लंदन")))

    @Test fun anuLearnsPointByPoint() {
        var r = Games.teach(Games.Round(q), "भूमध्य रेखा शून्य अक्षांश वाली रेखा है")
        assertEquals(setOf(0), r.found); assertFalse(r.over)
        assertTrue(Games.reply(r, true).let { "अक्षांश" in it && "देशांतर" !in it })
        r = Games.teach(r, "पता नहीं")
        assertTrue(Games.reply(r, true), "\"दे\" से शुरू" in Games.reply(r, true))
        r = Games.teach(r, "दूसरी शून्य देशांतर वाली है जो लंदन से जाती है")
        assertTrue(r.done && r.over); assertEquals(2, r.stars); assertTrue("समझ गई" in Games.reply(r, true))
        assertEquals(3, Games.teach(Games.Round(q), "अक्षांश देशांतर लंदन").stars)
    }

    @Test fun onlyQuestionsToExplainAreAsked() {
        for (lang in listOf("hi", "en")) {
            val all = Games.lessons(File("src/main/assets/packs").listFiles()!!.filter { "class6" in it.name }.map { f -> f.inputStream().use { StudyPack.read(it) } }, lang)
            assertTrue("$lang ${all.size}", all.size >= 10)
            assertTrue(all.all { l -> Games.teach(Games.Round(l), l.question).found.isEmpty() && Games.teach(Games.Round(l), l.answerText).done })
        }
    }

    @Test fun theQuestionAsksToTell() {
        assertEquals("चार लक्षण बताओ।", Games.spoken("चार लक्षण लिखो।")); assertEquals("नाम बताओ, उदाहरण दो।", Games.spoken("नाम लिखिए, उदाहरण दीजिए।"))
    }

    @Test fun afterFourGoesTheAnswerIsShown() {
        var r = Games.Round(q); repeat(Games.TRIES) { r = Games.teach(r, "मुझे नहीं पता") }
        assertTrue(r.over && !r.done); assertEquals(1, r.stars)
        assertTrue("मिलकर" in Games.reply(r, true) && "together" in Games.reply(r, false))
    }
}
