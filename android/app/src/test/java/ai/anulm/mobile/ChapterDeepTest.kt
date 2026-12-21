package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The chapter screen's parts on every pack in the app (21 Dec): what Class6LearnPacksTest does not check. Each test lists every
 * miss it finds, so one run shows them all.
 */
class ChapterDeepTest {
    private val packs = File("src/main/assets/packs").listFiles { f -> f.name.endsWith(".pack") }!!.sortedBy { it.name }
        .map { f -> f.inputStream().use { StudyPack.read(it) } }

    private fun norm(t: String) = Answers.words(t).joinToString(" ")
    private fun misses(what: String, m: List<String>) = assertTrue("$what: ${m.size}\n" + m.take(40).joinToString("\n"), m.isEmpty())

    /** Learn: every step has its bit, question, hint and explanation; a blank has its blank; a choice has two or more options,
     *  none the same as another, and the answer among them once. */
    @Test fun everyLearnStepIsWhole() {
        val m = ArrayList<String>()
        for (p in packs) for (s in p.learn) {
            val at = "${p.id} ${s.id}"
            if (s.bit.isBlank()) m += "$at: no bit"
            if (s.q.isBlank()) m += "$at: no question"
            if (s.hint.isBlank()) m += "$at: no hint"
            if (s.explain.isBlank()) m += "$at: no explanation"
            if (s.answer.isBlank()) m += "$at: no answer"
            if (s.type == "blank" && "____" !in s.q) m += "$at: a blank with no ____"
            if (s.type == "mcq") {
                if (s.options.size < 2) m += "$at: ${s.options.size} options"
                val n = s.options.map { norm(it) }
                if (n.toSet().size != n.size) m += "$at: options repeat ${s.options}"
                if (s.options.count { it == s.answer } != 1) m += "$at: answer \"${s.answer}\" is ${s.options.count { it == s.answer }} times in ${s.options}"
            }
        }
        misses("steps not whole", m)
    }

    /** The second rung of the hint ladder never is itself a right answer (it may name one of two points, not the answer). */
    @Test fun theSecondHintDoesNotGiveTheAnswerAway() {
        val m = ArrayList<String>()
        for (p in packs) for (s in p.learn.filter { it.type != "mcq" }) {
            val clue = HintLadder.clue(s, "कुछ और", emptyList(), s.lang) ?: continue
            if (Learn.judge(s, clue) == Learn.Verdict.RIGHT) m += "${p.id} ${s.id}: \"$clue\" is marked right"
        }
        misses("clues that are answers", m)
    }

    /** Practice: no question twice in a chapter's set, and a choice's options are different. */
    @Test fun aPracticeSetHasNoRepeats() {
        val m = ArrayList<String>()
        for (p in packs) for (lang in listOf("hi", "en")) for (ch in ChapterInfo.of(p)) {
            val l = Learn.langFor(p, ch.no, lang)
            val qs = Practice.fromChapter(p, ch.no, l)
            val seen = qs.map { norm(it.q) }
            if (seen.toSet().size != seen.size) m += "${p.id} $l ch${ch.no}: a question twice: " + seen.groupBy { it }.filter { it.value.size > 1 }.keys
            for (q in qs.filter { it.kind == "mcq" }) {
                val n = q.options.map { norm(it) }
                if (n.toSet().size != n.size) m += "${p.id} $l ch${ch.no}: options repeat ${q.options}"
            }
        }
        misses("practice repeats", m)
    }

    /** "इस पर पूछो" (onlyChapter): the chapter's own passages, questions and steps only. Its bank keeps the rows with no chapter
     *  (chapter 0): in a pack whose bank has chapter numbers, none of another chapter. */
    @Test fun aChapterChatKeepsToItsChapter() {
        val m = ArrayList<String>()
        for (p in packs) for (ch in ChapterInfo.of(p)) {
            val o = p.onlyChapter(ch.no)
            if (o.chunks.any { it.chapterNo != ch.no }) m += "${p.id} ch${ch.no}: a passage of another chapter"
            if (o.learn.any { it.chapterNo != ch.no }) m += "${p.id} ch${ch.no}: a step of another chapter"
            if (o.bank.any { it.chapterNo != ch.no }) m += "${p.id} ch${ch.no}: a bank row of another chapter, or of none"
            if (p.chunks.any { it.chapterNo == ch.no } && o.chunks.isEmpty()) m += "${p.id} ch${ch.no}: no passage"
        }
        misses("chapter chats", m)
    }

