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

class ChatToolPromptMendTest {
    @Test fun slotsNotFromTheMessageAreDroppedNotTheCall() {
        val q = "Remind me to drink water at 4 pm"
        val l = ChatToolPrompt.line("set_reminder {\"text\": \"drink water\", \"time\": \"4 pm\", \"date\": \"today\"}", q)
        assertEquals("set_reminder", ToolCall.call(l, q)?.first)
        assertFalse(l.contains("today"))
        assertEquals("volume", ToolCall.call(ChatToolPrompt.line("volume, {\"direction\": \"up\"}", "Turn the volume up"), "Turn the volume up")?.first)
        assertEquals("show_notes", ToolCall.call(ChatToolPrompt.line("show_notes {\"list\": []}", "mere notes dikhao"), "mere notes dikhao")?.first)
    }
}
