package ai.anulm.mobile

import android.Manifest
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp

const val GAMES_TONE = 0xFFAD1457
private const val GAME_SPEECH = -43L

/** "खेल": the games (Games.kt, WordBuild.kt, Tables.kt, Clock.kt, DayCalendar.kt, Measure.kt, Shop.kt), the mystery stories with their best stars. */
@Composable
fun GamesScreen(vm: ChatViewModel, kid: KidViewModel) {
    val lang = vm.lang
    val stories = rememberStories()
    Column(Modifier.fillMaxSize()) {
        KidTopBar(tr(lang, "Games", "खेल"), lang, onBack = { kid.back() }, emoji = "🎮")
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            BigButton("🧑‍🏫", tr(lang, "Teach Anu", "सिखाओ गुरुजी को"), { kid.go(Route.Games("teach")) }, Modifier.padding(vertical = 8.dp), bg = Color(GAMES_TONE), fg = Color.White,
                sub = tr(lang, "You are the teacher: explain it to Anu", "तुम गुरुजी, अनु विद्यार्थी: उसे समझाओ"))
            BigButton("✖️", tr(lang, "Times tables", "पहाड़े"), { kid.go(Route.Games("tables")) }, Modifier.padding(vertical = 5.dp),
                bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface, sub = tr(lang, "Hear them, say them, then answer", "सुनो, साथ बोलो, फिर बताओ"))
            BigButton("🕒", tr(lang, "Read the clock", "घड़ी देखो"), { kid.go(Route.Games("clock")) }, Modifier.padding(vertical = 5.dp),
                bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface, sub = tr(lang, "Full, half and quarter hours", "सवा, साढ़े, पौने, डेढ़, ढाई"))
            BigButton("📅", tr(lang, "The calendar", "कैलेंडर देखो"), { kid.go(Route.Games("calendar")) }, Modifier.padding(vertical = 5.dp),
                bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface, sub = tr(lang, "Days, months and dates", "कल, परसों, महीने और तारीख़"))
            BigButton("⚖️", tr(lang, "Measuring", "नाप-तौल"), { kid.go(Route.Games("measure")) }, Modifier.padding(vertical = 5.dp),
                bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface, sub = tr(lang, "Metres, kilograms, litres", "मीटर, किलो, लीटर, पाव और डेढ़"))
            BigButton("🛒", tr(lang, "The shop", "दुकान"), { kid.go(Route.Games("shop")) }, Modifier.padding(vertical = 5.dp),
                bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface, sub = tr(lang, "Pay the price, count the change", "सही पैसे दो, बाकी गिनो"))
            for (of in listOf("hi", "en")) BigButton("🧩", if (of == "hi") tr(lang, "Build Hindi words", "शब्द बनाओ: हिंदी") else tr(lang, "Build English words", "शब्द बनाओ: अंग्रेज़ी"), { kid.go(Route.Games("build", of)) }, Modifier.padding(vertical = 5.dp),
                bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface, sub = tr(lang, "Hear a word, build it from tiles", "शब्द सुनो, टुकड़ों से बनाओ"))
            SectionTitle(tr(lang, "Mystery stories", "रहस्य कहानी"))
            for (s in stories) BigButton(s.emoji, s.title.of(lang), { kid.go(Route.Games("mystery", s.id)) }, Modifier.padding(vertical = 5.dp),
                bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface,
                sub = kid.gameStars(s.id).let { if (it > 0) "⭐".repeat(it) else tr(lang, "${s.clues.size} clues", "${s.clues.size} सुराग") })
            Spacer(Modifier.height(16.dp).navigationBarsPadding())
        }
    }
}

@Composable
private fun rememberStories(): List<Games.Story> {
    val ctx = LocalContext.current
    return remember { Games.stories(ctx.assets.open("mystery_v1.json").bufferedReader().readText()) }
}

@Composable
private fun Panel(text: String, strong: Boolean = false) = Column(Modifier.fillMaxWidth().padding(vertical = 8.dp).clip(Corner.XL).background(soft(GAMES_TONE)).padding(18.dp)) {
    Text(text, style = (if (strong) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge).fit(text), fontWeight = if (strong) FontWeight.Bold else null,
        color = if (strong) onSoft(GAMES_TONE) else MaterialTheme.colorScheme.onSurface)
}

