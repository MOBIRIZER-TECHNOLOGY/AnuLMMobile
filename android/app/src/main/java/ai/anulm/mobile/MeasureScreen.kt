package ai.anulm.mobile

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.random.Random

private const val MEASURE_TONE = 0xFF6D4C41
private const val MEASURE_SPEECH = -52L

/** "नाप-तौल" (Measure.kt): the three steps with their stars, or a round of one. */
@Composable
fun MeasureScreen(vm: ChatViewModel, kid: KidViewModel, step: GameStep?) {
    val lang = vm.lang
    Column(Modifier.fillMaxSize()) {
        KidTopBar(step?.name(lang) ?: tr(lang, "Measuring", "नाप-तौल"), lang, onBack = { vm.speaker.stop(); kid.back() }, emoji = "⚖️")
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (step != null) Round(vm, kid, step) else {
                val t = tr(lang, "Length in metres, weight in kilograms, water in litres.", "लंबाई मीटर में, वज़न किलोग्राम में, पानी लीटर में।")
                Text(t, Modifier.fillMaxWidth().padding(vertical = 10.dp), style = MaterialTheme.typography.bodyLarge.fit(t), color = MaterialTheme.colorScheme.onSurfaceVariant)
                StepList(kid, "measure", Measure.STEPS, MEASURE_TONE, lang)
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
    val tasks = remember(seed, lang) { Measure.round(s, Random(seed), lang) }
    val items = remember(tasks) { tasks.map { it.item } }
    Drill(vm, items, MEASURE_TONE, MEASURE_SPEECH, why = { tasks[it].why }, prompt = { if (lang == "hi") ANSWER_IS else null },
        look = { i -> tasks[i].look?.let { if (it.jug) Jug(it, lang) else Ruler(it, lang) } }) { missed ->
        StepDone(kid, lang, "measure", "नाप-तौल" to "measuring", Measure.STEPS, s, missed.size, items.size, MEASURE_TONE) { round++ }
    }
}

/** A 10 cm ruler with a pencil lying on it. */
@Composable
private fun Ruler(l: Measure.Look, lang: String) {
    val c = MaterialTheme.colorScheme; val text = rememberTextMeasurer(); val style = MaterialTheme.typography.titleMedium.copy(color = Color.Black, fontSize = 15.sp)
    Canvas(Modifier.padding(vertical = 10.dp).widthIn(max = 480.dp).fillMaxWidth().height(116.dp).semantics { contentDescription = l.words(lang) }) {
        val edge = 14.dp.toPx(); val cm = (size.width - 2 * edge) / 10; val top = 52.dp.toPx()
        fun x(at: Int) = edge + at * cm
        drawRoundRect(Color(0xFFFFD54F), Offset(0f, top), Size(size.width, size.height - top), CornerRadius(8.dp.toPx()))
        for (mm in 0..100) { val big = mm % 10 == 0; drawLine(Color.Black, Offset(edge + mm * cm / 10, top), Offset(edge + mm * cm / 10, top + (if (big) 22.dp else if (mm % 5 == 0) 15.dp else 9.dp).toPx()), (if (big) 2.dp else 1.dp).toPx()) }
        for (i in 0..10) { val t = text.measure("$i", style); drawText(t, topLeft = Offset(x(i) - t.size.width / 2f, top + 27.dp.toPx())) }
        // the pencil: its end and its tip stand exactly over the marks
        val h = 22.dp.toPx(); val y = top - h - 8.dp.toPx(); val tip = x(l.to) - 20.dp.toPx(); val mid = y + h / 2
        drawRect(Color(0xFFE57373), Offset(x(l.from), y), Size(9.dp.toPx(), h)); drawRect(Color(0xFF1E88E5), Offset(x(l.from) + 9.dp.toPx(), y), Size(tip - x(l.from) - 9.dp.toPx(), h))
        drawPath(Path().apply { moveTo(tip, y); lineTo(x(l.to), mid); lineTo(tip, y + h); close() }, Color(0xFFFFCC80))
        for (at in listOf(l.from, l.to)) drawLine(c.onSurface, Offset(x(at), y - 8.dp.toPx()), Offset(x(at), top), 1.5.dp.toPx())
    }
}

/** A one litre jug with a mark every 100 ml and a number at every second one. */
@Composable
private fun Jug(l: Measure.Look, lang: String) {
    val c = MaterialTheme.colorScheme; val text = rememberTextMeasurer(); val style = MaterialTheme.typography.titleMedium.copy(color = c.onSurface, fontSize = 15.sp)
    Canvas(Modifier.padding(vertical = 8.dp).width(220.dp).height(200.dp).semantics { contentDescription = l.words(lang) }) {
        val left = 60.dp.toPx(); val wide = 110.dp.toPx(); val top = 10.dp.toPx(); val bottom = size.height - 8.dp.toPx(); val full = bottom - top - 12.dp.toPx(); val line = 3.dp.toPx()
        fun y(ml: Int) = bottom - full * ml / 1000
        drawRect(Color(0xFF4FC3F7), Offset(left, y(l.to)), Size(wide, bottom - y(l.to)))
        drawPath(Path().apply { moveTo(left, top); lineTo(left, bottom); lineTo(left + wide, bottom); lineTo(left + wide, top) }, c.onSurface, style = Stroke(line))
        drawArc(c.onSurface, -90f, 180f, false, Offset(left + wide - 22.dp.toPx(), top + 34.dp.toPx()), Size(44.dp.toPx(), 84.dp.toPx()), style = Stroke(line))
        for (ml in 100..1000 step 100) { val big = ml % 200 == 0
            drawLine(c.onSurface, Offset(left, y(ml)), Offset(left + (if (big) 30.dp else 18.dp).toPx(), y(ml)), 2.dp.toPx())
            if (big) { val t = text.measure("$ml", style.copy(fontWeight = FontWeight.Bold)); drawText(t, topLeft = Offset(left - t.size.width - 8.dp.toPx(), y(ml) - t.size.height / 2f)) } }
    }
}
