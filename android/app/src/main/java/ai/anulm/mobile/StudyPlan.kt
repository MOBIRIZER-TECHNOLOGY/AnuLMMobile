package ai.anulm.mobile

import java.time.LocalDate

/**
 * "मेरा प्लान बनाओ" (docs/ADAPTIVE_TUTOR.md §4): the app first asks three things in the chat (which subject feels
 * hard, minutes a day, an exam soon), then makes a 7-day plan from what the child has done: chapters with weak
 * skills or unfinished first, the hard subject before the others, Learn then Practice, one word topic a day.
 * The talk and the plan live in the chat (Pawan: no separate progress screen for now). Pure, so StudyPlanTest
 * runs it on the PC.
 */
object StudyPlan {
    /** One chapter as the planner sees it: how far Learn got (0..1), whether it has a weak skill, practised or not. */
    data class Ch(val packId: String, val subject: String, val no: Int, val title: String, val done: Float,
                  val weak: Boolean = false, val practised: Boolean = false)

    data class Task(val kind: Kind, val ch: Ch? = null, val words: String? = null)
    enum class Kind { FOUNDATION, LEARN, PRACTICE, WORDS }
    data class Day(val date: LocalDate, val tasks: List<Task>)

    /** The three questions of the talk, in order. */
    enum class Ask { HARD, MINUTES, EXAM, DONE }

    /** Chapters in the order to study: the hard subject first, then weak, then unfinished, then the rest. */
    fun order(chs: List<Ch>, hard: String?): List<Ch> = chs.sortedWith(compareBy<Ch>(
        { if (it.packId == hard) 0 else 1 },
        { if (it.weak) 0 else if (it.done < 1f) 1 else if (!it.practised) 2 else 3 },
        { it.no }))

    /** A plan of [days] days from [start]: per day [minutes]/10 tasks (1 to 3) and one word topic. */
    fun make(chs: List<Ch>, hard: String?, minutes: Int, examSoon: Boolean, wordTopics: List<String>,
             start: LocalDate, days: Int = 7, foundation: String? = null): List<Day> {
        val slots = (minutes / 10).coerceIn(1, 3)
        // learn before practice; with an exam soon, each chapter is practised right after it is learnt
        fun tasks(c: Ch) = when {
            c.done < 1f && (examSoon || c.weak) -> listOf(Task(Kind.LEARN, c), Task(Kind.PRACTICE, c))
            c.done < 1f -> listOf(Task(Kind.LEARN, c))
            else -> listOf(Task(Kind.PRACTICE, c))
        }
        val ordered = order(chs, hard)
        // the hard subject gets the first slot of each day, the other slots go to the other subjects, so the week
        // is not one subject only
        val hardQ = ordered.filter { it.packId == hard }.flatMap(::tasks)
        val restQ = ordered.filter { it.packId != hard }.flatMap(::tasks)
        if (hardQ.isEmpty() && restQ.isEmpty()) return emptyList()
        var h = 0; var r = 0
        fun next(fromHard: Boolean): Task =
            if (fromHard && hardQ.isNotEmpty() || restQ.isEmpty()) hardQ[h++ % hardQ.size] else restQ[r++ % restQ.size]
        return (0 until days).map { d ->
            val day = (0 until slots).map { next(fromHard = it == 0) }.distinct()
            // below class level (the level check): the missed basic skill first, every day, before the chapters
            Day(start.plusDays(d.toLong()), listOfNotNull(foundation?.let { Task(Kind.FOUNDATION, words = it) }) + day + listOfNotNull(wordTopics.getOrNull(d % wordTopics.size.coerceAtLeast(1))?.let { Task(Kind.WORDS, words = it) }))
        }
    }

    /**
     * The plan as chat text, one line per day; the first day is "आज (शनि)" so the child sees where to start
     * (the OPPO review: "शनि: सीखो विज्ञान 2" read like a code).
     */
    fun text(plan: List<Day>, hi: Boolean): String {
        val wd = if (hi) listOf("सोम", "मंगल", "बुध", "गुरु", "शुक्र", "शनि", "रवि") else listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val ch = if (hi) "अध्याय" else "Ch"
        return plan.mapIndexed { i, d ->
            val name = wd[d.date.dayOfWeek.value - 1]
            val day = when (i) { 0 -> if (hi) "आज ($name)" else "Today ($name)"; 1 -> if (hi) "कल ($name)" else "Tomorrow ($name)"; else -> name }
            "$day: " + d.tasks.joinToString(" · ") { t ->
                when (t.kind) {
                    Kind.LEARN -> (if (hi) "सीखो " else "Learn ") + "${t.ch!!.subject} $ch ${t.ch.no}"
                    Kind.PRACTICE -> (if (hi) "अभ्यास " else "Practise ") + "${t.ch!!.subject} $ch ${t.ch.no}"
                    Kind.WORDS -> (if (hi) "शब्द: " else "Words: ") + t.words
                    Kind.FOUNDATION -> (if (hi) "बुनियाद: " else "Basics: ") + t.words
                }
            }
        }.joinToString("\n")
    }

    private val RELATIVE = Regex("""(^|; |\n)(?:आज|कल|Today|Tomorrow) \(([^)]+)\)""")

    /** [text]'s days by weekday only, for a copy that is read on other days (the parents' page, the kept fact):
     *  "आज (शनि): …; कल (रवि): …" -> "शनि: …; रवि: …". Kept as it was, on Monday it still said "आज (शनि)" (21 Dec, on the OPPO). */
    fun undated(text: String): String = RELATIVE.replace(text) { it.groupValues[1] + it.groupValues[2] }

    /** Kept in the kid prefs so "आज का पाठ" (TodayPlan) follows the plan: "epochDay=LEARN:pack:no,PRACTICE:pack:no" per line. */
    const val KEY = "study_plan"

    fun encode(plan: List<Day>): String = plan.joinToString("\n") { d ->
        "${d.date.toEpochDay()}=" + d.tasks.filter { it.ch != null }.joinToString(",") { "${it.kind}:${it.ch!!.packId}:${it.ch.no}" }
    }

    /** The chapter tasks planned for [day] (kind, pack, chapter), or empty when the plan has no such day. */
    fun tasksOn(saved: String?, day: LocalDate): List<Triple<Kind, String, Int>> = runCatching {
        val line = saved!!.lines().firstOrNull { it.substringBefore('=').toLong() == day.toEpochDay() } ?: return emptyList()
        line.substringAfter('=').split(',').filter { it.isNotBlank() }.map { x -> x.split(':').let { Triple(Kind.valueOf(it[0]), it[1], it[2].toInt()) } }
    }.getOrDefault(emptyList())
}
