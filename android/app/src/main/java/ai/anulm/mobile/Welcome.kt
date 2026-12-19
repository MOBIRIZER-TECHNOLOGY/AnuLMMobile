package ai.anulm.mobile

import androidx.compose.material3.Icon
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.Icons
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

/**
 * The opening (Pawan, 18 Dec: "अच्छा स्प्लैश"): the अ tile drops in, swings round in depth and settles, while
 * soft circles drift behind at different speeds. Shown once per cold start, for [MIN_MS] or until the subjects are
 * read, whichever is later, and never longer than [MAX_MS]. With "Remove animations" on it is a still frame.
 */
@Composable
fun AppSplash(ready: Boolean, lang: String = "hi", onDone: () -> Unit) {
    val still = reduceMotion()
    val drop = remember { Animatable(if (still) 0f else -260f) }
    val turn = remember { Animatable(if (still) 0f else 70f) }
    val grow = remember { Animatable(if (still) 1f else 0.6f) }
    val words = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!still) {
            launch { drop.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow)) }
            launch { turn.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = 120f)) }
            launch { grow.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow)) }
            delay(350); words.animateTo(1f, tween(450))
        }
    }
    LaunchedEffect(ready) {
        val t0 = System.currentTimeMillis()
        while (!ready && System.currentTimeMillis() - t0 < MAX_MS) delay(50)
        delay((MIN_MS - (System.currentTimeMillis() - t0)).coerceAtLeast(0))
        onDone()
    }
    val drift = rememberInfiniteTransition(label = "drift")
    val d by drift.animateFloat(0f, 1f, infiniteRepeatable(tween(3000), RepeatMode.Reverse), label = "d")
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF2A2F7A), Brush3Mid, Brand.Saffron))), contentAlignment = Alignment.Center) {
        // back layer: big soft circles, the far ones move least
        for ((i, c) in listOf(Triple(-120, -260, 220), Triple(130, -120, 160), Triple(-90, 240, 190), Triple(140, 300, 120)).withIndex()) {
            val speed = (i + 1) * 6f
            Box(Modifier.offset(c.first.dp, c.second.dp).size(c.third.dp)
                .graphicsLayer { translationY = if (still) 0f else (d - 0.5f) * speed * density }
                .clip(CircleShape).background(Color.White.copy(alpha = 0.07f + 0.02f * i)))
        }
        // अनु on a soft light, dropping in and turning in depth; then the name and what the app is for
        // (Pawan, 19 Dec: the old "अ" tile with the name next to it was not a logo)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                Box(Modifier.size(250.dp).graphicsLayer { alpha = words.value }
                    .background(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.32f), Color.Transparent)), CircleShape))
                Anu(AnuMood.HELLO, Modifier.size(200.dp).graphicsLayer {
                    translationY = drop.value * density; rotationY = turn.value; scaleX = grow.value; scaleY = grow.value
                    cameraDistance = 12f * density
                })
            }
            Spacer(Modifier.height(8.dp))
            Column(Modifier.graphicsLayer { alpha = words.value; translationY = (1f - words.value) * 16f * density },
                horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("Anu", color = Color.White, fontSize = 46.sp, fontWeight = FontWeight.Black)
                    Text("LM", color = Brand.Marigold, fontSize = 46.sp, fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.height(10.dp))
                Text(tr(lang, "Read · Ask · Learn", "पढ़ो · पूछो · सीखो"), color = Color.White, fontSize = 18.sp, fontFamily = Devanagari, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.16f)).padding(horizontal = 18.dp, vertical = 6.dp))
            }
        }
        // on a dark pill: the bottom of the gradient is saffron, where white text alone is too faint
        Text(tr(lang, "Your study buddy · works offline", "तुम्हारा पढ़ाई का साथी · बिना इंटरनेट"), color = Color.White, fontSize = 14.sp, fontFamily = Devanagari,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 28.dp).graphicsLayer { alpha = words.value }
                .clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.22f)).padding(horizontal = 14.dp, vertical = 5.dp))
    }
}

private val Brush3Mid = Color(0xFF6A3FA0)
private const val MIN_MS = 1100L
private const val MAX_MS = 2200L

