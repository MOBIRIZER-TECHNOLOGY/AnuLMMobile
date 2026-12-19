package ai.anulm.mobile

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp

/** Shared pieces of the kid screens: press-to-shrink cards, rings, chips, avatar, top bar, entry animation. */

/** English or Hindi. */
fun tr(lang: String, en: String, hi: String) = if (lang == "hi") hi else en

private val DEVANAGARI = Regex("[\\u0900-\\u097F]")

/** A style fit for [text]: Hindi words get the Devanagari font and a tall enough line for their matras, even on the
 *  English screen (a Hindi chapter name in an English list). */
@Composable @ReadOnlyComposable
fun TextStyle.fit(text: String): TextStyle {
    if (!DEVANAGARI.containsMatchIn(text)) return this
    val size = if (fontSize.isSpecified) fontSize else 16.sp
    val min: TextUnit = (size.value * 1.65f).sp
    return copy(fontFamily = Devanagari, lineHeight = if (!lineHeight.isSpecified || lineHeight.value < min.value) min else lineHeight)
}

/** Shrinks a little while pressed, springs back: every big button and card. */
fun Modifier.pressScale(source: MutableInteractionSource): Modifier = composed {
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.95f else 1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), label = "press")
    graphicsLayer { scaleX = s; scaleY = s }
}

/** A card that can be tapped: rounded, tilts toward the finger when pressed (Depth.kt), one label for TalkBack. */
@Composable
fun TapCard(onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
            brush: Brush? = null, shape: RoundedCornerShape = RoundedCornerShape(24.dp), label: String? = null,
            role: Role = Role.Button, content: @Composable () -> Unit) {
    val src = remember { MutableInteractionSource() }
    Box(modifier.pressTilt(src).clip(shape)
        .then(if (brush != null) Modifier.background(brush) else Modifier.background(color))
        .clickable(src, androidx.compose.material3.ripple(), role = role, onClick = onClick)
        .then(if (label != null) Modifier.semantics(mergeDescendants = true) { contentDescription = label } else Modifier)) { content() }
}

/** B197: one corner radius for every list-row card (it was 22, 20, 18 or 16). */
val ListCardShape = RoundedCornerShape(20.dp)

fun subjectBrush(st: SubjectStyle) = Brush.linearGradient(listOf(Color(st.color), Color(st.color2)))

/** The avatar: an emoji on its colour, in a circle. */
@Composable
fun AvatarBubble(index: Int, size: Dp = 56.dp, ring: Boolean = false, lang: String = "en") {
    val a = Avatars.of(index)
    Box(Modifier.size(size).clip(CircleShape).background(Color(a.color))
        .then(if (ring) Modifier.background(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent))) else Modifier)
        .semantics { contentDescription = tr(lang, a.en, a.hi) }, contentAlignment = Alignment.Center) {
        Text(a.emoji, fontSize = with(androidx.compose.ui.platform.LocalDensity.current) { (size * 0.52f).toSp() })
    }
}

/** A round chip: emoji, a number or word, on a soft colour ("🔥 3 days"). */
@Composable
fun StatChip(emoji: String, text: String, bg: Color, fg: Color, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val src = remember { MutableInteractionSource() }
    Row(modifier.heightIn(min = if (onClick != null) 48.dp else 40.dp).then(if (onClick != null) Modifier.pressScale(src) else Modifier).clip(RoundedCornerShape(50)).background(bg)
        .then(if (onClick != null) Modifier.clickable(src, androidx.compose.material3.ripple(), role = Role.Button, onClick = onClick) else Modifier)
        .semantics(mergeDescendants = true) {}
        .padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(emoji, fontSize = 18.sp, modifier = Modifier.clearAndSetSemantics {})   // TalkBack reads "3 दिन", not "fire 3 दिन"
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelLarge.fit(text), color = fg, fontWeight = FontWeight.Bold, maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}

/** A progress ring that fills up when it first shows; [content] in the middle. */
@Composable
fun ProgressRing(fraction: Float, color: Color, size: Dp = 52.dp, stroke: Dp = 6.dp, track: Color = color.copy(alpha = 0.18f),
                 content: @Composable () -> Unit = {}) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(fraction) { a.animateTo(fraction.coerceIn(0f, 1f), tween(900)) }
    Box(Modifier.size(size).semantics { progressBarRangeInfo = ProgressBarRangeInfo(fraction.coerceIn(0f, 1f), 0f..1f) }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = stroke.toPx(); val d = this.size.minDimension - w
            drawArc(track, 0f, 360f, false, Offset(w / 2, w / 2), Size(d, d), style = Stroke(w))
            if (a.value > 0f) drawArc(color, -90f, 360f * a.value, false, Offset(w / 2, w / 2), Size(d, d), style = Stroke(w, cap = StrokeCap.Round))
        }
        content()
    }
}

