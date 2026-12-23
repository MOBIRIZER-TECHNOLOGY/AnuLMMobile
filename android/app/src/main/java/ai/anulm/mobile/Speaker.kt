package ai.anulm.mobile

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/**
 * Reads answers aloud: in अनु's own voice ([NeuralSpeech], Kokoro) once it is on the phone and loaded, else with
 * the phone's own text-to-speech engine (Google's, or the maker's). For the phone's engine only
 * voices installed on the phone are used: an engine may otherwise choose a "server" voice, which
 * sends the text to the internet (Google's does for Hindi when the Hindi voice is not downloaded).
 * Hindi answers use a hi-IN voice and English ones en-GB (UK English), then en-IN, then any English voice.
 */
class Speaker(ctx: Context, private val onFail: (lang: String) -> Unit = {}) {
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var ready = false
    /** How fast this phone makes अनु's voice, for [Profile.VOICE_AUTO]. */
    val speed = AutoVoice(PrefsKeyValue.of(ctx.applicationContext))
    /** अनु's own voice; [voice] picks it ([Profile.VOICE_ANU], [Profile.VOICE_ANU2]), the phone's, or by the phone's speed. */
    private val neural = NeuralSpeech(ctx.applicationContext, main,
        onWord = { id, w -> if (speaking == id) word = Spoken(id, w, ++wordN) },
        onSound = { id, on -> if (speaking == id && neuralId == id) sound(on) },
        onDone = { id -> if (speaking == id && neuralId == id) { speaking = null; word = null; neuralId = null; sounding = false } },
        onMade = { r -> speed.made(r) })
    /** The message अनु's own voice is reading now, if it is that voice. */
    @Volatile private var neuralId: Long? = null
    @Volatile var voice: String = Profile.VOICE_AUTO
        set(v) { field = v; settle() }
    @Volatile private var measuring = false
    /** The speed test is running (the automatic voice is the phone's meanwhile). */
    val speedTest: Boolean get() = measuring

    /** Loads or frees अनु's voice for [voice]. The automatic one on a phone not yet measured loads it once for the speed test,
     *  then keeps it only if it keeps up. */
    private fun settle() {
        val v = voice
        when {
            v == Profile.VOICE_PHONE -> neural.unload()
            v == Profile.VOICE_AUTO && speed.anuKeepsUp() == null -> {
                if (measuring || !neural.filesHere()) return
                measuring = true
                neural.load()
                neural.measure { r -> if (r != null) speed.measured(r); main.post { measuring = false; if (r != null && voice == v) settle() } }
            }
            wantsAnu() -> neural.load()
            else -> neural.unload()
        }
    }

    /** The UK lexicon came in: read with it from now on. */
    fun reload() { neural.reloadLexicon(); settle() }

    /** अनु's own voice reads (once loaded), for [voice] and this phone's speed. */
    fun wantsAnu(): Boolean = AutoVoice.anu(voice, speed.anuKeepsUp())
    /** अनु's own voice is on this phone (its files were downloaded or copied). */
    fun anuVoiceHere() = neural.filesHere()
    /** It is loaded and will be used. */
    val anuVoiceOn: Boolean get() = wantsAnu() && neural.ready
    private fun sid() = if (voice == Profile.VOICE_ANU2) 32 else 31   // Kokoro v1.0: hf_beta, hf_alpha
    @Volatile private var speakingLang = "en"
    /** The message being read now, for the stop button. */
    var speaking by mutableStateOf<Long?>(null); private set
    /** Sound is really coming out. अनु's own voice takes some seconds to make a new sentence: [speaking] is set, this is not yet. */
    var sounding by mutableStateOf(false); private set
    /** When sound last started to come out (ms since 1970; 0 before any), for the spoken-answer timing (ChatViewModel). */
    @Volatile var soundAt = 0L; private set
    private fun sound(on: Boolean) { if (on && !sounding) soundAt = System.currentTimeMillis(); sounding = on }
    /** How loud अनु's own voice is now (0..1), read every frame; null with the phone's voice, which gives words instead. */
    fun loudness(): Float? = neural.loudness()
    var available by mutableStateOf(true); private set
    /** Speech rate, 1 = the voice's normal (UI point 19: the child's chosen speed, Profile.speechRate). */
    @Volatile var rate = 1f
    /** The word being spoken now, as the voice says it: (message id, word, a counter that moves on every word), for
     *  the karaoke highlight (UI point 18). Null when nothing is spoken. Engines that do not report word ranges
     *  leave it null; the text is then read without a highlight, as before. */
    var word by mutableStateOf<Spoken?>(null); private set
    class Spoken(val id: Long, val word: String, val n: Int)
    private var wordN = 0
    /** The text of each utterance, to cut the word out of a reported range. */
    private val said = java.util.concurrent.ConcurrentHashMap<String, String>()

