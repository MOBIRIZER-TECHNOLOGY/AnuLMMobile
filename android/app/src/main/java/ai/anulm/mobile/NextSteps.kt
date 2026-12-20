package ai.anulm.mobile

/**
 * After a study answer in the chat, अनु does not go quiet (Pawan, 20 Dec 2026: "the chat should be proactive"):
 * it offers what to do next, one tap each. From a chapter of a class pack: a short quiz on that chapter, another
 * topic of the chapter (the next one, or the first the question did not name) and the whole lesson. No "example"
 * there: asked again, the pack answers with the same passage. From anything else: two of the chat's own suggested
 * questions (topics of the child's books). Never a question made up for the model ("…: explain with an
 * example"): on the OPPO the model answered that with a word repeated over and over. Pure, so NextStepsTest runs
 * it on the PC.
 */
object NextSteps {
    sealed interface Go {
        data class Ask(val q: String) : Go
        data class Quiz(val packId: String, val no: Int) : Go
        data class Learn(val packId: String, val no: Int) : Go
    }
    data class Step(val label: String, val go: Go)
    /** The pack chapter an answer was read from, and the topic of the passage. */
    data class From(val packId: String, val chapter: ChapterInfo, val topic: String)

    /** [more]: the chat's suggested questions (KidSuggest), offered when the answer is from no chapter; [turn]
     *  moves on through them, so each answer offers different ones. */
    fun after(question: String, from: From?, lang: String, more: List<String> = emptyList(), turn: Int = 0): List<Step> {
        val hi = lang == "hi"
        if (from != null) {
            val ch = from.chapter
            val topics = (if (hi) ch.topicsHi else ch.topics).ifEmpty { ch.topics }.filter { it.isNotBlank() }
            val next = if (from.topic in topics) topics.getOrNull(topics.indexOf(from.topic) + 1)
                       else topics.firstOrNull { !question.contains(it) }
            return listOfNotNull(
                Step(if (hi) "✏️ इस पर छोटा क्विज़" else "✏️ A short quiz on this", Go.Quiz(from.packId, ch.no)),
                next?.let { Step(if (hi) "➡️ आगे: $it" else "➡️ Next: $it", Go.Ask(if (hi) "$it के बारे में बताओ" else "Tell me about $it")) },
                Step(if (hi) "📘 पूरा पाठ सीखो" else "📘 Learn the whole lesson", Go.Learn(from.packId, ch.no)),
            )
        }
        val asked = question.trim()
        val pool = more.filter { it.isNotBlank() && it.trim() != asked }.distinct()
        if (pool.isEmpty()) return emptyList()
        val k = Math.floorMod(turn * 2, pool.size)
        return (pool.drop(k) + pool.take(k)).take(2).map { Step("➡️ $it", Go.Ask(it)) }
    }
}
