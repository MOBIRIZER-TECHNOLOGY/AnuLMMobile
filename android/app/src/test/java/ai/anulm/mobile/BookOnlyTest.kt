package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookOnlyTest {
    @Test fun notInBookSpeaksTheQuestionsLanguage() {
        val hi = Assistant.notInBook("hi")
        assertEquals(Assistant.Kind.NOTE, hi.kind)
        assertEquals("यह किताब में नहीं मिला।", hi.text)
        assertTrue(hi.notInBook)                       // the chat shows "अनु, अपनी तरफ़ से बताओ" under it
        val en = Assistant.notInBook("en")
        assertEquals("en", en.lang)
        assertEquals("I could not find this in the book.", en.text)
    }

    @Test fun otherAnswersAreNotNotInBook() {
        assertFalse(Assistant.Answer(Assistant.Kind.NOTE, "hi", "कुछ").notInBook)
    }
}
