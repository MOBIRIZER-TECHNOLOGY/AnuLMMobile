package ai.anulm.mobile

import android.Manifest
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * First start as a talk with अनु (Pawan, 20 Dec: "बहुत पावरफुल और मॉडर्न… इंटरेक्टिव… टाइप ना करना पड़े, बोल के
 * ही सब कुछ समझे"). अनु asks each question aloud, the microphone opens by itself when she stops, and the child
 * answers by speaking: language, name (said back to check), boy or girl, class, board and the hardest subject,
 * then picks a buddy. Every question also has big buttons, so a tap always works (no microphone, no ear yet, a
 * noisy room); typing is only a fallback for a name the ear did not get. Everything stays on this phone.
 * The words heard are turned into choices by [OnboardHear].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceOnboarding(vm: ChatViewModel, kid: KidViewModel, onDone: (Profile) -> Unit) {
    var p by remember { mutableStateOf(kid.profile) }
    var lang by remember { mutableStateOf(vm.lang) }
    var step by remember { mutableStateOf(Ask.LANG) }
    var heardName by remember { mutableStateOf<String?>(null) }
    var misses by remember { mutableIntStateOf(0) }
    var typing by remember { mutableStateOf(false) }
    var micOk by remember { mutableStateOf(true) }
    val talk = remember { mutableStateListOf<Line>() }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var said by remember { mutableIntStateOf(0) }
    var asked by remember { mutableStateOf<Ask?>(null) }
    val ready = KidCatalog.classesWithPacks(kid.subjects)

    fun anuSays(t: String) { talk.add(Line(true, t)) }
    fun childSays(t: String) { talk.add(Line(false, t)) }

    /** The question for [s] in the child's words so far. */
    fun question(s: Ask): String = when (s) {
        Ask.LANG -> "नमस्ते! मैं अनु हूँ, तुम्हारी पढ़ाई की दोस्त। हम हिंदी में बात करें या English में?"
        Ask.NAME -> tr(lang, "What's your name?", "तुम्हारा नाम क्या है?")
        Ask.CHECK -> tr(lang, "So your name is ${heardName.orEmpty()}, right?", "तो तुम्हारा नाम ${heardName.orEmpty()} है, सही?")
        Ask.GENDER -> tr(lang, "${hello(p)}are you a boy or a girl?", "${hello(p)}तुम लड़का हो या लड़की?")
        Ask.CLASS -> tr(lang, "Which class are you in?", p.g("तुम कौन सी कक्षा में पढ़ते हो?", "तुम कौन सी कक्षा में पढ़ती हो?"))
        Ask.BOARD -> tr(lang, "Which board: CBSE, Bihar Board, or another?", "तुम्हारा बोर्ड कौन सा है? CBSE, बिहार बोर्ड या कोई दूसरा?")
        Ask.HARD -> tr(lang, "Which subject feels the hardest?", "कौन सा विषय सबसे मुश्किल लगता है?")
        Ask.BUDDY -> tr(lang, "Last one: pick your buddy!", "आख़िरी बात: अपना साथी चुनो!")
        Ask.DONE -> tr(lang, "Great${p.name.takeIf { it.isNotBlank() }?.let { ", $it" }.orEmpty()}! Let's begin!",
            "बढ़िया${p.name.takeIf { it.isNotBlank() }?.let { ", $it" }.orEmpty()}! चलो शुरू करते हैं!")
    }

    fun next(s: Ask) { misses = 0; typing = false; step = s }

    /** An answer for the current step, spoken or tapped; null keeps the step and asks again. */
    fun answer(s: Ask, heard: String?, tapped: Boolean) {
        if (s != step) return
        if (heard == null && !tapped) { misses = 2; return }   // nothing said: no "sorry", the mic waits for a tap
        // a label or a long run of words is the room, not the child: not shown, asked once more
        val noise = !tapped && (HeardCheck.junk(heard!!) || OnboardHear.roomTalk(heard))
        if (!tapped && !noise) childSays(heard!!)
        fun missed() {
            misses++
            anuSays(if (misses >= 2) tr(lang, "Tap your answer below.", "नीचे से चुन लो।") else if (s == Ask.CLASS) tr(lang, "Sorry, say it once more? Like this: class five.", "माफ़ करना, एक बार फिर बोलो? जैसे: पाँचवीं कक्षा।")
                else tr(lang, "Sorry, say it once more?", "माफ़ करना, एक बार फिर बोलो?"))
            said++
        }
        if (noise) { missed(); return }
        when (s) {
            Ask.LANG -> OnboardHear.lang(heard.orEmpty())?.let { lang = it; vm.lang = it; next(Ask.NAME) } ?: missed()
            Ask.NAME -> OnboardHear.name(heard.orEmpty())?.let { heardName = it; next(Ask.CHECK) } ?: missed()
            Ask.CHECK -> when (OnboardHear.yes(heard.orEmpty())) {
                true -> { p = p.copy(name = heardName!!.take(Profile.NAME_MAX)); next(Ask.GENDER) }
                false -> { heardName = null; next(Ask.NAME) }
                null -> missed()
            }
            Ask.GENDER -> OnboardHear.gender(heard.orEmpty())?.let { p = p.copy(gender = it); next(Ask.CLASS) } ?: missed()
            Ask.CLASS -> OnboardHear.classNo(heard.orEmpty())?.let { c ->
                p = p.copy(classNo = c)
                if (kid.loaded && c !in ready) anuSays(tr(lang, "Class $c chapters are not here yet, but you can ask me anything.",
                    "कक्षा $c के अध्याय अभी नहीं आए हैं, पर मुझसे कुछ भी पूछ सकते हो।"))
                next(Ask.BOARD)
            } ?: missed()
            Ask.BOARD -> OnboardHear.board(heard.orEmpty())?.let { b -> p = p.copy(board = b.ifEmpty { Profile.BOARD_CBSE }); next(Ask.HARD) } ?: missed()
            Ask.HARD -> OnboardHear.subject(heard.orEmpty())?.let { h -> p = p.copy(hardSubject = h); next(Ask.BUDDY) } ?: missed()
            Ask.BUDDY, Ask.DONE -> {}
        }
    }

    fun tap(s: Ask, label: String, value: String) { vm.earOnceCancel(); vm.speaker.stop(); childSays(label); answer(s, value, tapped = true) }

    /** Opens the microphone for the current step; with no ear on the phone the step stays on its buttons. */
    fun listen() {
        val s = step
        if (!vm.earOnce(if (s == Ask.LANG) "hi" else lang) { heard -> scope.launch { answer(s, heard, tapped = false) } }) micOk = false
    }

    val mic = rememberExplainedPermission(Manifest.permission.RECORD_AUDIO, lang, PermissionText.mic(lang), onDenied = { micOk = false }) { listen() }

    // Each new question (or a "say it again"): अनु says it, then the microphone opens by itself.
    LaunchedEffect(step, said) {
        // a new step adds its question; a "say it again" speaks only that short line
        if (asked != step) { anuSays(question(step)); asked = step }
        val id = -9_000L - talk.size
        // At the first start the voice is still loading: wait for it (up to 8 s) so अनु is heard before the mic
        // opens; else the mic opened at once and took the room's talk for an answer (OPPO, 20 Dec).
        var spoke = false
        for (i in 0 until 27) { if (vm.speaker.speak(id, talk.last().text, if (step == Ask.LANG) "hi" else lang)) { spoke = true; break }; delay(300) }
        if (spoke) withTimeoutOrNull(25_000) { snapshotFlow { vm.speaker.speaking }.first { it != id } }
        if (step == Ask.DONE) { delay(400); onDone(p.copy(onboarded = true)); return@LaunchedEffect }
        if (step == Ask.BUDDY || misses >= 2 || !micOk || typing) return@LaunchedEffect
        if (!hasMic(vm)) { mic(); return@LaunchedEffect }
        delay(150)
        listen()
    }
    LaunchedEffect(talk.size) { if (talk.isNotEmpty()) list.animateScrollToItem(talk.size - 1) }

    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        MaterialTheme.colorScheme.background))).statusBarsPadding().navigationBarsPadding()) {
        // अनु, alive: speaking, listening (with a ring that follows the voice), thinking, cheering at the end
        val mood = when {
            step == Ask.DONE -> AnuMood.CHEER
            vm.hearing -> AnuMood.THINK
            else -> AnuMood.HELLO
        }
        Box(Modifier.fillMaxWidth().padding(top = 12.dp), contentAlignment = Alignment.Center) {
            val ring by animateFloatAsState(if (vm.listening) 1f + vm.level * 0.35f else 0.9f, label = "ring")
            if (vm.listening) Box(Modifier.size(150.dp).scale(ring).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)))
            AnuTalking(vm.speaker.speaking != null, vm.speaker, Modifier.size(150.dp), mood, vm.listening && !vm.hearing, lang)
        }
        Progress(step, Modifier.padding(horizontal = 40.dp, vertical = 6.dp))
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(talk) { i, l -> Bubble(l, Modifier.animateItem(), newest = i == talk.size - 1) }
        }
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (step != Ask.BUDDY && step != Ask.DONE && micOk) {
                    // "छठी कक्षा" was heard right for all ten classes, the ordinal alone for seven (20 Dec 2026)
                    MicState(vm, lang, like = if (step == Ask.CLASS) tr(lang, "Say: \"class …\"", "बोलो: \"… कक्षा\"") else null, onTap = { if (!hasMic(vm)) mic() else if (!vm.listening && !vm.hearing) { misses = 0; said++ } })
                    Spacer(Modifier.height(10.dp))
                }
                val s = step
                when (s) {
                    Ask.LANG -> Choices(listOf("🇮🇳 हिंदी" to "हिंदी", "🔤 English" to "english")) { l, v -> tap(s, l, v) }
                    Ask.NAME -> {
                        if (typing) NameField(lang) { n -> tap(s, n, n) }
                        else Choices(listOf(tr(lang, "✏️ Type it", "✏️ लिखकर बताऊँ") to "", tr(lang, "Skip", "नहीं बताना") to "-")) { l, v ->
                            if (v.isEmpty()) { vm.earOnceCancel(); typing = true } else { vm.earOnceCancel(); childSays(l); next(Ask.GENDER) }
                        }
                    }
                    Ask.CHECK -> Choices(listOf(tr(lang, "👍 Yes", "👍 हाँ") to "हाँ", tr(lang, "🔁 No, again", "🔁 नहीं, फिर से") to "नहीं")) { l, v -> tap(s, l, v) }
                    Ask.GENDER -> Choices(listOf(tr(lang, "👦 Boy", "👦 लड़का") to "लड़का", tr(lang, "👧 Girl", "👧 लड़की") to "लड़की",
                        tr(lang, "Rather not say", "नहीं बताना") to "नहीं बताना")) { l, v -> tap(s, l, v) }
                    Ask.CLASS -> Choices(Profile.CLASSES.map { c -> (if (c in ready) "⭐ $c" else "$c") to "$c" }, small = true) { l, v ->
                        tap(s, tr(lang, "Class $v", "कक्षा $v"), v) }
                    Ask.BOARD -> Choices(listOf("CBSE" to "cbse", tr(lang, "Bihar Board", "बिहार बोर्ड") to "bihar", tr(lang, "Another", "कोई दूसरा") to "other")) { l, v -> tap(s, l, v) }
                    Ask.HARD -> Choices(SubjectStyle.ALL.map { "${it.emoji} ${if (lang == "hi") it.hi else it.en}" to it.en } +
                        (tr(lang, "😎 None", "😎 कोई नहीं") to "none")) { l, v -> tap(s, l, v) }
                    Ask.BUDDY -> {
                        AvatarPicker(p.avatar, lang) { p = p.copy(avatar = it) }
                        Spacer(Modifier.height(12.dp))
                        Button({ vm.speaker.stop(); next(Ask.DONE) }, Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = Corner.Pill) {
                            Text(tr(lang, "Let's start! 🚀", "चलो शुरू करो! 🚀"), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    Ask.DONE -> {}
                }
            }
        }
    }
}

