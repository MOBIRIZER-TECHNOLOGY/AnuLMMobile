package ai.anulm.mobile

import android.Manifest
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * The first screen (Pawan, 22 Dec 2026; the design doc "AnuLM: पहली screen, flow और dashboard"): अनु in the middle
 * with a ring that shows what she is really doing, a thin strip of today's progress on top (a tap opens the
 * dashboard), and only three ways in below: camera, microphone, typing. No list of the syllabus: the old home is
 * one tap away in the dashboard ("सब कुछ", [Route.Explore]).
 *
 * What अनु starts with: a child coming back gets one easy question from the last chapter with answer buttons; a new
 * child is asked to show a page of their book; with no book, the app's own lessons.
 */
@Composable
fun AnuHome(vm: ChatViewModel, kid: KidViewModel, act: KidActions) {
    val lang = vm.lang
    val subjects = kid.classSubjects
    val ver by vm.progress.version.collectAsState()
    val last = remember(ver, kid.nav, subjects) { kid.store.last()?.takeIf { l -> subjects.any { it.packId == l.packId } } }
    val ownBooks = remember(kid.nav) { kid.shelf.books.count { it.kind != Book.SAMPLE } }
    var noBook by rememberSaveable { mutableStateOf(kid.store.kv.getBool(NO_BOOK, false)) }
    var dash by rememberSaveable { mutableStateOf(false) }
    var heard by rememberSaveable { mutableStateOf<String?>(null) }
    var misses by rememberSaveable { mutableIntStateOf(0) }
    var turn by rememberSaveable { mutableIntStateOf(0) }
    val day = java.time.LocalDate.now().toEpochDay()
    val quiz = remember(last, vm.allPacks, lang, turn) {
        last?.let { l -> HomeQuiz.pick(vm.pack(l.packId), l.chapterNo, vm.studyLang(l.packId, l.chapterNo), day + turn) }
    }
    val chapterTitle = last?.let { l -> kid.subject(l.packId)?.chapter(l.chapterNo)?.title(lang) }
    // a doubt from the chat comes back first: one sum like it, the next day and some days after (DoubtReturn)
    var doubtTurn by rememberSaveable { mutableIntStateOf(0) }
    val doubt = remember(doubtTurn) { DoubtReturn.due(kid.store.kv, day) }
    // the question in the middle, said aloud once (many children cannot read yet)
    SayOnce(vm, kid, lang, when {
        doubt != null -> tr(lang, "Yesterday's doubt. Try this one.", "कल का doubt। यह वाला करके देखो।")
        quiz != null && heard == null -> quiz.q
        else -> null
    })

    val mic = rememberExplainedPermission(Manifest.permission.RECORD_AUDIO, lang, PermissionText.mic(lang),
        onDenied = { vm.note(micNote(lang), "settings") }) {
        heard = null
        if (!vm.listenTo(lang, onMiss = { misses++ }) { t -> misses = 0; heard = t })
            vm.note(tr(lang, "Anu is getting ready. Type your question for now.", "अनु अभी तैयार हो रही है। तब तक लिखकर पूछो।"), "")
    }
    // What was heard is shown; a sentence with no number is asked at once, a number is asked only once the child says it is right.
    val send: (String, Boolean) -> Unit = { t, sure -> heard = null; kid.talked(); act.askSpoken(t, sure) }
    LaunchedEffect(heard) { heard?.let { h -> if (!HomeVoice.hasNumber(h) || HomeVoice.writeIt(h)) { delay(1200); send(h, false) } } }
    // a new child: name, class and board after the first talk, not before (the design doc, as Read Along does)
    val talked = kid.talkedOnce || vm.messages.any { !it.user && it.answer != null }
    LaunchedEffect(talked, kid.profile.onboarded) {
        if (talked && !kid.profile.onboarded && !kid.devChat) { delay(2500); kid.go(Route.Onboarding) }
    }

    // a button or the question held down: अनु reads it out (many children cannot read yet); a tap still does what it says
    val hold: (String) -> Unit = { t -> if (!kid.devChat) vm.speaker.speak(SAY_ID, t, lang) }
    androidx.compose.runtime.CompositionLocalProvider(LocalHold provides hold) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            TodayStrip(kid, vm, lang, chapterTitle) { dash = true }
            // the better book search, offered here too: a child starts on this screen, not in the chat
            if (vm.searchOffer && vm.upgrade == null && !vm.live) SearchOfferCard(lang, vm)
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(18.dp))
                // smaller beside a question, so its answer buttons fit above the mic on a small phone
                AnuWithRing(vm, Modifier.size(if ((quiz != null || doubt != null) && heard == null) 140.dp else 190.dp))
                Spacer(Modifier.height(18.dp))
                val h = heard
                when {
                    vm.listening -> Line(tr(lang, "I'm listening…", "सुन रही हूँ…"))
                    vm.hearing -> Line(tr(lang, "Getting what you said…", "समझ रही हूँ…"))
                    h != null -> HeardCard(h, lang,
                        onYes = { send(h, true) }, onNo = { heard = null; misses++ })
                    misses >= 2 -> {
                        Said(tr(lang, "It's noisy here and I couldn't hear well. Tell me by touch.", "यहाँ शोर है, मैं ठीक से सुन नहीं पाई। छूकर बता दो।"), vm, kid, lang)
                        Choices(listOf(tr(lang, "Type it", "लिखकर बताओ") to { misses = 0; act.askAnything() },
                            tr(lang, "Show a photo", "फ़ोटो दिखाओ") to { misses = 0; act.camera() }))
                    }
                    misses == 1 -> Said(tr(lang, "I didn't hear that well. Say it once more?", "मैंने ठीक से नहीं सुना। एक बार फिर बोलो?"), vm, kid, lang)
                    doubt != null -> DoubtBackCard(doubt, day, lang, onDone = { right -> DoubtReturn.answered(kid.store.kv, doubt, right, day); kid.talked() },
                        onNext = { doubtTurn++ })
                    quiz != null && last != null -> QuizCard(quiz, chapterTitle, lang, onRight = { kid.talked() },
                        onNext = { turn++ }, onLesson = { act.learn(last.packId, last.chapterNo) }, onElse = { dash = true })
                    // the packs load a second after the start: wait for them rather than greet a returning child as new
                    last != null && vm.allPacks.isEmpty() -> Spacer(Modifier.height(1.dp))
                    ownBooks > 0 && !noBook -> {
                        Said(tr(lang, "Read from My books, or show me a new page.", "मेरी किताबें में से पढ़ें, या एक नया पन्ना दिखाओ।"), vm, kid, lang)
                        Choices(listOf(tr(lang, "My books", "मेरी किताबें") to { kid.go(Route.Books) },
                            tr(lang, "Show a page", "पन्ना दिखाओ") to { act.camera() },
                            tr(lang, "No book with me", "किताब नहीं है") to { noBook = true; kid.store.kv.putBool(NO_BOOK, true) }))
                    }
                    noBook -> {
                        Said(tr(lang, "No problem. Maths, science or a story?", "कोई बात नहीं। गणित, विज्ञान या कहानी?"), vm, kid, lang)
                        Choices(listOf("maths" to tr(lang, "Maths", "गणित"), "science" to tr(lang, "Science", "विज्ञान"), "story" to tr(lang, "A story", "कहानी"))
                            .map { (k, label) -> label to { kid.talked(); openOwnLesson(k, kid) } } +
                            (tr(lang, "I have my book now", "अब किताब है") to { noBook = false; kid.store.kv.putBool(NO_BOOK, false) }))
                    }
                    else -> {
                        Said(tr(lang, "Show me a page of your book, and we'll read from there.", "अपनी किताब का एक पन्ना दिखाओ, वहीं से पढ़ते हैं।"), vm, kid, lang)
                        Choices(listOf(tr(lang, "Show a page", "पन्ना दिखाओ") to { act.camera() },
                            tr(lang, "No book with me", "किताब नहीं है") to { noBook = true; kid.store.kv.putBool(NO_BOOK, true) },
                            tr(lang, "Just ask", "सीधे पूछो") to { act.askAnything() }))
                    }
                }
                vm.voiceNote?.let { Spacer(Modifier.height(10.dp)); Text(it, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.clickable { vm.voiceNote = null }) }
                Spacer(Modifier.height(16.dp))
            }
            InputRow(lang, listening = vm.listening, onCamera = { act.camera() }, onMic = { if (vm.listening) vm.stopListening() else mic() },
                onType = { act.askAnything() }, onLive = { act.chatTool("live") })
        }
        if (dash) Dashboard(vm, kid, act, lang, last, chapterTitle) { dash = false }
    }
    }
}

