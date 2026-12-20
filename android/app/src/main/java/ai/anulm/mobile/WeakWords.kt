package ai.anulm.mobile

import kotlin.random.Random

/** What the child missed comes first the next time, until it is right: for the dictation, the word games and the practice questions. Pure: WeakWordsTest. */
object WeakWords {
    /** At most this many of the ones missed before: the rest are fresh, so a round is never only failures. */
    const val AGAIN = 3

    /** [count] different ones of [all]: some [weak] ones first, then fresh ones; more weak ones only when the fresh run out. */
    fun <T> round(all: List<T>, weak: List<String>, count: Int, r: Random, key: (T) -> String): List<T> {
        val missed = weak.mapNotNull { w -> all.firstOrNull { key(it) == w } }
        return (missed.take(AGAIN) + all.filter { key(it) !in weak }.distinctBy(key).shuffled(r) + missed.drop(AGAIN)).take(count)
    }

    /** Those to come again: the ones missed now go to the end, the ones got right leave. */
    fun <T> after(before: List<T>, marks: Map<T, Boolean>): List<T> = before.filter { it !in marks } + marks.filterValues { !it }.keys

    class Store(private val kv: KeyValue, private val key: String) {
        val weak: List<String> get() = kv.getString(key).orEmpty().split('|').filter { it.isNotBlank() }
        fun mark(marks: Map<String, Boolean>) = kv.putString(key, after(weak, marks).joinToString("|"))
    }
}
