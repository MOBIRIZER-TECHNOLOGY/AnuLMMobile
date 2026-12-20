package ai.anulm.mobile

import kotlin.random.Random
import org.json.JSONObject

/**
 * "शब्दों का खेल": Hindi words in five steps: opposites, another name, one and many, masculine and feminine, idioms; and
 * English words in five: opposites, one and many, a or an, pronouns, the past (assets/word_play_<hi|en>_v1.json, our own). Pure apart from [load]: WordPlayTest.
 */
object WordPlay {
    const val ROUND = 6
    class Word(val word: String, val answer: String, val wrong: List<String>, val eg: String)
    class Step(id: String, emoji: String, hi: String, en: String, private val ask: String, private val askEn: String, private val why: String, val words: List<Word>) : GameStep(id, emoji, hi, en) {
        private fun fill(t: String, w: Word) = t.replace("{w}", w.word).replace("{a}", w.answer).replace("{e}", w.eg)
        fun ask(w: Word, lang: String = "hi") = fill(tr(lang, askEn, ask), w)
        fun why(w: Word) = fill(why, w)
    }

    fun parse(json: String): List<Step> {
        fun <T> list(a: org.json.JSONArray, f: (JSONObject) -> T) = (0 until a.length()).map { f(a.getJSONObject(it)) }
        return list(JSONObject(json).getJSONArray("steps")) { s ->
            Step(s.getString("id"), s.getString("emoji"), s.getString("hi"), s.getString("en"), s.getString("ask"), s.optString("ask_en", s.getString("ask")), s.getString("why"), list(s.getJSONArray("items")) { o ->
                val w = o.getJSONArray("wrong"); Word(o.getString("word"), o.getString("answer"), (0 until w.length()).map(w::getString), o.optString("eg")) }) }
    }
    fun load(ctx: android.content.Context, of: String): List<Step> = parse(ctx.assets.open("word_play_${of}_v1.json").bufferedReader().readText())

    fun round(s: Step, r: Random = Random.Default): List<Word> = s.words.shuffled(r).take(ROUND)
    /** Questions about Hindi words are in Hindi in the English app too. */
    fun item(s: Step, w: Word, r: Random = Random.Default) =
        LevelCheck.Item("wordplay:${w.word}", 0, s.en, s.hi, s.ask(w, "en"), s.ask(w), (w.wrong + w.answer).shuffled(r), w.answer)
}
