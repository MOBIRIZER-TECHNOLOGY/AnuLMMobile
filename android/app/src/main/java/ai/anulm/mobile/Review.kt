package ai.anulm.mobile

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * When to see a skill again: spaced repetition with FSRS-5 (the open Free Spaced Repetition Scheduler, default
 * parameters), step 4 of the engagement research's build plan. [Mastery] says how well a skill is known; this says
 * when it is due, so what was learned comes back just before it would be forgotten.
 *
 * One card per skill id (the same ids as [Mastery]: "class6_science:c6sci_hi_02_01", "words:family"). The grade
 * comes from what the child did, never from a button they press:
 *  - [Grade.AGAIN] wrong,
 *  - [Grade.HARD]  right after a hint, or slowly,
 *  - [Grade.GOOD]  right,
 *  - [Grade.EASY]  right and quick.
 *
 * Target retention 0.9: the next review falls when the chance of still knowing it has dropped to 90%. Intervals are in
 * whole days, at least 1. Pure apart from [Store], so ReviewTest runs it on the PC. Kept on the phone only.
 */
object Review {
    enum class Grade(val n: Int) { AGAIN(1), HARD(2), GOOD(3), EASY(4) }

    /** FSRS-5 default weights (open-spaced-repetition/fsrs4anki, 2024). */
    private val W = doubleArrayOf(
        0.40255, 1.18385, 3.173, 15.69105, 7.1949, 0.5345, 1.4604, 0.0046, 1.54575, 0.1192,
        1.01925, 1.9395, 0.11, 0.29605, 2.2698, 0.2315, 2.9898, 0.51655, 0.6621)
    private const val DECAY = -0.5
    private const val FACTOR = 19.0 / 81.0          // so that R(S, S) = 0.9
    const val RETENTION = 0.9
    const val MAX_DAYS = 365
    /** At most this many reviews a day, so a long break does not come back as a wall of old questions. */
    const val DAILY_LIMIT = 10

    /** A skill's memory: [stability] in days, [difficulty] 1..10, the [due] and [last] epoch days; [chapter] is the
     *  chapter a lesson skill belongs to (0 for a word topic), so today's plan can open it for review. */
    data class Card(val stability: Double, val difficulty: Double, val due: Long, val last: Long, val reps: Int = 1, val lapses: Int = 0,
                    val chapter: Int = 0)

    /** The grade for an answer: wrong, or right with or without help, quick or slow. */
    fun grade(right: Boolean, hinted: Boolean = false, seconds: Int? = null, quickUnder: Int = 8, slowOver: Int = 45): Grade = when {
        !right -> Grade.AGAIN
        hinted || (seconds != null && seconds > slowOver) -> Grade.HARD
        seconds != null && seconds <= quickUnder -> Grade.EASY
        else -> Grade.GOOD
    }

    /** The chance of still knowing it [days] after the last review. */
    fun retrievability(days: Double, stability: Double): Double = (1 + FACTOR * days / stability).pow(DECAY)

    /** Days until retrievability falls to [RETENTION] (equals the stability at 0.9), 1..[MAX_DAYS]. */
    fun interval(stability: Double, retention: Double = RETENTION): Int =
        (stability / FACTOR * (retention.pow(1 / DECAY) - 1)).let { Math.round(it).toInt().coerceIn(1, MAX_DAYS) }

    private fun initDifficulty(g: Grade) = (W[4] - exp(W[5] * (g.n - 1)) + 1).coerceIn(1.0, 10.0)

