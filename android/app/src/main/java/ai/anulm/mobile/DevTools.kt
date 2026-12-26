package ai.anulm.mobile

import ai.anulm.sdk.Mel
import ai.anulm.sdk.Vision

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import org.pytorch.executorch.EValue
import org.pytorch.executorch.Module
import org.pytorch.executorch.Tensor
import java.io.File

/**
 * Developer entry points, started with adb (results go to logcat tag AnuLMBench):
 *
 *   am start -n ai.anulm.mobile/.MainActivity -e bench a.pte,b.pte --ei threads 4
 *   am start -n ai.anulm.mobile/.MainActivity --ez dump true [-e file x.pte]
 *   am start -n ai.anulm.mobile/.MainActivity -e script questions.jsonl
 *
 * `script` answers every {"id","q"} line of files/<name> through [Assistant] (the same path
 * as the chat screen) and writes files/<name>.out.jsonl; mobile/eval/phone_run.py drives it.
 */
object DevTools {
    const val TAG = "AnuLMBench"

    private fun load(path: String, threads: Int = 0): Module =
        (if (threads > 0) Module.load(path, Module.LOAD_MODE_MMAP, threads) else Module.load(path, Module.LOAD_MODE_MMAP))
            .also { it.loadMethod("forward") }

    private fun run(m: Module, ids: LongArray, pos: Long): FloatArray = m.forward(
        EValue.from(Tensor.fromBlob(ids, longArrayOf(1, ids.size.toLong()))),
        EValue.from(Tensor.fromBlob(longArrayOf(pos), longArrayOf(1))))[0].toTensor().dataAsFloatArray

    fun benchmark(ctx: Context, files: String, threads: Int): String {
        val dir = ctx.getExternalFilesDir(null)!!
        val sb = StringBuilder()
        for (name in files.split(",")) {
            try {
                val m = load(File(dir, name).absolutePath, threads)
                val t0 = System.nanoTime()
                run(m, LongArray(64) { 300L + it }, 0)
                val prefill = (System.nanoTime() - t0) / 1e6
                for (i in 0 until 4) run(m, longArrayOf(400L), 64L + i)
                val t1 = System.nanoTime()
                val n = 32
                for (i in 0 until n) run(m, longArrayOf(400L + i), 68L + i)
                val ms = (System.nanoTime() - t1) / 1e6 / n
                m.destroy()
                val line = "%s threads=%d prefill64=%.0fms decode=%.1fms/tok (%.1f tok/s)".format(name, threads, prefill, ms, 1000 / ms)
                Log.i(TAG, line); sb.append(line).append('\n')
            } catch (e: Throwable) {
                Log.e(TAG, "$name failed: $e"); sb.append("$name failed: $e\n")
            }
        }
        Log.i(TAG, "DONE")
        return sb.toString()
    }

    /** Teacher-forces each golden answer and writes the phone's top-8 logits per step
     *  (mobile/compare_dump.py tells rounding from a real bug). */
    fun dumpLogits(ctx: Context, file: String) {
        val dir = ctx.getExternalFilesDir(null)!!
        val m = load(File(dir, file).absolutePath, 4)
        val cases = JSONArray(ctx.assets.open("golden.json").bufferedReader().readText())
        val out = JSONArray()
        for (c in 0 until cases.length()) {
            val case = cases.getJSONObject(c)
            val p = case.getJSONArray("prompt_ids").let { a -> LongArray(a.length()) { a.getLong(it) } }
            val g = case.getJSONArray("greedy_ids").let { a -> LongArray(a.length()) { a.getLong(it) } }
            val steps = JSONArray()
            var logits = run(m, p, 0)
            for (i in g.indices) {
                val top = logits.indices.sortedByDescending { logits[it] }.take(8)
                steps.put(JSONObject().put("top", JSONArray(top)).put("val", JSONArray(top.map { logits[it].toDouble() }))
                    .put("gold", logits[g[i].toInt()].toDouble()))
                logits = run(m, longArrayOf(g[i]), (p.size + i).toLong())
            }
            out.put(steps)
        }
        File(dir, "$file.dump.json").writeText(out.toString())
        m.destroy()
        Log.i(TAG, "DUMP DONE")
    }

