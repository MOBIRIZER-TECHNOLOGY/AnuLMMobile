package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The first screen's logic (AnuHome.kt, PhotoKind.kt): what a photo is guessed to be, heard numbers, the question of the day. */
class FirstScreenTest {
    @Test fun aPhotoIsGuessedFromItsLines() {
        assertEquals(PhotoKind.WORK, PhotoKind.guess(listOf("24 + 18 = 42", "42 - 7 = 35", "उत्तर 35")))
        assertEquals(PhotoKind.QUESTION, PhotoKind.guess(listOf("एक आयत की लंबाई 8 सेमी और चौड़ाई 5 सेमी है।", "उसका परिमाप ज्ञात कीजिए।")))
        assertEquals(PhotoKind.QUESTION, PhotoKind.guess(listOf("How many lines of symmetry does a square have?")))
        assertEquals(PhotoKind.PAGE, PhotoKind.guess(List(12) { "पौधे अपना भोजन स्वयं बनाते हैं। इस क्रिया को प्रकाश संश्लेषण कहते हैं।" }))
        assertEquals(PhotoKind.PAGE, PhotoKind.guess(emptyList()))
        assertEquals(listOf(PhotoKind.WORK, PhotoKind.PAGE, PhotoKind.QUESTION), PhotoKind.order(PhotoKind.WORK))
    }

    @Test fun aHeardNumberIsCheckedFirst() {
        assertTrue(HomeVoice.hasNumber("साठ में से बीस घटाओ"))
        assertTrue(HomeVoice.hasNumber("what is 3/5 plus 1/5"))
        assertFalse(HomeVoice.hasNumber("पौधे भोजन कैसे बनाते हैं"))
    }

    @Test fun theQuestionOfTheDayIsAnMcqOfTheLastChapter() {
        val pack = File("src/main/assets/packs/class6_science_v1.pack").inputStream().use { StudyPack.read(it) }
        val q = HomeQuiz.pick(pack, 4, "hi", 0)!!
        assertEquals(4, q.chapterNo)
        assertEquals("mcq", q.type)
        assertTrue(q.answer in q.options)
        assertEquals("hi", q.lang)
        assertTrue(q.id != HomeQuiz.pick(pack, 4, "hi", 1)!!.id || pack.learn.count { it.chapterNo == 4 && it.type == "mcq" && it.lang == "hi" } == 1)
        assertNull(HomeQuiz.pick(pack, 99, "hi", 0))
        assertNull(HomeQuiz.pick(null, 4, "hi", 0))
    }
}
