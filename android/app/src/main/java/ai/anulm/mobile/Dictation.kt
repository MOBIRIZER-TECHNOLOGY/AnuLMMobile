package ai.anulm.mobile

import kotlin.random.Random

/**
 * "इमला": अनु says words of the child's reading step, the child writes them in the notebook and then compares with the right
 * spelling. The words marked wrong come first the next time, until they are right. Pure apart from [Store]: DictationTest.
 */
object Dictation {
    const val COUNT = 6
    /** At most this many of the words missed before: the rest are fresh, so a round is never only failures. */
    private const val AGAIN = 3

    fun round(words: List<ReadBasics.Item>, weak: List<String>, r: Random = Random.Default): List<ReadBasics.Item> {
        val again = weak.mapNotNull { w -> words.firstOrNull { it.answer == w } }.take(AGAIN)
        return again + words.filter { w -> w.answer !in weak }.distinctBy { it.answer }.shuffled(r).take(COUNT - again.size)
    }

    /** The words to come again: those missed now go to the end, those written right leave. */
    fun weak(before: List<String>, marks: Map<String, Boolean>): List<String> = before.filter { it !in marks } + marks.filterValues { !it }.keys

    class Store(private val kv: KeyValue, of: String) {
        private val key = "dictation_$of"
        var weak: List<String> get() = kv.getString(key).orEmpty().split('|').filter { it.isNotBlank() }; set(v) = kv.putString(key, v.joinToString("|"))
    }
}
