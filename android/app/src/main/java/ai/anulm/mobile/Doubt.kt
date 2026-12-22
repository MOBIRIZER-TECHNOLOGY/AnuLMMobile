package ai.anulm.mobile

import kotlin.math.abs

/**
 * Clearing a doubt in a sum (Doc "अनु doubt कैसे साफ़ करे", Pawan 22 Dec 2026): the app's code, not the model, decides
 * the step, checks the child's answer, names a common mistake, and makes a new sum like it. Two numbers (whole numbers
 * or fractions) and one of + − × ÷, worked out exactly. Pure, so DoubtTest runs it on the PC.
 *
 * The flow (ChatViewModel): "कहाँ अटके?" (start / got this far / my answer) → one help at that step; a first miss gets
 * another try and "hint चाहिए?", a second a hint by itself, a third a similar sum solved, then the child finishes their
 * own → one new sum with other numbers, without help. Only that one right counts as cleared.
 */
object Doubt {
    /** An exact fraction in lowest terms, the denominator above zero. */
    data class Frac(val n: Long, val d: Long) {
        operator fun plus(o: Frac) = of(n * o.d + o.n * d, d * o.d)
        operator fun minus(o: Frac) = of(n * o.d - o.n * d, d * o.d)
        operator fun times(o: Frac) = of(n * o.n, d * o.d)
        operator fun div(o: Frac) = of(n * o.d, d * o.n)
        val whole get() = d == 1L
        override fun toString() = if (whole) "$n" else "$n/$d"
    }

    fun of(n: Long, d: Long = 1): Frac {
        require(d != 0L)
        val g = gcd(abs(n), abs(d)).coerceAtLeast(1)
        val s = if (d < 0) -1 else 1
        return Frac(s * n / g, s * d / g)
    }

    private tailrec fun gcd(a: Long, b: Long): Long = if (b == 0L) a else gcd(b, a % b)
    private fun lcm(a: Long, b: Long) = a / gcd(a, b) * b

    /** A sum: [a] [op] [b], op one of + − × ÷ ('-' for minus). The operands keep how they were written (3/6 stays 3/6). */
    data class Sum(val an: Long, val ad: Long, val op: Char, val bn: Long, val bd: Long) {
        val a get() = of(an, ad)
        val b get() = of(bn, bd)
        val fractions get() = ad != 1L || bd != 1L
        val value: Frac get() = when (op) { '+' -> a + b; '-' -> a - b; '×' -> a * b; else -> a / b }
        private fun part(n: Long, d: Long) = if (d == 1L) "$n" else "$n/$d"
        val shown get() = "${part(an, ad)} ${if (op == '-') '−' else op} ${part(bn, bd)}"
    }

    private val NUM = """(\d+)(?:/(\d+))?"""
    private val SUM = Regex("""^\s*$NUM\s*([+\-×÷])\s*$NUM\s*$""")

    /** The sum in a calculator expression ("1/2 + 1/3", "84 ÷ 7", "23 x 4", "84 / 7"), or null (three numbers, a per cent, …). */
    fun parse(expr: String): Sum? {
        var e = Agent.normDigits(expr).replace('−', '-').replace('*', '×').replace(Regex("""(?<=\d)\s*[xX]\s*(?=\d)"""), " × ").replace(':', '÷')
        // "84 / 7" with spaces is a division; "84/7" alone is a fraction, not a sum
        e = e.replace(Regex("""(?<=\d)\s+/\s+(?=\d)"""), " ÷ ")
        val m = SUM.find(e) ?: return null
        val g = m.groupValues
        val ad = g[2].ifEmpty { "1" }.toLong(); val bd = g[5].ifEmpty { "1" }.toLong()
        if (ad == 0L || bd == 0L) return null
        val s = Sum(g[1].toLong(), ad, g[3][0], g[4].toLong(), bd)
        if (s.op == '÷' && s.bn == 0L) return null
        if (maxOf(s.an, s.bn, s.ad, s.bd) > 99_999) return null      // a child's sum, not a big number
        return s
    }

