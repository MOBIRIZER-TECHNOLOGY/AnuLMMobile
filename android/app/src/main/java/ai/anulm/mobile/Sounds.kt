package ai.anulm.mobile

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.runtime.staticCompositionLocalOf

/** The app's short sounds (tools/sounds/make_sounds.py makes them; our own, no samples). [volume] is 0..1: the
 *  try-again sound is the quietest, so a wrong answer never sounds like a telling-off. */
enum class Sound(val res: Int, val volume: Float) {
    RIGHT(R.raw.snd_right, 0.6f),
    WRONG(R.raw.snd_wrong, 0.4f),
    DONE(R.raw.snd_done, 0.6f),
}

/**
 * Plays [Sound]s from memory, with no delay after the first load. They go out as system sounds
 * (USAGE_ASSISTANCE_SONIFICATION), so a phone set to silent or vibrate stays quiet: a child in a classroom is not
 * given away. No permission is needed. Made once in MainActivity; [release] when the activity ends.
 */
class Sounds(ctx: Context) {
    private val pool = SoundPool.Builder().setMaxStreams(2).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
    private val ids = Sound.entries.associateWith { pool.load(ctx, it.res, 1) }

    fun play(s: Sound) { ids[s]?.let { pool.play(it, s.volume, s.volume, 1, 0, 1f) } }

    fun release() = pool.release()
}

/** The sounds, or null when the child turned them off in Settings (Profile.sounds). */
val LocalSounds = staticCompositionLocalOf<Sounds?> { null }
