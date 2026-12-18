package ai.anulm.study

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class EventsTest {
    @get:Rule val tmp = TemporaryFolder()

    private class Memory : EventSink { val all = mutableListOf<Event>(); override fun write(event: Event) { all += event } }

    @Test fun eventRoundTripsThroughJson() {
        val e = Event(42, EventType.QUESTION_ASKED, mapOf(EventKey.CLASS_ID to "6", EventKey.LENGTH to "17"))
        assertEquals(e, Event.fromJson(e.toJson()))
    }

    @Test fun fileKeepsNewestFirstRotatesAndSkipsCutLines() {
        val dir = tmp.newFolder(); val f = FileEventSink(dir, maxBytes = 200)
        repeat(20) { f.write(Event(it.toLong(), EventType.LESSON_OPENED, mapOf(EventKey.LESSON_ID to "l$it"))) }
        assertTrue(dir.listFiles()!!.sumOf { it.length() } < 600)
        File(dir, "events.jsonl").appendText("{\"t\":1,\"ty")
        assertEquals(19L, f.recent().first().timeMs)
        val lines = f.export().lines().filter { it.isNotBlank() }
        assertEquals(19L, Event.fromJson(lines[lines.size - 2])!!.timeMs)   // oldest first; the cut line stays last
        f.clear()
        assertTrue(f.recent().isEmpty())
    }

    @Test fun failingSinkDoesNotStopTheOthers() {
        val errors = mutableListOf<Throwable>(); val good = Memory()
        val log = EventLog(listOf(object : EventSink { override fun write(event: Event) = error("disk full") }, good), onSinkError = { errors += it })
        log.log(EventType.MODEL_LOADED)
        assertTrue(log.flush())
        assertEquals(1, good.all.size); assertEquals(1, errors.size)
    }

    @Test fun errorKeepsOnlyTheExceptionClass() {
        val sink = Memory(); val log = EventLog(listOf(sink))
        log.error("answer", IllegalStateException("what the child typed"))
        assertTrue(log.flush())
        val e = sink.all.single()
        assertEquals(mapOf(EventKey.WHERE to "answer", EventKey.ERROR_TYPE to "IllegalStateException"), e.details)
        assertFalse(e.toJson().contains("child"))
    }

    @Test fun crashIsWrittenWithoutItsMessageThenPassedOn() {
        val sink = Memory(); var passed = false
        EventLog(listOf(sink)).crashHandler { _, _ -> passed = true }
            .uncaughtException(Thread.currentThread(), IllegalStateException("child's question"))
        assertTrue(passed)
        assertEquals(EventType.CRASH, sink.all.single().type)
        assertFalse(sink.all.single().toJson().contains("child's question"))
    }
}