private enum class Ask { LANG, NAME, CHECK, GENDER, CLASS, BOARD, HARD, BUDDY, DONE }

private data class Line(val anu: Boolean, val text: String)

private fun hello(p: Profile) = p.name.takeIf { it.isNotBlank() }?.let { "$it, " }.orEmpty()

private fun hasMic(vm: ChatViewModel) = androidx.core.content.ContextCompat.checkSelfPermission(vm.getApplication(),
    Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED

@Composable
private fun Progress(step: Ask, modifier: Modifier) {
    val f by animateFloatAsState(step.ordinal / (Ask.entries.size - 1f), tween(500), label = "progress")
    Box(modifier.fillMaxWidth().height(6.dp).clip(Corner.Pill).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        Box(Modifier.fillMaxWidth(f).height(6.dp).clip(Corner.Pill).background(MaterialTheme.colorScheme.primary))
    }
}

@Composable
private fun Bubble(l: Line, modifier: Modifier, newest: Boolean) {
    var shown by remember { mutableStateOf(!newest) }
    LaunchedEffect(Unit) { shown = true }
    AnimatedVisibility(shown, modifier, enter = fadeIn(tween(250)) + slideInVertically(tween(250)) { it / 3 }) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (l.anu) Arrangement.Start else Arrangement.End) {
            val c = MaterialTheme.colorScheme
            Surface(color = if (l.anu) c.surface else c.primary, contentColor = if (l.anu) c.onSurface else c.onPrimary,
                shape = RoundedCornerShape(22.dp, 22.dp, if (l.anu) 22.dp else 6.dp, if (l.anu) 6.dp else 22.dp),
                shadowElevation = if (l.anu) 1.dp else 0.dp, modifier = Modifier.widthIn(max = 300.dp)
                    .then(if (l.anu && newest) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier)) {
                Text(l.text, Modifier.padding(horizontal = 16.dp, vertical = 12.dp), style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (l.anu) FontWeight.Medium else FontWeight.Bold)
            }
        }
    }
}

