package ai.anulm.mobile

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.clearAndSetSemantics
import ai.anulm.sdk.memory.MemoryStore
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * "बड़ों के लिए" (Settings → this; research point 9): behind a grown-up check, everything the app knows about the
 * child as one map (the context graph: skills per subject, the maths level, the plan, notes, word stars), then each
 * part to see, add to, change or remove, and what is downloaded on the phone. Nothing here leaves the phone.
 */
@Composable
fun ParentsScreen(vm: ChatViewModel, kid: KidViewModel) {
    val lang = vm.lang
    // the check is asked on every visit (a child who saw the answer once does not keep the door open)
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        KidTopBar(tr(lang, "For grown-ups", "बड़ों के लिए"), lang, onBack = { kid.back() }, icon = Icons.Rounded.FamilyRestroom,
            say = tr(lang, "For grown-ups: how your child is doing, chapter by chapter.", "बड़ों के लिए: बच्चा हर अध्याय में कैसा कर रहा है।"))
        if (open) ParentsBody(vm, kid) else if (kid.parentPin.isSet) PinView(kid.parentPin, lang) { open = true } else GateView(lang) { open = true }
    }
}

@Composable
private fun GateView(lang: String, onOpen: () -> Unit) {
    var gate by remember { mutableStateOf(ParentView.Gate.of(System.nanoTime())) }
    var typed by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    fun tryOpen() { if (gate.ok(typed)) onOpen() else { wrong = true; typed = ""; gate = ParentView.Gate.of(System.nanoTime()) } }
    // above the keyboard and scrollable: on the OPPO the keyboard hid the "not right" line and the button
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(40.dp))
        Text("🔒", style = MaterialTheme.typography.displayMedium)
        Spacer(Modifier.height(12.dp))
        val t = tr(lang, "This part is for parents and teachers.", "यह हिस्सा माता-पिता और शिक्षक के लिए है।")
        Text(t, style = MaterialTheme.typography.titleMedium.fit(t), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        val q = "${gate.a} × ${gate.b} = ?"
        Text(q, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(typed, { typed = it.filter(Char::isDigit).take(3); wrong = false }, Modifier.widthIn(max = 220.dp),
            label = { Text(tr(lang, "Answer", "जवाब")) }, singleLine = true, shape = Corner.M, isError = wrong,
            supportingText = if (wrong) { { Text(tr(lang, "Not right. Try this one.", "सही नहीं। यह वाला करें।")) } } else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { tryOpen() }))
        Spacer(Modifier.height(12.dp))
        BigButton("🔓", tr(lang, "Open", "खोलें"), { tryOpen() }, Modifier.widthIn(max = 260.dp))
    }
}

/** The grown-up's own PIN. Forgotten: the phone's own lock (its PIN, pattern or finger) clears it; on a phone with no
 *  lock the sum of [GateView] does. */
@Composable
private fun PinView(pin: ParentPin, lang: String, onOpen: () -> Unit) {
    val ctx = LocalContext.current
    var typed by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    var wait by remember { mutableIntStateOf(pin.wait) }
    var sum by remember { mutableStateOf(false) }
    LaunchedEffect(wait) { if (wait > 0) { kotlinx.coroutines.delay(1000); wait = pin.wait } }
    val unlock = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == android.app.Activity.RESULT_OK) { pin.clear(); onOpen() } }
    if (sum) { GateView(lang) { pin.clear(); onOpen() }; return }
    fun type(t: String) { typed = t.filter { it in '0'..'9' }.take(4); wrong = false
        if (typed.length == 4) { if (pin.ok(typed)) onOpen() else { wrong = true; typed = ""; wait = pin.wait } } }
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(40.dp))
        Text("🔒", style = MaterialTheme.typography.displayMedium)
        Spacer(Modifier.height(12.dp))
        val t = tr(lang, "Type your PIN", "अपना PIN डालिए")
        Text(t, style = MaterialTheme.typography.titleLarge.fit(t), fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(14.dp))
        val note = when { wait > 0 -> tr(lang, "Too many wrong tries. Wait $wait seconds.", "कई बार गलत PIN। $wait सेकंड रुकिए।"); wrong -> tr(lang, "Not right. Try again.", "सही नहीं। फिर से डालिए।"); else -> null }
        OutlinedTextField(typed, ::type, Modifier.widthIn(max = 220.dp), label = { Text("PIN") }, singleLine = true, shape = Corner.M, isError = note != null, enabled = wait == 0,
            supportingText = note?.let { { Text(it) } }, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done))
        TextButton(onClick = {
            val km = ctx.getSystemService(android.app.KeyguardManager::class.java)
            @Suppress("DEPRECATION")
            val ask = if (km?.isDeviceSecure == true) km.createConfirmDeviceCredentialIntent(tr(lang, "Forgot the PIN", "PIN भूल गए"), tr(lang, "Open the phone's lock to remove the PIN.", "PIN हटाने के लिए फ़ोन का लॉक खोलिए।")) else null
            if (ask != null) unlock.launch(ask) else sum = true
        }) { Text(tr(lang, "Forgot the PIN?", "PIN भूल गए?")) }
    }
}

