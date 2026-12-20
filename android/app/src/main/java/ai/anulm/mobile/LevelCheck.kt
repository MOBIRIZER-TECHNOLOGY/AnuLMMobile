package ai.anulm.mobile

import org.json.JSONObject

/**
 * Teaching at the right level (research point 2): a short check that finds the maths level a child really works at,
 * not the class they are in (ASER 2024: in rural government schools only 30.7 % of Class 5 children can divide).
 * Questions from assets/level_maths_v1.json (the team's own, Classes 2-6, three per level). A staircase: two
 * questions at a level; both right goes one level up, otherwise one level down, until the level is pinned. The
 * result is the highest level passed and the easiest skill missed, which the plan studies first. Pure apart from
 * [load], so LevelCheckTest runs it on the PC.
 */
object LevelCheck {
    data class Item(val id: String, val level: Int, val skill: String, val skillHi: String, val q: String, val qHi: String,
                    val options: List<String>, val answer: String)

    /** Where the check is: [asked] (item id to right or not), the level now and the levels passed or failed. */
    data class State(val level: Int, val asked: List<Pair<String, Boolean>> = emptyList(),
                     val passed: Set<Int> = emptySet(), val failed: Set<Int> = emptySet(), val missed: String? = null) {
        val done: Boolean get() = level < MIN || level > MAX || level in passed || level in failed
    }

    data class Result(val level: Int, val missedSkill: String?)

    const val MIN = 2; const val MAX = 6; const val PER_LEVEL = 2

    fun parse(json: String): List<Item> {
        val a = JSONObject(json).getJSONArray("items")
        return List(a.length()) { i -> a.getJSONObject(i).let { o ->
            val op = o.getJSONArray("options")
            Item(o.getString("id"), o.getInt("level"), o.getString("skill"), o.getString("skill_hi"), o.getString("q"), o.getString("q_hi"),
                List(op.length()) { op.getString(it) }, o.getString("answer"))
        } }
    }

    fun load(ctx: android.content.Context): List<Item> =
        runCatching { parse(ctx.assets.open("level_maths_v1.json").bufferedReader().readText()) }.getOrDefault(emptyList())

    /** Start two levels below the child's class (Class 6 starts at Class 4), within 2..6. */
    fun start(classNo: Int) = State((classNo - 2).coerceIn(MIN, MAX))

    /** The next question, or null when the level is pinned. */
    fun next(items: List<Item>, s: State): Item? {
        if (s.done) return null
        val done = s.asked.map { it.first }.toSet()
        return items.firstOrNull { it.level == s.level && it.id !in done }
    }

    /** [s] after answering [item] with [given]. */
    fun answer(s: State, item: Item, given: String): State {
        val right = given.trim() == item.answer
        val asked = s.asked + (item.id to right)
        val missed = s.missed ?: if (!right) item.id else null
        val here = asked.filter { a -> a.first.startsWith("m${s.level}_") }
        if (here.size < PER_LEVEL) return s.copy(asked = asked, missed = missed)
        val ok = here.all { it.second }
        return if (ok) {
            val p = s.passed + s.level
            // up one level, unless it already failed (then the level is pinned)
            val up = s.level + 1
            s.copy(asked = asked, passed = p, level = if (up in s.failed) s.level else up, missed = missed)
        } else {
            val f = s.failed + s.level
            val down = s.level - 1
            s.copy(asked = asked, failed = f, level = if (down in s.passed) s.level else down, missed = missed)
        }
    }