    /** What the child typed, as a number: "5/6", "0.5", "५/६", "1 1/2", or the work so far ("3/6 + 2/6"). Null for words. */
    fun read(reply: String): Frac? {
        val t = Agent.normDigits(reply).trim().trimEnd('।', '.', '?', '!').replace('−', '-').replace(Regex("""^.*=\s*"""), "")
        if (t.isEmpty() || t.any { it.isLetter() }) return null
        Regex("""^(-?\d+)\s+(\d+)/(\d+)$""").find(t)?.let { m ->                 // a mixed number: 1 1/2
            val (w, n, d) = m.destructured
            if (d.toLong() == 0L) return null
            return of(w.toLong(), 1) + of(n.toLong(), d.toLong()).let { if (w.startsWith("-")) of(-it.n, it.d) else it }
        }
        parse(t)?.let { return it.value }
        Regex("""^(-?\d+)/(\d+)$""").find(t.replace(" ", ""))?.let { m -> val d = m.groupValues[2].toLong(); return if (d == 0L) null else of(m.groupValues[1].toLong(), d) }
        Regex("""^-?\d+(\.\d+)?$""").find(t.replace(" ", ""))?.let { m ->
            val s = m.value; val dot = s.indexOf('.')
            if (dot < 0) return of(s.toLong())
            val places = s.length - dot - 1
            if (places > 6) return null
            var den = 1L; repeat(places) { den *= 10 }
            return of(s.replace(".", "").toLong(), den)
        }
        return null
    }

    /** True when [reply] is work in progress (an operation still in it), not a final answer. */
    fun isWork(reply: String): Boolean = Regex("""\d\s*[+\-×xX*÷]\s*\d|\d\s+/\s+\d""").containsMatchIn(Agent.normDigits(reply).substringAfterLast('=').replace('−', '-'))

    /** A fraction answer that can be made smaller ("10/12", right but not in lowest terms), as its lowest terms; else null. */
    fun notLowest(reply: String): String? {
        val m = Regex("""^\s*(\d+)\s*/\s*(\d+)\s*$""").find(Agent.normDigits(reply).trimEnd('।', '.')) ?: return null
        val (n, d) = m.destructured
        val f = of(n.toLong(), d.toLong())
        return if (f.d != d.toLong()) f.toString() else null
    }

    enum class Stuck { START, PART, ANSWER }

    private fun t(hi: Boolean, en: String, h: String) = if (hi) h else en
    private val PLACE_HI = listOf("इकाई", "दहाई", "सैकड़ा", "हज़ार", "दस हज़ार")
    private val PLACE_EN = listOf("ones", "tens", "hundreds", "thousands", "ten thousands")
    private fun digit(x: Long, k: Int): Long { var v = x; repeat(k) { v /= 10 }; return v % 10 }

    /** The first help: how to start. Never the result. */
    fun firstHint(s: Sum, hi: Boolean): String {
        if (s.fractions) return when (s.op) {
            '+', '-' -> if (s.ad == s.bd) t(hi, "The denominators are the same (${s.ad}): ${if (s.op == '+') "add" else "take away"} only the numerators, the denominator stays ${s.ad}.",
                    "दोनों का हर (नीचे वाला अंक) एक ही है, ${s.ad}। सिर्फ़ ऊपर वाले अंक ${if (s.op == '+') "जोड़ो" else "घटाओ"}, नीचे ${s.ad} ही रहेगा।")
                else lcm(s.ad, s.bd).let { l -> t(hi, "First make the denominators the same. The smallest number both ${s.ad} and ${s.bd} go into is $l. So ${s.an}/${s.ad} = ?/$l and ${s.bn}/${s.bd} = ?/$l.",
                    "पहले दोनों के हर (नीचे वाले अंक) एक जैसे करो। ${s.ad} और ${s.bd} दोनों जिसमें पूरे-पूरे जाएँ, ऐसी सबसे छोटी संख्या $l है। तो ${s.an}/${s.ad} = ?/$l और ${s.bn}/${s.bd} = ?/$l।") }
            '×' -> t(hi, "Multiply top by top and bottom by bottom.", "ऊपर वाले अंक आपस में गुणा करो, और नीचे वाले आपस में।")
            else -> t(hi, "Turn the second fraction upside down (${s.bn}/${s.bd} → ${s.bd}/${s.bn}), then multiply.", "दूसरी भिन्न को उलट दो (${s.bn}/${s.bd} → ${s.bd}/${s.bn}), फिर गुणा करो।")
        }
        val (a, b) = s.an to s.bn
        return when (s.op) {
            '+' -> t(hi, "Start with the ones: ${a % 10} + ${b % 10}. If it is 10 or more, carry 1 to the tens.",
                "इकाई से शुरू करो: ${a % 10} + ${b % 10}। 10 या ज़्यादा हो तो 1 हासिल दहाई में जाएगा।")
            '-' -> t(hi, "Start with the ones: ${a % 10} − ${b % 10}. If the top digit is smaller, borrow 1 from the tens.",
                "इकाई से शुरू करो: ${a % 10} − ${b % 10}। ऊपर का अंक छोटा हो तो दहाई से 1 उधार लो।")
            '×' -> when {
                b >= 10 -> t(hi, "Break $b into ${b / 10 * 10} and ${b % 10}. Work out $a × ${b % 10} and $a × ${b / 10 * 10}, then add them.",
                    "$b को तोड़ो: ${b / 10 * 10} और ${b % 10}। $a × ${b % 10} और $a × ${b / 10 * 10} अलग-अलग करो, फिर जोड़ दो।")
                a >= 10 -> t(hi, "Break $a into ${a / 10 * 10} and ${a % 10}. Multiply each by $b, then add.",
                    "$a को तोड़ो: ${a / 10 * 10} और ${a % 10}। दोनों को $b से गुणा करो, फिर जोड़ दो।")
                else -> t(hi, "Say the table of $b up to $b × $a, or add $b, $a times.", "$b का पहाड़ा $b × $a तक बोलो, या $b को $a बार जोड़ो।")
            }
            else -> t(hi, "In the table of $b, which number times $b gives $a, or comes closest below it?",
                "$b के पहाड़े में देखो: $b × कितना = $a, या $a के सबसे पास पर उससे छोटा?")
        }
    }

