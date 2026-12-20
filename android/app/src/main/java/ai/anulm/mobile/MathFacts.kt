package ai.anulm.mobile

/**
 * Class-book maths asked in one line and worked out in code, because the model only guesses at it (OPPO, 20 Dec:
 * "18 और 24 का HCF" got 18 + 24, a rectangle's perimeter got 8 - 5): HCF and LCM, the perimeter and area of a
 * rectangle or square whose sides are given, and whether a number is prime. Anything less plain (a side to be found,
 * a cost per metre, mixed units) returns null and goes the usual way. Number words count as numbers, and the spellings
 * the Hindi ear writes are known ("आयक", "चौराई", "परमाप").
 */
object MathFacts {
    private fun rx(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private val NUM = Regex("""\d+(?:\.\d+)?""")
    private val HCF = rx("""\bhcf\b|\bgcd\b|highest common factor|greatest common (?:factor|divisor)|एच\s?सी\s?एफ|महत्तम समापवर्तक""")
    private val LCM = rx("""\blcm\b|(?:lowest|least) common multiple|एल\s?सी\s?एम|लघुत्तम समापवर्त्य""")
    private val UNKNOWN = rx("""other number|a number|दूसरी संख्या|एक संख्या|dusri sankhya""")
    private val RECT = rx("""आय[तक](?![\p{L}\p{M}])|\brectang|\ba+yat""")
    private val SQUARE = rx("""वर्ग|\bsquare\b|\bvarg""")
    private val PERIMETER = rx("""परि?माप|\bperimeter\b|\bparimap""")
    private val AREA = rx("""क्षेत्रफल|\barea\b|\bkshetrafal""")
    private val LONG = rx("""(?:लंबाई|लम्बाई|\blength|\blambai)\D{0,14}?(\d+(?:\.\d+)?)|(\d+(?:\.\d+)?)\s*[a-z]*\s+long\b""")
    private val WIDE = rx("""(?:चौ[डर]़?ाई|\bbreadth|\bwidth|\bchaudai)\D{0,14}?(\d+(?:\.\d+)?)|(\d+(?:\.\d+)?)\s*[a-z]*\s+(?:wide|broad)\b""")
    private val SIDE = rx("""(?:भुजा|\bsides?\b|\bbhuja)\D{0,14}?(\d+(?:\.\d+)?)""")
    private val UNIT = rx("""\d\s*(सेमी|सेंटीमीटर|किमी|मिमी|मीटर|मी|cm|km|mm|metres?|meters?|m)(?![\p{L}\p{M}])""")
    private val PRIME = rx("""\bis\s+(\d+)\s+(?:an?\s+)?prime|(\d+)\s+(?:एक\s+)?(?:अभाज्य|प्राइम)(?:\s+संख्या)?\s+है|\bkya\s+(\d+)\s+(?:ek\s+)?prime""")

    fun solve(raw: String, hi: Boolean): String? {
        val q = NumWords.toDigits(raw).map { if (it in '०'..'९') '0' + (it - '०') else it }.joinToString("")
        return common(q) ?: shape(q, hi) ?: prime(q, hi)
    }

    private fun common(q: String): String? {
        val hcf = HCF.containsMatchIn(q)
        if (hcf == LCM.containsMatchIn(q) || UNKNOWN.containsMatchIn(q)) return null
        val ns = NUM.findAll(q).map { it.value.toLongOrNull() ?: 0L }.toList()   // 0 (a decimal) is turned away below
        if (ns.size !in 2..4 || ns.any { it !in 2..100_000 }) return null
        val v = if (hcf) ns.reduce(::gcd) else ns.reduce { a, b -> a / gcd(a, b) * b }
        return ns.joinToString("\n") { "$it = ${factors(it).joinToString(" × ")}" } +
            "\n${if (hcf) "HCF" else "LCM"}(${ns.joinToString(", ")}) = $v"
    }

    private fun shape(q: String, hi: Boolean): String? {
        val p = PERIMETER.containsMatchIn(q)
        if (p == AREA.containsMatchIn(q)) return null
        val count = NUM.findAll(q).count()
        val units = UNIT.findAll(q).map { it.groupValues[1] }.toSet()
        if (units.size > 1) return null
        val u = units.firstOrNull()?.let { if (p) " $it" else if (hi) " वर्ग $it" else " square $it" }.orEmpty()
        fun side(r: Regex) = r.find(q)?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.toBigDecimal()
        if (RECT.containsMatchIn(q) && count == 2) {
            val l = side(LONG) ?: return null
            val b = side(WIDE) ?: return null
            return if (p) (if (hi) "परिमाप = 2 × (लंबाई + चौड़ाई)" else "Perimeter = 2 × (length + breadth)") + "\n2 × ($l + $b) = ${plain((l + b) * 2.toBigDecimal())}$u"
                else (if (hi) "क्षेत्रफल = लंबाई × चौड़ाई" else "Area = length × breadth") + "\n$l × $b = ${plain(l * b)}$u"
        }
        if (!RECT.containsMatchIn(q) && SQUARE.containsMatchIn(q) && count == 1) {
            val s = side(SIDE) ?: return null
            return if (p) (if (hi) "वर्ग का परिमाप = 4 × भुजा" else "Perimeter of a square = 4 × side") + "\n4 × $s = ${plain(s * 4.toBigDecimal())}$u"
                else (if (hi) "वर्ग का क्षेत्रफल = भुजा × भुजा" else "Area of a square = side × side") + "\n$s × $s = ${plain(s * s)}$u"
        }
        return null
    }

    private fun prime(q: String, hi: Boolean): String? {
        val n = PRIME.find(q)?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.toLongOrNull() ?: return null
        if (NUM.findAll(q).count() != 1 || n > 1_000_000) return null
        if (n < 2) return if (hi) "नहीं, $n अभाज्य संख्या नहीं है। सबसे छोटी अभाज्य संख्या 2 है।" else "No, $n is not a prime number. The smallest prime number is 2."
        val f = factors(n)
        if (f.size == 1) return if (hi) "हाँ, $n अभाज्य संख्या है। यह सिर्फ़ 1 और $n से पूरा बँटता है।" else "Yes, $n is a prime number. Only 1 and $n divide it exactly."
        return if (hi) "नहीं, $n अभाज्य संख्या नहीं है। $n = ${f[0]} × ${n / f[0]}, यानी यह ${f[0]} से भी पूरा बँटता है।"
            else "No, $n is not a prime number. $n = ${f[0]} × ${n / f[0]}, so ${f[0]} divides it too."
    }

    private fun plain(v: java.math.BigDecimal) = v.stripTrailingZeros().toPlainString()
    private tailrec fun gcd(a: Long, b: Long): Long = if (b == 0L) a else gcd(b, a % b)
    private fun factors(n: Long): List<Long> {
        val out = ArrayList<Long>(); var m = n; var d = 2L
        while (d * d <= m) { while (m % d == 0L) { out.add(d); m /= d }; d++ }
        if (m > 1) out.add(m)
        return out
    }
}

/** "मुझे परीक्षा से डर लगता है": exam worry gets a kind, practical reply written by us; the model rambled (OPPO, 20 Dec).
 *  KidSafety comes first in the chat, so anything serious never reaches this. */
object ExamWorry {
    private val EXAM = Regex("""परीक्षा|इम्तिहान|पेपर|एग्ज़?ाम|\bexams?\b|\btests?\b|\bpariksha\b|\bpaper\b""", RegexOption.IGNORE_CASE)
    private val WORRY = Regex("""डर|घबरा|टेंशन|चिंता|\bscared\b|\bafraid\b|\bnervous\b|\bworried\b|\bstress|\btension\b|\bdar\b|\bghabra""", RegexOption.IGNORE_CASE)

    fun reply(q: String, hi: Boolean): String? = if (!EXAM.containsMatchIn(q) || !WORRY.containsMatchIn(q)) null
        else if (hi) "परीक्षा से पहले थोड़ी घबराहट सबको होती है, यह ठीक है। तीन काम करके देखो:\n1. आज सिर्फ़ एक छोटा पाठ दोहराओ, पूरी किताब नहीं।\n" +
            "2. उसी पाठ के पाँच सवाल बिना देखे हल करो। जो न आए, वही दोबारा पढ़ो।\n3. रात को पूरी नींद लो, और घबराहट हो तो पाँच लंबी साँसें लो।\n" +
            "मन की बात मम्मी-पापा या टीचर को भी बताओ। चाहो तो अभी मेरे साथ एक पाठ दोहरा लो।"
        else "Feeling a little nervous before an exam is normal. Try three things:\n1. Today, revise just one small lesson, not the whole book.\n" +
            "2. Solve five questions from it without looking. Read again only what you missed.\n3. Sleep well, and take five slow breaths when you feel nervous.\n" +
            "Tell your parents or your teacher how you feel too. If you like, revise one lesson with me now."
}