/** A thin rounded bar that fills when it shows. */
@Composable
fun FillBar(fraction: Float, color: Color, modifier: Modifier = Modifier, track: Color = color.copy(alpha = 0.2f), height: Dp = 8.dp) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(fraction) { a.animateTo(fraction.coerceIn(0f, 1f), tween(800)) }
    Canvas(modifier.fillMaxWidth().height(height).semantics { progressBarRangeInfo = ProgressBarRangeInfo(fraction.coerceIn(0f, 1f), 0f..1f) }) {
        val h = size.height
        drawRoundRect(track, cornerRadius = androidx.compose.ui.geometry.CornerRadius(h / 2))
        if (a.value > 0f) drawRoundRect(color, size = Size(size.width * a.value, h), cornerRadius = androidx.compose.ui.geometry.CornerRadius(h / 2))
    }
}

/** The kid screens' top bar: a big back button, a title (and an emoji), actions on the right. */
@Composable
fun KidTopBar(title: String, lang: String, onBack: (() -> Unit)?, emoji: String? = null, color: Color = MaterialTheme.colorScheme.background,
              fg: Color = MaterialTheme.colorScheme.onBackground, subject: SubjectStyle? = null, icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
              say: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Surface(color = color) {
        Row(Modifier.statusBarsPadding().fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) IconButton(onClick = onBack, Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, tr(lang, "Back", "पीछे"), tint = fg)
            } else Spacer(Modifier.width(12.dp))
            when {
                // a subject's own drawn picture on its colour, or a plain icon, instead of an emoji
                subject != null -> { Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(subjectBrush(subject)), contentAlignment = Alignment.Center) {
                    SubjectIcon(subject.key, Modifier.size(22.dp)) }; Spacer(Modifier.width(10.dp)) }
                icon != null -> { Icon(icon, null, tint = fg, modifier = Modifier.size(26.dp)); Spacer(Modifier.width(10.dp)) }
                emoji != null -> { Text(emoji, fontSize = 22.sp, modifier = Modifier.clearAndSetSemantics {}); Spacer(Modifier.width(8.dp)) }   // TalkBack reads the title alone
            }
            Text(title, style = MaterialTheme.typography.titleLarge.fit(title), fontWeight = FontWeight.Bold, color = fg, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).semantics { heading() })
            if (say != null) ReplayButton(say, lang, tint = fg)
            actions()
            HomeButton(lang, tint = fg)
        }
    }
}

/** One tap home from a deep screen (UI point 13): KidShell provides it two or more screens below a tab, where the
 *  tab bar is hidden; elsewhere it is null and [HomeButton] draws nothing. */
val LocalGoHome = androidx.compose.runtime.staticCompositionLocalOf<(() -> Unit)?> { null }

@Composable
fun HomeButton(lang: String, tint: Color = MaterialTheme.colorScheme.onBackground) {
    val home = LocalGoHome.current ?: return
    IconButton(onClick = home, Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
        Icon(Icons.Rounded.Home, tr(lang, "Home", "होम"), tint = tint)
    }
}

/** "फिर सुनाओ" (UI point 17): a speaker button on every kid screen that reads the screen's main words aloud with
 *  the phone's offline voice; a second tap stops it. KidApp provides the speaker; with none, no button. */
val LocalReplay = androidx.compose.runtime.staticCompositionLocalOf<Speaker?> { null }
const val SCREEN_SPEECH = -17L
/** The camera guide and photo notes: not stopped when the screen changes (the camera opens over the chat). */
const val GUIDE_SPEECH = -26L

@Composable
fun ReplayButton(say: String, lang: String, tint: Color = MaterialTheme.colorScheme.onBackground) {
    val sp = LocalReplay.current ?: return
    if (say.isBlank()) return
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val on = sp.speaking == SCREEN_SPEECH
    IconButton(onClick = {
        if (on) sp.stop()
        else if (!sp.speak(SCREEN_SPEECH, say, lang)) android.widget.Toast.makeText(ctx, tr(lang,
            "No offline voice for this language: install one in Settings › Text-to-speech",
            "इस फ़ोन पर हिंदी आवाज़ नहीं है: सेटिंग्स › टेक्स्ट-टू-स्पीच में हिंदी आवाज़ डाउनलोड करो"), android.widget.Toast.LENGTH_LONG).show()
    }, Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
        Icon(if (on) androidx.compose.material.icons.Icons.Rounded.Stop else androidx.compose.material.icons.Icons.AutoMirrored.Rounded.VolumeUp,
            if (on) tr(lang, "Stop reading", "रोको") else tr(lang, "Read again", "फिर सुनाओ"), tint = tint)
    }
}

/** A section heading inside a list ("Your subjects"). */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleMedium.fit(text), fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground, modifier = modifier.padding(top = 20.dp, bottom = 10.dp).semantics { heading() })
}

/** Items slide up and fade in one after another when a screen opens ([index] staggers them). */
/** True when the phone's "Remove animations" is on (animator duration scale 0, UI point 100): screens then appear
 *  at once, confetti and bobbing stop. Read once per composition; the setting rarely changes while the app is open. */
