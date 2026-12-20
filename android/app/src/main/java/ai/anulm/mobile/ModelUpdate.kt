package ai.anulm.mobile

import ai.anulm.sdk.ModelManifest
import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * A newer model than the one on the phone (Pawan, 20 Dec 2026: "कोई नया मॉडल आ गया … डाउनलोड करने का अपग्रेड
 * करने का"). A newer model comes two ways:
 *  - an app update brings a newer bundled model_manifest.json;
 *  - the bundled manifest's optional "latest" url names a manifest of the same form, checked at most once a day
 *    while the app is open (a 1 KB public file; nothing about the child is sent). A newer one found there is kept
 *    ([saved]) and becomes the manifest the app downloads.
 * The model in use keeps working while the new one downloads into its own folder ([nextDir]); once it is in and
 * checked it takes the old one's place ([swap]) and अनु reloads.
 */
object ModelUpdate {
    private const val SAVED = "model_latest.json"
    private const val STAMP = "version"
    private const val DAY_MS = 24 * 3600_000L
    private const val MAX_BYTES = 64 * 1024

    /** "v23" is newer than "v17" (the numbers in the names compared; names without one are never newer). */
    fun newer(a: String, than: String): Boolean {
        fun n(s: String) = Regex("""\d+""").findAll(s).map { it.value.toLong() }.toList()
        val x = n(a); val y = n(than)
        if (x.isEmpty() || y.isEmpty()) return false
        for (i in 0 until maxOf(x.size, y.size)) {
            val p = x.getOrElse(i) { 0 }; val q = y.getOrElse(i) { 0 }
            if (p != q) return p > q
        }
        return false
    }

    fun nextDir(ctx: Context) = File(ctx.noBackupFilesDir, "model_dl_next")
    private fun savedFile(ctx: Context) = File(ctx.filesDir, SAVED)

    /** The newer manifest found online earlier, if it is still newer than the bundled one. */
    fun saved(ctx: Context, bundled: ModelManifest): ModelManifest? = runCatching {
        ModelManifest.parse(savedFile(ctx).readText()).takeIf { newer(it.version, bundled.version) && !it.placeholder }
    }.getOrNull()

    /** The version of the model downloaded into [dir], or null when unknown (copied in, or downloaded before
     *  versions were written). */
    fun version(dir: File): String? = File(dir, STAMP).takeIf { it.isFile }?.readText()?.trim()?.ifEmpty { null }
    fun stamp(dir: File, version: String) = runCatching { File(dir, STAMP).writeText(version) }

    /** Asks the "latest" url for a newer manifest, at most once a day; true when a newer one was found and kept. */
    fun check(ctx: Context, latestUrl: String?, bundled: ModelManifest): Boolean {
        if (latestUrl.isNullOrBlank() || !latestUrl.startsWith("https://")) return false
        val prefs = ctx.getSharedPreferences("model_update", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (now - prefs.getLong("checked", 0) < DAY_MS) return false
        prefs.edit().putLong("checked", now).apply()
        return try {
            val c = URL(latestUrl).openConnection() as HttpURLConnection
            c.connectTimeout = 10_000; c.readTimeout = 10_000
            c.instanceFollowRedirects = true
            if (c.responseCode != 200) return false
            val text = c.inputStream.use { it.readNBytes(MAX_BYTES + 1) }.takeIf { it.size <= MAX_BYTES }?.decodeToString() ?: return false
            val m = ModelManifest.parse(text)
            val ok = newer(m.version, bundled.version) && !m.placeholder && m.files.all { it.url.startsWith("https://") }
            if (ok) savedFile(ctx).writeText(text)
            ok
        } catch (e: Exception) { false }
    }

    /** Puts the finished download in [next] in the place of the model in [current]. */
    fun swap(next: File, current: File): Boolean {
        val old = File(current.parentFile, current.name + "_old")
        old.deleteRecursively()
        if (current.exists() && !current.renameTo(old)) return false
        if (!next.renameTo(current)) { old.renameTo(current); return false }
        old.deleteRecursively()
        return true
    }
}
