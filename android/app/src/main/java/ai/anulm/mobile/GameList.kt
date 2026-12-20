package ai.anulm.mobile

/** The games on the "खेल" screen (the mystery stories are listed after them) and "आज का खेल". Pure: GameListTest. */
object GameList {
    /** [key] is how the game's entries in [DayLog] begin. */
    class Game(val route: Route.Games, val key: String, val maths: Boolean, val emoji: String, val hi: String, val en: String, val subHi: String, val subEn: String) {
        fun name(lang: String) = tr(lang, en, hi)
        fun sub(lang: String) = tr(lang, subEn, subHi)
    }
    private fun pack(p: WordPlay.Pack, subHi: String, subEn: String) = Game(Route.Games(p.game), "${p.game}_", false, p.emoji, p.hi, p.en, subHi, subEn)
    val ALL = listOf(
        Game(Route.Games("tables"), "table_", true, "✖️", "पहाड़े", "Times tables", "सुनो, बोलो, बताओ", "Hear, say, answer"),
        Game(Route.Games("clock"), "clock_", true, "🕒", "घड़ी देखो", "Read the clock", "सवा, साढ़े, पौने", "Full, half, quarter"),
        Game(Route.Games("calendar"), "calendar_", true, "📅", "कैलेंडर देखो", "The calendar", "दिन, महीने, तारीख़", "Days, months, dates"),
        Game(Route.Games("measure"), "measure_", true, "⚖️", "नाप-तौल", "Measuring", "मीटर, किलो, लीटर", "Metres, kilos, litres"),
        Game(Route.Games("shapes"), "shapes_", true, "🔷", "आकृतियाँ", "Shapes", "भुजा, हिस्सा, घेरा", "Sides, parts, around"),
        Game(Route.Games("shop"), "shop", true, "🛒", "दुकान", "The shop", "पैसे दो, बाकी गिनो", "Pay, count the change"),
        Game(Route.Games("tales"), "tale_", false, "📚", "कहानी सुनो", "Hear a story", "सुनो, फिर बताओ", "Listen, then answer"),
        Game(Route.Games("teach"), "teach:", false, "🧑‍🏫", "सिखाओ गुरुजी को", "Teach Anu", "तुम गुरुजी, अनु विद्यार्थी", "You are the teacher"),
        pack(WordPlay.Pack.HINDI, "उल्टे शब्द, पहेलियाँ", "Opposites, riddles"),
        pack(WordPlay.Pack.ENGLISH, "a या an, he या she", "a or an, he or she"),
        pack(WordPlay.Pack.INDIA, "राजधानी, प्रतीक, लोग", "Capitals, symbols, people"),
        Game(Route.Games("build", "hi"), "build:hi", false, "🧩", "शब्द बनाओ: हिंदी", "Build Hindi words", "टुकड़ों से शब्द", "A word from tiles"),
        Game(Route.Games("build", "en"), "build:en", false, "🔤", "शब्द बनाओ: अंग्रेज़ी", "Build English words", "टुकड़ों से शब्द", "A word from tiles"))

    private fun played(log: List<DayLog.Entry>, g: Game) = log.filter { it.kind == DayLog.Kind.GAME && it.key.startsWith(g.key) }.map { it.day }

    /** The game not played for the longest time; among equals another one each [day]. Playing it does not change today's choice. */
    fun today(log: List<DayLog.Entry>, day: Long): Game {
        val last = ALL.map { g -> played(log, g).filter { it < day }.maxOrNull() ?: Long.MIN_VALUE }
        return ALL.filterIndexed { i, _ -> last[i] == last.min() }.let { it[Math.floorMod(day, it.size)] }
    }
    fun doneToday(log: List<DayLog.Entry>, g: Game, day: Long) = day in played(log, g)
}
