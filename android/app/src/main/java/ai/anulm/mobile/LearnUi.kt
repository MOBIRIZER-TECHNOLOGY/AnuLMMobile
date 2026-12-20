package ai.anulm.mobile

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider

// ------------------------------------------------------------------ words on screen (Learn, Practice, sheet check)
internal object LS {
    val learn = L("Learn", "सीखो")
    val practice = L("Practice", "अभ्यास")
    val checkAnswers = L("Check my answers", "मेरे उत्तर जाँचो")
    val step = L("Step %d of %d", "कदम %d / %d")   // "कदम", as on the chapter screen
    val listen = L("Read it to me", "पढ़कर सुनाओ")
    val yourAnswer = L("Type your answer…", "अपना उत्तर लिखो…")
    val orSay = L("Tap an answer, or type or say it", "किसी उत्तर पर टैप करो, या लिखो या बोलो")
    val orType = L("Tap an answer, or type it", "किसी उत्तर पर टैप करो, या लिखो")
    val say = L("Say the answer", "उत्तर बोलो")
    val listening = L("Listening… stop when done", "सुन रही हूँ… बोलकर रुक जाओ")
    val heard = L("I heard: ", "मैंने सुना: ")
    val next = L("Next", "आगे")
    val finish = L("See my stars", "मेरे सितारे देखो")
    val again = L("Learn again", "फिर से सीखो")
    val done = L("Done", "हो गया")
    val noSteps = L("No lessons for this chapter yet.", "इस अध्याय के पाठ अभी नहीं हैं।")
    val loading = L("Getting ready…", "तैयारी हो रही है…")
    val submit = L("Check my answers", "मेरे उत्तर जाँचो")
    val answered = L("%d of %d answered", "%2\$d में से %1\$d के उत्तर दिए")
    val total = L("Total: %d / %d", "कुल: %d / %d")
    val rightAns = L("Right answer: ", "सही उत्तर: ")
    val marks = L("%d mark", "%d अंक")
    val marksN = L("%d marks", "%d अंक")
    val mcq = L("Pick one answer", "एक सही उत्तर चुनो")   // C85
    val blank = L("Fill in", "खाली जगह भरो")
    val short = L("Short answer", "छोटा उत्तर")
    val onPaper = L("Check my answers on paper", "कागज़ पर लिखे उत्तर जाँचो")
    val blanksLeft = L("%d questions are not answered yet. Check anyway?", "अभी %d सवाल बाकी हैं। फिर भी जाँचें?")
    val doRest = L("Answer the rest", "बाकी करो")
    val checkAnyway = L("Yes, check", "हाँ, जाँचो")
    val tryAgain = L("Try again", "फिर से करो")
    val skipped = L("Skipped", "छोड़ा")
    val paperHow = L("Write the answers on paper, each with its number (1. 2. 3. …), then take a photo of the page.",
        "उत्तर कागज़ पर लिखो, हर उत्तर के आगे उसका नंबर (1. 2. 3. …), फिर पेज की फ़ोटो लो।")
    val takePhoto = L("Take a photo", "फ़ोटो खींचो")
    val paper = L("Test paper", "टेस्ट पेपर")
    val solved = L("Solved them? Take a photo of your page", "हल कर लिया? अपने पेज की फ़ोटो खींचो")
    val gallery = L("From gallery", "गैलरी से")
    val example = L("Try the example sheet", "उदाहरण वाला पेज आज़माओ")
    val exampleNote = L("Example sheet: a child's answers with one or two mistakes.", "उदाहरण: एक बच्चे के उत्तर, एक-दो गलतियों के साथ।")
    val reading = L("Reading your page…", "अनु तुम्हारा पेज पढ़ रही है…")
    val wrote = L("Wrote: ", "लिखा: ")
    val notFound = L("No answer found for this number", "इस नंबर का उत्तर नहीं मिला")
    val backToSet = L("Back to the questions", "सवालों पर वापस")
    val pickChapter = L("Pick a chapter", "अध्याय चुनो")
    val fromPage = L("From the example page", "उदाहरण वाले पेज से")
    val fromScan = L("From my scanned page", "मेरे स्कैन किए पेज से")
    val streak = L("%d days in a row", "लगातार %d दिन")
    val streak1 = L("1 day: come back tomorrow!", "1 दिन: कल फिर आना!")
    val noStreak = L("Learn something today to start a streak", "आज कुछ सीखो और सिलसिला शुरू करो")
    val stars = L("%d stars", "%d सितारे")
    val stepsDone = L("%d/%d steps", "%d/%d चरण")
    val best = L("best %d%%", "सबसे अच्छा %d%%")
    val learnPractice = L("Learn and practise", "सीखो और अभ्यास करो")
    val learnSub = L("Step by step, with stars", "कदम-दर-कदम, सितारों के साथ")
    val practiceSub = L("Questions with marks", "अंकों वाले सवाल")
    val close = L("Close", "बंद करो")
    val back = L("Back", "पीछे")
    val pick = L("Pick one", "एक चुनो")
}

private fun fmtL(l: L, lang: String, vararg a: Any) = String.format(java.util.Locale.ROOT, l.of(lang), *a)

/** Right / wrong colours, shared by every answer screen (B196); white text on them is 5:1 or more (B74). */
internal val Good = Color(0xFF2E7D32)
internal val Bad = Color(0xFFC62828)

/** What an answer option shows: not picked, picked (not marked yet), marked right, marked wrong. */
enum class OptionState { IDLE, CHOSEN, RIGHT, WRONG }

/** "A, B, C, D" (or "क, ख, ग, घ"); a fifth option gets a number. */
fun optionLetter(k: Int, lang: String): String =
    (if (lang == "hi") listOf("क", "ख", "ग", "घ") else listOf("A", "B", "C", "D")).getOrElse(k) { "${k + 1}" }

/**
 * B195: the one answer-option design for Learn, practice, words and the level check (there were four): a letter in a
 * circle, the answer, and once marked a tick or a cross as well as the colour. A radio button for TalkBack, inside
 * the caller's selectableGroup.
 */
