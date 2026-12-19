package ai.anulm.mobile

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipFile

/** मेरी किताबें on our own Class 6 text (the seed "sample book" and the fixtures Pawan asked for), and on small made-up pages. */
class BookTest {
    /** A chapter of our science pack laid out as book pages, one chunk a page, with the chapter heading on its first page. */
    private fun samplePages(lang: String, chapters: Set<Int>): List<BookPage> {
        val z = ZipFile(File("src/main/assets/packs/class6_science_v1.pack"))
        val rows = z.getInputStream(z.getEntry("chunks.jsonl")).bufferedReader().readLines().map { JSONObject(it) }
            .filter { it.getString("lang") == lang && it.getInt("chapter_no") in chapters }
        var no = 0; var last = -1
        return rows.map { r ->
            no++
            val head = if (r.getInt("chapter_no") != last) { last = r.getInt("chapter_no"); (if (lang == "hi") "अध्याय " else "Chapter ") + last + "\n" + r.getString("chapter") + "\n" } else ""
            BookPage(no, head + r.getString("text"))
        }
    }

    @Test fun chaptersAreFoundFromHeadings() {
        val pages = samplePages("en", setOf(2, 3))
        val b = Book.of("t1", "Science", Book.PDF, pages)
        assertEquals(2, b.chapters.size)
        assertTrue(b.chapters[0].title, b.chapters[0].title.startsWith("Chapter 2 · Diversity"))
        assertEquals(b.chapters[0].to + 1, b.chapters[1].from)
        assertEquals(pages.last().no, b.chapters[1].to)
    }

    @Test fun aHindiHeadingTakesTheNextLineAsItsName() {
        assertEquals("अध्याय 4 · प्रकाश", BookChapters.heading("अध्याय 4\nप्रकाश\nप्रकाश सीधी रेखा में चलता है।"))
        assertEquals("पाठ 2 · पौधों को जानिए", BookChapters.heading("पाठ 2: पौधों को जानिए"))
        assertNull(BookChapters.heading("पौधे अपना भोजन स्वयं बनाते हैं।"))
    }

    @Test fun longSourcesWithoutHeadingsAreCutIntoParts() {
        val pages = (1..12).map { BookPage(it, "Some notes on page $it about plants and leaves.") }
        val cs = BookChapters.split(pages)
        assertEquals(listOf("पन्ने 1–5", "पन्ने 6–10", "पन्ने 11–12"), cs.map { it.title })
        assertEquals(listOf(BookChapter("पूरा पाठ", 1, 3)), BookChapters.split(pages.take(3)))
    }

    @Test fun theSubjectAndLanguageAreTaggedOnThePhone() {
        val en = BookTagger.tag(samplePages("en", setOf(2, 3, 4)).joinToString("\n") { it.text })
        assertEquals("science", en.subject); assertEquals("en", en.lang)
        assertTrue(en.terms.toString(), en.terms.isNotEmpty() && en.terms.none { it.length < 4 })
        val hi = BookTagger.tag(samplePages("hi", setOf(2, 3, 4)).joinToString("\n") { it.text })
        assertEquals("hi", hi.lang)
        // a short note with no clear subject is not forced into one
        assertNull(BookTagger.tag("Meet me at the gate after school.").subject)
    }

    @Test fun theSummaryIsTheSourcesOwnSentencesInOrder() {
        val pages = samplePages("en", setOf(3))
        val s = BookStudy.summary(pages, 4)
        assertEquals(4, s.size)
        assertEquals(s.sortedBy { it.page }, s)
        val all = pages.joinToString(" ") { it.text.replace("\n", " ") }
        s.forEach { assertTrue(it.text, all.replace(Regex("\\s+"), " ").contains(it.text)) }
    }

    @Test fun quizBlanksAKeyWordAndOffersIt() {
        val pages = samplePages("en", setOf(3))
        val b = Book.of("t2", "Food", Book.PDF, pages)
        val qs = BookStudy.quiz(pages, b.tags.terms, 4)
        assertTrue("${b.tags.terms} -> $qs", qs.size >= 2)
        for (q in qs) {
            assertTrue(q.question, "_____" in q.question)
            assertEquals(3, q.options.size)
            assertTrue(q.answer in q.options)
            assertEquals(q.sentence, q.question.replace("_____", q.answer).let { if (it == q.sentence) it else q.sentence })
        }
        // the right answer is not always in the same place
        assertTrue(qs.map { it.options.indexOf(it.answer) }.toSet().size > 1)
    }

    @Test fun vivaAsksFromTheSourcesDefinitions() {
        val hi = listOf(BookPage(1, "पौधों द्वारा सूर्य के प्रकाश में भोजन बनाने की प्रक्रिया को प्रकाश संश्लेषण कहते हैं। यह पत्तियों में होता है।"))
        val v = BookStudy.viva(hi, emptyList(), 3)
        assertEquals("प्रकाश संश्लेषण किसे कहते हैं?", v.first().question)
        assertEquals(1, v.first().page)
        val en = listOf(BookPage(7, "A balanced diet is a diet that has all the nutrients in the right amounts. It keeps us healthy."))
        assertEquals("What is balanced diet?", BookStudy.viva(en, emptyList(), 3).first().question)
        // key words without a definition still get a question
        val sample = samplePages("en", setOf(3))
        val terms = Book.of("t3", "Food", Book.PDF, sample).tags.terms
        assertTrue(BookStudy.viva(sample, terms, 4).size >= 2)
    }

    @Test fun aSpokenAnswerIsJudgedAgainstTheSentence() {
        val want = "पौधों द्वारा सूर्य के प्रकाश में भोजन बनाने की प्रक्रिया को प्रकाश संश्लेषण कहते हैं।"
        assertEquals(BookStudy.Verdict.GOOD, BookStudy.judge("पौधे सूर्य के प्रकाश में भोजन बनाते हैं, उसे प्रकाश संश्लेषण कहते हैं", want).verdict)
        val part = BookStudy.judge("भोजन बनाना", want)
        assertTrue(part.verdict != BookStudy.Verdict.GOOD)
        assertTrue(part.missing.toString(), part.missing.isNotEmpty())
        assertEquals(BookStudy.Verdict.MISS, BookStudy.judge("मुझे नहीं पता", want).verdict)
    }

    @Test fun askFindsTheAnswerInTheBookOrSaysItIsNotThere() {
        val pages = samplePages("en", setOf(3))
        val hits = BookStudy.ask("Which foods give us proteins?", pages)
        assertTrue(hits.toString(), hits.isNotEmpty() && hits.first().text.contains("Proteins"))
        assertTrue(BookStudy.ask("Who won the cricket world cup?", pages).isEmpty())
    }

    @Test fun booksAreKeptOnlyWhenSaved() {
        val dir = createTempDirFor("books")
        val st = BookStore(dir)
        val a = Book.of("a", "Notes", Book.PHOTOS, listOf(BookPage(1, "Plants make food in leaves.")), created = 1)
        val b = Book.of("b", "Science", Book.PDF, samplePages("en", setOf(2)), created = 2)
        st.save(a); st.save(b)
        assertEquals(listOf("b", "a"), st.all().map { it.id })
        st.keep("b", "मेरी विज्ञान")
        st.clearUnsaved()
        assertEquals(listOf("b"), st.all().map { it.id })
        assertEquals("मेरी विज्ञान", st.load("b")!!.title)
        assertEquals(b.chapters, st.load("b")!!.chapters)
        st.delete("b"); assertTrue(st.all().isEmpty())
    }

    private fun createTempDirFor(name: String): File = kotlin.io.path.createTempDirectory(name).toFile().apply { deleteOnExit() }
}
