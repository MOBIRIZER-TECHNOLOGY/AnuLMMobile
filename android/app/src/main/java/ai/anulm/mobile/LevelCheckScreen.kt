package ai.anulm.mobile

import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.DisposableEffect
import android.Manifest

private const val LEVEL_TONE = 0xFF00897B
private const val LEVEL_SPEECH = -41L

/** "गणित का स्तर": the short level check (LevelCheck.kt), one question at a time, read aloud; the child taps or says
 *  the answer (Phase 2: a spoken check); then the level found, and the reading part (the reading meter) next. */
@Composable
fun LevelCheckScreen(vm: ChatViewModel, kid: KidViewModel, act: KidActions) {
    val lang = vm.lang
    val ctx = LocalContext.current
    val items = remember { LevelCheck.load(ctx) }
    var s by remember { mutableStateOf(LevelCheck.start(kid.profile.classNo)) }
    var picked by remember { mutableStateOf<String?>(null) }
    val q = LevelCheck.next(items, s)
    val speaker = LocalReplay.current
    Column(Modifier.fillMaxSize()) {
        KidTopBar(tr(lang, "My maths level", "मेरा गणित का स्तर"), lang, onBack = { kid.back() }, emoji = "📏",
            say = q?.let { tr(lang, it.q, it.qHi) })   // B127: replay in the top bar, as on other screens
        if (q == null) {
            val r = LevelCheck.result(items, s)
            LaunchedEffect(r) { kid.levelFound(r) }
            LevelResult(r, kid.profile.classNo, lang, basics = kid.basicsNext, onBasics = { kid.replace(Route.Basics(it)) }, onReading = { kid.replace(Route.Reading) },
                onPlan = { act.askAnything(); vm.send(tr(lang, "Make my plan", "मेरा प्लान बनाओ")) }, onHome = { kid.go(Route.Home) })
            return@Column
        }
        val text = tr(lang, q.q, q.qHi)
        LaunchedEffect(q.id) { picked = null; speaker?.speak(LEVEL_SPEECH, text, lang) }
        LaunchedEffect(picked) { if (picked != null) { delay(1500); s = LevelCheck.answer(s, q, picked!!) } }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            FillBar((s.asked.size / 8f).coerceAtMost(1f), Color(LEVEL_TONE), Modifier.fillMaxWidth().padding(vertical = 8.dp), track = soft(LEVEL_TONE))   // B128
            val intro = tr(lang, "A few quick questions, so I can teach from where you are. It's not a test!",
                "कुछ छोटे सवाल, ताकि मैं वहीं से पढ़ाऊँ जहाँ तुम हो। यह परीक्षा नहीं है!")
            if (s.asked.isEmpty()) Text(intro, Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.bodyLarge.fit(intro),
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            ChoiceQuestion(vm, q, picked, LEVEL_TONE) { picked = it }
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

/** A maths question with its choices, to tap or to say (the level check and the basics). [picked] is the child's
 *  choice, shown right or wrong; [match] finds the choice in what was said; [prompt] is the words of the microphone button; [of] is the language
 *  it listens for; [say], if given, is read by a button beside the question; [onPick] is called once per question. */
@Composable
fun ChoiceQuestion(vm: ChatViewModel, q: LevelCheck.Item, picked: String?, tone: Long, match: (LevelCheck.Item, String) -> String? = LevelCheck::heard, prompt: String? = null, of: String = vm.lang, say: String? = null, onPick: (String) -> Unit) {
    val lang = vm.lang
    val speaker = LocalReplay.current
    // the spoken answer: what the ear heard, shown so the child sees what अनु understood
    var heard by remember(q.id) { mutableStateOf<String?>(null) }
    var unclear by remember(q.id) { mutableStateOf(false) }
    var micNote by remember(q.id) { mutableStateOf<String?>(null) }
    // the ear answers later: by then the choice may have been tapped
    val chosen = androidx.compose.runtime.rememberUpdatedState(picked)
    // a turn of the ear that ends with no words (too short or too soft) says so here, not only in the chat
    var waiting by remember { mutableStateOf(false) }
    LaunchedEffect(vm.listening, vm.busy) {
        if (waiting && !vm.listening && !vm.busy) { waiting = false
            if (heard == null && chosen.value == null) micNote = tr(lang, "I couldn't hear that clearly. Say it again a little louder, or tap your answer.",
                "मुझे साफ़ सुनाई नहीं दिया। थोड़ा ज़ोर से फिर बोलो, या उत्तर पर टैप करो।") }
    }
    val listen = { item: LevelCheck.Item ->
        speaker?.stop(); micNote = null; heard = null
        if (vm.listenTo(of) { t -> if (t.isNotBlank() && !LevelCheck.noise(t)) { micNote = null; heard = t.trim()
                val o = match(item, t); unclear = o == null; if (o != null && chosen.value == null) onPick(o) } }) waiting = true
        else micNote = tr(lang, "The microphone could not start. Tap your answer.", "माइक शुरू नहीं हुआ। उत्तर पर टैप करो।")
    }
    var askFor by remember { mutableStateOf<LevelCheck.Item?>(null) }
    val mic = rememberExplainedPermission(Manifest.permission.RECORD_AUDIO, lang, PermissionText.mic(lang)) { askFor?.let(listen) }
    DisposableEffect(Unit) { onDispose { if (vm.listening) vm.stopListening() } }
    val text = tr(lang, q.q, q.qHi)
    // no shadow here: the soft colour is see-through and a shadow would show through it as a box
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp).clip(Corner.XL).background(soft(tone)).padding(22.dp)) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium.fit(text), fontWeight = FontWeight.Bold, color = onSoft(tone))
        if (say != null) ReplayButton(say, of, tint = onSoft(tone))
    }
    Column(Modifier.selectableGroup()) { q.options.forEachIndexed { k, o ->
        val st = when { picked == null -> OptionState.IDLE; o == q.answer -> OptionState.RIGHT; o == picked -> OptionState.WRONG; else -> OptionState.IDLE }
        AnswerOption(o, optionLetter(k, lang), st, selected = picked == o, enabled = picked == null, lang = lang) { if (vm.listening) vm.stopListening(); onPick(o) }
    } }
    if (picked != null) return
    Spacer(Modifier.height(10.dp))
    val on = vm.listening
    val sayIt = if (on) tr(lang, "Listening… tap to stop", "सुन रही हूँ… रोकने के लिए टैप करो") else prompt ?: if (lang == "hi" && q.options.all { o -> o.all { it.isDigit() } }) ANSWER_IS   // a number in a sentence is heard far more surely than alone
        else tr(lang, "Say the answer", "उत्तर बोलकर बताओ")
    OutlinedButton({ if (on) vm.stopListening() else { askFor = q; mic() } }, Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        Icon(Icons.Rounded.Mic, null, tint = if (on) Color(tone) else MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(8.dp))
        Text(sayIt, style = MaterialTheme.typography.titleMedium.fit(sayIt))
    }
    (micNote ?: heard?.let { h -> if (unclear) tr(lang, "I heard \"$h\". Say it again, or tap your answer.", "मैंने सुना \"$h\"। फिर से बोलो, या उत्तर पर टैप करो।")
            else tr(lang, "I heard \"$h\".", "मैंने सुना \"$h\"।") })?.let { t ->
        Text(t, Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium.fit(t),
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LevelResult(r: LevelCheck.Result, classNo: Int, lang: String, basics: Basics.Skill?, onBasics: (String) -> Unit,
                        onReading: () -> Unit, onPlan: () -> Unit, onHome: () -> Unit) {
    val (skillHi, skillEn) = r.missedSkill?.split("|")?.let { parts -> parts[0] to parts.getOrElse(1) { parts[0] } } ?: (null to null)
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Anu(if (r.level >= classNo) AnuMood.CHEER else AnuMood.HELLO, Modifier.size(140.dp), lang)
        Spacer(Modifier.height(12.dp))
        val head = when {
            r.level >= classNo -> tr(lang, "You're right at your class level. Well done!", "तुम अपनी कक्षा के स्तर पर हो। शाबाश!")
            r.level < LevelCheck.MIN -> tr(lang, "Let's start from the very first steps.", "चलो बिल्कुल शुरुआत से पक्का करते हैं।")
            else -> tr(lang, "Your maths is like Class ${r.level} for now.", "अभी तुम्हारा गणित कक्षा ${r.level} जैसा है।")
        }
        Text(head, style = MaterialTheme.typography.headlineSmall.fit(head), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        if (skillHi != null) {
            val sub = tr(lang, "First we make $skillEn strong, then your class chapters.", "पहले $skillHi पक्का करेंगे, फिर कक्षा के अध्याय।")
            Text(sub, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyLarge.fit(sub), textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(24.dp))
        // below the class: teaching starts at the first skill missed (Basics.kt)
        if (basics != null) {
            BigButton(basics.emoji, tr(lang, "Make it strong: ${basics.en}", "पक्का करो: ${basics.hi}"), { onBasics(basics.id) }, bg = Color(LEVEL_TONE), fg = Color.White)
            Spacer(Modifier.height(10.dp))
        }
        // the second part of the check: reading aloud (the reading meter, about 2 minutes)
        BigButton("📖", tr(lang, "Now read aloud for me (2 min)", "अब पढ़कर सुनाओ (2 मिनट)"), onReading,
            bg = if (basics == null) Color(LEVEL_TONE) else MaterialTheme.colorScheme.surfaceContainerHigh, fg = if (basics == null) Color.White else MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(10.dp))
        BigButton("🗓️", tr(lang, "Make my plan", "मेरा प्लान बनाओ"), onPlan, bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(10.dp))
        BigButton("🏠", tr(lang, "Home", "होम"), onHome, bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface)
    }
}
