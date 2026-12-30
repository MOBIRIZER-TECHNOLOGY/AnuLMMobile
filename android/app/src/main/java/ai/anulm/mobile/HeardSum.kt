package ai.anulm.mobile

/**
 * A sum as the ear wrote it, with two slips repaired that make no sense in a sum (OPPO, 20 Dec): "बारह हम थे" for
 * "बारह आम थे", and "I eight five" for "I ate five". With them the model gave up, or a bank-PIN card came.
 *
 * And the ears write no punctuation, while the model learnt sums with it: 14 sums that are all right as written got 4
 * right without it. So a sum with none gets a comma where a clause ends and a question mark at its end.
 * Only the text the sum is worked from changes; the chat shows what was heard.
 */
object HeardSum {
    private val COUNT = Regex("""कितन|\bkitn|\bhow (?:many|much)\b""", RegexOption.IGNORE_CASE)
    private val EIGHT = Regex("""\b(i|he|she|we|they) eight(?=\s+(?:\d|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|some|of)\b)""", RegexOption.IGNORE_CASE)
    private val HUM = Regex("""(\d)\s+हम(?=\s+(?:थे|हैं|है|खा|और|दिए|मिले|लाए|ख़रीदे|खरीदे)(?![\p{L}\p{M}]))""")

    private val STOPS = Regex("""[,;।]|[.!?]\s""")
    /** A clause ends after its verb ("… आम थे | मैंने …"); "के लिए" is no verb. */
    private val HI_END = Regex("""(?<![\p{L}\p{M}])(?:थे|थीं|थी|था|हैं|है|(?<!के )लिए|लिया|लीं|ली|दिए|दिया|दीं|दी|गए|गया|गईं|गई)(?=\s+[\p{L}\p{N}])""")
    private val RO_END = Regex("""\b(?:the|thi|tha|hain|hai|(?<!ke )liye|liya|li|diye|diya|di|gaye|gaya|gayi)(?=\s+\w)""", RegexOption.IGNORE_CASE)
    private val EN_START = Regex("""(?<=\w)\s+(?=how (?:many|much)\b|(?:i|he|she|we|they)\s+(?:ate|gave|lost|sold|spent|bought|got|took|used|found|broke)\b)""", RegexOption.IGNORE_CASE)

    /** Number words the Hindi ear writes wrong in a sum, from our own spoken sums on the OPPO (30 Dec 2026): "साठ रुपए" heard
     *  "साथ रुपए", सत्तर "सतर", अड़तीस "अतीस", नब्बे "न्बे". Only "साथ" is a word, so it is changed only before a unit. */
    private val EAR = listOf(
        Regex("""(?<![\p{L}\p{M}])साथ(?=\s+(?:रुपये|रुपए|रुपया|रूपये|रूपए|रु|रू|पैसे|किलो|ग्राम|मीटर|लीटर|मिनट|घंटे)(?![\p{L}\p{M}]))""") to "साठ",
        Regex("""(?<![\p{L}\p{M}])सतर(?![\p{L}\p{M}])""") to "सत्तर",
        Regex("""(?<![\p{L}\p{M}])अतीस(?![\p{L}\p{M}])""") to "अड़तीस",
        Regex("""(?<![\p{L}\p{M}])न्बे(?![\p{L}\p{M}])""") to "नब्बे",
    )
    private fun ear(q: String) = EAR.fold(q) { t, (re, w) -> re.replace(t, w) }

    fun digits(q: String): String {
        if (!COUNT.containsMatchIn(q)) return NumWords.toDigits(q)
        val sum = HUM.replace(NumWords.toDigits(EIGHT.replace(ear(q), "$1 ate")), "$1 आम")
        return if (STOPS.containsMatchIn(sum.trim())) sum else punctuate(sum.trim().trimEnd('?', '.', '।'))
    }

    private fun punctuate(q: String): String = when {
        q.any { it in 'ऀ'..'ॿ' } -> HI_END.replace(q) { it.value + "," }
        Roman.isHinglish(q) -> RO_END.replace(q) { it.value + "," }
        else -> EN_START.replace(q, ", ")
    } + "?"
}
