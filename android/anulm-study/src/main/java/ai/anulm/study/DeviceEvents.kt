package ai.anulm.study

import android.content.Context
import android.util.Log
import java.io.File

/** The app's one event log: logcat (tag `AnuLMStudy`) plus a private file that is never backed up. */
class DeviceEvents private constructor(val file: FileEventSink, val log: EventLog) {
    companion object {
        private const val TAG = "AnuLMStudy"
        @Volatile private var one: DeviceEvents? = null

        /** Made on first use, once per process. From then on an uncaught exception is recorded as CRASH before the
         *  handler that was installed earlier runs. */
        fun get(ctx: Context): DeviceEvents = one ?: synchronized(this) { one ?: make(ctx.applicationContext).also { one = it } }

        private fun make(ctx: Context): DeviceEvents {
            val file = FileEventSink(File(ctx.noBackupFilesDir, "events"))
            val logcat = object : EventSink { override fun write(event: Event) { Log.i(TAG, event.toJson()) } }
            val log = EventLog(listOf(logcat, file), onSinkError = { Log.w(TAG, "Event not recorded", it) })
            Thread.setDefaultUncaughtExceptionHandler(log.crashHandler(Thread.getDefaultUncaughtExceptionHandler()))
            return DeviceEvents(file, log)
        }
    }
}
