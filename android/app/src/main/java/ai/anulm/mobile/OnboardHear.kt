package ai.anulm.mobile

/**
 * Spoken onboarding answers to choices (VoiceOnboarding). The Hindi ear writes everything in Devanagari, English
 * words too ("इंग्लिश", "सीबीएसई", "गर्ल"), so each choice knows its Devanagari spellings as well as its English
 * ones. Matching is loose (Answers.soft: no nukta, ँ as ं, long vowels as short). null: not understood, ask again or
 * tap; "" where it stands for "rather not say" / "none".
 */
object OnboardHear {
    private fun words(t: String) = Answers.soft(t).replace(Regex("[^\\p{L}\\p{M}\\p{N} ]"), " ").split(' ').filter { it.isNotBlank() }
    private fun has(t: String, vararg keys: String): Boolean {
        val w = words(t); val joined = " " + w.joinToString(" ") + " "
        return keys.any { k -> val s = Answers.soft(k); if (' ' in s) " $s " in joined else s in w }
    }

    fun lang(t: String): String? = when {
        has(t, "हिंदी", "हिन्दी", "hindi") -> "hi"
        has(t, "इंग्लिश", "इंगलिश", "अंग्रेजी", "अंग्रेज़ी", "english", "angrezi") -> "en"
        else -> null
    }

    fun yes(t: String): Boolean? = when {
        has(t, "नहीं", "नही", "ना", "नो", "no", "nahi", "गलत", "wrong") -> false
        has(t, "हाँ", "हां", "हा", "जी", "सही", "बिल्कुल", "ठीक", "yes", "यस", "हम्म", "ओके", "okay", "ok", "right", "correct") -> true
        else -> null
    }

    /** m, f, or "" (rather not say). */
    fun gender(t: String): String? = when {
        has(t, "नहीं बताना", "नहीं बताऊंगा", "नहीं बताऊंगी", "मत पूछो", "skip", "रहने दो", "not say") -> ""
        has(t, "लड़की", "लडकी", "girl", "गर्ल", "बेटी") -> "f"
        has(t, "लड़का", "लडका", "boy", "बॉय", "बेटा") -> "m"
        else -> null
    }

    private val ORDINAL = mapOf(
        "पहली" to 1, "पहले" to 1, "पहला" to 1, "दूसरी" to 2, "दूसरा" to 2, "तीसरी" to 3, "तीसरा" to 3, "चौथी" to 4, "चौथा" to 4,
        "पांचवीं" to 5, "पांचवी" to 5, "पाँचवीं" to 5, "छठी" to 6, "छठवीं" to 6, "छठवी" to 6, "छठा" to 6, "सातवीं" to 7, "सातवी" to 7,
        "आठवीं" to 8, "आठवी" to 8, "नौवीं" to 9, "नवीं" to 9, "नौवी" to 9, "दसवीं" to 10, "दसवी" to 10, "ग्यारहवीं" to 11,
        "बारहवीं" to 12, "एक" to 1, "दो" to 2, "तीन" to 3, "चार" to 4, "पांच" to 5, "पाँच" to 5, "छह" to 6, "छः" to 6, "छे" to 6,
        "सात" to 7, "आठ" to 8, "नौ" to 9, "दस" to 10, "ग्यारह" to 11, "बारह" to 12,
        "first" to 1, "one" to 1, "second" to 2, "two" to 2, "third" to 3, "three" to 3, "fourth" to 4, "four" to 4,
        "fifth" to 5, "five" to 5, "sixth" to 6, "six" to 6, "seventh" to 7, "seven" to 7, "eighth" to 8, "eight" to 8,
        "ninth" to 9, "nine" to 9, "tenth" to 10, "ten" to 10, "eleventh" to 11, "eleven" to 11, "twelfth" to 12, "twelve" to 12,
        "फर्स्ट" to 1, "वन" to 1, "सेकंड" to 2, "टू" to 2, "थर्ड" to 3, "थ्री" to 3, "फोर्थ" to 4, "फोर" to 4, "फिफ्थ" to 5, "फाइव" to 5,
        "सिक्स्थ" to 6, "सिक्स" to 6, "सेवंथ" to 7, "सेवेंथ" to 7, "सेवन" to 7, "एटथ" to 8, "एट्थ" to 8, "एट" to 8, "नाइंथ" to 9,
        "नाइन" to 9, "टेंथ" to 10, "टेन" to 10, "इलेवंथ" to 11, "इलेवन" to 11, "ट्वेल्थ" to 12, "ट्वेल्व" to 12,
    ).mapKeys { LevelCheck.bare(it.key) }
    /** "चौथी", "सातवीं": long enough to be known with one letter heard wrong ("चाथी", "साथवी"; 20 Dec 2026). */
    private val LONG = ORDINAL.filterKeys { it.length >= 4 && it.last() == 'ि' }

