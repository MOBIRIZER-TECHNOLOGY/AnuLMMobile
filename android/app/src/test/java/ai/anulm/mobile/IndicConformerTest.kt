package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class IndicConformerTest {
    @Test fun theDownloadNamesExactlyTheEarsFilesPinnedAndChecksummed() {
        val m = ai.anulm.sdk.ModelManifest.parse(java.io.File("src/main/assets/asr_conformer_manifest.json").readText())
        assertEquals(IndicConformerFiles.ALL.toSet(), m.files.map { it.name }.toSet())
        for (f in m.files) {
            assertEquals(true, f.url.startsWith("https://huggingface.co/nmukthap/vertexvoice-indic/resolve/10c4d4be11a187fc515840f290b6a11d9d66412f/hi/"))
            assertEquals(64, f.sha256.length)
        }
    }

    @Test fun ctcMergesRepeatsDropsBlanksAndJoinsWordPieces() {
        val vocab = listOf("<unk>", "▁पौ", "धे", "▁अपना", "<blk>")
        fun f(k: Int) = FloatArray(5) { if (it == k) 0f else -9f }
        // पौ पौ blank धे धे ▁अपना blank blank
        val lp = arrayOf(f(1), f(1), f(4), f(2), f(2), f(3), f(4), f(4))
        assertEquals("पौधे अपना", Ctc.greedy(lp, vocab))
        // a repeat split by a blank is two tokens
        assertEquals("धेधे", Ctc.greedy(arrayOf(f(2), f(4), f(2)), vocab))
        assertEquals("", Ctc.greedy(emptyArray(), vocab))
    }

    /** The featurizer against a plain DFT written out here (pre-emphasis, centred zero padding, 400-point window
     *  in a 512-point frame, power, mel, log, per-band normalising), on a mix of two tones and a ramp. */
    @Test fun featuresMatchAPlainDft() {
        val bins = ConformerFeatures.BINS; val nMels = ConformerFeatures.N_MELS
        val mel = Array(bins) { k -> FloatArray(nMels) { m -> if (k / 3 == m) 1f else if (k / 3 == m + 1) 0.5f else 0f } }
        val window = FloatArray(400) { (0.5 - 0.5 * cos(2 * PI * it / 400)).toFloat() }
        val audio = FloatArray(4_000) { (0.3 * sin(2 * PI * 440.0 * it / 16_000) + 0.2 * sin(2 * PI * 2_000.0 * it / 16_000) + it / 40_000.0).toFloat() }
        val (got, frames) = ConformerFeatures(mel, window).of(audio)

        val x = DoubleArray(audio.size + 512)
        x[256] = audio[0].toDouble(); for (i in 1 until audio.size) x[256 + i] = audio[i] - 0.97 * audio[i - 1]
        val n = 1 + (x.size - 512) / 160
        assertEquals(n, frames)
        val want = Array(nMels) { DoubleArray(n) }
        for (f in 0 until n) {
            val fr = DoubleArray(512) { i -> if (i in 56 until 456) x[f * 160 + i] * window[i - 56] else 0.0 }
            val pow = DoubleArray(bins) { k ->
                var re = 0.0; var im = 0.0
                for (i in 0 until 512) { re += fr[i] * cos(2 * PI * k * i / 512); im -= fr[i] * sin(2 * PI * k * i / 512) }
                re * re + im * im
            }
            for (m in 0 until nMels) want[m][f] = kotlin.math.ln((0 until bins).sumOf { pow[it] * mel[it][m] } + 5.960464477539063E-8)
        }
        for (m in 0 until nMels) {
            val mean = want[m].average(); val sd = sqrt(want[m].sumOf { (it - mean) * (it - mean) } / (n - 1)) + 1e-5
            for (f in 0 until n) assertEquals("band $m frame $f", (want[m][f] - mean) / sd, got[m * n + f].toDouble(), 2e-3)
        }
    }
}
