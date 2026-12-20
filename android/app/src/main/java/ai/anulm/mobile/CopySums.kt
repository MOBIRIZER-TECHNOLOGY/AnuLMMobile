package ai.anulm.mobile

import kotlin.math.abs

/**
 * A copy page of plain sums, checked with no question typed: "47 + 38 = 85" on a line, and sums written in columns
 * (a number, under it "+ 38", under that the answer), several side by side. Each sum stands alone, worked out in
 * code. A wrong one gets the likely slip ([Slip]: the carry, the borrow, the table, the sign), never the answer.
 * A false sum is called wrong only when no digit that is easily misread (3 for 8) would make it true; else it is
 * shown as unclear. Pure, so CopySumsTest runs it on the PC.
 */
object CopySums {
    enum class Slip { CARRY, BORROW, SIGN, TABLE, OTHER }
    class Sum(val text: String, val mark: CopyCheck.Mark, val slip: Slip?, val box: Ocr.Line)

    private val LOOKS = mapOf('O' to '0', 'o' to '0', 'l' to '1', 'I' to '1', '|' to '1', 'S' to '5', 's' to '5', 'B' to '8', '&' to '8', 'Z' to '2')
    private val OPS = mapOf('+' to '+', '-' to '-', '−' to '-', '–' to '-', '—' to '-', '×' to '×', 'x' to '×', 'X' to '×', '*' to '×')
    private val NUMBER = Regex("""\d{1,6}""")
    private val ROW = Regex("""(\d+) ?([+\-×÷]) ?(\d+) ?= ?(\d+)""")

    /** [digits]: as a number; [sure] is false when a letter had to be taken for a digit ("4S"). */
    private class Num(val digits: String, val op: Char?, val sure: Boolean, val box: Ocr.Line) {
        val right get() = box.left + box.width
        val mid get() = box.top + box.height / 2
        val value get() = digits.toInt()
    }

    private fun digits(t: String) = t.map { if (it == '৪') '8' else if (it.isDigit()) '0' + it.digitToInt() else it }.joinToString("")   // ৪ is Bengali's 4, read for an 8

    /** A token as a number: every character a digit or one that looks like a digit, with a real digit among them. */
    private fun number(t: String): Pair<String, Boolean>? {
        val d = digits(t).trim('.', ',', ' ')
        if (d.none { it.isDigit() }) return null
        val n = d.map { if (it.isDigit()) it else LOOKS[it] ?: return null }.joinToString("")
        return if (NUMBER.matches(n)) n to (n == d) else null
    }

    fun work(a: Int, op: Char, b: Int): Int? = when (op) { '+' -> a + b; '-' -> a - b; '×' -> a * b; '÷' -> if (b != 0 && a % b == 0) a / b else null; else -> null }

    /** The likely slip behind [got] for a [op] b. */
    fun slip(a: Int, op: Char, b: Int, got: Int): Slip {
        val x = a.toString().reversed(); val y = b.toString().reversed(); val n = maxOf(x.length, y.length)
        fun d(s: String, i: Int) = s.getOrNull(i)?.digitToInt() ?: 0
        fun places(f: (Int, Int) -> Int) = (0 until n).sumOf { i -> f(d(x, i), d(y, i)) * Math.pow(10.0, i.toDouble()).toInt() }
        return when {
            op == '+' && (got == places { p, q -> (p + q) % 10 } || got == (n - 1 downTo 0).joinToString("") { "${d(x, it) + d(y, it)}" }.toIntOrNull() ||
                a + b - got in setOf(10, 100, 110)) -> Slip.CARRY
            op == '-' && (got == places { p, q -> abs(p - q) } || got - (a - b) in setOf(10, 100, 110)) -> Slip.BORROW
            op == '+' && got == a - b || op == '-' && got == a + b || op == '×' && got == a + b -> Slip.SIGN
            op == '×' && (abs(got - a * b) == a || abs(got - a * b) == b) -> Slip.TABLE
            op == '÷' -> Slip.TABLE
            else -> Slip.OTHER
        }
    }