    /** The second help, a step further: the first step done, still not the result. */
    fun nextHint(s: Sum, hi: Boolean): String {
        if (s.fractions) return when (s.op) {
            '+', '-' -> {
                val l = lcm(s.ad, s.bd); val x = s.an * (l / s.ad); val y = s.bn * (l / s.bd)
                t(hi, "${s.an}/${s.ad} = $x/$l and ${s.bn}/${s.bd} = $y/$l. Now ${if (s.op == '+') "add" else "take away"} the tops: $x ${if (s.op == '+') "+" else "−"} $y. The bottom stays $l.",
                    "${s.an}/${s.ad} = $x/$l और ${s.bn}/${s.bd} = $y/$l। अब ऊपर वाले अंक ${if (s.op == '+') "जोड़ो" else "घटाओ"}: $x ${if (s.op == '+') "+" else "−"} $y। नीचे $l रहेगा।")
            }
            '×' -> t(hi, "Top: ${s.an} × ${s.bn}. Bottom: ${s.ad} × ${s.bd}. Then make it smaller if you can.",
                "ऊपर: ${s.an} × ${s.bn}। नीचे: ${s.ad} × ${s.bd}। फिर हो सके तो छोटा करो।")
            else -> t(hi, "${s.an}/${s.ad} ÷ ${s.bn}/${s.bd} = ${s.an}/${s.ad} × ${s.bd}/${s.bn}. Now top × top, bottom × bottom.",
                "${s.an}/${s.ad} ÷ ${s.bn}/${s.bd} = ${s.an}/${s.ad} × ${s.bd}/${s.bn}। अब ऊपर × ऊपर, नीचे × नीचे।")
        }
        val (a, b) = s.an to s.bn
        return when (s.op) {
            '+' -> { val o = a % 10 + b % 10
                t(hi, "Ones: ${a % 10} + ${b % 10} = $o: write ${o % 10}${if (o >= 10) ", carry 1" else ""}. Now the tens: ${digit(a, 1)} + ${digit(b, 1)}${if (o >= 10) " + 1" else ""}.",
                    "इकाई: ${a % 10} + ${b % 10} = $o, लिखो ${o % 10}${if (o >= 10) ", हासिल 1" else ""}। अब दहाई: ${digit(a, 1)} + ${digit(b, 1)}${if (o >= 10) " + 1" else ""}।") }
            '-' -> if (a % 10 < b % 10)
                t(hi, "Ones: ${a % 10} is smaller than ${b % 10}, so borrow: ${a % 10 + 10} − ${b % 10} = ${a % 10 + 10 - b % 10}. The tens digit on top is now 1 less: ${(digit(a, 1) + 9) % 10}.",
                    "इकाई: ${a % 10}, ${b % 10} से छोटा है, तो उधार लो: ${a % 10 + 10} − ${b % 10} = ${a % 10 + 10 - b % 10}। अब ऊपर का दहाई का अंक 1 कम हो गया: ${(digit(a, 1) + 9) % 10}।")
                else t(hi, "Ones: ${a % 10} − ${b % 10} = ${a % 10 - b % 10}. Now the tens: ${digit(a, 1)} − ${digit(b, 1)}.",
                    "इकाई: ${a % 10} − ${b % 10} = ${a % 10 - b % 10}। अब दहाई: ${digit(a, 1)} − ${digit(b, 1)}।")
            '×' -> if (b >= 10) t(hi, "$a × ${b % 10} = ${a * (b % 10)} and $a × ${b / 10 * 10} = ${a * (b / 10 * 10)}. Now add these two.",
                    "$a × ${b % 10} = ${a * (b % 10)} और $a × ${b / 10 * 10} = ${a * (b / 10 * 10)}। अब इन दोनों को जोड़ो।")
                else if (a >= 10) t(hi, "${a / 10 * 10} × $b = ${a / 10 * 10 * b} and ${a % 10} × $b = ${a % 10 * b}. Now add these two.",
                    "${a / 10 * 10} × $b = ${a / 10 * 10 * b} और ${a % 10} × $b = ${a % 10 * b}। अब इन दोनों को जोड़ो।")
                else t(hi, "$b × ${a - 1} = ${b * (a - 1)}. One more $b?", "$b × ${a - 1} = ${b * (a - 1)}। इसमें एक $b और?")
            else -> { val k = if (a / b >= 10) 10L else maxOf(1L, a / b / 2)
                t(hi, "$b × $k = ${b * k}. Is $a more than that? Go on up the table of $b.", "$b × $k = ${b * k}। $a उससे ज़्यादा है? $b का पहाड़ा आगे बढ़ाओ।") }
        }
    }

