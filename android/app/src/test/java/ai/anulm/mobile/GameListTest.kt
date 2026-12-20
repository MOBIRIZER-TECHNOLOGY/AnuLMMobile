package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameListTest {
    private fun play(day: Long, key: String) = DayLog.Entry(day, DayLog.Kind.GAME, key, "", "", 5, 6)

    @Test fun everyGameHasItsTurn() {
        val log = ArrayList<DayLog.Entry>(); val seen = ArrayList<String>()
        for (d in 100L until 100L + GameList.ALL.size) { val g = GameList.today(log, d); seen += g.key; log += play(d, g.key + "x") }
        assertEquals(GameList.ALL.map { it.key }.toSet(), seen.toSet())
        // then the one that was played first comes again
        assertEquals(seen[0], GameList.today(log, 100L + GameList.ALL.size).key)
    }

    @Test fun theChoiceStaysForTheDay() {
        val g = GameList.today(emptyList(), 200); val log = listOf(play(200, g.key + "half"))
        assertEquals(g, GameList.today(log, 200)); assertTrue(GameList.doneToday(log, g, 200)); assertFalse(GameList.doneToday(log, g, 201))
        assertEquals(GameList.ALL.size, (200L until 200L + GameList.ALL.size).map { GameList.today(emptyList(), it).key }.toSet().size)
    }

    @Test fun theKeysAreTheOnesInTheDayLog() {
        assertEquals(GameList.ALL.size, GameList.ALL.map { it.key }.toSet().size)
        for (a in GameList.ALL) for (b in GameList.ALL) if (a !== b) assertFalse(a.key.startsWith(b.key))
        // the same words as in drillDone, wordsBuilt and taught
        val src = listOf("Nav", "TablesScreen", "ShopScreen", "ClockScreen", "DayCalendarScreen", "MeasureScreen", "ShapesScreen", "TalesScreen", "Drill").joinToString("\n") { java.io.File("src/main/java/ai/anulm/mobile/$it.kt").readText() }
        for (k in listOf("\"table_\$n\"", "\"shop\"", "\"build:\$of\"", "\"teach:\$", "\"\${game}_\${s.id}\"", "\"clock\"", "\"calendar\"", "\"measure\"", "\"shapes\"", "\"tale_\${t.id}\"")) assertTrue(k, k in src)
    }
}
