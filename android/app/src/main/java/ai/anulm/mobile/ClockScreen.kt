package ai.anulm.mobile

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

private const val CLOCK_TONE = 0xFF00695C
private const val CLOCK_SPEECH = -48L

/** "घड़ी देखो" (Clock.kt): the four steps with their stars, or a round of one. */
@Composable
fun ClockScreen(vm: ChatViewModel, kid: KidViewModel, step: Clock.Step?) {
    val lang = vm.lang
    Column(Modifier.fillMaxSize()) {
        KidTopBar(step?.name(lang) ?: tr(lang, "Read the clock", "घड़ी देखो"), lang, onBack = { vm.speaker.stop(); kid.back() }, emoji = "🕒")
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (step != null) Round(vm, kid, step) else {
                val t = tr(lang, "The short hand shows the hour, the long hand the minutes.", "छोटी सुई घंटा बताती है, बड़ी सुई मिनट।")
                Text(t, Modifier.fillMaxWidth().padding(vertical = 10.dp), style = MaterialTheme.typography.bodyLarge.fit(t), color = MaterialTheme.colorScheme.onSurfaceVariant)
                ClockFace(3 * 60, lang)
                Spacer(Modifier.height(12.dp))
                StepList(kid, "clock", Clock.STEPS, CLOCK_TONE, lang)
            }
            Spacer(Modifier.height(16.dp).navigationBarsPadding())
        }
    }
}

@Composable
private fun Round(vm: ChatViewModel, kid: KidViewModel, s: Clock.Step) {
    val lang = vm.lang; val hi = lang == "hi"
    var round by remember(s.id) { mutableIntStateOf(0) }
    val tasks = remember(s.id, round) { Clock.round(s) }
    val items = remember(tasks, hi) { tasks.map { Clock.inLang(it, hi) } }
    Drill(vm, items, CLOCK_TONE, CLOCK_SPEECH, why = { Clock.why(tasks[it].time, hi) }, match = Clock::heard, look = { ClockFace(tasks[it].time, lang) }) { missed ->
        StepDone(kid, lang, "clock", "घड़ी देखना" to "reading the clock", Clock.STEPS, s, missed.size, items.size, CLOCK_TONE) { round++ }
    }
}

/** A clock with hands at [time] (minutes from 0:00): the short hand in the tone's colour, the long one dark. */
@Composable
private fun ClockFace(time: Int, lang: String) {
    val c = MaterialTheme.colorScheme; val text = rememberTextMeasurer(); val hour = onSoft(CLOCK_TONE)
    val style = MaterialTheme.typography.titleMedium.copy(color = c.onSurface, fontWeight = FontWeight.Bold)
    val where = Clock.hands(time, lang == "hi")
    Canvas(Modifier.padding(vertical = 6.dp).size(200.dp).semantics { contentDescription = where }) {
        val r = size.minDimension / 2
        fun spot(turn: Float, far: Float) = (turn * 2 * Math.PI - Math.PI / 2).let { Offset(center.x + (cos(it) * r * far).toFloat(), center.y + (sin(it) * r * far).toFloat()) }
        drawCircle(c.surfaceContainerLowest, r)
        drawCircle(hour, r - 3.dp.toPx(), style = Stroke(5.dp.toPx()))
        for (i in 0 until 60) if (i % 5 != 0) drawCircle(c.outline, 1.dp.toPx(), spot(i / 60f, 0.9f))
        for (h in 1..12) { val t = text.measure("$h", style); val p = spot(h / 12f, 0.78f); drawText(t, topLeft = Offset(p.x - t.size.width / 2f, p.y - t.size.height / 2f)) }
        drawLine(c.onSurface, center, spot(time % 60 / 60f, 0.66f), 4.dp.toPx(), StrokeCap.Round)
        drawLine(hour, center, spot(time / 720f, 0.42f), 8.dp.toPx(), StrokeCap.Round)
        drawCircle(c.onSurface, 6.dp.toPx())
    }
}
