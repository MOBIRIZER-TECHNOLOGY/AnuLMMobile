package ai.anulm.mobile

import kotlin.random.Random
import org.json.JSONObject

/**
 * "पढ़ना सीखो": reading taught from where the child is. Hindi in six steps: letters, matras, easy words, words with joined
 * letters, sentences, short stories; English in five: letters, short words, longer words, sentences, stories (assets/read_basics_<hi|en>_v1.json,
 * our own). Before the sentences अनु says it and the child taps how it is written; in the last two steps the child reads by
 * themselves and answers. A short check finds the step to start at.
 * No download and no microphone. Pure apart from [Store]: ReadBasicsTest.
 */
object ReadBasics {
    const val ROUND = 5
    const val PASS = 4
    /** Right answers that pass a step in the check; one miss fails it. */
    const val CHECK = 2

    /** [say] is spoken; [text] is for the child to read, never spoken before the answer. */
    data class Item(val say: String, val text: String, val emoji: String, val options: List<String>, val answer: String)
    class Step(val id: String, val hi: String, val en: String, val emoji: String, val items: List<Item>)

    fun parse(json: String): List<Step> {
        val a = JSONObject(json).getJSONArray("steps")
        return (0 until a.length()).map { i -> a.getJSONObject(i).let { s ->
            val items = s.getJSONArray("items")
            Step(s.getString("id"), s.getString("hi"), s.getString("en"), s.getString("emoji"), (0 until items.length()).map { k -> items.getJSONObject(k).let { o ->
                val w = o.getJSONArray("wrong"); val ans = o.getString("answer")
                Item(o.getString("say"), o.optString("text"), o.optString("emoji"), listOf(ans) + (0 until w.length()).map(w::getString), ans) } }) } }
    }
    fun load(ctx: android.content.Context, of: String): List<Step> = parse(ctx.assets.open("read_basics_${of}_v1.json").bufferedReader().readText())

    /** What is spoken for [q] in the language [of]. A word alone is half a second of sound and easily misheard: in a short
     *  sentence the app's own ear got 47 of 84 words, alone 13 (20 Dec 2026). */
    fun cue(q: Item, of: String): String = if (' ' in q.say) q.say else if (of == "hi") "यह शब्द है: ${q.say}।" else "The word is ${q.say}."

    /** [n] different items of [s] in a new order, their choices shuffled. */
    fun round(s: Step, r: Random = Random.Default, n: Int = ROUND): List<Item> = s.items.shuffled(r).take(n).map { it.copy(options = it.options.shuffled(r)) }

    /** The check: it begins in the middle, goes up a step after [CHECK] right and down after a miss. [low] steps are known to be
     *  fine, [high] is the first one known not to be. */
    data class Check(val low: Int, val high: Int, val at: Int, val right: Int = 0) {
        val done: Boolean get() = low == high
        /** How many steps the child can read. */
        val found: Int get() = low
    }
    fun check(steps: Int) = Check(0, steps, steps / 2)
    fun answer(c: Check, ok: Boolean): Check {
        if (ok && c.right + 1 < CHECK) return c.copy(right = c.right + 1)
        val low = if (ok) c.at + 1 else c.low; val high = if (ok) c.high else c.at
        return Check(low, high, if (ok) low else (high - 1).coerceAtLeast(low))
    }

    /** Kept for each language [of], "hi" or "en". */
    class Store(private val kv: KeyValue, of: String) {
        private val foundKey = "read_basics_found_$of"; private val passedKey = "read_basics_passed_$of"
        /** Steps passed in the check; null before it. */
        var found: Int? get() = kv.getString(foundKey)?.toIntOrNull(); set(v) = kv.putString(foundKey, v?.toString())
        fun passed(): Set<String> = kv.getString(passedKey).orEmpty().split(',').filter { it.isNotBlank() }.toSet()
        fun pass(id: String) = kv.putString(passedKey, (passed() + id).joinToString(","))
        fun clear() { found = null; kv.putString(passedKey, null) }
    }
}
