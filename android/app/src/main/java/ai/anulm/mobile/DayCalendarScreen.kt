package ai.anulm.mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import kotlin.random.Random

private const val CALENDAR_TONE = 0xFF1565C0
private const val CALENDAR_SPEECH = -51L

/** "कैलेंडर देखो" (DayCalendar.kt): today on this month's page and the three steps with their stars, or a round of one. */
@Composable
fun DayCalendarScreen(vm: ChatViewModel, kid: KidViewModel, step: DayCalendar.Step?) {
    val lang = vm.lang; val hi = lang == "hi"
    Column(Modifier.fillMaxSize()) {
        KidTopBar(step?.name(lang) ?: tr(lang, "The calendar", "कैलेंडर देखो"), lang, onBack = { vm.speaker.stop(); kid.back() }, emoji = "📅")
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (step != null) Round(vm, kid, step) else {
                val today = remember { LocalDate.now() }
                val t = tr(lang, "Today is ", "आज: ") + DayCalendar.today(today, hi)
                Text(t, Modifier.padding(vertical = 10.dp), style = MaterialTheme.typography.titleLarge.fit(t), fontWeight = FontWeight.Bold)
                MonthPage(YearMonth.from(today), today.dayOfMonth, hi)
                val next = DayCalendar.STEPS.firstOrNull { kid.gameStars("calendar_${it.id}") == 0 }
                for (s in DayCalendar.STEPS) { val stars = kid.gameStars("calendar_${s.id}"); val here = s == next
                    BigButton(s.emoji, s.name(lang), { kid.go(Route.Games("calendar", s.id)) }, Modifier.padding(vertical = 5.dp), bg = if (here) Color(CALENDAR_TONE) else MaterialTheme.colorScheme.surfaceContainerHigh,
                        fg = if (here) Color.White else MaterialTheme.colorScheme.onSurface, sub = if (stars > 0) "⭐".repeat(stars) else if (here) tr(lang, "Start here", "यहाँ से शुरू करो") else null) }
            }
            Spacer(Modifier.height(16.dp).navigationBarsPadding())
        }
    }
}

@Composable
private fun Round(vm: ChatViewModel, kid: KidViewModel, s: DayCalendar.Step) {
    val lang = vm.lang; val hi = lang == "hi"
    var round by remember(s.id) { mutableIntStateOf(0) }
    val seed = remember(s.id, round) { Random.nextInt() }
    val tasks = remember(seed, hi) { DayCalendar.round(s, Random(seed), hi, LocalDate.now().year) }
    val items = remember(tasks) { tasks.map { it.item } }
    // in a sentence the ear heard all seven days right, alone five (20 Dec 2026)
    Drill(vm, items, CALENDAR_TONE, CALENDAR_SPEECH, why = { tasks[it].why }, match = DayCalendar::heard, prompt = { if (hi) "बोलो: \"उत्तर … है\"" else null },
        look = { i -> tasks[i].page?.let { MonthPage(it, tasks[i].mark, hi) } }) { missed ->
        LaunchedEffect(tasks) { kid.drillDone("calendar_${s.id}", "कैलेंडर, ${s.hi}", "the calendar, ${s.en.lowercase()}", items.size - missed.size, items.size) }
        DrillHead(lang, missed.size, items.size, null)
        val next = DayCalendar.STEPS.getOrNull(DayCalendar.STEPS.indexOf(s) + 1)
        if (next != null) BigButton(next.emoji, tr(lang, "Next: ${next.en}", "अगला: ${next.hi}"), { kid.replace(Route.Games("calendar", next.id)) }, bg = Color(CALENDAR_TONE), fg = Color.White)
        Spacer(Modifier.height(10.dp))
        BigButton("🔁", tr(lang, "Once more", "एक बार और"), { round++ }, bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface)
    }
}

/** The page of month [m], Sunday first, with the date [mark] in a filled box. */
@Composable
private fun MonthPage(m: YearMonth, mark: Int?, hi: Boolean) {
    val c = MaterialTheme.colorScheme; val style = MaterialTheme.typography.titleMedium
    Column(Modifier.padding(vertical = 8.dp).widthIn(max = 420.dp).fillMaxWidth().clip(Corner.L).background(c.surfaceContainerLow).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("${DayCalendar.month(m.monthValue - 1, hi)} ${m.year}", style = style, fontWeight = FontWeight.Bold, color = onSoft(CALENDAR_TONE))
        val blank = DayCalendar.column(m, 1); val last = m.lengthOfMonth()
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) { for (d in 0..6) Cell(DayCalendar.day(d, hi).let { if (hi) it.removeSuffix("वार") else it.take(3) }, small = true) }
        for (week in 0..(blank + last - 1) / 7) Row(Modifier.fillMaxWidth()) { for (d in 0..6) { val date = week * 7 + d - blank + 1; Cell(if (date in 1..last) "$date" else "", on = date == mark) } }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Cell(t: String, small: Boolean = false, on: Boolean = false) = Box(
    Modifier.weight(1f).heightIn(min = 30.dp).padding(1.dp).clip(Corner.S).then(if (on) Modifier.background(Color(CALENDAR_TONE)) else Modifier), contentAlignment = Alignment.Center) {
    Text(t, style = if (small) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false,
        fontWeight = if (on) FontWeight.Bold else null, color = if (on) Color.White else if (small) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
}
