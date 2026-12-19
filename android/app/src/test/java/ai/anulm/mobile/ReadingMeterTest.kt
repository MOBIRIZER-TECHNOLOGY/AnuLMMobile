package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ReadingMeterTest {
    private val passages = ReadingMeter.parse(File("src/main/assets/read_meter_hi_v1.json").readText())

    @Test fun everyLevelHasPassagesThatGrow() {
        for (lv in 1..ReadingMeter.LEVELS) assertTrue("level $lv", passages.count { it.level == lv } >= 2)
        val avg = (1..ReadingMeter.LEVELS).map { lv -> passages.filter { it.level == lv }.map { ReadAloud.words(it.text).size }.average() }
        assertEquals(avg.sorted(), avg)
        // a level-3 passage is longer than a Class 3 child reads in a minute at the target, so the minute decides
        assertTrue(passages.filter { it.level == 3 }.all { ReadAloud.words(it.text).size > 60 })
    }

    @Test fun targetsAndLevels() {
        assertNull(ReadingMeter.target(1))
        assertEquals(45, ReadingMeter.target(2))
        assertEquals(60, ReadingMeter.target(3))
        assertEquals(60, ReadingMeter.target(8))
        assertEquals(4, ReadingMeter.levelFor(9))
        val a = ReadingMeter.next(passages, 2, null)!!
        val b = ReadingMeter.next(passages, 2, a.id)!!
        assertTrue(a.id != b.id && b.level == 2)
        assertEquals(a.id, ReadingMeter.next(passages, 2, b.id)!!.id)      // round the list
    }

    @Test fun stoppingEarlyIsNotAMistake() {
        val p = "मेरे घर एक गाय है। गाय का रंग सफ़ेद है। वह घास खाती है।"
        // read the first 8 words in 6 s, one of them said differently
        val s = ReadingMeter.score(p, "मेरे घर एक गाय है गाय का लाल", 6.0, 2)!!
        assertEquals(8, s.reached)
        assertEquals(7, s.right)
        assertEquals(87, s.accuracy)
        assertEquals(70, s.wcpm)
        assertEquals(ReadingMeter.Band.MET, s.band)
        // shown as printed: nukta and the full stop kept
        assertEquals(listOf("मेरे", "घर", "एक", "गाय", "है।", "गाय", "का", "रंग"), s.shown)
    }

    @Test fun printedSplitMatchesTheMatcher() {
        for (p in passages) assertEquals(p.id, ReadAloud.words(p.text).size, ReadingMeter.printed(p.text).size)
    }

    @Test fun bands() {
        val p = passages.first { it.level == 3 }.text
        val first20 = ReadAloud.words(p).take(20).joinToString(" ")
        assertEquals(ReadingMeter.Band.MET, ReadingMeter.score(p, first20, 20.0, 3)!!.band)        // 60 a minute
        assertEquals(ReadingMeter.Band.GROWING, ReadingMeter.score(p, first20, 30.0, 3)!!.band)    // 40
        assertEquals(ReadingMeter.Band.START, ReadingMeter.score(p, first20, 60.0, 3)!!.band)      // 20
        assertNull(ReadingMeter.score(p, first20, 2.0, 3))
        assertNull(ReadingMeter.score(p, "बिल्ली कूदी", 10.0, 3))
        assertNotNull(ReadingMeter.score(p, first20, 10.0, 1))
    }

    @Test fun logKeepsTheLast30() {
        val log = ReadingMeter.Log(MapKeyValue())
        repeat(35) { log.add(ReadingMeter.Entry(20_000L + it, 3, 40 + it, 90)) }
        assertEquals(30, log.all().size)
        assertEquals(74, log.last()!!.wcpm)
        log.clear()
        assertTrue(log.all().isEmpty())
    }
}