/** What a held button or line says (AnuHome provides अनु's voice). */
private val LocalHold = androidx.compose.runtime.staticCompositionLocalOf<(String) -> Unit> { {} }

/** Held down for a moment: [onHold]; the tap that follows is eaten, so holding never also presses the button. A tap passes. */
private fun Modifier.readOnHold(text: String, onHold: () -> Unit) = pointerInput(text) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation(PointerEventPass.Initial) }
        if (up == null) {
            onHold()
            do { val e = awaitPointerEvent(PointerEventPass.Initial); e.changes.forEach { it.consume() } } while (e.changes.any { it.pressed })
        }
    }
}

/** Opens the app's own lesson for a child without their book: the class's maths or science, or the stories. */
private fun openOwnLesson(kind: String, kid: KidViewModel) {
    if (kind == "story") { kid.go(Route.Games("tales")); return }
    val s = kid.classSubjects.firstOrNull { it.subject == kind }
    kid.go(if (s != null) Route.Subject(s.packId) else Route.Explore)
}

private const val NO_BOOK = "home_no_book"

/** The one easy question a child coming back gets: an mcq of the learn steps of the last chapter, one a day. */
object HomeQuiz {
    fun pick(pack: StudyPack?, chapterNo: Int, lang: String, seed: Long): Learn.Step? {
        if (pack == null) return null
        fun mcq(steps: List<Learn.Step>) = steps.filter { it.chapterNo == chapterNo && it.type == "mcq" && it.options.size >= 2 && it.answer in it.options }
        // the pack's own steps, else the ones the chapter screen makes from its text (Learn.steps)
        val mine = mcq(Learn.steps(pack, chapterNo, lang)).ifEmpty { mcq(pack.learn) }
        return if (mine.isEmpty()) null else mine[Math.floorMod(seed, mine.size.toLong()).toInt()]
    }
}