    /** The phone must pick the PC's next word wherever the PC's top-2 margin >= NEAR_TIE
     *  (int8 kernels round differently, so near-ties may flip), and every knowledge plan must
     *  match knowledge.py. Returns (all passed, report). */
    private const val NEAR_TIE = 0.5
    fun selfTest(ctx: Context, a: Assistant): Pair<Boolean, String> {
        val engine = a.engine ?: return false to "self test: AnuLM is not loaded"
        val sb = StringBuilder()
        var pass = 0
        val cases = JSONArray(ctx.assets.open("golden.json").bufferedReader().readText())
        for (i in 0 until cases.length()) {
            val c = cases.getJSONObject(i)
            val want = c.getJSONArray("prompt_ids").let { x -> IntArray(x.length()) { x.getInt(it) } }
            val got = engine.tok.encode(c.getString("prompt"))
            val tokOk = want.contentEquals(got)
            val gold = c.getJSONArray("greedy_ids").let { x -> List(x.length()) { x.getInt(it) } }
            val margins = c.optJSONArray("margins")
            val (picks, tps) = engine.argmaxUnderTeacher(got, gold)
            var same = 0; var bad = 0
            for (j in gold.indices) {
                if (picks[j] == gold[j]) same++
                else if (margins == null || margins.getDouble(j) >= NEAR_TIE) bad++
            }
            if (tokOk && bad == 0) pass++
            sb.append("Model check ${i + 1}: tokenizer ${if (tokOk) "OK" else "DIFFERS"}, same next word $same/${gold.size}" +
                (if (bad > 0) ", $bad clear disagreements" else "") + " · %.1f tok/s\n".format(tps))
        }
        val (ok, total, fail) = a.kb.selfTest()
        sb.append("Knowledge pack: $ok/$total plans match the PC" + (if (fail.isNotEmpty()) " (first miss: $fail)" else ""))
        val ag = AgentCheck.run(ctx.assets.open("agent_golden.jsonl").bufferedReader().readText(),
            { a.kb.plan(it).mode }, { Calc.solve(it) })
        sb.append("\nAgent: ${ag.ok}/${ag.total} command plans match the PC" +
            (if (ag.misses.isNotEmpty()) " (first miss: ${ag.misses[0].lineSequence().first()})" else ""))
        return (pass == cases.length() && ok == total && ag.ok == ag.total) to sb.toString()
    }

    /** The app's own reminder path (used when no calendar app exists): schedules one a minute
     *  ahead, reports what AlarmManager holds for this app, then cancels it. Debug builds only. */
    fun reminderCheck(ctx: Context) {
        val it = Reminders.add(ctx, "AnuLM reminder check", System.currentTimeMillis() + 60_000L)
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
        Log.i(TAG, "REMINDER added id=${it.id} stored=${Reminders.all(ctx).size} next=${am.nextAlarmClock}")
        Thread.sleep(3000)
        Reminders.cancel(ctx, it.id)
        Log.i(TAG, "REMINDER cancelled stored=${Reminders.all(ctx).count { r -> r.id == it.id }}")
    }

