package ai.anulm.mobile

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * The daily study reminder (UI point 62): one notification at [HOUR]:00, only on days the child has not studied
 * yet. Off until the child turns it on in Settings (Android 13+ then asks for the notification permission).
 *
 * Inexact like [Reminders]: AlarmManager.setWindow needs no exact-alarm permission, and the note comes within
 * [WINDOW_MS] after the hour. Each alarm arms the next day's; ReminderReceiver arms it again after a reboot.
 */
object StudyReminder {
    const val HOUR = 17
    const val ACTION = "ai.anulm.mobile.STUDY_REMINDER"
    private const val WINDOW_MS = 15 * 60_000L
    private const val REQUEST = 9_017
    private const val NOTE_ID = 9_017

    /** The next [hour]:00 strictly after [now]. Pure, for tests. */
    fun nextAt(now: LocalDateTime, hour: Int = HOUR): LocalDateTime {
        val today = now.toLocalDate().atTime(hour, 0)
        return if (now.isBefore(today)) today else today.plusDays(1)
    }

    /** Whether the reminder should show on [today]: not when the child already studied. Pure, for tests. */
    fun shouldShow(studied: Set<LocalDate>, today: LocalDate): Boolean = today !in studied

    private fun pending(ctx: Context): PendingIntent = PendingIntent.getBroadcast(ctx, REQUEST,
        Intent(ctx, ReminderReceiver::class.java).setAction(ACTION), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /** Arms the next reminder when the profile has it on, cancels it otherwise. */
    fun sync(ctx: Context, on: Boolean) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (!on) { am.cancel(pending(ctx)); return }
        val at = nextAt(LocalDateTime.now()).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        am.setWindow(AlarmManager.RTC_WAKEUP, at, WINDOW_MS, pending(ctx))
    }

    /** The alarm went off: shows the note unless today is already a study day, then arms tomorrow's. */
    fun fire(ctx: Context) {
        val store = ProfileStore(PrefsKeyValue.of(ctx))
        val p = store.load()
        if (!p.studyReminder) return
        if (shouldShow(store.studiedDays(), LocalDate.now())) {
            Reminders.channel(ctx)
            val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            val hello = p.name.ifBlank { "दोस्त" }
            val n = android.app.Notification.Builder(ctx, Reminders.CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_anu)
                .setContentTitle("$hello, पढ़ाई का समय! · Time to study")
                .setContentText("आज का पाठ बस 5 मिनट का है। · Today's lesson takes 5 minutes.")
                .setContentIntent(open).setAutoCancel(true).build()
            try { (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(NOTE_ID, n) }
            catch (_: SecurityException) { }          // notifications turned off: nothing to show
        }
        sync(ctx, true)
    }
}
