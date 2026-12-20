package ai.anulm.mobile

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BetterEnglishTest {
    private fun b(t: String) = BetterEnglish.of(t)?.text

    @Test fun theUsualSlipsAreSaidBetter() {
        assertEquals("My name is Riya.", b("my name Riya"))
        assertEquals("I live in Patna.", b("I am live in Patna."))
        assertEquals("I am in class six.", b("i in class six"))
        assertEquals("I am from Patna.", b("I from Patna"))
        assertEquals("I like to play cricket.", b("I like play cricket"))
        assertEquals("My mother cooks food.", b("my mother cook food"))
        assertEquals("She goes to school.", b("she go to school"))
        assertEquals("My father is a farmer.", b("my father farmer"))
        assertEquals("My father is a farmer.", b("My father is farmer"))
        assertEquals("I have a fever.", b("I have fever"))
        assertEquals("I want a pen.", b("I want pen"))
        assertEquals("I have two brothers and I am happy.", b("I has two brothers and i happy"))
    }

    /** A right sentence is left alone: every example answer and every practice sentence of the app. */
    @Test fun rightSentencesAreLeftAlone() {
        val a = File("src/main/assets")
        val talk = SpeakEnglish.parseTalk(File(a, "talk_en_v1.json").readText()).flatMap { s -> s.turns.flatMap { listOf(it.say, it.sample) } }
        val say = SpeakEnglish.parse(File(a, "speak_en_v1.json").readText()).flatMap { it.en }
        for (t in talk + say + listOf("My name is Riya", "I am playing", "My mother is cooking", "I am a student", "He likes to read", "yes", "", "I'm fine"))
            assertNull("$t -> ${b(t)}", BetterEnglish.of(t))
    }

    @Test fun atMostTwoReasonsInHindi() {
        val r = BetterEnglish.of("my name Riya and I am live in Patna and I like play and I have dog")!!
        assertEquals("My name is Riya and I live in Patna and I like to play and I have a dog.", r.text)
        assertEquals(2, r.tips.size)
        assertTrue(r.tips.all { t -> t.any { it in 'ऀ'..'ॿ' } })
    }

    /** Every conversation can be finished with its own example answers, and has its Hindi. */
    @Test fun everySceneIsComplete() {
        val scenes = SpeakEnglish.parseTalk(File("src/main/assets/talk_en_v1.json").readText())
        assertEquals(14, scenes.size); assertEquals(14, scenes.map { it.id }.toSet().size)
        for (s in scenes) { assertTrue(s.id, s.turns.size >= 3 && s.emoji.isNotEmpty())
            for (t in s.turns) { assertTrue("${s.id}: ${t.sample}", SpeakEnglish.answers(t, t.sample)); assertTrue(t.say, listOf(t.hi, t.hint).all { h -> h.any { it in 'ऀ'..'ॿ' } }) } }
    }

    @Test fun starsForAConversation() {
        fun said(vararg first: Boolean) = first.map { SpeakEnglish.Said("x", it, null) }
        assertEquals(3, SpeakEnglish.talkStars(said(true, true, true)))
        assertEquals(2, SpeakEnglish.talkStars(said(true, true, false)))
        assertEquals(1, SpeakEnglish.talkStars(said(false, false, false)))
        val end = SpeakEnglish.talkEnd(listOf(SpeakEnglish.Said("my name Riya", true, "My name is Riya."), SpeakEnglish.Said("", false, null)))
        assertTrue(end, "2 में से 1" in end && "My name is Riya." in end)
    }
}
