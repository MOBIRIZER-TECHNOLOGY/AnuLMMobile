package ai.anulm.mobile

import androidx.compose.foundation.background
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role

/**
 * The child's home: hello with name and avatar, streak and stars, "continue where you left", one big colourful card
 * per subject of their class. The quick tools (ask, scan a page, check my copy, voice tutor) are one row near the top.
 */
@Composable
fun KidHome(vm: ChatViewModel, kid: KidViewModel, act: KidActions) {
    val lang = vm.lang
    val p = kid.profile
    val subjects = kid.classSubjects
    val ver by vm.progress.version.collectAsState()
    val stars = remember(ver) { vm.progress.totalStars() }
    val streak = remember(ver, kid.days) { maxOf(vm.progress.streakDays(), Streak.days(kid.days)) }
    val last = remember(ver, kid.nav, subjects) { kid.store.last()?.takeIf { l -> subjects.any { it.packId == l.packId } } }
    val party = rememberCelebrator()
    LaunchedEffect(kid.welcome) { if (kid.welcome) { party.fire(CelebrateKind.CONFETTI); kid.welcome = false } }
    var pickClass by remember { mutableStateOf(false) }
    if (pickClass) ClassSheet(lang, kid) { pickClass = false }
    // the daily goal reached: one cheer when the child is back home, once a day (Goals.kt)
    val mins = kid.todayMinutes()
    val reached = kid.dailyGoal > 0 && mins >= kid.dailyGoal
    LaunchedEffect(reached) {
        val d = java.time.LocalDate.now().toEpochDay()
        if (reached && kid.goals.cheered != d) { kid.goals.cheered = d; party.fire(CelebrateKind.TROPHY) }
    }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val wroteToday = remember(kid.nav) { DiaryStore(ctx.filesDir).all().any { it.day == java.time.LocalDate.now().toEpochDay() } }

    Box(Modifier.fillMaxSize()) {
        // Tablets (Adaptive.kt): on a tablet the sections sit side by side, so today's lesson is on the first screen
        // and not below the fold (C40: an upright tablet too); a phone keeps one column.
        val wide = LocalWidthClass.current != WidthClass.COMPACT
        val header: @Composable () -> Unit = {
            Row(Modifier.statusBarsPadding().fillMaxWidth().padding(top = 10.dp).enter(0), verticalAlignment = Alignment.CenterVertically) {
                TapCard({ kid.go(Route.Settings) }, shape = CircleShape, label = tr(lang, "My profile and settings", "मेरी प्रोफ़ाइल और सेटिंग")) { AvatarBubble(p.avatar, 58.dp, lang = lang) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    if (p.name.isNotBlank()) {
                        val hi = tr(lang, "Hello 👋", "नमस्ते 👋")
                        Text(hi, style = MaterialTheme.typography.labelLarge.fit(hi), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(p.name, style = MaterialTheme.typography.headlineSmall.fit(p.name), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    } else {
                        // C72: no name yet: a way to add one, not "दोस्त" shown as if it were the name (अनु says hello below)
                        val add = tr(lang, "Add name ✏️", "नाम लिखो ✏️")
                        Text(add, style = MaterialTheme.typography.titleSmall.fit(add), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clip(Corner.Pill).clickable(role = Role.Button) { kid.go(Route.Settings) }.padding(vertical = 6.dp))
                    }
                    val sub = tr(lang, "Class ${p.classNo} · ${if (p.board == Profile.BOARD_BIHAR) "Bihar Board" else "CBSE"}",
                        "कक्षा ${p.classNo} · ${if (p.board == Profile.BOARD_BIHAR) "बिहार बोर्ड" else "CBSE"}")
                    // The class is one tap away, as a course switcher: a pill with ▾ that opens the class grid.
                    TapCard({ pickClass = true }, Modifier.padding(top = 2.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = Corner.Pill, label = tr(lang, "$sub, change class", "$sub, कक्षा बदलो")) {
                        // only the class on the pill, one line on a 360 dp phone too; the board is in the label and in Settings.
                        // C23: no emoji, so "Class 6 ▾" keeps its ▾ in English too
                        val pill = tr(lang, "Class ${p.classNo}", "कक्षा ${p.classNo}") + " ▾"
                        Text(pill, style = MaterialTheme.typography.labelLarge.fit(pill), fontWeight = FontWeight.SemiBold, maxLines = 1,
                            color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                }
                LangToggle(lang) { vm.lang = it }
                IconButton(onClick = { kid.go(Route.Settings) }) { Icon(Icons.Rounded.Settings, tr(lang, "Settings", "सेटिंग्स")) }
            }
        }
        val anuBlock: @Composable () -> Unit = {
            Spacer(Modifier.height(12.dp))
            // अनु greets by name and says what it remembers (AnuTalk.kt): once a day by itself, any time on a tap
            val say = remember(ver, subjects, kid.days, lang, p.name) {
                val today = java.time.LocalDate.now()
                val lastCh = last?.let { l -> kid.subject(l.packId)?.chapter(l.chapterNo)?.title(lang) }
                // C8, C9: the chapter with the latest finished step or marked practice, and whether that was today
                val studied = subjects.flatMap { s -> s.chapters.map { ch -> ch to vm.progress.chapter(s.packId, ch.no).lastStudied } }
                    .filter { it.second > 0 }.maxByOrNull { it.second }
                val doneToday = studied != null && Progress.day(studied.second) == today.toEpochDay()
                val due = Review.Store(kid.store.kv).dueChapters(today.toEpochDay()).count { d -> subjects.any { it.packId == d.first } }
                val step = if (subjects.isEmpty()) null else TodayPlan.today(kid.store.kv, last, subjects, hard = kid.profile.hardSubject).steps.firstOrNull()
                val stepTitle = step?.let { st -> kid.subject(st.packId)?.chapter(st.no)?.title(lang) }
                AnuLines.greeting(p.name, java.time.LocalTime.now().hour, lang,
                    if (doneToday) studied?.first?.title(lang) else lastCh ?: studied?.first?.title(lang),
                    AnuLines.daysSince(kid.days, today), due, stepTitle, step?.kind == TodayPlan.Kind.REVIEW, doneToday)
            }
            val dayKey = java.time.LocalDate.now().toEpochDay().toString()
            AnuCard(say, lang, Modifier.enter(1), auto = !kid.showTour && kid.splashDone && kid.store.kv.getString(ANU_HELLO_DAY) != dayKey,
                onAutoSaid = { kid.store.kv.putString(ANU_HELLO_DAY, dayKey) })
            Spacer(Modifier.height(12.dp))
            // wraps instead of scrolling: a chip cut at the edge ("My progres") does not look like it scrolls. C69: with
            // the diary chip, four chips sit 2 + 2 in both languages, not 3 + 1
            val diary = !wroteToday && (mins > 0 || java.time.LocalDate.now() in kid.days)
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(Modifier.enter(1), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = if (diary) 2 else Int.MAX_VALUE) {
                StatChip("🔥", tr(lang, if (streak == 1) "1 day" else "$streak days", "$streak दिन"), soft(0xFFFF6D00), onSoft(0xFFFF6D00),
                    onClick = { kid.go(Route.Progress()) })
                StatChip("⭐", tr(lang, if (stars == 1) "1 star" else "$stars stars", if (stars == 1) "1 सितारा" else "$stars सितारे"), soft(0xFFFFB627), onSoft(0xFFB37800), onClick = { kid.go(Route.Progress()) })
                // no third "मेरी प्रगति" chip: both chips open it already, and in English it wrapped to a row of its own
                // the daily goal (Goals.kt): pick one, or today's minutes against it
                val goal = kid.dailyGoal
                val goalText = when { goal == 0 -> tr(lang, "Set a goal", "लक्ष्य चुनो"); mins >= goal -> tr(lang, "Goal done!", "लक्ष्य पूरा!")
                    else -> tr(lang, "$mins/$goal min", "$mins/$goal मिनट") }
                StatChip("🎯", goalText, soft(GOAL_TONE), onSoft(GOAL_TONE), onClick = { kid.go(Route.MyGoals) })
                // after some study, an invitation to write the day's page (once it is written, the chip goes)
                if (diary) StatChip("📔", tr(lang, "Write today's diary", "आज की डायरी लिखो"), soft(DIARY_TONE), onSoft(DIARY_TONE), onClick = { kid.go(Route.MyDiary) })
            }
        }
        val bookBlock: @Composable () -> Unit = {
            Spacer(Modifier.height(10.dp))
            // मेरी किताबें (Pawan, 19 Dec: the child brings the book; docs/review/AI_FIRST_PLAN.md). C6: a smaller card
            // under the tools, so today's lesson comes first
            val mine = kid.shelf.books.count { it.kind != Book.SAMPLE }
            TapCard({ kid.go(Route.Books) }, Modifier.depth(Corner.XL, Color(0xFF5E35B1), 6.dp).fillMaxWidth().enter(2),
                brush = Brush.linearGradient(listOf(Color(0xFF4527A0), Color(0xFF6A1B9A))), shape = Corner.XL,
                label = tr(lang, "Add your own book", "अपनी किताब जोड़ो")) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("📚", fontSize = Glyph.L, modifier = Modifier.floating(2800, 3.dp, 3f))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        val t = tr(lang, "Add your own book", "अपनी किताब जोड़ो")
                        Text(t, style = MaterialTheme.typography.titleMedium.fit(t), fontWeight = FontWeight.Bold, color = Color.White)
                        val sub = if (mine > 0) tr(lang, "Scan, PDF or photos · $mine in My books", "स्कैन, PDF या फ़ोटो · मेरी किताबें में $mine")
                            else tr(lang, "Scan, PDF or photos: Anu teaches it", "स्कैन, PDF या फ़ोटो: अनु उसी से पढ़ाएगी")   // C70
                        Text(sub, style = MaterialTheme.typography.bodySmall.fit(sub), color = Color.White)
                    }
                }
            }
        }
        val toolsBlock: @Composable () -> Unit = {
            Spacer(Modifier.height(14.dp))
            // UI point 9: the copy check, the job a child opens the app for most before an exam, is the one big
            // button; the other three tools stay one tap away under it.
            HeroButton(Icons.Rounded.PhotoCamera, tr(lang, "Check my copy", "कॉपी जाँचो"),
                tr(lang, "Photo of your written answer: ✓ or ✗ on each line", "लिखे उत्तर की फ़ोटो: हर लाइन पर ✓ या ✗"),   // C76: as on the जाँचो tab
                0xFF2E7D32, Modifier.enter(2)) { act.chatTool("copy") }
            Spacer(Modifier.height(10.dp))
            val tools = listOf(
                Tool(Icons.AutoMirrored.Rounded.Chat, tr(lang, "Ask", "पूछो"), tr(lang, "Ask anything: type or speak", "कुछ भी पूछो: लिखो या बोलो"), 0xFF7C4DFF) { act.askAnything() },
                Tool(Icons.Rounded.DocumentScanner, tr(lang, "Scan page", "पेज स्कैन"), tr(lang, "Scan a book page", "किताब का पेज स्कैन करो"), 0xFF00ACC1) { act.chatTool("scan") },
                Tool(Icons.Rounded.RecordVoiceOver, tr(lang, "Talk to me", "बोलकर पूछो"), tr(lang, "Voice tutor: talk, listen, ask", "बोलकर पूछो: बोलो, सुनो, पूछो"), 0xFFFF7043) { act.chatTool("live") },
            )
            Row(Modifier.fillMaxWidth().enter(2), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tools.forEach { t -> ToolTile(t, Modifier.weight(1f)) }
            }
        }
        val levelBlock: @Composable () -> Unit = {
            // before the check: the check; after it, below the class: the next skill to make strong (Basics.kt)
            val next = kid.basicsNext
            val check = kid.level == null && subjects.any { it.subject == "maths" }
            if (check || next != null) {
                // C31: one name and one time everywhere (the screen's title; the parents' page says the same)
                val title = if (next != null) tr(lang, "Make it strong: ${next.en}", "पक्का करो: ${next.hi}") else tr(lang, "My maths level", "मेरा गणित का स्तर")
                val sub = if (next != null) tr(lang, "5 small questions · then your class chapters get easy", "5 छोटे सवाल · फिर कक्षा के अध्याय आसान लगेंगे")
                    else tr(lang, "About 3 minutes of easy questions · so I teach from where you are", "करीब 3 मिनट, कुछ आसान सवाल · ताकि वहीं से पढ़ाऊँ जहाँ तुम हो")
                Spacer(Modifier.height(14.dp))
                TapCard({ kid.go(if (next != null) Route.Basics() else Route.LevelCheck) }, Modifier.depth(Corner.XL, Color(0xFF00897B), 8.dp).fillMaxWidth(),
                    brush = Brush.linearGradient(listOf(Color(0xFF00796B), Color(0xFF00897B))) /* white small text: 4.5:1 or more */, shape = Corner.XL, label = title) {
                    Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(next?.emoji ?: "📏", fontSize = Glyph.XXL, modifier = Modifier.floating(2600, 4.dp, 4f))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(sub, style = MaterialTheme.typography.bodySmall, color = Color.White)
                        }
                    }
                }
            }
        }
        val missedBlock: @Composable () -> Unit = {
            val n = remember(ver, kid.nav, subjects, lang) { kid.missedQuestions(lang).size }
            if (n > 0) {
                val title = tr(lang, "Questions I missed", "छूटे हुए सवाल")
                Spacer(Modifier.height(14.dp))
                TapCard({ kid.go(Route.Missed) }, Modifier.fillMaxWidth(), color = soft(MISSED_TONE), shape = Corner.XL, label = title) {
                    Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("🔁", fontSize = Glyph.XXL)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = onSoft(MISSED_TONE))
                            Text(if (n == 1) tr(lang, "Do one again, and make it strong", "1 सवाल फिर से करो, पक्का हो जाएगा") else tr(lang, "Do $n again, and make them strong", "$n सवाल फिर से करो, पक्के हो जाएँगे"),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        val gamesBlock: @Composable () -> Unit = {
            val game = remember(ver, kid.nav) { kid.gameToday().first }
            Spacer(Modifier.height(14.dp))
            TapCard({ kid.go(Route.Games()) }, Modifier.fillMaxWidth(), color = soft(GAMES_TONE), shape = Corner.XL, label = tr(lang, "Games", "खेल")) {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("🎮", fontSize = Glyph.XXL)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(tr(lang, "Games", "खेल"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = onSoft(GAMES_TONE))
                        Text(tr(lang, "Today: ", "आज का खेल: ") + "${game.emoji} ${game.name(lang)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        val todayBlock: @Composable () -> Unit = {
            if (subjects.isNotEmpty()) {
                val plan = remember(ver, subjects, kid.nav) { TodayPlan.today(kid.store.kv, last, subjects, hard = kid.profile.hardSubject) }
                if (plan.steps.isNotEmpty()) {
                    SectionTitle(tr(lang, "Today's lesson", "आज का पाठ"), Modifier.enter(2))
                    TodayCard(plan, kid, lang, Modifier.enter(2)) { st ->
                        // the tick comes when the step is finished (TodayPlan.finished), not when it is opened
                        when (st.kind) {
                            TodayPlan.Kind.LEARN -> act.learn(st.packId, st.no)
                            TodayPlan.Kind.REVIEW, TodayPlan.Kind.QUIZ -> act.practice(st.packId, st.no)
                        }
                    }
                }
            } else if (last != null) {
                val s = kid.subject(last.packId)
                val ch = s?.chapter(last.chapterNo)
                if (s != null && ch != null) {
                    SectionTitle(tr(lang, "Pick up where you left off", "जहाँ छोड़ा था, वहीं से"), Modifier.enter(2))
                    ContinueCard(s, ch, lang, Modifier.enter(2)) { act.chapter(s.packId, ch.no) }
                }
            }
        }
        val subjectsBlock: @Composable () -> Unit = {
            SectionTitle(tr(lang, "Your subjects", "तुम्हारे विषय"), Modifier.enter(3))
            when {
                !kid.loaded -> Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.CircularProgressIndicator(Modifier.size(36.dp))   // B24: not an empty gap while subjects load
                }
                subjects.isEmpty() -> ComingSoon(p.classNo, lang, onAsk = { act.askAnything() }, onChange = { pickClass = true })
                else -> Grid(subjects) { s, m ->
                    // The bar is the whole subject (every chapter, as on the progress screen), not only the chapters begun:
                    // one finished chapter of eight is an eighth, not a full bar.
                    val sp = remember(ver, s) { vm.progress.let { pr ->
                        KidProgressMath.subject(s.chapters.map { ch -> pr.chapter(s.packId, ch.no).let { KidProgressMath.chapter(it.stepsDone, it.stepsTotal, it.bestPracticePct) } }) to
                            pr.subject(s.packId).stars } }
                    SubjectCard(s, lang, sp.first, sp.second, m.enter(4 + subjects.indexOf(s))) { kid.go(Route.Subject(s.packId)) }
                }
            }
        }
        LazyColumn(Modifier.fillMaxSize(), state = kid.listState(Route.Home), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 28.dp)) {
            item { header() }
            if (wide) item {
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    Column(Modifier.weight(1f)) { anuBlock(); todayBlock() }
                    Column(Modifier.weight(1f)) { toolsBlock(); bookBlock(); missedBlock(); levelBlock(); gamesBlock() }
                }
            } else {
                item { anuBlock() }
                // C6: today's lesson, the main thing to do, straight under अनु: one big button for the day (review, the
                // next lesson, its questions); it takes the place of "pick up where you left off", its first step anyway.
                item { todayBlock() }
                // The tools a child uses most, one tap each (they were below every subject card, two screens down).
                // Short labels so they fit one row in Hindi too.
                item { toolsBlock() }
                item { bookBlock() }
                // Teaching at the right level (research point 2): until the short maths check is done, it is offered here.
                item { missedBlock(); levelBlock(); gamesBlock() }
            }
            // Spoken English and the to-do list live in the बोलो and मेरा tabs; home keeps to study (UI point 16).
            item { subjectsBlock() }
            item { Spacer(Modifier.navigationBarsPadding()) }
        }
        StatusScrim()
        CelebrationHost(party)
    }
}

private const val MISSED_TONE = 0xFFE65100
/** The day (epoch day) अनु last greeted on its own; once a day is enough. */
private const val ANU_HELLO_DAY = "anu_hello_day"

private class Tool(val icon: androidx.compose.ui.graphics.vector.ImageVector, val title: String, val sub: String, val color: Long, val onClick: () -> Unit)

@Composable
private fun ToolTile(t: Tool, modifier: Modifier) {
    // t.sub is the full name, read out by TalkBack; the tile shows the short one.
    TapCard(t.onClick, modifier.heightIn(min = 96.dp), color = soft(t.color), shape = Corner.XL, label = t.sub) {
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(46.dp).clip(Corner.M).background(Color(t.color)), contentAlignment = Alignment.Center) {
                Icon(t.icon, null, tint = Color.White, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(t.title, style = MaterialTheme.typography.labelLarge.fit(t.title), fontWeight = FontWeight.Bold, color = onSoft(t.color),
                maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

/** A subject: its colour, a big emoji, its name, how many chapters and a little progress bar. */
@Composable
fun SubjectCard(s: KidSubject, lang: String, fraction: Float, stars: Int, modifier: Modifier, onClick: () -> Unit) {
    val st = s.style
    val shape = Corner.XL
    // 2.5D: lifted on a shadow of its own colour; the big picture behind and the badge in front float at different
    // speeds, so the card reads as layers
    TapCard(onClick, modifier.depth(shape, Color(st.color)).heightIn(min = 150.dp), brush = subjectBrush(st), shape = shape, label = s.title(lang)) {
        Box(Modifier.fillMaxWidth()) {
            // The subject's picture again, big and faint, running off the corner.
            SubjectIcon(st.key, Modifier.align(Alignment.BottomEnd).offset(x = 22.dp, y = 22.dp).floating(3400, 6.dp, 4f, phase = st.key.hashCode()).size(100.dp),
                Color.White.copy(alpha = 0.13f))
            Column(Modifier.padding(16.dp)) {
                Box(Modifier.floating(2600, 3.dp, 0f, phase = st.key.hashCode() / 3).size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
                    SubjectIcon(st.key, Modifier.size(30.dp))
                }
                Spacer(Modifier.height(10.dp))
                val name = s.name(lang)
                // C71: one line, so the cards of a row are the same height ("सामाजिक विज्ञान" in a smaller size)
                val nameStyle = if (name.length > 12) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge
                Text(name, style = nameStyle.fit(name), fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val n = tr(lang, if (s.chapters.size == 1) "1 chapter" else "${s.chapters.size} chapters", "${s.chapters.size} अध्याय") + if (stars > 0) "  ⭐ $stars" else ""
                Text(n, style = MaterialTheme.typography.bodySmall.fit(n), color = Color.White)
                Spacer(Modifier.height(8.dp))
                FillBar(fraction, Color.White, track = Color.White.copy(alpha = 0.3f), height = 6.dp)
            }
        }
    }
}

/** Today's lesson: the home's hero card, in the subject's own gradient: the day's steps with a tick for each one
 *  done, and one big white button for the next. */
@Composable
private fun TodayCard(plan: TodayPlan.Plan, kid: KidViewModel, lang: String, modifier: Modifier, onStep: (TodayPlan.Step) -> Unit) {
    val next = plan.next
    val s = kid.subject((next ?: plan.steps.last()).packId) ?: return
    val st = s.style
    val white = Color.White
    Box(modifier.fillMaxWidth().depth(Corner.XXL, Color(st.color), 12.dp).clip(Corner.XXL).background(subjectBrush(st))) {
        // the subject's icon, large and faint, in the corner (as on the subject cards)
        SubjectIcon(st.key, Modifier.size(150.dp).align(Alignment.TopEnd).offset(x = 36.dp, y = (-24).dp).alpha(0.16f))
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            // C74: "2 steps" until one is done; the chapter once here when every step is on it, not under each step
            val n = plan.steps.size
            val head = "${s.name(lang)} · " + if (plan.done.isEmpty()) tr(lang, if (n == 1) "1 step" else "$n steps", "$n कदम")
                else tr(lang, "${plan.done.size} of $n done", "$n में से ${plan.done.size} पूरे")
            Text(head, style = MaterialTheme.typography.labelLarge.fit(head), color = white.copy(alpha = 0.9f))
            val oneCh = plan.steps.map { it.packId to it.no }.distinct().size == 1
            val chOf: (TodayPlan.Step) -> String? = { step -> kid.subject(step.packId)?.chapter(step.no)?.let { c -> tr(lang, "Ch ${c.no}: ", "अध्याय ${c.no}: ") + c.title(lang) } }
            if (oneCh) chOf(plan.steps.first())?.let { t ->
                Text(t, style = MaterialTheme.typography.titleMedium.fit(t), fontWeight = FontWeight.Bold, color = white, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(4.dp))
            val go = if (plan.done.isEmpty()) tr(lang, "Start today's lesson", "आज का पाठ शुरू करो") else tr(lang, "Next step", "अगला कदम")
            for ((i, step) in plan.steps.withIndex()) {
                val done = step.kind in plan.done
                val now = step == next
                val what = when (step.kind) {
                    TodayPlan.Kind.REVIEW -> tr(lang, "Revise: questions from the last lesson", "दोहराओ: पिछले पाठ के सवाल")
                    TodayPlan.Kind.LEARN -> tr(lang, "New lesson, in short steps", "नया पाठ, छोटे-छोटे हिस्सों में")
                    TodayPlan.Kind.QUIZ -> tr(lang, "Questions on the new lesson", "नए पाठ के सवाल")
                }
                // Pawan, 20 Dec: a child taps a step first, so the next step's row starts it like the button below, with
                // a little press so the tap shows. C75: only that row; a later row does not start a different step
                val src = remember { MutableInteractionSource() }
                Row(Modifier.fillMaxWidth()
                    .then(if (now) Modifier.pressScale(src).clip(Corner.M)
                        .clickable(src, androidx.compose.material3.ripple(color = white), role = Role.Button, onClickLabel = go) { onStep(step) }
                    else Modifier)
                    .padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(if (done || now) white else white.copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center) {
                        Text(if (done) "✓" else "${i + 1}", color = if (done || now) Color(st.color) else white, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {   // B29: the tick marks a done step; no fading on the gradient
                        Text(what, style = MaterialTheme.typography.titleSmall.fit(what), color = white,
                            fontWeight = if (now) FontWeight.Bold else FontWeight.Medium)
                        if (!oneCh) chOf(step)?.let { sub ->
                            Text(sub, style = MaterialTheme.typography.bodySmall.fit(sub), color = white.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (next != null) {
                TapCard({ onStep(next) }, Modifier.fillMaxWidth(), color = white, shape = Corner.L, label = go) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center) {
                        // B30: a darker shade of the subject colour on the white button (4.5:1 or more; white in dark mode too)
                        Icon(Icons.Rounded.PlayArrow, null, tint = lerpBlack(Color(st.color), 0.4f), modifier = Modifier.size(30.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(go, style = MaterialTheme.typography.titleMedium.fit(go), fontWeight = FontWeight.Bold, color = lerpBlack(Color(st.color), 0.4f))
                    }
                }
            } else {
                val t = tr(lang, "Today's lesson is done! 🎉 See you tomorrow.", "आज का पाठ पूरा! 🎉 कल फिर मिलेंगे।")
                Text(t, style = MaterialTheme.typography.titleMedium.fit(t), fontWeight = FontWeight.Bold, color = white)
            }
        }
    }
}

@Composable
private fun ContinueCard(s: KidSubject, ch: KidChapter, lang: String, modifier: Modifier, onClick: () -> Unit) {
    val st = s.style
    val title = ch.title(lang)
    TapCard(onClick, modifier.fillMaxWidth(), color = soft(st.color), label = tr(lang, "Continue: $title", "जारी रखो: $title")) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(54.dp).clip(Corner.L).background(subjectBrush(st)), contentAlignment = Alignment.Center) {
                SubjectIcon(st.key, Modifier.size(32.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                val sub = "${s.name(lang)} · ${tr(lang, "Chapter ${ch.no}", "अध्याय ${ch.no}")}"
                Text(sub, style = MaterialTheme.typography.labelLarge.fit(sub), color = onSoft(st.color))
                Text(title, style = MaterialTheme.typography.titleMedium.fit(title), fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.size(48.dp).clip(CircleShape).background(Color(st.color)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(30.dp))
            }
        }
    }
}

@Composable
private fun ComingSoon(cls: Int, lang: String, onAsk: () -> Unit, onChange: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(Corner.XL)
        .background(Brush.linearGradient(listOf(soft(0xFF7C4DFF), soft(0xFFFFB627)))).padding(20.dp)) {
        Anu(AnuMood.THINK, Modifier.size(88.dp), lang)
        val t = tr(lang, "Class $cls chapters are coming soon!", "कक्षा $cls के अध्याय जल्द आ रहे हैं!")
        Text(t, style = MaterialTheme.typography.titleLarge.fit(t), fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        val b = tr(lang, "Till then, ask me anything from your books: by typing, speaking or with a photo.",
            "तब तक अपनी किताब से कुछ भी पूछो: लिखकर, बोलकर या फ़ोटो से।")
        Text(b, style = MaterialTheme.typography.bodyMedium.fit(b))
        Spacer(Modifier.height(12.dp))
        BigButton("💬", tr(lang, "Ask anything", "कुछ भी पूछो"), onAsk)
        Spacer(Modifier.height(10.dp))
        BigButton("🎒", tr(lang, "Change class", "कक्षा बदलो"), onChange,
            bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface)
    }
}

/** The class grid in a bottom sheet, from the home screen's class pill. A pick saves at once and closes the sheet. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun ClassSheet(lang: String, kid: KidViewModel, onClose: () -> Unit) {
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onClose,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding()) {
            val t = tr(lang, "Which class are you in?", "तुम किस कक्षा में हो?")
            Text(t, style = MaterialTheme.typography.titleLarge.fit(t), fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 14.dp))
            ClassGrid(lang, kid.profile.classNo, KidCatalog.classesWithPacks(kid.subjects), kid.loaded) {
                kid.save(kid.profile.copy(classNo = it)); onClose()
            }
        }
    }
}
