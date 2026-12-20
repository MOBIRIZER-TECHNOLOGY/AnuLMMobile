package ai.anulm.mobile

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.LottieComposition
import com.airbnb.lottie.LottieCompositionFactory
import com.airbnb.lottie.LottieProperty
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieClipSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieDynamicProperties
import com.airbnb.lottie.compose.rememberLottieDynamicProperty
import com.airbnb.lottie.value.ScaleXY
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * अनु, AnuLM's own mascot (research point 10): the app icon's indigo-to-saffron tile grown into a little friend with
 * a cream face, a sprout on top (learning grows) and small arms. It plays `assets/lottie/anu.json`, which
 * tools/lottie/make_lottie.py makes from code (our own art, remade on any machine); each [AnuMood] is a marker there
 * and loops on its own. A designer's file can replace it if it keeps the marker names and the "speak_mouth" group
 * (docs/MASCOT.md). With "Remove animations" or the lite look ([reduceMotion]) it shows one still frame.
 */
enum class AnuMood {
    HELLO, THINK, CHEER, OOPS, IDLE, LISTEN, SPEAK;

    /** The marker in anu.json that holds this mood's loop. */
    val marker: String get() = name.lowercase()
}

/**
 * अनु in [mood]. [mouth]: while speaking, how far the mouth is open now (0..1), read every frame; null from it lets
 * the file's own talking loop run (a voice that does not report its words).
 */
@Composable
fun Anu(mood: AnuMood, modifier: Modifier = Modifier, lang: String = "hi", mouth: (() -> Float?)? = null) {
    val still = reduceMotion()
    val desc = when (mood) {
        AnuMood.HELLO -> tr(lang, "Anu waves hello", "अनु नमस्ते कर रही है")
        AnuMood.THINK -> tr(lang, "Anu is thinking", "अनु सोच रही है")
        AnuMood.CHEER -> tr(lang, "Anu cheers", "अनु खुश है")
        AnuMood.OOPS -> tr(lang, "Anu says try again", "अनु कह रही है फिर कोशिश करो")
        AnuMood.LISTEN -> tr(lang, "Anu is listening", "अनु सुन रही है")
        AnuMood.SPEAK -> tr(lang, "Anu is speaking", "अनु बोल रही है")
        AnuMood.IDLE -> tr(lang, "Anu", "अनु")
    }
    Box(modifier.semantics { contentDescription = desc }) {
        val comp = rememberLottieArt(LottieArt.ANU) ?: return@Box
        val progress by animateLottieCompositionAsState(comp, isPlaying = !still, iterations = LottieConstants.IterateForever,
            clipSpec = LottieClipSpec.Marker(mood.marker))
        val pose = remember(comp, mood) { comp.getMarker(mood.marker)?.let { comp.getProgressForFrame(it.startFrame) } ?: 0f }
        val dark = isDark()
        val props = buildList {
            if (mouth != null) add(rememberLottieDynamicProperty(LottieProperty.TRANSFORM_SCALE, "**", "speak_mouth") { frame ->
                mouth()?.let { LottieArt.mouthScale(it) }
                    ?: frame.startValue.let { a -> val b = frame.endValue ?: a; val k = frame.interpolatedKeyframeProgress
                        ScaleXY(a.scaleX + (b.scaleX - a.scaleX) * k, a.scaleY + (b.scaleY - a.scaleY) * k) }
            })
            // C99: on the dark look the navy arms and feet are lighter, so अनु is not a floating head on a dark card
            if (dark) {
                add(rememberLottieDynamicProperty(LottieProperty.COLOR, DARK_LIMB, "**", "hand", "**"))
                add(rememberLottieDynamicProperty(LottieProperty.STROKE_COLOR, DARK_LIMB, "**", "limb", "**"))
                add(rememberLottieDynamicProperty(LottieProperty.COLOR, DARK_LIMB, "**", "feet", "**"))
            }
        }
        val dynamic = if (props.isEmpty()) null else rememberLottieDynamicProperties(*props.toTypedArray())
        LottieAnimation(comp, { if (still) pose else progress }, Modifier.fillMaxSize(), dynamicProperties = dynamic)
    }
}

/** अनु's arms and feet on the dark look: a lighter indigo than the navy of the drawing. */
private const val DARK_LIMB = 0xFF6B67CC.toInt()

/** A Lottie effect from assets/lottie, played once from the start (inside `key(...)`, a new key plays it again). */
@Composable
fun LottieOnce(name: String, modifier: Modifier = Modifier) {
    Box(modifier) {
        val comp = rememberLottieArt(name) ?: return@Box
        val progress by animateLottieCompositionAsState(comp, iterations = 1)
        LottieAnimation(comp, { progress }, Modifier.fillMaxSize())
    }
}

/** The app's Lottie files (assets/lottie, made by tools/lottie/make_lottie.py), each loaded once and kept. */
object LottieArt {
    const val ANU = "anu.json"
    const val STAR = "star.json"
    const val TROPHY = "trophy.json"

    private val cache = ConcurrentHashMap<String, LottieComposition>()

    fun cached(name: String): LottieComposition? = cache[name]

    /** Loads [name] off the main thread; null, with a log line, if the file is missing or broken. */
    suspend fun load(ctx: Context, name: String): LottieComposition? = cache[name] ?: withContext(Dispatchers.IO) {
        val r = LottieCompositionFactory.fromAssetSync(ctx.applicationContext, "lottie/$name", "lottie/$name")
        r.value?.also { cache[name] = it } ?: run { android.util.Log.w("AnuLM", "lottie $name", r.exception); null }
    }

    /** The speaking mouth's scale for an opening [u] (0..1): the drawing's width 0.09-0.12 and height 0.025-0.1 of
     *  अनु, over the file's mouth of 0.12 × 0.1. */
    fun mouthScale(u: Float): ScaleXY = u.coerceIn(0f, 1f).let { ScaleXY((0.09f + 0.03f * it) / 0.12f, (0.025f + 0.075f * it) / 0.1f) }
}

/** [name]'s composition: at once if loaded before (MainActivity loads अनु at start), else after a short load. */
@Composable
fun rememberLottieArt(name: String): LottieComposition? {
    val ctx = LocalContext.current
    var comp by remember(name) { mutableStateOf(LottieArt.cached(name)) }
    if (comp == null) LaunchedEffect(name) { comp = LottieArt.load(ctx, name) }
    return comp
}

/** Debug only (`--ez anugallery true`): every mood side by side and the two effects, for screenshots. */
@Composable
internal fun AnuGallery(lang: String) {
    var replay by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (m in AnuMood.entries) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Anu(m, Modifier.size(150.dp), lang)
                Text(m.marker)
            }
        }
        TextButton({ replay++ }) { Text("replay effects") }
        androidx.compose.foundation.layout.Row {
            key(replay) { LottieOnce(LottieArt.STAR, Modifier.size(170.dp)); LottieOnce(LottieArt.TROPHY, Modifier.size(170.dp)) }
        }
    }
}
