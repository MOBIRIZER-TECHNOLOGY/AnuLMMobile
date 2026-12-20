package ai.anulm.mobile

import kotlin.random.Random

/** "दुकान": the child pays the exact price with notes and coins, then says how much comes back from a bigger note. Pure: ShopTest. */
object Shop {
    const val PAYS = 3
    const val CHANGES = 4
    val MONEY = listOf(100, 50, 20, 10, 5, 2, 1)

    /** [cost]: what such a thing may cost in a shop near home. */
    class Goods(val emoji: String, val name: Games.Two, val cost: IntRange)
    private fun goods(emoji: String, hi: String, en: String, cost: IntRange) = Goods(emoji, Games.Two(hi, en), cost)
    private val GOODS = listOf(goods("📒", "कॉपी", "Notebook", 21..79), goods("✏️", "पेंसिल", "Pencils", 6..38), goods("🍎", "सेब", "Apples", 41..179), goods("🍌", "केले", "Bananas", 22..68),
        goods("🥛", "दूध", "Milk", 26..72), goods("⚽", "गेंद", "Ball", 61..198), goods("🎨", "रंग", "Colours", 33..159), goods("🍞", "ब्रेड", "Bread", 24..57), goods("☂️", "छाता", "Umbrella", 121..199), goods("🧼", "साबुन", "Soap", 12..66))

    /** Something for [price]; [note] is what is paid with, when the question is what comes back. */
    class Buy(val goods: Goods, val price: Int, val note: Int)

    /** Prices up to 50 till Class 3, up to 200 above; no thing and no price twice. */
    fun round(classNo: Int, r: Random = Random.Default): List<Buy> {
        val top = if (classNo <= 3) 49 else 199
        val out = ArrayList<Buy>()
        for (g in GOODS.filter { it.cost.first < top }.shuffled(r).take(PAYS + CHANGES)) {
            val p = (g.cost.first..minOf(g.cost.last, top)).filter { it % 10 != 0 && out.none { b -> b.price == it } }.random(r)
            out += Buy(g, p, listOf(10, 20, 50, 100, 200).first { it > p })
        }
        return out
    }

    /** "₹5 more is needed", null when [given] is the price. */
    fun off(price: Int, given: Int, hi: Boolean): String? = when {
        given == price -> null
        given < price -> if (hi) "अभी ${price - given} रुपये कम हैं।" else "${price - given} rupees more are needed."
        else -> if (hi) "${given - price} रुपये ज़्यादा हो गए।" else "That is ${given - price} rupees too many."
    }

    /** What comes back; the wrong choices are the usual slips: ten too many (the carry forgotten) and one or two off. */
    fun change(b: Buy, r: Random = Random.Default): LevelCheck.Item {
        val a = b.note - b.price
        val wrong = (listOf(a + 10) + listOf(a - 1, a + 1, a + 2, a - 10).shuffled(r)).filter { it in 1 until b.note && it != a }.take(2)
        return LevelCheck.Item("shop:${b.note}-${b.price}", 0, "Change", "बाकी पैसे", "${b.goods.name.en}: ₹${b.price}. You gave ₹${b.note}. How much comes back?",
            "${b.goods.name.hi}: ₹${b.price}। तुमने ₹${b.note} दिए। कितने वापस मिलेंगे?", (wrong + a).shuffled(r).map { "₹$it" }, "₹$a")
    }

    private val RUPEES = Regex("""\s(?:र[ुू]प|rupee|rs\b).*""", RegexOption.IGNORE_CASE)
    /** The choice of [q] that was said. In "तेरह रुपये वापस मिलेंगे" the ear makes out the number far more often than alone (97 and 44
     *  of 99, 20 Dec 2026); the number is what stands before the rupees. */
    fun heard(q: LevelCheck.Item, said: String): String? = LevelCheck.heard(q, said.trim().replace(RUPEES, ""))

    /** Counting up, as a shopkeeper does: 37 to 40, then 40 to 50. */
    fun why(b: Buy, hi: Boolean): String {
        val ten = (b.price + 9) / 10 * 10; val a = b.note - b.price
        val steps = if (ten == b.note) (if (hi) "${b.price} में $a जोड़ो तो ${b.note}" else "${b.price} and $a make ${b.note}")
            else if (hi) "${b.price} में ${ten - b.price} जोड़ो तो $ten, फिर ${b.note - ten} जोड़ो तो ${b.note}" else "${b.price} and ${ten - b.price} make $ten, then ${b.note - ten} more make ${b.note}"
        return if (hi) "$steps। वापस $a रुपये।" else "$steps. $a rupees come back."
    }
}