/** One page of the first-run tour: a tab, what it is for, in the child's language. */
private data class TourPage(val icon: androidx.compose.ui.graphics.vector.ImageVector, val tone: Long, val en: String, val hi: String, val subEn: String, val subHi: String)

private val TOUR = listOf(
    // A32/B165: the same icons and names as the tabs they explain
    TourPage(Icons.Rounded.MenuBook, 0xFFC85A00, "Learn", "पढ़ो", "Your class's subjects, today's lesson and your stars.", "अपनी कक्षा के विषय, आज का पाठ और तुम्हारे सितारे।"),
    TourPage(Icons.Rounded.FactCheck, 0xFF2E7D32, "Check", "जाँचो", "Take a photo of your written answer: every line gets checked.", "लिखे उत्तर की फ़ोटो लो: हर लाइन जँचेगी।"),
    TourPage(Icons.Rounded.RecordVoiceOver, 0xFF1565C0, "Speak", "बोलो", "A new word every day, and English by speaking.", "रोज़ एक नया शब्द, और बोलकर English।"),
    TourPage(Icons.Rounded.Face, 0xFF7C4DFF, "Me", "मेरा", "Your progress and settings. Everything stays on this phone.", "तुम्हारी प्रगति और सेटिंग। सब कुछ इसी फ़ोन पर रहता है।"),
)

/**
 * The first-run tour (Pawan, 18 Dec: "ट्यूटोरियल लगाओ"): one page per bottom tab, the picture tile turning in depth
 * as the page is swiped. Shown once after onboarding; Settings can open it again.
 */
@Composable
fun KidTour(lang: String, onDone: () -> Unit) {
    val pager = rememberPagerState { TOUR.size }
    val scope = rememberCoroutineScope()
    androidx.activity.compose.BackHandler(onBack = onDone)
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onDone) { Text(tr(lang, "Skip", "छोड़ो")) }
            }
            HorizontalPager(pager, Modifier.weight(1f)) { i ->
                val p = TOUR[i]
                val off = (pager.currentPage - i) + pager.currentPageOffsetFraction
                Column(Modifier.fillMaxSize().padding(horizontal = 28.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center) {
                    Box(Modifier.graphicsLayer {
                            rotationY = off * 40f; translationX = off * 60f * density
                            val s = 1f - 0.15f * off.absoluteValue; scaleX = s; scaleY = s; cameraDistance = 12f * density
                        }.floating(2400, 6.dp, 3f).depth(RoundedCornerShape(44.dp), Color(p.tone), 16.dp).size(168.dp)
                        .clip(RoundedCornerShape(44.dp)).background(Brush.linearGradient(listOf(Color(p.tone), Color(p.tone).copy(alpha = 0.7f)))),
                        contentAlignment = Alignment.Center) { Icon(p.icon, null, Modifier.size(88.dp), tint = Color.White) }
                    Spacer(Modifier.height(36.dp))
                    val t = tr(lang, p.en, p.hi)
                    Text(t, style = MaterialTheme.typography.headlineMedium.fit(t), fontWeight = FontWeight.Bold, color = Color(p.tone))
                    Spacer(Modifier.height(10.dp))
                    val sub = tr(lang, p.subEn, p.subHi)
                    Text(sub, style = MaterialTheme.typography.titleMedium.fit(sub), textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp).clearAndSetSemantics {
                contentDescription = tr(lang, "Page ${pager.currentPage + 1} of ${TOUR.size}", "${TOUR.size} में से पेज ${pager.currentPage + 1}") },
                horizontalArrangement = Arrangement.Center) {
                TOUR.indices.forEach { i ->
                    val on = i == pager.currentPage
                    Box(Modifier.padding(4.dp).height(10.dp).width(if (on) 28.dp else 10.dp).clip(RoundedCornerShape(50))
                        .background(if (on) Color(TOUR[i].tone) else MaterialTheme.colorScheme.outlineVariant))
                }
            }
            val last = pager.currentPage == TOUR.lastIndex
            BigButton(if (last) "🚀" else "➡️", if (last) tr(lang, "Let's go!", "चलो शुरू करें!") else tr(lang, "Next", "आगे"),
                { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                Modifier.padding(horizontal = 24.dp).padding(bottom = 16.dp), bg = Color(TOUR[pager.currentPage].tone), fg = Color.White)
        }
    }
}
