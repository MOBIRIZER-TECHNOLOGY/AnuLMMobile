package ai.anulm.mobile

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/*
 * 2.5D for a children's app (Pawan, 18 Dec): cards that tilt toward the finger and lift off the page, coloured
 * shadows, pictures that float. Everything is a graphicsLayer change or a shadow, drawn by the GPU without new
 * layouts, so it stays smooth on a 2-3 GB phone; with the phone's "Remove animations" on, only the shadow stays.
 */

/** Pressed: the card shrinks a little and tilts toward the finger (up to [maxDeg]), then springs back. */
fun Modifier.pressTilt(source: MutableInteractionSource, maxDeg: Float = 7f): Modifier = composed {
    val still = reduceMotion()
    var size by remember { mutableStateOf(IntSize.Zero) }
    val rx = remember { Animatable(0f) }; val ry = remember { Animatable(0f) }; val s = remember { Animatable(1f) }
    LaunchedEffect(source, still) {
        val back = spring<Float>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
        source.interactions.collect { i ->
            when (i) {
                is PressInteraction.Press -> {
                    val (x, y) = tiltFor(i.pressPosition, size, maxDeg)
                    launch { s.animateTo(0.96f, tween(90)) }
                    if (!still) { launch { rx.animateTo(x, tween(110)) }; launch { ry.animateTo(y, tween(110)) } }
                }
                is PressInteraction.Release, is PressInteraction.Cancel -> {
                    launch { s.animateTo(1f, back) }; launch { rx.animateTo(0f, back) }; launch { ry.animateTo(0f, back) }
                }
            }
        }
    }
    onSizeChanged { size = it }.graphicsLayer {
        scaleX = s.value; scaleY = s.value
        rotationX = rx.value; rotationY = ry.value
        cameraDistance = 14f * density
    }
}

/** The tilt for a press at [at] on a card of [size]: the pressed edge goes down. Pure, for tests. */
fun tiltFor(at: Offset, size: IntSize, maxDeg: Float): Pair<Float, Float> {
    if (size.width == 0 || size.height == 0) return 0f to 0f
    val nx = (at.x / size.width - 0.5f).coerceIn(-0.5f, 0.5f) * 2f      // -1 left … 1 right
    val ny = (at.y / size.height - 0.5f).coerceIn(-0.5f, 0.5f) * 2f     // -1 top … 1 bottom
    return (ny * maxDeg) to (-nx * maxDeg)
}

/** A soft shadow in the card's own colour, so it looks lifted off the page. */
fun Modifier.depth(shape: Shape, tint: Color, elevation: Dp = 10.dp): Modifier = composed {
    // the lite look draws no soft shadows (a slow GPU drops frames on them)
    if (LocalLite.current) this
    else shadow(elevation, shape, clip = false, ambientColor = tint.copy(alpha = 0.35f), spotColor = tint.copy(alpha = 0.55f))
}

/** Slowly floats up and down by [dy] and rocks by [deg]: for pictures on cards (a layer above the card). */
fun Modifier.floating(periodMs: Int = 2600, dy: Dp = 5.dp, deg: Float = 3f, phase: Int = 0): Modifier = composed {
    if (reduceMotion()) return@composed this
    val t = rememberInfiniteTransition(label = "float")
    val f by t.animateFloat(0f, 1f, infiniteRepeatable(tween(periodMs, delayMillis = phase % periodMs, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "f")
    graphicsLayer { translationY = (f - 0.5f) * 2f * dy.toPx(); rotationZ = (f - 0.5f) * 2f * deg }
}
