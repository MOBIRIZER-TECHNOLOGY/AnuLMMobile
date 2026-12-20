package ai.anulm.mobile

import ai.anulm.sdk.ModelDownloader
import ai.anulm.sdk.ModelManifest
import android.content.Context
import android.os.StatFs
import java.io.File

/**
 * Where the model file is, in order:
 *  1. the app's external files folder: a developer's `adb push`, or "Choose model file";
 *  2. the copy unpacked from the app bundle's install-time asset pack (model_pack), in no-backup
 *     private storage, stamped with the app version that unpacked it;
 *  3. Offline mode's download (the SDK's ModelDownloader): the files in assets/model_manifest.json,
 *     each renamed into place only after its SHA-256 matched, in no-backup private storage.
 *
 * ExecuTorch opens a model by file path (and maps it into memory), so the model cannot be used from
 * inside the installed pack; it is copied out once, on first launch and after an app update. Copying
 * goes to a temporary name and is renamed when complete, so an interrupted copy is redone, never used.
 */
object ModelStore {
    private const val PACK_DIR = "model"
    private const val MARGIN = 64L shl 20        // keep this much free after the copy

    fun external(ctx: Context) = File(ctx.getExternalFilesDir(null), "anulm.pte")
    fun downloadDir(ctx: Context) = File(ctx.noBackupFilesDir, "model_dl")

    /** The model Offline mode downloads. A debug build reads a developer's manifest from the external files
     *  folder first (model_manifest.json, e.g. pointing at a server on the PC through adb reverse). */
    fun manifest(ctx: Context): ModelManifest {
        val bundled = ModelManifest.parse(manifestText(ctx))
        return ModelUpdate.saved(ctx, bundled) ?: bundled
    }

    private fun manifestText(ctx: Context): String {
        val dev = File(ctx.getExternalFilesDir(null), "model_manifest.json")
        return if (BuildConfig.DEBUG && dev.isFile) dev.readText()
               else ctx.assets.open("model_manifest.json").bufferedReader().readText()
    }

    /** Asks the manifest's "latest" url for a newer model (ModelUpdate), at most once a day. */
    fun checkLatest(ctx: Context): Boolean = runCatching {
        val text = manifestText(ctx)
        ModelUpdate.check(ctx, org.json.JSONObject(text).optString("latest"), ModelManifest.parse(text))
    }.getOrDefault(false)

    /** The newer model to offer when the model in use is an older download; null otherwise (none newer, or a
     *  model copied in by hand, whose version is not known). */
    fun upgrade(ctx: Context): ModelManifest? {
        if (external(ctx).exists()) return null
        val m = manifest(ctx); val d = downloadDir(ctx)
        if (downloader().ready(m, d) || !older(d)) return null
        return m.takeIf { ModelUpdate.version(d)?.let { v -> ModelUpdate.newer(m.version, v) } ?: true }
    }

    /** A whole model from an earlier manifest is in [d] (each file's checksum record written when it was done). */
    private fun older(d: File) = File(d, "anulm.pte").isFile && File(d, "anulm.pte.sha256").isFile

    fun downloader() = ModelDownloader(freeBytes = { StatFs(it.path).availableBytes }, marginBytes = MARGIN)
    private fun unpackedDir(ctx: Context) = File(ctx.noBackupFilesDir, PACK_DIR)
    private fun stamp(ctx: Context) = File(unpackedDir(ctx), "unpacked.version")

    @Suppress("DEPRECATION")
    private fun version(ctx: Context): String =
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).let { "${it.versionCode}:${it.lastUpdateTime}" }

    /** The bundle carries the model (installed from an AAB / Play); false for a plain APK. */
    fun packed(ctx: Context): Boolean = ctx.assets.list(PACK_DIR)?.contains("anulm.pte") == true

    /** A ready model file, or null when none is ready (see [packed] / [unpack]). */
    fun find(ctx: Context): File? {
        external(ctx).takeIf { it.exists() }?.let { return it }
        val f = File(unpackedDir(ctx), "anulm.pte")
        if (f.exists() && stamp(ctx).exists() && stamp(ctx).readText() == version(ctx)) return f
        val d = downloadDir(ctx)
        // an older model downloaded earlier keeps working until the newer one is in (upgrade)
        return runCatching { if (downloader().ready(manifest(ctx), d) || older(d)) File(d, "anulm.pte") else null }.getOrNull()
    }

    /** Size of the packed model in bytes, or -1 when the pack stores it compressed. */
    fun packedSize(ctx: Context): Long =
        try { ctx.assets.openFd("$PACK_DIR/anulm.pte").use { it.length } } catch (_: Exception) { -1L }

    /**
     * Copies the packed model (and its .json) into private storage. [progress] gets bytes done and
     * the total (-1 if unknown). Throws with a plain message when there is not enough space.
     */
    fun unpack(ctx: Context, progress: (Long, Long) -> Unit): File {
        val dir = unpackedDir(ctx)
        dir.deleteRecursively()                  // an older version's copy, or a broken one
        dir.mkdirs()
        val total = packedSize(ctx)
        val need = (if (total > 0) total else 600L shl 20) + MARGIN
        val free = StatFs(dir.path).availableBytes
        if (free < need) throw NotEnoughSpace(need shr 20, free shr 20)
        for (name in listOf("anulm.json", "anulm.pte")) {
            if (ctx.assets.list(PACK_DIR)?.contains(name) != true) continue
            val tmp = File(dir, "$name.part")
            var done = 0L
            ctx.assets.open("$PACK_DIR/$name").use { inp -> tmp.outputStream().use { out ->
                val buf = ByteArray(4 shl 20)
                while (true) {
                    val k = inp.read(buf); if (k < 0) break
                    out.write(buf, 0, k); done += k
                    if (name.endsWith(".pte")) progress(done, total)
                }
                out.fd.sync()
            } }
            if (!tmp.renameTo(File(dir, name))) throw IllegalStateException("Could not save $name")
        }
        stamp(ctx).writeText(version(ctx))
        return File(dir, "anulm.pte")
    }
}

/** The phone has too little free space for the model; sizes in MB. */
class NotEnoughSpace(val needMb: Long, val freeMb: Long) :
    IllegalStateException("Not enough free space to set up the model: needs $needMb MB, $freeMb MB free")

/**
 * What the child sees when the model does not load (UI point 85): a plain sentence for a full phone, the exception's
 * class name otherwise (its message can carry file paths), and the whole error in debug builds.
 */
fun loadErrorText(e: Throwable, hi: Boolean, debug: Boolean): String {
    val full = e is NotEnoughSpace || generateSequence(e) { it.cause }.any { it.message?.contains("ENOSPC") == true }
    if (full) {
        val mb = (e as? NotEnoughSpace)?.let { it.needMb - it.freeMb }?.takeIf { it > 0 }
        return if (hi) "फ़ोन में जगह कम है।" + (mb?.let { " लगभग $it MB खाली करो" } ?: " कुछ फ़ोटो या वीडियो हटाओ") + ", फिर ऐप दोबारा खोलो।"
        else "The phone is nearly full." + (mb?.let { " Free about $it MB" } ?: " Remove some photos or videos") + ", then open the app again."
    }
    return if (debug) e.toString() else e.javaClass.simpleName
}
