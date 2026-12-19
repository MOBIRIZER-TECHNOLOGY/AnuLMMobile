package ai.anulm.mobile

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundsTest {
    private class Wav(val seconds: Double, val rate: Float, val channels: Int, val peak: Int, val rms: Double)

    /** A plain PCM WAV as make_sounds.py writes it: "fmt " then "data", 16-bit samples. */
    private fun wav(name: String): Wav {
        val b = java.nio.ByteBuffer.wrap(File("src/main/res/raw/snd_$name.wav").readBytes()).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        assertEquals("RIFF", String(b.array(), 0, 4)); assertEquals("WAVE", String(b.array(), 8, 4))
        var at = 12; var channels = 0; var rate = 0
        while (at + 8 <= b.limit()) {
            val id = String(b.array(), at, 4); val len = b.getInt(at + 4)
            if (id == "fmt ") { assertEquals(1, b.getShort(at + 8).toInt()); channels = b.getShort(at + 10).toInt(); rate = b.getInt(at + 12)
                assertEquals(16, b.getShort(at + 22).toInt()) }
            if (id == "data") {
                val samples = (0 until len / 2).map { b.getShort(at + 8 + 2 * it).toInt() }
                return Wav(samples.size / rate.toDouble(), rate.toFloat(), channels, samples.maxOf { kotlin.math.abs(it) },
                    kotlin.math.sqrt(samples.sumOf { it.toDouble() * it } / samples.size))
            }
            at += 8 + len
        }
        error("no data in $name")
    }

    @Test fun shortQuietMonoFiles() {
        for (s in listOf("right", "wrong", "done")) {
            val w = wav(s)
            assertEquals(s, 1, w.channels)
            assertEquals(s, 22050f, w.rate)
            assertTrue("$s is ${w.seconds} s", w.seconds in 0.2..0.8)      // a short sound, never a tune that holds up the child
            assertTrue("$s clips", w.peak < 32000)
        }
    }

    @Test fun tryAgainIsTheGentlest() {
        // the wrong-answer notes are lower and softer, and play at a lower volume: never a telling-off
        assertTrue(wav("wrong").rms <= wav("right").rms * 1.2)
        assertTrue(Sound.WRONG.volume < Sound.RIGHT.volume)
    }

    @Test fun profileKeepsTheSwitch() {
        val store = ProfileStore(MapKeyValue())
        assertTrue(store.load().sounds)                         // on until turned off
        store.save(store.load().copy(sounds = false))
        assertFalse(store.load().sounds)
    }
}
