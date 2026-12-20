package ai.anulm.mobile

import kotlin.random.Random

/**
 * "बुनियाद पक्की करो": the basics of Classes 2-6 that the level check ([LevelCheck]) finds missing, taught from there
 * up. One skill at a time: a worked example, then [ROUND] fresh questions made in code, each with its own worked
 * steps when the child slips. The last [STORIES] of a round are word problems, where the child first has to see which
 * sum it is ([BasicsStories]). [PASS] right the first time and the next skill opens. Pure apart from [Store].
 */
object Basics {
    const val ROUND = 5
    const val PASS = 4
    const val STORIES = 2

    data class Text2(val hi: String, val en: String)
    /** A question with the steps that solve it. The question is a [LevelCheck.Item], so it is tapped or spoken as there. */
    data class Task(val item: LevelCheck.Item, val steps: List<Text2>)
    /** [en] and [hi] are the names the level check uses for the same skill (assets/level_maths_v1.json). */
    class Skill(val id: String, val level: Int, val en: String, val hi: String, val emoji: String, val make: (Random) -> Made)
    class Made(val q: Text2, val answer: String, val wrong: List<String>, val steps: List<Text2>)

    private fun same(t: String) = Text2(t, t)
    private fun sum(q: String, answer: Int, wrong: List<Int>, vararg steps: Text2) =
        Made(same("$q = ?"), "$answer", (wrong + listOf(answer + 1, answer + 2)).map { "$it" }, steps.toList())