/** Heard words: a number in them is shown big and asked about before the question is sent (the ear's weakest part). */
object HomeVoice {
    private val DIGIT = Regex("""\d""")
    private val WORD = Regex("""[\p{L}\p{M}]+""")
    private val ONE = setOf("एक", "ek", "one", "a")
    /** The heard words with their numbers in digits where the app's sums read them so. */
    fun shown(heard: String): String = NumWords.sumCommand(HeardSum.digits(heard))
    /** A number in digits, or a number word (a lone "एक" is "a", not a number). */
    fun hasNumber(heard: String): Boolean = DIGIT.containsMatchIn(shown(heard)) ||
        WORD.findAll(heard).any { val w = it.value.lowercase(); w !in ONE && NumWords.isWord(w) }

    /** A sum heard in live voice ("साठ में से बीस घटाओ", "12 आम थे, 5 खा लिए, कितने बचे?"): its numbers are shown and
     *  confirmed ("यही सवाल है?") before the answer (Pawan, 22 Dec 2026). Other questions go straight to the answer. */
    fun isSum(heard: String): Boolean {
        if (!hasNumber(heard)) return false
        val spoken = Spoken.spoken(heard)
        return Calc.solve(heard) != null || Calc.solve(Agent.wordsToOps(spoken)) != null ||
            Calc.solve(Agent.wordsToOps(NumWords.sumCommand(spoken))) != null ||
            CalcSteps.isWordProblem(HeardSum.digits(heard)) || MathFacts.solve(heard, true) != null
    }

