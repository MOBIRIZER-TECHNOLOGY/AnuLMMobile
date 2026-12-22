package ai.anulm.mobile

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * अनु's own voice (Pawan, 20 Dec 2026: Kokoro v1.0, the female voice hf_alpha, Hindi and English), used by
 * [Speaker] instead of the phone's voice once its files ([KokoroFiles]) are on the phone and loaded.
 *
 * An answer is said a sentence at a time ([VoiceText]): one thread makes the sentences in order, another plays
 * them, so the next is made while one plays. On the OPPO (MT6835) Kokoro takes about 2.5–3.5 s per second of
 * speech (docs/VOICE_KOKORO.md), so the first sentence comes late and long answers pause between sentences;
 * every sentence made is kept ([cache]), so the app's repeated lines ("शाबाश! बिल्कुल सही।") play at once the
 * next time. The word being said is estimated from each word's share of the sentence (no timings from the model).
 */
class NeuralSpeech(private val ctx: Context, private val main: Handler,
                   private val onWord: (id: Long, word: String) -> Unit, private val onSound: (id: Long, on: Boolean) -> Unit,
                   private val onDone: (id: Long) -> Unit,
                   /** Each new sentence's time to make ÷ its length (kept ones are not counted): [Speaker] keeps how fast this phone is. */
                   private val onMade: (ratio: Double) -> Unit = {}) {
    @Volatile private var engine: TtsEngine? = null
    @Volatile private var lexicon: KokoroLexicon? = null
    @Volatile var loading = false; private set
    @Volatile var failed = false; private set
    val ready: Boolean get() = engine != null && lexicon != null

    private val synth = Executors.newSingleThreadExecutor { Thread(it, "anu-voice-make").apply { priority = Thread.NORM_PRIORITY - 1 } }
    private val player = Executors.newSingleThreadExecutor { Thread(it, "anu-voice-play") }
    /** Bumped by every new answer and by [stop]: work for an older one is dropped. */
    private val turn = AtomicInteger()
    private val pending = AtomicInteger()
    @Volatile private var track: AudioTrack? = null
    /** Sentences made and waiting for the player: between two of them the voice does not count as silent. */
    private val waiting = AtomicInteger()
    /** The sentence sounding now, for [loudness]. */
    private class Playing(val track: AudioTrack, val head0: Int, val loud: FloatArray, val window: Int)
    @Volatile private var playing: Playing? = null

    /** How loud the voice is at this moment, 0..1 (अनु's mouth follows it, read every frame); null when nothing sounds. */
    fun loudness(): Float? = playing?.let { p ->
        val at = runCatching { p.track.playbackHeadPosition }.getOrNull() ?: return null
        p.loud.getOrNull((at - p.head0).coerceAtLeast(0) / p.window) ?: 0f
    }
    private val cache = VoiceCache(File(ctx.cacheDir, "anu_voice"))

    fun filesHere() = KokoroFiles.missing(KokoroFiles.dir(ctx)).isEmpty()

    /** Loads the voice in the background (about 3 s, about 300 MB), once. */
    fun load() {
        if (engine != null || loading || failed || !filesHere()) return
        loading = true
        synth.execute {
            try {
                val dir = KokoroFiles.dir(ctx)
                lexicon = KokoroLexicon(KokoroFiles.lexicon(dir))
                engine = openKokoro(dir, 2)
            } catch (e: Throwable) {
                failed = true
                android.util.Log.w("AnuVoice", "Kokoro did not load: $e")
            } finally { loading = false }
        }
    }

    /** After [load]: how long this phone takes to make a second of speech, in seconds (below 1 keeps up with itself), from a
     *  sentence made after a short warm-up; null when the voice is not loaded. Runs on the voice's own thread, so it
     *  waits for the load and never for an answer being made. */
    fun measure(done: (Double?) -> Unit) = synth.execute {
        val eng = engine; val lex = lexicon
        if (eng == null || lex == null) { done(null); return@execute }
        val r = runCatching {
            VoiceText.sentences("नमस्ते!", "hi") { lex[it] }.forEach { eng.generate(it.text, it.phonemes, 31, 1f) { false } }
            var made = 0L; var samples = 0
            for (x in VoiceText.sentences("चलो, आज का पाठ साथ में पढ़ते हैं, फिर कुछ सवाल करेंगे।", "hi") { lex[it] }) {
                val t0 = System.nanoTime()
                samples += eng.generate(x.text, x.phonemes, 31, 1f) { false }?.size ?: 0
                made += System.nanoTime() - t0
            }
            if (samples == 0) null else made / 1e9 / (samples.toDouble() / eng.sampleRate)
        }.getOrNull()
        android.util.Log.i("AnuVoice", "speed test: ratio ${r?.let { "%.2f".format(it) }}")
        done(r)
    }

    /** Frees the voice's memory (the phone is short of it, or the phone's voice was chosen). */
    /** Reads with the lexicon now on the phone (the UK one once it is in), if the voice is loaded; a later load picks it anyway. */
    fun reloadLexicon() { synth.execute { if (lexicon != null) runCatching { lexicon = KokoroLexicon(KokoroFiles.lexicon(KokoroFiles.dir(ctx))) } } }

    fun unload() { stop(); synth.execute { engine?.close(); engine = null; lexicon = null } }

    /** Says [text] for message [id]; [more]: after what [id] is saying now, else instead of anything playing. */
    fun speak(id: Long, text: String, lang: String, sid: Int, speed: Float, more: Boolean): Boolean {
        val lex = lexicon ?: return false
        val eng = engine ?: return false
        // a long first sentence is cut so the voice starts sooner; also for a piece added while nothing is left to
        // make or play (an answer read while it is still being written comes in pieces)
        val quick = !more || pending.get() <= 0
        val parts = VoiceText.sentences(text, lang) { lex[it] }.let { if (quick) VoiceText.quickStart(it, lang) { w -> lex[w] } else it }
        if (parts.isEmpty()) return false
        val t = if (more) turn.get() else { stopTrack(); turn.incrementAndGet() }
        if (more) pending.addAndGet(parts.size) else pending.set(parts.size)
        for (s in parts) synth.execute {
            if (turn.get() != t) return@execute
            val key = "$sid|$speed|${s.phonemes}"
            val t0 = System.nanoTime()
            val kept = cache[key]
            val pcm = kept ?: try {
                eng.generate(s.text, s.phonemes, sid, speed) { turn.get() != t }?.also { cache[key] = it }
            } catch (e: Throwable) { null }
            if (pcm != null) android.util.Log.i("AnuVoice", "sentence ${if (kept != null) "kept" else "made"} in " +
                "${(System.nanoTime() - t0) / 1_000_000} ms, ${pcm.size * 1000L / eng.sampleRate} ms of speech")
            if (pcm != null && kept == null && pcm.size > eng.sampleRate / 2 && turn.get() == t)
                onMade((System.nanoTime() - t0) / 1e9 / (pcm.size.toDouble() / eng.sampleRate))
            if (pcm == null || turn.get() != t) { finished(id, t); return@execute }
            waiting.incrementAndGet()
            player.execute {
                waiting.decrementAndGet()
                if (turn.get() == t) { sound(id, t, true); play(id, t, s, pcm, eng.sampleRate); playing = null; if (waiting.get() == 0) sound(id, t, false) }
                finished(id, t)
            }
        }
        return true
    }

    private fun sound(id: Long, t: Int, on: Boolean) { main.post { if (turn.get() == t) onSound(id, on) } }

    private fun finished(id: Long, t: Int) {
        if (pending.decrementAndGet() <= 0 && turn.get() == t) main.post { if (turn.get() == t) onDone(id) }
    }

    private fun play(id: Long, t: Int, s: VoiceText.Sentence, pcm: FloatArray, rate: Int) {
        val tr = trackFor(rate) ?: return
        // where each word starts, by its share of the sentence
        val total = s.weights.sum().coerceAtLeast(1)
        var acc = 0
        val starts = s.weights.map { w -> (acc.toLong() * pcm.size / total).toInt().also { acc += w } }
        val head0 = tr.playbackHeadPosition
        val window = rate / 30
        playing = Playing(tr, head0, AnuLines.loudness(pcm, window), window)
        var shown = -1
        var off = 0
        val step = rate / 10
        if (tr.playState != AudioTrack.PLAYSTATE_PLAYING) tr.play()
        while (off < pcm.size && turn.get() == t) {
            val n = minOf(step, pcm.size - off)
            tr.write(pcm, off, n, AudioTrack.WRITE_BLOCKING)
            off += n
            val heard = tr.playbackHeadPosition - head0
            val w = starts.indexOfLast { it <= heard }
            if (w >= 0 && w != shown) { shown = w; val word = s.words[w]; main.post { if (turn.get() == t) onWord(id, word) } }
        }
        // let the words keep up with the sound until the sentence has played
        while (turn.get() == t && tr.playbackHeadPosition - head0 < pcm.size - rate / 20) {
            Thread.sleep(40)
            val w = starts.indexOfLast { it <= tr.playbackHeadPosition - head0 }
            if (w >= 0 && w != shown) { shown = w; val word = s.words[w]; main.post { if (turn.get() == t) onWord(id, word) } }
        }
    }

    private fun trackFor(rate: Int): AudioTrack? {
        track?.let { if (it.sampleRate == rate) return it; it.release() }
        return try {
            val min = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(maxOf(min, rate / 5 * 4))
                .setTransferMode(AudioTrack.MODE_STREAM).build().also { track = it }
        } catch (e: Throwable) { null }
    }

    private fun stopTrack() { track?.let { runCatching { it.pause(); it.flush() } } }

    fun stop() { turn.incrementAndGet(); pending.set(0); playing = null; stopTrack() }
}

/** Sentences already made, as raw float samples, kept up to [maxBytes]; the oldest go first. */
class VoiceCache(private val dir: File, private val maxBytes: Long = 40L shl 20) {
    private fun file(key: String) = File(dir, java.security.MessageDigest.getInstance("SHA-1")
        .digest(key.toByteArray()).joinToString("") { "%02x".format(it) } + ".f32")

    operator fun get(key: String): FloatArray? = file(key).takeIf { it.isFile }?.let { f ->
        runCatching {
            f.setLastModified(System.currentTimeMillis())
            val b = java.nio.ByteBuffer.wrap(f.readBytes()).order(java.nio.ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
            FloatArray(b.remaining()).also { b.get(it) }
        }.getOrNull()
    }

    operator fun set(key: String, pcm: FloatArray) {
        runCatching {
            dir.mkdirs()
            val b = java.nio.ByteBuffer.allocate(pcm.size * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            b.asFloatBuffer().put(pcm)
            file(key).writeBytes(b.array())
            val all = dir.listFiles().orEmpty().sortedBy { it.lastModified() }
            var size = all.sumOf { it.length() }
            for (f in all) { if (size <= maxBytes) break; size -= f.length(); f.delete() }
        }
    }
}