@Composable
fun AnswerOption(text: String, letter: String, state: OptionState, selected: Boolean, enabled: Boolean, lang: String,
                 modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val shape = Corner.L
    val tint = when (state) { OptionState.RIGHT -> Good; OptionState.WRONG -> Bad; OptionState.CHOSEN -> c.primary; OptionState.IDLE -> c.outlineVariant }
    val bg = when (state) { OptionState.RIGHT -> Good.copy(alpha = 0.14f); OptionState.WRONG -> Bad.copy(alpha = 0.10f); OptionState.CHOSEN -> c.primaryContainer; OptionState.IDLE -> c.surfaceContainerLow }
    val filled = state != OptionState.IDLE
    Row(modifier.fillMaxWidth().padding(vertical = 5.dp).heightIn(min = 60.dp).clip(shape).background(bg)
        .border(if (filled) 2.dp else 1.dp, tint, shape)
        .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
        .semantics { when (state) { OptionState.RIGHT -> stateDescription = tr(lang, "right answer", "सही उत्तर"); OptionState.WRONG -> stateDescription = tr(lang, "not right", "सही नहीं"); else -> {} } }
        .padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(34.dp).clip(CircleShape).background(if (filled) tint else c.surfaceContainerHigh), contentAlignment = Alignment.Center) {
            Text(letter, fontWeight = FontWeight.Bold, color = if (filled) Color.White else c.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge.fit(text), fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
        if (state == OptionState.RIGHT) Icon(Icons.Rounded.CheckCircle, null, tint = Good)
        if (state == OptionState.WRONG) Icon(Icons.Rounded.Cancel, null, tint = Bad)
    }
}
private val Star = Color(0xFFFFB627)
/** Green for text on white (about 5:1); [Good] stays for icons, borders and tints. */
private val GoodText = Color(0xFF0E7A50)
/** Part marks as text: amber dark enough on white (about 5:1). */
private val PartText = Color(0xFF9A6400)

// ------------------------------------------------------------------ Learn
/** Learn mode for chapter [chapterNo] of [packId]: one small bit at a time (read aloud on request), its question,
 *  the child's answer by tap, typing or voice, praise and a star or a gentle hint, and the chapter's stars at the end. */
@Composable
fun LearnScreen(vm: ChatViewModel, packId: String, chapterNo: Int, lang: String, onClose: () -> Unit, onPractice: (() -> Unit)? = null,
                onScene: (() -> Unit)? = null) {
    // leaving saves the progress so far and ends the session (so no other screen shows it again)
    val leave = { vm.closeLearn(); onClose() }
    LaunchedEffect(packId, chapterNo, lang) {
        val l = vm.lesson
        if (l == null || l.packId != packId || l.chapterNo != chapterNo || l.lang != lang) vm.startLearn(packId, chapterNo, lang, resume = true)
    }
    val l = vm.lesson?.takeIf { it.packId == packId && it.chapterNo == chapterNo }
    val party = rememberCelebrator()
    LaunchedEffect(l?.i, l?.feedback?.kind) { if (l?.feedback?.kind == Lesson.Kind.RIGHT) party.fire(CelebrateKind.STAR) }
    // a wrong try: the soft "try again" notes, once per new wrong answer
    val sounds = LocalSounds.current
    LaunchedEffect(l?.i, l?.feedback) { if (l?.feedback?.kind == Lesson.Kind.RETRY) sounds?.play(Sound.WRONG) }
    LaunchedEffect(l?.done) { if (l?.done == true) party.fire(CelebrateKind.PARTY, "⭐ ${l.stars} / ${l.steps.size}") }
    androidx.activity.compose.BackHandler { leave() }
    val c = MaterialTheme.colorScheme
    LangText(lang) {
    Box(Modifier.fillMaxSize().background(c.background)) {
        Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
            // the chapter only: "कक्षा 6 विज्ञान · …" took two lines on a 720 px phone. B53: the kid screens' own bar.
            // C84: "फिर सुनाओ" on every page, as on the other kid screens: the guess, or the step's bit and question
            val g = l?.takeIf { it.needsGuess }?.guessStep
            val blank = tr(lang, "blank", "खाली जगह")
            Header(l?.chapter ?: "", lang, leave, stars = l?.stars, starsNow = true,
                say = g?.let { tr(lang, "Guess first! ", "पहले अंदाज़ा लगाओ! ") + it.q.replace("____", blank) }
                    ?: l?.takeIf { !it.done }?.step?.let { it.bit + " " + it.q.replace("____", blank) })
            // our own bar: Material's new one draws a dot at the far end, which read as a bug ("already done?")
            if (l != null) FillBar(l.results.size.toFloat() / l.steps.size.coerceAtLeast(1), Good,
                Modifier.padding(horizontal = 16.dp), track = c.surfaceVariant, height = 10.dp)
            when {
                l == null -> WaitOrNote(vm.voiceNote, lang)
                l.done -> LearnSummary(vm, l, lang, leave, onPractice)
                l.needsGuess -> GuessFirst(l, lang) { vm.learnGuess(it) }
                else -> LearnStep(vm, l, lang, onScene)
            }
        }
        CelebrationHost(party)
    }
    }
}

/** While a lesson or a practice set is being made: a spinner and "getting it ready"; if it could not be made, the
 *  reason, kindly, with no spinner. */
