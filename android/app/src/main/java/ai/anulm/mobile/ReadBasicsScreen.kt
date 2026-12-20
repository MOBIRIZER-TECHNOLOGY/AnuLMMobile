package ai.anulm.mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private const val READ_TONE = 0xFF00695C
private const val READ_SPEECH = -44L
private const val CHECK = "check"

private fun ReadBasics.Step.name(lang: String) = tr(lang, en, hi)

fun learnToRead(of: String, lang: String) = if (of == "hi") tr(lang, "Learn to read Hindi", "हिंदी पढ़ना सीखो") else tr(lang, "Learn to read English", "अंग्रेज़ी पढ़ना सीखो")

/** "पढ़ना सीखो" (ReadBasics.kt) in Hindi or English ([of]): the steps with the next one marked, the check, or one step's round. */
@Composable
fun ReadBasicsScreen(vm: ChatViewModel, kid: KidViewModel, of: String, id: String?) {
    val track = kid.readTrack(of)
    val step = track.steps.firstOrNull { it.id == id }
    when { id == CHECK -> CheckView(vm, kid, track); step != null -> RoundView(vm, kid, track, step); else -> PathView(vm, kid, track) }
}

@Composable
private fun PathView(vm: ChatViewModel, kid: KidViewModel, track: KidViewModel.ReadTrack) {
    val lang = vm.lang; val of = track.of
    val found = track.found; val next = track.next
    val quiet = MaterialTheme.colorScheme.surfaceContainerHigh; val ink = MaterialTheme.colorScheme.onSurface
    Column(Modifier.fillMaxSize()) {
        KidTopBar(learnToRead(of, lang), lang, onBack = { kid.back() }, emoji = "📖")
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            val lead = when {
                found == null -> tr(lang, "First a few quick ones, so I know where to start. Listen and tap.", "पहले कुछ छोटे सवाल, ताकि पता चले कहाँ से शुरू करें। सुनो और टैप करो।")
                next == null -> tr(lang, "You read words and sentences well.", "तुम शब्द और वाक्य अच्छे से पढ़ ${kid.profile.g("लेते", "लेती")} हो।") + if (of == "hi") tr(lang, " Now build your speed!", " अब रफ़्तार बढ़ाओ!") else tr(lang, " Now talk in English!", " अब अंग्रेज़ी में बात करो!")
                else -> tr(lang, "One small step at a time.", "एक-एक छोटा कदम।")
            }
            Text(lead, Modifier.padding(vertical = 10.dp), style = MaterialTheme.typography.bodyLarge.fit(lead), color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (found == null) BigButton("👂", tr(lang, "Start", "शुरू करो"), { kid.go(Route.ReadBasics(of, CHECK)) }, Modifier.padding(vertical = 5.dp), bg = Color(READ_TONE), fg = Color.White,
                sub = tr(lang, "About 2 minutes", "करीब 2 मिनट"))
            if (found != null && next == null && of == "hi") BigButton("⏱️", tr(lang, "Reading speed", "पढ़ने की रफ़्तार"), { kid.go(Route.Reading) }, Modifier.padding(vertical = 5.dp), bg = Color(READ_TONE), fg = Color.White)
            track.steps.forEachIndexed { i, s ->
                val now = found != null && s == next; val done = s.id in track.passed || i < (found ?: 0)
                BigButton(if (done) "✅" else s.emoji, s.name(lang), { kid.go(Route.ReadBasics(of, s.id)) }, Modifier.padding(vertical = 5.dp), bg = if (now) Color(READ_TONE) else quiet, fg = if (now) Color.White else ink,
                    sub = if (now) tr(lang, "Start here · 5 questions", "यहाँ से शुरू करो · 5 सवाल") else if (done) tr(lang, "Strong · play again any time", "पक्का · जब चाहो फिर खेलो") else null)
            }
            Spacer(Modifier.height(16.dp).navigationBarsPadding())
        }
    }
}