    /** Digits a reader takes for each other in handwriting. */
    private val ALIKE = setOf("38", "17", "56", "49", "06", "35", "08", "68", "27").flatMap { listOf(it, it.reversed()) }.groupBy({ it[0] }, { it[1] })

    private fun misreads(n: Int): List<Int> = "$n".let { s -> listOf(n) + s.indices.flatMap { i -> ALIKE[s[i]].orEmpty().map { c -> s.replaceRange(i, i + 1, "$c").toInt() } } }

    /** [nums] with [ops] between them and the answer last. [sure]: no letter was taken for a digit; [conf]: the reader's own. */
    private fun judge(nums: List<Int>, ops: List<Char>, sure: Boolean, conf: Float, box: Ocr.Line): Sum {
        fun holds(v: List<Int>) = v.drop(1).dropLast(1).foldIndexed(v[0] as Int?) { i, x, y -> x?.let { work(it, ops[i], y) } } == v.last()
        val text = nums.dropLast(1).mapIndexed { i, n -> if (i == 0) "$n" else "${ops[i - 1]} $n" }.joinToString(" ") + " = ${nums.last()}"
        val slip = if (nums.size == 3) slip(nums[0], ops[0], nums[1], nums[2]) else Slip.CARRY
        return when {
            holds(nums) -> Sum(text, CopyCheck.Mark.RIGHT, null, box)
            // not read surely, and not a slip children make: more likely a digit or a sign the photo lost
            !sure || conf < FAINT || conf < CopyCheck.UNSURE && slip == Slip.OTHER || conf < CopyCheck.UNSURE && nums.indices.any { i -> misreads(nums[i]).any { m -> holds(nums.mapIndexed { k, n -> if (k == i) m else n }) } } ->
                Sum(text, CopyCheck.Mark.UNCLEAR, null, box)
            else -> Sum(text, CopyCheck.Mark.WRONG, slip, box)
        }
    }

    /** A sum the app gave itself, [a] [op] [b], with the answer read as [got]: only the answer can be misread. Null when no number was read. */
    fun known(a: Int, op: Char, b: Int, got: String, line: Ocr.Line): Sum? {
        val (d, sure) = number(got.replace(" ", "")) ?: return null
        val n = d.toInt(); val right = work(a, op, b); val slip = slip(a, op, b, n)
        val mark = when {
            n == right -> CopyCheck.Mark.RIGHT
            !sure || line.confidence < FAINT || line.confidence < CopyCheck.UNSURE && (slip == Slip.OTHER || right in misreads(n)) -> CopyCheck.Mark.UNCLEAR
            else -> CopyCheck.Mark.WRONG
        }
        return Sum("$a $op $b = $n", mark, slip.takeIf { mark == CopyCheck.Mark.WRONG }, line)
    }

    /** Below this a reading is a guess. */
    private const val FAINT = 0.45f

    private fun around(bs: List<Ocr.Line>): Ocr.Line {
        val l = bs.minOf { it.left }; val t = bs.minOf { it.top }
        return Ocr.Line("", t, l, bs.maxOf { it.top + it.height } - t, bs.minOf { it.confidence }, bs.maxOf { it.left + it.width } - l)
    }

    /** The sums of a page: [lines] as the reader gave them, [words] the same page word by word. Top to bottom. */
    fun check(lines: List<Ocr.Line>, words: List<Ocr.Line>): List<Sum> {
        val rows = lines.filter { '=' in it.text }
        val out = ArrayList<Sum>()
        for (l in rows) {
            val parts = l.text.split(Regex("""\s+""")).map { w -> number(w)?.first ?: w }.joinToString(" ")
            val clean = digits(parts).map { OPS[it] ?: if (it == '÷') '÷' else it }.joinToString("")
            val changed = digits(l.text).any { it.isLetter() && it !in "xX" || it == '&' }
            for (m in ROW.findAll(clean)) {
                val (a, op, b, r) = m.destructured
                if (listOf(a, b, r).any { it.length > 6 }) continue
                val x = a.toInt(); val y = b.toInt(); val got = r.toInt()
                if (op == "÷" && (y == 0 || x % y != 0)) continue   // a remainder may be written in more than one way
                out += judge(listOf(x, y, got), listOf(op[0]), !changed, l.confidence, l)
            }
        }
        out += columns(words.filter { w -> rows.none { inside(w, it) } })
        return out.sortedWith(compareBy({ it.box.top }, { it.box.left }))
    }

