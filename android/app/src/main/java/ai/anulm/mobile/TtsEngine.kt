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
    /** UK pronunciation (Pawan, 22 Dec 2026); a phone that has only the US one from before reads with it until the UK one is in. */
    const val LEXICON = "lexicon-gb-en.txt"
    const val US_LEXICON = "lexicon-us-en.txt"
    val ALL = listOf(MODEL, VOICES, TOKENS, LEXICON)

    fun dir(ctx: android.content.Context) = File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, DIR)
    fun missing(dir: File) = ALL.filter { !File(dir, it).isFile && !(it == LEXICON && File(dir, US_LEXICON).isFile) }
    fun lexicon(dir: File) = File(dir, LEXICON).takeIf { it.isFile } ?: File(dir, US_LEXICON)
    /** अनु's voice is here but reads with the US lexicon: the UK one (6 MB) is still to come. */
    fun needsUk(dir: File) = missing(dir).isEmpty() && !File(dir, LEXICON).isFile
}