/** Today's report, read aloud on a tap; yesterday's too when there was study, and the week's (DayReport.kt). */
@Composable
private fun DayReportCard(vm: ChatViewModel, kid: KidViewModel) {
    val lang = vm.lang; val hi = lang == "hi"
    val today = java.time.LocalDate.now()
    val log = remember { kid.dayLog.all() }
    fun report(day: java.time.LocalDate): String {
        val d = day.toEpochDay()
        return DayReport.text(kid.profile.name, log.filter { it.day == d }, Goals.minutes(kid.studyTime, d), kid.dailyGoal, DayReport.streak(kid.days, day), day != today, hi)
    }
    @Composable fun one(id: Long, title: String, text: String) {
        val on = vm.speaker.speaking == id
        Column(Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(Corner.L).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium.fit(title), fontWeight = FontWeight.Bold)
            Text(text, Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodyLarge.fit(text))
            BigButton(if (on) "⏹️" else "🔊", if (on) tr(lang, "Stop", "रोकिए") else tr(lang, "Listen", "सुनिए"), { if (on) vm.speaker.stop() else vm.speaker.speak(id, text, lang) })
        }
    }
    one(-51L, tr(lang, "Today's report", "आज की रिपोर्ट"), report(today))
    val before = today.minusDays(1)
    if (log.any { it.day == before.toEpochDay() } || Goals.minutes(kid.studyTime, before.toEpochDay()) > 0) one(-52L, tr(lang, "Yesterday's report", "कल की रिपोर्ट"), report(before))
    one(-53L, tr(lang, "This week", "पूरे हफ़्ते की रिपोर्ट"), DayReport.week(kid.profile.name, log, Goals.lastDays(kid.studyTime, today.toEpochDay()), hi))
}

/** The PIN's line: make one, change it or take it away. */
@Composable
private fun PinCard(pin: ParentPin, lang: String) {
    var set by remember { mutableStateOf(pin.isSet) }
    var asking by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }
    InfoCard(if (set) tr(lang, "This page opens with your PIN.", "यह पेज आपके PIN से खुलता है।") else tr(lang, "Make your own 4-digit PIN, so only you open this page.", "अपना 4 अंकों का PIN बनाइए, ताकि यह पेज सिर्फ़ आप खोलें।"),
        if (set) tr(lang, "Change", "बदलें") else tr(lang, "Make", "बनाएँ")) { typed = ""; asking = true }
    if (asking) AlertDialog(onDismissRequest = { asking = false }, title = { Text(tr(lang, "Your PIN", "आपका PIN")) },
        text = { OutlinedTextField(typed, { typed = it.filter { c -> c in '0'..'9' }.take(4) }, label = { Text(tr(lang, "4 digits", "4 अंक")) }, singleLine = true, shape = Corner.M,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done)) },
        confirmButton = { TextButton(enabled = ParentPin.valid(typed), onClick = { pin.set(typed); set = true; asking = false }) { Text(tr(lang, "Save", "सहेजें")) } },
        dismissButton = { TextButton(onClick = { if (set) { pin.clear(); set = false }; asking = false }) { Text(if (set) tr(lang, "Remove PIN", "PIN हटाएँ") else tr(lang, "Not now", "अभी नहीं")) } })
}

