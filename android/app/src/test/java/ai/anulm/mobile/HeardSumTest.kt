package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HeardSumTest {
    @Test fun slipsInASum() {
        assertEquals("मेरे पास 12 आम थे, मैंने 5 खा लिए, कितने बचे?", HeardSum.digits("मेरे पास बारह हम थे मैंने पांच खा लिए कितने बचे"))
        assertEquals("i had 12 mangos, i ate 5, how many are left?", HeardSum.digits("i had twelve mangos i eight five how many are left"))
    }

    @Test fun punctuationOfASpokenSum() {
        assertEquals("एक डिब्बे में 9 लड्डू हैं, 4 डिब्बों में कितने लड्डू होंगे?", HeardSum.digits("एक डिब्बे में नौ लड्डू हैं चार डिब्बों में कितने लड्डू होंगे"))
        assertEquals("Mere paas 12 aam the, maine 5 kha liye, kitne bache?", HeardSum.digits("Mere paas barah aam the maine paanch kha liye kitne bache"))
        assertEquals("12 बच्चों के लिए 24 टॉफ़ी हैं, हर बच्चे को कितनी?", HeardSum.digits("12 बच्चों के लिए 24 टॉफ़ी हैं हर बच्चे को कितनी"))
    }

    @Test fun punctuatedOrNotASumStays() {
        for (q in listOf("मेरे पास 12 आम थे, मैंने 5 खा लिए, कितने बचे?", "Ravi has 3.5 kg. He buys 2 kg more. How much now?", "हम कौन हैं?",
            "I have eight pens, and 5 books, how many things?")) assertEquals(NumWords.toDigits(q), HeardSum.digits(q))
    }

    @Test fun numberWordsTheEarWritesWrong() {
        assertEquals("1 दर्जन केलों का दाम 60 रुपए है, एक केले का दाम कितना है?", HeardSum.digits("एक दर्जन केलों का दाम साथ रुपए है एक केले का दाम कितना है"))
        assertEquals("70 में से 38 घटाने पर कितना बचेगा?", HeardSum.digits("सतर में से अतीस घटाने पर कितना बचेगा"))
        assertEquals("नब्बे मिनट में कितने घंटे होते हैं?", HeardSum.digits("न्बे मिनट में कितने घंटे होते हैं"))   // a lone one stays a word, as typed
        assertEquals("वह मेरे साथ कितने दिन रहा?", HeardSum.digits("वह मेरे साथ कितने दिन रहा?"))   // "साथ" without a unit stays
    }
}
