package ai.anulm.mobile

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookLessonTest {
    private val en = Book.of("b1", "Magnets", Book.PHOTOS, listOf(
        BookPage(1, "Chapter 4\nFun with Magnets\nA magnet attracts things made of iron. Every magnet has two poles, a north pole and a south pole.\n" +
            "The poles of a magnet attract iron filings the most. A magnet that is free to turn points north and south."),
        BookPage(2, "Like poles of two magnets repel each other. Unlike poles of two magnets attract each other.\n" +
            "A compass has a small magnet in it. Sailors used a compass to find directions at sea, far from the land.")))

    private val hi = Book.of("b2", "चुंबक", Book.PHOTOS, listOf(
        BookPage(1, "अध्याय 4\nचुंबकों की खोज\nचुंबक लोहे की वस्तुओं को अपनी ओर खींचता है। हर चुंबक के दो ध्रुव होते हैं, उत्तरी ध्रुव और दक्षिणी ध्रुव।\n" +
            "चुंबक के ध्रुव लोहे के बुरादे को सबसे ज़्यादा खींचते हैं। स्वतंत्र रूप से लटका चुंबक हमेशा उत्तर-दक्षिण दिशा में रुकता है।\n" +
            "दो चुंबकों के समान ध्रुव एक-दूसरे को दूर धकेलते हैं। दो चुंबकों के असमान ध्रुव एक-दूसरे को खींचते हैं।")))

    @Test fun aBookPartBecomesStepsFromItsOwnText() {
        for (b in listOf(en, hi)) {
            val steps = BookLesson.steps(b, 0)
            assertTrue("${b.title}: ${steps.size} steps", steps.size >= 2)
            val text = b.pages.joinToString(" ") { it.text.replace("\n", " ") }
            for (s in steps) {
                assertTrue(s.q, s.q.contains("____"))
                assertTrue(s.answer, text.contains(s.answer))                        // the answer is the book's own word
                assertTrue(s.bit, s.bit.split(" ").take(3).joinToString(" ").let { text.contains(it) })
                assertTrue(s.hint, s.hint.contains(Regex("""(page|पन्ना) [12]""")))  // the hint points to the page
                if (s.type == "mcq") assertTrue(s.answer in s.options && s.options.size == 3)
                assertEquals(BookTagger.lang(text), s.lang)
                assertEquals(Learn.Verdict.RIGHT, Learn.judge(s, s.answer))
            }
        }
    }

    @Test fun titlesAndHeadingsAreNotTaught() {
        val page = "Diversity in the Living World\nLook closely at the veins of a leaf. In a hibiscus leaf the veins spread\n" +
            "like a net.\n2.1 Roots\nPlants with net-like veins usually have a tap root.\nWhat do you see?"
        assertEquals("Look closely at the veins of a leaf. In a hibiscus leaf the veins spread like a net. " +
            "Plants with net-like veins usually have a tap root.", BookLesson.prose(page))
        assertEquals("दो चुंबक पास लाओ। समान ध्रुव एक-दूसरे को दूर धकेलते हैं।",
            BookLesson.prose("अध्याय 4\nचुंबकों की खोज\nदो चुंबक पास लाओ। समान ध्रुव एक-\nदूसरे को दूर धकेलते हैं।"))
    }

    @Test fun bookLessonsHaveTheirOwnPackIds() {
        assertEquals("b1", BookLesson.bookId(BookLesson.packId("b1")))
        assertNull(BookLesson.bookId("class6_science"))
        assertTrue(BookLesson.steps(en, 5).isEmpty())
    }

    @Test fun starsAreKeptWithTheBook() {
        val b = en.copy(stars = mapOf(1 to 3))
        assertEquals(mapOf(1 to 3), Book.fromJson(JSONObject(b.toJson().toString())).stars)
        assertEquals(emptyMap<Int, Int>(), Book.fromJson(JSONObject(en.toJson().toString().replace(",\"stars\":{}", ""))).stars)   // books saved before stars
    }
}
