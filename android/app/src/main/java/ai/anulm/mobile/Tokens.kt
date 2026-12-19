package ai.anulm.mobile

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Corner radii (UI point 68): seven steps in place of the nineteen the screens had drifted to. Pick by what the
 * shape is, not by its size in pixels. The first-run tour's big tiles (Welcome.kt) keep their own rounder corner.
 */
object Corner {
    val XS = RoundedCornerShape(8.dp)      // small marks, a picture's edge
    val S = RoundedCornerShape(12.dp)      // icon tiles up to ~40 dp, small chips
    val M = RoundedCornerShape(16.dp)      // fields, icon tiles ~48 dp, small cards
    val L = RoundedCornerShape(20.dp)      // list cards ([ListCardShape]), banners
    val XL = RoundedCornerShape(24.dp)     // cards, big buttons, panels
    val XXL = RoundedCornerShape(28.dp)    // sheets, dialogs, hero cards
    val Pill = RoundedCornerShape(50)      // chips, pill buttons, bars: round ends at any height
}

/**
 * Sizes for emoji and symbols used as pictures (🎯, ✓, ★): six steps. Words and numbers use the type roles
 * (MaterialTheme.typography) instead; a literal size is left only on brand art (the splash's wordmark, the tour's
 * अ, a subject's letter, a chapter's big watermark number) and on glyphs sized from their box.
 */
object Glyph {
    val S = 18.sp       // in a chip or a small round mark
    val M = 22.sp       // beside a title or a row's text
    val L = 26.sp       // on a big button, in an icon tile, a feedback line
    val XL = 30.sp      // a card's picture, a choice tile
    val XXL = 36.sp     // a card's hero, an empty state, a dialog's picture
    val Hero = 56.sp    // the one big picture of a screen
}
