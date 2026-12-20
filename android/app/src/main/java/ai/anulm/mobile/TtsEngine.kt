package ai.anulm.mobile

import java.io.File

/**
 * A neural voice that turns phonemes into audio on the phone (Kokoro, through sherpa-onnx: src/sherpa
 * KokoroEngine; src/nosherpa has none). [Speaker] uses it when the child chose अनु's own voice and its files are
 * on the phone, else the phone's own voice.
 */
interface TtsEngine {
    val sampleRate: Int
    /** Audio for one sentence: [text] is what it says, [phonemes] how (VoiceText). Null when [stop] cut it off. */
    fun generate(text: String, phonemes: String, sid: Int, speed: Float, stop: () -> Boolean): FloatArray?
    fun close()
}

/** The Kokoro v1.0 (int8) files अनु's voice needs, in the app's files folder under `tts/kokoro/`. */
object KokoroFiles {
    const val DIR = "tts/kokoro"
    const val MODEL = "model.int8.onnx"
    const val VOICES = "voices.bin"
    const val TOKENS = "tokens.txt"
    const val LEXICON = "lexicon-us-en.txt"
    val ALL = listOf(MODEL, VOICES, TOKENS, LEXICON)

    fun dir(ctx: android.content.Context) = File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, DIR)
    fun missing(dir: File) = ALL.filter { !File(dir, it).isFile }
}
