package ai.anulm.mobile

import ai.anulm.study.EventType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClassPickerTest {
    @Test fun everySchoolClassIsKept() {
        val st = ProfileStore(MapKeyValue())
        for (c in 1..12) { st.save(Profile(classNo = c)); assertEquals(c, st.load().classNo) }
    }

    @Test fun unknownClassFallsBackToSix() {
        val kv = MapKeyValue()
        for (bad in listOf("0", "13", "x")) { kv.putString("class", bad); assertEquals(6, ProfileStore(kv).load().classNo) }
    }

    @Test fun firstChoiceThenChangeAreRecorded() {
        val fresh = Profile(classNo = 6)
        val done = fresh.copy(onboarded = true)
        assertEquals(EventType.CLASS_CHOSEN, ClassEvent.of(fresh, done))
        assertEquals(EventType.CLASS_CHANGED, ClassEvent.of(done, done.copy(classNo = 11)))
        assertNull(ClassEvent.of(done, done.copy(name = "Aman")))           // other settings are not class events
        assertNull(ClassEvent.of(fresh, fresh.copy(classNo = 9)))           // moving through onboarding is not either
    }
}