/** One mystery: the story, a clue at a time (a wrong choice gets the working, then another go), then the child names who it was. */
@Composable
fun MysteryScreen(vm: ChatViewModel, kid: KidViewModel, id: String) {
    val lang = vm.lang
    val speaker = LocalReplay.current
    val sounds = LocalSounds.current
    val s = rememberStories().firstOrNull { it.id == id } ?: return GamesScreen(vm, kid)
    var at by remember(id) { mutableIntStateOf(-1) }                    // -1: the beginning; clues.size: who was it?
    var slips by remember(id) { mutableIntStateOf(0) }
    var tried by remember(id, at) { mutableStateOf(emptySet<Int>()) }
    var solved by remember(id, at) { mutableStateOf(false) }
    var named by remember(id) { mutableStateOf<String?>(null) }
    val clue = s.clues.getOrNull(at)
    val out = s.clues.take(if (solved) at + 1 else at.coerceAtLeast(0)).map { it.out }
    val end = named == s.culprit.id
    val say = when { at < 0 -> s.intro.of(lang); end -> s.end.of(lang); clue != null -> clue.tale.of(lang) + "\n" + clue.q.of(lang); else -> s.ask.of(lang) }
    LaunchedEffect(at, end) { speaker?.speak(GAME_SPEECH, say, lang) }
    LaunchedEffect(end) { if (end) { sounds?.play(Sound.DONE); kid.storySolved(s, Games.stars(slips)) } }
    Column(Modifier.fillMaxSize()) {
        KidTopBar(s.title.of(lang), lang, onBack = { speaker?.stop(); kid.back() }, emoji = s.emoji, say = say)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            // the suspects, struck out as the clues rule them out; in the end one is chosen
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (p in s.suspects) {
                    val gone = p.id in out
                    Column(Modifier.weight(1f).alpha(if (gone) 0.4f else 1f).clip(Corner.L).background(soft(GAMES_TONE)).padding(vertical = 10.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(p.emoji, fontSize = Glyph.XL)
                        Text(p.name.of(lang), style = MaterialTheme.typography.labelMedium.fit(p.name.of(lang)), textAlign = TextAlign.Center, textDecoration = if (gone) TextDecoration.LineThrough else null)
                    }
                }
            }
            when {
                at < 0 -> { Panel(s.intro.of(lang)); Go("🔍", tr(lang, "Open the first clue", "पहला सुराग खोलो")) { at = 0 } }
                clue != null -> {
                    val head = tr(lang, "Clue ${at + 1} of ${s.clues.size}", "सुराग ${at + 1} / ${s.clues.size}")
                    Text(head, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Panel(clue.tale.of(lang)); Text(clue.q.of(lang), Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.titleLarge.fit(clue.q.of(lang)), fontWeight = FontWeight.Bold)
                    clue.options.forEachIndexed { i, o ->
                        val st = when { solved && i == clue.answer -> OptionState.RIGHT; i in tried -> OptionState.WRONG; else -> OptionState.IDLE }
                        AnswerOption(o.of(lang), optionLetter(i, lang), st, selected = i in tried || solved && i == clue.answer, enabled = !solved && i !in tried, lang = lang) {
                            if (i == clue.answer) { solved = true; sounds?.play(Sound.RIGHT); speaker?.speak(GAME_SPEECH, clue.why.of(lang), lang) }
                            else { tried = tried + i; slips++; sounds?.play(Sound.WRONG) }
                        }
                    }
                    if (solved) { Panel(clue.why.of(lang)); Go("➡️", if (at + 1 < s.clues.size) tr(lang, "Next clue", "अगला सुराग") else tr(lang, "Solve the mystery", "रहस्य सुलझाओ")) { speaker?.stop(); at++ } }
                    else if (tried.isNotEmpty()) Note(tr(lang, "Not that one. Read the clue once more and work it out again.", "यह नहीं। सुराग एक बार और पढ़ो, फिर हिसाब लगाओ।"))
                }
                !end -> {
                    Text(say, Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.titleLarge.fit(say), fontWeight = FontWeight.Bold)
                    for (p in s.suspects) BigButton(p.emoji, p.name.of(lang), { if (p.id != s.culprit.id) { slips++; sounds?.play(Sound.WRONG) }; named = p.id }, Modifier.padding(vertical = 5.dp),
                        bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface)
                    s.clues.firstOrNull { it.out == named }?.let { Note(tr(lang, "Remember the clue: ", "सुराग याद करो: ") + it.why.of(lang)) }
                }
                else -> {
                    val stars = "⭐".repeat(Games.stars(slips))
                    Text(tr(lang, "Mystery solved! ", "रहस्य सुलझ गया! ") + stars, Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Panel(s.end.of(lang)); Go("🎮", tr(lang, "More games", "और खेल")) { speaker?.stop(); kid.back() }
                }
            }
            Spacer(Modifier.height(16.dp).navigationBarsPadding())
        }
    }
}

@Composable
private fun Go(emoji: String, text: String, onClick: () -> Unit) = BigButton(emoji, text, onClick, Modifier.padding(vertical = 8.dp), bg = Color(GAMES_TONE), fg = Color.White)

@Composable
private fun Note(text: String) = Text(text, Modifier.padding(vertical = 10.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyLarge.fit(text))

/** The child teaches, by voice or typing; अनु says what she understood and asks about the rest. */
@Composable
fun TeachScreen(vm: ChatViewModel, kid: KidViewModel) {
    val lang = vm.lang; val hi = lang == "hi"
    val speaker = LocalReplay.current
    val all = remember(vm.allPacks, lang) { Games.lessons(vm.allPacks, lang).shuffled() }
    var n by remember { mutableIntStateOf(0) }
    var round by remember(all, n) { mutableStateOf(all.getOrNull(if (all.isEmpty()) 0 else n % all.size)?.let { Games.Round(it) }) }
    var said by remember(all, n) { mutableStateOf<String?>(null) }
    var typed by remember(all, n) { mutableStateOf("") }
    var micNote by remember(all, n) { mutableStateOf<String?>(null) }
    val r = round
    val anu = when { r == null -> tr(lang, "The books are opening…", "किताबें खुल रही हैं…"); r.tries == 0 -> tr(lang, "Teacher, I don't understand this: ", "गुरुजी, मुझे यह समझ नहीं आया: ") + Games.spoken(r.q.question) + tr(lang, " Please explain!", " मुझे समझाओ!"); else -> Games.reply(r, hi) }
    LaunchedEffect(r?.q?.id, r?.tries) { if (r != null) speaker?.speak(GAME_SPEECH, anu, lang) }
    LaunchedEffect(r?.over) { if (r?.over == true) kid.taught(r) }
    fun teach(t: String) { val cur = round ?: return; if (t.isBlank() || cur.over) return; said = t.trim(); typed = ""; micNote = null; round = Games.teach(cur, t) }
    val mic = rememberExplainedPermission(Manifest.permission.RECORD_AUDIO, lang, PermissionText.mic(lang)) {
        speaker?.stop(); if (!vm.listenTo(lang) { teach(it) }) micNote = tr(lang, "The microphone could not start. Type it below.", "माइक शुरू नहीं हुआ। नीचे लिखकर समझाओ।") }
    DisposableEffect(Unit) { onDispose { if (vm.listening) vm.stopListening() } }
    Column(Modifier.fillMaxSize().imePadding()) {
        KidTopBar(tr(lang, "Teach Anu", "सिखाओ गुरुजी को"), lang, onBack = { speaker?.stop(); kid.back() }, emoji = "🧑‍🏫", say = anu)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            AnuTalking(vm.speaker.speaking == GAME_SPEECH, vm.speaker, Modifier.size(140.dp), if (r?.done == true) AnuMood.CHEER else AnuMood.THINK, vm.listening, lang)
            Panel(anu, strong = r?.tries == 0)
            if (r == null) return@Column
            if (r.tries > 0) Note(tr(lang, "The question: ", "सवाल: ") + Games.spoken(r.q.question))
            // what she has understood so far
            Row(Modifier.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr(lang, "Anu understood:", "अनु को समझ आया:"), style = MaterialTheme.typography.labelLarge)
                r.q.points.indices.forEach { i -> Text(if (i in r.found) "💡" else "⚪", fontSize = Glyph.M) }
            }
            said?.let { Note(tr(lang, "You said: ", "तुमने कहा: ") + it) }
            if (!r.over) {
                val on = vm.listening
                val t = if (on) tr(lang, "Anu is listening… tap when done", "अनु सुन रही है… हो जाए तो टैप करो") else tr(lang, "Explain by speaking", "बोलकर समझाओ")
                OutlinedButton({ if (on) vm.stopListening() else mic() }, Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(vertical = 4.dp)) {
                    Icon(Icons.Rounded.Mic, null, tint = if (on) Color(GAMES_TONE) else MaterialTheme.colorScheme.primary); Spacer(Modifier.width(8.dp)); Text(t, style = MaterialTheme.typography.titleMedium.fit(t)) }
                micNote?.let { Note(it) }
                OutlinedTextField(typed, { typed = it.take(400) }, Modifier.fillMaxWidth(), label = { Text(tr(lang, "Or type it here", "या यहाँ लिखो")) }, shape = Corner.M, minLines = 2)
                if (typed.isNotBlank()) Go("🗣️", tr(lang, "Tell Anu", "अनु को बताओ")) { teach(typed) }
            } else {
                Text("⭐".repeat(r.stars), fontSize = Glyph.XXL)
                Panel(tr(lang, "The whole answer: ", "पूरा जवाब: ") + r.q.answerText)
                Go("➡️", tr(lang, "Teach something else", "कुछ और सिखाओ")) { speaker?.stop(); n++ }
            }
            Spacer(Modifier.height(16.dp).navigationBarsPadding())
        }
    }
}
