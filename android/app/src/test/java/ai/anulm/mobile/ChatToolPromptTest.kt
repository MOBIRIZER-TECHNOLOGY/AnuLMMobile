package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Gemma's tool calls are read by ToolCall.call, as AnuLM's are: a value not in the message is no call. */
class ChatToolPromptTest {
    @Test fun aChatModelsReplyBecomesACheckedCall() {
        val q = "Set an alarm for 7:30 am"
        assertEquals("set_alarm", ToolCall.call(ChatToolPrompt.line("```\nset_alarm {\"time\": \"7:30 am\"}\n```"), q)?.first)
        assertEquals("set_alarm", ToolCall.call(ChatToolPrompt.line("Sure!\nset_alarm{\"time\": \"7:30 am\"}"), q)?.first)
        assertEquals("answer", ChatToolPrompt.line("answer"))
        assertNull(ToolCall.call(ChatToolPrompt.line("set_alarm {\"time\": \"8 pm\"}"), q))   // 8 pm is not in the message
    }

    @Test fun switchedOffToolsAreNotOffered() {
        val p = ChatToolPrompt.system(setOf("call"))
        assertFalse(p.contains("- call "))
        assertTrue(p.contains("- set_alarm (time, date)"))
    }
}
