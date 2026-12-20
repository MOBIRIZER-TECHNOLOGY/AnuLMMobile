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
 * The daily study reminder (UI point 62): one notification at the child's hour ([HOURS]: 4, 5 or 7 pm), only on
 * days the child has not studied yet. Off until the child turns it on in Settings (Android 13+ then asks for the
 * notification permission). What it says ([note]) carries the child's streak or their nearest open goal (Pawan,
 * 20 Dec 2026: notifications that bring the child back), all made on the phone: nothing comes from a server.
 *
 * Inexact like [Reminders]: AlarmManager.setWindow needs no exact-alarm permission, and the note comes within
 * [WINDOW_MS] after the hour. Each alarm arms the next day's; ReminderReceiver arms it again after a reboot.
 */
object StudyReminder {
    const val HOUR = 17
    val HOURS = listOf(16, 17, 19)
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

    /** Days in a row studied, up to yesterday (the reminder comes on a day not studied yet). Pure, for tests. */
    fun streak(studied: Set<LocalDate>, today: LocalDate): Int =
        generateSequence(today.minusDays(1)) { it.minusDays(1) }.takeWhile { it in studied }.count()

    /** The note's title and text, Hindi first then English. A streak of 2 days or more is the hook; else the
     *  nearest open goal (with a date, at most 7 days off); else the plain line. Pure, for tests. */
    fun note(name: String, streak: Int, goals: List<Goals.Own>, today: LocalDate): Pair<String, String> {
        val hello = name.ifBlank { "दोस्त" }
        val goal = goals.filter { !it.done && it.dueDay != null && it.dueDay - today.toEpochDay() in 0..7 }.minByOrNull { it.dueDay!! }
        return when {
            streak >= 2 -> "🔥 $hello, $streak दिन से लगातार! · $streak days in a row!" to
                "आज 5 मिनट पढ़ो, गिनती ${streak + 1} हो जाएगी। · Study 5 minutes today to make it ${streak + 1}."
            goal != null -> {
                val left = goal.dueDay!! - today.toEpochDay()
                val whenHi = when (left) { 0L -> "आज"; 1L -> "कल"; else -> "$left दिन में" }
                val whenEn = when (left) { 0L -> "today"; 1L -> "tomorrow"; else -> "in $left days" }
                "🎯 $hello, तुम्हारा लक्ष्य · Your goal" to "${goal.text} ($whenHi · $whenEn)"
            }
            else -> "$hello, पढ़ाई का समय! · Time to study" to "आज का पाठ बस 5 मिनट का है। · Today's lesson takes 5 minutes."
        }
    }

    private fun pending(ctx: Context): PendingIntent = PendingIntent.getBroadcast(ctx, REQUEST,
        Intent(ctx, ReminderReceiver::class.java).setAction(ACTION), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /** Arms the next reminder at [hour] when the profile has it on, cancels it otherwise. */
    fun sync(ctx: Context, on: Boolean, hour: Int = HOUR) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (!on) { am.cancel(pending(ctx)); return }
        val at = nextAt(LocalDateTime.now(), hour.takeIf { it in HOURS } ?: HOUR).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        am.setWindow(AlarmManager.RTC_WAKEUP, at, WINDOW_MS, pending(ctx))
    }

    /** The alarm went off: shows the note unless today is already a study day, then arms tomorrow's. */
    fun fire(ctx: Context) {
        val store = ProfileStore(PrefsKeyValue.of(ctx))
        val p = store.load()
        if (!p.studyReminder) return
        val today = LocalDate.now()
        val studied = store.studiedDays()
        if (shouldShow(studied, today)) {
            Reminders.channel(ctx)
            val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            val (title, text) = note(p.name, streak(studied, today), GoalStore(store.kv).own(), today)
            val n = android.app.Notification.Builder(ctx, Reminders.CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_anu)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(android.app.Notification.BigTextStyle().bigText(text))
                .setContentIntent(open).setAutoCancel(true).build()
            try { (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(NOTE_ID, n) }
            catch (_: SecurityException) { }          // notifications turned off: nothing to show
        }
        sync(ctx, true, p.reminderHour)
    }
}