    private fun inside(w: Ocr.Line, row: Ocr.Line): Boolean {
        val x = w.left + w.width / 2; val y = w.top + w.height / 2
        return x in row.left..row.left + row.width && y in row.top..row.top + row.height
    }

    private fun columns(words: List<Ocr.Line>): List<Sum> {
        val nums = numbers(words)
        val h = nums.map { it.box.height }.sorted().getOrNull(nums.size / 2)?.coerceAtLeast(1) ?: return emptyList()
        // the nearest number straight above or below: right edges line up, as in a column of digits
        fun next(n: Num, down: Boolean, ok: (Num) -> Boolean) = nums.filter { o ->
            val dy = (o.mid - n.mid) * if (down) 1 else -1
            o !== n && ok(o) && dy > h * 0.5 && dy < h * 3.6 && abs(o.right - n.right) < h * 1.1
        }.minByOrNull { abs(it.mid - n.mid) }
        val used = HashSet<Num>()
        val signed = nums.filter { it.op != null }.mapNotNull { low ->
            if (next(low, true) { true }?.op != null) return@mapNotNull null        // the last "+ …" of a long sum speaks for it
            val chain = generateSequence(low) { n -> if (n.op == null) null else next(n, false) { true } }.toList().reversed()
            val got = next(low, true) { it.op == null } ?: return@mapNotNull null
            if (chain.size < 2 || chain[0].op != null || chain.size > 2 && chain.drop(1).any { it.op != '+' }) return@mapNotNull null
            val all = chain + got
            used += all
            judge(all.map { it.value }, chain.drop(1).map { it.op!! }, all.all { it.sure }, all.minOf { it.box.confidence }, around(all.map { it.box }))
        }
        // three numbers in a column whose sign the photo lost: the sign that makes it true, else only shown
        val bare = nums.filter { it !in used && it.op == null }.mapNotNull { mid ->
            val top = next(mid, false) { it !in used } ?: return@mapNotNull null
            val got = next(mid, true) { it !in used } ?: return@mapNotNull null
            if (next(top, false) { it !in used } != null || next(got, true) { it !in used } != null) return@mapNotNull null
            val op = OPS.values.distinct().firstOrNull { work(top.value, it, mid.value) == got.value }
            Sum("${top.value} ${op ?: "□"} ${mid.value} = ${got.value}", if (op != null) CopyCheck.Mark.RIGHT else CopyCheck.Mark.UNCLEAR, null, around(listOf(top, mid, got).map { it.box }))
        }
        return signed + bare
    }

    /** The numbers of the page: digits written apart in one number are joined, a sign left of a number goes with it. */
    private fun numbers(words: List<Ocr.Line>): List<Num> {
        val out = ArrayList<Num>()
        val signs = ArrayList<Ocr.Line>()
        for (w in words.sortedBy { it.left }) {
            val t = w.text.replace(" ", "")
            val sign = t.firstOrNull()?.let { OPS[it] }
            if (sign != null && t.length == 1) { signs += w; continue }
            val (n, sure) = number(if (sign != null) t.drop(1) else t) ?: continue
            val last = out.lastOrNull { abs(it.mid - (w.top + w.height / 2)) < w.height * 0.5 && w.left - it.right in -w.height / 4..(w.height * 0.7).toInt() }
            if (last != null && sign == null && (last.digits + n).length <= 6) {
                out[out.indexOf(last)] = Num(last.digits + n, last.op, last.sure && sure, around(listOf(last.box, w)))
            } else out += Num(n, sign, sure, w)
        }
        for (s in signs) {
            val mid = s.top + s.height / 2
            val n = out.filter { it.op == null && it.box.left >= s.left + s.width / 2 && abs(it.mid - mid) < it.box.height * 0.7 && it.box.left - s.left - s.width < it.box.height * 3 }
                .minByOrNull { it.box.left } ?: continue
            out[out.indexOf(n)] = Num(n.digits, OPS[s.text.trim()[0]], n.sure, n.box)
        }
        return out
    }

