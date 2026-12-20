package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class KokoroManifestTest {
    /** The download brings exactly the files the voice looks for, from a pinned commit. */
    @Test fun theDownloadIsWhatTheVoiceNeeds() {
        val m = ai.anulm.sdk.ModelManifest.parse(File("src/main/assets/kokoro_manifest.json").readText())
        assertEquals(KokoroFiles.ALL.toSet(), m.files.map { it.name }.toSet())
        for (f in m.files) {
            assertTrue(f.url.contains("/resolve/57adb37fc0e8d4bd430cfc1b8f8c2294945b9af2/"))
            assertEquals(64, f.sha256.length)
        }
        assertEquals(148L, m.totalBytes / 1_000_000)
    }
}
