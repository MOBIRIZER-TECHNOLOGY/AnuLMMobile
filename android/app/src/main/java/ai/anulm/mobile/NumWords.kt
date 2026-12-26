package ai.anulm.mobile

/**
 * Number words in a sum -> digits: "बारह आम थे, पाँच खा लिए, कितने बचे?" -> "12 आम थे, 5 खा लिए, कितने बचे?".
 * The model learnt word problems with digits only, and CalcSteps.isWordProblem counts digits. Twin of anulm/inference/num_words.py
 * (the rules are explained there); tests/num_words.jsonl checks both.
 */
object NumWords {
    private val HI = ("शून्य एक दो तीन चार पाँच छह सात आठ नौ दस ग्यारह बारह तेरह चौदह पंद्रह सोलह सत्रह अठारह उन्नीस बीस इक्कीस बाईस तेईस चौबीस " +
        "पच्चीस छब्बीस सत्ताईस अट्ठाईस उनतीस तीस इकतीस बत्तीस तैंतीस चौंतीस पैंतीस छत्तीस सैंतीस अड़तीस उनतालीस चालीस इकतालीस बयालीस तैंतालीस चवालीस पैंतालीस छियालीस सैंतालीस अड़तालीस उनचास " +
        "पचास इक्यावन बावन तिरपन चौवन पचपन छप्पन सत्तावन अट्ठावन उनसठ साठ इकसठ बासठ तिरसठ चौंसठ पैंसठ छियासठ सड़सठ अड़सठ उनहत्तर सत्तर इकहत्तर बहत्तर तिहत्तर चौहत्तर " +
        "पचहत्तर छिहत्तर सतहत्तर अठहत्तर उन्यासी अस्सी इक्यासी बयासी तिरासी चौरासी पचासी छियासी सत्तासी अट्ठासी नवासी नब्बे इक्यानबे बानबे तिरानबे चौरानबे पंचानबे छियानबे सत्तानबे अट्ठानबे निन्यानबे").split(' ')
    private val EN = "zero one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen".split(' ')
    private val TENS = mapOf("twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50, "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90)
    private val RO = mapOf("ek" to 1, "do" to 2, "teen" to 3, "char" to 4, "chaar" to 4, "panch" to 5, "paanch" to 5, "chhe" to 6, "chhah" to 6, "saat" to 7, "aath" to 8,
        "nau" to 9, "das" to 10, "gyarah" to 11, "barah" to 12, "baarah" to 12, "terah" to 13, "chaudah" to 14, "pandrah" to 15, "solah" to 16, "satrah" to 17,
        "atharah" to 18, "unnis" to 19, "bees" to 20, "pachees" to 25, "pachis" to 25, "tees" to 30, "chalis" to 40, "chaalis" to 40, "pachas" to 50,
        "pachaas" to 50, "sattar" to 70, "assi" to 80, "nabbe" to 90)
    private val SCALE = mapOf("hundred" to 100, "thousand" to 1000, "सौ" to 100, "हज़ार" to 1000, "sau" to 100, "hazar" to 1000, "hazaar" to 1000)

    /** One spelling: no nukta, no nasal sign (the Hindi ear writes "पैतालीस" for पैंतालीस, 22 Dec: a sum with one unknown number
     *  stays in words), छः as छह. Not yet in the Python twin. */
    private fun soft(x: String): String {
        val w = x.lowercase().replace('\u0958', 'क').replace('\u095b', 'ज').replace('\u095c', 'ड').replace('\u095d', 'ढ').replace("\u093c", "")
            .replace("ँ", "").replace("ं", "")
        return if (w == "छः" || w == "छे") "छह" else w
    }

    private val VAL = HI.withIndex().associate { soft(it.value) to it.index } + EN.withIndex().associate { it.value to it.index }
    private val SC = SCALE.mapKeys { soft(it.key) }

