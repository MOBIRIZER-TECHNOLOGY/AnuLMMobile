package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

/** What the Hindi ear writes for spoken onboarding answers, Devanagari for English words too. */
class OnboardHearTest {
    @Test fun language() {
        assertEquals("hi", OnboardHear.lang("हिंदी में"))
        assertEquals("en", OnboardHear.lang("इंग्लिश"))
        assertEquals("en", OnboardHear.lang("English please"))
        assertNull(OnboardHear.lang("पता नहीं"))
    }

    @Test fun nameFromASentenceOrAlone() {
        assertEquals("आरव", OnboardHear.name("मेरा नाम आरव है"))
        assertEquals("आरव", OnboardHear.name("आरव"))
        assertEquals("प्रिया कुमारी", OnboardHear.name("मेरा नाम प्रिया कुमारी है।"))
        assertEquals("Aarav", OnboardHear.name("my name is aarav"))
        assertNull(OnboardHear.name("मेरा नाम है"))
        assertNull(OnboardHear.name("मैं आज स्कूल नहीं गया था क्योंकि बारिश"))
    }

    @Test fun yesOrNo() {
        assertEquals(true, OnboardHear.yes("हाँ सही है"))
        assertEquals(true, OnboardHear.yes("हां"))
        assertEquals(false, OnboardHear.yes("नहीं"))
        assertEquals(false, OnboardHear.yes("नहीं गलत है"))
        assertNull(OnboardHear.yes("आरव"))
    }

    @Test fun boyGirlOrRatherNotSay() {
        assertEquals("f", OnboardHear.gender("मैं लड़की हूँ"))
        assertEquals("f", OnboardHear.gender("लडकी"))
        assertEquals("m", OnboardHear.gender("लड़का"))
        assertEquals("m", OnboardHear.gender("बॉय"))
        assertEquals("", OnboardHear.gender("नहीं बताना"))
        assertNull(OnboardHear.gender("छठी"))
    }

    @Test fun classFromOrdinalsNumbersAndEnglish() {
        assertEquals(6, OnboardHear.classNo("मैं छठी कक्षा में पढ़ती हूँ"))
        assertEquals(6, OnboardHear.classNo("छठवीं"))
        assertEquals(7, OnboardHear.classNo("सातवीं"))
        assertEquals(10, OnboardHear.classNo("दसवीं क्लास"))
        assertEquals(8, OnboardHear.classNo("क्लास 8"))
        assertEquals(6, OnboardHear.classNo("सिक्स्थ"))
        assertEquals(5, OnboardHear.classNo("class five"))
        assertNull(OnboardHear.classNo("क्लास 15"))
        assertNull(OnboardHear.classNo("पता नहीं"))
        // what the ear wrote for अनु's voice (20 Dec 2026)
        for ((said, n) in listOf("मैं पहले कक्षा में पसता हूं" to 1, "मैं चाथी में हूँ" to 4, "पाचवी" to 5, "सातवी" to 7, "मैं साथवी में हूं" to 7, "मैं आठरी में हूं" to 8, "मै नौवी में हूँ" to 9)) assertEquals(said, n, OnboardHear.classNo(said))
        for (said in listOf("मैं पढ़ती हूँ", "मेरे साथ खेलो", "कौन सी कक्षा", "छादी")) assertNull(said, OnboardHear.classNo(said))
    }

    @Test fun board() {
        assertEquals(Profile.BOARD_CBSE, OnboardHear.board("सीबीएसई"))
        assertEquals(Profile.BOARD_BIHAR, OnboardHear.board("बिहार बोर्ड"))
        assertEquals("", OnboardHear.board("दूसरा"))
        assertNull(OnboardHear.board("पता नहीं"))
    }

    @Test fun hardestSubject() {
        assertEquals("maths", OnboardHear.subject("मैथ्स"))
        assertEquals("maths", OnboardHear.subject("गणित सबसे मुश्किल है"))
        assertEquals("science", OnboardHear.subject("साइंस"))
        assertEquals("social", OnboardHear.subject("सामाजिक विज्ञान"))
        assertEquals("english", OnboardHear.subject("इंग्लिश"))
        assertEquals("", OnboardHear.subject("कोई नहीं"))
        assertNull(OnboardHear.subject("खेलना"))
        assertEquals("maths", OnboardHear.subject("मुझे गलित मुश्किल लगता है"))   // the ear's "गणित" on the OPPO
    }

    @Test fun roomTalkIsNotAnAnswer() {
        assertFalse(OnboardHear.roomTalk("मुझे गणित सबसे मुश्किल लगता है"))
        assertTrue(OnboardHear.roomTalk("एक दो तीन चार पाँच छह सात आठ नौ दस"))
    }
}