    /** A common mistake that [r] shows for [s] ("added the tops and the bottoms"), named without giving the answer; or null. */
    fun mistake(s: Sum, r: Frac, hi: Boolean): String? {
        fun eq(n: Long, d: Long) = d != 0L && of(n, d) == r
        if (s.fractions) {
            val (n1, d1, n2, d2) = listOf(s.an, s.ad, s.bn, s.bd)
            return when {
                s.op == '+' && eq(n1 + n2, d1 + d2) -> t(hi, "You added the tops and also the bottoms. The bottom tells the size of the pieces: it is not added. ${if (n1 * 2 >= d1 || n2 * 2 >= d2) "And can a half plus a bit be less than a half?" else ""}".trim(),
                    "तुमने ऊपर-ऊपर और नीचे-नीचे दोनों जोड़ दिए। नीचे वाला अंक टुकड़ों का नाप बताता है, वह नहीं जुड़ता। ${if (n1 * 2 >= d1 || n2 * 2 >= d2) "आधी रोटी में कुछ और जोड़ें तो आधी से कम कैसे होगी?" else ""}".trim())
                s.op == '-' && d1 != d2 && eq(n1 - n2, abs(d1 - d2)) -> t(hi, "You took away the tops and also the bottoms. The bottom is not taken away: make the bottoms the same first.",
                    "तुमने ऊपर-ऊपर और नीचे-नीचे दोनों घटा दिए। नीचे वाला अंक नहीं घटता: पहले दोनों के नीचे वाले अंक एक जैसे करो।")
                (s.op == '+' || s.op == '-') && d1 != d2 && (eq(if (s.op == '+') n1 + n2 else n1 - n2, d1) || eq(if (s.op == '+') n1 + n2 else n1 - n2, d2) || eq(if (s.op == '+') n1 + n2 else n1 - n2, d1 * d2)) ->
                    t(hi, "The tops were ${if (s.op == '+') "added" else "taken away"} while the pieces were different sizes. Make the bottoms the same first, and change the tops with them.",
                        "टुकड़ों का नाप अलग था और ऊपर वाले अंक सीधे ${if (s.op == '+') "जोड़" else "घटा"} दिए। पहले नीचे वाले अंक एक जैसे करो, और उनके साथ ऊपर वाले भी बदलो।")
                s.op == '×' && (eq(n1 * n2, d1) || eq(n1 * n2, d2)) -> t(hi, "Multiply the bottoms with each other too.", "नीचे वाले अंक भी आपस में गुणा करो।")
                s.op == '×' && eq(n1 * d2 + n2 * d1, d1 * d2) -> t(hi, "That is the sum, not the product: multiply, don't add.", "यह जोड़ बन गया, गुणा नहीं: जोड़ो मत, गुणा करो।")
                s.op == '÷' && r == s.a * s.b -> t(hi, "You multiplied straight away. First turn the second fraction upside down, then multiply.", "तुमने सीधा गुणा कर दिया। पहले दूसरी भिन्न को उलटो, फिर गुणा करो।")
                s.op == '÷' && r == of(d1 * n2, n1 * d2) -> t(hi, "The first fraction was turned upside down. Only the second one is turned.", "पहली भिन्न उलट गई। उलटना सिर्फ़ दूसरी को है।")
                s.op == '÷' && eq(n1 * n2, d1 * d2) -> t(hi, "Turning it upside down is the step that was missed.", "दूसरी भिन्न को उलटना रह गया।")
                else -> null
            }
        }
        val (a, b) = s.an to s.bn
        val v = s.value
        return when {
            s.op != '+' && r == of(a + b) -> t(hi, "You added. This sum asks for ${opName(s.op, false)}.", "तुमने जोड़ दिया। यह सवाल ${opName(s.op, true)} का है।")
            s.op != '-' && (r == of(a - b) || r == of(b - a)) && a != b -> t(hi, "You took away. This sum asks for ${opName(s.op, false)}.", "तुमने घटा दिया। यह सवाल ${opName(s.op, true)} का है।")
            s.op != '×' && r == of(a * b) -> t(hi, "You multiplied. This sum asks for ${opName(s.op, false)}.", "तुमने गुणा कर दिया। यह सवाल ${opName(s.op, true)} का है।")
            s.op == '+' && r == of(noCarry(a, b)) -> t(hi, "Check the carry: when a column makes 10 or more, 1 goes to the next column.", "हासिल देखो: किसी खाने में 10 या ज़्यादा बने, तो 1 अगले खाने में जाता है।")
            s.op == '+' && v.whole && carryOff(r, v.n) -> t(hi, "One column is off by the carry. Add again column by column.", "किसी एक खाने में हासिल गड़बड़ हुआ। एक-एक खाना फिर से जोड़ो।")
            s.op == '-' && r == of(noBorrow(a, b)) -> t(hi, "In a column where the top digit is smaller, the bottom one was taken from the top one the other way round. Borrow 1 from the next column instead.",
                "जिस खाने में ऊपर का अंक छोटा था, वहाँ उल्टा घटा दिया। वहाँ अगले खाने से 1 उधार लो।")
            s.op == '-' && v.whole && carryOff(r, v.n) -> t(hi, "One column is off by the borrow: when you borrow, the next digit on top becomes 1 less.", "किसी खाने में उधार गड़बड़ हुआ: उधार लेने पर ऊपर का अगला अंक 1 कम हो जाता है।")
            s.op == '×' && b >= 10 && r == of(a * (b % 10) + a * (b / 10)) -> t(hi, "With the tens digit, the answer moves one place left: put a 0 first.", "दहाई के अंक से गुणा करते समय पहले एक 0 रखना होता है।")
            s.op == '×' && (r == of(a * (b - 1)) || r == of(a * (b + 1)) || r == of((a - 1) * b) || r == of((a + 1) * b)) -> t(hi, "Close: one step of the table too many or too few.", "करीब हो: पहाड़े में एक कदम ज़्यादा या कम हो गया।")
            s.op == '÷' && b != 0L && a % b == 0L && (r == of(a / b - 1) || r == of(a / b + 1)) -> t(hi, "Check it: does $b × your answer make $a?", "जाँचो: $b × तुम्हारा जवाब = $a बनता है?")
            s.op == '÷' && r == of(b, a) && a != b -> t(hi, "The numbers were divided the other way round: $a is divided by $b.", "उल्टा भाग दे दिया: $a को $b से बाँटना है।")
            else -> null
        }
    }