    /** The golden commands planned with the phone's own model labels (Assistant.intent); writes
     *  files/agent.out.jsonl: per command the labels the phone chose, the plan, and whether it
     *  matches agent.py's plan on the PC. */
    fun runAgent(ctx: Context, a: Assistant) {
        val dir = ctx.getExternalFilesDir(null)!!
        val outF = File(dir, "agent.out.jsonl")
        outF.writeText("")
        val rows = ctx.assets.open("agent_golden.jsonl").bufferedReader().readLines().filter { it.isNotBlank() }.map { JSONObject(it) }
        Log.i(TAG, "AGENT START ${rows.size}")
        var same = 0
        var liveSame = 0
        for (r in rows) {
            val labels = JSONObject()
            var ms = 0L
            val agent = Agent({ q -> val t0 = System.nanoTime(); val l = a.intent(q); ms += (System.nanoTime() - t0) / 1_000_000; labels.put(q, l); l },
                { a.kb.plan(it).mode }, { Calc.solve(it) })
            val t0 = System.nanoTime()
            val o = JSONObject().put("id", r.getString("id")).put("q", r.getString("q"))
            try {
                val steps = agent.plan(r.getString("q"))
                val got = steps.map { AgentCheck.stepKey(AgentCheck.toJson(it)) }
                val want = r.getJSONArray("plan").let { p -> (0 until p.length()).map { AgentCheck.stepKey(p.getJSONObject(it)) } }
                val ok = got == want
                if (ok) same++
                o.put("same", ok).put("intents", labels).put("pc_intents", r.optJSONObject("intents") ?: JSONObject())
                    .put("plan", org.json.JSONArray(steps.map { AgentCheck.toJson(it) }))
                    .put("intent_ms", ms).put("ms", (System.nanoTime() - t0) / 1_000_000)
                // The path the app really uses when the model writes its own tool calls (anulm.json
                // "toolcall": true): the same golden plans through Assistant's agent, reported beside.
                if (a.toolCalls) {
                    val live = Agent(a::intent, { a.kb.plan(it).mode }, { Calc.solve(it) }, a::toolCall).plan(r.getString("q"))
                    val liveOk = live.map { AgentCheck.stepKey(AgentCheck.toJson(it)) } == want
                    if (liveOk) liveSame++
                    o.put("live_same", liveOk).put("live_plan", org.json.JSONArray(live.map { AgentCheck.toJson(it) }))
                }
            } catch (e: Throwable) { o.put("error", e.toString()) }
            outF.appendText(o.toString() + "\n")
        }
        if (a.toolCalls) Log.i(TAG, "AGENT LIVE same $liveSame/${rows.size}")
        Log.i(TAG, "AGENT DONE same $same/${rows.size}")
    }

    /** Every {"id","wav"} line of files/<name> through [Assistant.hear]; writes files/<name>.out.jsonl.
     *  The first clip's log-mel is also written to files/<id>.mel.f32 to compare with the PC. */
    fun runAsr(ctx: Context, a: Assistant, name: String, hindi: ((FloatArray) -> String?)? = null, english: ((FloatArray) -> String)? = null) {
        val dir = ctx.getExternalFilesDir(null)!!
        val outF = File(dir, "$name.out.jsonl")
        outF.writeText("")
        val lines = File(dir, name).readLines().filter { it.isNotBlank() }
        Log.i(TAG, "ASR START ${lines.size}")
        for ((i, line) in lines.withIndex()) {
            val r = JSONObject(line)
            try {
                val audio = Mel.readWav(File(dir, r.getString("wav")))
                if (i == 0) {
                    val (mel, frames) = Mel.logMel(audio)
                    val bb = java.nio.ByteBuffer.allocate(mel.size * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN)
                    bb.asFloatBuffer().put(mel)
                    File(dir, r.getString("id") + ".mel.f32").writeBytes(bb.array())
                    r.put("mel_frames", frames)
                }
                if (r.optString("ear") == "hindi") {
                    // The app's Hindi ear (indic-lekhan); "" with ear_missing when its files are not on the phone.
                    val t0 = System.nanoTime()
                    val t = hindi?.invoke(audio)
                    r.put("hyp", t.orEmpty()).put("seconds", (System.nanoTime() - t0) / 1e9).put("ear", if (hindi == null) "missing" else "hindi")
                } else if (r.optString("ear") == "english") {
                    // The English ear (Moonshine tiny); "" with ear missing when its files are not on the phone.
                    val t0 = System.nanoTime()
                    val t = english?.invoke(audio)
                    r.put("hyp", t.orEmpty()).put("seconds", (System.nanoTime() - t0) / 1e9).put("ear", if (english == null) "missing" else "english")
                } else {
                    val h = a.hear(audio)
                    r.put("hyp", h.text).put("seconds", h.seconds).put("mel_ms", h.melMs).put("enc_ms", h.encMs)
                        .put("dec_ms", h.decMs).put("tokens", h.tokens)
                    if (r.has("target")) {                          // pronunciation scores (Pron.kt)
                        val t0 = System.nanoTime()
                        val p = a.pronounce(audio, r.getString("target"))
                        r.put("pron_ms", (System.nanoTime() - t0) / 1_000_000)
                        if (p != null) r.put("pron", org.json.JSONArray(p.words.map {
                            JSONObject().put("w", it.w).put("lp", it.lp.toDouble()).put("lp_min", it.lpMin.toDouble()).put("gop", it.gop.toDouble())
                        })).put("pauses", p.pauses).put("longest_pause", p.longestPause.toDouble())
                    }
                }
            } catch (e: Throwable) {
                r.put("error", e.toString())
            }
            outF.appendText(r.toString() + "\n")
            Log.i(TAG, "ASR ${i + 1}/${lines.size} ${r.optString("id")}")
        }
        Log.i(TAG, "ASR DONE")
    }