    /** The class, 1 to 12. */
    fun classNo(t: String): Int? {
        val w = words(t)
        w.firstNotNullOfOrNull { x -> x.filter { it.isDigit() }.takeIf { it.isNotEmpty() && it.length <= 2 }?.toInt() }
            ?.let { return it.takeIf { n -> n in 1..12 } }
        val b = w.map(LevelCheck::bare)
        return b.firstNotNullOfOrNull { ORDINAL[it] }
            ?: b.filter { it.length >= 4 }.firstNotNullOfOrNull { x -> LONG.filterKeys { it[0] == x[0] && Learn.edits(it, x) <= 1 }.values.distinct().singleOrNull() }
    }

    /** cbse, bihar, or "" (another board: the app then follows NCERT, as CBSE does). */
    fun board(t: String): String? = when {
        has(t, "बिहार", "bihar", "bseb") -> Profile.BOARD_BIHAR
        has(t, "सीबीएसई", "cbse", "सी बी एस ई", "एनसीईआरटी", "ncert", "सेंट्रल") -> Profile.BOARD_CBSE
        has(t, "दूसरा", "दूसरी", "कोई और", "other", "अदर", "स्टेट", "आईसीएसई", "icse", "यूपी", "up") -> ""
        else -> null
    }

    /** A SubjectStyle key, or "" for "none, all are easy". */
    fun subject(t: String): String? = when {
        has(t, "कोई नहीं", "कुछ नहीं", "सब आसान", "none", "nothing", "नन") -> ""
        has(t, "गणित", "मैथ्स", "मैथ", "maths", "math", "मैथमेटिक्स") -> "maths"
        has(t, "सामाजिक", "सोशल", "social", "इतिहास", "भूगोल", "history", "geography", "एसएसटी", "sst") -> "social"
        has(t, "विज्ञान", "साइंस", "science") -> "science"
        has(t, "अंग्रेज़ी", "अंग्रेजी", "इंग्लिश", "english") -> "english"
        has(t, "हिंदी", "हिन्दी", "hindi") -> "hindi"
        // one letter off: the ear wrote "गलित" for "गणित" (OPPO, 20 Dec)
        else -> NEAR.firstOrNull { (w, _) -> HeardCheck.words(t).any { near(it, w) } }?.second
    }

    private val NEAR = listOf("गणित" to "maths", "मैथ्स" to "maths", "विज्ञान" to "science", "साइंस" to "science",
        "अंग्रेजी" to "english", "इंग्लिश" to "english")

    /** Same length, one letter different (words of four letters or more). */
    private fun near(a: String, b: String) = a.length >= 4 && a.length == b.length && a.indices.count { a[it] != b[it] } <= 1

    /** An answer here is a few words; more is people talking in the room (OPPO, 20 Dec). */
    fun roomTalk(t: String): Boolean = HeardCheck.words(t).size > 8

    private val NAME_FILLER = setOf("मेरा", "मेरी", "नाम", "है", "हैं", "हूं", "हूँ", "मैं", "my", "name", "is", "i", "am", "im", "its",
        "it", "जी", "तो", "बस", "का", "the", "called", "मुझे", "कहते", "बुलाते", "लोग", "सब").map { Answers.soft(it) }.toSet()

    /** The child's name from "मेरा नाम आरव है" / "my name is Aarav" / "आरव": up to three words, null if none. */
    fun name(t: String): String? {
        val raw = t.replace(Regex("[^\\p{L}\\p{M} ]"), " ").split(' ').filter { it.isNotBlank() }
        val kept = raw.filter { Answers.soft(it) !in NAME_FILLER }
        if (kept.isEmpty() || kept.size > 3) return null
        return kept.joinToString(" ") { w -> if (w.first() in 'a'..'z') w.replaceFirstChar { it.uppercase() } else w }
    }
}
