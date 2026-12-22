package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TranslateTest {
    private val entries = Translate.entries(File("src/main/assets/words_en_v1.json").readText(), File("src/main/assets/speak_en_v1.json").readText(),
        File("src/main/assets/glossary_en_hi_v1.tsv").readText())

    @Test fun asksAreRead() {
        assertEquals(Translate.Ask("apple", true), Translate.ask("apple को हिंदी में क्या कहते हैं?"))
        assertEquals(Translate.Ask("सेब", false), Translate.ask("सेब को अंग्रेज़ी में क्या कहते हैं?"))
        assertEquals(Translate.Ask("माँ", false), Translate.ask("माँ को English में क्या कहते हैं?"))
        assertEquals(Translate.Ask("मुझे भूख लगी है", false), Translate.ask("मुझे भूख लगी है को English में कैसे बोलें?"))
        assertEquals(Translate.Ask("brave", true), Translate.ask("brave का मतलब क्या है?"))
        assertEquals(Translate.Ask("water", true), Translate.ask("water का हिंदी क्या है"))
        assertEquals(Translate.Ask("I am going to school", true), Translate.ask("What is the Hindi of 'I am going to school'?"))
        assertEquals(Translate.Ask("कल", false), Translate.ask("What does कल mean in English?"))
        assertEquals(Translate.Ask("my mother cooks food", true), Translate.ask("translate 'my mother cooks food' in Hindi"))
        assertEquals(Translate.Ask("thank you", true), Translate.ask("How do I say thank you in Hindi?"))
        assertEquals(Translate.Ask("elephant", true), Translate.ask("what does elephant mean"))
        for (q in listOf("निडर का मतलब क्या है?", "प्रकाश संश्लेषण क्या है?", "What is a noun?", "'happy' का उल्टा क्या है?",
                "भारत की राजधानी क्या है?", "What is photosynthesis?", "संज्ञा किसे कहते हैं?"))
            assertNull(q, Translate.ask(q))
    }

    @Test fun ourListsAnswer() {
        fun said(q: String) = Translate.ask(q)!!.let { a -> Translate.lookUp(a, entries)?.let { Translate.reply(a, it, true) } }
        assertTrue(said("माँ को English में क्या कहते हैं?")!!.contains("“mother”"))
        assertTrue(said("water का हिंदी क्या है")!!.contains("“पानी”"))
        assertTrue(said("कल को English में क्या कहते हैं")!!.let { it.contains("tomorrow") })   // the first कल of the list
        assertTrue(said("नमस्ते, आप कैसे हैं को English में कैसे बोलें")!!.contains("Hello, how are you?"))
        assertTrue(said("apple को हिंदी में क्या कहते हैं?")!!.contains("“सेब”"))
        assertTrue(said("सुंदर को English में क्या कहते हैं")!!.contains("“beautiful”"))
        assertTrue(said("What is the Hindi word for moon?")!!.contains("चाँद / चंद्रमा"))
        assertTrue(said("क्या मैं पानी पी सकता हूँ को English में कैसे कहें?")!!.contains("Can I drink water? / May I drink water?"))
        assertTrue(said("what is color in Hindi")!!.contains("रंग"))
        assertNull(said("photosynthesis को हिंदी में क्या कहते हैं?"))   // not in the lists: no guess in book only
        // the books' words, in the form the book has them
        assertTrue(said("animals को हिंदी में क्या कहते हैं?")!!.contains("जानवर"))
        assertTrue(said("magnet का हिंदी क्या है")!!.contains("चुंबक"))
        assertTrue(said("what is crops in Hindi")!!.contains("फ़सल"))
        assertTrue(said("dropped को हिंदी में क्या कहते हैं")!!.contains("गिराना"))
        assertEquals(listOf("grow", "growe"), Translate.bareForms("growing"))
        assertTrue("stop" in Translate.bareForms("stopping"))
        assertTrue(Translate.bareForms("glass").isEmpty())
        assertTrue(Translate.has("पुराने आम के पेड़ (mango tree) में", Translate.Ask("mango tree", true)))
        assertTrue(!Translate.has("a, an और the को articles कहते हैं: an apple", Translate.Ask("सेब", false)))
        assertTrue(!Translate.has("Use 'an' before a vowel sound (an apple, an egg).", Translate.Ask("apple", true)))
        assertTrue(!Translate.has("girl, city or river.", Translate.Ask("river", true)))
        assertTrue(Translate.has("पुराने आम के पेड़ (mango tree) में", Translate.Ask("आम के पेड़", false)))
    }
}