    /** [w] is a number word ("चौरासी", "forty"), in any of the spellings [soft] folds. */
    fun isWord(w: String): Boolean = soft(w).let { it in VAL || it in SC || it in TENS }
    private val ASK = Regex("""कितन|ज्ञात|निकाल|\bkitn|\bhow (?:many|much)\b""", RegexOption.IGNORE_CASE)
    private val ROMAN = Regex("""\bkitn""", RegexOption.IGNORE_CASE)
    private val TOK = Regex("""[A-Za-z]+|[\u0900-\u0963\u0970-\u097f]+|[0-9०-९]+""")
    private val NUM = Regex("""[0-9०-९]+(?:\.[0-9]+)?""")
    private val GAP = Regex("""\s+|-""")
    private val NEXT_WORD = Regex("""^\s+[\w\u0900-\u0963]""")
    private val ONE = setOf("one", "एक", "ek")
    /** A unit right after a number: "एक घंटे में", "one kilo", "ek litre". */
    private val UNIT = Regex("""^\s+(?:घंट|किलो|ग्राम|लीटर|मीटर|सेंटीमीटर|दिन|हफ़्त|हफ्त|सप्ताह|महीन|साल|वर्ष|रुपय|रुपए|रुपये|रु\.|पैस|किमी|सेमी|दर्जन|मिनट|सेकंड|hours?\b|kilos?\b|kg\b|kilograms?\b|grams?\b|lit(?:re|er)s?\b|met(?:re|er)s?\b|km\b|kilomet(?:re|er)s?\b|days?\b|weeks?\b|months?\b|years?\b|rupees?\b|dozens?\b|minutes?\b|ghant|kilo\b|litre\b|din\b|rupay)""", RegexOption.IGNORE_CASE)
    private val GIVE = setOf("कर", "बता", "दे", "लिख", "लगा", "करा", "kar", "bata", "de", "likh", "laga")

    /** "दो सौ पचास" -> 250, "twenty five" -> 25; null when the words are not one number. */
    private fun value(ws: List<String>, v: Map<String, Int>): Int? {
        var total = 0; var cur = 0; var last = ' '
        for (w in ws) {
            val k = SC[w]; val t = TENS[w]
            if (w == "and") { if (last != 's') return null }
            else if (k != null) {
                if ((last == 's' && k == 100) || (cur == 0 && last != ' ')) return null
                cur = (if (cur == 0) 1 else cur) * k
                if (k == 1000) { total += cur; cur = 0 }
                last = 's'
            } else if (t != null) {
                if (last == 'u' || last == 't') return null
                cur += t; last = 't'
            } else {
                val n = v[w] ?: return null   // a digit among the words ("साढ़े 3 4 किलो"): no one number
                if (last == 'u' || (last == 't' && n !in 1..9)) return null
                cur += n; last = 'u'
            }
        }
        return if (ws.last() == "and") null else total + cur
    }

    /** q with its number words as digits, if it asks for a number and then holds at least two; else q unchanged. */
    fun toDigits(q: String): String = if (!ASK.containsMatchIn(q)) q else convert(fractions(deva(q)))

    /** Devanagari digits as 0-9 ("१२ टॉफ़ियाँ" -> "12 टॉफ़ियाँ"): the model learnt sums with these digits only. */
    fun deva(q: String): String = if (q.none { it in '०'..'९' }) q else q.map { if (it in '०'..'९') '0' + (it - '०') else it }.joinToString("")

