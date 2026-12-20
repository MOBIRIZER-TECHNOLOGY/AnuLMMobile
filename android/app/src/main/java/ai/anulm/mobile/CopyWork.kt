package ai.anulm.mobile

import kotlin.random.Random

/**
 * "कॉपी में हल करो": sums at the child's level to write and solve in their own notebook, then checked from a photo. The
 * sums are known, so each one is looked for on the page ([CopySums]); one that is not found or not clear is said to be so,
 * never counted as wrong. Pure apart from [Store]: CopyWorkTest.
 */
object CopyWork {
    const val COUNT = 8
    /** Skills whose sums are written on one line or in a column: what [CopySums] reads. */
    private val WRITTEN = setOf("add", "sub", "add_carry", "sub_borrow", "tables", "mul", "div", "big_mul")

    /** Half the sums from [focus] (the skill to make strong now), the rest from the [strong] ones; the easiest first. */
    fun make(focus: Basics.Skill?, strong: List<Basics.Skill>, r: Random = Random.Default): List<String> {
        val f = focus?.takeIf { it.id in WRITTEN }; val rest = strong.filter { it.id in WRITTEN && it != f }
        val from = List(COUNT) { i -> if (f != null && (i < COUNT / 2 || rest.isEmpty())) f else (rest.ifEmpty { listOf(Basics.skill("add")!!) }).random(r) }
        val seen = HashSet<String>()
        return from.sortedBy { Basics.SKILLS.indexOf(it) }.map { s -> Basics.task(s, r, seen).item.q.also { seen.add(it) }.removeSuffix(" = ?") }
    }

    /** What the photo says about one of the sums; [sum] is null when it was not found. */
    class Line(val ask: String, val sum: CopySums.Sum?) { val mark: CopyCheck.Mark get() = sum?.mark ?: CopyCheck.Mark.UNCLEAR }

    /** Each of [asks] with its sum on the page: as [CopySums] found it, or on the one of [lines] whose beginning is nearly the
     *  sum ("46 t 51 = 97" is 46 + 51). Of two tries at the same sum the right one counts. */
    fun match(asks: List<String>, found: List<CopySums.Sum>, lines: List<Ocr.Line> = emptyList()): List<Line> {
        val near = lines.mapNotNull { l -> nearest(l.text, asks)?.let { it to l } }
        return asks.mapIndexed { i, a ->
            val (x, op, y) = a.split(' ')
            val mine = found.filter { it.text.substringBefore(" =") == a } +
                near.filter { it.first == i }.mapNotNull { (_, l) -> CopySums.known(x.toInt(), op[0], y.toInt(), l.text.substringAfter('='), l) }
            Line(a, mine.firstOrNull { it.mark == CopyCheck.Mark.RIGHT } ?: mine.firstOrNull { it.mark == CopyCheck.Mark.WRONG } ?: mine.firstOrNull())
        }
    }

    private val NUMBERED = Regex("""^\s*\(?(\d{0,2})\s*[).:]\s*(?=\S)""")

    /** Which of [asks] the line [t] is: at most one character read differently, or two when its number on the page says the
     *  same; null when none is, or two are equally near. */
    private fun nearest(t: String, asks: List<String>): Int? {
        if ('=' !in t) return null
        val no = NUMBERED.find(t)?.groupValues?.get(1)?.toIntOrNull()
        val left = t.substringBefore('=').replace(NUMBERED, "").filter { !it.isWhitespace() }.lowercase().replace('x', '×').replace('t', '+').replace('–', '-')
        val far = asks.map { distance(left, it.replace(" ", "")) }
        val best = far.min(); val i = far.indexOf(best)
        return i.takeIf { far.count { it == best } == 1 && (best <= 1 || best == 2 && no == i + 1) }
    }

    /** How many characters to change, add or drop to make [a] into [b]. */
    private fun distance(a: String, b: String): Int {
        var row = IntArray(b.length + 1) { it }
        for (i in a.indices) { val next = IntArray(b.length + 1); next[0] = i + 1
            for (j in b.indices) next[j + 1] = minOf(row[j] + if (a[i] == b[j]) 0 else 1, row[j + 1] + 1, next[j] + 1)
            row = next }
        return row[b.length]
    }

    /** A second photo of the same page: what it does not show clearly stays as it was. */
    fun merge(old: List<Line>?, new: List<Line>): List<Line> = new.mapIndexed { i, n -> old?.getOrNull(i)?.takeIf { n.mark == CopyCheck.Mark.UNCLEAR && it.ask == n.ask } ?: n }

    /** The sums given stay until new ones are asked for: the child is away from the phone while solving. */
    class Store(private val kv: KeyValue) {
        var asks: List<String> get() = kv.getString(KEY).orEmpty().split('|').filter { it.isNotBlank() }; set(v) = kv.putString(KEY, v.joinToString("|"))
        private companion object { const val KEY = "copywork" }
    }
}