    val SKILLS: List<Skill> = listOf(
        Skill("place", 2, "Place value", "स्थानीय मान", "🔟") { r ->
            val t = r.nextInt(2, 10); val o = (1..9).filter { it != t }.random(r); val n = t * 10 + o; val tens = r.nextBoolean()
            Made(if (tens) Text2("$n में कितनी दहाइयाँ हैं?", "How many tens are in $n?") else Text2("$n में इकाई का अंक कौन सा है?", "Which digit of $n is the ones digit?"),
                "${if (tens) t else o}", listOf("${if (tens) o else t}", "$n"),
                listOf(same("$n = ${t * 10} + $o"), Text2("${t * 10} यानी $t दहाई, और $o इकाई।", "${t * 10} is $t tens, and $o ones.")))
        },
        Skill("add", 2, "Adding", "जोड़", "➕") { r ->
            val (a, b) = pair(r) { a, b -> a % 10 + b % 10 <= 9 && a / 10 + b / 10 <= 9 }
            sum("$a + $b", a + b, listOf(a + b + 10, a + b - 10), Text2("इकाई: ${a % 10} + ${b % 10} = ${a % 10 + b % 10}", "Ones: ${a % 10} + ${b % 10} = ${a % 10 + b % 10}"),
                Text2("दहाई: ${a / 10} + ${b / 10} = ${a / 10 + b / 10}", "Tens: ${a / 10} + ${b / 10} = ${a / 10 + b / 10}"), same("$a + $b = ${a + b}"))
        },
        Skill("sub", 2, "Taking away", "घटाना", "➖") { r ->
            val (a, b) = pair(r) { a, b -> a % 10 >= b % 10 && a / 10 > b / 10 }
            sum("$a - $b", a - b, listOf(a - b + 10, a + b), Text2("इकाई: ${a % 10} - ${b % 10} = ${a % 10 - b % 10}", "Ones: ${a % 10} - ${b % 10} = ${a % 10 - b % 10}"),
                Text2("दहाई: ${a / 10} - ${b / 10} = ${a / 10 - b / 10}", "Tens: ${a / 10} - ${b / 10} = ${a / 10 - b / 10}"), same("$a - $b = ${a - b}"))
        },
        Skill("add_carry", 3, "Adding with carry", "हासिल वाला जोड़", "🎒") { r ->
            val (a, b) = pair(r) { a, b -> a % 10 + b % 10 >= 10 && a / 10 + b / 10 <= 8 }
            val o = a % 10 + b % 10; val t = a / 10 + b / 10
            sum("$a + $b", a + b, listOf(a + b - 10, "$t$o".toInt()), Text2("इकाई: ${a % 10} + ${b % 10} = $o। ${o % 10} लिखो, 1 हासिल।", "Ones: ${a % 10} + ${b % 10} = $o. Write ${o % 10}, carry 1."),
                Text2("दहाई: ${a / 10} + ${b / 10} + 1 = ${t + 1}", "Tens: ${a / 10} + ${b / 10} + 1 = ${t + 1}"), same("$a + $b = ${a + b}"))
        },
        Skill("sub_borrow", 3, "Taking away with borrowing", "उधार वाला घटाना", "🤝") { r ->
            val (a, b) = pair(r) { a, b -> a % 10 < b % 10 && a / 10 > b / 10 }
            val o = a % 10 + 10
            sum("$a - $b", a - b, listOf(a - b + 10, (a / 10 - b / 10) * 10 + b % 10 - a % 10),
                Text2("${a % 10} में से ${b % 10} नहीं घटता, इसलिए 1 दहाई उधार लो: $o - ${b % 10} = ${o - b % 10}", "${b % 10} is more than ${a % 10}, so borrow 1 ten: $o - ${b % 10} = ${o - b % 10}"),
                Text2("दहाई अब ${a / 10 - 1} है: ${a / 10 - 1} - ${b / 10} = ${a / 10 - 1 - b / 10}", "Now there are ${a / 10 - 1} tens: ${a / 10 - 1} - ${b / 10} = ${a / 10 - 1 - b / 10}"), same("$a - $b = ${a - b}"))
        },
        Skill("tables", 3, "Tables", "पहाड़े", "✖️") { r ->
            val a = r.nextInt(3, 10); val b = r.nextInt(3, 10)
            sum("$a × $b", a * b, listOf(a * (b - 1), a * (b + 1)), same("$a × ${b - 1} = ${a * (b - 1)}"),
                Text2("एक $a और जोड़ो: ${a * (b - 1)} + $a = ${a * b}", "Add one more $a: ${a * (b - 1)} + $a = ${a * b}"))
        },
        Skill("mul", 4, "Multiplying", "गुणा", "✳️") { r ->
            val a = r.nextInt(1, 10) * 10 + r.nextInt(1, 10); val b = r.nextInt(2, 10)
            sum("$a × $b", a * b, listOf(a * b - 10, a + b), same("${a / 10 * 10} × $b = ${a / 10 * 10 * b}"), same("${a % 10} × $b = ${a % 10 * b}"),
                same("${a / 10 * 10 * b} + ${a % 10 * b} = ${a * b}"))
        },
        Skill("div", 4, "Dividing", "भाग", "➗") { r ->
            val d = r.nextInt(2, 10); val k = r.nextInt(3, 10)
            sum("${d * k} ÷ $d", k, listOf(k - 1, k + 1), Text2("$d के पहाड़े में ${d * k} कहाँ आता है?", "Where is ${d * k} in the table of $d?"), same("$d × $k = ${d * k}"), same("${d * k} ÷ $d = $k"))
        },
        Skill("frac", 4, "Fractions", "भिन्न", "🍕") { r ->
            val n = r.nextInt(4, 10); val x = r.nextInt(1, n); val y = (1 until n).filter { it != x }.random(r); val big = maxOf(x, y); val small = minOf(x, y)
            Made(Text2("कौन बड़ा है: $x/$n या $y/$n?", "Which is bigger: $x/$n or $y/$n?"), "$big/$n", listOf("$small/$n", "="),
                listOf(Text2("दोनों में पूरे के $n बराबर हिस्से हैं।", "Both are cut into $n equal parts."),
                    Text2("$big हिस्से $small से ज़्यादा हैं, इसलिए $big/$n बड़ा है।", "$big parts are more than $small, so $big/$n is bigger.")))
        },
        Skill("big_mul", 5, "Big multiplication", "बड़ा गुणा", "🏗️") { r ->
            val a = r.nextInt(1, 5) * 100 + r.nextInt(1, 10) * 10 + r.nextInt(1, 10); val b = r.nextInt(2, 7)
            val p = listOf(a / 100 * 100, a / 10 % 10 * 10, a % 10)
            sum("$a × $b", a * b, listOf(a * b - 100, a * b + 10), *p.map { same("$it × $b = ${it * b}") }.toTypedArray(), same(p.joinToString(" + ") { "${it * b}" } + " = ${a * b}"))
        },
        Skill("long_div", 5, "Long division", "लंबा भाग", "📐") { r ->
            val d = r.nextInt(3, 13); val k = r.nextInt(12, 20); val n = d * k
            sum("$n ÷ $d", k, listOf(k - 1, k + 1), Text2("$d × 10 = ${d * 10}, बचा $n - ${d * 10} = ${n - d * 10}", "$d × 10 = ${d * 10}, left $n - ${d * 10} = ${n - d * 10}"),
                same("$d × ${k - 10} = ${n - d * 10}"), same("10 + ${k - 10} = $k"))
        },
        Skill("add_frac", 5, "Adding fractions", "भिन्न जोड़ना", "🧩") { r ->
            val all = (2..5).flatMap { d -> (2..3).flatMap { k -> (1 until d).flatMap { x -> (1 until d * k).map { y -> listOf(d, k, x, y) } } } }
                .filter { (d, k, x, y) -> x * k + y < d * k && gcd(x * k + y, d * k) == 1 && gcd(y, d * k) == 1 && gcd(x, d) == 1 }
            val (d, k, x, y) = all.random(r); val m = d * k
            Made(same("$x/$d + $y/$m = ?"), "${x * k + y}/$m", listOf("${x + y}/${d + m}", "${x + y}/$m"),
                listOf(Text2("नीचे की संख्या बराबर करो: $x/$d = ${x * k}/$m", "Make the bottom numbers equal: $x/$d = ${x * k}/$m"),
                    Text2("अब ऊपर वाले जोड़ो: ${x * k}/$m + $y/$m = ${x * k + y}/$m", "Now add the top numbers: ${x * k}/$m + $y/$m = ${x * k + y}/$m")))
        },
        Skill("lcm", 6, "LCM", "लघुत्तम समापवर्त्य (LCM)", "🔗") { r ->
            val a = r.nextInt(3, 10); val b = (a + 1..12).filter { it % a != 0 }.random(r); val l = a / gcd(a, b) * b
            Made(Text2("$a और $b का LCM?", "LCM of $a and $b?"), "$l", listOf("${if (a * b != l) a * b else l * 2}", "${a + b}", "${l + a}"),
                listOf(Text2("$b के गुणज: ${(1..l / b).joinToString(", ") { "${it * b}" }}", "Multiples of $b: ${(1..l / b).joinToString(", ") { "${it * b}" }}"),
                    Text2("$l पहली संख्या है जो $a से भी पूरी बँटती है।", "$l is the first one that $a divides too.")))
        },
        Skill("dec", 6, "Decimals", "दशमलव", "🔹") { r ->
            val a = r.nextInt(1, 7); val b = (11..89 - a * 10).filter { it % 10 != 0 }.random(r); val s = a * 10 + b
            Made(same("0.$a + 0.$b = ?"), "0.$s", listOf("0.${(a + b).toString().padStart(2, '0')}", "0.$a$b"),
                listOf(Text2("दशमलव के बाद अंक बराबर करो: 0.$a = 0.${a}0", "Give both two places: 0.$a = 0.${a}0"), same("0.${a}0 + 0.$b = 0.$s")))
        },
        Skill("pct", 6, "Per cent", "प्रतिशत", "💯") { r ->
            val p = listOf(10, 20, 25, 50).random(r); val n = (1..10).map { it * 20 }.filter { it * p % 100 == 0 && it != p }.random(r); val v = n * p / 100
            Made(Text2("$n का $p% = ?", "$p% of $n = ?"), "$v", listOf("$p", "${n - v}", "${v + 5}", "${v + 10}"),
                listOf(Text2("$p% यानी 100 में से $p।", "$p% means $p out of 100."), same("$n × $p = ${n * p}"), same("${n * p} ÷ 100 = $v")))
        },
    )

