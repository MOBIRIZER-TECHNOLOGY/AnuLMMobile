package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NeedsTest {
    private val gb = 1L shl 30
    private val mb = 1L shl 20

    @Test fun ramIsShownAsTheSizeThePhoneWasSoldWith() {
        assertEquals(4, Needs.soldAsGb(3_679_108L * 1024))   // the OPPO CPH2681: sold as 4 GB, reports 3.5 GB
        assertEquals(3, Needs.soldAsGb((2.8 * gb).toLong()))
        assertEquals(2, Needs.soldAsGb((1.85 * gb).toLong()))
        assertEquals(8, Needs.soldAsGb((7.4 * gb).toLong()))
        assertEquals(0, Needs.soldAsGb(0))
    }

    @Test fun aFourGbPhoneWithSpacePassesEveryCheck() {
        val r = Needs.rows(3_679_108L * 1024, 5 * gb, 508, 0, hi = true)
        assertEquals(listOf(true, true, null), r.map { it.ok })
        assertEquals("इस फ़ोन में 4 GB है", r[0].here)
        assertTrue(r[1].need.contains("580 MB"))                 // 508 + the 64 MB margin, rounded up
        assertTrue(r[2].need.contains("508 MB"))
    }

    @Test fun aSmallPhoneIsWarnedNotBlocked() {
        val r = Needs.rows((2.8 * gb).toLong(), 300 * mb, 508, 0, hi = false)
        assertFalse(r[0].ok!!)
        assertTrue(r[0].here!!.startsWith("This phone has 3 GB"))
        assertTrue(r[0].here!!.contains("Books, lessons and practice still work"))
        assertFalse(r[1].ok!!)
        assertEquals("Only 300 MB free now: remove some photos, videos or apps.", r[1].here)
    }

    @Test fun aResumedDownloadNeedsOnlyTheRest() {
        assertEquals(280, Needs.spaceMb(508, 300))   // 208 left + 64 MB margin, rounded up
        assertTrue(Needs.rows(6 * gb, 280 * mb, 508, 300, hi = false)[1].ok!!)
    }

    @Test fun unknownValuesAreNotChecked() {
        val r = Needs.rows(0, 0, 508, 0, hi = true)
        assertNull(r[0].ok); assertNull(r[0].here); assertNull(r[1].ok)
    }
}