    /** A spoken sum to be typed or photographed instead (Pawan, 22 Dec 2026: "मैथ में लिख के ही दो… या टाइप करो या स्कैन करो";
     *  tables and basic maths stay by voice). The rule: a sum with a number above 20; tables and sums of numbers up to 20 are
     *  answered by voice. */
    fun writeIt(heard: String): Boolean = !TABLE.containsMatchIn(heard) && isSum(heard) &&
        NUMBER.findAll(shown(heard)).any { (it.value.toLongOrNull() ?: 0) > 20 }
    private val TABLE = Regex("""पहाड़ा|पहाड़े|टेबल|\btables?\b|\bpahada\b""", RegexOption.IGNORE_CASE)
    private val NUMBER = Regex("""\d+""")

    /** "यही सवाल है?" before a spoken sum's answer (0b380db): off while spoken sums are typed or photographed instead (writeIt). */
    const val CONFIRM_SUMS = false

    /** The child's answer to "यही सवाल है?": true yes, false no, null something else (a new question). */
    fun confirms(said: String): Boolean? = if (said.trim().split(Regex("""\s+""")).size > 4) null else OnboardHear.yes(said)
}

@Composable
private fun Line(text: String) {
    val hold = LocalHold.current
    Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.fillMaxWidth().readOnHold(text) { hold(text) })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Choices(items: List<Pair<String, () -> Unit>>, firstStrong: Boolean = true) {
    Spacer(Modifier.height(16.dp))
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val hold = LocalHold.current
        items.forEachIndexed { i, (label, go) ->
            val m = Modifier.heightIn(min = 52.dp).readOnHold(label) { hold(label) }
            if (i == 0 && firstStrong) androidx.compose.material3.Button(go, m) { Text(label, style = MaterialTheme.typography.titleMedium) }
            else OutlinedButton(go, m, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                Text(label, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** "मैंने सुना: …" with its numbers big and in the strong colour; a number is confirmed before the question goes. */
@Composable
private fun HeardCard(heard: String, lang: String, onYes: () -> Unit, onNo: () -> Unit) {
    val shown = HomeVoice.shown(heard)
    val c = MaterialTheme.colorScheme
    Text(tr(lang, "I heard:", "मैंने सुना:"), style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
    Spacer(Modifier.height(6.dp))
    Text(buildAnnotatedString {
        Regex("""\d+(?:[./]\d+)?|\D+""").findAll(shown).forEach { m ->
            if (m.value[0].isDigit()) withStyle(SpanStyle(color = c.primary, fontWeight = FontWeight.Bold, fontSize = 30.sp, fontFamily = FontFamily.Monospace)) { append(m.value) }
            else append(m.value)
        }
    }, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    if (HomeVoice.hasNumber(heard)) Choices(listOf(tr(lang, "Yes, that's right", "हाँ, सही है") to onYes, tr(lang, "No", "नहीं") to onNo))
}

/** The question from the last chapter, its answers as buttons: a first wrong try gets another try and a hint on asking,
 *  a second gets the answer with why (hint when asked, not by itself: the design doc, point 6). */
@Composable
private fun QuizCard(step: Learn.Step, chapter: String?, lang: String, onRight: () -> Unit, onNext: () -> Unit, onLesson: () -> Unit, onElse: () -> Unit) {
    var wrong by remember(step.id) { mutableIntStateOf(0) }
    var right by remember(step.id) { mutableStateOf(false) }
    var hint by remember(step.id) { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    if (chapter != null) Text(tr(lang, "Last time: $chapter", "पिछली बार: $chapter"), style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
    Spacer(Modifier.height(6.dp))
    Line(step.q)
    when {
        right -> {
            Spacer(Modifier.height(10.dp))
            Text(tr(lang, "Right! ", "सही! ") + step.explain.take(160), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = c.tertiary)
            Choices(listOf(tr(lang, "Next question", "अगला सवाल") to onNext, tr(lang, "Read on in the lesson", "पाठ आगे पढ़ो") to onLesson))
        }
        wrong >= 2 -> {
            Spacer(Modifier.height(10.dp))
            Text(tr(lang, "The answer is: ", "जवाब है: ") + step.answer + (if (step.explain.isNotBlank()) ". " + step.explain.take(160) else ""),
                style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            Choices(listOf(tr(lang, "Next question", "अगला सवाल") to onNext, tr(lang, "Read the lesson", "पाठ पढ़ो") to onLesson))
        }
        else -> {
            if (wrong == 1) {
                Spacer(Modifier.height(8.dp))
                // no red: a miss is a step, not a mark (the design doc); the hint offer sits right here, above the options
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr(lang, "Not that one. Think once more.", "यह नहीं। एक बार फिर सोचो।"), style = MaterialTheme.typography.bodyLarge, color = c.tertiary)
                    if (!hint && step.hint.isNotBlank()) TextButton({ hint = true }) { Text(tr(lang, "Need a hint?", "hint चाहिए?")) }
                }
                if (hint && step.hint.isNotBlank()) Text(step.hint, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            }
            // answer options all alike: a filled first one would look like the answer
            Choices(step.options.map { o -> o to { if (o == step.answer) { right = true; onRight() } else wrong++ } }, firstStrong = false)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onElse) { Text(tr(lang, "Something else today", "आज कुछ और पढ़ना है")) }
            }
        }
    }
}

/** A line अनु also says aloud when reading aloud is on: once per line while the app runs. */
@Composable
private fun Said(text: String, vm: ChatViewModel, kid: KidViewModel, lang: String) {
    Line(text)
    SayOnce(vm, kid, lang, text)
}

@Composable
private fun SayOnce(vm: ChatViewModel, kid: KidViewModel, lang: String, text: String?) {
    LaunchedEffect(text) {
        if (text != null && kid.profile.readAloud && !kid.devChat && SAID.add(text)) { delay(600); vm.speaker.speak(SAY_ID, text, lang) }
    }
}
private val SAID = HashSet<String>()
private const val SAY_ID = -71L

/** "कल का doubt": one sum like a doubt worked in the chat, with three answers (the right one and two common mistakes). */
@Composable
private fun DoubtBackCard(d: DoubtReturn.Due, day: Long, lang: String, onDone: (Boolean) -> Unit, onNext: () -> Unit) {
    val s = remember(d, day) { Doubt.similar(d.sum, day) }
    val options = remember(s) { (Doubt.wrongAnswers(s) + s.value).shuffled(java.util.Random(day)) }
    var picked by remember(s) { mutableStateOf<Doubt.Frac?>(null) }
    val c = MaterialTheme.colorScheme
    val hi = lang == "hi"
    Text(if (d.round == 1) tr(lang, "Yesterday's doubt", "कल का doubt") else tr(lang, "An old doubt", "पुराना doubt"),
        style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
    Spacer(Modifier.height(6.dp))
    Text(s.shown, style = MaterialTheme.typography.displaySmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
        color = c.primary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    val p = picked
    if (p == null) Choices(options.map { o -> o.toString() to { picked = o; onDone(o == s.value) } }, firstStrong = false)
    else {
        Spacer(Modifier.height(10.dp))
        Text(if (p == s.value) tr(lang, "Right! ⭐ The doubt is getting clear.", "सही! ⭐ doubt साफ़ हो रहा है।")
            else tr(lang, "Not this time. ", "इस बार नहीं। ") + Doubt.worked(s, hi), style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center, color = c.tertiary)
        Choices(listOf(tr(lang, "Go on", "आगे") to onNext))
    }
}

/** अनु with a thin ring that says what she is doing: listening (moves with the voice), working, speaking, or waiting. */
@Composable
private fun AnuWithRing(vm: ChatViewModel, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    val speaking = vm.speaker.speaking != null
    val working = vm.hearing || vm.busy
    val spin = rememberInfiniteTransition(label = "ring")
    val turn by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "turn")
    val pulse by spin.animateFloat(0.6f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "pulse")
    val mood = when { vm.listening -> AnuMood.LISTEN; working -> AnuMood.THINK; speaking -> AnuMood.SPEAK; else -> AnuMood.IDLE }
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = 3.dp.toPx(); val inset = w / 2 + 4.dp.toPx()
            val tl = Offset(inset, inset); val sz = Size(size.width - 2 * inset, size.height - 2 * inset)
            drawArc(c.outlineVariant, 0f, 360f, false, tl, sz, style = Stroke(1.dp.toPx()))
            when {
                vm.listening -> drawArc(c.primary.copy(alpha = 0.35f + 0.65f * vm.level.coerceIn(0f, 1f)), 0f, 360f, false, tl, sz,
                    style = Stroke(w + 6.dp.toPx() * vm.level.coerceIn(0f, 1f)))
                working -> drawArc(c.primary, turn, 90f, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
                speaking -> drawArc(c.primary.copy(alpha = pulse), 0f, 360f, false, tl, sz, style = Stroke(w))
            }
        }
        Anu(mood, Modifier.fillMaxSize().padding(22.dp), vm.lang)
    }
}

/** The thin strip on top: on this phone (no internet), today's steps done, the chapter; a tap opens the dashboard. */
@Composable
private fun TodayStrip(kid: KidViewModel, vm: ChatViewModel, lang: String, chapter: String?, onOpen: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val ver by vm.progress.version.collectAsState()
    val plan = remember(ver, kid.nav, kid.classSubjects) {
        if (kid.classSubjects.isEmpty()) null else TodayPlan.today(kid.store.kv, kid.store.last(), kid.classSubjects, hard = kid.profile.hardSubject)
    }
    val done = plan?.let { p -> p.steps.count { it.kind in p.done } } ?: 0
    val of = plan?.steps?.size ?: 0
    Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = tr(lang, "Open my progress", "मेरी प्रगति खोलो")) { onOpen() }
        .padding(horizontal = 18.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(c.tertiary))
            Spacer(Modifier.width(6.dp))
            Text(tr(lang, "offline", "बिना इंटरनेट"), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
            Spacer(Modifier.width(12.dp))
            val t = (if (of > 0) tr(lang, "Today: $done of $of", "आज: $of में से $done") else tr(lang, "Today", "आज")) + (chapter?.let { " · $it" } ?: "")
            Text(t, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text("▾", color = c.onSurfaceVariant)
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(2.dp).background(c.outlineVariant)) {
            if (of > 0) Box(Modifier.fillMaxWidth(done / of.toFloat()).height(2.dp).background(c.primary))
        }
    }
}

/** Camera, microphone (the big one) and typing; continuous talk is one tap away under the microphone. */
@Composable
private fun InputRow(lang: String, listening: Boolean, onCamera: () -> Unit, onMic: () -> Unit, onType: () -> Unit, onLive: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 26.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            RoundTool(Icons.Rounded.PhotoCamera, tr(lang, "Photo", "फ़ोटो"), 66, filled = false, onCamera)
            RoundTool(Icons.Rounded.Mic, if (listening) tr(lang, "Stop", "रुको") else tr(lang, "Speak", "बोलो"), 92, filled = true, onMic)
            RoundTool(Icons.Rounded.Keyboard, tr(lang, "Type", "लिखो"), 66, filled = false, onType)
        }
        TextButton(onLive) { Text(tr(lang, "Keep talking (hands-free)", "लगातार बात करें"), color = c.onSurfaceVariant) }
    }
}

@Composable
private fun RoundTool(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, sizeDp: Int, filled: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(onClick, Modifier.size(sizeDp.dp), shape = CircleShape, color = if (filled) c.primary else c.surface,
            border = if (filled) null else BorderStroke(1.dp, c.outline)) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, label, Modifier.size((sizeDp * 0.42f).dp), tint = if (filled) c.onPrimary else c.primary) }
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

/** The dashboard, from the strip: this chapter, this week's study days, one thing to revise, my books, the parents' door,
 *  and everything else (the old home). No rank, no breaking streak, no minutes, no syllabus percent: each row leads to
 *  a next step, so the child goes back to अनु. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Dashboard(vm: ChatViewModel, kid: KidViewModel, act: KidActions, lang: String, last: ProfileStore.Last?, chapter: String?, onClose: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val go: (() -> Unit) -> Unit = { f -> onClose(); f() }
    ModalBottomSheet(onClose, containerColor = c.surface) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            if (last != null && chapter != null) {
                val pr = vm.progress.chapter(last.packId, last.chapterNo)
                DashRow(tr(lang, "This chapter", "यह पाठ"), chapter,
                    if (pr.stepsTotal > 0) tr(lang, "${pr.stepsDone} of ${pr.stepsTotal} steps", "${pr.stepsTotal} में से ${pr.stepsDone} कदम") else null) { go { act.chapter(last.packId, last.chapterNo) } }
            }
            DashRow(tr(lang, "Study days this week", "इस हफ़्ते पढ़ाई के दिन"), null, null, extra = { WeekDots(kid.days, lang) }) { go { kid.go(Route.Progress()) } }
            val missed = kid.missedQuestions(lang).firstOrNull()
            val due = Review.Store(kid.store.kv).dueChapters(java.time.LocalDate.now().toEpochDay()).firstOrNull { d -> kid.classSubjects.any { it.packId == d.first } }
            when {
                missed != null -> DashRow(tr(lang, "One thing to revise", "दोहराने की एक चीज़"), missed.q, null) { go { kid.go(Route.Missed) } }
                due != null -> DashRow(tr(lang, "One thing to revise", "दोहराने की एक चीज़"),
                    kid.subject(due.first)?.chapter(due.second)?.title(lang), null) { go { act.practice(due.first, due.second) } }
            }
            DashRow(tr(lang, "My books", "मेरी किताबें"), null, null) { go { kid.go(Route.Books) } }
            DashRow(tr(lang, "For parents", "माता-पिता के लिए"), null, null) { go { kid.go(Route.Parents) } }
            DashRow(tr(lang, "Everything else", "सब कुछ"), tr(lang, "Subjects, games, practice, settings", "विषय, खेल, अभ्यास, सेटिंग"), null) { go { kid.go(Route.Explore) } }
        }
    }
}

@Composable
private fun DashRow(title: String, sub: String?, right: String?, extra: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { onClick() }.padding(vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            right?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant, fontFamily = FontFamily.Monospace) }
            Text("  ›", color = c.onSurfaceVariant)
        }
        sub?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, maxLines = 2) }
        extra?.let { Spacer(Modifier.height(8.dp)); it() }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(c.outlineVariant))
}

/** Monday to Sunday of this week: a filled dot for a study day (dots, not a line graph: the design doc, point 5). */
@Composable
private fun WeekDots(days: Set<java.time.LocalDate>, lang: String) {
    val c = MaterialTheme.colorScheme
    val mon = java.time.LocalDate.now().with(java.time.DayOfWeek.MONDAY)
    val names = if (lang == "hi") listOf("सो", "मं", "बु", "गु", "शु", "श", "र") else listOf("M", "T", "W", "T", "F", "S", "S")
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        for (i in 0 until 7) Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val on = mon.plusDays(i.toLong()) in days
            Box(Modifier.size(14.dp).clip(CircleShape).then(if (on) Modifier.background(c.primary) else Modifier.border(1.dp, c.outline, CircleShape)))
            Text(names[i], style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
        }
    }
}

