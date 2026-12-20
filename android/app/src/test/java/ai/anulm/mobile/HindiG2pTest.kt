package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Test

class HindiG2pTest {
    private fun p(w: String) = HindiG2p.word(w)

    @Test fun theInherentAIsDroppedAtTheEndAndBetweenVowelConsonantAndConsonantVowel() {
        assertEquals("cˈʌltaː", p("चलता"))
        assertEquals("ˈʌpnaː", p("अपना"))
        assertEquals("kəmˈʌl", p("कमल"))      // a closed last syllable takes the stress
        assertEquals("kɪtˈaːb", p("किताब"))
        assertEquals("pɾəkˈaːʃ", p("प्रकाश"))
    }

    @Test fun itStaysAfterAClusterEndingInYaOrRa() {
        assertEquals("ʋˈaːkjə", p("वाक्य"))
        assertEquals("pˈʌtɾə", p("पत्र"))
    }

    @Test fun anusvaraAndCandrabindu() {
        assertEquals("hˈɪndi", p("हिंदी"))          // the nasal of the next stop; a last ई is short
        assertEquals("hɛ\u0303", p("हैं"))                 // a nasal last vowel is short
        assertEquals("me\u0303ː", p("में"))                // but ए stays long
        assertEquals("ɡa\u0303ːʋ", p("गाँव"))          // one syllable: no stress mark
    }

    @Test fun nuktaGyaAndDoubledConsonants() {
        assertEquals("zəɾˈuːɾi", p("ज़रूरी"))
        assertEquals("ʋˈɪɡjaːn", p("विज्ञान"))
        assertEquals("bˈʌcːeː", p("बच्चे"))
    }
}
