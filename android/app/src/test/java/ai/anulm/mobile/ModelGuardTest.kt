package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Test

class ModelGuardTest {
    @Test fun twoCrashingLoadsInARowStopTheModel() {
        assertEquals(true to 0, ModelGuard.decide(cutOff = false, nativeCrash = null, crashes = 0, retry = false))   // first start
        assertEquals(true to 1, ModelGuard.decide(cutOff = true, nativeCrash = true, crashes = 0, retry = false))     // one crash: try again
        assertEquals(false to 2, ModelGuard.decide(cutOff = true, nativeCrash = true, crashes = 1, retry = false))    // two: stop
        assertEquals(false to 2, ModelGuard.decide(cutOff = false, nativeCrash = null, crashes = 2, retry = false))   // stays stopped
        assertEquals(true to 1, ModelGuard.decide(cutOff = false, nativeCrash = null, crashes = 2, retry = true))     // a grown-up's retry: one more try
        assertEquals(false to 2, ModelGuard.decide(cutOff = true, nativeCrash = true, crashes = 1, retry = false))    // and it crashed: stop at once
    }

    @Test fun closingTheAppWhileLoadingIsNotACrash() {
        assertEquals(true to 1, ModelGuard.decide(cutOff = true, nativeCrash = false, crashes = 1, retry = false))
        assertEquals(false to 2, ModelGuard.decide(cutOff = true, nativeCrash = null, crashes = 1, retry = false))    // before Android 11: counts
    }
}