    private val tts: TextToSpeech = TextToSpeech(ctx.applicationContext) { status ->
        ready = status == TextToSpeech.SUCCESS
        main.post { available = ready }
    }.also { t ->
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String) { val base = id.substringBefore('.').toLongOrNull() ?: return; main.post { if (speaking == base) sound(true) } }
            override fun onRangeStart(id: String, start: Int, end: Int, frame: Int) {
                val t = said[id] ?: return
                val base = id.substringBefore('.').toLongOrNull() ?: return
                if (start < 0 || end > t.length || start >= end) return
                val w = t.substring(start, end)
                main.post { if (speaking == base) word = Spoken(base, w, ++wordN) }
            }
            // Utterance ids: "<message id>" and, for parts queued later, "<message id>.<n>". The message is
            // being spoken until the last of its parts is done.
            override fun onDone(id: String) {
                synthDone.remove(id)?.invoke(true)
                outstanding.remove(id)
                said.remove(id)
                val base = id.substringBefore('.')
                main.post { if (speaking?.toString() == base && outstanding.none { it.substringBefore('.') == base }) { speaking = null; word = null; sounding = false } }
            }
            // A voice listed as on the phone whose data was never downloaded fails here (Google's
            // Hindi voices do): the person is told how to add it, nothing goes to the network.
            @Suppress("OVERRIDE_DEPRECATION") override fun onError(id: String) { onError(id, TextToSpeech.ERROR) }
            override fun onError(id: String, code: Int) {
                synthDone.remove(id)?.let { it(false); return }
                android.util.Log.w("AnuVoice", "phone voice failed: $code")
                val l = speakingLang; onDone(id); main.post { onFail(l) } }
            override fun onStop(id: String, interrupted: Boolean) { onDone(id) }
        })
    }

    /** Every installed, offline voice of the phone's engine for [lang] ("hi" or "en"): the settings' list (PhoneVoices) and the debug voice check. */
    fun offlineVoices(lang: String): List<Voice> = offline().filter { it.locale.language == Locale.forLanguageTag(lang).language }
    private fun offline(): List<Voice> = (try { tts.voices } catch (e: Throwable) { null }).orEmpty().filter { v ->
        !v.isNetworkConnectionRequired && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in v.features
    }

    /** The phone voice picked for each language in the settings ("hi"/"en" to the engine's voice name; Profile.phoneVoiceHi/En). */
    @Volatile var picked: Map<String, String> = emptyMap()

    /** An installed, offline voice for the language: the one picked in the settings while it is on the phone, else the best
     *  match; null if the phone has none. */
    fun voiceFor(lang: String): Voice? {
        val offline = offline().ifEmpty { return null }
        picked[lang]?.let { n -> offline.firstOrNull { it.name == n }?.let { return it } }
        val wanted = if (lang == "hi") listOf("hi-IN", "hi") else listOf("en-GB", "en-IN", "en-US", "en")   // UK English first
        for (tag in wanted) {
            val want = Locale.forLanguageTag(tag)
            offline.filter { v -> v.locale.language == want.language && (want.country.isEmpty() || v.locale.country == want.country) }
                .minByOrNull { it.latency }?.let { return it }
        }
        return null
    }

    /** Plain words: no markdown marks, links or code fences, which voices read out as symbols. */
    fun clean(text: String): String = text
        .replace(Regex("```[\\s\\S]*?```"), " ")
        .replace(Regex("https?://\\S+"), " ")
        .replace(Regex("[*_#`>|]+"), " ")
        .replace(Regex("\\s+"), " ").trim()

    companion object {
        /** A spoken answer to a spoken question: its first two sentences, at most ~220 characters,
         *  cut at a sentence end (। . ! ?). Listening is harder than reading; the screen has the rest. */
        fun brief(text: String): String {
            val parts = Regex("""(?<=[।.!?])\s+""").split(text.trim()).filter { it.isNotBlank() }
            val out = StringBuilder()
            for (p in parts) {
                if (out.isNotEmpty() && (out.length + p.length > 220 || out.count { it in "।.!?" } >= 2)) break
                if (out.isNotEmpty()) out.append(' ')
                out.append(p)
            }
            return out.toString().ifEmpty { text }
        }
    }

    private val synthDone = java.util.concurrent.ConcurrentHashMap<String, (Boolean) -> Unit>()

    /** Speaks [text] into a WAV [file] instead of the speaker (the demo's "child asking aloud"), with the same
     *  offline voice; false when there is no voice for the language or the engine fails. */
    suspend fun synthesize(text: String, lang: String, file: java.io.File, voiceName: String? = null): Boolean {
        if (!ready) return false
        val voice = (if (voiceName != null) offline().firstOrNull { it.name == voiceName } else voiceFor(lang)) ?: return false
        val id = "synth.${System.nanoTime()}"
        return kotlinx.coroutines.withTimeoutOrNull(20_000) {
            kotlinx.coroutines.suspendCancellableCoroutine { cont ->
                synthDone[id] = { ok -> if (cont.isActive) cont.resumeWith(Result.success(ok)) }
                cont.invokeOnCancellation { synthDone.remove(id) }
                tts.voice = voice
                @Suppress("DEPRECATION")
                val params = android.os.Bundle().apply {
                    putString(TextToSpeech.Engine.KEY_FEATURE_NETWORK_SYNTHESIS, "false")
                    putString(TextToSpeech.Engine.KEY_FEATURE_EMBEDDED_SYNTHESIS, "true")
                }
                if (tts.synthesizeToFile(clean(text), params, file, id) != TextToSpeech.SUCCESS) synthDone.remove(id)?.invoke(false)
            }
        } ?: false
    }

    /** Reads [text] for message [id]; false when there is no voice for the language. */
    fun speak(id: Long, text: String, lang: String): Boolean = speak(id, text, lang, null)

    /** [voiceName]: this one voice of the phone's engine says it, whoever reads otherwise (the settings' "hear it"). */
    fun speak(id: Long, text: String, lang: String, voiceName: String?): Boolean {
        if (voiceName == null && wantsAnu()) {
            if (neural.ready) {
                if (ready) tts.stop()
                if (neural.speak(id, clean(text), lang, sid(), rate, more = false)) {
                    outstanding.clear(); said.clear()
                    speaking = id; word = null; sounding = false; speakingLang = lang; neuralId = id
                    return true
                }
            } else neural.load()   // not yet: the phone's voice says this one
        }
        neural.stop(); neuralId = null
        if (!ready) return false
        val voice = (if (voiceName != null) offline().firstOrNull { it.name == voiceName } else voiceFor(lang)) ?: return false
        tts.voice = voice
        android.util.Log.i("AnuVoice", "phone voice ${voice.name} for $lang")
        tts.setSpeechRate(rate)
        val say = clean(text).take(TextToSpeech.getMaxSpeechInputLength() - 1)
        if (say.isEmpty()) return false
        speaking = id
        word = null
        sounding = false
        speakingLang = lang
        outstanding.clear(); outstanding.add(id.toString())
        said.clear(); said[id.toString()] = say
        @Suppress("DEPRECATION")   // older engines read these; newer ones go by the voice chosen above
        val params = android.os.Bundle().apply {    // never the network voice, even as a fallback
            putString(TextToSpeech.Engine.KEY_FEATURE_NETWORK_SYNTHESIS, "false")
            putString(TextToSpeech.Engine.KEY_FEATURE_EMBEDDED_SYNTHESIS, "true")
        }
        tts.speak(say, TextToSpeech.QUEUE_FLUSH, params, id.toString())
        return true
    }

    /** Queues [text] after what message [id] is saying now (the rest of an answer whose first sentence
     *  was read while the model was still writing); starts it fresh when nothing of [id] is playing. */
    fun speakMore(id: Long, text: String, lang: String): Boolean {
        if (speaking != id) return speak(id, text, lang)
        if (neuralId == id) return neural.speak(id, clean(text), lang, sid(), rate, more = true)
        val say = clean(text).take(TextToSpeech.getMaxSpeechInputLength() - 1)
        if (say.isEmpty()) return false
        val uid = "$id.${++part}"
        outstanding.add(uid)
        said[uid] = say
        @Suppress("DEPRECATION")
        val params = android.os.Bundle().apply {
            putString(TextToSpeech.Engine.KEY_FEATURE_NETWORK_SYNTHESIS, "false")
            putString(TextToSpeech.Engine.KEY_FEATURE_EMBEDDED_SYNTHESIS, "true")
        }
        tts.speak(say, TextToSpeech.QUEUE_ADD, params, uid)
        return true
    }
    private val outstanding = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private var part = 0

    fun stop() { outstanding.clear(); said.clear(); tts.stop(); neural.stop(); neuralId = null; speaking = null; word = null; sounding = false }

    fun shutdown() { tts.stop(); tts.shutdown(); neural.unload() }
}