    /** Every {"id","image","q"} line of files/<name> through [Assistant.look]; writes
     *  files/<name>.out.jsonl, and the first image's pixels to files/<id>.pix.f32. */
    fun runLook(ctx: Context, a: Assistant, name: String) {
        val dir = ctx.getExternalFilesDir(null)!!
        val outF = File(dir, "$name.out.jsonl")
        outF.writeText("")
        val lines = File(dir, name).readLines().filter { it.isNotBlank() }
        Log.i(TAG, "LOOK START ${lines.size}")
        for ((i, line) in lines.withIndex()) {
            val r = JSONObject(line)
            try {
                val bmp = Vision.load(File(dir, r.getString("image")))
                if (i == 0) {
                    val px = Vision.pixels(bmp)
                    val bb = java.nio.ByteBuffer.allocate(px.size * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN)
                    bb.asFloatBuffer().put(px)
                    File(dir, r.getString("id") + ".pix.f32").writeBytes(bb.array())
                }
                val s = a.look(bmp, r.optString("q"))
                r.put("hyp", s.text).put("prep_ms", s.prepMs).put("enc_ms", s.encMs).put("dec_ms", s.decMs)
                    .put("tokens", s.tokens)
            } catch (e: Throwable) {
                r.put("error", e.toString())
            }
            outF.appendText(r.toString() + "\n")
            Log.i(TAG, "LOOK ${i + 1}/${lines.size} ${r.optString("id")}")
        }
        Log.i(TAG, "LOOK DONE")
    }

    /** `--es ttsbench <threads,threads>`: अनु's own voice (Kokoro, files in tts/kokoro) on this phone. Per thread
     *  count: load time, then per sentence (Hindi and English, textbook style) the time to make it, its length and
     *  the ratio (below 1 is faster than it plays), and the app's memory. The audio goes to files/ttsbench_*.wav. */
    /** [subdir]: another folder of Kokoro files under the external files folder (e.g. the fp32 model under the
     *  int8 file name), to compare builds. */
    fun ttsBench(ctx: Context, threadList: String, subdir: String? = null) {
        val dir = subdir?.let { File(ctx.getExternalFilesDir(null), it) } ?: KokoroFiles.dir(ctx)
        val lex = KokoroLexicon(File(dir, KokoroFiles.LEXICON))
        val hi = listOf("पौधे अपना भोजन ख़ुद बनाते हैं।", "इसे प्रकाश संश्लेषण कहते हैं, और इसके लिए सूरज की रोशनी चाहिए।",
            "शाबाश! बिल्कुल सही। अब अगला सवाल करते हैं।", "3/4 का मतलब है चार में से तीन हिस्से।")
        val en = listOf("Plants make their own food.", "This process is called photosynthesis, and it needs sunlight.",
            "Well done! That is exactly right. Let us try the next question.", "Three quarters means three parts out of four.")
        for (th in threadList.split(',').mapNotNull { it.trim().toIntOrNull() }) {
            val t0 = System.nanoTime()
            val eng = openKokoro(dir, th)
            Log.i(TAG, "TTS threads=$th load_ms=${(System.nanoTime() - t0) / 1_000_000} pss_mb=${android.os.Debug.getPss() / 1024}")
            for ((lang, list) in listOf("hi" to hi, "en" to en)) for ((i, s) in list.withIndex()) {
                val sent = VoiceText.sentences(s, lang) { lex[it] }
                var made = 0L; var secs = 0.0
                val all = ArrayList<Float>()
                for (x in sent) {
                    val t = System.nanoTime()
                    val a = eng.generate(x.text, x.phonemes, 31, 1f) { false } ?: continue
                    made += System.nanoTime() - t; secs += a.size.toDouble() / eng.sampleRate; a.forEach { all.add(it) }
                }
                Log.i(TAG, "TTS threads=$th $lang$i ms=${made / 1_000_000} audio_s=${"%.2f".format(secs)} rtf=${"%.2f".format(made / 1e9 / secs)} " +
                    "pss_mb=${android.os.Debug.getPss() / 1024} ph=${sent.joinToString(" | ") { it.phonemes }}")
                if (th == threadList.split(',').first().trim().toIntOrNull()) wav(File(ctx.getExternalFilesDir(null), "ttsbench_${lang}$i.wav"), all.toFloatArray(), eng.sampleRate)
            }
            eng.close()
        }
        Log.i(TAG, "TTS DONE")
    }