@Composable
private fun WaitOrNote(note: String?, lang: String) {
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(48.dp))
        Anu(if (note == null) AnuMood.THINK else AnuMood.OOPS, Modifier.size(120.dp), lang)
        Spacer(Modifier.height(16.dp))
        val t = note ?: LS.loading.of(lang)
        Text(t, style = MaterialTheme.typography.titleMedium.fit(t), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        if (note == null) CircularProgressIndicator()
        else Text(if (lang == "hi") "पीछे जाकर कोई और अध्याय चुनो, या मुझसे कुछ भी पूछो।" else "Go back and pick another chapter, or ask me anything.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

/** B53: Learn's and practice's bar is the kid screens' [KidTopBar] (big back, title, "read again", home), with the
 *  lesson's stars as a chip. */
@Composable
private fun Header(title: String, lang: String, onClose: () -> Unit, stars: Int? = null, starsNow: Boolean = false, say: String? = null) {
    KidTopBar(title, lang, onBack = onClose, say = say) {
        // C83: [starsNow] says these are this lesson's stars, so "⭐ 0" in a chapter with stars does not look like a loss
        val now = if (starsNow) tr(lang, "This time ", "इस बार ") else ""
        if (stars != null) Row(Modifier.padding(end = 4.dp).clip(Corner.Pill).background(Star.copy(alpha = 0.18f))
            .clearAndSetSemantics { contentDescription = now + tr(lang, if (stars == 1) "1 star" else "$stars stars", if (stars == 1) "1 सितारा" else "$stars सितारे") }
            .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (now.isNotEmpty()) Text(now, style = MaterialTheme.typography.labelMedium.fit(now), maxLines = 1)
            Icon(Icons.Rounded.Star, null, tint = Star, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("$stars", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun LearnStep(vm: ChatViewModel, l: Lesson, lang: String, onScene: (() -> Unit)? = null) {
    val s = l.step ?: return
    val c = MaterialTheme.colorScheme
    val f = l.feedback
    var text by rememberSaveable(l.i) { mutableStateOf("") }
    // a hint empties the box once; turning the phone runs this again, and must not wipe what was typed after it
    var cleared by rememberSaveable(l.i) { mutableStateOf("") }
    LaunchedEffect(f?.kind, f?.given, f?.text) {
        val k = "${f?.kind}|${f?.given}|${f?.text}"   // the text too: the same wrong answer again brings the next hint
        if ((f?.kind == Lesson.Kind.RETRY || f?.kind == Lesson.Kind.PICK) && k != cleared) { text = ""; cleared = k }
    }
    val ctx = LocalContext.current
    val mic = rememberExplainedPermission(Manifest.permission.RECORD_AUDIO, lang, PermissionText.mic(lang),
        onDenied = { vm.note(micNote(lang), "settings") }) { vm.learnListen() }
    // A new step starts at its top; a hint or praise below the options scrolls into view (on a small screen it
    // would sit under the answer bar, unseen).
    val scroll = rememberScrollState()
    LaunchedEffect(l.i) { scroll.scrollTo(0) }
    LaunchedEffect(f?.kind, f?.given) { if (f != null) repeat(2) { kotlinx.coroutines.delay(150L + it * 250L); scroll.animateScrollTo(scroll.maxValue) } }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 16.dp, vertical = 12.dp).animateContentSize()) {
            Text(fmtL(LS.step, lang, l.i + 1, l.steps.size), style = MaterialTheme.typography.labelLarge, color = c.primary)
            Spacer(Modifier.height(8.dp))
            // the bit
            Surface(shape = Corner.XL, color = c.primaryContainer.copy(alpha = 0.55f), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Text(s.bit, style = MaterialTheme.typography.bodyLarge.fit(s.bit))   // reading text: 18 sp on a 32 sp line in Hindi
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { vm.speakStep() }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(LS.listen.of(lang))
                        }
                        // the chapter's moving pictures, one tap away while learning (the lesson waits here)
                        if (onScene != null) TextButton(onClick = { vm.speaker.stop(); onScene() }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                            Icon(Icons.Rounded.Movie, null, Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (lang == "hi") "चलती तस्वीर" else "Moving pictures")
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            // the question guessed before the lesson: now the child finds out
            if (!l.guess.isNullOrEmpty() && s.id == l.guessStep?.id) {
                val t = tr(lang, "🤔 Your guess question! You guessed: ${l.guess}", "🤔 यही था तुम्हारा अंदाज़े वाला सवाल! तुमने कहा था: ${l.guess}")
                Text(t, Modifier.fillMaxWidth().clip(Corner.M).background(Star.copy(alpha = 0.2f)).padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodyMedium.fit(t), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
            }
            // the question
            Text(s.q, style = MaterialTheme.typography.titleLarge.fit(s.q), fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            // B73: one radio group, so TalkBack says "1 of 4"
            if (s.type == "mcq") Column(Modifier.selectableGroup()) { s.options.forEachIndexed { k, o ->
                val chosen = f != null && Learn.option(s.options, f.given).let { it is Learn.Pick.One && it.i == k }
                val showRight = (f?.kind == Lesson.Kind.RIGHT || f?.kind == Lesson.Kind.REVEAL) && o == s.answer
                val out = o in l.struck   // crossed out by the hint ladder: shown wrong, not tapped again
                val st = when { showRight -> OptionState.RIGHT; out || (chosen && f?.kind != Lesson.Kind.RIGHT) -> OptionState.WRONG; else -> OptionState.IDLE }
                AnswerOption(o, optionLetter(k, lang), st, selected = chosen, enabled = l.waiting && !out, lang = lang) { vm.learnAnswer(o) }
            } }
            vm.learnHeard?.let { Spacer(Modifier.height(8.dp)); Text(LS.heard.of(lang) + "\"$it\"", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant) }
            if (f != null) {
                Spacer(Modifier.height(12.dp))
                val (bg, fg) = when (f.kind) {
                    Lesson.Kind.RIGHT -> Good.copy(alpha = 0.14f) to c.onSurface   // green text on the green tint was 2.8:1
                    Lesson.Kind.RETRY, Lesson.Kind.PICK -> Star.copy(alpha = 0.2f) to c.onSurface
                    Lesson.Kind.REVEAL -> c.surfaceVariant to c.onSurface
                }
                Surface(shape = Corner.L, color = bg, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
                        Text(when (f.kind) { Lesson.Kind.RIGHT -> "🌟"; Lesson.Kind.RETRY -> "💡"; Lesson.Kind.PICK -> "👆"; Lesson.Kind.REVEAL -> "📘" },
                            fontSize = Glyph.L)
                        Spacer(Modifier.width(12.dp))
                        Text(f.text, style = MaterialTheme.typography.titleMedium, color = fg, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        // the answer bar: type or say (an mcq can be tapped above)
        Surface(color = c.surfaceContainerLow) {
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                vm.voiceNote?.let { NoteBar(it, onClose = { vm.voiceNote = null }) }
                vm.earDownload?.let { EarDownload(it, lang) }
                if (l.waiting) {
                    if (s.type == "mcq") Text((if (vm.assistant?.engine?.multimodal == true) LS.orSay else LS.orType).of(lang), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp, bottom = 6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // B62: while speech is written down, a spinner and words, not a bare "…"
                        if (vm.hearing) Row(Modifier.weight(1f).padding(start = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(tr(lang, "Writing it down…", "लिख रही हूँ…"), style = MaterialTheme.typography.bodyLarge)
                        }
                        else if (vm.listening) Text(LS.listening.of(lang), style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f).padding(start = 12.dp))
                        else TextField(value = text, onValueChange = { text = it }, placeholder = { Text(LS.yourAnswer.of(lang)) },
                            singleLine = true, modifier = Modifier.weight(1f), shape = Corner.XL,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { if (text.isNotBlank()) vm.learnAnswer(text) }),
                            colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent))
                        Spacer(Modifier.width(8.dp))
                        when {
                            vm.listening -> FilledIconButton(onClick = { vm.stopListening() }, modifier = Modifier.size(52.dp),
                                colors = IconButtonDefaults.filledIconButtonColors(containerColor = c.error)) { Icon(Icons.Rounded.Stop, tr(lang, "Stop listening", "सुनना रोको")) }
                            // B65: no mic without a speech engine (it was shown but silently disabled); Send waits for text instead
                            text.isBlank() && vm.assistant?.engine?.multimodal == true -> FilledIconButton(onClick = mic, enabled = !vm.busy,
                                modifier = Modifier.size(52.dp)) { Icon(Icons.Rounded.Mic, LS.say.of(lang)) }
                            else -> FilledIconButton(onClick = { vm.learnAnswer(text) }, enabled = text.isNotBlank(), modifier = Modifier.size(52.dp)) { Icon(Icons.AutoMirrored.Rounded.Send, tr(lang, "Send", "भेजो")) }
                        }
                    }
                } else Button(onClick = { vm.learnNext() }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = Corner.XXL) {
                    Text(if (l.i + 1 >= l.steps.size) LS.finish.of(lang) else LS.next.of(lang), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, null)
                }
            }
        }
    }
}

/**
 * "पहले अंदाज़ा लगाओ": before a fresh lesson, one of its questions to guess (unmarked), so the lesson has an open
 * question to find out (docs/review/PLAY_AND_REWARDS_PLAN.md #1; guessing first helps recall even when wrong).
 */
@Composable
private fun GuessFirst(l: Lesson, lang: String, onGuess: (String) -> Unit) {
    val s = l.guessStep ?: return
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Anu(AnuMood.THINK, Modifier.size(120.dp), lang)
        val h = tr(lang, "Guess first!", "पहले अंदाज़ा लगाओ!")
        Text(h, style = MaterialTheme.typography.headlineSmall.fit(h), fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        val sub = tr(lang, "You haven't read it yet: just think. No marks. The answer opens in the lesson.",
            "अभी पढ़ा नहीं, फिर भी सोचो। कोई नंबर नहीं कटेगा। जवाब पाठ में खुलेगा।")
        Text(sub, style = MaterialTheme.typography.bodyMedium.fit(sub), color = c.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        Text(s.q, style = MaterialTheme.typography.titleLarge.fit(s.q), fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        // C82: the guess is taken with a word (about a second) before the lesson starts
        var picked by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(picked) { picked?.let { kotlinx.coroutines.delay(1300); onGuess(it) } }
        Column(Modifier.selectableGroup()) { s.options.forEachIndexed { k, o ->
            AnswerOption(o, optionLetter(k, lang), if (o == picked) OptionState.CHOSEN else OptionState.IDLE, selected = o == picked,
                enabled = picked == null, lang = lang) { picked = o }
        } }
        Spacer(Modifier.height(8.dp))
        picked?.let { p ->
            val t = tr(lang, "Your guess: $p · let's see in the lesson! 🤔", "तुम्हारा अंदाज़ा: $p · देखते हैं पाठ में! 🤔")
            Text(t, style = MaterialTheme.typography.titleMedium.fit(t), fontWeight = FontWeight.SemiBold, color = c.primary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
        } ?: TextButton(onClick = { onGuess("") }) { Text(tr(lang, "Skip, start the lesson", "छोड़ो, पाठ शुरू करो")) }
    }
}

/** At the lesson's end: the guess from the start, and whether it was right (never a loss: "now you know"). */
@Composable
private fun GuessReveal(l: Lesson, lang: String) {
    val s = l.guessStep ?: return
    val right = l.guessRight ?: return
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(Corner.L).background(if (right) Good.copy(alpha = 0.14f) else Star.copy(alpha = 0.16f)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Anu(if (right) AnuMood.CHEER else AnuMood.HELLO, Modifier.size(72.dp), lang)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            val h = if (right) tr(lang, "Your guess was right!", "तुम्हारा अंदाज़ा सही था!") else tr(lang, "Now you know!", "अब तुम्हें पता है!")
            Text(h, style = MaterialTheme.typography.titleMedium.fit(h), fontWeight = FontWeight.Bold)
            val t = tr(lang, "You guessed: ${l.guess} · Answer: ${s.answer}", "तुम्हारा अंदाज़ा: ${l.guess} · सही जवाब: ${s.answer}")
            Text(t, style = MaterialTheme.typography.bodyMedium.fit(t), color = c.onSurfaceVariant)
        }
    }
}

@Composable
private fun LearnSummary(vm: ChatViewModel, l: Lesson, lang: String, onClose: () -> Unit, onPractice: (() -> Unit)?) {
    val c = MaterialTheme.colorScheme
    val hi = lang == "hi"
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Anu(AnuMood.CHEER, Modifier.size(120.dp), lang)
        Row { repeat(minOf(l.steps.size, 6)) { k ->
            Icon(Icons.Rounded.Star, null, tint = if (k < l.stars * minOf(l.steps.size, 6) / l.steps.size.coerceAtLeast(1)) Star else c.surfaceVariant,
                modifier = Modifier.size(40.dp)) } }
        Spacer(Modifier.height(12.dp))
        Text(if (hi) "अध्याय पूरा!" else "Chapter done!", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(if (hi) "⭐ ${l.stars} / ${l.steps.size} सितारे" else "⭐ ${l.stars} of ${l.steps.size} stars", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(16.dp))
        if (l.guessRight != null) { GuessReveal(l, lang); Spacer(Modifier.height(12.dp)) }
        val again = l.revisit
        Surface(shape = Corner.L, color = c.surfaceContainerLowest, modifier = Modifier.fillMaxWidth().border(1.dp, c.outlineVariant, Corner.L)) {
            Column(Modifier.padding(16.dp)) {
                if (again.isEmpty()) Text(if (hi) "सब पहली बार में सही। शाबाश! 🎉" else "All right the first time. Well done! 🎉", style = MaterialTheme.typography.titleMedium)
                else {
                    Text(if (hi) "इन्हें फिर से देखो:" else "Look at these again:", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    for (s in again) { Spacer(Modifier.height(8.dp)); Text("• ${s.q}", style = MaterialTheme.typography.bodyLarge)
                        Text("   " + LS.rightAns.of(lang) + s.answer, style = MaterialTheme.typography.bodyMedium, color = GoodText) }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        if (onPractice != null) { Button(onClick = onPractice, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(LS.practice.of(lang)) }; Spacer(Modifier.height(8.dp)) }
        OutlinedButton(onClick = { vm.startLearn(l.packId, l.chapterNo, l.lang) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(LS.again.of(lang)) }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text(LS.done.of(lang)) }
    }
}

// ------------------------------------------------------------------ Practice
/** Practice: about 8-10 questions on chapter [chapterNo] of [packId] (null: from the scanned page, or the demo's
 *  example page), answered in the app, then marked with the right answers; then the paper answer-sheet check. */
@Composable
fun PracticeScreen(vm: ChatViewModel, packId: String, chapterNo: Int?, lang: String, onClose: () -> Unit) {
    LaunchedEffect(packId, chapterNo, lang) {
        val s = vm.practiceSet
        if (s == null || s.packId != packId || s.chapterNo != chapterNo || s.lang != lang) when {
            chapterNo != null -> vm.startPractice(packId, chapterNo, lang)
            vm.pageRaw.isNotEmpty() -> vm.startPracticeFromPage(packId, lang)
            else -> vm.practiceDemoPage(packId, lang)
        }
    }
    PracticeShell(vm, lang) { vm.closePractice(); onClose() }
}

/** "छूटे हुए सवाल": a set of the questions missed before ([refs], once their packs are there: [ready]). */
@Composable
fun MissedScreen(vm: ChatViewModel, refs: List<MissedQuestions.Ref>, ready: Boolean, lang: String, onClose: () -> Unit) {
    LaunchedEffect(lang, ready) { if (ready && vm.practiceSet?.let { it.missed.isNotEmpty() && it.lang == lang } != true) vm.startMissed(refs, lang) }
    PracticeShell(vm, lang) { vm.closePractice(); onClose() }
}

@Composable
private fun PracticeShell(vm: ChatViewModel, lang: String, onClose: () -> Unit) {
    val s = vm.practiceSet
    val party = rememberCelebrator()
    LaunchedEffect(s?.marked != null) { s?.marked?.let { m -> val (a, b) = Practice.total(m); if (b > 0 && a * 100 / b >= 60) party.fire(CelebrateKind.CONFETTI) } }
    androidx.activity.compose.BackHandler { if (s?.sheetMode == true) vm.closeSheet() else onClose() }
    val c = MaterialTheme.colorScheme
    LangText(lang) {
    Box(Modifier.fillMaxSize().background(c.background)) {
        Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
            // the chapter alone, as in Learn: "Class 6 Science · Exploring Magnets" ran past one line
            // C37: the paper check says "टेस्ट पेपर" with the subject or chapter, not only "कक्षा 6 विज्ञान"
            val title = s?.title?.substringAfter(" · ")
            Header(if (s?.sheetMode == true) LS.paper.of(lang) + " · " + title.orEmpty().replace(Regex("^(Class|कक्षा) \\d+ "), "")
                   else title ?: LS.practice.of(lang), lang, onClose = { if (s?.sheetMode == true) vm.closeSheet() else onClose() },
                say = s?.takeIf { !it.sheetMode }?.let { p -> p.marked?.let { totalSpoken(it, lang) }
                    ?: p.qs.joinToString("  ") { "${it.no}. " + it.q.replace("____", tr(lang, "blank", "खाली जगह")) } })
            when {
                s == null -> WaitOrNote(vm.voiceNote, lang)
                s.sheetMode -> SheetCheckBody(vm, s, lang)
                else -> PracticeBody(vm, s, lang)
            }
        }
        CelebrationHost(party)
    }
    }
}

/** The answer-sheet check on its own: the set on screen, or the demo's answer-sheet set of [packId]. */
@Composable
fun SheetCheckScreen(vm: ChatViewModel, packId: String, lang: String, onClose: () -> Unit) {
    LaunchedEffect(packId, lang) { if (vm.practiceSet?.sheetMode != true) vm.openSheet(packId, lang) }
    PracticeShell(vm, lang) { vm.closePractice(); onClose() }
}

@Composable
private fun PracticeBody(vm: ChatViewModel, s: ChatViewModel.PracticeState, lang: String) {
    val c = MaterialTheme.colorScheme
    val marked = s.marked
    // Once marked, the score card (first in the list) comes into view: the child may have scrolled to the end.
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(marked != null) { if (marked != null) list.animateScrollToItem(0) }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f), state = list, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (marked != null) item { TotalCard(marked, lang) }
            items(s.qs, key = { it.no }) { q ->
                val m = marked?.getOrNull(q.no - 1)
                QuestionCard(q, lang, m, s.answers[q.no].orEmpty(), enabled = marked == null, from = s.missed[q.no]?.let { r -> vm.chapters(r.packId).firstOrNull { it.no == r.chapterNo }?.title(lang) }) { vm.practiceAnswer(q.no, it) }
            }
        }
        Surface(color = c.surfaceContainerLow) {
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                val blanks = s.qs.size - s.answers.count { it.value.isNotBlank() }
                var askBlanks by remember { mutableStateOf(false) }
                // C3: checking with questions still blank would mark them all "not tried": ask first
                if (askBlanks) androidx.compose.material3.AlertDialog(onDismissRequest = { askBlanks = false },
                    text = { Text(fmtL(LS.blanksLeft, lang, blanks)) },
                    confirmButton = { TextButton(onClick = { askBlanks = false; vm.submitPractice() }) { Text(LS.checkAnyway.of(lang)) } },
                    dismissButton = { TextButton(onClick = { askBlanks = false }) { Text(LS.doRest.of(lang), fontWeight = FontWeight.Bold) } })
                if (marked != null) {
                    if (!s.enough && s.chapterNo != null) Text(tr(lang, "Answer at least half of them, then today's practice is done.", "कम से कम आधे सवाल करो, तब आज का अभ्यास पूरा होगा।"),
                        Modifier.padding(start = 8.dp, bottom = 8.dp), style = MaterialTheme.typography.bodyMedium)
                    else if (marked.any { !it.ok && it.given.isNotBlank() } && (s.missed.isNotEmpty() || s.chapterNo != null)) Text(
                        tr(lang, "What was missed waits on the home page: \"Questions I missed\".", "जो छूटा, वह होम पर \"छूटे हुए सवाल\" में मिलेगा।"),
                        Modifier.padding(start = 8.dp, bottom = 8.dp), style = MaterialTheme.typography.bodyMedium)
                    // C4: after the marks, a way on: the blanks, or the whole set again
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (marked.any { it.given.isBlank() }) Button(onClick = { vm.practiceContinue() }, Modifier.weight(1f).heightIn(min = 54.dp),
                            shape = Corner.Pill) { Text(LS.doRest.of(lang), style = MaterialTheme.typography.titleMedium) }
                        FilledTonalButton(onClick = { vm.practiceRetry() }, Modifier.weight(1f).heightIn(min = 54.dp), shape = Corner.Pill) {
                            Icon(Icons.Rounded.Refresh, null); Spacer(Modifier.width(8.dp)); Text(LS.tryAgain.of(lang), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                if (marked == null) {
                    Text(fmtL(LS.answered, lang, s.answers.count { it.value.isNotBlank() }, s.qs.size), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant,   // B69
                        modifier = Modifier.padding(start = 8.dp, bottom = 6.dp))
                    // nothing answered yet: nothing to mark (a page of "wrong" would only discourage)
                    Button(onClick = { if (blanks > 0) askBlanks = true else vm.submitPractice() }, enabled = s.answers.any { it.value.isNotBlank() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp), shape = Corner.Pill,
                        // A34: the waiting button stays readable on the dark theme too (Material's default fades it to near nothing)
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(disabledContainerColor = c.surfaceContainerHighest, disabledContentColor = c.onSurfaceVariant)) {
                        Icon(Icons.Rounded.FactCheck, null); Spacer(Modifier.width(8.dp)); Text(LS.submit.of(lang), style = MaterialTheme.typography.titleMedium)
                    }
                }
                if (s.missed.isEmpty()) OutlinedButton(onClick = { vm.openSheet(s.packId, s.lang) }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 50.dp), shape = Corner.Pill) {
                    Icon(Icons.Rounded.DocumentScanner, null); Spacer(Modifier.width(8.dp)); Text(LS.onPaper.of(lang))
                }
            }
        }
    }
}

/** The marks in words: "1 right, 2 to fix, 7 not tried yet" (questions left empty are "not tried yet", not "wrong"). */
private fun totalDetail(m: List<Practice.Marked>, lang: String): String {
    val ok = m.count { it.ok }; val skip = m.count { !it.ok && it.given.isBlank() }; val fix = m.size - ok - skip
    return if (lang == "hi") listOfNotNull("$ok सही", if (fix > 0) "$fix सुधारने हैं" else null, if (skip > 0) "$skip अभी बाकी" else null).joinToString(", ")
           else listOfNotNull("$ok right", if (fix > 0) "$fix to fix" else null, if (skip > 0) "$skip not tried yet" else null).joinToString(", ")
}

/** C86: the score card read out by "फिर सुनाओ" once the set is marked. */
private fun totalSpoken(m: List<Practice.Marked>, lang: String): String {
    val (sc, of) = Practice.total(m)
    return tr(lang, "$sc out of $of. ", "$of में से $sc। ") + totalDetail(m, lang)
}

@Composable
private fun TotalCard(m: List<Practice.Marked>, lang: String) {
    val (sc, of) = Practice.total(m)
    val st = Practice.stars(sc, of)
    Surface(shape = Corner.XL, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 8.dp, top = 12.dp, end = 18.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            // C12: no puzzled face for a low score; अनु says hello and a kind line
            Anu(if (st == 3) AnuMood.CHEER else AnuMood.HELLO, Modifier.size(72.dp), lang)
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f)) {
                // C11: the score on one line, the stars on their own row under it
                Text(fmtL(LS.total, lang, sc, of), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                Row(Modifier.padding(vertical = 2.dp).clearAndSetSemantics { contentDescription = tr(lang, "$st of 3 stars", "3 में से $st सितारे") }) {
                    repeat(3) { k -> Icon(Icons.Rounded.Star, null, tint = if (k < st) Star else MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(28.dp)) } }
                Text(totalDetail(m, lang), style = MaterialTheme.typography.bodyLarge)
                if (st == 0) Text(tr(lang, "Never mind, let's try again!", "कोई बात नहीं, चलो फिर से करें!"), style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun QuestionCard(q: Practice.Q, lang: String, m: Practice.Marked?, value: String, enabled: Boolean, from: String? = null, onAnswer: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    // part marks in a dark amber: the bright star amber on white was 1.8:1. A question left empty is "not tried
    // yet", as the score card says, so it stays plain: no red, no cross.
    val skipped = m != null && !m.ok && m.given.isBlank()
    val border = when { m == null || skipped -> c.outlineVariant; m.ok -> Good; m.score > 0 -> PartText; else -> Bad }
    Surface(shape = Corner.L, color = c.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth().border(if (m == null || skipped) 1.dp else 2.dp, border, Corner.L)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(30.dp).clip(CircleShape).background(c.primary), contentAlignment = Alignment.Center) {
                    Text("${q.no}", color = c.onPrimary, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.width(10.dp))
                Text(when (q.kind) { "mcq" -> LS.mcq; "blank" -> LS.blank; else -> LS.short }.of(lang), style = MaterialTheme.typography.labelLarge,
                    color = c.primary, modifier = Modifier.weight(1f))
                Text(if (m != null && !skipped) "${m.score}/${q.marks}" else if (skipped) tr(lang, "not tried yet", "अभी बाकी")
                     else fmtL(if (q.marks == 1) LS.marks else LS.marksN, lang, q.marks),
                    style = MaterialTheme.typography.labelLarge, color = if (m == null || skipped) c.onSurfaceVariant else if (m.ok) GoodText else border, fontWeight = FontWeight.Bold)
                if (m != null && !skipped) { Spacer(Modifier.width(6.dp)); Icon(if (m.ok) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                    if (m.ok) tr(lang, "right", "सही") else tr(lang, "needs fixing", "सुधारना है"), tint = border) }
            }
            Spacer(Modifier.height(8.dp))
            if (from != null) Text(from, Modifier.padding(bottom = 4.dp), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            Text(q.q, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            // Each option a big card with a letter (A B C / क ख ग): easy to hit, easy to see which is chosen; once
            // marked, the right one turns green and a wrong choice red.
            if (q.kind == "mcq") Column(Modifier.selectableGroup()) { q.options.forEachIndexed { k, o ->
                val sel = value == o
                val right = m != null && o == q.answer
                val wrong = m != null && sel && !right
                val st = when { right -> OptionState.RIGHT; wrong -> OptionState.WRONG; sel -> OptionState.CHOSEN; else -> OptionState.IDLE }
                AnswerOption(o, optionLetter(k, lang), st, selected = sel, enabled = enabled, lang = lang) { onAnswer(o) }
            } } else OutlinedTextField(value = value, onValueChange = onAnswer, enabled = enabled, modifier = Modifier.fillMaxWidth().semantics { contentDescription = LS.yourAnswer.of(lang) },
                placeholder = { Text(if (enabled) LS.yourAnswer.of(lang) else LS.skipped.of(lang)) }, singleLine = q.kind != "short", shape = Corner.M)
            if (m != null && !m.ok) {
                Spacer(Modifier.height(6.dp))
                Text(m.note.ifEmpty { LS.rightAns.of(lang) + q.answer }, style = MaterialTheme.typography.bodyMedium, color = c.onSurface)
            }
        }
    }
}

// ------------------------------------------------------------------ answer sheet on paper
@Composable
private fun SheetCheckBody(vm: ChatViewModel, s: ChatViewModel.PracticeState, lang: String) {
    val c = MaterialTheme.colorScheme
    val takePhoto = rememberPhotoTaker(lang, onNote = { vm.voiceNote = it }) { u, del -> vm.checkSheet(u, deleteAfter = del) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u: Uri? -> if (u != null) vm.checkSheet(u) }
    val hasExample = vm.pack(s.packId)?.demo?.optJSONObject("answer_sheet")?.has(s.lang) == true
    val sheet = s.sheet
    // C37: the questions to solve come first; the photo buttons wait in a bar at the bottom ("हल कर लिया? फ़ोटो खींचो")
    Column(Modifier.fillMaxSize()) {
    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (sheet == null) {
            item {
                Text((if (lang == "hi") "ये सवाल हल करो" else "Solve these") + " (${s.qs.size})",
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            items(s.qs, key = { it.no }) { q ->
                Surface(shape = Corner.L, color = c.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(14.dp)) {
                        Box(Modifier.size(30.dp).clip(CircleShape).background(c.primary), contentAlignment = Alignment.Center) {
                            Text("${q.no}", color = c.onPrimary, fontWeight = FontWeight.Bold) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(q.q, style = MaterialTheme.typography.bodyLarge)
                            if (q.kind == "mcq") Text(q.options.joinToString("   ·   "), style = MaterialTheme.typography.bodyMedium,
                                color = c.primary, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }
            item {
                // Three short steps with pictures, not one long sentence (children read the steps, not a paragraph).
                Surface(shape = Corner.L, color = c.surfaceContainerLow, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        for ((k, step) in listOf(
                            Icons.Rounded.Edit to (if (lang == "hi") "कागज़ पर उत्तर लिखो, हर उत्तर के आगे उसका नंबर (1. 2. 3. …)" else "Write your answers on paper, each with its number (1. 2. 3. …)"),
                            Icons.Rounded.PhotoCamera to (if (lang == "hi") "पूरे पेज की साफ़ फ़ोटो लो" else "Take a clear photo of the whole page"),
                            Icons.Rounded.FactCheck to (if (lang == "hi") "मैं हर उत्तर जाँचकर नंबर दूँगी" else "I check each answer and give marks"),
                        ).withIndex()) Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(36.dp).clip(CircleShape).background(c.primaryContainer), contentAlignment = Alignment.Center) {
                                Icon(step.first, null, tint = c.onPrimaryContainer, modifier = Modifier.size(20.dp)) }
                            Spacer(Modifier.width(12.dp))
                            Text("${k + 1}. ${step.second}", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
            item {
                if (s.sheetExample) Text(LS.exampleNote.of(lang), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                s.sheetImage?.let { b -> val img = remember(b) { b.asImageBitmap() }
                    Image(img, tr(lang, "Your answer sheet", "तुम्हारी उत्तर-पुस्तिका"), contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp).clip(Corner.M)) }
                Spacer(Modifier.height(8.dp))
                TotalCard(sheet, lang)
            }
            items(sheet, key = { "s" + it.q.no }) { m -> SheetRow(m, lang) }
            item { TextButton(onClick = { vm.closeSheet() }) { Text(LS.backToSet.of(lang)) } }
        }
    }
    Surface(color = c.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            if (sheet == null) Text(LS.solved.of(lang), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
            else Text(LS.paperHow.of(lang), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // B76: two lines allowed, so "फ़ोटो खींचो" / "From gallery" are never cut on a narrow phone or a large font
                Button(onClick = takePhoto, enabled = !vm.busy, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                    Icon(Icons.Rounded.PhotoCamera, null); Spacer(Modifier.width(6.dp))
                    Text(LS.takePhoto.of(lang), maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center) }
                OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, enabled = !vm.busy,
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { Icon(Icons.Rounded.PhotoLibrary, null); Spacer(Modifier.width(6.dp))
                    Text(LS.gallery.of(lang), maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center) }
            }
            if (hasExample) FilledTonalButton(onClick = { vm.demoSheet(s.packId, s.lang) }, enabled = !vm.busy,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 50.dp)) { Icon(Icons.Rounded.Description, null); Spacer(Modifier.width(6.dp)); Text(LS.example.of(lang)) }
            vm.voiceNote?.let { NoteBar(it, onClose = { vm.voiceNote = null }) }   // B77: the calm caution note, not red
            if (vm.busy) Surface(shape = Corner.M, color = c.secondaryContainer, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 3.dp); Spacer(Modifier.width(12.dp))
                    Text(LS.reading.of(lang), style = MaterialTheme.typography.bodyLarge, color = c.onSecondaryContainer) } }
        }
    }
    }
}

@Composable
private fun SheetRow(m: Practice.Marked, lang: String) {
    val c = MaterialTheme.colorScheme
    val col = if (m.ok) GoodText else if (m.score > 0) PartText else Bad
    Surface(shape = Corner.L, color = c.surfaceContainerLowest, modifier = Modifier.fillMaxWidth().border(2.dp, col, Corner.L)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (m.ok) "✓" else if (m.score > 0) "½" else "✗", color = col, fontSize = Glyph.M, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(10.dp))
                Text("${m.q.no}. ${m.q.q}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text("${m.score}/${m.q.marks}", color = col, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
            Text(if (m.given.isBlank()) LS.notFound.of(lang) else LS.wrote.of(lang) + m.given.replace("\n", " / "),
                style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            if (!m.ok && m.note.isNotEmpty()) Text(m.note, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

/** A photo from the camera app (no camera permission needed: the camera app takes it); on Android 10+ into a
 *  MediaStore item that is deleted after reading (as the chat's input bar does). */
@Composable
fun rememberPhotoTaker(lang: String, onNote: (String) -> Unit = {}, onPhoto: (Uri, Boolean) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    var shot by rememberSaveable { mutableStateOf<Uri?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        shot?.let { u ->
            if (ok) onPhoto(u, u.authority == MediaStore.AUTHORITY)
            else if (u.authority == MediaStore.AUTHORITY) runCatching { ctx.contentResolver.delete(u, null, null) }
        }
        shot = null
    }
    return {
        val u = if (Build.VERSION.SDK_INT >= 29) runCatching {
            ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "anulm_${System.currentTimeMillis()}.jpg")
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/AnuLM")
            })
        }.getOrNull() else null
        val target = u ?: FileProvider.getUriForFile(ctx, "${ctx.packageName}.files",
            java.io.File(java.io.File(ctx.cacheDir, "camera").apply { mkdirs() }, "photo.jpg"))
        shot = target
        try { camera.launch(target) } catch (_: ActivityNotFoundException) { onNote(if (lang == "hi") "कैमरा ऐप नहीं मिला" else "No camera app found") }
    }
}

// ------------------------------------------------------------------ pickers and progress
/** One line of a chapter's progress: "⭐ 5 · 4/4 steps · best 80%". */
@Composable
fun ChapterProgressLine(vm: ChatViewModel, packId: String, chapterNo: Int, lang: String) {
    vm.progress.version.collectAsState().value
    val p = vm.progress.chapter(packId, chapterNo)
    if (p.stepsDone == 0 && p.bestPracticePct < 0) return
    val parts = listOfNotNull("⭐ ${p.stars}", if (p.stepsTotal > 0) fmtL(LS.stepsDone, lang, p.stepsDone, p.stepsTotal) else null,
        if (p.bestPracticePct >= 0) fmtL(LS.best, lang, p.bestPracticePct) else null)
    Text(parts.joinToString(" · "), style = Caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Streak and stars, one calm line for the study home and the pickers. */
@Composable
fun StreakLine(vm: ChatViewModel, lang: String) {
    vm.progress.version.collectAsState().value
    val d = vm.progress.streakDays(); val st = vm.progress.totalStars()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(if (d > 0) "🔥" else "🌱", fontSize = Glyph.M)
        Spacer(Modifier.width(8.dp))
        Text(when { d > 1 -> fmtL(LS.streak, lang, d); d == 1 -> LS.streak1.of(lang); else -> LS.noStreak.of(lang) },
            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        if (st > 0) { Icon(Icons.Rounded.Star, null, tint = Star, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(4.dp))
            Text(if (st == 1) tr(lang, "1 star", "1 सितारा") else fmtL(LS.stars, lang, st), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) }
    }
}

/** Pick a subject and chapter for Learn ([practice] false) or Practice; [packIds] limits the subjects (a demo's own). */
@Composable
fun ChapterPicker(vm: ChatViewModel, lang: String, practice: Boolean, packIds: List<String>?, onPick: (String, Int?) -> Unit, onClose: () -> Unit) {
    val packs = vm.allPacks.filter { packIds == null || it.id in packIds }
    var open by remember { mutableStateOf(packs.singleOrNull()?.id) }
    val c = MaterialTheme.colorScheme
    AlertDialog(onDismissRequest = onClose,
        title = { Text((if (practice) LS.practice else LS.learn).of(lang) + " · " + LS.pickChapter.of(lang)) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            StreakLine(vm, lang)
            Spacer(Modifier.height(10.dp))
            for (p in packs) {
                // B82: a 48 dp row TalkBack reads as a button that opens or closes the subject's chapters
                val expanded = open == p.id
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(Corner.S).clickable(role = androidx.compose.ui.semantics.Role.Button) { open = if (open == p.id) null else p.id }
                    .semantics { stateDescription = if (expanded) tr(lang, "open", "खुला") else tr(lang, "closed", "बंद") }
                    .padding(vertical = 10.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(p.titleIn(lang), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    vm.progress.version.collectAsState().value
                    val sp = vm.progress.subject(p.id)
                    if (sp.stars > 0) Text("⭐ ${sp.stars}", style = Caption)
                    Icon(if (open == p.id) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
                }
                if (open == p.id) {
                    if (practice && p.demo != null) PickRow("📄 " + LS.fromPage.of(lang), null) { onPick(p.id, null) }
                    if (practice && vm.pageRaw.isNotEmpty() && p.demo == null) PickRow("📷 " + LS.fromScan.of(lang), null) { onPick(p.id, null) }
                    for (ch in vm.chapters(p.id)) PickRow("${ch.no}. ${ch.title(lang)}", { ChapterProgressLine(vm, p.id, ch.no, lang) }) { onPick(p.id, ch.no) }
                }
                HorizontalDivider(color = c.outlineVariant.copy(alpha = 0.5f))
            }
        } },
        confirmButton = { TextButton(onClick = onClose) { Text(LS.close.of(lang)) } })
}

@Composable
private fun PickRow(text: String, sub: (@Composable () -> Unit)?, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(Corner.S).clickable(onClick = onClick).padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(text, style = MaterialTheme.typography.bodyLarge); sub?.invoke() }
        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
    }
}
