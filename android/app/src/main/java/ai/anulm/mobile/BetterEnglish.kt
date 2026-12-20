package ai.anulm.mobile

/**
 * The child's own spoken answer said a little better: the few slips Hindi speakers make most ("my name Riya", "I am
 * live in Patna", "I like play", "she go"), put right by rule, with the reason in Hindi. Never a "wrong": the ear can
 * also lose a small word. Nothing is made up by a model, and a sentence no rule knows is left alone.
 */
object BetterEnglish {
    class Better(val text: String, val tips: List<String>)

    private const val VERB = "live|like|love|want|need|go|play|study|eat|read|write|watch|help|get|wake|sleep|drink|cook|work|run|sing|draw|dance|learn|teach|walk|come|sit|speak|visit|clean|buy|make|swim|talk"
    private const val WHO = "he|she|my (?:father|mother|brother|sister|friend|teacher|grandmother|grandfather|uncle|aunt)"
    private const val JOB = "student|boy|girl|farmer|teacher|doctor|driver|shopkeeper|nurse|tailor|carpenter|policeman|housewife|singer|player"
    private const val ONE = "pen|book|notebook|pencil|bag|ball|bat|brother|sister|dog|cat|cow|fever|headache|cold|cough|stomach ache|ticket|bicycle|cycle|phone|question"
    private const val PLACE = "in|from|at|fine|good|happy|well|sick|ill|hungry|tired|sorry|ready|(?:\\d+|six|seven|eight|nine|ten|eleven|twelve|thirteen|fourteen|fifteen) years"

    private class Rule(pattern: String, val tip: String, val put: (MatchResult) -> String) { val re = Regex("\\b(?:$pattern)\\b", RegexOption.IGNORE_CASE) }
    private const val IS = "'है / हूँ' की जगह am / is / are बोलो: My name is…, I am…, She is…"
    private const val ARTICLE = "एक चीज़ या एक काम के पहले 'a': a pen, a farmer।"

    private val RULES = listOf(
        Rule("my name (?!is\\b|was\\b)([a-z]+)", IS) { "My name is ${it.groupValues[1]}" },
        Rule("i($| )am ($VERB)", "काम बताते समय 'am' नहीं लगता: I live, I like, I play।") { "I ${it.groupValues[2]}" },
        Rule("i ($PLACE)", IS) { "I am ${it.groupValues[1]}" },
        Rule("($WHO) ($JOB)", "$IS ${ARTICLE}") { "${it.groupValues[1]} is a ${it.groupValues[2]}" },
        Rule("($WHO) ($VERB)", "He, She, My mother के साथ काम के आगे s लगता है: she cooks, he goes।") { "${it.groupValues[1]} ${s(it.groupValues[2])}" },
        Rule("i (has|goes|likes|lives|plays|wants|loves|reads|eats)", "I के साथ s नहीं लगता: I go, I like, I have।") { "I ${plain(it.groupValues[1])}" },
        Rule("(like|likes|love|loves|want|wants|need|needs) ($VERB)", "दो काम साथ हों तो बीच में 'to': I like to play, I want to eat।") { "${it.groupValues[1]} to ${it.groupValues[2]}" },
        Rule("(am|is) ($JOB)", ARTICLE) { "${it.groupValues[1]} a ${it.groupValues[2]}" },
        Rule("(have|has|want|need) ($ONE)", ARTICLE) { "${it.groupValues[1]} a ${it.groupValues[2]}" },
    )

    private fun s(v: String) = v.lowercase().let { if (it.endsWith("ch") || it.endsWith("sh") || it == "go") it + "es" else if (it == "study") "studies" else it + "s" }
    private fun plain(v: String) = when (v.lowercase()) { "has" -> "have"; "goes" -> "go"; else -> v.lowercase().removeSuffix("s") }

    /** [heard] said better, with at most two reasons; null when no rule applies. */
    fun of(heard: String): Better? {
        var t = heard.trim().trimEnd('.', '!', '?', ',').replace(Regex("\\s+"), " ")
        val was = t
        val tips = LinkedHashSet<String>()
        for (r in RULES) { val n = r.re.replace(t) { r.put(it) }; if (!n.equals(t, ignoreCase = true)) { t = n; tips += r.tip } }
        if (t.equals(was, ignoreCase = true)) return null
        val ask = heard.trim().endsWith("?")
        return Better(t.replaceFirstChar { it.uppercase() }.replace(Regex("\\bi\\b"), "I") + if (ask) "?" else ".", tips.take(2))
    }
}