@Composable
fun reduceMotion(): Boolean {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val lite = LocalLite.current
    return lite || remember(ctx) {
        android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

fun Modifier.enter(index: Int): Modifier = composed {
    if (reduceMotion()) return@composed this
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(40L * index.coerceAtMost(10)); a.animateTo(1f, tween(360)) }
    graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 24.dp.toPx() }
}

/** A big friendly button: emoji, label, full width, 56 dp tall at least. */
@Composable
fun BigButton(emoji: String, text: String, onClick: () -> Unit, modifier: Modifier = Modifier, bg: Color = MaterialTheme.colorScheme.primary,
              fg: Color = MaterialTheme.colorScheme.onPrimary, sub: String? = null) {
    TapCard(onClick, modifier.fillMaxWidth(), color = bg, shape = RoundedCornerShape(22.dp)) {
        Row(Modifier.heightIn(min = 60.dp).padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = 26.sp, modifier = Modifier.clearAndSetSemantics {})
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(text, style = MaterialTheme.typography.titleMedium.fit(text), fontWeight = FontWeight.Bold, color = fg)
                if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall.fit(sub), color = fg.copy(alpha = 0.85f))
            }
        }
    }
}

/** Light colours on the dark theme, darker ones on the light theme (text on a soft chip). */
@Composable @ReadOnlyComposable
fun isDark() = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }

@Composable @ReadOnlyComposable
fun soft(c: Long): Color = if (isDark()) Color(c).copy(alpha = 0.28f) else Color(c).copy(alpha = 0.14f)

@Composable @ReadOnlyComposable
fun onSoft(c: Long): Color = if (isDark()) lerpWhite(Color(c), 0.55f) else lerpBlack(Color(c), 0.4f)   // 0.25 left orange and cyan text near 4:1

private fun lerpWhite(c: Color, t: Float) = Color(c.red + (1 - c.red) * t, c.green + (1 - c.green) * t, c.blue + (1 - c.blue) * t)
internal fun lerpBlack(c: Color, t: Float) = Color(c.red * (1 - t), c.green * (1 - t), c.blue * (1 - t))

/** Rows of equal-width cells (a light grid inside a LazyColumn item). [columns] is the phone's count; a tablet gets
 *  more from the grid's own width ([gridColumns]), unless [adaptive] is off. */
@Composable
fun <T> Grid(items: List<T>, columns: Int = 2, gap: Dp = 12.dp, adaptive: Boolean = true, cell: @Composable (T, Modifier) -> Unit) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val n = if (!adaptive) columns else gridColumns(columns, maxWidth).let { n ->
            // no tile alone on a last row when one column more or fewer fills the rows evenly (four tools: 4, not 3 + 1)
            when { items.size % n == 0 || n == columns -> n; items.size % (n + 1) == 0 -> n + 1; items.size % (n - 1) == 0 && n - 1 >= columns -> n - 1; else -> n }
        }
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            for (row in items.chunked(n)) Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                for (it in row) cell(it, Modifier.weight(1f))
                repeat(n - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** A strip behind the status bar, so scrolled content does not run under the clock and icons. */
@Composable
fun StatusScrim() {
    Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars)
        .background(MaterialTheme.colorScheme.background))
}

/**
 * [StatusScrim] for a list whose first item is a coloured banner that reaches under the status bar: none while the
 * list is at the top, the strip as soon as it moves (the OPPO review showed the chapter title under the clock while
 * the banner was half scrolled, because the strip waited for the banner to leave).
 */
@Composable
fun StatusScrim(ls: androidx.compose.foundation.lazy.LazyListState) {
    val moved by remember(ls) { derivedStateOf { ls.firstVisibleItemIndex > 0 || ls.firstVisibleItemScrollOffset > 0 } }
    if (moved) StatusScrim()
}

/** A whole screen that is still being read (the subjects at start): a spinner in the middle, never a blank page. */
@Composable
fun LoadingScreen() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { androidx.compose.material3.CircularProgressIndicator(Modifier.size(40.dp)) }
}

/**
 * A wait that can take a while the first time (A22 the Hindi ear, A23 a book): a spinner, the line, how long the first
 * time takes, and the seconds so far, so 10 s does not look stuck. Only the line is announced, not every second.
 */
@Composable
fun SlowWait(text: String, lang: String, firstTimeSec: Int, modifier: Modifier = Modifier) {
    var secs by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(1000); secs++ } }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
            Text(text, style = MaterialTheme.typography.titleMedium.fit(text), color = MaterialTheme.colorScheme.onSurface)
        }
        Spacer(Modifier.height(6.dp))
        val first = tr(lang, "The first time takes about $firstTimeSec seconds", "पहली बार लगभग $firstTimeSec सेकंड लगते हैं")
        Text(first, style = MaterialTheme.typography.bodyMedium.fit(first), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(tr(lang, "$secs s", "$secs सेकंड"), Modifier.clearAndSetSemantics { }, style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
