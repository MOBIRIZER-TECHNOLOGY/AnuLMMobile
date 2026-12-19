package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class ClassPacksTest {
    @Test fun aClassReadsOnlyItsOwnPacks() =
        assertEquals(listOf(true, true, false, false), StudyPack.keep(listOf(6, 6, 10, 0), 6))

    @Test fun aClassWithoutPacksReadsThemAll() =
        assertEquals(listOf(true, true, true), StudyPack.keep(listOf(6, 10, 0), 9))

    @Test fun manifestIsReadWithoutTheRestOfThePack() {
        for (f in File("src/main/assets/packs").listFiles { f -> f.name.endsWith(".pack") }!!) {
            val m = f.inputStream().use { StudyPack.manifestOf(it) }!!
            val full = f.inputStream().use { StudyPack.read(it) }
            assertEquals(f.name, full.id, m.getString("pack_id"))
            assertEquals(f.name, full.classNo, m.getInt("class"))
        }
    }
}