    private fun opName(op: Char, hi: Boolean) = when (op) {
        '+' -> if (hi) "जोड़" else "adding"; '-' -> if (hi) "घटाव" else "taking away"; '×' -> if (hi) "गुणा" else "multiplying"; else -> if (hi) "भाग" else "dividing"
    }

    private fun noCarry(a: Long, b: Long): Long { var x = a; var y = b; var r = 0L; var p = 1L
        while (x > 0 || y > 0) { r += ((x % 10 + y % 10) % 10) * p; x /= 10; y /= 10; p *= 10 }; return r }
    private fun noBorrow(a: Long, b: Long): Long { var x = a; var y = b; var r = 0L; var p = 1L
        while (x > 0 || y > 0) { r += abs(x % 10 - y % 10) * p; x /= 10; y /= 10; p *= 10 }; return r }
    private fun carryOff(r: Frac, v: Long): Boolean = r.whole && r.n != v && listOf(10L, 100L, 1000L).any { abs(r.n - v) == it }

    /** A sum like [s] with other numbers, the same kind (fractions with the same or different bottoms, a borrow, a carry). */
    fun similar(s: Sum, seed: Long): Sum {
        val rnd = java.util.Random(seed * 31 + s.hashCode())
        fun digits(x: Long) = x.toString().length
        fun near(x: Long): Long { val d = digits(x); val lo = if (d == 1) 2L else pow10(d - 1); val hi = pow10(d) - 1; return lo + (rnd.nextLong().mod(hi - lo + 1)) }
        repeat(200) {
            val c = if (s.fractions) {
                val dens = (2L..maxOf(10L, s.ad, s.bd)).toList()
                val ad = dens[rnd.nextInt(dens.size)]
                val bd = if (s.ad == s.bd) ad else dens.filter { it != ad }[rnd.nextInt(dens.size - 1)]
                Sum(1 + rnd.nextLong().mod(ad - 1).coerceAtLeast(0), ad, s.op, 1 + rnd.nextLong().mod(bd - 1).coerceAtLeast(0), bd)
            } else when (s.op) {
                '÷' -> { val b = near(s.bn); val q = near(maxOf(2L, s.an / maxOf(1L, s.bn))); Sum(b * q + if (s.an % maxOf(1, s.bn) != 0L) 1 + rnd.nextLong().mod(b - 1).coerceAtLeast(0) else 0, 1, '÷', b, 1) }
                else -> Sum(near(s.an), 1, s.op, near(s.bn), 1)
            }
            if (c != s && c.an > 0 && c.bn > 0 && (s.op != '-' || c.value.n > 0) && sameKind(s, c)) return c
        }
        return s.copy(an = s.an + 1)
    }

