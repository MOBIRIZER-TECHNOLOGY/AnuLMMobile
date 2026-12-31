package ai.anulm.mobile

import ai.anulm.sdk.AnuLMEngine
import ai.anulm.sdk.BpeTokenizer
import android.content.Context
import org.json.JSONObject
import java.io.File

/**
 * What the app asks of a language model, whichever it is (Pawan, 24 Dec 2026: "दोनों का ऐसा सिग्नेचर रखो जो दोनों मॉडल
 * चेंज करें तो भी काम अपना हो जाए"). AnuLM (ExecuTorch, [AnuLMText]) and Gemma (LiteRT-LM, the test app's GemmaText) both
 * sit behind it: the same question in, the same tool-call text out (ToolCall's `tool {"slot": "span"}`, `answer` or
 * `unsupported`, read and checked against the message by ToolCall.call, so neither model can invent a value), the same reply.
 */
interface TextModel : AutoCloseable {
    val name: String

    /** The model's own short answer to [q] in [lang] ("hi" or "en"). [onText] sees the text so far; true stops it. */
    fun answer(q: String, lang: String, maxNew: Int = 200, onText: (String) -> Boolean = { false }): Reply

    /** A phone tool call for [q] as ToolCall text; tools in [off] are never named. */
    fun toolText(q: String, off: Set<String> = emptySet()): Reply

    /** An answer to [q] from the book's [passages] alone ([BookRead]'s prompt), [BookRead.NONE] when they do not answer it; null for a
     *  model that is not asked to read. AnuLM is not: its reader said "not found" for 79 of 80 questions the books answer
     *  (edtech/packs/rag_eval, 20 Dec 2026), so the app shows the book's own sentences instead. */
    fun fromBook(q: String, lang: String, passages: List<String>): Reply? = null

    /** [fromBook] only says whether the passages answer [q]: the child sees the book's own sentences either way (AnuLM's pointer
     *  reader, v31r: its short span lost 25 right answers of the private Class 6 test and gained none, OPPO, 27 Dec 2026). */
    val judgesOnly: Boolean get() = false

    /** A word problem's arithmetic as one expression ([WordSum]), for the calculator to work out; null for a model that is not
     *  asked (AnuLM writes calculator steps with its adapter: Assistant.reason). */
    fun sumText(q: String): Reply? = null

    /** [toolText] read as a call; null when it is not a complete one. */
    fun toolCall(q: String, off: Set<String> = emptySet()): Pair<String, Map<String, String>>? = ToolCall.call(toolText(q, off).text, q)

    /** One reply and its times: [firstMs] from the call to the first new token, [decodeMs] for the tokens after the prompt. */
    data class Reply(val text: String, val promptTokens: Int = 0, val prefillMs: Long = 0, val firstMs: Long = 0,
                     val tokens: Int = 0, val decodeMs: Long = 0, val totalMs: Long = 0, val stopped: Boolean = false) {
        val tokPerSec get() = if (decodeMs > 0) tokens * 1000.0 / decodeMs else 0.0
    }
}

/** AnuLM behind [TextModel]: the prompts it was trained on (anulm.json "templates"), its tool grammar and adapter. */
class AnuLMText(val engine: AnuLMEngine, private val templates: Map<String, String>) : TextModel {
    override val name = "AnuLM"

    override fun answer(q: String, lang: String, maxNew: Int, onText: (String) -> Boolean): TextModel.Reply {
        val t0 = System.nanoTime()
        var first = 0L
        var stopped = false
        val (out, st) = engine.generate(engine.tok.encode(templates.getValue(lang).replace("{q}", q)), maxNew = maxNew) { gen ->
            if (first == 0L) first = (System.nanoTime() - t0) / 1_000_000
            val txt = engine.tok.bytesToText(engine.tok.bytes(gen))
            if (onText(clean(txt))) { stopped = true; true }
            else looping(gen) || txt.endsWith("Question:") || txt.endsWith("प्रश्न:")
        }
        return TextModel.Reply(clean(engine.tok.bytesToText(engine.tok.bytes(out))), st.promptTokens, st.prefillMs, first,
            st.genTokens, st.decodeMs, (System.nanoTime() - t0) / 1_000_000, stopped)
    }

