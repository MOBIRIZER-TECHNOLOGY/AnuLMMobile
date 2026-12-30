package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmallTalkTest {
    @Test fun greetingsThanksAndGoodbyes() {
        val k = SmallTalk.Kind.entries
        assertEquals(SmallTalk.Kind.HOW, SmallTalk.kind("hello how are you"))
        assertEquals(SmallTalk.Kind.HOW, SmallTalk.kind("Hi Anu, how are you?"))
        assertEquals(SmallTalk.Kind.HOW, SmallTalk.kind("नमस्ते अनु दीदी, आप कैसी हो?"))
        assertEquals(SmallTalk.Kind.HELLO, SmallTalk.kind("नमस्ते अनुक"))   // as the ear heard "नमस्ते अनु"
        assertEquals(null, SmallTalk.kind("नमस्ते अनुक्रम क्या है"))
        assertEquals(SmallTalk.Kind.HELLO, SmallTalk.kind("नमस्ते"))
        assertEquals(SmallTalk.Kind.HELLO, SmallTalk.kind("Good morning!"))
        assertEquals(SmallTalk.Kind.THANKS, SmallTalk.kind("thank you so much anu"))
        assertEquals(SmallTalk.Kind.THANKS, SmallTalk.kind("धन्यवाद!"))
        assertEquals(SmallTalk.Kind.BYE, SmallTalk.kind("ok bye".removePrefix("ok ")))
        assertEquals(4, k.size)
    }

    @Test fun aQuestionIsNotSmallTalk() {
        for (q in listOf("hello, what is a magnet?", "how are you made, plants?", "हाय, चुंबक क्या है?", "hindi", "history",
                "how are plants useful", "thank you ma'am poem summary", "byelaws", "नमस्ते का मतलब क्या है?", ""))
            assertNull(q, SmallTalk.kind(q))
        assertNull(SmallTalk.reply("what is a noun?", false))
    }
}
