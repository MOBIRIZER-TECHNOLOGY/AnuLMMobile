package ai.anulm.mobile

import android.content.Context

/**
 * A model that crashes the app while it loads (found on the 2 GB check, 20 Dec: an emulator CPU that reports SME2 but
 * cannot run it; on a phone the same would come from a damaged model file or a CPU the runtime gets wrong) must not
 * take the whole app down at every start: the books, lessons, practice and words need no model. A mark is written to
 * disk just before the native load and cleared after it; a mark still there at the next start means the load died.
 * After [LIMIT] such starts in a row the model is not loaded, the child is told kindly, and a grown-up can try again.
 * From Android 11 the phone says why the app last ended, so only a native crash counts (not the child closing the app
 * while अनु was waking up). [decide] is pure, so ModelGuardTest runs it on the PC.
 */
object ModelGuard {
    const val LIMIT = 2
    private const val PREFS = "model_guard"
    private const val LOADING = "loading"
    private const val CRASHES = "crashes"

    /** Whether to load the model now, and the crash count to keep. [cutOff]: the last load never finished;
     *  [nativeCrash]: the phone's own reason for the last exit (null before Android 11: then a cut-off counts). */
    fun decide(cutOff: Boolean, nativeCrash: Boolean?, crashes: Int, retry: Boolean): Pair<Boolean, Int> {
        // a grown-up's retry gets one more try: if that crashes too, the next start stops again at once
        val n = if (retry) LIMIT - 1 else crashes + if (cutOff && nativeCrash != false) 1 else 0
        return (n < LIMIT) to n
    }

    /** Called before the native load: false when the model should stay off (it crashed the app [LIMIT] times). */
    fun begin(ctx: Context, retry: Boolean): Boolean {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val (go, n) = decide(p.getBoolean(LOADING, false), lastExitNativeCrash(ctx), p.getInt(CRASHES, 0), retry)
        // commit, not apply: a native crash a moment later must find the mark on disk
        p.edit().putInt(CRASHES, n).putBoolean(LOADING, go).commit()
        return go
    }

    /** Called when the load finished (or failed without a crash): the mark and the count go. */
    fun end(ctx: Context) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(LOADING, false).putInt(CRASHES, 0).commit()
    }

    private fun lastExitNativeCrash(ctx: Context): Boolean? {
        if (android.os.Build.VERSION.SDK_INT < 30) return null
        return runCatching {
            val am = ctx.getSystemService(android.app.ActivityManager::class.java)
            val last = am.getHistoricalProcessExitReasons(ctx.packageName, 0, 1).firstOrNull() ?: return null
            last.reason == android.app.ApplicationExitInfo.REASON_CRASH_NATIVE
        }.getOrNull()
    }
}