    /** `--es ttswords <name>`: every {"id","say","lang","options"} line of files/<name> spoken to files/<id>.wav (the rows can then
     *  go through [runAsr]); files/<name>.out.jsonl gets the sounds of the line and of each option, to see two that sound alike.
     *  A row's "voice" picks who speaks: "anu" (default, Kokoro speaker 31), "anu2" (32) or "phone" (the phone's own offline
     *  voice, chosen as [Speaker.voiceFor] chooses it for the child; needs [speaker]). Each row gets back the voice used
     *  ("voice_used"), the time to make it ("make_ms"), its length ("audio_s") and their ratio ("rtf", below 1 is faster
     *  than it plays), or "error". tools/e2e/voice.py reads these. */
    fun ttsWords(ctx: Context, name: String, speaker: Speaker? = null) {
        val files = ctx.getExternalFilesDir(null)!!; val dir = KokoroFiles.dir(ctx)
        val rows = File(files, name).readLines().filter { it.isNotBlank() }.map { JSONObject(it) }
        // "phone" is the voice the app picks; "phone:<name>" one named voice of the phone's engine (the debug voice check)
        val kokoro = rows.any { !it.optString("voice", "anu").startsWith("phone") }
        val lex = if (kokoro) KokoroLexicon(File(dir, KokoroFiles.LEXICON)) else null
        val eng = if (kokoro) runCatching { openKokoro(dir, 4) }.getOrNull() else null
        fun sounds(t: String, lang: String) = VoiceText.sentences(t, lang) { lex?.get(it) }
        // the phone's engine answers its first call only after it has started
        if (speaker != null && rows.any { it.optString("voice").startsWith("phone") }) {
            val t0 = System.currentTimeMillis()
            while (speaker.voiceFor("hi") == null && speaker.voiceFor("en") == null && System.currentTimeMillis() - t0 < 10_000) Thread.sleep(200)
            for (l in listOf("hi", "en")) Log.i(TAG, "TTSVOICES $l " + speaker.offlineVoices(l).joinToString(" ") { "${it.name}:q${it.quality}:l${it.latency}" })
        }
        val out = rows.joinToString("\n") { r ->
            val lang = r.getString("lang"); val say = r.getString("say"); val voice = r.optString("voice", "anu")
            val wavF = File(files, r.getString("id") + ".wav")
            try {
                val t0 = System.nanoTime()
                if (voice.startsWith("phone")) {
                    val named = voice.substringAfter(':', "").ifEmpty { null }
                    val v = if (named != null) speaker?.offlineVoices(lang)?.firstOrNull { it.name == named } else speaker?.voiceFor(lang)
                    val ok = v != null && speaker != null && kotlinx.coroutines.runBlocking { speaker.synthesize(say, lang, wavF, named) }
                    if (!ok) error(if (speaker == null) "no speaker" else if (v == null) "the phone has no offline $lang voice" else "the phone's voice made nothing")
                    r.put("voice_used", "phone: ${v!!.name}")
                    r.put("audio_s", Mel.readWav(wavF).size / 16000.0)
                } else {
                    val e = eng ?: error("अनु's voice files are not on the phone")
                    val sid = if (voice == "anu2") 32 else 31
                    val said = sounds(say, lang)
                    val pcm = said.flatMap { x -> e.generate(x.text, x.phonemes, sid, 1f) { false }?.toList().orEmpty() }
                    if (pcm.isEmpty()) error("अनु's voice made nothing")
                    wav(wavF, pcm.toFloatArray(), e.sampleRate)
                    r.put("voice_used", "kokoro: speaker $sid").put("audio_s", pcm.size.toDouble() / e.sampleRate)
                    r.put("ph", said.joinToString(" ") { it.phonemes })
                }
                val ms = (System.nanoTime() - t0) / 1_000_000
                r.put("make_ms", ms).put("rtf", ms / 1000.0 / r.getDouble("audio_s"))
            } catch (e: Throwable) {
                r.put("error", e.message ?: e.toString())
            }
            r.optJSONArray("options")?.let { o -> r.put("ph_options", org.json.JSONArray((0 until o.length()).map { i -> sounds(o.getString(i), lang).joinToString(" ") { it.phonemes } })) }
            Log.i(TAG, "TTSWORDS ${r.getString("id")} ${r.optString("voice_used")} ${r.optString("error")}")
            r.toString()
        }
        File(files, "$name.out.jsonl").writeText(out + "\n")
        eng?.close()
        Log.i(TAG, "TTSWORDS DONE")
    }

