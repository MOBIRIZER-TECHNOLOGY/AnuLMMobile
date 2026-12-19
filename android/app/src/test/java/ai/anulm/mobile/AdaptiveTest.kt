package ai.anulm.mobile

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/** Phone and tablet widths (Adaptive.kt), with the two test tablets' sizes: 8" 1200×1920 at 280 dpi, 10" at 240 dpi. */
class AdaptiveTest {
    @Test fun widthClasses() {
        assertEquals(WidthClass.COMPACT, WidthClass.of(411.dp))    // the Pixel 7 test phone
        assertEquals(WidthClass.MEDIUM, WidthClass.of(686.dp))     // 8" upright
        assertEquals(WidthClass.MEDIUM, WidthClass.of(800.dp))     // 10" upright
        assertEquals(WidthClass.EXPANDED, WidthClass.of(1097.dp))  // 8" on its side
        assertEquals(WidthClass.EXPANDED, WidthClass.of(1280.dp))  // 10" on its side
    }

    @Test fun gridColumnsGrowWithWidth() {
        assertEquals(4, gridColumns(4, 380.dp))
        assertEquals(6, gridColumns(4, 650.dp))
        assertEquals(8, gridColumns(4, 960.dp))
        assertEquals(3, gridColumns(2, 650.dp))
        assertEquals(4, gridColumns(2, 960.dp))
    }

    @Test fun readingScreensAreNarrowerThanHubs() {
        assertEquals(ContentWidth.READ, ContentWidth.of(Route.Settings))
        assertEquals(ContentWidth.READ, ContentWidth.of(Route.Learn("class6_science", 4)))
        assertEquals(ContentWidth.HUB, ContentWidth.of(Route.Home))
    }
}
