package ai.anulm.mobile

import org.json.JSONObject

/**
 * Two learning games. "सिखाओ गुरुजी को": the child is the teacher and explains a question of the class books to अनु, who
 * listens for its key points ([PointCheck]) and asks again about what is missing. "रहस्य कहानी": clues that are small
 * questions, each ruling one suspect out (assets/mystery_v1.json, our own). Rules only, no model. Pure: GamesTest.
 */
object Games {
    data class Two(val hi: String, val en: String) { fun of(lang: String) = tr(lang, en, hi) }

    // ---------------------------------------------------------------- रहस्य कहानी
    class Suspect(val id: String, val emoji: String, val name: Two)
    /** [tale] is the clue's story, [out] the suspect the right answer rules out, [why] says how. [calc]: the sum behind a number. */
    class Clue(val tale: Two, val q: Two, val options: List<Two>, val answer: Int, val out: String, val why: Two, val calc: String?)
    class Story(val id: String, val emoji: String, val title: Two, val intro: Two, val suspects: List<Suspect>, val clues: List<Clue>, val ask: Two, val end: Two) {
        /** Who is left after all clues. */
        val culprit: Suspect get() = suspects.single { s -> clues.none { it.out == s.id } }
    }

    fun stories(json: String): List<Story> {
        fun JSONObject.two(k: String) = getJSONObject(k).let { Two(it.getString("hi"), it.getString("en")) }
        fun <T> JSONObject.each(k: String, f: (JSONObject) -> T) = getJSONArray(k).let { a -> (0 until a.length()).map { f(a.getJSONObject(it)) } }
        return JSONObject(json).each("stories") { s ->
            Story(s.getString("id"), s.getString("emoji"), s.two("title"), s.two("intro"),
                s.each("suspects") { Suspect(it.getString("id"), it.getString("emoji"), it.two("name")) },
                s.each("clues") { c -> Clue(c.two("tale"), c.two("q"), c.each("options") { Two(it.getString("hi"), it.getString("en")) }, c.getInt("answer"),
                    c.getString("out"), c.two("why"), c.optString("calc").ifEmpty { null }) }, s.two("ask"), s.two("end"))
        }
    }

    /** Stars of a story by the wrong choices made in it. */
    fun stars(slips: Int): Int = when { slips == 0 -> 3; slips <= 2 -> 2; else -> 1 }

    // ---------------------------------------------------------------- सिखाओ गुरुजी को
    const val TRIES = 4
    private val TEACH = listOf("science", "social")

    /** Questions that can be explained aloud: science and social science, with at least two key points and none of them
     *  in the question itself (saying the question again would teach nothing). */
    fun lessons(packs: List<StudyPack>, lang: String): List<StudyPack.Question> =
        packs.filter { p -> TEACH.any { it in p.id } }.flatMap { it.questions }.filter { it.lang == lang && it.points.size >= 2 && it.points.none { p -> PointCheck.found(p, it.question) } }

    /** The question as अनु asks it aloud: "write" becomes "tell". */
    fun spoken(q: String) = q.replace("लिखिए", "बताओ").replace("लिखो", "बताओ").replace("बताइए", "बताओ").replace("दीजिए", "दो")

    /** A round: what was explained so far ([found], by the point's place) over [tries] goes. */
    class Round(val q: StudyPack.Question, val found: Set<Int> = emptySet(), val tries: Int = 0, val fresh: Set<Int> = emptySet()) {
        val done: Boolean get() = found.size == q.points.size
        val over: Boolean get() = done || tries >= TRIES
        val stars: Int get() = if (done && tries <= 2) 3 else if (done || found.size * 2 > q.points.size) 2 else 1
    }

    /** The child said or typed [said]. */
    fun teach(r: Round, said: String): Round {
        val now = r.q.points.indices.filter { PointCheck.found(r.q.points[it], said) }.toSet()
        return Round(r.q, r.found + now, r.tries + 1, now - r.found)
    }

    /** The first written letter with its signs: "कि" of "किरण". */
    private fun first(w: String): String { var n = 1; while (n < w.length && Character.getType(w[n]).let { it == Character.NON_SPACING_MARK.toInt() || it == Character.COMBINING_SPACING_MARK.toInt() }) n++; return w.take(n) }

    /** What अनु, the pupil, says after a go: what she understood, then about a missing point, from the second go with its first letter. */
    fun reply(r: Round, hi: Boolean): String {
        val got = r.fresh.joinToString(", ") { "\"${r.q.points[it].first()}\"" }
        if (r.done) return if (hi) "अब मैं पूरा समझ गई! धन्यवाद गुरुजी, तुमने बहुत अच्छा समझाया। 🌟" else "Now I understand it all! Thank you, teacher, you explained it very well. 🌟"
        val heard = if (r.fresh.isEmpty()) (if (hi) "हम्म, मुझे अभी ठीक से समझ नहीं आया।" else "Hmm, I have not quite got it yet.") else if (hi) "अच्छा, $got वाली बात समझ आई!" else "Oh, I got the part about $got!"
        if (r.over) return "$heard " + if (hi) "चलो, अब दोनों मिलकर पूरा जवाब देखते हैं।" else "Come, let us look at the whole answer together."
        val left = r.q.points.indices.first { it !in r.found }
        val ask = when {
            r.tries < 2 -> if (hi) "पर एक बात अभी बाकी है। थोड़ा और बताओ?" else "But something is still missing. Tell me a little more?"
            else -> first(r.q.points[left].first()).let { if (hi) "एक शब्द बाकी है जो \"$it\" से शुरू होता है। वह क्या है?" else "One word is missing. It starts with \"$it\". What is it?" }
        }
        return "$heard $ask"
    }
}
