package ai.anulm.mobile

import kotlin.random.Random

/**
 * "पहाड़े": a times table is heard the way it is said in class ("सात दूनी चौदह"), then asked in mixed order; what was missed
 * comes once more at the end. Pure: TablesTest.
 */
object Tables {
    val ALL = 2..20
    private val TIMES = "एकम दूनी तिया चौके पंजे छक्के सत्ते अट्ठे नवें दहाम".split(' ')
    private val TIMES_EN = "ones twos threes fours fives sixes sevens eights nines tens".split(' ')

    fun line(n: Int, k: Int) = "$n × $k = ${n * k}"
    /** The line as it is said: "सात तिया इक्कीस", "7 threes are 21". */
    fun say(n: Int, k: Int, hi: Boolean) = if (hi) "${VoiceText.hindi(n.toLong())} ${TIMES[k - 1]} ${VoiceText.hindi((n * k).toLong())}।" else "$n ${TIMES_EN[k - 1]} are ${n * k}."

    /** The questions of a round: every line from × 2 to × 10, mixed. */
    fun round(n: Int, r: Random = Random.Default): List<Int> = (2..10).shuffled(r)

    /** One line as a question; the wrong answers are the lines beside it, or a slip of ten. */
    fun ask(n: Int, k: Int, r: Random = Random.Default): LevelCheck.Item {
        val a = n * k
        val wrong = listOf(n * (k - 1), n * (k + 1), a + 10, a - 10).filter { it > 0 && it != a }.distinct().shuffled(r).take(2)
        return LevelCheck.Item("table_$n:$k", 0, "Table of $n", "$n का पहाड़ा", "$n × $k = ?", "$n × $k = ?", (wrong + a).shuffled(r).map { "$it" }, "$a")
    }

    private val TIMES_BARE = TIMES.map(LevelCheck::bare)

    /** The choice of [q] (a line of table [n]) that was said: the answer alone, or the whole line ("सात अट्ठे छप्पन"), which the ear
     *  makes out more surely. Of a line only what follows the times word counts: in "तीन दूनी छा" the answer is not तीन. */
    fun heard(n: Int, q: LevelCheck.Item, said: String): String? {
        val w = said.trim().split(Regex("""\s+"""))
        val times = (1 until w.size).firstOrNull { i -> LevelCheck.bare(w[i]).let { x -> x in TIMES_BARE || i < w.lastIndex && x.length >= 3 && TIMES_BARE.any { Learn.edits(x, it) <= 1 } } }   // the सत्तर of "एक सौ सत्तर" is not सत्ते
        val rest = w.drop(if (times != null) times + 1 else if (w.size > 1 && Answers.answerNumbers(w[0]).singleOrNull() == n.toDouble()) 2 else 0)
        return if (rest.isEmpty()) null else LevelCheck.heard(q, rest.joinToString(" "))
    }
    /** How the line begins, to be said aloud: "सात अट्ठे". */
    fun start(n: Int, k: Int, hi: Boolean) = if (hi) "${VoiceText.hindi(n.toLong())} ${TIMES[k - 1]}" else "$n ${TIMES_EN[k - 1]} are"

    /** Where the child begins: the first table without stars. */
    fun next(stars: (Int) -> Int): Int? = ALL.firstOrNull { stars(it) == 0 }
}
