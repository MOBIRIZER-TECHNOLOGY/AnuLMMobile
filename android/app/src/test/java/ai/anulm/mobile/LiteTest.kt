package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiteTest {
    private val gb = 1L shl 30

    @Test fun smallPhones() {
        assertTrue(Lite.small((1.8 * gb).toLong(), false))      // a "2 GB" phone
        assertFalse(Lite.small((2.8 * gb).toLong(), false))     // a "3 GB" phone
        assertFalse(Lite.small((3.6 * gb).toLong(), false))     // the OPPO CPH2681, "4 GB"
        assertTrue(Lite.small(8 * gb, true))                    // Android says low-RAM
        assertFalse(Lite.small(0, false))                       // unknown: full
    }

    @Test fun settingWins() {
        assertTrue(Lite.on(Lite.ON, small = false))
        assertFalse(Lite.on(Lite.OFF, small = true))
        assertTrue(Lite.on(Lite.AUTO, small = true))
        assertFalse(Lite.on(Lite.AUTO, small = false))
    }

    @Test fun profileKeepsTheSetting() {
        val store = ProfileStore(MapKeyValue())
        assertEquals(Lite.AUTO, store.load().effects)
        store.save(store.load().copy(effects = Lite.ON))
        assertEquals(Lite.ON, store.load().effects)
        store.save(store.load().copy(effects = "junk"))
        assertEquals(Lite.AUTO, store.load().effects)
    }
}
