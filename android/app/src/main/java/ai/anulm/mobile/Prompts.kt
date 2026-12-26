package ai.anulm.mobile

import org.json.JSONObject

/**
 * Every prompt AnuLM is sent, from one file (resources/prompts.json), the same file the GPU PC trains and tests with
 * (anulm/prompts.json in the AnuLM repo; 26 Dec 2026). PromptsTest renders each case of prompts_golden.json, the PC's own cases,
 * with this code. A Java resource, not an asset, so the JVM tests read the very file the app ships.
 */
object Prompts {
    val json: JSONObject by lazy {
        JSONObject(requireNotNull(Prompts::class.java.classLoader?.getResourceAsStream("prompts.json")) { "prompts.json missing" }
            .bufferedReader().use { it.readText() })
    }
    private fun of(l: String) = if (l == "hi") "hi" else "en"

    /** A plain question, as the model was trained on ("Question: {q}\nAnswer:"). */
    fun chat(lang: String): String = json.getJSONObject("chat").getString(of(lang))
    val chatTemplates: Map<String, String> get() = mapOf("en" to chat("en"), "hi" to chat("hi"))
    fun toolCall(lang: String): String = json.getJSONObject("tool_call").getString(of(lang))
    val intent: String get() = json.getString("intent")

    private fun ask(q: String, lang: String) =
        json.getString("ask_line").replace("{ask_word}", json.getJSONObject("ask_word").getString(of(lang))).replace("{question}", q)
    private fun passages(ps: List<String>) =
        ps.mapIndexed { i, t -> json.getString("passage").replace("{n}", "${i + 1}").replace("{text}", t) }.joinToString(json.getString("passage_sep"))

    /** The reading prompt in a model's [layout] ("last": passages then the question, v24; "sandwich": the question before and after, v31). */
    fun reading(q: String, lang: String, ps: List<String>, layout: String = "last"): String {
        val l = json.getJSONObject("reading_layouts").optString(layout).ifEmpty { json.getJSONObject("reading_layouts").getString("last") }
        val body = l.replace("{passages}", "\u0000P").replace("{ask}", ask(q, lang)).replace("\u0000P", passages(ps))
        return json.getJSONObject("reading").getString(of(lang)).replace("{q}", body)
    }

    /** The pointer reader's text after its EOS: the question, then the passages; no instruction line, no "Answer:". */
    fun reader(q: String, lang: String, ps: List<String>): String =
        json.getJSONObject("reader").getString("layout").replace("{passages}", "\u0000P").replace("{ask}", ask(q, lang)).replace("\u0000P", passages(ps))

    /** [reader] in its two parts, the question part with the "\n\n" after it and the passages, as the PC encodes them (each on its own). */
    fun readerParts(q: String, lang: String, ps: List<String>): Pair<String, String> {
        val l = json.getJSONObject("reader").getString("layout")
        return l.substringBefore("{passages}").replace("{ask}", ask(q, lang)) to passages(ps)
    }
    /** The pointer reader's own "not in the passages". */
    fun notFound(lang: String): String = json.getJSONObject("not_found").getString(of(lang))

    /** "(Chapter · Topic) " before a book passage the child sees; kept out of the model's prompt while in_model_prompt is false. */
    fun passageHeader(chapter: String, topic: String): String =
        json.getJSONObject("passage_header").getString("format").replace("{chapter}", chapter).replace("{topic}", topic)
    val headerInPrompt: Boolean get() = json.getJSONObject("passage_header").optBoolean("in_model_prompt", false)
}