    private fun pow10(k: Int): Long { var p = 1L; repeat(k) { p *= 10 }; return p }
    private fun sameKind(s: Sum, c: Sum): Boolean = when {
        // as hard as the doubt: denominators up to 10 (or the doubt's), a common denominator at most about twice the doubt's,
        // every fraction in lowest terms ("6/11 + 8/12" for 1/2 + 1/3 was far harder, OPPO 22 Dec)
        s.fractions -> (c.ad == c.bd) == (s.ad == s.bd) && c.ad > 1 && c.bd > 1 && (s.op != '-' || c.value.n > 0) &&
            maxOf(c.ad, c.bd) <= maxOf(10L, s.ad, s.bd) && lcm(c.ad, c.bd) <= maxOf(12L, 2 * lcm(s.ad, s.bd)) &&
            gcd(c.an, c.ad) == 1L && gcd(c.bn, c.bd) == 1L
        s.op == '+' -> (s.an % 10 + s.bn % 10 >= 10) == (c.an % 10 + c.bn % 10 >= 10)
        s.op == '-' -> (s.an % 10 < s.bn % 10) == (c.an % 10 < c.bn % 10) && c.an > c.bn
        s.op == '÷' -> (s.an % s.bn == 0L) == (c.an % c.bn == 0L)
        else -> true
    }

