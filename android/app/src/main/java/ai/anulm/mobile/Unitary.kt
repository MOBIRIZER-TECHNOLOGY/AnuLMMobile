package ai.anulm.mobile

/**
 * "One of a thing has N; how much do M of it have?" (the unitary method, class 4-6): "एक कलम 8 रुपये की है। 6 कलम कितने की?",
 * "एक गाड़ी 1 घंटे में 40 किलोमीटर चलती है, 5 घंटे में कितना?", "One box has 12 pencils. How many in 5 boxes?". Worked out in code:
 * the model said 40 − 4 for the car (OPPO, 22 Dec). Only when "one W" and "M W" name the same thing (the same first letters) and
 * exactly one other number is given; anything else is left to the rest of the app. Pure, so UnitaryTest runs it on the PC.
 */
object Unitary {
    private val WORD = Regex("""[\p{L}\p{M}]+|\d+(?:\.\d+)?""")
    private val ONE = setOf("एक", "1", "one", "a", "an", "per", "प्रति", "हर")
    private val ASKS = Regex("""कितन|how (many|much)|what (is|will)""", RegexOption.IGNORE_CASE)

    private fun stem(w: String) = w.lowercase().let { if (it.length > 3) it.take(3) else it }

    /** The answer with its one line of working, ending in the result; or null. [q] may have number words ("पांच"). */
    fun solve(q: String, hi: Boolean): String? {
        val t = HeardSum.digits(q)
        if (!ASKS.containsMatchIn(t)) return null
        val w = WORD.findAll(t).map { it.value }.toList()
        val nums = w.withIndex().filter { it.value.first().isDigit() }
        // "one W" (or "1 W"), then "M W" later with the same W, and one more number: the amount for one
        for (i in 0 until w.size - 1) {
            if (w[i].lowercase() !in ONE || w[i + 1].first().isDigit()) continue
            val unit = stem(w[i + 1])
            val many = nums.firstOrNull { (j, v) -> j > i + 1 && v != "1" && j + 1 < w.size && stem(w[j + 1]) == unit } ?: continue
            val rest = nums.filter { it.index != many.index && it.index != i }
            val per = rest.singleOrNull() ?: continue
            val m = many.value.toDouble(); val n = per.value.toDouble()
            val r = n * m
            val res = if (r == Math.rint(r)) r.toLong().toString() else "%.2f".format(r).trimEnd('0').trimEnd('.')
            val after = w.getOrNull(per.index + 1)?.takeIf { !it.first().isDigit() && it.lowercase() !in setOf("और", "and") }.orEmpty()
            return if (hi) "1 ${w[i + 1]} में ${per.value} $after, तो ${many.value} ${w[many.index + 1]} में ${per.value} × ${many.value} = $res".replace("  ", " ")
                else "1 ${w[i + 1]}: ${per.value} $after, so ${many.value} ${w[many.index + 1]}: ${per.value} × ${many.value} = $res".replace("  ", " ")
        }
        return null
    }
}
