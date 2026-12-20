package ai.anulm.mobile

import kotlin.random.Random

/**
 * "नाप-तौल": which unit fits, changing units (with पाव, आधा, सवा, डेढ़, ढाई as said in the shop), then reading a ruler and a
 * jug. The same [Random] gives the same questions in both languages. Pure: MeasureTest.
 */
object Measure {
    const val ROUND = 6
    val STEPS = listOf(
        GameStep("unit", "🤔", "कौन सी इकाई?", "Which unit?"),
        GameStep("change", "🔄", "इकाई बदलो", "Change the unit"),
        GameStep("read", "📏", "स्केल और जग पढ़ो", "Read the ruler and the jug"))
    fun step(id: String?) = STEPS.firstOrNull { it.id == id }

    private enum class U(val hi: String, val en: String, val whyHi: String, val whyEn: String) {
        CM("सेंटीमीटर", "centimetres", "छोटी लंबाई सेंटीमीटर में नापते हैं।", "A short length is measured in centimetres."),
        M("मीटर", "metres", "लंबाई और ऊँचाई मीटर में नापते हैं।", "Length and height are measured in metres."),
        KM("किलोमीटर", "kilometres", "लंबी दूरी किलोमीटर में नापते हैं।", "A long way is measured in kilometres."),
        G("ग्राम", "grams", "हल्की चीज़ का वज़न ग्राम में लेते हैं।", "A light thing is weighed in grams."),
        KG("किलोग्राम", "kilograms", "वज़न किलोग्राम में लेते हैं।", "Weight is measured in kilograms."),
        ML("मिलीलीटर", "millilitres", "थोड़ा सा पानी या दवा मिलीलीटर में नापते हैं।", "A little water or medicine is measured in millilitres."),
        L("लीटर", "litres", "पानी और दूध लीटर में नापते हैं।", "Water and milk are measured in litres.");
        fun name(lang: String) = tr(lang, en, hi)
    }
    private class Thing(val hi: String, val en: String, val unit: U, vararg val wrong: U)
    private val THINGS = listOf(
        Thing("पेंसिल की लंबाई", "the length of a pencil", U.CM, U.KM, U.KG), Thing("उँगली की लंबाई", "the length of a finger", U.CM, U.KM, U.L),
        Thing("कमरे की लंबाई", "the length of a room", U.M, U.KM, U.KG), Thing("पेड़ की ऊँचाई", "the height of a tree", U.M, U.KM, U.L), Thing("कुर्ते के कपड़े की लंबाई", "the length of cloth for a shirt", U.M, U.KG, U.L),
        Thing("दो शहरों के बीच की दूरी", "the way between two cities", U.KM, U.CM, U.KG), Thing("रेल के लंबे सफ़र की दूरी", "a long train journey", U.KM, U.CM, U.L),
        Thing("अंगूठी का वज़न", "the weight of a ring", U.G, U.KM, U.L), Thing("एक बिस्कुट का वज़न", "the weight of one biscuit", U.G, U.KG, U.M),
        Thing("चावल की बोरी का वज़न", "the weight of a sack of rice", U.KG, U.ML, U.M), Thing("तुम्हारे शरीर का वज़न", "your own weight", U.KG, U.G, U.KM), Thing("तरबूज़ का वज़न", "the weight of a watermelon", U.KG, U.KM, U.L),
        Thing("खाँसी की दवा की एक चम्मच", "one spoon of cough medicine", U.ML, U.L, U.KM), Thing("आँख में डालने की दवा", "eye drops", U.ML, U.KG, U.M),
        Thing("बाल्टी का पानी", "the water in a bucket", U.L, U.CM, U.KM), Thing("परिवार का एक दिन का दूध", "the milk a family drinks in a day", U.L, U.KM, U.M))

    private val CHANGE = listOf(Triple(U.M, U.CM, 100), Triple(U.KM, U.M, 1000), Triple(U.KG, U.G, 1000), Triple(U.L, U.ML, 1000))
    /** As said in the shop: the part of 1000 grams, with the two usual mistakes. */
    private class Part(val hi: String, val en: String, val of1000: Int, vararg val wrong: Int)
    private val PARTS = listOf(Part("पाव", "a quarter of a", 250, 500, 125), Part("आधा", "half a", 500, 250, 50), Part("पौन", "three quarters of a", 750, 250, 1250), Part("सवा", "one and a quarter", 1250, 1500, 750),
        Part("डेढ़", "one and a half", 1500, 500, 2500), Part("ढाई", "two and a half", 2500, 1500, 250))

    /** What is drawn above the question: a pencil on the ruler [from]..[to] cm, or a jug ([jug]) filled to [to] ml. */
    class Look(val from: Int, val to: Int, val jug: Boolean) {
        fun words(lang: String) = if (jug) tr(lang, "A jug, the water stands at $to", "जग, पानी $to के निशान तक") else tr(lang, "A pencil on a ruler, from $from to $to", "स्केल पर पेंसिल, $from से $to तक")
    }
    class Task(val item: LevelCheck.Item, val why: String, val look: Look? = null)

