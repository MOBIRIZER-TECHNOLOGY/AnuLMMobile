package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UnitaryTest {
    private fun last(s: String?) = Regex("""\d+(?:\.\d+)?""").findAll(s!!).last().value

    @Test fun oneThingTimesMany() {
        assertEquals("200", last(Unitary.solve("एक गाड़ी 1 घंटे में 40 किलोमीटर चलती है। 5 घंटे में कितना चलेगी?", true)))
        assertEquals("200", last(Unitary.solve("एक गाड़ी एक घंटे में चालीस किलोमीटर चलती है पांच घंटे में कितना चलेगी", true)))   // as heard
        assertEquals("48", last(Unitary.solve("एक कलम 8 रुपये की है। 6 कलम कितने की आएँगी?", true)))
        assertEquals("60", last(Unitary.solve("एक डिब्बे में 12 पेंसिल हैं। 5 डिब्बों में कितनी पेंसिल होंगी?", true)))
        assertEquals("60", last(Unitary.solve("1 किलो आलू 20 रुपये का है। 3 किलो कितने का आएगा?", true)))
        assertEquals("180", last(Unitary.solve("A train goes 60 km in 1 hour. How far does it go in 3 hours? How many km?", false)))
        assertTrue(Unitary.solve("एक कलम 8 रुपये की है। 6 कलम कितने की आएँगी?", true)!!.contains("8 × 6"))
    }

    @Test fun otherSumsAreLeftAlone() {
        assertNull(Unitary.solve("84 लड्डू 7 बच्चों में बराबर बाँटे। हर बच्चे को कितने मिले?", true))
        assertNull(Unitary.solve("रवि के पास 45 रुपये थे। उसने 18 रुपये की कॉपी खरीदी। कितने रुपये बचे?", true))
        assertNull(Unitary.solve("पापा ने 500 रुपये दिए। 120 की कॉपी और 80 की कलम ली। कितने रुपये बचे?", true))
        assertNull(Unitary.solve("एक साल में कितने महीने होते हैं?", true))
        assertNull(Unitary.solve("Mira has 35 stickers. She buys 27 more. How many stickers does she have now?", false))
    }
}
