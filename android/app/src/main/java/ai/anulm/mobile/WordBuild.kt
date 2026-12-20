package ai.anulm.mobile

import kotlin.random.Random

/**
 * "शब्द बनाओ": अनु says a word and the child builds it from tiles, letters in English ("c a t") and whole written letters in
 * Hindi ("कि ता ब"), with one or two tiles too many. The words are those of the reading steps ([ReadBasics]). Pure: WordBuildTest.
 */
object WordBuild {
    const val ROUND = 5
    /** Wrong tries after which the word is shown. */
    const val TRIES = 3

    /** [tiles] in the order shown; [word] is made of some of them. */
    class Puzzle(val item: ReadBasics.Item, val pieces: List<String>, val tiles: List<String>) { val word: String get() = item.answer }

    /** The parts a child writes one after another: a letter with its signs, joined letters together ("बि ल्ली"). */
    fun pieces(word: String): List<String> {
        val out = ArrayList<String>()
        for (c in word) {
            val sign = Character.getType(c).let { it == Character.NON_SPACING_MARK.toInt() || it == Character.COMBINING_SPACING_MARK.toInt() }
            if (out.isNotEmpty() && (sign || out.last().endsWith('्'))) out[out.lastIndex] += c else out += "$c"
        }
        return out
    }

    fun puzzle(item: ReadBasics.Item, r: Random = Random.Default): Puzzle {
        val p = pieces(item.answer)
        val extra = item.options.filter { it != item.answer }.flatMap(::pieces).distinct().filter { it !in p }.shuffled(r).take(2)
            .ifEmpty { (if (item.answer[0] in 'a'..'z') "ainst" else "कमरन").map { "$it" }.filter { it !in p }.shuffled(r).take(1) }   // "floor" has no letter that "flower" has not
        var tiles = (p + extra).shuffled(r)
        while (tiles.take(p.size) == p) tiles = (p + extra).shuffled(r)      // not solved as it lies there
        return Puzzle(item, p, tiles)
    }

    /** [ROUND] words of two pieces or more from the [steps] with words in them, up to the one after those [found] fine. */
    fun round(steps: List<ReadBasics.Step>, found: Int?, r: Random = Random.Default): List<Puzzle> {
        return words(steps, found).filter { pieces(it.answer).size >= 2 }.shuffled(r).take(ROUND).map { puzzle(it, r) }
    }

    /** The words a child who reads up to step [found] can write: those of the easiest step with words at least. */
    fun words(steps: List<ReadBasics.Step>, found: Int?): List<ReadBasics.Item> {
        val with = steps.filter { it.id !in setOf("letters", "sentences", "story") }
        return with.take((found ?: 0).coerceIn(1, with.size)).flatMap { it.items }
    }

    /** The places of [put] that hold the right piece. */
    fun right(p: Puzzle, put: List<String>): List<Boolean> = put.mapIndexed { i, t -> p.pieces.getOrNull(i) == t }
}