    /** The card after one answer on [today]; [c] null is the skill's first answer. */
    fun next(c: Card?, g: Grade, today: Long): Card {
        if (c == null) {
            val s = W[g.n - 1]
            return Card(s, initDifficulty(g), if (g == Grade.AGAIN) today + 1 else today + interval(s), today, 1, if (g == Grade.AGAIN) 1 else 0)
        }
        val elapsed = max(0L, today - c.last).toDouble()
        // a second answer on the same day changes difficulty only: memory has not had time to decay
        val r = retrievability(elapsed, c.stability)
        val d0 = c.difficulty + (-W[6] * (g.n - 3)) * (10 - c.difficulty) / 9
        val d = (W[7] * initDifficulty(Grade.EASY) + (1 - W[7]) * d0).coerceIn(1.0, 10.0)
        val s = when {
            elapsed < 1 -> c.stability * exp(W[17] * (g.n - 3 + W[18]))
            g == Grade.AGAIN -> min(c.stability, W[11] * c.difficulty.pow(-W[12]) * ((c.stability + 1).pow(W[13]) - 1) * exp(W[14] * (1 - r)))
            else -> {
                val hard = if (g == Grade.HARD) W[15] else 1.0
                val easy = if (g == Grade.EASY) W[16] else 1.0
                c.stability * (exp(W[8]) * (11 - c.difficulty) * c.stability.pow(-W[9]) * (exp(W[10] * (1 - r)) - 1) * hard * easy + 1)
            }
        }.coerceAtLeast(0.1)
        // wrong today: back tomorrow, whatever the stability says
        val due = if (g == Grade.AGAIN) today + 1 else today + interval(s)
        return Card(s, d, due, today, c.reps + 1, c.lapses + if (g == Grade.AGAIN) 1 else 0, c.chapter)
    }

    /** The skill ids due on [today], most overdue first, at most [limit]. */
    fun due(cards: Map<String, Card>, today: Long, limit: Int = DAILY_LIMIT): List<String> =
        cards.filterValues { it.due <= today }.entries.sortedBy { it.value.due }.take(limit).map { it.key }

    fun encode(c: Card) = "%.4f,%.4f,%d,%d,%d,%d,%d".format(java.util.Locale.ROOT, c.stability, c.difficulty, c.due, c.last, c.reps, c.lapses, c.chapter)
    fun decode(t: String?): Card? = t?.split(',')?.takeIf { it.size >= 6 }?.let { p ->
        runCatching { Card(p[0].toDouble(), p[1].toDouble(), p[2].toLong(), p[3].toLong(), p[4].toInt(), p[5].toInt(), p.getOrNull(6)?.toInt() ?: 0) }.getOrNull()
    }

    /** The review cards on the phone (the "kid" preferences): one entry per skill id, plus the list of ids. */
    class Store(private val kv: KeyValue) {
        fun get(id: String): Card? = decode(kv.getString(KEY + id))
        fun ids(): List<String> = kv.getString(IDS).orEmpty().split('\n').filter { it.isNotBlank() }
        fun all(): Map<String, Card> = ids().mapNotNull { id -> get(id)?.let { id to it } }.toMap()
        fun answered(id: String, g: Grade, today: Long, chapter: Int = 0): Card {
            val n = next(get(id), g, today).let { if (chapter > 0) it.copy(chapter = chapter) else it }
            kv.putString(KEY + id, encode(n))
            if (id !in ids()) kv.putString(IDS, (ids() + id).joinToString("\n"))
            return n
        }
        fun due(today: Long, limit: Int = DAILY_LIMIT) = Review.due(all(), today, limit)
        /** The chapters with a lesson skill due on [today], most overdue first: (pack id, chapter no). */
        fun dueChapters(today: Long): List<Pair<String, Int>> = all().let { cards ->
            Review.due(cards, today, Int.MAX_VALUE).mapNotNull { id -> cards[id]?.chapter?.takeIf { it > 0 }?.let { id.substringBefore(':') to it } }.distinct()
        }
        /** A parent's "remove", with [Mastery.Store.forget]: one skill, or all with [id] null. */
        fun forget(id: String?) {
            val gone = if (id == null) ids() else listOf(id)
            gone.forEach { kv.putString(KEY + it, null) }
            kv.putString(IDS, (ids() - gone.toSet()).joinToString("\n"))
        }
        private companion object { const val KEY = "review:"; const val IDS = "review_ids" }
    }
}