    /** 16-bit mono WAV. */
    fun wav(f: File, x: FloatArray, rate: Int) {
        val n = x.size
        val b = java.nio.ByteBuffer.allocate(44 + n * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + n * 2).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
            .putInt(rate).putInt(rate * 2).putShort(2).putShort(16).put("data".toByteArray()).putInt(n * 2)
        for (v in x) b.putShort((v.coerceIn(-1f, 1f) * 32767).toInt().toShort())
        f.writeBytes(b.array())
    }

    fun runScript(ctx: Context, a: Assistant, name: String) {
        val dir = ctx.getExternalFilesDir(null)!!
        val outF = File(dir, "$name.out.jsonl")
        outF.writeText("")
        val lines = File(dir, name).readLines().filter { it.isNotBlank() }
        Log.i(TAG, "SCRIPT START ${lines.size}")
        val rt = Runtime.getRuntime()
        for ((i, line) in lines.withIndex()) {
            val r = JSONObject(line)
            val q = r.getString("q")
            val t0 = System.nanoTime()
            // a command: what the chat screen would show ("study": true asks as the kid app does, with no actions)
            val steps = if (r.optBoolean("study")) null else a.actionPlan(q)
            // and searches its class's packs, as the kid app does (KidShell -> Assistant.allow): "class" in the line, 6 when not given.
            // All packs let the class 10 maths pack answer class 6 questions ("सबसे लंबी नदी" -> a theorem on tangents), which no child sees.
            if (r.optBoolean("study") && a.only == null) a.allow = a.packs.map { it.id }.filter { it.startsWith("class${r.optInt("class", 6)}_") }.toSet()
            if (steps != null) {
                val lang = if (Roman.isHinglish(q)) "hi" else a.langOf(q)   // as the chat screen (ChatViewModel) shows it
                r.put("mode", "act").put("answer", steps.joinToString("\n") { Tools.describe(it, lang) })
                    .put("tools", JSONArray(steps.map { it.tool ?: it.kind })).put("ms", (System.nanoTime() - t0) / 1_000_000)
                outF.appendText(r.toString() + "\n")
                Log.i(TAG, "SCRIPT ${i + 1}/${lines.size} ${r.optString("id")} ACT")
                continue
            }
            // "own": true asks as "किताब + मेरी जानकारी" does (the model may answer what the books do not)
            val res = try { if (r.has("own")) a.answer(q, own = r.optBoolean("own")) else a.answer(q) } catch (e: Throwable) {
                r.put("error", e.toString()); outF.appendText(r.toString() + "\n"); continue
            }
            val ms = (System.nanoTime() - t0) / 1_000_000
            r.put("mode", res.kind.name.lowercase()).put("answer", res.text).put("model_answer", res.modelText)
                .put("grounded", res.grounded).put("check_answer", res.checkText).put("passages", JSONArray((res.cards.ifEmpty { listOfNotNull(res.source) }).map { it.id }))
                .put("ms", ms).put("tok_s", res.stats?.tokPerSec ?: 0.0).put("gen_tokens", res.stats?.genTokens ?: 0)
                .put("prompt_tokens", res.stats?.promptTokens ?: 0)
                .put("heap_mb", (rt.totalMemory() - rt.freeMemory()) / 1_000_000)
            outF.appendText(r.toString() + "\n")
            Log.i(TAG, "SCRIPT ${i + 1}/${lines.size} ${r.optString("id")} ${res.kind} ${ms}ms")
        }
        Log.i(TAG, "SCRIPT DONE")
    }
}
