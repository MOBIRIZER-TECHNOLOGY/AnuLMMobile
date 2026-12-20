package ai.anulm.mobile

import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsKokoroModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import java.io.File

/**
 * [TtsEngine] on sherpa-onnx's OfflineTts with Kokoro v1.0 (Apache-2.0), loading [KokoroFiles] from [dir]. It is
 * always given phonemes (VoiceText): sherpa-onnx 2.x has no espeak-ng for Hindi, and the app looks English words up
 * in the lexicon itself, so no word is skipped.
 */
class KokoroEngine(dir: File, threads: Int = 2) : TtsEngine {
    init {
        val gone = KokoroFiles.missing(dir)
        require(gone.isEmpty()) { "Voice files missing: $gone" }
    }

    private val tts = OfflineTts(
        assetManager = null,
        config = OfflineTtsConfig(
            model = OfflineTtsModelConfig(
                kokoro = OfflineTtsKokoroModelConfig(
                    model = File(dir, KokoroFiles.MODEL).path,
                    voices = File(dir, KokoroFiles.VOICES).path,
                    tokens = File(dir, KokoroFiles.TOKENS).path,
                    dataDir = "", lexicon = "", lang = "", dictDir = "",
                ),
                numThreads = threads, provider = "cpu",
            ),
            maxNumSentences = 1,
        ),
    )

    override val sampleRate: Int = tts.sampleRate()

    override fun generate(text: String, phonemes: String, sid: Int, speed: Float, stop: () -> Boolean): FloatArray? {
        val cfg = GenerationConfig().apply {
            this.sid = sid; this.speed = speed
            phonemeCodepoints = arrayOf(phonemes.codePoints().toArray())
        }
        val audio = tts.generateWithConfigAndCallback(text, cfg) { if (stop()) 0 else 1 }
        return if (stop()) null else audio.samples
    }

    override fun close() = tts.release()
}

fun openKokoro(dir: File, threads: Int): TtsEngine = KokoroEngine(dir, threads)