    override fun toolText(q: String, off: Set<String>): TextModel.Reply {
        val t0 = System.nanoTime()
        val text = engine.withAdapter(true) { ToolCall.decode(engine, ToolCall.prompt(q), q, off = off).text }
        val ms = (System.nanoTime() - t0) / 1_000_000
        return TextModel.Reply(text, totalMs = ms, firstMs = ms)
    }

    /** With the pointer reader (v31r): its span out of [passages], widened to whole words, or [BookRead.NONE] when "not found"
     *  scores higher; null without it (v24), and the app shows the book's sentences. The PC's reader eval, step for step. */
    /** The reader as a second file (the PC's reader kit: anulm_reader.pte, [ai.anulm.sdk.ReaderFile]), set by the developer switch
     *  "reader" (TextModels.readerMode): its words from the passages, null for "not in the passages". Off by default. */
    @Volatile var fileReader: ((String, List<String>, Boolean) -> String?)? = null
    /** With [fileReader]: true, it only says whether the passages answer (the book's sentences shown); false, its words are the answer. */
    @Volatile var fileReaderJudges = true

    override val judgesOnly get() = engine.hasReader || (fileReader != null && fileReaderJudges)

    override fun fromBook(q: String, lang: String, passages: List<String>): TextModel.Reply? {
        fileReader?.let { r ->
            val t0 = System.nanoTime()
            val a = runCatching { r(q, passages, lang == "hi") }.onFailure { android.util.Log.w("AnuLM", "reader file failed", it) }.getOrNull()
            val ms = (System.nanoTime() - t0) / 1_000_000
            return TextModel.Reply(a?.takeIf { it.isNotBlank() } ?: BookRead.NONE, prefillMs = ms, totalMs = ms, firstMs = ms)
        }
        if (!engine.hasReader) return null
        val t0 = System.nanoTime()
        val (ask, body) = Prompts.readerParts(q, lang, passages)
        val ids = intArrayOf(engine.tok.eosId) + engine.tok.encode(ask) + engine.tok.encode(body)
        val (s, e) = engine.readerScores(ids)
        s[0] += PointerReader.NF_BIAS
        val span = PointerReader.bestSpan(s, e)
        val text = span?.let { (i, j) -> PointerReader.snap(engine.tok.bytesToText(engine.tok.bytes(ids.slice(i..j))).trim(), body) }
        val ms = (System.nanoTime() - t0) / 1_000_000
        return TextModel.Reply(text?.takeIf { it.isNotBlank() } ?: BookRead.NONE, promptTokens = s.size, prefillMs = ms, totalMs = ms, firstMs = ms)
    }

    override fun close() = engine.close()

    companion object {
        val DEFAULT_TEMPLATES get() = Prompts.chatTemplates   // prompts.json, shared with the PC

        /** The model's text without the next "Question:" it began. */
        fun clean(t: String) = t.substringBefore("\nQuestion:").substringBefore("\nप्रश्न:")
            .removeSuffix("Question:").removeSuffix("प्रश्न:").trim()

        /** The last 12 tokens are one short pattern (period 1-4) repeated: the model is stuck. */
        fun looping(gen: List<Int>): Boolean {
            val n = 12
            if (gen.size < n) return false
            val tail = gen.subList(gen.size - n, gen.size)
            return (1..4).any { p -> (p until n).all { tail[it] == tail[it - p] } }
        }

        /** AnuLM from its file and the anulm.json beside it, as the app loads it. */
        fun open(ctx: Context, f: File): AnuLMText {
            val tok = BpeTokenizer(ctx.assets.open("tokenizer.json").bufferedReader().readText())
            var templates = DEFAULT_TEMPLATES
            var adapter = false
            File(f.parentFile, "anulm.json").takeIf { it.exists() }?.let {
                val meta = JSONObject(it.readText())
                val t = meta.getJSONObject("templates")
                templates = mapOf("en" to t.getString("en"), "hi" to t.getString("hi"))
                adapter = meta.optBoolean("adapter", false)
            }
            return AnuLMText(AnuLMEngine(f.absolutePath, tok, adapter = adapter), templates)
        }
    }
}

