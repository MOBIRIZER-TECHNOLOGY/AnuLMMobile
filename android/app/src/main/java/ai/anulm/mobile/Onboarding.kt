package ai.anulm.mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Classes 1-12 as big coloured tiles, the chosen one ringed. A class with no chapters on the phone says "soon" (once
 * [loaded], so nothing flickers at start) but can still be picked. Used by Settings (onboarding is VoiceOnboarding).
 */
@Composable
fun ClassGrid(lang: String, cls: Int, ready: Set<Int>, loaded: Boolean, onPick: (Int) -> Unit) {
    Grid(Profile.CLASSES.toList(), columns = 4, gap = 10.dp) { c, m ->
        val soon = loaded && c !in ready
        val look = ClassArt.of(c)
        val words = tr(lang, look.en, look.hi)
        val t = tr(lang, "Class $c", "कक्षा $c")
        // a fixed height, not a ratio: on the narrower onboarding page a ratio cut the bottom line in half
        // B158: grows with a large font instead of clipping; the intrinsic height keeps fillMaxSize inside from taking the whole sheet
        TapCard({ onPick(c) }, m.height(IntrinsicSize.Min).heightIn(min = 128.dp),
            color = Color(look.color), shape = Corner.XL,
            label = "$t, $words" + if (soon) tr(lang, ", coming soon", ", जल्द आ रही है") else "") {
            Box(Modifier.fillMaxSize().background(look.brush)) {
                // the class's picture, large and faint behind, as on the subject cards
                Text(look.emoji, fontSize = Glyph.Hero, modifier = Modifier.align(Alignment.BottomEnd).offset(x = 14.dp, y = 12.dp).alpha(0.22f))
                // C89: the same room for the "soon" band on every tile, so the numbers of a row line up
                Column(Modifier.fillMaxSize().padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 22.dp)
                    .then(if (cls == c) Modifier.border(3.dp, Color.White, Corner.L) else Modifier)
                    .semantics { selected = cls == c }.padding(horizontal = 2.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(look.emoji, fontSize = Glyph.M, lineHeight = 26.sp)
                    Text("$c", style = MaterialTheme.typography.headlineMedium.copy(lineHeight = 30.sp), fontWeight = FontWeight.Black, color = Color.White)
                    // B159; C89: two lines kept on every tile, so a row is one height
                    Text(words, style = MaterialTheme.typography.labelSmall.fit(words), color = Color.White, fontWeight = FontWeight.SemiBold,
                        minLines = 2, maxLines = 2, lineHeight = 14.sp, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
                // "soon" as a band along the bottom, clear of the picture and the number
                if (soon) Text(tr(lang, "soon", "जल्द"), style = MaterialTheme.typography.labelSmall.fit(tr(lang, "soon", "जल्द")), fontWeight = FontWeight.Bold,
                    color = Color.White, textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.22f)))
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    val note = tr(lang, "Classes marked \"soon\" have no chapters yet, but you can ask anything.",
        "\"जल्द\" वाली कक्षाओं के अध्याय अभी नहीं हैं, पर कुछ भी पूछो।")
    Text(note, style = MaterialTheme.typography.bodySmall.fit(note), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth())
}

/** Twelve avatars in a grid; the chosen one has a ring and grows a little. */
@Composable
fun AvatarPicker(selected: Int, lang: String, onPick: (Int) -> Unit) {
    Grid(Avatars.ALL.indices.toList(), columns = 4, gap = 10.dp) { i, m ->
        val on = i == selected
        val a = Avatars.of(i)
        val s by androidx.compose.animation.core.animateFloatAsState(if (on) 1.08f else 1f, label = "av")
        Box(m.aspectRatio(1f), contentAlignment = Alignment.Center) {
            TapCard({ onPick(i) }, Modifier.fillMaxSize().graphicsLayer { scaleX = s; scaleY = s }, color = Color(a.color), shape = CircleShape,
                label = tr(lang, a.en, a.hi), role = Role.RadioButton) {
                Box(Modifier.fillMaxSize().then(if (on) Modifier.border(4.dp, MaterialTheme.colorScheme.onBackground, CircleShape) else Modifier)
                    .semantics { this.selected = on }, contentAlignment = Alignment.Center) { Text(a.emoji, fontSize = Glyph.XL) }
            }
        }
    }
}
