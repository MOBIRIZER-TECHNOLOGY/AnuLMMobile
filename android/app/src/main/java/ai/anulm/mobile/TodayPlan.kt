package ai.anulm.mobile

import java.time.LocalDate

/**
 * "Today's lesson" on the kid home: one button for the day's study in three steps:
 *  1. REVIEW: the questions of the lesson studied last (what was learned stays fresh),
 *  2. LEARN: the next lesson, in its short steps,
 *  3. QUIZ: that lesson's questions.
 * The review is the chapter whose skills spaced repetition says are due (Review.kt, most overdue first), else the lesson
 * studied last. With nothing studied yet: the first chapter of the first subject, learned then quizzed (no review).
 * The plan is fixed for the day (stored with the date), so it does not move while the child works through it;
 * a step counts as done once it is opened from the card. A new day makes a new plan from where the child is, or from
 * the child's 7-day plan when one has a chapter for that day (the OPPO review: the plan said "maths 1" while the
 * card still showed science).
 */
object TodayPlan {
    enum class Kind { REVIEW, LEARN, QUIZ }
    data class Step(val kind: Kind, val packId: String, val no: Int)
    data class Plan(val day: Long, val steps: List<Step>, val done: Set<Kind>) {
        val next: Step? get() = steps.firstOrNull { it.kind !in done }
        val finished: Boolean get() = steps.isNotEmpty() && next == null
    }

    /** The day's steps from where the child stopped ([last]) in their class's [subjects]. */
    fun make(last: ProfileStore.Last?, subjects: List<KidSubject>, due: List<Pair<String, Int>> = emptyList(), hard: String = ""): List<Step> {
        val s = last?.let { l -> subjects.firstOrNull { it.packId == l.packId } }
        if (last == null || s == null) {
            // nothing studied yet: start with the subject the child called hardest in onboarding
            val first = subjects.sortedBy { if (it.subject == hard) 0 else 1 }.firstOrNull { it.chapters.isNotEmpty() } ?: return emptyList()
            val no = first.chapters.first().no
            return listOf(Step(Kind.LEARN, first.packId, no), Step(Kind.QUIZ, first.packId, no))
        }
        val nos = s.chapters.map { it.no }
        // A lesson only opened or being learned is learned again today; one already practised moves on.
        val moveOn = last.what == "practice" || last.what == "scene"
        val next = if (moveOn) nos.firstOrNull { it > last.chapterNo } ?: last.chapterNo else last.chapterNo
        val review = dueReview(due, subjects, s.packId to next)
            ?: (if (next != last.chapterNo) last.chapterNo else nos.lastOrNull { it < next })?.let { Step(Kind.REVIEW, s.packId, it) }
        return listOfNotNull(review,
            Step(Kind.LEARN, s.packId, next), Step(Kind.QUIZ, s.packId, next))
    }

    /**
     * The day's steps from the child's own 7-day plan ("मेरा प्लान बनाओ", StudyPlan): its first chapter task for
     * today in one of [subjects], learned then quizzed (or only quizzed for a practice task), after a review of the
     * lesson studied last. Null when the plan has nothing for today here, so [make] decides.
     */
    fun fromPlan(planned: List<Triple<StudyPlan.Kind, String, Int>>, last: ProfileStore.Last?, subjects: List<KidSubject>,
                 due: List<Pair<String, Int>> = emptyList()): List<Step>? {
        val (kind, packId, no) = planned.firstOrNull { (_, p, n) -> subjects.any { s -> s.packId == p && s.chapters.any { it.no == n } } } ?: return null
        val review = dueReview(due, subjects, packId to no) ?: last?.takeIf { l -> subjects.any { it.packId == l.packId } && !(l.packId == packId && l.chapterNo == no) }
            ?.let { Step(Kind.REVIEW, it.packId, it.chapterNo) }
        val work = if (kind == StudyPlan.Kind.PRACTICE) listOf(Step(Kind.QUIZ, packId, no)) else listOf(Step(Kind.LEARN, packId, no), Step(Kind.QUIZ, packId, no))
        return listOfNotNull(review) + work
    }

    /** Today's plan: the stored one when it is from [today], else a new one (stored), from the child's plan when it has today. */
    fun today(kv: KeyValue, last: ProfileStore.Last?, subjects: List<KidSubject>, today: LocalDate = LocalDate.now(), hard: String = ""): Plan {
        val day = today.toEpochDay()
        read(kv.getString(KEY))?.takeIf { it.day == day && it.steps.all { st -> subjects.any { s -> s.packId == st.packId } } }?.let { return it }
        val due = Review.Store(kv).dueChapters(day)
        val steps = fromPlan(StudyPlan.tasksOn(kv.getString(StudyPlan.KEY), today), last, subjects, due) ?: make(last, subjects, due, hard)
        return Plan(day, steps, emptySet()).also { kv.putString(KEY, write(it)) }
    }

    /** The most overdue chapter in [subjects] that is not today's new lesson ([new]). */
    private fun dueReview(due: List<Pair<String, Int>>, subjects: List<KidSubject>, new: Pair<String, Int>): Step? =
        due.firstOrNull { (p, n) -> (p to n) != new && subjects.any { it.packId == p && it.chapter(n) != null } }?.let { (p, n) -> Step(Kind.REVIEW, p, n) }

    /** A new study plan was made: today's card is made again from it (ticks of the old card are dropped). */
    fun replan(kv: KeyValue) = kv.putString(KEY, null)

    /** [kind] done today. */
    fun mark(kv: KeyValue, plan: Plan, kind: Kind): Plan = plan.copy(done = plan.done + kind).also { kv.putString(KEY, write(it)) }

    /** Work on [packId] chapter [no] was finished (a whole lesson, or a practice set checked): the steps of today's
     *  card on that chapter with one of [kinds] get their tick. Opening a step is not enough (UI C2). */
    fun finished(kv: KeyValue, packId: String, no: Int, kinds: Set<Kind>, today: Long = java.time.LocalDate.now().toEpochDay()) {
        val p = read(kv.getString(KEY))?.takeIf { it.day == today } ?: return
        val hit = p.steps.filter { it.packId == packId && it.no == no && it.kind in kinds }.map { it.kind }
        if (hit.isNotEmpty()) kv.putString(KEY, write(p.copy(done = p.done + hit)))
    }

    private const val KEY = "today_plan"

    private fun write(p: Plan): String =
        "${p.day}|${p.steps.joinToString(";") { "${it.kind}:${it.packId}:${it.no}" }}|${p.done.joinToString(",")}"

    private fun read(s: String?): Plan? = runCatching {
        val (d, st, dn) = s!!.split('|').let { Triple(it[0], it[1], it.getOrElse(2) { "" }) }
        val steps = st.split(';').filter { it.isNotBlank() }.map { x -> x.split(':').let { Step(Kind.valueOf(it[0]), it[1], it[2].toInt()) } }
        Plan(d.toLong(), steps, dn.split(',').filter { it.isNotBlank() }.map { Kind.valueOf(it) }.toSet())
    }.getOrNull()
}
