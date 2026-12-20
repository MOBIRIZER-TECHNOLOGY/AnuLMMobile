package ai.anulm.mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The goals screen's colour (a warm red-orange, the 🎯). */
internal const val GOAL_TONE = 0xFFE64A19

/**
 * "मेरे लक्ष्य" (Goals.kt): how long to study each day, with today's minutes and the week; and up to three goals of
 * the child's own, each by a date or none, ticked off with a cheer. Nothing here warns or counts down.
 */
@Composable
fun GoalsScreen(vm: ChatViewModel, kid: KidViewModel) {
    val lang = vm.lang
    val today = LocalDate.now()
    var own by remember { mutableStateOf(kid.goals.own()) }
    var draft by rememberSaveable { mutableStateOf("") }
    var by by rememberSaveable { mutableStateOf(Goals.By.WEEK) }
    var removed by remember { mutableStateOf<Goals.Own?>(null) }
    LaunchedEffect(removed) { if (removed != null) { kotlinx.coroutines.delay(6000); removed = null } }
    val party = rememberCelebrator()
    val goal = kid.dailyGoal
    val mins = kid.todayMinutes()
    val open = Goals.openCount(own)
    fun change(f: (List<Goals.Own>) -> List<Goals.Own>) { own = kid.goals.update(f) }
    // C57: "पढ़ोगे" / "पढ़ोगी" by the child's choice
    val me = kid.profile

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().imePadding()) {
        val say = (if (goal > 0) tr(lang, "My goals. Today $mins of $goal minutes. ", "मेरे लक्ष्य। आज $goal में से $mins मिनट। ")
            else tr(lang, "My goals. Pick how long to study each day. ", "मेरे लक्ष्य। चुनो, रोज़ कितनी देर ${me.g("पढ़ोगे", "पढ़ोगी")}। ")) +
            Goals.view(own).filter { !it.done }.joinToString(". ") { it.text }
        KidTopBar(tr(lang, "My goals", "मेरे लक्ष्य"), lang, onBack = { kid.back() }, emoji = "🎯", say = say)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { DailyCard(lang, me, goal, mins, kid.studyTime, today.toEpochDay()) { kid.pickDailyGoal(it) } }
            item {
                SectionTitle(tr(lang, "My own goals", "मेरे अपने लक्ष्य"))
                if (own.isEmpty()) {
                    val t = tr(lang, "Something you want to get done: a times table, a chapter, five new words a day.",
                        "कुछ जो तुम पूरा करना ${me.g("चाहते", "चाहती")} हो: कोई पहाड़ा, कोई अध्याय, रोज़ पाँच नए शब्द।")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Anu(AnuMood.HELLO, Modifier.size(64.dp), lang)
                        Spacer(Modifier.width(10.dp))
                        Text(t, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium.fit(t), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            items(Goals.view(own), key = { it.id }) { g ->
                GoalRow(g, lang,
                    onToggle = { if (!g.done) party.fire(CelebrateKind.TROPHY); change { l -> Goals.toggle(l, g.id, System.currentTimeMillis()) } },
                    onDelete = { removed = g; change { l -> Goals.remove(l, g.id) } })
            }
            item {
                Spacer(Modifier.height(6.dp))
                if (open >= Goals.MAX_OPEN) {
                    val t = tr(lang, "Three goals is plenty! Tick one off first, then add the next.", "तीन लक्ष्य काफ़ी हैं! पहले इनमें से एक पूरा करो, फिर अगला जोड़ो।")
                    Text(t, Modifier.fillMaxWidth().clip(ListCardShape).background(soft(GOAL_TONE)).padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium.fit(t), color = onSoft(GOAL_TONE))
                } else AddGoal(lang, draft, { draft = it.take(Goals.MAX_LEN) }, by, { by = it }) {
                    change { l -> Goals.add(l, draft, by, LocalDate.now(), System.currentTimeMillis()) }; draft = ""
                }
            }
        }
        removed?.let { gone ->
            Surface(color = MaterialTheme.colorScheme.inverseSurface, shape = Corner.M,
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr(lang, "Deleted: ${gone.text}", "हटाया: ${gone.text}"), Modifier.weight(1f), color = MaterialTheme.colorScheme.inverseOnSurface,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    TextButton({ change { l -> l + gone }; removed = null }, Modifier.heightIn(min = 48.dp)) {
                        Text(tr(lang, "Undo", "वापस लाओ"), color = MaterialTheme.colorScheme.inversePrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    CelebrationHost(party)
    }
}

/** How long each day: three choices, today's minutes on a bar, and the last seven days. */
@Composable
private fun DailyCard(lang: String, me: Profile, goal: Int, mins: Int, time: Map<Long, Int>, today: Long, onPick: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().clip(ListCardShape).background(soft(GOAL_TONE)).padding(16.dp)) {
        val q = tr(lang, "How long will you study each day?", "रोज़ कितनी देर ${me.g("पढ़ोगे", "पढ़ोगी")}?")
        Text(q, style = MaterialTheme.typography.titleMedium.fit(q), fontWeight = FontWeight.Bold, color = onSoft(GOAL_TONE))
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((m, e) in Goals.DAILY.zip(listOf("🐢", "🚶", "🚀"))) {
                val on = goal == m
                val label = "$e " + tr(lang, "$m min", "$m मिनट")
                Box(Modifier.weight(1f).fillMaxHeight().heightIn(min = 52.dp).clip(Corner.L)
                    .background(if (on) Color(GOAL_TONE) else MaterialTheme.colorScheme.surfaceContainerLowest)
                    .selectable(on, role = Role.RadioButton) { onPick(m) }.padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                    Text(label, style = MaterialTheme.typography.titleMedium.fit(label), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                        color = if (on) Color.White else MaterialTheme.colorScheme.onSurface, maxLines = 2)
                }
            }
        }
        if (goal > 0) {
            Spacer(Modifier.height(14.dp))
            val done = mins >= goal
            val line = if (done) tr(lang, "Today: $mins minutes. Goal done! 🎉", "आज: $mins मिनट। लक्ष्य पूरा! 🎉")
                else tr(lang, "Today: $mins of $goal minutes", "आज: $goal में से $mins मिनट")
            Text(line, style = MaterialTheme.typography.titleSmall.fit(line), fontWeight = FontWeight.Bold, color = onSoft(GOAL_TONE))
            Spacer(Modifier.height(6.dp))
            FillBar((mins.toFloat() / goal).coerceIn(0f, 1f), Color(GOAL_TONE), Modifier.fillMaxWidth(), track = MaterialTheme.colorScheme.surfaceContainerLowest)
            Spacer(Modifier.height(14.dp))
            WeekStrip(lang, goal, time, today)
        }
        Spacer(Modifier.height(10.dp))
        val how = tr(lang, "Lessons, practice, words, reading and your questions count, while you use them.",
            "पाठ, अभ्यास, शब्द, पढ़ना और तुम्हारे सवाल गिने जाते हैं, जब तक तुम उन पर हो।")
        Text(how, style = MaterialTheme.typography.bodySmall.fit(how), color = onSoft(GOAL_TONE))
    }
}

/** The last seven days: a small bar each (full at the goal), the day's letter under it, a ✓ on a day the goal was met. */
@Composable
private fun WeekStrip(lang: String, goal: Int, time: Map<Long, Int>, today: Long) {
    val days = Goals.lastDays(time, today)
    val total = days.sumOf { it.second }
    val loc = if (lang == "hi") Locale("hi", "IN") else Locale.ENGLISH
    val wk = DateTimeFormatter.ofPattern("EEEEE", loc)
    val desc = tr(lang, "This week: $total minutes", "इस हफ़्ते: $total मिनट")
    Column(Modifier.clearAndSetSemantics { contentDescription = desc }) {
        Text(desc, style = MaterialTheme.typography.labelLarge, color = onSoft(GOAL_TONE))
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((d, m) in days) Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(44.dp).clip(Corner.XS).background(MaterialTheme.colorScheme.surfaceContainerLowest),
                    contentAlignment = Alignment.BottomCenter) {
                    val f = (m.toFloat() / goal).coerceIn(0f, 1f)
                    if (f > 0f) Box(Modifier.fillMaxWidth().fillMaxHeight(f).background(Color(GOAL_TONE).copy(alpha = if (m >= goal) 1f else 0.55f)))
                    if (m >= goal) Text("✓", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
                }
                Text(LocalDate.ofEpochDay(d).format(wk), style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (d == today) FontWeight.Bold else FontWeight.Normal, color = onSoft(GOAL_TONE))
            }
        }
    }
}

/** One goal: a round tick box, the goal, its date (or when it was done), and delete. */
@Composable
private fun GoalRow(g: Goals.Own, lang: String, onToggle: () -> Unit, onDelete: () -> Unit) {
    val loc = if (lang == "hi") Locale("hi", "IN") else Locale.ENGLISH
    val fmt = DateTimeFormatter.ofPattern(if (lang == "hi") "EEEE, d MMMM" else "EEE d MMM", loc)
    val sub = when {
        g.done -> tr(lang, "Done ✓", "पूरा ✓") + "  " + LocalDate.ofEpochDay(java.time.Instant.ofEpochMilli(g.doneAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay()).format(fmt)
        g.dueDay != null -> tr(lang, "By ", "") + LocalDate.ofEpochDay(g.dueDay).format(fmt) + tr(lang, "", " तक")
        else -> ""
    }
    Row(Modifier.fillMaxWidth().clip(ListCardShape).background(if (g.done) soft(0xFF2E7D32) else MaterialTheme.colorScheme.surfaceContainerLow)
        .selectable(g.done, role = Role.Checkbox, onClick = onToggle)
        .semantics { contentDescription = g.text + (if (sub.isNotEmpty()) ", $sub" else "") }
        .heightIn(min = 64.dp).padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(if (g.done) Color(0xFF2E7D32) else Color.Transparent)
            .border(2.dp, if (g.done) Color(0xFF2E7D32) else MaterialTheme.colorScheme.outline, CircleShape), contentAlignment = Alignment.Center) {
            if (g.done) Text("✓", color = Color.White, fontWeight = FontWeight.Bold, fontSize = Glyph.S)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
            Text(g.text, style = MaterialTheme.typography.titleMedium.fit(g.text), fontWeight = FontWeight.SemiBold)
            if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onDelete) { Icon(Icons.Rounded.DeleteOutline, tr(lang, "Delete: ", "हटाओ: ") + g.text) }
    }
}

/** A new goal: the words (with a few ideas to tap), by when, and add. */
@Composable
private fun AddGoal(lang: String, draft: String, onDraft: (String) -> Unit, by: Goals.By, onBy: (Goals.By) -> Unit, onAdd: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(ListCardShape).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(16.dp)) {
        OutlinedTextField(draft, onDraft, Modifier.fillMaxWidth(), label = { Text(tr(lang, "A new goal", "नया लक्ष्य")) },
            shape = Corner.M, maxLines = 3,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (draft.isNotBlank()) onAdd() }))
        Spacer(Modifier.height(8.dp))
        @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (idea in listOf(tr(lang, "Learn the 12 times table", "12 का पहाड़ा याद करना"), tr(lang, "5 new English words a day", "रोज़ 5 नए English शब्द"),
                tr(lang, "Finish one chapter", "एक अध्याय पूरा करना"))) {
                StatChip("💡", idea, MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurface) { onDraft(idea) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(tr(lang, "By when?", "कब तक?"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((b, label) in listOf(Goals.By.WEEK to tr(lang, "This week", "इस हफ़्ते"), Goals.By.MONTH to tr(lang, "This month", "इस महीने"),
                Goals.By.NONE to tr(lang, "No date", "तारीख नहीं"))) {   // C21: one line, like the other two
                val on = b == by
                Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(Corner.Pill)
                    .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh)
                    .selectable(on, role = Role.RadioButton) { onBy(b) }.padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                    Text(label, style = MaterialTheme.typography.labelLarge.fit(label), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                        color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        // nothing to add yet: a waiting look and a line that says what to do, not a button that silently does nothing
        val ready = draft.isNotBlank()
        BigButton("🎯", tr(lang, "Add goal", "लक्ष्य जोड़ो"), { if (ready) onAdd() },
            bg = if (ready) Color(GOAL_TONE) else MaterialTheme.colorScheme.surfaceContainerHighest,
            fg = if (ready) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            sub = if (ready) null else tr(lang, "Write it above, or tap an idea", "ऊपर लिखो, या कोई सुझाव छुओ"))
    }
}
