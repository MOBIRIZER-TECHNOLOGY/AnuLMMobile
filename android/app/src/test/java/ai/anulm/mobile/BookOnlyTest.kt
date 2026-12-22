package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookOnlyTest {
    @Test fun notInBookSpeaksTheQuestionsLanguage() {
        val hi = Assistant.notInBook("hi")
        assertEquals(Assistant.Kind.NOTE, hi.kind)
        assertEquals("यह किताब में नहीं मिला। कौन सा पाठ पढ़ें?", hi.text)
        assertTrue(hi.notInBook)                       // the chat shows "दूसरा पाठ", "पन्ने की फ़ोटो", "टीचर से पूछने को लिख लो" under it
        assertEquals("यह इस पाठ में नहीं मिला। कौन सा पाठ पढ़ें?", Assistant.notInBook("hi", chapter = true).text)
        val en = Assistant.notInBook("en")
        assertEquals("en", en.lang)
        assertEquals("I could not find this in the book. Which chapter shall we read?", en.text)
    }

    @Test fun otherAnswersAreNotNotInBook() {
        assertFalse(Assistant.Answer(Assistant.Kind.NOTE, "hi", "कुछ").notInBook)
    }
}
