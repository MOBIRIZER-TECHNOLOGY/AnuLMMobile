package ai.anulm.mobile

import kotlin.random.Random

/**
 * "आकृतियाँ": name the shape, count its sides and corners, the coloured part as a fraction, then the way around a rectangle
 * and the squares in it. The same [Random] gives the same questions in both languages. Pure: ShapesTest.
 */
object Shapes {
    const val ROUND = 6
    val STEPS = listOf(
        GameStep("name", "🔷", "आकृति पहचानो", "Name the shape"),
        GameStep("count", "🔢", "भुजाएँ और कोने", "Sides and corners"),
        GameStep("part", "🍕", "कितना हिस्सा?", "What part?"),
        GameStep("around", "📐", "घेरा और जगह", "Around and inside"))
    fun step(id: String?) = STEPS.firstOrNull { it.id == id }

    /** [sides] is 0 for the round ones; [seen] is what it looks like, without its name; [unlike] are safe wrong names (a square is a rectangle too). */
    enum class Shape(val sides: Int, val hi: String, val en: String, val seenHi: String, val seenEn: String, val whyHi: String, val whyEn: String, private vararg val not: String) {
        CIRCLE(0, "वृत्त", "circle", "एक गोल आकृति", "a round shape", "वृत्त गोल होता है, उसमें कोई कोना नहीं होता।", "A circle is round and has no corners.", "OVAL", "SQUARE"),
        OVAL(0, "अंडाकार", "oval", "अंडे जैसी आकृति", "a shape like an egg", "अंडाकार अंडे जैसा लंबा गोल होता है।", "An oval is a long round shape, like an egg.", "CIRCLE", "RECTANGLE"),
        TRIANGLE(3, "त्रिभुज", "triangle", "तीन भुजाओं वाली आकृति", "a shape with three sides", "त्रिभुज में 3 भुजाएँ और 3 कोने होते हैं।", "A triangle has 3 sides and 3 corners.", "SQUARE", "PENTAGON"),
        SQUARE(4, "वर्ग", "square", "चार बराबर भुजाएँ, चारों कोने सीधे", "four equal sides and four right angles", "वर्ग की चारों भुजाएँ बराबर और चारों कोने सीधे होते हैं।", "All four sides of a square are equal, and its corners are right angles.", "TRIANGLE", "CIRCLE"),
        RECTANGLE(4, "आयत", "rectangle", "दो लंबी और दो छोटी भुजाएँ, चारों कोने सीधे", "two long and two short sides, four right angles", "आयत की आमने सामने की भुजाएँ बराबर और चारों कोने सीधे होते हैं।", "The opposite sides of a rectangle are equal, and its corners are right angles.", "SQUARE", "TRIANGLE"),
        RHOMBUS(4, "समचतुर्भुज", "rhombus", "चार बराबर भुजाएँ, पर कोने तिरछे", "four equal sides, but slanting corners", "समचतुर्भुज की चारों भुजाएँ बराबर होती हैं, पर कोने सीधे नहीं होते।", "All four sides of a rhombus are equal, but its corners are not right angles.", "RECTANGLE", "HEXAGON"),
        PENTAGON(5, "पंचभुज", "pentagon", "पाँच भुजाओं वाली आकृति", "a shape with five sides", "पंचभुज में 5 भुजाएँ और 5 कोने होते हैं।", "A pentagon has 5 sides and 5 corners.", "HEXAGON", "SQUARE"),
        HEXAGON(6, "षट्भुज", "hexagon", "छह भुजाओं वाली आकृति", "a shape with six sides", "षट्भुज में 6 भुजाएँ और 6 कोने होते हैं।", "A hexagon has 6 sides and 6 corners.", "PENTAGON", "CIRCLE");
        val unlike get() = not.map(::valueOf)
        fun name(lang: String) = tr(lang, en, hi)
    }

    /** What is drawn above the question; [words] is the same for TalkBack. */
    sealed interface Look { fun words(lang: String): String }
    class Figure(val shape: Shape, private val named: Boolean) : Look { override fun words(lang: String) = if (named) shape.name(lang) else tr(lang, shape.seenEn, shape.seenHi) }
    class Part(val of: Int, val coloured: Int, val round: Boolean) : Look { override fun words(lang: String) = tr(lang, "$of equal parts, $coloured of them coloured", "$of बराबर हिस्से, $coloured रंगे हुए") }
    class Grid(val long: Int, val wide: Int) : Look { override fun words(lang: String) = tr(lang, "A rectangle, $long squares long and $wide squares wide", "आयत, $long खाने लंबा और $wide खाने चौड़ा") }
    class Task(val item: LevelCheck.Item, val why: String, val look: Look? = null)

    private fun item(id: String, s: GameStep, q: String, answer: String, wrong: List<String>, r: Random) = LevelCheck.Item("shape:$id", 0, s.en, s.hi, q, q, (wrong + answer).shuffled(r), answer)

    private fun nameTask(s: GameStep, r: Random, lang: String) = Shape.entries.random(r).let { f ->
        Task(item(f.name, s, tr(lang, "What is this shape called?", "इस आकृति का नाम क्या है?"), f.name(lang), f.unlike.map { it.name(lang) }, r), tr(lang, f.whyEn, f.whyHi), Figure(f, named = false)) }

