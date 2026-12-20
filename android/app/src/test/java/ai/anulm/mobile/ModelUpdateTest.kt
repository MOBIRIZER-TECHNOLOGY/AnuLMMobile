package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class ModelUpdateTest {
    @Test fun versionsCompareByTheirNumbers() {
        assertTrue(ModelUpdate.newer("v23", "v17"))
        assertTrue(ModelUpdate.newer("v17.2", "v17"))
        assertTrue(ModelUpdate.newer("v100", "v99"))
        assertFalse(ModelUpdate.newer("v17", "v17"))
        assertFalse(ModelUpdate.newer("v11", "v17"))
        assertFalse(ModelUpdate.newer("latest", "v17"))
    }

    @Test fun theNewFolderTakesTheOldOnesPlace() {
        val root = Files.createTempDirectory("upg").toFile()
        val cur = root.resolve("model_dl").apply { mkdirs(); resolve("anulm.pte").writeText("old") }
        val next = root.resolve("model_dl_next").apply { mkdirs(); resolve("anulm.pte").writeText("new") }
        ModelUpdate.stamp(next, "v23")
        assertTrue(ModelUpdate.swap(next, cur))
        assertEquals("new", cur.resolve("anulm.pte").readText())
        assertEquals("v23", ModelUpdate.version(cur))
        assertFalse(next.exists())
        assertFalse(root.resolve("model_dl_old").exists())
        root.deleteRecursively()
    }
}