    /** The equation in one unknown the working starts with ("2x + 3 = 11"), which then is the question. A letter that
     *  stands for a digit in a sum ("47 + 38 = S") is no unknown. */
    fun equation(lines: List<Ocr.Line>): String? = lines.take(3).map { it.text }
        .firstOrNull { t -> t.none { it in LOOKS } && CopyCheck.solve(t).isNotEmpty() }

    private fun right(s: List<Sum>) = s.count { it.mark == CopyCheck.Mark.RIGHT }
    private fun judged(s: List<Sum>) = s.count { it.mark != CopyCheck.Mark.UNCLEAR }

    fun hint(s: Slip?, hi: Boolean) = when (s) {
        Slip.CARRY -> if (hi) "हासिल जोड़ना याद रहा?" else "Did you add the carry?"
        Slip.BORROW -> if (hi) "जहाँ ऊपर का अंक छोटा है, वहाँ उधार लिया?" else "Where the top digit is smaller, did you borrow?"
        Slip.SIGN -> if (hi) "चिह्न फिर से देखो: क्या करना है?" else "Look at the sign again: what does it ask?"
        Slip.TABLE -> if (hi) "पहाड़ा फिर से बोलकर देखो।" else "Say the table once more."
        else -> if (hi) "यह हिसाब एक बार फिर करो।" else "Work this one out again."
    }

    fun report(s: List<Sum>, hi: Boolean): String = buildString {
        val r = right(s); val n = judged(s)
        append(when {
            n == 0 -> if (hi) "लिखा साफ़ नहीं पढ़ा गया। पास से, रोशनी में फिर से फ़ोटो लो।" else "The writing was not clear. Take the photo closer, in good light."
            r == n -> if (hi) "शाबाश! सारे $n सवाल सही हैं। 🌟" else "Well done! All $n sums are right. 🌟"
            else -> if (hi) "अच्छी कोशिश! $n में से $r सवाल सही। 👏" else "Good try! $r of $n sums are right. 👏"
        }).append("\n\n")
        for (x in s) append(when (x.mark) {
            CopyCheck.Mark.RIGHT -> "✓ ${x.text}"
            CopyCheck.Mark.WRONG -> "✗ ${x.text}   ← " + hint(x.slip, hi)
            else -> "? ${x.text}   " + if (hi) "(साफ़ नहीं पढ़ा गया, खुद जाँच लो)" else "(not read clearly, check it yourself)"
        }).append('\n')
        if (r < n) append(if (hi) "\n✍️ ✗ वाले सवाल ठीक करके फिर से फ़ोटो दिखाओ।" else "\n✍️ Fix the ✗ sums and show the photo again.")
    }.trimEnd()

    fun spoken(s: List<Sum>, hi: Boolean): String {
        val r = right(s); val n = judged(s)
        if (n == 0 || r == n) return report(s, hi).substringBefore("\n").filter { it.code < 0x2600 }.trim()
        val w = s.first { it.mark == CopyCheck.Mark.WRONG }
        return (if (hi) "$n में से $r सवाल सही। पहले यह ठीक करो: " else "$r of $n sums are right. Fix this one first: ") + w.text.substringBefore(" =") + (if (hi) "। " else ". ") + hint(w.slip, hi)
    }

    fun boxes(s: List<Sum>): List<PhotoMarks.Box> = s.map { x ->
        PhotoMarks.Box(x.box.left, x.box.top, x.box.left + x.box.width, x.box.top + x.box.height, when (x.mark) {
            CopyCheck.Mark.RIGHT -> PhotoMarks.Kind.RIGHT; CopyCheck.Mark.WRONG -> PhotoMarks.Kind.WRONG; else -> PhotoMarks.Kind.UNSURE })
    }
}
