package ai.anulm.mobile

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val SHAPES_TONE = 0xFF00695C
private const val SHAPES_SPEECH = -55L
private val FILL = Color(0xFF4DB6AC)

/** "आकृतियाँ" (Shapes.kt): the four steps with their stars, or a round of one. */
@Composable
fun ShapesScreen(vm: ChatViewModel, kid: KidViewModel, step: GameStep?) {
    val lang = vm.lang
    Column(Modifier.fillMaxSize()) {
        KidTopBar(step?.name(lang) ?: tr(lang, "Shapes", "आकृतियाँ"), lang, onBack = { vm.speaker.stop(); kid.back() }, emoji = "🔷")
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (step != null) Round(vm, kid, step) else {
                val t = tr(lang, "Look around you: a door is a rectangle, a wheel is a circle.", "अपने आसपास देखो: दरवाज़ा आयत है, पहिया वृत्त है।")
                Text(t, Modifier.fillMaxWidth().padding(vertical = 10.dp), style = MaterialTheme.typography.bodyLarge.fit(t), color = MaterialTheme.colorScheme.onSurfaceVariant)
                StepList(kid, "shapes", Shapes.STEPS, SHAPES_TONE, lang)
            }
            Spacer(Modifier.height(16.dp).navigationBarsPadding())
        }
    }
}

@Composable
private fun Round(vm: ChatViewModel, kid: KidViewModel, s: GameStep) {
    val lang = vm.lang
    var round by remember(s.id) { mutableIntStateOf(0) }
    val seed = remember(s.id, round) { Random.nextInt() }
    val tasks = remember(seed, lang) { Shapes.round(s, Random(seed), lang) }
    val items = remember(tasks) { tasks.map { it.item } }
    Drill(vm, items, SHAPES_TONE, SHAPES_SPEECH, why = { tasks[it].why }, prompt = { if (lang == "hi") ANSWER_IS else null }, look = { i -> tasks[i].look?.let { Drawing(it, lang) } }) { missed ->
        StepDone(kid, lang, "shapes", "आकृतियाँ" to "shapes", Shapes.STEPS, s, missed.size, items.size, SHAPES_TONE) { round++ }
    }
}

@Composable
private fun Drawing(l: Shapes.Look, lang: String) {
    val ink = MaterialTheme.colorScheme.onSurface; val paper = MaterialTheme.colorScheme.surfaceContainerHigh
    Canvas(Modifier.padding(vertical = 10.dp).widthIn(max = 400.dp).fillMaxWidth().height(170.dp).semantics { contentDescription = l.words(lang) }) {
        val line = Stroke(3.dp.toPx(), join = StrokeJoin.Round)
        when (l) { is Shapes.Figure -> figure(l.shape, ink, line); is Shapes.Part -> part(l, ink, paper, line); is Shapes.Grid -> grid(l, ink, line) }
    }
}

private fun DrawScope.box(w: Float, h: Float) = Offset(center.x - w / 2, center.y - h / 2) to Size(w, h)

private fun DrawScope.figure(f: Shapes.Shape, ink: Color, line: Stroke) {
    val r = size.height / 2 - 4.dp.toPx()
    /** The corners [n] on a circle, the first one on top. */
    fun ring(n: Int) = List(n) { i -> (2 * PI * i / n - PI / 2).let { Offset(center.x + r * cos(it).toFloat(), center.y + r * sin(it).toFloat()) } }
    fun rect(w: Float, h: Float) = listOf(Offset(center.x - w, center.y - h), Offset(center.x + w, center.y - h), Offset(center.x + w, center.y + h), Offset(center.x - w, center.y + h))
    if (f.sides == 0) { val (at, s) = box(if (f == Shapes.Shape.OVAL) r * 3.2f else r * 2, if (f == Shapes.Shape.OVAL) r * 1.5f else r * 2); drawOval(FILL, at, s); drawOval(ink, at, s, style = line); return }
    val p = when (f) { Shapes.Shape.SQUARE -> rect(r * .85f, r * .85f); Shapes.Shape.RECTANGLE -> rect(r * 1.6f, r * .7f)
        Shapes.Shape.RHOMBUS -> listOf(Offset(center.x, center.y - r * .8f), Offset(center.x + r * 1.4f, center.y), Offset(center.x, center.y + r * .8f), Offset(center.x - r * 1.4f, center.y)); else -> ring(f.sides) }
    val path = Path().apply { p.forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }; close() }
    drawPath(path, FILL); drawPath(path, ink, style = line)
}

private fun DrawScope.part(l: Shapes.Part, ink: Color, paper: Color, line: Stroke) {
    if (l.round) {
        val d = size.height - 8.dp.toPx(); val (at, s) = box(d, d); val turn = 360f / l.of
        for (i in 0 until l.of) { drawArc(if (i < l.coloured) FILL else paper, -90 + i * turn, turn, true, at, s); drawArc(ink, -90 + i * turn, turn, true, at, s, style = line) }
        return
    }
    val w = (size.width - 8.dp.toPx()) / l.of; val h = 84.dp.toPx(); val top = center.y - h / 2
    for (i in 0 until l.of) { val at = Offset(4.dp.toPx() + i * w, top); drawRect(if (i < l.coloured) FILL else paper, at, Size(w, h)); drawRect(ink, at, Size(w, h), style = line) }
}

private fun DrawScope.grid(l: Shapes.Grid, ink: Color, line: Stroke) {
    val cell = minOf((size.width - 8.dp.toPx()) / l.long, (size.height - 8.dp.toPx()) / l.wide); val (at, s) = box(cell * l.long, cell * l.wide)
    drawRect(FILL, at, s)
    for (i in 1 until l.long) drawLine(ink, Offset(at.x + i * cell, at.y), Offset(at.x + i * cell, at.y + s.height), 1.dp.toPx())
    for (i in 1 until l.wide) drawLine(ink, Offset(at.x, at.y + i * cell), Offset(at.x + s.width, at.y + i * cell), 1.dp.toPx())
    drawRect(ink, at, s, style = line)
}
