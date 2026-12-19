package ai.anulm.study

import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Every event the app records. README.md lists when each one is sent and what it carries. */
enum class EventType {
    CLASS_CHOSEN, CLASS_CHANGED, PACK_LOADED, LESSON_OPENED, LESSON_FINISHED, QUESTION_ASKED, ANSWER_SHOWN, VOICE_USED,
    MODEL_LOADED, SAFETY, ERROR, CRASH,
}

/**
 * The only details an event may carry. Children use this app, so there is deliberately no key for what
 * was typed, said, photographed or answered: only ids, sizes, timings and error class names.
 */
enum class EventKey { CLASS_ID, LESSON_ID, SOURCE, LENGTH, DURATION_MS, SIZE_MB, WHERE, ERROR_TYPE, STARS }

data class Event(val timeMs: Long, val type: EventType, val details: Map<EventKey, String> = emptyMap()) {
    fun toJson(): String = JSONObject().put("t", timeMs).put("type", type.name)
        .put("details", JSONObject(details.mapKeys { it.key.name })).toString()

    companion object {
        /** Null for a line that cannot be read, such as one cut short when the phone switched off. */
        fun fromJson(line: String): Event? = runCatching {
            val o = JSONObject(line)
            val d = o.getJSONObject("details")
            Event(o.getLong("t"), EventType.valueOf(o.getString("type")),
                d.keys().asSequence().associate { EventKey.valueOf(it) to d.getString(it) })
        }.getOrNull()
    }
}

/** Receives events. The app has only local sinks: nothing is sent off the phone. */
interface EventSink {
    fun write(event: Event)
}

/** JSON lines in [dir]. At [maxBytes] the file becomes the one older file, so at most twice that is kept. */
class FileEventSink(private val dir: File, private val maxBytes: Long = 512L * 1024) : EventSink {
    private val current = File(dir, "events.jsonl")
    private val older = File(dir, "events.1.jsonl")

    @Synchronized override fun write(event: Event) {
        dir.mkdirs()
        if (current.length() >= maxBytes) { older.delete(); current.renameTo(older) }
        current.appendText(event.toJson() + "\n")
    }

    /** The last [limit] events, newest first. */
    @Synchronized fun recent(limit: Int = 200): List<Event> =
        listOf(older, current).filter { it.isFile }.flatMap { it.readLines() }.takeLast(limit)
            .mapNotNull(Event::fromJson).asReversed()

    @Synchronized fun clear() { current.delete(); older.delete() }

    /** Both files, oldest first, as one JSON-lines text: what "Share" sends. */
    @Synchronized fun export(): String = listOf(older, current).filter { it.isFile }.joinToString("") { it.readText() }
}

/**
 * Records events on its own thread, so logging never holds up the screen. A failing sink is reported to
 * [onSinkError] and never reaches the caller.
 */
class EventLog(
    private val sinks: List<EventSink>,
    private val clock: () -> Long = System::currentTimeMillis,
    private val onSinkError: (Throwable) -> Unit = {},
) {
    private val writer = Executors.newSingleThreadExecutor { r -> Thread(r, "anulm-events").apply { isDaemon = true } }

    fun log(type: EventType, vararg details: Pair<EventKey, Any>) {
        val e = event(type, details)
        writer.execute { deliver(e) }
    }

    fun error(where: String, e: Throwable) =
        log(EventType.ERROR, EventKey.WHERE to where, EventKey.ERROR_TYPE to e.javaClass.simpleName)

    /** Waits for events logged so far, at most [timeoutMs]. False if they were not written in time. */
    fun flush(timeoutMs: Long = 1_000): Boolean =
        runCatching { writer.submit {}.get(timeoutMs, TimeUnit.MILLISECONDS) }.isSuccess

    /** Records an uncaught exception before the app closes, then lets the [previous] handler run as usual. */
    fun crashHandler(previous: Thread.UncaughtExceptionHandler?) = Thread.UncaughtExceptionHandler { t, e ->
        flush(500)
        val at = e.stackTrace.firstOrNull()?.let { "${it.className}.${it.methodName}:${it.lineNumber}" } ?: "unknown"
        // Written on this thread: the process may end before the writer thread runs again.
        deliver(event(EventType.CRASH, arrayOf(EventKey.WHERE to at, EventKey.ERROR_TYPE to e.javaClass.simpleName)))
        previous?.uncaughtException(t, e)
    }

    private fun event(type: EventType, details: Array<out Pair<EventKey, Any>>) =
        Event(clock(), type, details.associate { it.first to it.second.toString() })

    private fun deliver(e: Event) = sinks.forEach { s -> runCatching { s.write(e) }.onFailure(onSinkError) }
}
