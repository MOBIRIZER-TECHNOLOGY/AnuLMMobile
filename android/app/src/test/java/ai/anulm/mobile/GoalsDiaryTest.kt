package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.time.LocalDate

/** The child's goals and daily diary (Goals.kt, Diary.kt). */
class GoalsDiaryTest {
    private val fri = LocalDate.of(2026, 12, 18)   // a Friday

    @Test fun dueDays() {
        assertEquals(LocalDate.of(2026, 12, 20).toEpochDay(), Goals.dueDay(Goals.By.WEEK, fri))      // that Sunday
        assertEquals(LocalDate.of(2026, 12, 20).toEpochDay(), Goals.dueDay(Goals.By.WEEK, LocalDate.of(2026, 12, 20)))   // a Sunday is its own week's end
        assertEquals(LocalDate.of(2026, 12, 31).toEpochDay(), Goals.dueDay(Goals.By.MONTH, fri))
        assertNull(Goals.dueDay(Goals.By.NONE, fri))
    }

    @Test fun addKeepsThreeOpenAndNoRepeats() {
        var g = emptyList<Goals.Own>()
        g = Goals.add(g, "  Learn the 12   times table ", Goals.By.WEEK, fri, 1)
        assertEquals("Learn the 12 times table", g.single().text)
        g = Goals.add(g, "learn the 12 times table", Goals.By.NONE, fri, 2)   // same goal, other case
        g = Goals.add(g, "   ", Goals.By.NONE, fri, 3)
        assertEquals(1, g.size)
        g = Goals.add(g, "5 new words a day", Goals.By.NONE, fri, 4)
        g = Goals.add(g, "Finish chapter 4", Goals.By.MONTH, fri, 5)
        g = Goals.add(g, "A fourth one", Goals.By.NONE, fri, 6)
        assertEquals(3, g.size)
        // one done: room for another
        g = Goals.toggle(g, 1, 7)
        g = Goals.add(g, "A fourth one", Goals.By.NONE, fri, 8)
        assertEquals(4, g.size); assertEquals(3, Goals.openCount(g))
    }

    @Test fun viewOrdersOpenByDateThenDone() {
        var g = emptyList<Goals.Own>()
        g = Goals.add(g, "no date", Goals.By.NONE, fri, 1)
        g = Goals.add(g, "month", Goals.By.MONTH, fri, 2)
        g = Goals.add(g, "week", Goals.By.WEEK, fri, 3)
        g = Goals.toggle(g, 2, 10)
        assertEquals(listOf("week", "no date", "month"), Goals.view(g).map { it.text })
        // undo the tick
        assertTrue(Goals.toggle(g, 2, 11).none { it.done })
    }

    @Test fun goalsRoundTrip() {
        val g = Goals.toggle(Goals.add(Goals.add(emptyList(), "a", Goals.By.WEEK, fri, 1), "b", Goals.By.NONE, fri, 2), 1, 5)
        assertEquals(g, Goals.parse(Goals.write(g)))
        assertEquals(emptyList<Goals.Own>(), Goals.parse("not json"))
    }

    @Test fun studyTimeAddsAndForgetsOldDays() {
        val d = fri.toEpochDay()
        var t = Goals.addSeconds(emptyMap(), d, 50)
        t = Goals.addSeconds(t, d, 20)
        assertEquals(1, Goals.minutes(t, d))   // 70 s: one whole minute
        t = Goals.addSeconds(t, d - Goals.KEEP_DAYS, 600)   // already too old to keep
        t = Goals.addSeconds(t, d + 1, 1200)
        assertEquals(setOf(d, d + 1), t.keys)
        assertEquals(t, Goals.parseTime(Goals.writeTime(t)))
        assertEquals(listOf(0, 0, 0, 0, 0, 1, 20), Goals.lastDays(t, d + 1).map { it.second })
    }

    @Test fun onlyStudyScreensCount() {
        for (r in listOf(Route.Learn("p", 1), Route.Practice("p", null), Route.Words("body"), Route.Reading, Route.Chat, Route.Scene("p", 1)))
            assertTrue("$r", Goals.counts(r))
        for (r in listOf(Route.Home, Route.Me, Route.Settings, Route.Words(null), Route.Chapter("p", 1), Route.MyGoals, Route.MyDiary))
            assertTrue("$r", !Goals.counts(r))
    }

    @Test fun goalStoreInKeyValue() {
        val s = GoalStore(MapKeyValue())
        assertEquals(0, s.daily)
        s.daily = 20
        s.addSeconds(5, 90); s.update { Goals.add(it, "x", Goals.By.NONE, fri, 1) }; s.cheered = 5
        assertEquals(20, s.daily); assertEquals(90, s.time()[5]); assertEquals(1, s.own().size); assertEquals(5, s.cheered)
        s.clear()
        assertEquals(0, s.daily); assertTrue(s.time().isEmpty()); assertTrue(s.own().isEmpty()); assertEquals(-1, s.cheered)
    }

    @Test fun diaryOnePagePerDay() {
        var p = Diary.put(emptyList(), Diary.Page(10, mood = 1, learned = "  magnets have two poles  ", at = 1))
        p = Diary.put(p, Diary.Page(10, mood = 0, learned = "magnets have two poles", hard = "why", at = 2))   // same day: replaced
        assertEquals(1, p.size); assertEquals(0, p.single().mood); assertEquals("why", p.single().hard)
        p = Diary.put(p, Diary.Page(9, mood = 9, next = "practise fractions"))   // a mood out of range is "not picked"
        assertEquals(-1, p.first { it.day == 9L }.mood)
        assertEquals(listOf(10L, 9L), Diary.view(p).map { it.day })
        // an emptied page goes
        p = Diary.put(p, Diary.Page(9, learned = "   "))
        assertEquals(listOf(10L), p.map { it.day })
        assertEquals("x".repeat(Diary.MAX_LEN), Diary.put(emptyList(), Diary.Page(1, learned = "x".repeat(5000))).single().learned)
    }

    @Test fun diaryCountsDaysAndRoundTrips() {
        val p = listOf(0L, 5L, 6L, 7L).fold(emptyList<Diary.Page>()) { acc, d -> Diary.put(acc, Diary.Page(d, mood = 2)) }
        assertEquals(3, Diary.daysWritten(p, today = 7))
        assertEquals(p, Diary.parse(Diary.write(p)))
        assertEquals(emptyList<Diary.Page>(), Diary.parse("{"))
    }

    @Test fun diaryStoreOnDisk() {
        val dir: File = Files.createTempDirectory("diary").toFile()
        val s = DiaryStore(dir)
        s.update { Diary.put(it, Diary.Page(3, learned = "a")) }
        assertEquals("a", DiaryStore(dir).all().single().learned)
        s.clear()
        assertTrue(DiaryStore(dir).all().isEmpty())
        dir.deleteRecursively()
    }

    @Test fun startersInBothLanguages() {
        for (part in listOf(Diary.LEARNED, Diary.HARD, Diary.NEXT)) {
            assertTrue(Diary.starters(part, "hi").isNotEmpty())
            assertTrue(Diary.starters(part, "en").all { it.endsWith(" ") })   // the child goes on typing after it
        }
    }
}
