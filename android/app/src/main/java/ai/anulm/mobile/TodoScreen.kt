package ai.anulm.mobile

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp

/** "मेरे काम": the child's to-do list (Todo.kt), with today's lesson steps on top; in team builds a second tab
 *  holds the AnuLM team's work plan. Everything stays on the phone. */
@Composable
fun TodoScreen(vm: ChatViewModel, kid: KidViewModel) {
    val lang = vm.lang
    val ctx = LocalContext.current
    val store = remember { TodoStore(ctx.filesDir) }
    val team = BuildConfig.DEBUG
    var items by remember {
        mutableStateOf(if (team) store.update { Todo.seedTeam(it, ctx.assets.open("todo_team_v1.json").bufferedReader().readText(), System.currentTimeMillis()) }
                       else store.all())
    }
    var tab by remember { mutableStateOf(Todo.MINE) }
    var draft by remember { mutableStateOf("") }
    // B150: a deleted task can come back for a few seconds (index, item)
    var removed by remember { mutableStateOf<Pair<Int, Todo.Item>?>(null) }
    LaunchedEffect(removed) { if (removed != null) { kotlinx.coroutines.delay(6000); removed = null } }
    val subjects = kid.classSubjects
    val plan = remember(subjects) {
        val last = kid.store.last()?.takeIf { l -> subjects.any { it.packId == l.packId } }
        if (subjects.isEmpty()) null else TodayPlan.today(kid.store.kv, last, subjects, hard = kid.profile.hardSubject)
    }
    val green = 0xFF00A884
    val view = Todo.view(items, tab)
    val open = view.count { !it.done }

    Column(Modifier.fillMaxSize().imePadding()) {
        KidTopBar(tr(lang, "My tasks", "मेरे काम"), lang, { kid.back() }, emoji = "✅",
            say = tr(lang, "My tasks. ", "मेरे काम। ") + view.filter { !it.done }.joinToString(". ") { it.text }.ifEmpty { tr(lang, "Nothing to do.", "कोई काम बाकी नहीं।") })
        if (team) Row(Modifier.padding(horizontal = 18.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for ((k, label) in listOf(Todo.MINE to tr(lang, "Mine", "मेरे"), Todo.TEAM to tr(lang, "Team", "टीम")   /* C95: not "मेरे काम" a third time */)) {
                val on = tab == k
                Text(label, Modifier.heightIn(min = 48.dp).clip(Corner.Pill).background(if (on) Color(green) else soft(green))
                    .selectable(on, role = Role.Tab) { tab = k }.padding(horizontal = 18.dp, vertical = 13.dp),
                    color = if (on) Color.White else onSoft(green), fontWeight = FontWeight.Bold)
            }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // C94: no hint at the top, far from the field; an empty list says so under its own heading
            val total = view.size
            if (total > 0) item {
                val line = tr(lang, "${total - open} of $total done", "$total में से ${total - open} पूरे") + if (open == 0) " 🎉" else ""
                Text(line, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp)); Bar((total - open).toFloat() / total, Color(green))
            }
            if (tab == Todo.MINE && plan != null) {
                item { SectionTitle(tr(lang, "Today's lesson", "आज का पाठ")) }
                items(plan.steps) { st ->
                    val what = when (st.kind) {
                        TodayPlan.Kind.REVIEW -> tr(lang, "Revise the last lesson", "पिछला पाठ दोहराओ")
                        TodayPlan.Kind.LEARN -> tr(lang, "Learn the new lesson", "नया पाठ पढ़ो")
                        TodayPlan.Kind.QUIZ -> tr(lang, "Questions on the new lesson", "नए पाठ के सवाल")
                    }
                    // C95: the chapter, not the subject again ("गणित · गणित में प्रतिरूप")
                    val ch = kid.subject(st.packId)?.chapter(st.no)?.let { tr(lang, "Ch ${it.no}: ", "अध्याय ${it.no}: ") + it.title(lang) }.orEmpty()
                    // tap to start it: a row that looks like a task should do something
                    Task(what, ch, st.kind in plan.done, green, onToggle = null, onDelete = null,
                        onOpen = { kid.go(if (st.kind == TodayPlan.Kind.QUIZ) Route.Practice(st.packId, st.no) else Route.Learn(st.packId, st.no)) })
                }
                item { SectionTitle(tr(lang, "My own tasks", "मेरे अपने काम")) }
            }
            if (total == 0) item {
                Text(tr(lang, "No tasks yet. Write one below ⬇️", "अभी कोई काम नहीं, नीचे लिखो ⬇️"), style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            var area = ""
            items(view, key = { it.id }) { it ->
                Column {
                    if (tab == Todo.TEAM && it.area != area && !it.done) { area = it.area; Text(it.area, style = Caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Task(it.text, if (tab == Todo.TEAM && it.done) it.area else "", it.done, green,
                        onToggle = { items = store.update { l -> Todo.toggle(l, it.id, System.currentTimeMillis()) } },
                        onDelete = { val at = items.indexOfFirst { x -> x.id == it.id }; removed = at to it
                            items = store.update { l -> Todo.remove(l, it.id) } })
                }
            }
        }
        removed?.let { (at, gone) ->
            Surface(color = MaterialTheme.colorScheme.inverseSurface, shape = Corner.M,
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    val t = tr(lang, "Deleted: ${gone.text}", "हटाया: ${gone.text}")
                    Text(t, Modifier.weight(1f), color = MaterialTheme.colorScheme.inverseOnSurface, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    TextButton({ items = store.update { l -> l.toMutableList().apply { add(at.coerceIn(0, size), gone) } }; removed = null },
                        Modifier.heightIn(min = 48.dp)) { Text(tr(lang, "Undo", "वापस लाओ"), color = MaterialTheme.colorScheme.inversePrimary, fontWeight = FontWeight.Bold) }
                }
            }
        }
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            val addIt = { if (draft.isNotBlank()) { items = store.update { l -> Todo.add(l, tab, draft, System.currentTimeMillis()) }; draft = "" } }
            OutlinedTextField(draft, { draft = it }, Modifier.weight(1f), singleLine = true, shape = Corner.L,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { addIt() }),
                placeholder = { Text(tr(lang, "Add a task…", "नया काम लिखो…")) })
            Spacer(Modifier.width(10.dp))
            FilledIconButton(addIt,
                Modifier.size(56.dp)) { Icon(Icons.Rounded.Add, tr(lang, "Add", "जोड़ो")) }
        }
    }
}

@Composable
private fun Task(text: String, sub: String, done: Boolean, tone: Long, onToggle: (() -> Unit)?, onDelete: (() -> Unit)?, onOpen: (() -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(ListCardShape).background(if (done) c.surfaceContainer else c.surfaceContainerLowest)
        .border(1.dp, c.outlineVariant, ListCardShape)
        .then(if (onToggle != null) Modifier.toggleable(value = done, role = Role.Checkbox) { onToggle() }
              else if (onOpen != null) Modifier.clickable(role = Role.Button, onClick = onOpen) else Modifier)   // TalkBack: "checkbox, ticked"
        .heightIn(min = 60.dp).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(if (done) Color(tone) else Color.Transparent)
            .border(2.dp, Color(tone), CircleShape), contentAlignment = Alignment.Center) {
            if (done) Text("✓", color = Color.White, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.bodyLarge, color = if (done) c.onSurfaceVariant else c.onSurface,
                textDecoration = if (done) TextDecoration.LineThrough else null)
            if (sub.isNotEmpty()) Text(sub, style = Caption, color = c.onSurfaceVariant)
        }
        if (onDelete != null) IconButton(onDelete) { Icon(Icons.Rounded.DeleteOutline, (if (text.any { it in 'ऀ'..'ॿ' }) "हटाओ: " else "Delete: ") + text, tint = c.onSurfaceVariant) }
    }
}

@Composable
private fun Bar(f: Float, color: Color) {
    Box(Modifier.fillMaxWidth().height(10.dp).clip(Corner.Pill).background(color.copy(alpha = 0.18f))) {
        Box(Modifier.fillMaxWidth(f.coerceIn(0f, 1f)).height(10.dp).clip(Corner.Pill).background(color))
    }
}