/** One question: अनु says it (or the child reads the sentence), three ways to write it, and after a slip the right one again. */
@Composable
private fun Ask(vm: ChatViewModel, q: ReadBasics.Item, of: String, key: Any, onNext: (Boolean) -> Unit) {
    val lang = vm.lang
    val sounds = LocalSounds.current
    var picked by remember(key) { mutableStateOf<String?>(null) }
    val slip = picked != null && picked != q.answer
    fun say() = vm.speaker.speak(READ_SPEECH, if (slip && q.text.isNotEmpty()) q.text + "\n" + q.answer else ReadBasics.cue(q, of), of)
    LaunchedEffect(key) { say() }
    LaunchedEffect(key, picked) { if (picked != null) { sounds?.play(if (slip) Sound.WRONG else Sound.RIGHT); if (slip) say() else { delay(1100); onNext(true) } } }
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp).clip(Corner.XL).background(soft(READ_TONE)).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (q.text.isNotEmpty()) {
            Text(q.text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmall.copy(lineHeight = 44.sp).fit(q.text), fontWeight = FontWeight.Bold, color = onSoft(READ_TONE))
            Text(q.say, Modifier.fillMaxWidth().padding(top = 10.dp), style = MaterialTheme.typography.titleMedium.fit(q.say))
        } else {
            if (q.emoji.isNotEmpty()) Text(q.emoji, fontSize = Glyph.XXL)
            val t = tr(lang, "Listen, then tap how it is written", "सुनो, फिर सही लिखा हुआ चुनो")
            Text(t, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.titleMedium.fit(t), textAlign = TextAlign.Center, color = onSoft(READ_TONE))
        }
    }
    BigButton("🔊", if (q.text.isEmpty()) tr(lang, "Hear it again", "फिर से सुनो") else if (slip) tr(lang, "Hear the sentence", "वाक्य सुनो") else tr(lang, "Hear the question", "सवाल सुनो"), { say() },
        bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface)
    Spacer(Modifier.height(8.dp))
    // numbers before the choices: a letter there would be one more letter to read
    Column(Modifier.selectableGroup()) { q.options.forEachIndexed { i, o ->
        val st = when { picked == null -> OptionState.IDLE; o == q.answer -> OptionState.RIGHT; o == picked -> OptionState.WRONG; else -> OptionState.IDLE }
        AnswerOption(o, "${i + 1}", st, selected = picked == o, enabled = picked == null, lang = lang) { picked = o }
    } }
    if (slip) {
        val t = tr(lang, "This one is right: ${q.answer}. Listen and look at it once.", "सही यह है: ${q.answer}। सुनो और एक बार ध्यान से देखो।")
        Text(t, Modifier.padding(vertical = 10.dp), style = MaterialTheme.typography.titleMedium.fit(t), fontWeight = FontWeight.Bold)
        BigButton("➡️", tr(lang, "Next", "आगे"), { vm.speaker.stop(); onNext(false) }, bg = Color(READ_TONE), fg = Color.White)
    }
}

@Composable
private fun CheckView(vm: ChatViewModel, kid: KidViewModel, track: KidViewModel.ReadTrack) {
    val lang = vm.lang; val steps = track.steps
    var c by remember { mutableStateOf(ReadBasics.check(steps.size)) }
    var n by remember { mutableIntStateOf(0) }
    val sets = remember { steps.map { ReadBasics.round(it, n = ReadBasics.CHECK) } }
    if (c.done) { LaunchedEffect(Unit) { track.checked(c.found); kid.replace(Route.ReadBasics(track.of)) }; return }
    Column(Modifier.fillMaxSize()) {
        KidTopBar(tr(lang, "Where do we start?", "कहाँ से शुरू करें?"), lang, onBack = { vm.speaker.stop(); kid.back() }, emoji = "👂")
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Ask(vm, sets[c.at][c.right], track.of, n) { ok -> c = ReadBasics.answer(c, ok); n++ }
            Spacer(Modifier.height(16.dp).navigationBarsPadding())
        }
    }
}

@Composable
private fun RoundView(vm: ChatViewModel, kid: KidViewModel, track: KidViewModel.ReadTrack, s: ReadBasics.Step) {
    val lang = vm.lang; val steps = track.steps; val of = track.of
    var round by remember(s.id) { mutableIntStateOf(0) }
    var n by remember(s.id, round) { mutableIntStateOf(0) }
    var right by remember(s.id, round) { mutableIntStateOf(0) }
    val items = remember(s.id, round) { ReadBasics.round(s) }
    Column(Modifier.fillMaxSize()) {
        KidTopBar(s.name(lang), lang, onBack = { vm.speaker.stop(); kid.back() }, emoji = s.emoji)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (n < items.size) {
                FillBar(n / items.size.toFloat(), Color(READ_TONE), Modifier.fillMaxWidth().padding(vertical = 8.dp), track = soft(READ_TONE))
                Ask(vm, items[n], of, "${s.id}$round/$n") { ok -> kid.skills.answered("reading:$of:${s.id}", ok); if (ok) right++; n++ }
            } else {
                val ok = right >= ReadBasics.PASS
                LaunchedEffect(s.id, round) { track.finished(s, right) }
                Anu(if (ok) AnuMood.CHEER else AnuMood.HELLO, Modifier.padding(top = 24.dp).size(140.dp), lang)
                val head = if (ok) tr(lang, "${s.en}: strong!", "${s.hi}: पक्का!") else tr(lang, "Good try! Once more and it will stick.", "अच्छी कोशिश! एक बार और, फिर पक्का हो जाएगा।")
                Text(head, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.headlineSmall.fit(head), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                val sub = tr(lang, "$right of ${items.size} right", "${items.size} में से $right सही")
                Text(sub, Modifier.padding(top = 6.dp, bottom = 20.dp), style = MaterialTheme.typography.titleMedium.fit(sub), color = MaterialTheme.colorScheme.onSurfaceVariant)
                val next = steps.getOrNull(steps.indexOf(s) + 1)
                if (ok && next != null) BigButton(next.emoji, tr(lang, "Next: ${next.en}", "अगला: ${next.hi}"), { kid.replace(Route.ReadBasics(of, next.id)) }, bg = Color(READ_TONE), fg = Color.White)
                else if (ok && of == "hi") BigButton("⏱️", tr(lang, "Reading speed", "पढ़ने की रफ़्तार"), { kid.replace(Route.Reading) }, bg = Color(READ_TONE), fg = Color.White)
                else BigButton("🔁", tr(lang, "Once more", "एक बार और"), { round++ }, bg = Color(READ_TONE), fg = Color.White)
                Spacer(Modifier.height(10.dp))
                BigButton("🏠", tr(lang, "Home", "होम"), { kid.go(Route.Home) }, bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface)
            }
            Spacer(Modifier.height(16.dp).navigationBarsPadding())
        }
    }
}