    /** [s] worked out, step by step, as a child's copy would show it. */
    fun worked(s: Sum, hi: Boolean): String {
        val v = s.value
        if (s.fractions) return when (s.op) {
            '+', '-' -> {
                val l = lcm(s.ad, s.bd); val x = s.an * (l / s.ad); val y = s.bn * (l / s.bd); val o = if (s.op == '+') "+" else "−"
                val raw = if (s.op == '+') x + y else x - y
                "${s.shown} = $x/$l $o $y/$l = $raw/$l" + (if (of(raw, l) != Frac(raw, l)) " = $v" else "")
            }
            '×' -> "${s.shown} = (${s.an} × ${s.bn})/(${s.ad} × ${s.bd}) = ${s.an * s.bn}/${s.ad * s.bd}" + (if (of(s.an * s.bn, s.ad * s.bd) != Frac(s.an * s.bn, s.ad * s.bd)) " = $v" else "")
            else -> "${s.shown} = ${s.an}/${s.ad} × ${s.bd}/${s.bn} = ${s.an * s.bd}/${s.ad * s.bn}" + (if (of(s.an * s.bd, s.ad * s.bn) != Frac(s.an * s.bd, s.ad * s.bn)) " = $v" else "")
        }
        val (a, b) = s.an to s.bn
        return when (s.op) {
            '+', '-' -> {
                val places = if (hi) PLACE_HI else PLACE_EN
                val lines = mutableListOf<String>(); var carry = 0L
                for (k in 0 until maxOf(a, b).toString().length) {
                    val x = digit(a, k); val y = digit(b, k); val name = places.getOrElse(k) { "${k + 1}" }
                    if (s.op == '+') { val sum = x + y + carry
                        lines += "$name: $x + $y${if (carry > 0) " + 1" else ""} = $sum" + if (sum >= 10) t(hi, ", write ${sum % 10}, carry 1", ", लिखो ${sum % 10}, हासिल 1") else ""
                        carry = sum / 10
                    } else { val top = x - carry
                        lines += if (top < y) "$name: ${top + 10} − $y = ${top + 10 - y}" + t(hi, " (borrowed 1)", " (1 उधार लिया)") else "$name: $top − $y = ${top - y}"
                        carry = if (top < y) 1 else 0
                    }
                }
                if (s.op == '+' && carry > 0) lines += "${places.getOrElse(maxOf(a, b).toString().length) { "" }}: 1"
                "${s.shown} = $v\n" + lines.joinToString("\n")
            }
            '×' -> if (b >= 10) "${s.shown} = $a × ${b % 10} + $a × ${b / 10 * 10} = ${a * (b % 10)} + ${a * (b / 10 * 10)} = $v"
                else if (a >= 10) "${s.shown} = ${a / 10 * 10} × $b + ${a % 10} × $b = ${a / 10 * 10 * b} + ${a % 10 * b} = $v"
                else "${s.shown} = $v"
            else -> if (a % b == 0L) "${s.shown} = ${a / b}" + t(hi, ", because $b × ${a / b} = $a", ", क्योंकि $b × ${a / b} = $a")
                else "${s.shown} = ${a / b}" + t(hi, " remainder ${a % b}, because $b × ${a / b} = ${b * (a / b)} and $a − ${b * (a / b)} = ${a % b} (= $v)",
                    " शेष ${a % b}, क्योंकि $b × ${a / b} = ${b * (a / b)} और $a − ${b * (a / b)} = ${a % b} (= $v)")
        }
    }

    /** A child's answer to a division with a remainder: "21 शेष 1", "21 r 1", "21 remainder 1" → 21 + 1/b; else null. */
    fun remainder(s: Sum, reply: String): Frac? {
        if (s.op != '÷' || s.fractions) return null
        val m = Regex("""^\s*(\d+)\s*(?:शेष|बाकी|बचा|r|R|rem|remainder|,)\s*(\d+)\s*$""").find(Agent.normDigits(reply).trimEnd('।', '.')) ?: return null
        return of(m.groupValues[1].toLong()) + of(m.groupValues[2].toLong(), s.bn)
    }
}

/** Wrong answers a child often gives to [s] (the mistakes [Doubt.mistake] names), for answer buttons; never the right one. */
fun Doubt.wrongAnswers(s: Doubt.Sum): List<Doubt.Frac> {
    val v = s.value
    val (n1, d1, n2, d2) = listOf(s.an, s.ad, s.bn, s.bd)
    val c = mutableListOf<Doubt.Frac>()
    fun add(n: Long, d: Long = 1) { if (d != 0L) of(n, d).let { if (it != v && it.n > 0 && it !in c) c += it } }
    if (s.fractions) when (s.op) {
        '+' -> { add(n1 + n2, d1 + d2); add(n1 + n2, maxOf(d1, d2)); add(n1 * n2, d1 * d2) }
        '-' -> { add(n1 - n2, kotlin.math.abs(d1 - d2)); add(kotlin.math.abs(n1 - n2), maxOf(d1, d2)); add(n1 * d2 + n2 * d1, d1 * d2) }
        '×' -> { add(n1 * n2, d1); add(n1 * d2 + n2 * d1, d1 * d2); add(n1 * d2, d1 * n2) }
        else -> { add(n1 * n2, d1 * d2); add(d1 * n2, n1 * d2) }
    } else {
        val (a, b) = n1 to n2
        when (s.op) {
            '+' -> { add(a + b - 10); add(a + b + 10); add(a + b - 1) }
            '-' -> { var x = a; var y = b; var r = 0L; var p = 1L
                while (x > 0 || y > 0) { r += kotlin.math.abs(x % 10 - y % 10) * p; x /= 10; y /= 10; p *= 10 }
                add(r); add(a - b + 10); add(a + b) }
            '×' -> { add(a * (b + 1)); add(a * (b - 1)); add(a + b); if (b >= 10) add(a * (b % 10) + a * (b / 10)) }
            else -> { if (b != 0L) { add(a / b + 1); add(a / b - 1) }; add(a - b) }
        }
    }
    var k = 1L
    while (c.size < 2) { add(v.n + k * v.d, v.d); k++ }
    return c.take(2)
}

