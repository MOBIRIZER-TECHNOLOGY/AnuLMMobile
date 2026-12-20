package ai.anulm.mobile

import kotlin.random.Random

/**
 * "इमला": अनु says words of the child's reading step, the child writes them in the notebook and then compares with the right
 * spelling. The words marked wrong come first the next time (WeakWords.kt). Pure: DictationTest.
 */
object Dictation {
    const val COUNT = 6
    fun round(words: List<ReadBasics.Item>, weak: List<String>, r: Random = Random.Default): List<ReadBasics.Item> = WeakWords.round(words, weak, COUNT, r) { it.answer }
}
