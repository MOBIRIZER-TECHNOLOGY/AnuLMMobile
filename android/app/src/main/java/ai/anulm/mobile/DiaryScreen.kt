package ai.anulm.mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The diary's colour (a deep teal, like an exercise book's cover). */
internal const val DIARY_TONE = 0xFF00796B

/**
 * "मेरी डायरी" (Diary.kt): today's page (how the day felt, what I learned, what was hard, tomorrow), with today's
 * study shown above it for something to write about; then the earlier pages, newest first. Only today's page can be
 * changed: a diary keeps what was written on the day.
 */
@Composable
fun DiaryScreen(vm: ChatViewModel, kid: KidViewModel) {
    val lang = vm.lang
    val ctx = LocalContext.current
    val store = remember { DiaryStore(ctx.filesDir) }
    var pages by remember { mutableStateOf(store.all()) }
    val today = LocalDate.now()
    val day = today.toEpochDay()
    val page = pages.firstOrNull { it.day == day }
    var mood by rememberSaveable { mutableIntStateOf(page?.mood ?: -1) }
    var learned by rememberSaveable { mutableStateOf(page?.learned.orEmpty()) }
    var hard by rememberSaveable { mutableStateOf(page?.hard.orEmpty()) }
    var next by rememberSaveable { mutableStateOf(page?.next.orEmpty()) }
    var removed by remember { mutableStateOf<Diary.Page?>(null) }
    LaunchedEffect(removed) { if (removed != null) { kotlinx.coroutines.delay(6000); removed = null } }
    val party = rememberCelebrator()
    val draft = Diary.Page(day, mood, learned, hard, next)
    val unsaved = Diary.put(emptyList(), draft).firstOrNull()?.let { p -> page == null || p.copy(at = 0) != page.copy(at = 0) } ?: (page != null)
    val studied = remember(day, lang) {
        val start = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        vm.memory.studiedSince(start, lang == "hi")
    }
    fun save() {
        val first = page == null
        pages = store.update { Diary.put(it, draft.copy(at = System.currentTimeMillis())) }
        if (first && !draft.empty) party.fire(CelebrateKind.STAR)
    }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().imePadding()) {
        KidTopBar(tr(lang, "My diary", "मेरी डायरी"), lang, onBack = { kid.back() }, emoji = "📔",
            say = tr(lang, "My diary. How was today? What did you learn, what was hard, and what will you do tomorrow?",
                "मेरी डायरी। आज का दिन कैसा रहा? आज क्या सीखा, क्या मुश्किल लगा, और कल क्या करोगे?"))
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Column(Modifier.fillMaxWidth().clip(ListCardShape).background(soft(DIARY_TONE)).padding(16.dp)) {
                    val loc = if (lang == "hi") Locale("hi", "IN") else Locale.ENGLISH
                    val date = today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", loc))
                    Text(date, style = MaterialTheme.typography.titleLarge.fit(date), fontWeight = FontWeight.Bold, color = onSoft(DIARY_TONE))
                    Spacer(Modifier.height(6.dp))
                    TodayStudy(lang, kid.todayMinutes(), studied)
                }
            }
            item { MoodRow(lang, mood) { mood = if (mood == it) -1 else it } }
            item { DiaryField(lang, tr(lang, "What did I learn today?", "आज मैंने क्या सीखा?"), Diary.LEARNED, learned) { learned = it } }
            item { DiaryField(lang, tr(lang, "What was hard?", "क्या मुश्किल लगा?"), Diary.HARD, hard) { hard = it } }
            item { DiaryField(lang, tr(lang, "What will I do tomorrow?", "कल क्या करना है?"), Diary.NEXT, next) { next = it } }
            item {
                val ready = unsaved && !draft.empty
                val label = when {
                    !unsaved && page != null -> tr(lang, "Saved in my diary ✓", "डायरी में लिख लिया ✓")
                    page != null -> tr(lang, "Save the changes", "बदलाव रखो")
                    else -> tr(lang, "Save in my diary", "डायरी में लिखो")
                }
                BigButton("📔", label, { if (ready) save() },
                    bg = if (ready) Color(DIARY_TONE) else MaterialTheme.colorScheme.surfaceContainerHighest,
                    fg = if (ready) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    sub = if (draft.empty) tr(lang, "Pick a face or write a line first", "पहले कोई चेहरा चुनो या एक लाइन लिखो") else null)
                Spacer(Modifier.height(8.dp))
                val priv = tr(lang, "🔒 Just for you: the diary stays on this phone. The grown-ups' page only shows how many days you wrote.",
                    "🔒 सिर्फ़ तुम्हारे लिए: डायरी इसी फ़ोन पर रहती है। बड़ों के पेज पर सिर्फ़ यह दिखता है कि कितने दिन लिखी।")
                Text(priv, style = MaterialTheme.typography.bodySmall.fit(priv), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val earlier = Diary.view(pages).filter { it.day != day }
            if (earlier.isNotEmpty()) item { SectionTitle(tr(lang, "Earlier pages", "पिछले पन्ने")) }
            items(earlier, key = { it.day }) { p ->
                PageCard(p, lang) { removed = p; pages = store.update { l -> Diary.remove(l, p.day) } }
            }
        }
        removed?.let { gone ->
            Surface(color = MaterialTheme.colorScheme.inverseSurface, shape = Corner.M,
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr(lang, "Page deleted", "पन्ना हटाया"), Modifier.weight(1f), color = MaterialTheme.colorScheme.inverseOnSurface)
                    TextButton({ pages = store.update { l -> Diary.put(l, gone) }; removed = null }, Modifier.heightIn(min = 48.dp)) {
                        Text(tr(lang, "Undo", "वापस लाओ"), color = MaterialTheme.colorScheme.inversePrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    CelebrationHost(party)
    }
}

/** What the app saw of today's study: the minutes and the lessons and practice, as something to write about. */
@Composable
private fun TodayStudy(lang: String, minutes: Int, lines: List<String>) {
    val head = if (minutes == 0 && lines.isEmpty()) tr(lang, "No study yet today. You can still write about your day!",
        "आज अभी कोई पढ़ाई नहीं। फिर भी अपने दिन के बारे में लिख सकते हो!")
        else tr(lang, "Today's study: $minutes ${if (minutes == 1) "minute" else "minutes"}", "आज की पढ़ाई: $minutes मिनट")
    Text(head, style = MaterialTheme.typography.bodyMedium.fit(head), fontWeight = FontWeight.SemiBold, color = onSoft(DIARY_TONE))
    for (l in lines.takeLast(4)) Text("• $l", style = MaterialTheme.typography.bodySmall.fit(l), color = onSoft(DIARY_TONE),
        maxLines = 2, overflow = TextOverflow.Ellipsis)
}

/** How the day felt: five faces, one picked (tap it again to clear), the word under each. */
@Composable
private fun MoodRow(lang: String, mood: Int, onPick: (Int) -> Unit) {
    Column {
        val q = tr(lang, "How was today?", "आज का दिन कैसा रहा?")
        Text(q, style = MaterialTheme.typography.titleMedium.fit(q), fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        // C22: the five tiles one height, though "कुछ खास नहीं" takes two lines
        Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Max).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Diary.MOODS.forEachIndexed { i, (emoji, en, hi) ->
                val on = mood == i
                val word = tr(lang, en, hi)
                Column(Modifier.weight(1f).fillMaxHeight().clip(Corner.L)
                    .background(if (on) soft(DIARY_TONE) else MaterialTheme.colorScheme.surfaceContainerLow)
                    .border(if (on) 2.dp else 0.dp, if (on) Color(DIARY_TONE) else Color.Transparent, Corner.L)
                    .selectable(on, role = Role.RadioButton) { onPick(i) }.semantics { contentDescription = word }
                    .padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(emoji, fontSize = Glyph.XL, modifier = Modifier.clearAndSetSemantics {})
                    Text(word, style = MaterialTheme.typography.labelSmall.fit(word), maxLines = 2, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.clearAndSetSemantics {})
                }
            }
        }
    }
}

/** One part of the page: its question, a box, and sentence starters to tap (added at the end of what is there,
 *  then the box takes the keyboard with the cursor after the starter, so the child just goes on writing). */
@Composable
private fun DiaryField(lang: String, label: String, part: String, value: String, onChange: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    if (field.text != value) field = TextFieldValue(value, TextRange(value.length))
    Column {
        Text(label, style = MaterialTheme.typography.titleMedium.fit(label), fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (s in Diary.starters(part, lang)) StatChip("✏️", s.trim() + "…", MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurface) {
                onChange(((if (value.isBlank()) "" else value.trimEnd() + " ") + s).take(Diary.MAX_LEN))
                focus.requestFocus()
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(field, { field = it.copy(text = it.text.take(Diary.MAX_LEN)); onChange(field.text) },
            Modifier.fillMaxWidth().heightIn(min = 96.dp).focusRequester(focus),
            label = { Text(label) }, shape = Corner.M,
            textStyle = MaterialTheme.typography.bodyLarge.fit(value + "अ"),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
    }
}

/** An earlier page, to read (and delete). */
@Composable
private fun PageCard(p: Diary.Page, lang: String, onDelete: () -> Unit) {
    val loc = if (lang == "hi") Locale("hi", "IN") else Locale.ENGLISH
    val date = LocalDate.ofEpochDay(p.day).format(DateTimeFormatter.ofPattern(if (lang == "hi") "EEEE, d MMMM" else "EEE d MMM", loc))
    Column(Modifier.fillMaxWidth().clip(ListCardShape).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(start = 16.dp, top = 6.dp, bottom = 14.dp, end = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val m = Diary.MOODS.getOrNull(p.mood)
            Text((m?.first?.let { "$it  " } ?: "") + date, Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            IconButton(onClick = onDelete) { Icon(Icons.Rounded.DeleteOutline, tr(lang, "Delete the page of ", "इस दिन का पन्ना हटाओ: ") + date) }
        }
        Diary.MOODS.getOrNull(p.mood)?.let { (_, en, hi) -> Text(tr(lang, en, hi), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        for ((q, a) in listOf(tr(lang, "I learned", "मैंने सीखा") to p.learned, tr(lang, "Hard", "मुश्किल लगा") to p.hard, tr(lang, "Tomorrow", "कल") to p.next)) {
            if (a.isBlank()) continue
            Spacer(Modifier.height(6.dp))
            Text(q, style = MaterialTheme.typography.labelLarge, color = Color(DIARY_TONE), fontWeight = FontWeight.Bold)
            Text(a, style = MaterialTheme.typography.bodyMedium.fit(a), modifier = Modifier.padding(end = 12.dp))
        }
    }
}
