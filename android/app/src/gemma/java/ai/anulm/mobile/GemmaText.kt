package ai.anulm.mobile

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.MessageCallback
import com.google.ai.edge.litertlm.SamplerConfig
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Gemma (a LiteRT-LM .litertlm file, on the phone's CPU) behind [TextModel]: the test app only (`assembleGemma`).
 * Each call is a new conversation, so one question never sees another. Tool calls come back in ToolCall's own text
 * format, which ToolCall.call then checks against the message exactly as it does AnuLM's.
 */
@OptIn(com.google.ai.edge.litertlm.ExperimentalApi::class)
class GemmaText(path: String, cacheDir: String, gpu: Boolean) : TextModel {
    /** [gpu]: on the phone's GPU when it starts there, else on the CPU; [name] says which. */
    private val engine: Engine
    override val name: String
    init {
        fun start(b: Backend) = Engine(EngineConfig(path, b, cacheDir = cacheDir)).also { it.initialize() }
        val onGpu = if (gpu) runCatching { start(Backend.GPU()) }
            .onFailure { android.util.Log.w("AnuLM", "Gemma did not start on the GPU, so the CPU: $it") }.getOrNull() else null
        engine = onGpu ?: start(Backend.CPU())
        name = if (onGpu != null) "Gemma (GPU)" else "Gemma"
    }

    override fun answer(q: String, lang: String, maxNew: Int, onText: (String) -> Boolean): TextModel.Reply =
        ask(if (lang == "hi") ANSWER_HI else ANSWER_EN, q, onText)

    override fun toolText(q: String, off: Set<String>): TextModel.Reply {
        val r = ask(ChatToolPrompt.system(off), q) { false }
        return r.copy(text = ChatToolPrompt.line(r.text, q))
    }

    override fun fromBook(q: String, lang: String, passages: List<String>): TextModel.Reply =
        ask(BookRead.system(lang), BookRead.user(q, passages)) { false }

    override fun sumText(q: String): TextModel.Reply = ask(WordSum.SYSTEM, q) { false }

    /** One question in a fresh conversation, streamed: the text so far goes to [onText], which may stop it. */
    private fun ask(system: String, q: String, onText: (String) -> Boolean): TextModel.Reply {
        val conv = engine.createConversation(ConversationConfig(systemInstruction = Contents.of(system),
            samplerConfig = SamplerConfig(1, 1.0, 0.0, 0)))   // top-k 1: greedy, as AnuLM's answers are
        val sb = StringBuilder()
        val done = CountDownLatch(1)
        val stop = AtomicBoolean(false)
        var error: Throwable? = null
        val t0 = System.nanoTime()
        var first = 0L
        var chunks = 0   // one streamed piece is about one token, when the library gives no count
        try {
            conv.sendMessageAsync(Message.user(q), object : MessageCallback {
                override fun onMessage(message: Message) {
                    if (first == 0L) first = (System.nanoTime() - t0) / 1_000_000
                    chunks++
                    sb.append(message.toString())
                    if (!stop.get() && onText(sb.toString().trim())) { stop.set(true); runCatching { conv.cancelProcess() } }
                }
                override fun onDone() = done.countDown()
                override fun onError(throwable: Throwable) { if (!stop.get()) error = throwable; done.countDown() }
            })
            done.await()
            error?.let { throw it }
            val total = (System.nanoTime() - t0) / 1_000_000
            val b = runCatching { conv.getBenchmarkInfo() }.getOrNull()
            val tokens = b?.lastDecodeTokenCount?.takeIf { it > 0 } ?: chunks
            val decodeMs = if (b != null && b.lastDecodeTokensPerSecond > 0) (tokens * 1000 / b.lastDecodeTokensPerSecond).toLong() else total - first
            val prefillMs = if (b != null && b.lastPrefillTokensPerSecond > 0) (b.lastPrefillTokenCount * 1000 / b.lastPrefillTokensPerSecond).toLong() else first
            return TextModel.Reply(sb.toString().trim(), b?.lastPrefillTokenCount ?: 0, prefillMs, first, tokens, decodeMs, total, stop.get())
        } finally {
            conv.close()
        }
    }

    override fun close() = engine.close()

    companion object {
        const val ANSWER_EN = "You are Anu, a kind tutor for Indian school children (classes 6 to 10). Answer the question in " +
            "simple British English, in two or three short sentences. If you do not know, say so."
        const val ANSWER_HI = "तुम अनु हो, भारत के स्कूली बच्चों (कक्षा 6 से 10) की प्यारी शिक्षिका। सवाल का जवाब सरल हिंदी में, " +
            "दो-तीन छोटे वाक्यों में दो। न पता हो तो साफ़ कह दो।"
    }
}