    /** [kind] 0: how many sides, 1: how many corners (none in a circle), 2: which one has so many sides. */
    private fun countTask(s: GameStep, kind: Int, r: Random, lang: String): Task {
        val angled = Shape.entries.filter { it.sides > 0 }
        if (kind == 2) {
            val f = listOf(Shape.TRIANGLE, Shape.SQUARE, Shape.PENTAGON, Shape.HEXAGON).random(r)
            return Task(item("which:${f.sides}", s, tr(lang, "Which shape has ${f.sides} sides?", "किस आकृति में ${f.sides} भुजाएँ होती हैं?"), f.name(lang),
                angled.filter { it.sides != f.sides }.shuffled(r).take(2).map { it.name(lang) }, r), tr(lang, "A ${f.en} has ${f.sides} sides.", "${f.hi} में ${f.sides} भुजाएँ होती हैं।"))
        }
        val f = (if (kind == 0) angled else angled + Shape.CIRCLE).random(r); val n = f.sides
        val q = if (kind == 0) tr(lang, "How many sides does this shape have?", "इस आकृति में कितनी भुजाएँ हैं?") else tr(lang, "How many corners does this shape have?", "इस आकृति में कितने कोने हैं?")
        val why = when { n == 0 -> tr(lang, f.whyEn, f.whyHi); kind == 0 -> tr(lang, "Count each straight line: $n sides.", "एक एक सीधी रेखा गिनो: $n भुजाएँ।")
            else -> tr(lang, "Two sides meet at each corner: $n corners.", "जहाँ दो भुजाएँ मिलती हैं, वहाँ कोना है: $n कोने।") }
        return Task(item("$kind:${f.name}", s, q, "$n", if (n == 0) listOf("1", "4") else listOf("${n - 1}", "${n + 1}"), r), why, Figure(f, named = true))
    }

    private fun same(a: Pair<Int, Int>, b: Pair<Int, Int>) = a.first * b.second == b.first * a.second
    /** [kind] 0: the coloured part of a circle, 1: of a bar, 2: the part left without colour. */
    private fun partTask(s: GameStep, kind: Int, r: Random, lang: String): Task {
        var of: Int; var on: Int
        do { of = 3 + r.nextInt(6); on = 1 + r.nextInt(of - 1) } while (on * 2 == of)
        val left = of - on; val right = (if (kind == 2) left else on) to of
        // the usual mistakes first: the other part, then the two parts over each other
        val wrong = ArrayList<Pair<Int, Int>>()
        for (w in listOf((of - right.first) to of, minOf(on, left) to maxOf(on, left), right.first to of + 1, 1 to of + 2)) if (wrong.size < 2 && (wrong + right).none { same(it, w) }) wrong += w
        fun Pair<Int, Int>.text() = "$first/$second"
        return Task(item("$kind:$on/$of", s, if (kind == 2) tr(lang, "What part is not coloured?", "कितना हिस्सा नहीं रंगा है?") else tr(lang, "What part is coloured?", "कितना हिस्सा रंगा है?"), right.text(), wrong.map { it.text() }, r),
            tr(lang, "There are $of equal parts, and ${right.first} ${if (right.first == 1) "is" else "are"} ${if (kind == 2) "not " else ""}coloured: ${right.text()}.", "कुल $of बराबर हिस्से हैं, ${right.first} ${if (kind == 2) "बिना रंग के" else "रंगे हुए"}: ${right.text()}।"), Part(of, on, kind == 0 || kind == 2 && r.nextBoolean()))
    }

    /** [kind] 0: the way around, on squared paper, 1: the squares inside, 2: a field in metres, either of the two, without a picture. */
    private fun aroundTask(s: GameStep, kind: Int, r: Random, lang: String): Task {
        val story = kind == 2; var l: Int; var w: Int
        do { w = 2 + r.nextInt(if (story) 8 else 3); l = w + 1 + r.nextInt(if (story) 6 else 4) } while (l * w == 2 * (l + w))
        val around = 2 * (l + w); val inside = l * w; val fence = if (story) r.nextBoolean() else kind == 0
        val q = when { story && fence -> tr(lang, "A field is $l metres long and $w metres wide. How many metres of wire go around it once?", "एक खेत $l मीटर लंबा और $w मीटर चौड़ा है। उसके चारों ओर एक बार तार लगाने में कितने मीटर तार लगेगा?")
            story -> tr(lang, "A floor is $l metres long and $w metres wide. How many tiles of 1 square metre cover it?", "एक फ़र्श $l मीटर लंबा और $w मीटर चौड़ा है। उस पर 1 वर्ग मीटर की कितनी टाइलें लगेंगी?")
            fence -> tr(lang, "Each square is 1 centimetre long. How many centimetres is it all around the rectangle?", "हर खाना 1 सेंटीमीटर का है। आयत का पूरा घेरा कितने सेंटीमीटर है?")
            else -> tr(lang, "How many squares are there inside the rectangle?", "आयत के अंदर कुल कितने खाने हैं?") }
        return Task(item("$kind:$fence:$l:$w", s, q, "${if (fence) around else inside}", listOf("${if (fence) inside else around}", "${l + w}"), r),
            if (fence) tr(lang, "Add all four sides: $l + $w + $l + $w = $around. This is the perimeter.", "चारों भुजाएँ जोड़ो: $l + $w + $l + $w = $around। इसे परिमाप कहते हैं।")
            else tr(lang, "$w rows of $l: $l × $w = $inside. This is the area.", "$l की $w कतारें: $l × $w = $inside। इसे क्षेत्रफल कहते हैं।"), if (story) null else Grid(l, w))
    }

    /** [ROUND] different questions, every kind of the step among them. */
    fun round(s: GameStep, r: Random, lang: String): List<Task> {
        val out = ArrayList<Task>()
        for (k in List(ROUND) { it % 3 }.shuffled(r)) {
            var t: Task
            do t = when (s.id) { "name" -> nameTask(s, r, lang); "count" -> countTask(s, k, r, lang); "part" -> partTask(s, k, r, lang); else -> aroundTask(s, k, r, lang) } while (out.any { it.item.id == t.item.id })
            out += t
        }
        return out
    }
}
