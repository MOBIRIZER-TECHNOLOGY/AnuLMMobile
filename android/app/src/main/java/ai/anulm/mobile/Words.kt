package ai.anulm.mobile

import org.json.JSONObject
import java.time.LocalDate
import kotlin.random.Random

/**
 * "शब्द सीखो": everyday English words for Hindi-speaking children (assets/words_en_v1.json, the team's own list),
 * by topic. Each unit is a short quiz, Hindi → English and English → Hindi in turn, three choices from the same
 * unit, and the phone's own voice says the English word. No model needed. Pure, so it is tested on the PC.
 */
object Words {
    data class Word(val en: String, val hi: String, val exEn: String, val exHi: String)
    data class Topic(val id: String, val title: String, val titleHi: String, val emoji: String, val words: List<Word>)

    /** One question: [prompt] in one language, [choices] in the other, [answer] the index of the right one. */
    data class Question(val word: Word, val toEnglish: Boolean, val choices: List<String>, val answer: Int) {
        val prompt: String get() = if (toEnglish) word.hi else word.en
    }

    fun parse(json: String): List<Topic> {
        val a = JSONObject(json).getJSONArray("units")
        return List(a.length()) { i ->
            val u = a.getJSONObject(i)
            val w = u.getJSONArray("words")
            Topic(u.getString("id"), u.getString("title"), u.getString("title_hi"), u.optString("emoji"),
                List(w.length()) { j -> w.getJSONObject(j).let { Word(it.getString("en"), it.getString("hi"), it.optString("ex_en"), it.optString("ex_hi")) } })
        }
    }

    fun load(ctx: android.content.Context): List<Topic> =
        runCatching { parse(ctx.assets.open("words_en_v1.json").bufferedReader().readText()) }.getOrDefault(emptyList())

    /** Every word of [u] once, in a shuffled order, the direction alternating; each with two wrong choices from the
     *  same unit. The same [seed] gives the same quiz. */
    fun quiz(u: Topic, seed: Long): List<Question> {
        val r = Random(seed)
        return u.words.shuffled(r).mapIndexed { i, w ->
            val toEnglish = i % 2 == 0
            fun side(x: Word) = if (toEnglish) x.en else x.hi
            val wrong = u.words.filter { it != w }.shuffled(r).take(2).map(::side)
            val choices = (wrong + side(w)).shuffled(r)
            Question(w, toEnglish, choices, choices.indexOf(side(w)))
        }
    }

    /** Stars for a finished unit: 3 with every answer right the first time, 2 with at most two misses, 1 otherwise. */
    fun stars(right: Int, total: Int): Int = when {
        total <= 0 -> 0
        right == total -> 3
        right >= total - 2 -> 2
        else -> 1
    }

    /** The word of the day: the same for everyone on a day, a new one each day. */
    fun ofTheDay(units: List<Topic>, day: LocalDate = LocalDate.now()): Word? {
        val all = units.flatMap { it.words }
        return if (all.isEmpty()) null else all[day.toEpochDay().mod(all.size)]
    }

    /** Best stars per unit, kept on the phone. */
    class Progress(private val kv: KeyValue) {
        fun stars(unitId: String): Int = kv.getInt("words_$unitId", 0)
        /** Keeps the best; returns true when this is a new best. */
        fun finished(unitId: String, stars: Int): Boolean {
            if (stars <= stars(unitId)) return false
            kv.putInt("words_$unitId", stars); return true
        }
        fun total(units: List<Topic>): Int = units.sumOf { stars(it.id) }
        /** A parent's "remove": the topic's stars back to none. */
        fun reset(unitId: String) = kv.putString("words_$unitId", null)
    }
}