/** The models the phone may run, and where each one's file is. Gemma's code is only in the test app (`assembleGemma`). */
object TextModels {
    const val ANULM = "anulm"
    const val GEMMA = "gemma"
    const val GEMMA_FILE = "gemma.litertlm"
    private const val GEMMA_CLASS = "ai.anulm.mobile.GemmaText"

    /** This build can run Gemma (the test app). */
    val gemmaBuilt: Boolean by lazy { runCatching { Class.forName(GEMMA_CLASS) }.isSuccess }

    /** The model the chat answers with: [GEMMA] when the test app's Models screen chose it and its file is here, else [ANULM]. */
    fun chat(ctx: Context): String =
        if (gemmaBuilt && prefs(ctx).getString(CHAT, ANULM) == GEMMA && file(ctx, GEMMA) != null) GEMMA else ANULM

    fun setChat(ctx: Context, id: String) { prefs(ctx).edit().putString(CHAT, if (id == GEMMA) GEMMA else ANULM).apply() }

    /** Word problems by the model's calculator steps, as the debug extra "calcsteps" set it ("on", "off"; "file": as anulm.json says);
     *  null: as anulm.json says. Debug builds only (MainActivity). */
    fun calcSteps(ctx: Context): Boolean? = when (prefs(ctx).getString(CALC, null)) { "on" -> true; "off" -> false; else -> null }
    fun setCalcSteps(ctx: Context, v: String) { prefs(ctx).edit().putString(CALC, v).apply() }

    /** The reader file (anulm_reader.pte beside the model) as the debug extra "reader" set it: "off" (the default), "judge" (it only says
     *  whether the book answers; the book's sentences are shown) or "span" (its words are the answer). Debug builds only. */
    fun readerMode(ctx: Context): String = prefs(ctx).getString(READER, "off")!!.takeIf { it in setOf("judge", "span") } ?: "off"
    fun setReaderMode(ctx: Context, v: String) { prefs(ctx).edit().putString(READER, v).apply() }
    const val READER_FILE = "anulm_reader.pte"

    /** Gemma on the phone's GPU (it falls back to the CPU when the GPU does not start). Only by the debug extra `gemmagpu`
     *  (run.py --gpu), not on the Models screen: on the OPPO (MT6835) it hung the phone, which restarted itself ("hang_detect",
     *  24 Dec 2026), so it is for trying other phones and tablets on purpose. */
    fun gemmaGpu(ctx: Context) = prefs(ctx).getBoolean(GPU, false)
    fun setGemmaGpu(ctx: Context, on: Boolean) { prefs(ctx).edit().putBoolean(GPU, on).apply() }

    private const val CHAT = "chat_model"
    private const val CALC = "calc_steps"
    private const val READER = "reader_file"
    private const val GPU = "gemma_gpu"
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("models", Context.MODE_PRIVATE)

    fun gemmaFile(ctx: Context) = File(ctx.getExternalFilesDir(null), GEMMA_FILE)

    fun file(ctx: Context, id: String): File? = when (id) {
        ANULM -> ModelStore.find(ctx)
        GEMMA -> gemmaFile(ctx).takeIf { it.isFile && it.length() > 0 }
        else -> null
    }

    /** Loads [id]; throws when its file is missing or this build has no such model. */
    fun open(ctx: Context, id: String): TextModel {
        val f = file(ctx, id) ?: error("no $id file on this phone")
        return when (id) {
            ANULM -> AnuLMText.open(ctx, f)
            GEMMA -> Class.forName(GEMMA_CLASS).getConstructor(String::class.java, String::class.java, Boolean::class.javaPrimitiveType)
                .newInstance(f.absolutePath, ctx.cacheDir.absolutePath, gemmaGpu(ctx)) as TextModel
            else -> error("unknown model $id")
        }
    }
}

/** A word problem's arithmetic asked of a chat model (Gemma): the model picks the numbers and the operations, the calculator
 *  does the sum, as with AnuLM's calculator steps (Gemma's own sums were 12 of 14 on the OPPO, 24 Dec 2026). */
object WordSum {
    const val SYSTEM = "You turn a school word problem (Hindi, English or Hinglish) into arithmetic. Reply with one line: only the " +
        "arithmetic expression that answers it, using the numbers in the problem and + - * / ( ), and a unit fact when the problem needs one " +
        "(60 minutes in an hour, 100 cm in a metre, 100 paise in a rupee, 1000 g in a kg). No words, no equals sign, no answer."
    private val EXPR = Regex("""[\d(][\d\s.+\-*/()]*[\d)]""")
    private val NUM = Regex("""\d+(?:\.\d+)?""")

