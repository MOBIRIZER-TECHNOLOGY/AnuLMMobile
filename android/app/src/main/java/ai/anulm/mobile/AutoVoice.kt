package ai.anulm.mobile

import java.util.Locale

/**
 * How fast this phone makes अनु's own voice, for the automatic voice ([Profile.VOICE_AUTO], Pawan, 21 Dec 2026): the seconds it
 * takes to make one second of speech. At or below [LIMIT] the next sentence is ready before the last one ends, so अनु's voice
 * reads without pauses; above it (the OPPO CPH2681: about 3, docs/VOICE_KOKORO.md) an answer starts seconds late and stops
 * between sentences, and the phone's voice, which starts at once, reads instead. Measured once by a short test sentence when
 * her voice first loads ([NeuralSpeech.measure]), then kept up to date by every new sentence she makes.
 */
class AutoVoice(private val kv: KeyValue) {
    /** Seconds to make a second of speech; null until measured. */
    val ratio: Double? get() = kv.getString(KEY)?.toDoubleOrNull()

    /** The speed test's result. */
    fun measured(r: Double) { if (r > 0 && r.isFinite()) kv.putString(KEY, String.format(Locale.ROOT, "%.3f", r)) }

    /** A sentence made in use: blended in, so one busy moment (an answer being written at the same time) does not change the voice. */
    fun made(r: Double) { if (r > 0 && r.isFinite()) measured(ratio?.let { 0.8 * it + 0.2 * r } ?: r) }

    /** true: अनु's voice keeps up on this phone; false: it does not; null: not measured yet. */
    fun anuKeepsUp(): Boolean? = ratio?.let { it <= LIMIT }

    companion object {
        const val LIMIT = 1.0
        private const val KEY = "anu_voice_ratio"

        /** Whether [voice] (a [Profile] voice) reads with अनु's own voice, given [keepsUp] for the automatic one. Until the
         *  phone is measured the automatic voice is the phone's: it never makes the child wait. */
        fun anu(voice: String, keepsUp: Boolean?): Boolean = when (voice) {
            Profile.VOICE_PHONE -> false
            Profile.VOICE_ANU, Profile.VOICE_ANU2 -> true
            else -> keepsUp == true
        }
    }
}
