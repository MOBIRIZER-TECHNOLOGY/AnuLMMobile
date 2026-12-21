package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The automatic voice (Pawan, 21 Dec 2026): अनु's own where this phone keeps up with her, else the phone's. */
class AutoVoiceTest {
    @Test fun theAutomaticVoiceGoesByThePhonesSpeed() {
        val s = AutoVoice(MapKeyValue())
        assertNull(s.anuKeepsUp())
        // not measured yet: the phone's voice, which never makes the child wait
        assertFalse(AutoVoice.anu(Profile.VOICE_AUTO, s.anuKeepsUp()))
        s.measured(2.9)                                            // the OPPO CPH2681
        assertEquals(false, s.anuKeepsUp())
        assertFalse(AutoVoice.anu(Profile.VOICE_AUTO, s.anuKeepsUp()))
        s.measured(0.6)                                            // a faster phone or tablet
        assertTrue(AutoVoice.anu(Profile.VOICE_AUTO, s.anuKeepsUp()))
        // a voice picked by hand is used whatever the speed
        assertTrue(AutoVoice.anu(Profile.VOICE_ANU, false))
        assertTrue(AutoVoice.anu(Profile.VOICE_ANU2, false))
        assertFalse(AutoVoice.anu(Profile.VOICE_PHONE, true))
    }

    @Test fun oneSlowSentenceDoesNotChangeTheVoice() {
        val s = AutoVoice(MapKeyValue())
        s.measured(0.7)
        s.made(1.5)                                                // made while an answer was being written
        assertEquals(true, s.anuKeepsUp())
        repeat(6) { s.made(2.0) }                                  // slow every time: the phone's voice from now
        assertEquals(false, s.anuKeepsUp())
        s.made(Double.NaN); s.made(-1.0)
        assertEquals(false, s.anuKeepsUp())
    }

    @Test fun theAutomaticVoiceIsTheDefaultAndAnOldDefaultIsNotAChoice() {
        assertEquals(Profile.VOICE_AUTO, ProfileStore(MapKeyValue()).load().voice)
        // saved before 0.6.4, when "anu" was the default and every profile was saved with it
        val old = MapKeyValue().apply { putString("voice", "anu") }
        assertEquals(Profile.VOICE_AUTO, ProfileStore(old).load().voice)
        // picked by hand since: kept
        for (v in listOf(Profile.VOICE_ANU, Profile.VOICE_ANU2, Profile.VOICE_PHONE, Profile.VOICE_AUTO)) {
            val kv = MapKeyValue(); val st = ProfileStore(kv)
            st.save(st.load().copy(voice = v))
            assertEquals(v, ProfileStore(kv).load().voice)
        }
        assertEquals(Profile.VOICE_PHONE, ProfileStore(MapKeyValue().apply { putString("voice", "phone") }).load().voice)
    }
}