    /** Read aloud: every word of a step's bit and question is said (a Hindi word with no sound would be skipped). */
    @Test fun everyStepIsReadAloudWordForWord() {
        val word = Regex("""[\u0900-\u0963\u0970-\u097F]+|[A-Za-z]+(?:'[A-Za-z]+)?""")
        val m = ArrayList<String>()
        var n = 0
        for (p in packs) for (s in p.learn) {
            val text = s.bit + " " + s.q.replace("____", if (s.lang == "hi") "खाली जगह" else "blank")
            // English words come from Kokoro's word list, downloaded with the voice (not here): any word stands in for it, so this
            // checks the Hindi words, which are made by rule (HindiG2p)
            val said = VoiceText.sentences(text, s.lang) { it }.sumOf { it.words.size }
            // numbers are said as words (VoiceText.numbers), so they are counted on the text as it is said
            val want = word.findAll(VoiceText.numbers(text, s.lang)).count()
            if (said != want) m += "${p.id} ${s.id}: $said of $want words said: $text"
            n++
        }
        assertTrue(n > 300)
        misses("words not said", m)
    }

    /** What the chapter screen lists: every chapter has a title in the language it opens in, and its numbers are unique. */
    @Test fun everyChapterHasATitle() {
        val m = ArrayList<String>()
        for (p in packs) {
            val chs = ChapterInfo.of(p)
            if (chs.map { it.no }.toSet().size != chs.size) m += "${p.id}: a chapter number twice"
            for (ch in chs) for (lang in listOf("hi", "en")) {
                val l = Learn.langFor(p, ch.no, lang)
                if (ch.title(l).isBlank()) m += "${p.id} ch${ch.no} $l: no title"
            }
        }
        misses("chapters without titles", m)
    }

    /** Where the bank has no chapter numbers, a chapter chat carries the whole book's bank (a finding for the PC, 21 Dec). */
    /** These banks have no chapter numbers (the PC's data, docs/TODO.md): their chapter chats answer from the passages alone. */
    @Test fun banksWithoutChapterNumbersAreKnown() {
        val whole = packs.filter { p -> p.bank.isNotEmpty() && p.bank.all { it.chapterNo == 0 } }.map { it.id }.sorted()
        assertEquals(listOf("class6_english", "class6_hindi"), whole)
    }

    /** A chapter chat's suggestions (KidSuggest: two topics, then the chapter) each find a passage of that chapter by name, so
     *  they are answered from the book: "a, an और the का प्रयोग के बारे में बताओ" went to the model, which said "a + b = c" (22 Dec). */
    @Test fun aChapterSuggestionFindsItsPassage() {
        val m = ArrayList<String>()
        for (p in packs) for (ch in ChapterInfo.of(p)) for (lang in listOf("hi", "en")) {
            val o = p.onlyChapter(ch.no)
            fun en(t: String) = lang != "hi" || t.none { it in '\u0900'..'\u097F' }
            fun about(t: String) = if (en(t)) "Tell me about ${if (t.length > 1 && t[1].isLowerCase()) t.replaceFirstChar { it.lowercaseChar() } else t}"
                else HindiAsk.about(t)
            val topics = (if (lang == "hi") ch.topicsHi else ch.topics).ifEmpty { ch.topics }.filter { it.isNotBlank() }.distinct()
            val title = ch.title(lang)
            val asks = topics.take(2).map { about(it) } + (if (en(title)) "Explain $title in simple words" else "$title आसान शब्दों में समझाओ")
            for (q in asks) {
                val found = o.chapter(q).ifEmpty { o.topic(q) }
                if (found.isEmpty()) m += "${p.id} ch${ch.no} $lang: \"$q\" finds no passage"
                else if (found.any { it.chapterNo != ch.no }) m += "${p.id} ch${ch.no} $lang: \"$q\" finds another chapter"
            }
        }
        misses("suggestions with no passage", m)
    }

    /** A topic named inside another question is no match: "भिन्न" is also "different". */
    @Test fun aTopicWordInsideAnotherQuestionIsNoMatch() {
        val maths = packs.first { it.id == "class6_maths" }
        val sci = packs.first { it.id == "class6_science" }
        assertTrue(sci.topic("वाष्पन के बारे में बताओ").isNotEmpty())
        assertTrue(sci.topic("पौधों में वाष्पन क्यों होता है और कब?").isEmpty())
        assertTrue(maths.topic("पौधे भिन्न क्यों होते हैं").isEmpty())
    }
}