    fun skill(id: String): Skill? = SKILLS.firstOrNull { it.id == id }

    private fun pair(r: Random, ok: (Int, Int) -> Boolean): Pair<Int, Int> {
        while (true) { val a = r.nextInt(11, 99); val b = r.nextInt(11, 99); if (a % 10 != 0 && b % 10 != 0 && ok(a, b)) return a to b }
    }
    private tailrec fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)

    /** A fresh question of [s], not one of [seen] while there are others; a word problem with [story], where the skill has them. */
    fun task(s: Skill, r: Random = Random.Default, seen: Set<String> = emptySet(), story: Boolean = false): Task {
        fun make() = s.make(r).let { if (story) BasicsStories.tell(s.id, it, r) ?: it else it }
        var m = make()
        for (i in 0 until 20) { if (m.q.en !in seen) break; m = make() }
        val options = (listOf(m.answer) + m.wrong.filter { it != m.answer && !it.startsWith("-") }.distinct().take(2)).shuffled(r)
        return Task(LevelCheck.Item("b_${s.id}:${m.q.en}", s.level, s.en, s.hi, m.q.en, m.q.hi, options, m.answer), m.steps)
    }

    /** What to make strong for a child of [classNo] whose check found [found] ("level|skill hi|skill en", KidViewModel.level):
     *  every skill above the level found, up to the class, the easiest first; within a level the missed one leads. Empty
     *  with no check. */
    fun path(found: String?, classNo: Int): List<Skill> {
        val f = found?.split("|") ?: return emptyList()
        val level = f[0].toIntOrNull() ?: return emptyList()
        val missed = SKILLS.firstOrNull { it.en == f.getOrNull(2) }?.takeIf { it.level <= classNo }
        return (listOfNotNull(missed) + SKILLS.filter { it.level in level + 1..classNo }).distinct().sortedBy { it.level }
    }

    class Store(private val kv: KeyValue) {
        fun passed(): Set<String> = kv.getString(KEY).orEmpty().split(',').filter { it.isNotBlank() }.toSet()
        fun pass(id: String) = kv.putString(KEY, (passed() + id).joinToString(","))
        fun clear() = kv.putString(KEY, null)
        private companion object { const val KEY = "basics_passed" }
    }
}