@Composable
private fun ParentsBody(vm: ChatViewModel, kid: KidViewModel) {
    val lang = vm.lang
    val hi = lang == "hi"
    val ctx = LocalContext.current
    val p = kid.profile
    // bumped after a change made here that the view-models do not announce (skills, word stars)
    var ver by remember { mutableIntStateOf(0) }
    val memVer = vm.memoryVersion
    val facts = remember(memVer) { runCatching { vm.memory.store.all(MemoryStore.Kind.FACT).asReversed() }.getOrDefault(emptyList()) }
    val plan = facts.firstOrNull { ParentView.kindOf(it.tags) == ParentView.FactKind.PLAN }
    val notes = facts.filter { ParentView.kindOf(it.tags) == ParentView.FactKind.PARENT }
    val told = facts.filter { ParentView.kindOf(it.tags) == ParentView.FactKind.CHILD }
    val diaryCount = remember(memVer) { runCatching { vm.memory.store.all(MemoryStore.Kind.EPISODE).size }.getOrDefault(0) }
    val topics = remember { Words.load(ctx) }
    val skills = remember(ver, vm.allPacks, lang) {
        ParentView.skills(kid.skills.all()) { id -> skillName(id, vm, kid, topics, lang) }
    }
    val wordStars = remember(ver) { topics.map { it to kid.words.stars(it.id) }.filter { it.second > 0 } }
    val level = ParentView.level(kid.level, p.classNo, hi)
    val readings = remember(ver, kid.readingVersion) { kid.reading.all() }
    var editing by remember { mutableStateOf<MemoryStore.Item?>(null) }
    var adding by remember { mutableStateOf(false) }
    var askAll by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
        val lead = tr(lang, "What the app knows about ${p.name.ifBlank { "your child" }}. Only on this phone, never sent anywhere.",
            "ऐप ${p.name.ifBlank { "बच्चे" }} के बारे में क्या जानता है। सिर्फ़ इसी फ़ोन पर, कहीं नहीं भेजा जाता।")
        Text(lead, style = MaterialTheme.typography.bodyMedium.fit(lead), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        DayReportCard(vm, kid)
        PinCard(kid.parentPin, lang)
        Spacer(Modifier.height(12.dp))
        ContextMap(p, lang, mapNodes(skills, ParentView.levelNo(kid.level), plan != null, notes.size + told.size, wordStars.sumOf { it.second }, readings.lastOrNull()?.wcpm, lang))

        // ---------------------------------------------------------------- the child
        // C30: the page speaks to the grown-up with आप, so its buttons do too (बदलें, जाँचें, देखें, नापें, जोड़ें)
        SectionTitle(tr(lang, "Child", "बच्चा"))
        val style = when (p.learnStyle) { LearnStyle.SHORT -> tr(lang, "short", "छोटा"); LearnStyle.STEPS -> tr(lang, "step by step", "कदम-कदम"); else -> tr(lang, "full", "पूरा") }
        val board = if (p.board == Profile.BOARD_BIHAR) tr(lang, "Bihar Board", "बिहार बोर्ड") else "CBSE"
        InfoCard(tr(lang, "Class ${p.classNo} · $board · answers: $style", "कक्षा ${p.classNo} · $board · जवाब: $style"),
            tr(lang, "Change", "बदलें")) { kid.go(Route.Settings) }

        // ---------------------------------------------------------------- maths level
        SectionTitle(tr(lang, "Maths level", "गणित का स्तर"))
        if (level == null) InfoCard(tr(lang, "Not checked yet (about 3 minutes).", "अभी जाँचा नहीं (करीब 3 मिनट)।"), tr(lang, "Check", "जाँचें")) { kid.go(Route.LevelCheck) }
        else Line(level, "📏", 0xFF6C3CE0, lang, onEdit = { kid.go(Route.LevelCheck) }, onDelete = { kid.clearLevel() })

        // ---------------------------------------------------------------- skills
        SectionTitle(tr(lang, "Skills", "कौशल") + if (skills.isNotEmpty()) " (${skills.size})" else "")
        if (skills.isEmpty()) Quiet(tr(lang, "Nothing yet: each Learn step answered adds a skill here.", "अभी कुछ नहीं: पढ़ाई में हर जवाब से कौशल यहाँ जुड़ता है।"))
        for ((group, rows) in skills.groupBy { it.group }) {
            Text(group, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
            for (r in rows) SkillLine(r, p, lang) { kid.skills.forget(r.id); kid.reviews.forget(r.id); ver++ }
        }

        // ---------------------------------------------------------------- plan
        SectionTitle(tr(lang, "Study plan", "पढ़ाई का प्लान"))
        if (plan == null) InfoCard(tr(lang, "No plan yet. In the chat: “make my plan”.", "अभी प्लान नहीं। चैट में: “मेरा प्लान बनाओ”।"), tr(lang, "Make", "बनाएँ")) {
            kid.go(Route.Chat); vm.send(tr(lang, "make my plan", "मेरा प्लान बनाओ"))
        } else Line(StudyPlan.undated(plan.text.removePrefix("Study plan: ").removePrefix("पढ़ाई का प्लान: ")).replace("; ", "\n"), "🗓️", 0xFF1E88E5, lang,
            onDelete = { vm.forgetMemory(plan.id); kid.planCleared() })

        // ---------------------------------------------------------------- notes
        // kept with the facts: the chat's "what do you remember" finds them; the model's answers do not read them yet
        SectionTitle(tr(lang, "Your notes", "आपके नोट"))
        Quiet(tr(lang, "Kept on the phone with what the child told. For example: “gets nervous with fractions”, “exam on 20 March”.",
            "बच्चे की बताई बातों के साथ फ़ोन पर रहते हैं। जैसे: “भिन्न से ${p.g("घबराता", "घबराती")} है”, “परीक्षा 20 मार्च को है”।"))
        for (n in notes) Line(n.text, "📝", 0xFF00897B, lang, onEdit = { editing = n }, onDelete = { vm.forgetMemory(n.id) })
        BigButton("➕", tr(lang, "Add a note", "नोट जोड़ें"), { adding = true }, bg = soft(0xFF00897B), fg = onSoft(0xFF00897B))

        // ---------------------------------------------------------------- what the child said
        SectionTitle(tr(lang, "What the child told the app", "बच्चे ने जो बताया") + if (told.isNotEmpty()) " (${told.size})" else "")
        if (told.isEmpty()) Quiet(tr(lang, "Nothing yet.", "अभी कुछ नहीं।"))
        for (f in told) Line(f.text, "💡", 0xFFFFA000, lang, onEdit = { editing = f }, onDelete = { vm.forgetMemory(f.id) })
        InfoCard(tr(lang, "Study diary and past questions: $diaryCount ${if (diaryCount == 1) "line" else "lines"}.", "पढ़ाई की डायरी और पूछे सवाल: $diaryCount ${if (diaryCount == 1) "लाइन" else "लाइनें"}।"),
            tr(lang, "See", "देखें")) { kid.go(Route.Memory) }

        // ---------------------------------------------------------------- reading speed
        SectionTitle(tr(lang, "Reading speed", "पढ़ने की रफ़्तार"))
        if (readings.isEmpty()) InfoCard(tr(lang, "Not measured yet: a minute of reading a Hindi story.", "अभी नापी नहीं: एक मिनट हिंदी कहानी पढ़नी है।"),
            tr(lang, "Measure", "नापें")) { kid.go(Route.Reading) }
        else {
            val fmt = java.time.format.DateTimeFormatter.ofPattern(if (hi) "d MMMM" else "d MMM", if (hi) java.util.Locale("hi", "IN") else java.util.Locale.ENGLISH)
            val t = ReadingMeter.target(p.classNo)
            val lines = readings.takeLast(5).asReversed().joinToString("\n") { e ->
                java.time.LocalDate.ofEpochDay(e.day).format(fmt) + " · " + tr(lang, "level ${e.level} · ${e.wcpm} a minute · ${e.accuracy}% right",
                    "स्तर ${e.level} · ${e.wcpm} प्रति मिनट · ${e.accuracy}% ठीक")
            } + (t?.let { "\n" + tr(lang, "NIPUN Bharat target: $it words right a minute", "निपुण भारत लक्ष्य: $it सही शब्द प्रति मिनट") } ?: "")
            Line(lines, "⏱️", 0xFF00897B, lang, onEdit = { kid.go(Route.Reading) }, onDelete = { kid.readingCleared() })
        }

        // ---------------------------------------------------------------- goals and diary (Goals.kt, Diary.kt)
        SectionTitle(tr(lang, "Goals and diary", "लक्ष्य और डायरी"))
        run {
            val today = java.time.LocalDate.now().toEpochDay()
            val goal = kid.dailyGoal
            val week = Goals.lastDays(kid.studyTime, today)
            val weekMin = week.sumOf { it.second }
            val met = if (goal > 0) week.count { it.second >= goal } else 0
            val own = kid.goals.own()
            val open = Goals.view(own).filter { !it.done }
            val written = remember(ver) { Diary.daysWritten(DiaryStore(ctx.filesDir).all(), today) }
            val lines = listOfNotNull(
                if (goal > 0) tr(lang, "Daily goal: $goal minutes. This week: $weekMin minutes, the goal met on $met ${if (met == 1) "day" else "days"}.",
                    "रोज़ का लक्ष्य: $goal मिनट। इस हफ़्ते: $weekMin मिनट, $met दिन लक्ष्य पूरा।")
                else tr(lang, "No daily goal yet. This week: $weekMin minutes of study.", "अभी रोज़ का लक्ष्य नहीं चुना। इस हफ़्ते: $weekMin मिनट पढ़ाई।"),
                if (own.isEmpty()) null else tr(lang, "Own goals: ", "अपने लक्ष्य: ") + (open.joinToString("; ") { it.text }.ifEmpty { "–" }) +
                    tr(lang, " (${own.size - open.size} done)", " (${own.size - open.size} पूरे)"),
                // the diary's words are the child's: only how often it is written
                tr(lang, "Diary: written on $written of the last 7 days (what it says is the child's own and is not shown here).",
                    "डायरी: पिछले 7 में से $written दिन लिखी (उसमें क्या लिखा है, वह बच्चे का अपना है, यहाँ नहीं दिखता)।"))
            InfoCard(lines.joinToString("\n"), tr(lang, "See", "देखें")) { kid.go(Route.MyGoals) }
        }

        // ---------------------------------------------------------------- words
        if (wordStars.isNotEmpty()) {
            SectionTitle(tr(lang, "English words", "अंग्रेज़ी शब्द"))
            for ((t, s) in wordStars) Line("${t.emoji} ${if (hi) t.titleHi else t.title}  " + (if (s == 0) "–" else "⭐ " + tr(lang, if (s == 1) "1 star" else "$s stars", if (s == 1) "1 सितारा" else "$s सितारे")), null, 0xFFE65100, lang,
                onDelete = { kid.words.reset(t.id); kid.skills.forget("words:${t.id}"); kid.reviews.forget("words:${t.id}"); ver++ })
        }

        // ---------------------------------------------------------------- downloads
        SectionTitle(tr(lang, "On this phone", "इस फ़ोन पर"))
        val files by produceState<List<Pair<String, String>>?>(null) { value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { downloads(ctx, lang) } }
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = Corner.L, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // B129: a spinner while the sizes are worked out, not an empty card
                if (files == null) androidx.compose.material3.CircularProgressIndicator(Modifier.size(24.dp).align(Alignment.CenterHorizontally))
                for ((what, size) in files.orEmpty()) Row {
                    Text(what, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium.fit(what))
                    Text(size, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        BigButton("🗑️", tr(lang, "Clear what the app knows", "ऐप की जानकारी मिटाएँ"), { askAll = true }, bg = soft(0xFFE53935), fg = onSoft(0xFFE53935),
            sub = tr(lang, "Notes, plan, level, skills, goals, diaries. Name, class and downloads stay.", "नोट, प्लान, स्तर, कौशल, लक्ष्य, डायरी। नाम, कक्षा और डाउनलोड बने रहेंगे।"))
        Spacer(Modifier.height(24.dp))
        Spacer(Modifier.navigationBarsPadding())
    }

    if (adding || editing != null) NoteDialog(editing?.text.orEmpty(), lang, onDone = { t ->
        ParentView.note(t)?.let { vm.saveNote(it, editing?.id) }; adding = false; editing = null
    }, onCancel = { adding = false; editing = null })
    if (askAll) AlertDialog(onDismissRequest = { askAll = false },
        title = { Text(tr(lang, "Clear everything the app knows?", "ऐप की सारी जानकारी मिटा दें?")) },
        text = { Text(tr(lang, "Notes, what the child told, the plan, the maths level, the skill map, word stars, reading speeds, the goals and study minutes, the child's own diary and the study diary are deleted from this phone. This can't be undone.",
            "नोट, बच्चे की बताई बातें, प्लान, गणित का स्तर, कौशल, शब्दों के सितारे, पढ़ने की रफ़्तार, लक्ष्य और पढ़ाई के मिनट, बच्चे की अपनी डायरी और पढ़ाई की डायरी इस फ़ोन से मिट जाएँगे। यह वापस नहीं आएगा।")) },
        confirmButton = { TextButton(onClick = {
            askAll = false
            vm.forgetAllMemory(everything = true); kid.planCleared(); kid.skills.forget(null); kid.reviews.forget(null); kid.clearLevel(); topics.forEach { kid.words.reset(it.id) }; kid.readingCleared()
            kid.goalsCleared(); kid.dayLog.clear(); DiaryStore(ctx.filesDir).clear(); ver++
        }) { Text(tr(lang, "Delete", "मिटाएँ"), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = { askAll = false }) { Text(tr(lang, "Keep", "रहने दें")) } })
}

/** A skill id for a person: (subject, "अध्याय 2 · topic"), or (शब्द, topic); null when its pack is not loaded. */
private fun skillName(id: String, vm: ChatViewModel, kid: KidViewModel, topics: List<Words.Topic>, lang: String): Pair<String, String>? {
    val packId = id.substringBefore(':'); val rest = id.substringAfter(':')
    if (packId == "words") return tr(lang, "English words", "अंग्रेज़ी शब्द") to (topics.firstOrNull { it.id == rest }?.let { if (lang == "hi") it.titleHi else it.title } ?: rest)
    if (packId == "basics") return tr(lang, "Maths basics", "गणित की बुनियाद") to (Basics.skill(rest)?.let { if (lang == "hi") it.hi else it.en } ?: rest)
    if (packId == "reading") { val of = rest.substringBefore(':'); val step = rest.substringAfter(':')
        return (if (of == "en") tr(lang, "Reading English", "अंग्रेज़ी पढ़ना") else tr(lang, "Reading Hindi", "हिंदी पढ़ना")) to (kid.readTrack(of).steps.firstOrNull { it.id == step }?.let { if (lang == "hi") it.hi else it.en } ?: step) }
    val subject = kid.subject(packId)
    val group = subject?.let { tr(lang, "Class ${it.classNo} ", "कक्षा ${it.classNo} ") + it.name(lang) } ?: vm.pack(packId)?.titleIn(lang) ?: return null
    val ch = tr(lang, "Ch ", "अध्याय ")
    rest.removePrefix("ch").toIntOrNull()?.takeIf { rest.startsWith("ch") }?.let { no -> return group to ch + no + (subject?.chapter(no)?.let { " · " + it.title(lang) } ?: "") }
    val chunk = vm.pack(packId)?.chunks?.firstOrNull { it.id == rest } ?: return group to rest
    return group to "$ch${chunk.chapterNo} · ${chunk.topic}"
}

/** The map's outer nodes: each subject with its skills, then level, plan, notes and words. */
private class MapNode(val emoji: String, val title: String, val sub: String, val color: Long)

private fun mapNodes(skills: List<ParentView.SkillRow>, level: Int?, plan: Boolean, notes: Int, stars: Int, wcpm: Int?, lang: String): List<MapNode> {
    val out = ArrayList<MapNode>()
    for ((g, rows) in skills.groupBy { it.group }.entries.take(4)) {
        val c = ParentView.counts(rows)
        val style = SubjectStyle.ALL.firstOrNull { g.contains(it.hi) || g.contains(it.en) }
        // C98: only "कक्षा 6 " comes off the front; "अंग्रेज़ी शब्द" stays whole
        out += MapNode(style?.emoji ?: "🔤", g.replace(Regex("^(Class|कक्षा) \\d+ "), "").ifBlank { g },
            "✅${c[Mastery.Level.STRONG] ?: 0} 🌱${c[Mastery.Level.LEARNING] ?: 0} 🔁${c[Mastery.Level.WEAK] ?: 0}", style?.color ?: 0xFFE65100)
    }
    out += MapNode("📏", tr(lang, "Level", "स्तर"), level?.let { tr(lang, "class $it", "कक्षा $it") }
        ?: tr(lang, "not checked", "जाँचा नहीं"), 0xFF6C3CE0)
    out += MapNode("🗓️", tr(lang, "Plan", "प्लान"), if (plan) tr(lang, "7 days", "7 दिन") else tr(lang, "none", "नहीं"), 0xFF1E88E5)
    out += MapNode("📝", tr(lang, "Your notes", "आपके नोट"), "$notes", 0xFF00897B)
    if (stars > 0) out += MapNode("⭐", tr(lang, "Stars", "सितारे"), "$stars", 0xFFFFA000)
    if (wcpm != null) out += MapNode("⏱️", tr(lang, "Reading", "पढ़ना"), tr(lang, "$wcpm a min", "$wcpm/मिनट"), 0xFF00897B)
    return out
}

/** The context graph: the child in the middle, what the app knows around them, a line to each. */
@Composable
private fun ContextMap(p: Profile, lang: String, all: List<MapNode>) {
    val bg = MaterialTheme.colorScheme.surfaceContainerLow
    // B131: up to six round the child (nine overlapped in 300 dp); the rest as the same chips in a row below
    val nodes = all.take(MAP_MAX); val more = all.drop(MAP_MAX)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    BoxWithConstraints(Modifier.fillMaxWidth().height(300.dp).clip(Corner.XL).background(bg)
        .semantics { contentDescription = nodes.joinToString(", ") { it.title + " " + it.sub } }) {
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        val pts = nodes.indices.map { i ->
            val a = -PI / 2 + 2 * PI * i / nodes.size
            Offset(w / 2 + w * 0.33f * cos(a).toFloat(), h / 2 + h * 0.36f * sin(a).toFloat())
        }
        Canvas(Modifier.matchParentSize()) {
            pts.forEachIndexed { i, pt -> drawLine(Color(nodes[i].color).copy(alpha = 0.5f), center, pt, 3.dp.toPx(), StrokeCap.Round) }
        }
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            AvatarBubble(p.avatar, 64.dp, ring = true, lang = lang)
            Text(p.name.ifBlank { tr(lang, "Child", "बच्चा") }, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(Corner.Pill).background(bg).padding(horizontal = 8.dp))
        }
        nodes.forEachIndexed { i, n ->
            NodeChip(n, p, lang, Modifier.layout { m, c ->
                val pl = m.measure(c.copy(minWidth = 0, minHeight = 0))
                layout(0, 0) {
                    val x = (pts[i].x - pl.width / 2).coerceIn(0f, (w - pl.width).coerceAtLeast(0f))
                    val y = (pts[i].y - pl.height / 2).coerceIn(0f, (h - pl.height).coerceAtLeast(0f))
                    pl.place(x.roundToInt(), y.roundToInt())
                }
            })
        }
    }
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    if (more.isNotEmpty()) androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (n in more) NodeChip(n, p, lang)
    }
    // B130: the counts on a subject are emoji to fit the node; this line says what each means (TalkBack reads words already)
    if (all.any { it.sub.contains("✅") }) {
        // C57: "सीख रहा" / "सीख रही" and "घबराता" / "घबराती" follow the child's choice
        val key = tr(lang, "✅ strong · 🌱 learning · 🔁 needs help", "✅ पक्का · 🌱 ${p.g("सीख रहा", "सीख रही")} · 🔁 मदद चाहिए")
        Text(key, Modifier.padding(start = 6.dp).clearAndSetSemantics {}, style = MaterialTheme.typography.bodySmall.fit(key),
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    }
}

private const val MAP_MAX = 6

@Composable
private fun NodeChip(n: MapNode, p: Profile, lang: String, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.surface, shape = Corner.M, shadowElevation = 2.dp, modifier = modifier.widthIn(max = 116.dp)) {
        // TalkBack reads the counts in words ("3 पक्का, 2 सीख रहा, 1 दोबारा"), not three emoji
        val spoken = n.sub.replace("✅", tr(lang, " strong ", " पक्का ")).replace("🌱", tr(lang, ", learning ", ", ${p.g("सीख रहा", "सीख रही")} ")).replace("🔁", tr(lang, ", needs help ", ", मदद चाहिए "))
        Column(Modifier.background(soft(n.color)).clearAndSetSemantics { contentDescription = "${n.title}: $spoken" }
            .padding(horizontal = 10.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${n.emoji} ${n.title}", style = MaterialTheme.typography.labelLarge.fit(n.title), fontWeight = FontWeight.Bold, color = onSoft(n.color),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(n.sub, style = MaterialTheme.typography.labelMedium.fit(n.sub), color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SkillLine(r: ParentView.SkillRow, p: Profile, lang: String, onDelete: () -> Unit) {
    val (badge, tone) = when (r.level) {
        Mastery.Level.STRONG -> tr(lang, "✅ Strong", "✅ पक्का") to 0xFF2E7D32
        Mastery.Level.LEARNING -> tr(lang, "🌱 Learning", "🌱 ${p.g("सीख रहा", "सीख रही")}") to 0xFF1E88E5
        Mastery.Level.WEAK -> tr(lang, "🔁 Needs help", "🔁 मदद चाहिए") to 0xFFE65100
        Mastery.Level.NEW -> tr(lang, "✨ New", "✨ नया") to 0xFF757575
    }
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(Corner.M).background(MaterialTheme.colorScheme.surfaceContainerLow)
        .heightIn(min = 52.dp).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            Text(r.name, style = MaterialTheme.typography.bodyMedium.fit(r.name), maxLines = 2)
            Text(tr(lang, if (r.tries == 1) "1 answer" else "${r.tries} answers", "${r.tries} जवाब"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(badge, Modifier.clip(Corner.Pill).background(soft(tone)).padding(horizontal = 10.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelMedium.fit(badge), color = onSoft(tone), fontWeight = FontWeight.SemiBold)
        IconButton(onClick = onDelete, Modifier.semantics { contentDescription = tr(lang, "Delete: ", "मिटाएँ: ") + r.name }) {
            Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error)
        }
    }
}

/** A saved line with change and remove. */
@Composable
private fun Line(text: String, emoji: String?, tint: Long, lang: String, onEdit: (() -> Unit)? = null, onDelete: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = ListCardShape, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Row(Modifier.heightIn(min = 56.dp).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (emoji != null) {
                Box(Modifier.size(34.dp).clip(Corner.S).background(soft(tint)), contentAlignment = Alignment.Center) { Text(emoji) }
                Spacer(Modifier.width(10.dp))
            }
            Text(text, Modifier.weight(1f).padding(vertical = 8.dp), style = MaterialTheme.typography.bodyMedium.fit(text))
            if (onEdit != null) IconButton(onClick = onEdit, Modifier.semantics { contentDescription = tr(lang, "Change: ", "बदलें: ") + text }) {
                Icon(Icons.Rounded.Edit, null, tint = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = onDelete, Modifier.semantics { contentDescription = tr(lang, "Delete: ", "मिटाएँ: ") + text }) {
                Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun InfoCard(text: String, action: String, onClick: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = ListCardShape, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Row(Modifier.heightIn(min = 56.dp).padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, Modifier.weight(1f).padding(vertical = 8.dp), style = MaterialTheme.typography.bodyMedium.fit(text))
            TextButton(onClick = onClick, Modifier.semantics { contentDescription = "$action: $text" }) { Text(action, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun Quiet(text: String) =
    Text(text, style = MaterialTheme.typography.bodySmall.fit(text), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))

@Composable
private fun NoteDialog(start: String, lang: String, onDone: (String) -> Unit, onCancel: () -> Unit) {
    var t by remember { mutableStateOf(start) }
    AlertDialog(onDismissRequest = onCancel,
        title = { Text(if (start.isEmpty()) tr(lang, "Add a note", "नोट जोड़ें") else tr(lang, "Change note", "नोट बदलें")) },
        text = { OutlinedTextField(t, { t = it.take(ParentView.NOTE_MAX) }, Modifier.fillMaxWidth(), minLines = 2, shape = Corner.M,
            supportingText = { Text("${t.length}/${ParentView.NOTE_MAX}") }) },
        confirmButton = { TextButton(onClick = { onDone(t) }, enabled = ParentView.note(t) != null) { Text(tr(lang, "Save", "सहेजें"), fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onCancel) { Text(tr(lang, "Cancel", "रहने दें")) } })
}

/** What is downloaded or stored, with sizes: the model, the Hindi ear, the study packs and the app's memory. */
private fun downloads(ctx: android.content.Context, lang: String): List<Pair<String, String>> {
    fun du(f: File?): Long = if (f == null || !f.exists()) 0 else if (f.isFile) f.length() else f.listFiles()?.sumOf { du(it) } ?: 0
    val none = tr(lang, "not on phone", "फ़ोन पर नहीं")
    val model = runCatching { ModelStore.find(ctx) }.getOrNull()
    val roots = listOfNotNull(ctx.filesDir, ctx.getExternalFilesDir(null))
    val ear = roots.map { File(it, IndicConformerFiles.DIR) }.firstOrNull { IndicConformerFiles.missing(it).isEmpty() }
        ?: roots.map { File(it, IndicLekhanFiles.DIR) }.firstOrNull { IndicLekhanFiles.missing(it).isEmpty() }
    val own = File(ctx.filesDir, "packs").listFiles { f -> f.name.endsWith(".pack") }.orEmpty().toList()
    val bundled = runCatching { ctx.assets.list("packs") }.getOrNull().orEmpty().filter { it.endsWith(".pack") }
    val packBytes = own.sumOf { it.length() } + bundled.sumOf { n -> assetSize(ctx, "packs/$n") }
    return listOf(
        tr(lang, "🧠 AnuLM model", "🧠 AnuLM मॉडल") to (model?.let { ParentView.size(it.length()) } ?: none),
        tr(lang, "👂 Hindi ear (speech)", "👂 हिंदी कान (आवाज़)") to (ear?.let { ParentView.size(du(it)) } ?: none),
        tr(lang, "📚 Books (${own.size + bundled.size})", "📚 किताबें (${own.size + bundled.size})") to ParentView.size(packBytes),
        tr(lang, "📝 Memory and diary", "📝 याद और डायरी") to ParentView.size(du(File(ctx.filesDir, "memory.json"))),
    )
}

/** An asset's size: from its file descriptor when stored plain, else the stream's length (a compressed asset). */
private fun assetSize(ctx: android.content.Context, path: String): Long =
    runCatching { ctx.assets.openFd(path).use { it.length } }.getOrNull()
        ?: runCatching { ctx.assets.open(path).use { s -> var n = 0L; val buf = ByteArray(1 shl 16); while (true) { val r = s.read(buf); if (r < 0) break; n += r }; n } }.getOrDefault(0L)
