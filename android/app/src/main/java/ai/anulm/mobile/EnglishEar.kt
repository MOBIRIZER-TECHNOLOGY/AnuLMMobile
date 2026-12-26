package ai.anulm.mobile

import java.io.File

/**
 * A small English ear, tried 26 Dec 2026 (Pawan: "keep it only if it is faster and under 100 MB"): Moonshine tiny
 * (moonshine-ai, English models MIT), the sherpa-onnx int8 export sherpa-onnx-moonshine-tiny-en-quantized-2026-02-27
 * (44 MB: encoder 13 MB, merged decoder 30 MB, tokens). It hears the whole utterance at once, like IndicConformer.
 * Today an English turn goes to the main model's own ear (about 4.7 s of a 7 s spoken question on the OPPO).
 * The engine is MoonshineEngine in src/sherpa (src/nosherpa: a stand-in that always fails).
 */
object MoonshineFiles {
    const val DIR = "asr_en"
    const val ENCODER = "encoder_model.ort"
    const val DECODER = "decoder_model_merged.ort"
    const val TOKENS = "tokens.txt"
    val ALL = listOf(ENCODER, DECODER, TOKENS)

    fun missing(dir: File) = ALL.filter { !File(dir, it).isFile || File(dir, it).length() == 0L }
}