    /** The words for a half and quarters (common Hindi, 26 Dec 2026): डेढ़ 1.5 and ढाई 2.5, times a following सौ/हज़ार (ढाई सौ 250);
     *  साढ़े N = N + ½, सवा N = N + ¼, पौने N = N − ¼, of a following number in words or digits (साढ़े तीन सौ 350, सवा सौ 125, पौने 2 = 1.75);
     *  आधा ½, पाव ¼, पौन ¾ only right before a unit ("आधा लीटर"; "आधा भाग" stays). Romanised too: dedh, dhai, sadhe, sava, paune. */
    fun fractions(q: String): String {
        val toks = TOK.findAll(q).toList()
        if (toks.none { soft(it.value) in FRAC_ALL }) return q
        val v = VAL + RO
        val out = StringBuilder(); var at = 0; var i = 0
        while (i < toks.size) {
            val w = soft(toks[i].value)
            val start = toks[i].range.first
            var n: Double? = null; var end = i
            fun gapOk(k: Int) = k < toks.size && GAP.matches(q.substring(toks[k - 1].range.last + 1, toks[k].range.first))
            when {
                w in WHOLE -> {
                    n = WHOLE.getValue(w)
                    if (gapOk(i + 1)) SC[soft(toks[i + 1].value)]?.let { k -> n = n!! * k; end = i + 1 }
                }
                w in PLUS -> {
                    var j = i + 1; val ws = ArrayList<String>()
                    while (gapOk(j)) { val x = soft(toks[j].value); if (x in v || x in SC || x in TENS || NUM.matches(x)) { ws += x; j++ } else break }
                    if (ws.isNotEmpty()) {
                        val f = PLUS.getValue(w)
                        val k = SC[ws.last()]
                        val head = if (k != null) ws.dropLast(1) else ws
                        val base = if (head.isEmpty()) 1.0 else if (head.size == 1 && NUM.matches(head[0])) head[0].toDouble() else value(head, v)?.toDouble()
                        if (base != null && base >= 1) { n = (base + f) * (k ?: 1); end = j - 1 }
                    }
                }
                w in PART -> if (UNIT.containsMatchIn(q.substring(toks[i].range.last + 1))) n = PART.getValue(w)
            }
            val x = n
            if (x != null) { out.append(q, at, start).append(if (x % 1.0 == 0.0) x.toLong().toString() else x.toString()); at = toks[end].range.last + 1; i = end + 1 }
            else i++
        }
        return out.append(q.substring(at)).toString()
    }
    private val WHOLE = mapOf("डेढ" to 1.5, "ढाई" to 2.5, "ढ़ाई" to 2.5, "dedh" to 1.5, "dhai" to 2.5, "dhaai" to 2.5).mapKeys { soft(it.key) }
    private val PLUS = mapOf("साढे" to 0.5, "सवा" to 0.25, "पौने" to -0.25, "sadhe" to 0.5, "saadhe" to 0.5, "sava" to 0.25, "sawa" to 0.25, "paune" to -0.25).mapKeys { soft(it.key) }
    private val PART = mapOf("आधा" to 0.5, "आधी" to 0.5, "आधे" to 0.5, "पाव" to 0.25, "पौन" to 0.75, "aadha" to 0.5, "aadhi" to 0.5, "adha" to 0.5, "paav" to 0.25, "paun" to 0.75).mapKeys { soft(it.key) }
    private val FRAC_ALL = WHOLE.keys + PLUS.keys + PART.keys

    private val COMMAND = Regex("""घटा|जोड़|जोड़|गुणा|भाग|\b(?:ghata|jod|guna|bhag|add|subtract|multiply|divide)""", RegexOption.IGNORE_CASE)

    /** A sum said as a command, with no "how many": "पचास में से सत्रह घटाओ" -> "50 में से 17 घटाओ". Not in num_words.py. */
    fun sumCommand(q: String): String = if (!COMMAND.containsMatchIn(q)) q else convert(q)

    private fun convert(q: String): String {
        if (NUM.findAll(q).count() >= 2) return q
        val v = if (ROMAN.containsMatchIn(q)) VAL + RO else VAL
        val toks = TOK.findAll(q).toList()
        val out = StringBuilder(); var at = 0; var i = 0
        while (i < toks.size) {
            var j = i
            while (j < toks.size) {
                val w = soft(toks[j].value)
                if (!(w in v || w in SC || w in TENS || (w == "and" && j > i))) break
                if (j > i && !GAP.matches(q.substring(toks[j - 1].range.last + 1, toks[j].range.first))) break
                if (w in ONE && j > i && soft(toks[j - 1].value).let { it !in TENS && it !in SC && it != "and" }) break   // "पंद्रह एक जगह"
                j++
            }
            while (j > i && toks[j - 1].value.lowercase() == "and") j--
            if (j == i) { i++; continue }
            val ws = toks.subList(i, j).map { soft(it.value) }
            val a = toks[i].range.first; val b = toks[j - 1].range.last + 1
            val n = value(ws, v)
            val verb = ws[0] in setOf("दो", "do") && (!NEXT_WORD.containsMatchIn(q.substring(b)) || (i > 0 && soft(toks[i - 1].value) in GIVE))
            // a lone "एक" is "a" ("एक गाड़ी"), but one of a unit before a rate is the number ("एक घंटे में चालीस किलोमीटर": heard so, it
            // was worked out as 40 - 5, 22 Dec 2026)
            val unit = UNIT.containsMatchIn(q.substring(b))
            val keep = n == null || ('-' in q.substring(a, b) && ws.none { it in TENS }) || (ws.size == 1 && ((ws[0] in ONE && !unit) || verb))
            if (!keep) { out.append(q, at, a).append(n); at = b }
            i = j
        }
        val new = out.append(q.substring(at)).toString()
        return if (NUM.findAll(new).count() >= 2) new else q
    }
}
