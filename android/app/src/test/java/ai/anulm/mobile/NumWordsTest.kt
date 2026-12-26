package ai.anulm.mobile

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The same cases as the Python twin (tests/num_words.jsonl in the AnuLM repo). */
class NumWordsTest {
    @Test fun cases() {
        val f = File("src/test/resources/num_words.jsonl")
        val rows = f.readLines().filter { it.isNotBlank() }.map { JSONObject(it) }
        assertTrue(rows.size >= 18)
        for (r in rows) assertEquals(r.getString("a"), NumWords.toDigits(r.getString("q")))
    }

    @Test fun reportedQuestionGoesToTheCalculator() {
        val q = "मेरे पास बारह आम थे, मैंने पाँच खा लिए, कितने बचे?"
        assertTrue(!CalcSteps.isWordProblem(q) && CalcSteps.isWordProblem(NumWords.toDigits(q)))
    }

    @Test fun sumCommands() {
        assertEquals("50 में से 17 घटाओ", NumWords.sumCommand("पचास में से सत्रह घटाओ"))
        assertEquals("50 - 17", Agent.wordsToOps(NumWords.sumCommand(Spoken.spoken("पचास में से सत्रह घटाओ"))))
        assertEquals("मुझे दो किताबें दो", NumWords.sumCommand("मुझे दो किताबें दो"))   // no sum verb: unchanged
    }

    /** Halves and quarters in words, Devanagari digits (common Hindi and our own e2e part hinum; 26 Dec 2026). */
    @Test fun halvesAndQuarters() {
        assertEquals("1.5 किलो चीनी 40 रुपये किलो के भाव से कितने की आएगी?", NumWords.toDigits("डेढ़ किलो चीनी 40 रुपये किलो के भाव से कितने की आएगी?"))
        assertEquals("250 ग्राम मक्खन और 350 ग्राम पनीर मिलकर कितने ग्राम हुए?", NumWords.toDigits("ढाई सौ ग्राम मक्खन और साढ़े तीन सौ ग्राम पनीर मिलकर कितने ग्राम हुए?"))
        assertEquals("2.25 किलो आम में से 0.75 किलो खा लिए। कितने किलो आम बचे?", NumWords.toDigits("सवा दो किलो आम में से पौन किलो खा लिए। कितने किलो आम बचे?"))
        assertEquals("1 घंटे में 125 पन्ने छपते हैं। 4 घंटे में कितने पन्ने छपेंगे?", NumWords.toDigits("एक घंटे में सवा सौ पन्ने छपते हैं। चार घंटे में कितने पन्ने छपेंगे?"))
        assertEquals("12 केले 4 बच्चों में बराबर बाँटे। हर बच्चे को कितने केले मिले?", NumWords.toDigits("१२ केले ४ बच्चों में बराबर बाँटे। हर बच्चे को कितने केले मिले?"))
        assertEquals("एक रस्सी 1.5 मीटर लंबी है। ऐसी 6 रस्सियों की कुल लंबाई ज्ञात कीजिए।", NumWords.toDigits("एक रस्सी डेढ़ मीटर लंबी है। ऐसी छह रस्सियों की कुल लंबाई ज्ञात कीजिए।"))
        assertEquals("1.75 घंटे और 3 घंटे में कितना अंतर है?", NumWords.toDigits("पौने दो घंटे और तीन घंटे में कितना अंतर है?"))
        assertEquals("1 kilo sev 100 rupaye ka hai. 2.5 kilo kitne ka aayega?", NumWords.toDigits("ek kilo sev sau rupaye ka hai. dhai kilo kitne ka aayega?"))
        // a half of something that is no unit stays in words; no question: unchanged
        assertEquals("100 का आधा भाग कितना है?", NumWords.toDigits("100 का आधा भाग कितना है?"))
        assertEquals("डेढ़ घंटे की फ़िल्म थी", NumWords.toDigits("डेढ़ घंटे की फ़िल्म थी"))
        assertTrue(CalcSteps.isWordProblem(NumWords.toDigits("डेढ़ किलो चीनी 40 रुपये किलो के भाव से कितने की आएगी?")))
    }
}
