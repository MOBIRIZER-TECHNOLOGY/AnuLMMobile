package ai.anulm.mobile

import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineMoonshineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import java.io.File

/** The English ear ([MoonshineFiles]) on sherpa-onnx's OfflineRecognizer: one pass over the whole utterance. */
class MoonshineEngine(dir: File, threads: Int = 2) : AutoCloseable {
    init { require(MoonshineFiles.missing(dir).isEmpty()) { "English ear files missing: ${MoonshineFiles.missing(dir)}" } }

    private val rec = OfflineRecognizer(
        assetManager = null,
        config = OfflineRecognizerConfig(
            featConfig = FeatureConfig(sampleRate = StreamingAsr.RATE, featureDim = 80),
            modelConfig = OfflineModelConfig(
                moonshine = OfflineMoonshineModelConfig(
                    encoder = File(dir, MoonshineFiles.ENCODER).path,
                    mergedDecoder = File(dir, MoonshineFiles.DECODER).path,
                ),
                tokens = File(dir, MoonshineFiles.TOKENS).path,
                numThreads = threads,
                provider = "cpu",
            ),
            decodingMethod = "greedy_search",
        ),
    )

    /** The words in [audio] (16 kHz mono, [-1, 1]). */
    fun hear(audio: FloatArray): String {
        val s = rec.createStream()
        try {
            s.acceptWaveform(audio, StreamingAsr.RATE)
            rec.decode(s)
            return rec.getResult(s).text.trim()
        } finally { s.release() }
    }

    override fun close() = rec.release()
}