/** What the microphone is doing, as one big pill: tap to talk again. [like]: how to say the answer so that it is heard surely. */
@Composable
private fun MicState(vm: ChatViewModel, lang: String, like: String?, onTap: () -> Unit) {
    val pulse = rememberInfiniteTransition(label = "mic")
    val s by pulse.animateFloat(1f, 1.08f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "s")
    val (emoji, text) = when {
        vm.listening -> "🎤" to (like ?: tr(lang, "I'm listening… speak now", "सुन रही हूँ… अब बोलो"))
        vm.hearing -> "💭" to tr(lang, "Got it, one moment…", "समझ रही हूँ…")
        vm.speaker.speaking != null -> "🔊" to tr(lang, "अनु is speaking", "अनु बोल रही है")
        else -> "🎤" to (like ?: tr(lang, "Tap and speak", "दबाओ और बोलो"))
    }
    FilledTonalButton(onTap, Modifier.fillMaxWidth().heightIn(min = 56.dp).then(if (vm.listening) Modifier.scale(s) else Modifier), shape = Corner.Pill) {
        Text("$emoji  $text", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Choices(options: List<Pair<String, String>>, small: Boolean = false, onPick: (String, String) -> Unit) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((label, value) in options) Button({ onPick(label, value) }, Modifier.heightIn(min = if (small) 48.dp else 56.dp)
            .then(if (small) Modifier.widthIn(min = 64.dp) else Modifier), shape = Corner.Pill,
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer)) {
            Text(label, style = if (small) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge.fit(label), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun NameField(lang: String, onDone: (String) -> Unit) {
    var t by remember { mutableStateOf("") }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(t, { t = it.take(Profile.NAME_MAX) }, Modifier.weight(1f).focusRequester(focus), singleLine = true, shape = Corner.L,
            label = { Text(tr(lang, "Your name", "तुम्हारा नाम")) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (t.isNotBlank()) onDone(t.trim()) }))
        TextButton({ if (t.isNotBlank()) onDone(t.trim()) }, Modifier.padding(start = 6.dp)) { Text("➡️", style = MaterialTheme.typography.titleLarge) }
    }
}
