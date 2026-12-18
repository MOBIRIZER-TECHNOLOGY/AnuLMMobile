package ai.anulm.mobile

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Test

class DepthTest {
    private val card = IntSize(200, 100)

    @Test fun centreDoesNotTilt() = assertEquals(0f to 0f, tiltFor(Offset(100f, 50f), card, 7f).let { (a, b) -> a + 0f to b + 0f })
    @Test fun topLeftCornerTiltsUpAndRight() = assertEquals(-7f to 7f, tiltFor(Offset(0f, 0f), card, 7f))
    @Test fun bottomRightCornerTiltsTheOtherWay() = assertEquals(7f to -7f, tiltFor(Offset(200f, 100f), card, 7f))
    @Test fun outsideTheCardIsClamped() = assertEquals(7f to -7f, tiltFor(Offset(900f, 900f), card, 7f))
    @Test fun noSizeYetNoTilt() = assertEquals(0f to 0f, tiltFor(Offset(5f, 5f), IntSize.Zero, 7f))
}
