package ai.anulm.mobile

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * अनु, AnuLM's own mascot (research point 10): the app icon's indigo-to-saffron tile grown into a little friend with
 * a cream face, a sprout on top (learning grows) and small arms. Drawn in code, so it costs no library and no bytes
 * of art, stays sharp at any size and follows the theme; Rive or Lottie can replace the drawing once a designer makes
 * the character (docs/MASCOT.md). With "Remove animations" or the lite look ([reduceMotion]) it stands still.
 */
enum class AnuMood { HELLO, THINK, CHEER, OOPS, IDLE }

@Composable
fun Anu(mood: AnuMood, modifier: Modifier = Modifier, lang: String = "hi") {
    val still = reduceMotion()
    val loop = rememberInfiniteTransition(label = "anu")
    val tt by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(if (mood == AnuMood.CHEER) 900 else 2400, easing = LinearEasing), RepeatMode.Restart), label = "t")
    val t = if (still) 0.25f else tt
    val desc = when (mood) {
        AnuMood.HELLO -> tr(lang, "Anu waves hello", "अनु नमस्ते कर रहा है")
        AnuMood.THINK -> tr(lang, "Anu is thinking", "अनु सोच रहा है")
        AnuMood.CHEER -> tr(lang, "Anu cheers", "अनु खुश है")
        AnuMood.OOPS -> tr(lang, "Anu says try again", "अनु कह रहा है फिर कोशिश करो")
        AnuMood.IDLE -> tr(lang, "Anu", "अनु")
    }
    Canvas(modifier.semantics { contentDescription = desc }) { drawAnu(mood, t, still) }
}

