package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class LoadErrorTest {
    @Test fun fullPhoneSaysHowMuchToFree() {
        assertEquals("फ़ोन में जगह कम है। लगभग 300 MB खाली करो, फिर ऐप दोबारा खोलो।", loadErrorText(NotEnoughSpace(700, 400), hi = true, debug = false))
        assertTrue(loadErrorText(NotEnoughSpace(700, 400), hi = false, debug = true).startsWith("The phone is nearly full. Free about 300 MB"))
    }

    @Test fun diskFullDuringCopyIsAlsoPlain() {
        val e = IllegalStateException("copy", IOException("write failed: ENOSPC (No space left on device)"))
        assertTrue(loadErrorText(e, hi = false, debug = false).startsWith("The phone is nearly full. Remove some photos"))
    }

    @Test fun otherErrorsShowOnlyTheirClassOutsideDebug() {
        val e = IllegalArgumentException("/data/user/0/ai.anulm.mobile/files/anulm.pte")
        assertEquals("IllegalArgumentException", loadErrorText(e, hi = true, debug = false))
        assertTrue(loadErrorText(e, hi = true, debug = true).contains("anulm.pte"))
    }
}