    /** The option a spoken answer names ("सात", "बयालीस", "ख", "तीन बटा चार", "बराबर"), or null when it names none or
     *  more than one (then the child says it again or taps). The level check is spoken (Phase 2 plan). */
    fun heard(item: Item, said: String): String? {
        val t = said.trim().trimEnd('।', '.', '?', '!')
            .replace(Regex("""\s+(?:बटा|बट्टा|by|upon|over)\s+""", RegexOption.IGNORE_CASE), "/")
            // as the ear writes it: "एक बचा तीन", "तीन बटाचार", "पांच बटा आथ" (heard 20 Dec 2026); only where a fraction is asked for
            .let { s -> if (item.options.none { '/' in it }) s else s.replace(Regex("""\s+(?:बटा|बचा|बता+)\s*"""), "/").replace(Regex("""/आथ(?=\s|$)"""), "/आठ").replace(Regex("""/साथ(?=\s|$)"""), "/सात") }
        if (Regex("""^(?:दोनों\s+)?(?:बराबर|समान|equal|both\s+(?:are\s+)?equal|same)(?:\s+(?:है|हैं|हैं।))?$""", RegexOption.IGNORE_CASE).matches(t))
            item.options.firstOrNull { it == "=" }?.let { return it }
        // "तीन/चार" spoken as words on both sides: each side a number
        val frac = Regex("""^(.+?)/(.+)$""").find(t)?.let { m ->
            val a = Answers.answerNumbers(m.groupValues[1]).singleOrNull(); val b = Answers.answerNumbers(m.groupValues[2]).singleOrNull()
            if (a != null && b != null) "${Learn.fmt(a)}/${Learn.fmt(b)}" else null
        }
        (frac?.let { f -> item.options.firstOrNull { it == f } })?.let { return it }
        return (Learn.option(item.options, t) as? Learn.Pick.One)?.let { item.options[it.i] } ?: spelled(item.options, t) ?: nearNumber(t)?.let { n -> item.options.firstOrNull { it.removePrefix("₹") == "$n" } }
    }

    /** The ear often writes a lone number nearly right ("पैतीस", "चवालस"): the one number word a single letter away from the last
     *  word said, with the same first letter (the "उत्तर" of "उत्तर है" is not सत्तर). Null when the words hold a number already, or two number words are as near ("बस": दस or बीस). */
    private fun nearNumber(said: String): Int? {
        if (Answers.answerNumbers(said).isNotEmpty()) return null
        val w = bare(said.split(' ').lastOrNull { it !in IS } ?: return null); if (w.length < 3) return null
        val far = BARE.map { Learn.edits(w, it) }; val best = far.min()
        return far.indices.filter { far[it] == best }.singleOrNull()?.takeIf { best == 0 || best == 1 && BARE[it][0] == w[0] }
    }
    /** The one option that is all that was said but for "उत्तर … है", written apart, with another spelling or one wrong letter: "जवाहर लाल", "आम्बेडकर", "छता". */
    private fun spelled(options: List<String>, said: String): String? {
        fun key(t: String) = bare(t.split(' ').filter { it !in SAID_WITH }.joinToString("").replace(Regex("म्(?=[पफबभ])"), "ं"))
        val k = key(said); if (k.length < 3) return null
        options.filter { key(it) == k }.singleOrNull()?.let { return it }
        // one wrong letter in a long word ("अंजाकार"), when no other option is near
        val far = options.map { Learn.edits(k, key(it)) }
        return if (k.length >= 5 && far.count { it <= 2 } == 1) options[far.indexOf(far.min())].takeIf { far.min() == 1 } else null
    }
    private val SAID_WITH = setOf("", "उत्तर", "जवाब", "है", "हैं")
    /** Without the nasal signs and the halant, a doubled letter once, and छः as छह: where the ear's spelling wavers. */
    fun bare(w: String) = Answers.soft(w).replace("ं", "").replace("्", "").replace('ः', 'ह').replace(DOUBLE, "$1")
    private val DOUBLE = Regex("([क-ह])\\1")
    private val IS = setOf("", "है", "हैं")
    private val BARE by lazy { Answers.HI_0_99.map(::bare) }

    /** The ear's guess at room noise, not words: four or more bits, most of them one or two letters ("si f i h i w i").
     *  Shown as "not heard clearly" rather than as something the child said. */
    fun noise(said: String): Boolean {
        val bits = said.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }
        return bits.size >= 4 && bits.count { b -> b.count { it.isLetterOrDigit() } <= 2 && b.toIntOrNull() == null } * 10 >= bits.size * 6
    }

    /** The level found: the highest passed (1 when none), and the easiest skill missed. The check starts near the class and
     *  goes down, so the first one missed may be multiplying while adding with carry is what is missing. */
    fun result(items: List<Item>, s: State): Result =
        Result(s.passed.maxOrNull() ?: (MIN - 1), s.asked.filter { !it.second }.mapNotNull { a -> items.firstOrNull { it.id == a.first } }.minByOrNull { it.level }?.let { it.skillHi + "|" + it.skill })
}