/**
 * "कल का doubt" (the doc's step 5, "बाद में लौटो"): a doubt worked in the chat comes back as one sum like it, the next day and
 * again three days after a right one; a miss brings it back the next day. Kept on the phone ("doubt_due": one line a doubt).
 */
object DoubtReturn {
    private const val KEY = "doubt_due"
    data class Due(val sum: Doubt.Sum, val day: Long, val round: Int)

    private fun enc(d: Due) = "${d.sum.shown}|${d.day}|${d.round}"
    private fun dec(l: String): Due? = l.split('|').takeIf { it.size == 3 }?.let { p ->
        Doubt.parse(p[0])?.let { s -> p[1].toLongOrNull()?.let { Due(s, it, p[2].toIntOrNull() ?: 1) } } }

    fun all(kv: KeyValue): List<Due> = kv.getString(KEY).orEmpty().lines().mapNotNull(::dec)
    private fun save(kv: KeyValue, ds: List<Due>) = kv.putString(KEY, ds.takeLast(10).joinToString("\n", transform = ::enc).ifEmpty { null })

    /** A doubt worked today: comes back tomorrow (one per kind of sum: the newest stays). */
    fun add(kv: KeyValue, s: Doubt.Sum, today: Long) =
        save(kv, all(kv).filterNot { same(it.sum, s) } + Due(s, today + 1, 1))

    /** The doubt due today or before, if any. */
    fun due(kv: KeyValue, today: Long): Due? = all(kv).filter { it.day <= today }.minByOrNull { it.day }

    /** Its answer: right in round 1 comes back in 3 days, right in round 2 is done; a miss comes back tomorrow. */
    fun answered(kv: KeyValue, d: Due, right: Boolean, today: Long) {
        val rest = all(kv).filterNot { same(it.sum, d.sum) }
        save(kv, rest + listOfNotNull(when {
            !right -> Due(d.sum, today + 1, 1)
            d.round == 1 -> Due(d.sum, today + 3, 2)
            else -> null
        }))
    }

    private fun same(a: Doubt.Sum, b: Doubt.Sum) = a.op == b.op && a.fractions == b.fractions && a.an == b.an && a.bn == b.bn && a.ad == b.ad && a.bd == b.bd
}

/**
 * "3 मिनट और खेलें?" (the doubt doc, after a doubt is cleared): first a guess (one number of the sum changed: will the answer be
 * bigger or smaller?), then two small questions with three answers: one like the doubt and one like an older doubt.
 */
object DoubtPlay {
    /** [s] with one number changed, and whether its answer is bigger than [s]'s. */
    data class Guess(val changed: Doubt.Sum, val bigger: Boolean, val pieces: Boolean)

    fun guess(s: Doubt.Sum): Guess {
        val c = when {
            s.fractions -> s.copy(bd = s.bd * 2)                       // the roti cut into twice the pieces
            s.op == '÷' -> s.copy(an = s.an * 2)
            s.op == '-' && s.an - s.bn > 1 -> s.copy(bn = s.bn + 1)
            s.op == '-' -> s.copy(an = s.an + 10)
            else -> s.copy(bn = s.bn + 1)
        }
        val (a, b) = s.value to c.value
        return Guess(c, b.n * a.d > a.n * b.d, s.fractions)
    }

    /** The question's three answers, the right one among them, in an order fixed by [seed]. */
    fun options(s: Doubt.Sum, seed: Long): List<Doubt.Frac> = (Doubt.wrongAnswers(s) + s.value).shuffled(java.util.Random(seed))

    /** The two questions: one like [s], one like the newest other doubt in [older] (else a second one like [s]). */
    fun questions(s: Doubt.Sum, older: List<Doubt.Sum>, seed: Long): List<Doubt.Sum> {
        val other = older.lastOrNull { it.op != s.op || it.fractions != s.fractions || it.an != s.an || it.bn != s.bn }
        return listOf(Doubt.similar(s, seed), Doubt.similar(other ?: s, seed + 1))
    }
}
