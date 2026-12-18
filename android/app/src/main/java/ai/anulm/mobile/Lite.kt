package ai.anulm.mobile

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * The lite look (research point 10): on a phone with little memory, the model needs every megabyte and a slow GPU
 * drops frames on moving pictures and soft shadows, so they are turned off there: no looping motion, no depth
 * shadows, अनु stands still. Settings › "चमक-दमक" can force it either way. Pure apart from [deviceIsSmall], so
 * LiteTest runs it on the PC.
 */
object Lite {
    const val AUTO = ""; const val ON = "lite"; const val OFF = "full"
    val ALL = listOf(AUTO, ON, OFF)

    /** Below this much memory a phone counts as small: a "3 GB" phone reports about 2.8 GB, a "4 GB" one 3.6 GB,
     *  so this is the "under 3 GB" class (a 3 GB phone stays full, a 2 GB one is lite). */
    const val SMALL_RAM = 2_500L shl 20

    fun small(totalMem: Long, lowRamFlag: Boolean) = lowRamFlag || totalMem in 1 until SMALL_RAM

    /** Lite or not, from the setting and the phone. */
    fun on(setting: String, small: Boolean) = when (setting) { ON -> true; OFF -> false; else -> small }

    fun deviceIsSmall(ctx: android.content.Context): Boolean {
        val am = ctx.getSystemService(android.app.ActivityManager::class.java) ?: return false
        val mi = android.app.ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        return small(mi.totalMem, am.isLowRamDevice)
    }
}

/** True while the lite look is on (provided by MainActivity). */
val LocalLite = staticCompositionLocalOf { false }
