package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UkEnglishTest {
    @Test fun usFormsFoldToUk() {
        assertEquals("colour", UkEnglish.uk("color"))
        assertEquals("favourites", UkEnglish.uk("favorites"))
        assertEquals("maths", UkEnglish.uk("math"))
        assertEquals("colour", UkEnglish.uk("colour"))
        assertEquals("size", UkEnglish.uk("size"))
        assertEquals("class", UkEnglish.uk("class"))
    }

    @Test fun aChildSayingTheUsFormIsRight() {
        // the ear writes US spellings: the UK sentence is still read right
        assertEquals(100, ReadAloud.check("My favourite colour is blue.", "my favorite color is blue", 0.0).percent)
        assertEquals(100, ReadAloud.check("I like maths.", "I like math", 0.0).percent)
        assertTrue(ReadAloud.words("Grey colours").containsAll(listOf("grey", "colours")))
    }
}
