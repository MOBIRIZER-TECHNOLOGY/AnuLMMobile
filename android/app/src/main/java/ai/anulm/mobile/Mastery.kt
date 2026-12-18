package ai.anulm.mobile

/**
 * Mastery per small skill (research point 3, docs/ADAPTIVE_TUTOR.md §2): a skill is one topic of a chapter (a Learn
 * step's chunk, "class6_maths:c6mat_hi_01_01") or a word topic ("words:family"). Each answer updates a simple
 * Bayesian Knowledge Tracing estimate of "knows it", and a skill counts as पक्का (strong) only after three right
 * answers in a row with the estimate at least [STRONG_P]. Kept on the phone (the "kid" preferences); this is the
 * skill map the context graph and the plan read. Pure apart from [Store], so MasteryTest runs it on the PC.
 */
object Mastery {
    // BKT parameters: a first guess, how much one practice teaches, slip and guess rates (three-choice questions)
    const val P_INIT = 0.2; const val P_LEARN = 0.15; const val P_SLIP = 0.1; const val P_GUESS = 0.3
    const val STRONG_P = 0.85; const val STRONG_RUN = 3

    enum class Level { NEW, LEARNING, WEAK, STRONG }

    data class Skill(val p: Double = P_INIT, val run: Int = 0, val tries: Int = 0, val wrong: Int = 0) {
        val level: Level get() = when {
            tries == 0 -> Level.NEW
            run >= STRONG_RUN && p >= STRONG_P -> Level.STRONG
            tries >= 2 && (p < 0.4 || run == 0 && wrong >= 2) -> Level.WEAK
            else -> Level.LEARNING
        }
    }

    /** [s] after one answer: right the first time, or not. */
    fun update(s: Skill, right: Boolean): Skill {
        val posterior = if (right) s.p * (1 - P_SLIP) / (s.p * (1 - P_SLIP) + (1 - s.p) * P_GUESS)
                        else s.p * P_SLIP / (s.p * P_SLIP + (1 - s.p) * (1 - P_GUESS))
        val p = posterior + (1 - posterior) * P_LEARN
        return Skill(p, if (right) s.run + 1 else 0, s.tries + 1, s.wrong + if (right) 0 else 1)
    }

    fun encode(s: Skill) = "%.4f,%d,%d,%d".format(java.util.Locale.ROOT, s.p, s.run, s.tries, s.wrong)
    fun decode(t: String?): Skill? = t?.split(',')?.takeIf { it.size == 4 }?.let {
        Skill(it[0].toDoubleOrNull() ?: return null, it[1].toIntOrNull() ?: 0, it[2].toIntOrNull() ?: 0, it[3].toIntOrNull() ?: 0)
    }

    /** The skill map on the phone: one entry per skill id, plus the list of ids. */
    class Store(private val kv: KeyValue) {
        fun get(id: String): Skill = decode(kv.getString(KEY + id)) ?: Skill()
        fun ids(): List<String> = kv.getString(IDS).orEmpty().split('\n').filter { it.isNotBlank() }
        fun answered(id: String, right: Boolean): Skill {
            val n = update(get(id), right)
            kv.putString(KEY + id, encode(n))
            if (id !in ids()) kv.putString(IDS, (ids() + id).joinToString("\n"))
            return n
        }
        fun all(): Map<String, Skill> = ids().associateWith { get(it) }
        /** A parent's "remove": forgets one skill (or all with [id] null). */
        fun forget(id: String?) {
            val gone = if (id == null) ids() else listOf(id)
            gone.forEach { kv.putString(KEY + it, null) }
            kv.putString(IDS, (ids() - gone.toSet()).joinToString("\n"))
        }
        private companion object { const val KEY = "skill:"; const val IDS = "skill_ids" }
    }

    /** The skill id of a Learn step of [packId]. */
    fun ofStep(packId: String, chunk: String, chapterNo: Int) = "$packId:" + chunk.ifBlank { "ch$chapterNo" }
}
