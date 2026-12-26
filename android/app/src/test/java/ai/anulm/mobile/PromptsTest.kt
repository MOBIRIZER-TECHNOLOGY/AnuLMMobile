package ai.anulm.mobile

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The GPU PC's own cases (anulm/prompts_golden.json), rendered by the app's code: the prompt the app sends is the one trained on. */
class PromptsTest {
    private val kb = Knowledge(File("src/main/assets/knowledge.json").readText())
    private fun lang(q: String) = if (q.any { it in 'ऀ'..'ॿ' }) "hi" else "en"
    private fun passages(c: JSONObject) = c.getJSONArray("passages").let { a -> (0 until a.length()).map { a.getString(it) } }

    @Test fun goldenCases() {
        val cases = JSONObject(File("src/test/resources/prompts_golden.json").readText()).getJSONArray("cases")
        assertTrue(cases.length() >= 12)
        for (i in 0 until cases.length()) {
            val c = cases.getJSONObject(i)
            val got = when (c.getString("kind")) {
                "chat" -> AnuLMText.DEFAULT_TEMPLATES.getValue(lang(c.getString("q"))).replace("{q}", c.getString("q"))
                "reading" -> {
                    kb.readingLayout = c.getString("layout")
                    val ps = passages(c).mapIndexed { n, t -> Knowledge.Passage("p$n", lang(c.getString("q")), false, "", t, emptySet(), emptySet(), emptySet()) }
                    kb.readPrompt(c.getString("q"), ps)
                }
                "reader" -> Prompts.reader(c.getString("q"), lang(c.getString("q")), passages(c))
                "tool_call" -> (if (c.getString("lang") == "hi") ToolCall.PROMPT_HI else ToolCall.PROMPT_EN).replace("{m}", c.getString("m"))
                "intent" -> Agent.INTENT_PROMPT.replace("{m}", c.getString("m"))
                else -> error("unknown kind ${c.getString("kind")}")
            }
            assertEquals("case $i (${c.getString("kind")})", c.getString("expect"), got)
        }
        kb.readingLayout = "last"
    }

    /** The old copies agree with the file: knowledge.json's reading templates, ToolCall.prompt. */
    @Test fun oldCopiesAgree() {
        assertEquals(Prompts.json.getJSONObject("reading").getString("en"), kb.templates.getString("rc-en"))
        assertEquals(Prompts.json.getJSONObject("reading").getString("hi"), kb.templates.getString("rc-hi"))
        assertEquals("Question: फ़ोन टूल कॉल: set a timer\nAnswer:", ToolCall.prompt("set a timer"))
        assertFalse(Prompts.headerInPrompt)   // the chapter · topic line is for the child's eyes until a model is trained on it
        assertEquals("(Light · Shadows) ", Prompts.passageHeader("Light", "Shadows"))
    }
}