    /** The longest expression in [reply] with an operation in it, when every number in it is one of [q]'s or a fact every child
     *  knows ([KNOWN]); null otherwise. */
    fun expression(reply: String, q: String): String? {
        val e = EXPR.findAll(reply.replace('×', '*').replace('÷', '/').replace(",", "")).map { it.value.trim() }
            .filter { x -> x.any { it in "+-*/" } }.maxByOrNull { it.length } ?: return null
        val asked = NUM.findAll(q.replace(",", "")).map { it.value }.toSet() + KNOWN
        return e.takeIf { NUM.findAll(it).all { n -> n.value in asked } }
    }

    /** Numbers a sum may use that the problem does not say: 60 minutes in an hour, 100 cm in a metre or paise in a rupee, 1000 g in
     *  a kg, 24 hours, 7 days, 12 months, 180° in a triangle, 360° around a point (not 2 or 4: "10 + 2" for "1, 3, 6, 10, next?"). On our own 24 class 6
     *  maths questions (e2e part maths6, 25 Dec 2026) Gemma's "180 - 50 - 60" for a triangle's third angle was refused for its 180. */
    private val KNOWN = setOf("7", "12", "24", "60", "100", "180", "360", "1000")
}

/** A tool call asked of a chat model (Gemma) in words, answered in ToolCall's own text so ToolCall.call checks it as it
 *  checks AnuLM's (every value copied from the message). */
object ChatToolPrompt {
    /** The tools and their slots, as ToolCall.KEYS has them, less the ones switched off. */
    fun system(off: Set<String>): String {
        val tools = ToolCall.KEYS.filter { (k, _) -> k != "answer" && k != "unsupported" && k !in off }
            .entries.joinToString("\n") { (k, v) -> "- $k" + if (v.isEmpty()) "" else " (" + v.joinToString(", ") + ")" }
        return "You turn a phone user's message (Hindi, English or Hinglish) into one phone action. Reply with exactly one line: " +
            "the tool's name, a space, then a JSON object of its slots, each value copied word for word from the message. Tools and their slots:\n" +
            "$tools\nExamples:\n" +
            "सुबह 6 बजे का अलार्म लगाओ -> set_alarm {\"time\": \"सुबह 6 बजे\"}\n" +
            "call mummy -> call {\"contact\": \"mummy\"}\n" +
            "torch on karo -> flashlight {\"state\": \"on\"}\n" +
            "Leave out a slot the message does not give. Reply answer if the message is a question (about a subject, a fact or a " +
            "word) and not a phone action, and unsupported if it needs the internet or another app. No other words."
    }

    private val NAME = Regex("""^(\w+)""")
    private val PAIR = Regex(""""(\w+)"\s*:\s*"([^"\\]*)"""")

    /** The model's reply cut to its first call line ("volume, {…}" and code fences mended). With [msg], a slot whose value is
     *  not the message's own words ("date": "today" for "remind me at 4 pm") or is empty is dropped, not the whole call:
     *  each kept slot passes ToolCall.call on its own. */
    fun line(raw: String, msg: String? = null): String {
        val lines = raw.replace("```json", "").replace("```", "").lines().map { it.trim().trim('`') }.filter { it.isNotEmpty() }
        val l = lines.firstOrNull { l -> ToolCall.KEYS.keys.any { l == it || Regex("""^${it}\s*[,:]?\s*\{""").containsMatchIn(l) } }
            ?: return lines.firstOrNull().orEmpty()
        val name = NAME.find(l)!!.value
        val pairs = PAIR.findAll(l.substringBefore("}")).map { it.groupValues[1] to it.groupValues[2].trim() }.filter { it.second.isNotEmpty() }.toList()
        fun text(ps: List<Pair<String, String>>) = if (ps.isEmpty()) name else name + " " + ps.joinToString(", ", "{", "}") { "\"${it.first}\": \"${it.second}\"" }
        if (msg == null) return text(pairs)
        return text(pairs.filter { ToolCall.call(text(listOf(it)), msg) != null })
    }
}
