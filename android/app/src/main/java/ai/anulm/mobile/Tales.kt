package ai.anulm.mobile

import kotlin.random.Random
import org.json.JSONObject

/** "कहानी सुनो": old fables told by अनु, then three questions about each (assets/tales_v1.json, retold by us). Pure: TalesTest. */
object Tales {
    class Ask(val q: String, val answer: String, val wrong: List<String>)
    class Tale(val id: String, val emoji: String, val title: String, val text: String, val moral: String, val asks: List<Ask>)

    /** The tales in the language [lang]. */
    fun parse(json: String, lang: String): List<Tale> {
        val a = JSONObject(json).getJSONArray("tales")
        return (0 until a.length()).map { i -> a.getJSONObject(i).let { t ->
            fun of(k: String) = t.getJSONObject(k).getString(lang)
            val qs = t.getJSONArray("questions")
            Tale(t.getString("id"), t.getString("emoji"), of("title"), of("text"), of("moral"), (0 until qs.length()).map { k -> qs.getJSONObject(k).getJSONObject(lang).let { o ->
                val w = o.getJSONArray("wrong"); Ask(o.getString("q"), o.getString("answer"), (0 until w.length()).map(w::getString)) } }) } }
    }
    fun load(ctx: android.content.Context, lang: String) = parse(ctx.assets.open("tales_v1.json").bufferedReader().readText(), lang)

    fun items(t: Tale, r: Random = Random.Default): List<LevelCheck.Item> = t.asks.mapIndexed { i, a -> LevelCheck.Item("tale:${t.id}:$i", 0, "", "", a.q, a.q, (a.wrong + a.answer).shuffled(r), a.answer) }
}
