package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The Gemma chat's book answers (BookRead, Assistant with no AnuLM engine): the model's words are kept only when they are the book's. */
class BookReadTest {
    private val passage = "एक मीटर में 100 सेंटीमीटर होते हैं। लंबाई मापने के लिए हम मीटर और सेंटीमीटर का उपयोग करते हैं।"

    @Test fun theBooksWordsAreKept() {
        assertEquals("एक मीटर में 100 सेंटीमीटर होते हैं।",
            BookRead.check("**एक मीटर में 100 सेंटीमीटर होते हैं।**", listOf(passage), "एक मीटर में कितने सेंटीमीटर होते हैं?"))
    }

    @Test fun aNumberOfItsOwnIsRefused() {
        val q = "एक मीटर में कितने सेंटीमीटर होते हैं?"
        assertNull(BookRead.check("एक मीटर में 10 सेंटीमीटर होते हैं।", listOf(passage), q))
        assertNull(BookRead.check("एक मीटर में दस सेंटीमीटर होते हैं।", listOf(passage), q))
    }

    @Test fun notInTheBookAndWordsFromElsewhereAreRefused() {
        assertNull(BookRead.check(BookRead.NONE, listOf(passage), "चुंबक क्या है?"))
        assertNull(BookRead.check("The passages do not say why plants need sunlight.", listOf("Plants need sunlight to make food."), "why do plants need sunlight"))
        assertTrue(BookRead.none("अनुच्छेद में यह नहीं बताया गया है।") && !BookRead.none("पौधे सूर्य के प्रकाश में भोजन बनाते हैं।"))
        assertNull(BookRead.check("NOT IN BOOK", listOf(passage), "चुंबक क्या है?"))
        assertNull(BookRead.check("चुंबक लोहे को अपनी ओर खींचता है और उसके दो ध्रुव होते हैं।", listOf(passage), "चुंबक क्या है?"))
    }

    @Test fun anAnswerAboutSomethingElseIsRefused() {
        val p = "कपड़े का बहुवचन कपड़े होता है। लड़का का बहुवचन लड़के होता है।"
        assertNull(BookRead.check("कपड़े का बहुवचन कपड़े होता है।", listOf(p), "'लड़का' का बहुवचन क्या है?"))
        assertNotNull(BookRead.check("लड़का का बहुवचन लड़के होता है।", listOf(p), "'लड़का' का बहुवचन क्या है?"))
    }

    @Test fun aWordSumIsTheQuestionsNumbersOnly() {
        val q = "रवि के पास 45 रुपये थे। उसने 18 रुपये की कॉपी खरीदी। कितने रुपये बचे?"
        assertEquals("45 - 18", WordSum.expression("45 - 18", q))
        assertEquals("500 - (120 + 80)", WordSum.expression("```\n500 - (120 + 80)\n```", "500 रुपये, 120 की कॉपी, 80 की कलम"))
        assertEquals("96 / 8", WordSum.expression("96 ÷ 8", "96 toffees, 8 children"))
        assertNull(WordSum.expression("45 - 17", q))   // a number of its own
        assertNull(WordSum.expression("27", q))        // the answer, not the sum
        assertEquals("2*60+20", WordSum.expression("2*60+20", "2 ghante 20 minute mein kitne minute hote hain?"))   // 60 minutes in an hour
    }

    @Test fun thePromptCarriesThePassagesAndTheQuestion() {
        val u = BookRead.user("Q?", listOf("one", "two"))
        assertTrue(u.contains("[1] one") && u.contains("[2] two") && u.endsWith("Question: Q?"))
        assertTrue(BookRead.system("hi").contains("Hindi") && BookRead.system("en").contains(BookRead.NONE))
    }

    /** A reading model that answers with the first sentence of the first passage, or says the passages do not answer. */
    private class Reader(val none: Boolean, val say: ((List<String>) -> String)? = null) : TextModel {
        override val name = "reader"
        var asked = 0
        override fun answer(q: String, lang: String, maxNew: Int, onText: (String) -> Boolean) = error("not in book-only")
        override fun toolText(q: String, off: Set<String>) = TextModel.Reply("answer")
        override fun fromBook(q: String, lang: String, passages: List<String>): TextModel.Reply {
            asked++
            val first = passages[0].split("।")[0].trim() + "।"
            return TextModel.Reply(if (none) BookRead.NONE else say?.invoke(passages) ?: first)
        }
        override fun sumText(q: String) = TextModel.Reply("45 - 18")
        override fun close() {}
    }

    private fun assistant(m: TextModel): Assistant {
        val packs = File("src/main/assets/packs").listFiles { f -> f.name.endsWith(".pack") }!!.map { f -> f.inputStream().use { StudyPack.read(it) } }
        return Assistant(null, Knowledge(File("src/main/assets/knowledge.json").readText()),
            AnuLMText.DEFAULT_TEMPLATES, toolCalls = true, model = m).apply {
            this.packs = packs; allow = packs.map { it.id }.filter { it.startsWith("class6_") }.toSet(); bookOnly = true
        }
    }

    @Test fun theGemmaChatAnswersFromTheBookWithNoAnuLM() {
        val q = "गेहूँ की जड़ कैसी होती है?"
        val r = Reader(false)
        val a = assistant(r).answer(q)
        assertEquals(1, r.asked)
        assertEquals(Assistant.Kind.READ, a.kind)
        assertNotNull(a.source)
        assertTrue(a.text, a.source!!.text.contains(a.text.removeSuffix("।")))
        // the passages do not answer: the book's own sentences, as the app shows them with AnuLM
        val quoted = assistant(Reader(true)).answer(q)
        assertTrue(quoted.text, Regex("झकड़ा").containsMatchIn(quoted.text))
        // and as the nearest thing in the book, not as the answer: the model read it and said so
        assertTrue(quoted.text, quoted.text.startsWith(Assistant.NEAR_HI))
        assertTrue(a.text, !a.text.startsWith(Assistant.NEAR_HI))
        // "BCE का मतलब": the asked word is in the passage, though not in the model's words (OPPO, 24 Dec 2026: it was refused)
        val bce = assistant(Reader(false, say = { ps -> ps.flatMap { it.split("।") }.first { "BCE" in it && "ईसा" in it }.trim() + "।" }))
            .answer("BCE का मतलब क्या होता है?")
        assertEquals(bce.text, Assistant.Kind.READ, bce.kind)
        assertTrue(bce.source!!.text, bce.source!!.text.contains("ईसा पूर्व"))
        // a word problem: the model's expression, the calculator's answer (no AnuLM calculator steps here)
        val sum = assistant(Reader(false)).answer("रवि के पास 45 रुपये थे। उसने 18 रुपये की कॉपी खरीदी। कितने रुपये बचे?")
        assertTrue(sum.text, sum.text.trim().endsWith("27"))
        // a sum, the clock and a greeting need no model at all
        assertEquals(Assistant.Kind.CALC, assistant(Reader(false)).answer("250 plus 175").kind)
    }
}