/** One frame of अनु at loop time [t] (0..1). Every length is a share of the smaller side. */
/** [mouth] 0..1: how far the mouth is open while अनु speaks (AnuTalk.kt); below 0, the mood's own mouth. */
fun DrawScope.drawAnu(mood: AnuMood, t: Float, still: Boolean = false, mouth: Float = -1f) {
    val s = size.minDimension
    val ox = (size.width - s) / 2; val oy = (size.height - s) / 2
    fun p(x: Float, y: Float) = Offset(ox + x * s, oy + y * s)
    val wave = sin(2 * PI * t).toFloat()
    val jump = if (mood == AnuMood.CHEER) abs(sin(PI * t)).toFloat() * 0.10f else 0f
    val dy = -jump + if (mood == AnuMood.CHEER) 0f else wave * 0.015f
    val tilt = when (mood) { AnuMood.OOPS -> -6f; AnuMood.THINK -> 4f; else -> wave * 2f }

    // the shadow on the floor: smaller and fainter while in the air (the 2.5D lift)
    val sh = 1f - jump * 3f
    drawOval(Color.Black.copy(alpha = 0.16f * sh), p(0.5f - 0.24f * sh, 0.885f), Size(0.48f * s * sh, 0.06f * s))

    rotate(tilt, pivot = p(0.5f, 0.85f)) {
        val ink = Brand.IndigoDeep
        // feet
        drawOval(ink, p(0.33f, 0.8f + dy), Size(0.14f * s, 0.07f * s))
        drawOval(ink, p(0.53f, 0.8f + dy), Size(0.14f * s, 0.07f * s))

        // arms behind the body: angle from straight down, in degrees, for the left and the right arm
        val (la, ra) = when (mood) {
            AnuMood.HELLO -> 30f to 140f + wave * 25f
            AnuMood.CHEER -> 150f + wave * 10f to 150f - wave * 10f
            AnuMood.THINK -> 25f to 120f
            AnuMood.OOPS -> 25f to 160f
            AnuMood.IDLE -> 25f + wave * 4f to 25f - wave * 4f
        }
        arm(p(0.24f, 0.55f + dy), -la, s, ink)
        arm(p(0.76f, 0.55f + dy), ra, s, ink)

        // the sprout, swaying
        val stemTop = p(0.5f + wave * 0.02f, 0.11f + dy)
        drawLine(Brand.Leaf, p(0.5f, 0.22f + dy), stemTop, 0.025f * s, StrokeCap.Round)
        rotate(-35f + wave * 8f, pivot = stemTop) { drawOval(Brand.Leaf, stemTop - Offset(0.13f * s, 0.035f * s), Size(0.13f * s, 0.07f * s)) }
        rotate(30f - wave * 8f, pivot = stemTop) { drawOval(Brand.Leaf.copy(alpha = 0.85f), stemTop - Offset(0f, 0.03f * s), Size(0.1f * s, 0.06f * s)) }

        // body: the icon's tile, with a soft light from the top left
        val tl = p(0.2f, 0.2f + dy); val bs = Size(0.6f * s, 0.62f * s)
        // through the splash's purple, so the middle is not a muddy brown
        drawRoundRect(Brush.linearGradient(listOf(Brand.Indigo, BODY_MID, Brand.Saffron), tl, tl + Offset(bs.width, bs.height)), tl, bs, CornerRadius(0.22f * s))
        drawOval(Color.White.copy(alpha = 0.16f), p(0.26f, 0.24f + dy), Size(0.26f * s, 0.14f * s))

        // face plate
        drawRoundRect(Brand.Cream, p(0.27f, 0.34f + dy), Size(0.46f * s, 0.38f * s), CornerRadius(0.18f * s))

        // eyes: look up when thinking, blink now and then
        val blink = if (still) 1f else { val b = (t * 3f) % 1f; if (b in 0.9f..0.97f) 0.12f else 1f }
        val look = when (mood) { AnuMood.THINK -> Offset(0.015f, -0.02f); AnuMood.OOPS -> Offset(0f, 0.01f); else -> Offset(wave * 0.01f, 0f) }
        for (ex in listOf(0.41f, 0.59f)) {
            val c = p(ex + look.x, 0.47f + dy + look.y)
            val r = 0.045f * s
            if (mood == AnuMood.CHEER) drawArc(ink, 200f, 140f, false, c - Offset(r, r * 0.6f), Size(2 * r, 2 * r), style = Stroke(0.022f * s, cap = StrokeCap.Round))
            else {
                drawOval(ink, c - Offset(r * 0.8f, r * blink), Size(r * 1.6f, 2 * r * blink))
                if (blink > 0.5f) drawCircle(Color.White, r * 0.32f, c + Offset(r * 0.25f, -r * 0.35f))
            }
        }
        // cheeks
        drawCircle(Brand.Marigold.copy(alpha = 0.55f), 0.035f * s, p(0.34f, 0.56f + dy))
        drawCircle(Brand.Marigold.copy(alpha = 0.55f), 0.035f * s, p(0.66f, 0.56f + dy))

        // mouth
        val m = p(0.5f, 0.6f + dy)
        if (mouth >= 0f) {
            // speaking: an open mouth whose height follows the sound, a little wider for open vowels
            val h = (0.025f + 0.075f * mouth) * s; val w = (0.09f + 0.03f * mouth) * s
            drawOval(ink, Offset(m.x - w / 2, m.y - h / 2), Size(w, h))
            if (mouth > 0.35f) drawOval(Color(0xFFFF7A8A), Offset(m.x - w * 0.28f, m.y + h * 0.05f), Size(w * 0.56f, h * 0.38f))
        } else when (mood) {
            AnuMood.CHEER -> {
                val path = Path().apply { moveTo(m.x - 0.07f * s, m.y - 0.01f * s); quadraticTo(m.x, m.y + 0.12f * s, m.x + 0.07f * s, m.y - 0.01f * s); close() }
                drawPath(path, ink); drawCircle(Color(0xFFFF7A8A), 0.025f * s, Offset(m.x, m.y + 0.04f * s))
            }
            AnuMood.THINK -> drawCircle(ink, 0.018f * s, m + Offset(0.03f * s, 0.01f * s), style = Stroke(0.016f * s))
            AnuMood.OOPS -> drawArc(ink, 200f, 140f, false, m - Offset(0.05f * s, -0.01f * s), Size(0.1f * s, 0.06f * s), style = Stroke(0.02f * s, cap = StrokeCap.Round))
            else -> drawArc(ink, 20f, 140f, false, m - Offset(0.06f * s, 0.04f * s), Size(0.12f * s, 0.08f * s), style = Stroke(0.022f * s, cap = StrokeCap.Round))
        }
    }

    // around: thinking dots, or sparks when cheering
    when (mood) {
        AnuMood.THINK -> for (i in 0..2) {
            val on = if (still) 1f else ((t * 3f - i).let { if (it in 0f..1f) 1f else 0.35f })
            drawCircle(Brand.Indigo.copy(alpha = on), (0.022f + 0.006f * i) * s, p(0.8f + 0.06f * i, 0.2f - 0.05f * i))
        }
        AnuMood.CHEER -> for (i in 0..4) {
            val a = 2 * PI * i / 5 - PI / 2
            val k = if (still) 1f else 0.6f + 0.4f * sin(2 * PI * (t + i / 5f)).toFloat()
            spark(p(0.5f + 0.44f * cos(a).toFloat(), 0.46f + 0.4f * sin(a).toFloat()), 0.045f * s * k, Brand.Marigold)
        }
        else -> {}
    }
}

private val BODY_MID = Color(0xFF6A3FA0)

/** An arm from [from], [deg] degrees round from straight down (positive: to the right), with a round hand. */
private fun DrawScope.arm(from: Offset, deg: Float, s: Float, c: Color) {
    val r = deg * PI.toFloat() / 180f
    val to = from + Offset(sin(r) * 0.15f * s, cos(r) * 0.15f * s)
    drawLine(c, from, to, 0.05f * s, StrokeCap.Round)
    drawCircle(c, 0.04f * s, to)
}

/** A four-point star. */
private fun DrawScope.spark(c: Offset, r: Float, color: Color) {
    val path = Path().apply {
        moveTo(c.x, c.y - r); quadraticTo(c.x, c.y, c.x + r, c.y); quadraticTo(c.x, c.y, c.x, c.y + r)
        quadraticTo(c.x, c.y, c.x - r, c.y); quadraticTo(c.x, c.y, c.x, c.y - r); close()
    }
    drawPath(path, color)
}