    private fun item(id: String, s: GameStep, q: String, answer: String, wrong: List<String>, r: Random) = LevelCheck.Item("measure:$id", 0, s.en, s.hi, q, q, (wrong + answer).shuffled(r), answer)

    private fun unitTask(s: GameStep, r: Random, lang: String): Task {
        val i = r.nextInt(THINGS.size); val t = THINGS[i]
        return Task(item("$i", s, tr(lang, "Which unit fits ${t.en}?", "${t.hi}: कौन सी इकाई ठीक है?"), t.unit.name(lang), t.wrong.map { it.name(lang) }, r), tr(lang, t.unit.whyEn, t.unit.whyHi))
    }

    /** [kind] 0: to the smaller unit, 1: back to the bigger one, 2: पाव, डेढ़ … */
    private fun changeTask(s: GameStep, kind: Int, r: Random, lang: String): Task {
        if (kind == 2) {
            val p = PARTS.random(r); val (big, small) = listOf(U.KG to U.G, U.L to U.ML).random(r)
            val one = big.en.removeSuffix("s") + if (p.of1000 > 1000) "s" else ""
            return Task(item("${p.of1000}:$big", s, tr(lang, "How many ${small.en} are in ${p.en} $one?", "${p.hi} ${big.hi} में कितने ${small.hi} होते हैं?"), "${p.of1000}", p.wrong.map { "$it" }, r),
                tr(lang, "One ${big.en.removeSuffix("s")} is 1000 ${small.en}, so it is ${p.of1000}.", "1 ${big.hi} में 1000 ${small.hi}, इसलिए ${p.hi} ${big.hi} में ${p.of1000}।"))
        }
        val (big, small, f) = CHANGE.random(r); val n = 2 + r.nextInt(8); val one = tr(lang, "1 ${big.en.removeSuffix("s")} = $f ${small.en}", "1 ${big.hi} = $f ${small.hi}")
        return if (kind == 0) Task(item("$n$big", s, tr(lang, "How many ${small.en} are in $n ${big.en}?", "$n ${big.hi} में कितने ${small.hi} होते हैं?"), "${n * f}", listOf("${n * f / 10}", if (f == 100) "${n * f * 10}" else "$n"), r),
                "$one, $n × $f = ${n * f}" + tr(lang, ".", "।"))
            else Task(item("$big$n", s, tr(lang, "${n * f} ${small.en} is how many ${big.en}?", "${n * f} ${small.hi} में कितने ${big.hi} होते हैं?"), "$n", listOf("${n * 10}", "${n * 100}"), r),
                "$one, ${n * f} ÷ $f = $n" + tr(lang, ".", "।"))
    }

    /** [kind] 0: a pencil from 0, 1: from another mark (the end mark alone is the usual mistake), 2: the jug. */
    private fun readTask(s: GameStep, kind: Int, r: Random, lang: String): Task {
        if (kind == 2) {
            val at = 100 * (1 + r.nextInt(9)); val look = Look(0, at, true)
            return Task(item("jug:$at", s, tr(lang, "How many millilitres of water are in the jug?", "जग में कितने मिलीलीटर पानी है?"), "$at", listOf("${at + 100}", if (at == 100) "300" else "${at - 100}"), r),
                if (at % 200 == 0) tr(lang, "The water stands at the mark $at.", "पानी $at के निशान तक है।") else tr(lang, "The water stands halfway between ${at - 100} and ${at + 100}: $at.", "पानी ${at - 100} और ${at + 100} के बीच में है: $at।"), look)
        }
        val from = if (kind == 0) 0 else 1 + r.nextInt(4); val long = 3 + r.nextInt(4); val to = from + long
        return Task(item("ruler:$from:$to", s, tr(lang, "How many centimetres long is the pencil?", "पेंसिल कितने सेंटीमीटर लंबी है?"), "$long", listOf("${long + 1}", if (from > 1) "$to" else "${long - 1}"), r),
            tr(lang, "From $from to $to: ", "$from से $to तक: ") + (if (from > 0) "$to - $from = $long" else "$long") + tr(lang, " centimetres.", " सेंटीमीटर।"), Look(from, to, false))
    }

    /** [ROUND] different questions, every kind of the step among them. */
    fun round(s: GameStep, r: Random, lang: String): List<Task> {
        val out = ArrayList<Task>()
        for (k in List(ROUND) { it % 3 }.shuffled(r)) {
            var t: Task
            do t = when (s.id) { "unit" -> unitTask(s, r, lang); "change" -> changeTask(s, k, r, lang); else -> readTask(s, k, r, lang) } while (out.any { it.item.id == t.item.id })
            out += t
        }
        return out
    }
}
