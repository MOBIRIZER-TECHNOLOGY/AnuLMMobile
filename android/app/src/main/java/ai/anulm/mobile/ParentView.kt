package ai.anulm.mobile

/**
 * The parents' section (research point 9, docs/ADAPTIVE_TUTOR.md §5): what the app knows about the child, gathered
 * in one place for a grown-up to see, add to, change and remove. Everything it reads is already on the phone (the
 * "kid" preferences and memory.json); nothing here sends anything anywhere. Pure, so ParentViewTest runs it on the PC;
 * ParentsScreen.kt draws it.
 */
object ParentView {
    /** A grown-up check before the section opens. C29: two-digit × two-digit (12..19 × 12..19), which a class 3-8
     *  child cannot answer at a glance the way a times table is known; a grown-up can work it out or use a calculator. */
    data class Gate(val a: Int, val b: Int) {
        val answer get() = a * b
        fun ok(typed: String) = typed.trim().toIntOrNull() == answer
        companion object {
            fun of(seed: Long): Gate { val r = java.util.Random(seed); return Gate(12 + r.nextInt(8), 12 + r.nextInt(8)) }
        }
    }

    /** One skill of the map, named for a person: "गणित · अध्याय 2 · भिन्न". [group] is the subject (or शब्द). */
    data class SkillRow(val id: String, val group: String, val name: String, val level: Mastery.Level, val tries: Int)

    /** The skill map as rows, the ones to look at first on top (फिर देखो, then सीख रहे, then पक्का); a skill whose
     *  pack is gone keeps its id as the name, so it can still be removed. */
    fun skills(all: Map<String, Mastery.Skill>, name: (String) -> Pair<String, String>?): List<SkillRow> =
        all.map { (id, s) -> val (g, n) = name(id) ?: (id.substringBefore(':') to id.substringAfter(':')); SkillRow(id, g, n, s.level, s.tries) }
            .sortedWith(compareBy<SkillRow> { ORDER.indexOf(it.level) }.thenBy { it.group }.thenBy { it.name })
    private val ORDER = listOf(Mastery.Level.WEAK, Mastery.Level.LEARNING, Mastery.Level.STRONG, Mastery.Level.NEW)

    /** How many skills at each level, for the graph and the header. */
    fun counts(rows: List<SkillRow>): Map<Mastery.Level, Int> = rows.groupingBy { it.level }.eachCount()

    /** The saved level ("3|गुणा|multiplication") for a person, or null before the first check. */
    fun level(saved: String?, classNo: Int, hi: Boolean): String? {
        val lv = levelNo(saved) ?: return null
        val p = saved!!.split('|')
        val skill = p.getOrNull(if (hi) 1 else 2)?.takeIf { it.isNotBlank() }
        val at = if (hi) "गणित कक्षा $lv जैसा" else "Maths like class $lv"
        val vs = when {
            lv >= classNo -> if (hi) " (अपनी कक्षा के बराबर)" else " (at class level)"
            else -> if (hi) " (कक्षा $classNo से ${classNo - lv} नीचे)" else " (${classNo - lv} below class $classNo)"
        }
        val next = skill?.let { if (hi) "। पहले: $it" else ". First: $it" }.orEmpty()
        return at + vs + next
    }

    /** The class the maths level matches, or null before the first check. */
    fun levelNo(saved: String?): Int? = saved?.substringBefore('|')?.toIntOrNull()

    /** What kind of saved line this is: the study plan, a grown-up's note, or something the child said. */
    enum class FactKind { PLAN, PARENT, CHILD }
    fun kindOf(tags: Map<String, String>): FactKind = when (tags["type"]) {
        "plan" -> FactKind.PLAN
        PARENT_TAG -> FactKind.PARENT
        else -> FactKind.CHILD
    }
    const val PARENT_TAG = "parent"
    const val NOTE_MAX = 200

    /** A note as it is saved, or null when there is nothing to save. */
    fun note(text: String): String? = text.trim().replace(Regex("""\s+"""), " ").take(NOTE_MAX).takeIf { it.length >= 2 }

    /** Bytes for a person: "484 MB", "3.2 MB", "12 KB". */
    fun size(bytes: Long): String = when {
        bytes >= 100L shl 20 -> "${bytes shr 20} MB"
        bytes >= 1L shl 20 -> "%.1f MB".format(java.util.Locale.ROOT, bytes / 1048576.0)
        else -> "${(bytes + 1023) shr 10} KB"
    }
}
