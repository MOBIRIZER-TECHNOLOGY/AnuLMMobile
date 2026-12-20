package ai.anulm.mobile

/**
 * What the model download needs, shown before it starts (Pawan, 20 Dec 2026): a phone or tablet with at least
 * 4 GB of RAM, free space for the download, and internet once. Each need is checked against this phone. A phone
 * below a need is told so, not blocked: books, lessons and practice work without the model, and ModelGuard keeps
 * a model that crashes while loading from taking the app down. Pure apart from [phone], so NeedsTest runs it on
 * the PC.
 */
object Needs {
    const val MIN_RAM_GB = 4
    /** The same margin the downloader keeps free (anulm-sdk ModelDownloader.marginBytes). */
    const val MARGIN_MB = 64L
    private val SOLD_AS = listOf(1, 2, 3, 4, 6, 8, 12, 16, 24, 32)

    /** [ok] null: nothing to check on this phone. */
    data class Row(val need: String, val here: String?, val ok: Boolean?)

    /** The RAM a phone is sold with, from what Android reports: the system keeps some, so a "4 GB" phone reports
     *  about 3.5 GB and a "3 GB" one about 2.8 GB. 0 when unknown. */
    fun soldAsGb(totalMem: Long): Int {
        if (totalMem <= 0) return 0
        return SOLD_AS.firstOrNull { totalMem <= it.toLong() shl 30 } ?: (totalMem shr 30).toInt()
    }

    /** Free space the rest of the download needs, in MB, rounded up to tens. */
    fun spaceMb(totalMb: Long, doneMb: Long) = ((totalMb - doneMb).coerceAtLeast(0) + MARGIN_MB + 9) / 10 * 10

    fun rows(totalMem: Long, freeBytes: Long, totalMb: Long, doneMb: Long, hi: Boolean): List<Row> {
        val gb = soldAsGb(totalMem)
        val ram = Row(
            if (hi) "कम से कम $MIN_RAM_GB GB RAM वाला फ़ोन या टैबलेट" else "A phone or tablet with at least $MIN_RAM_GB GB of RAM",
            when {
                gb == 0 -> null
                gb >= MIN_RAM_GB -> if (hi) "इस फ़ोन में $gb GB है" else "This phone has $gb GB"
                else -> if (hi) "इस फ़ोन में $gb GB है: अनु धीमी चल सकती है या जाग न पाए। किताबें, पाठ और अभ्यास फिर भी चलेंगे।"
                        else "This phone has $gb GB: Anu may be slow or not wake up. Books, lessons and practice still work."
            },
            if (gb == 0) null else gb >= MIN_RAM_GB)
        val need = spaceMb(totalMb, doneMb)
        val freeMb = freeBytes shr 20
        val space = Row(
            if (hi) "फ़ोन में करीब $need MB खाली जगह" else "About $need MB of free space",
            when {
                freeBytes <= 0 -> null
                freeMb >= need -> if (hi) "${size(freeMb)} खाली है" else "${size(freeMb)} free"
                else -> if (hi) "अभी ${size(freeMb)} ही खाली है: कुछ फ़ोटो, वीडियो या ऐप हटाओ।"
                        else "Only ${size(freeMb)} free now: remove some photos, videos or apps."
            },
            if (freeBytes <= 0) null else freeMb >= need)
        val net = Row(
            if (hi) "इंटरनेट सिर्फ़ एक बार: $totalMb MB डाउनलोड, वाई-फ़ाई अच्छा रहेगा"
            else "Internet only once: a $totalMb MB download, Wi-Fi is best",
            null, null)
        return listOf(ram, space, net)
    }

    private fun size(mb: Long) =
        if (mb >= 1024) "%.1f GB".format(java.util.Locale.US, mb / 1024.0) else "$mb MB"

    /** This phone's total memory and the free space where the model is downloaded. */
    fun phone(ctx: android.content.Context): Pair<Long, Long> {
        val am = ctx.getSystemService(android.app.ActivityManager::class.java)
        val mem = am?.let { android.app.ActivityManager.MemoryInfo().also { mi -> it.getMemoryInfo(mi) }.totalMem } ?: 0L
        val dir = ModelStore.downloadDir(ctx).let { if (it.exists()) it else ctx.noBackupFilesDir }
        return mem to runCatching { dir.usableSpace }.getOrDefault(0L)
    }
}
