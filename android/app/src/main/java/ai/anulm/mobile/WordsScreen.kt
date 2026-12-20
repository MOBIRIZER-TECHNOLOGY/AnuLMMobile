package ai.anulm.mobile

import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private const val WORDS_TONE = 0xFF7C4DFF
private const val WORD_SPEECH = -31L

/** The word topics as a grid, each with its stars (UI: one tap per topic, progress at a glance). */
@Composable
fun WordTopicsScreen(vm: ChatViewModel, kid: KidViewModel) {
    val lang = vm.lang
    val ctx = LocalContext.current
    val topics = remember { Words.load(ctx) }
    Column(Modifier.fillMaxSize()) {
        KidTopBar(tr(lang, "Learn words", "शब्द सीखो"), lang, onBack = { kid.back() }, emoji = "🔤",
            say = tr(lang, "Pick a topic. You get up to three stars in each.", "कोई विषय चुनो। हर विषय में तीन सितारे तक मिलते हैं।"))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
            val got = kid.words.total(topics)
            val line = tr(lang, "$got of ${topics.size * 3} stars", "${topics.size * 3} में से $got सितारे")
            Text(line, Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.titleMedium.fit(line), fontWeight = FontWeight.SemiBold,
                color = onSoft(WORDS_TONE))
            Grid(topics, columns = 2, gap = 12.dp) { t, m ->
                val stars = kid.words.stars(t.id)
                val title = tr(lang, t.title, t.titleHi)
                TapCard({ kid.go(Route.Words(t.id)) }, m, color = soft(WORDS_TONE), shape = Corner.XL,
                    label = "$title, ${tr(lang, if (stars == 1) "1 star" else "$stars stars", if (stars == 1) "1 सितारा" else "$stars सितारे")}") {
                    Column(Modifier.fillMaxWidth().heightIn(min = 112.dp).padding(14.dp)) {
                        Text(t.emoji, fontSize = Glyph.XL)
                        Spacer(Modifier.height(6.dp))
                        Text(title, style = MaterialTheme.typography.titleMedium.fit(title), fontWeight = FontWeight.Bold, color = onSoft(WORDS_TONE))
                        val alt = tr(lang, t.titleHi, t.title) + " · " + tr(lang, "${t.words.size} words", "${t.words.size} शब्द")
                        Text(alt, style = MaterialTheme.typography.bodySmall.fit(alt), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Text("★".repeat(stars) + "☆".repeat(3 - stars), color = Color(0xFFB26A00), fontSize = Glyph.S)   // dark amber: light amber on soft purple was 2:1
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

/** One topic's quiz: a word, three choices, the right one shown with an example sentence, then the next word. */
@Composable
fun WordQuizScreen(vm: ChatViewModel, kid: KidViewModel, topicId: String) {
    val lang = vm.lang
    val ctx = LocalContext.current
    val topic = remember(topicId) { Words.load(ctx).firstOrNull { it.id == topicId } }
    if (topic == null) { LaunchedEffect(Unit) { kid.back() }; return }
    var seed by remember { mutableStateOf(System.currentTimeMillis()) }
    val quiz = remember(topic, seed) { Words.quiz(topic, seed) }
    var at by remember(quiz) { mutableIntStateOf(0) }
    var picked by remember(quiz, at) { mutableStateOf<Int?>(null) }
    var right by remember(quiz) { mutableIntStateOf(0) }
    LaunchedEffect(topicId) { kid.wordsOpened(topicId) }
    fun say(en: String) = vm.speaker.speak(WORD_SPEECH, en, "en")
    // in a short sentence a word is heard more surely than alone (ReadBasics.cue)
    fun sayWord(en: String) = say("The word is $en.")
    val sounds = LocalSounds.current
    val title = tr(lang, topic.title, topic.titleHi)

    Column(Modifier.fillMaxSize()) {
        // B140: "read again" here too: the question and the word
        val cur = quiz.getOrNull(at)
        KidTopBar(title, lang, onBack = { vm.speaker.stop(); kid.back() }, emoji = topic.emoji,
            say = cur?.let { (if (it.toEnglish) tr(lang, "How do you say this in English?", "इसे English में क्या कहते हैं?")
                else tr(lang, "What does this word mean?", "इस शब्द का मतलब क्या है?")) + " " + it.prompt })
        if (at >= quiz.size) { WordsDone(lang, kid, topic, right, quiz.size, onAgain = { seed = System.currentTimeMillis() }, onMore = { kid.back() }); return@Column }
        val q = quiz[at]
        // the English word is heard as soon as it is on screen (English → Hindi), or once answered (Hindi → English)
        LaunchedEffect(q) { if (!q.toEnglish) sayWord(q.word.en) }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            // B111: the app's own bar (no end dot) and "3 / 10" in words
            Text(tr(lang, "Word ${at + 1} of ${quiz.size}", "शब्द ${at + 1} / ${quiz.size}"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FillBar(at / quiz.size.toFloat(), Color(WORDS_TONE), Modifier.fillMaxWidth().padding(vertical = 8.dp), track = soft(WORDS_TONE))
            val ask = if (q.toEnglish) tr(lang, "How do you say this in English?", "इसे English में क्या कहते हैं?")
                      else tr(lang, "What does this word mean?", "इस शब्द का मतलब क्या है?")
            Text(ask, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium.fit(ask), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().padding(vertical = 16.dp).clip(Corner.XL).background(soft(WORDS_TONE)).padding(20.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(q.prompt, Modifier.weight(1f), style = MaterialTheme.typography.displaySmall.fit(q.prompt), fontWeight = FontWeight.Bold,
                    color = onSoft(WORDS_TONE))
                if (!q.toEnglish) IconButton({ sayWord(q.word.en) }) { Icon(Icons.AutoMirrored.Rounded.VolumeUp, tr(lang, "Hear it", "सुनो"), tint = Color(WORDS_TONE)) }
            }
            Column(Modifier.selectableGroup()) { q.choices.forEachIndexed { i, c ->
                val st = when { picked == null -> OptionState.IDLE; i == q.answer -> OptionState.RIGHT; i == picked -> OptionState.WRONG; else -> OptionState.IDLE }
                AnswerOption(c, optionLetter(i, lang), st, selected = picked == i, enabled = picked == null, lang = lang) {
                    picked = i; if (i == q.answer) right++; kid.skills.answered("words:${topic.id}", i == q.answer)
                    sounds?.play(if (i == q.answer) Sound.RIGHT else Sound.WRONG)
                    kid.reviews.answered("words:${topic.id}", Review.grade(i == q.answer), java.time.LocalDate.now().toEpochDay()); sayWord(q.word.en)
                }
            } }
            // A30: अनु under the choices while the child thinks, instead of an empty half screen
            if (picked == null) AnuCard(if (q.toEnglish) tr(lang, "Pick the English word. I'll say it out loud after you choose.", "सही English शब्द चुनो। चुनने के बाद मैं उसे बोलकर सुनाऊँगी।")
                else tr(lang, "Listen to the word, then pick what it means.", "शब्द सुनो, फिर उसका मतलब चुनो।"), lang, Modifier.padding(top = 12.dp))
            if (picked != null) {
                val ok = picked == q.answer
                val head = if (ok) tr(lang, "Well done! ⭐", "शाबाश! ⭐") else tr(lang, "Right answer: ${q.word.en} (${q.word.hi})", "सही उत्तर: ${q.word.en} = ${q.word.hi}")   // C81
                // themed tints: the fixed light ones were unreadable in dark mode
                Column(Modifier.fillMaxWidth().padding(top = 4.dp).clip(Corner.L)
                    .background(if (ok) soft(0xFF2E7D32) else soft(0xFFEF6C00)).padding(16.dp)) {
                    Text(head, style = MaterialTheme.typography.titleMedium.fit(head), fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(q.word.exEn, style = MaterialTheme.typography.bodyLarge)
                            Text(q.word.exHi, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton({ say(q.word.exEn) }) { Icon(Icons.AutoMirrored.Rounded.VolumeUp, tr(lang, "Hear the sentence", "वाक्य सुनो")) }
                    }
                }
                Spacer(Modifier.height(16.dp))
                BigButton("➡️", if (at + 1 < quiz.size) tr(lang, "Next word", "अगला शब्द") else tr(lang, "See my stars", "मेरे सितारे देखो"),
                    { vm.speaker.stop(); at++ })
            }
            Spacer(Modifier.height(24.dp))
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

@Composable
private fun WordsDone(lang: String, kid: KidViewModel, topic: Words.Topic, right: Int, total: Int, onAgain: () -> Unit, onMore: () -> Unit) {
    val stars = Words.stars(right, total)
    val party = rememberCelebrator()
    val sounds = LocalSounds.current
    // a finished set always gets the "done" notes; all three stars also the confetti (which brings them)
    LaunchedEffect(Unit) { kid.wordsFinished(topic, stars); if (stars == 3) party.fire(CelebrateKind.CONFETTI) else sounds?.play(Sound.DONE) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Anu(if (stars == 3) AnuMood.CHEER else AnuMood.HELLO, Modifier.size(120.dp), lang)
            Text("★".repeat(stars) + "☆".repeat(3 - stars), color = Color(0xFFFFA000), fontSize = Glyph.Hero)
            Spacer(Modifier.height(12.dp))
            val t = tr(lang, "$right of $total right", "$total में से $right सही")
            Text(t, style = MaterialTheme.typography.headlineSmall.fit(t), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            val sub = if (stars == 3) tr(lang, "Every word right. Superb!", "हर शब्द सही। बहुत बढ़िया!")
                      else tr(lang, "Play again to get all three stars.", "तीनों सितारों के लिए फिर से खेलो।")
            Text(sub, Modifier.padding(top = 6.dp, bottom = 24.dp), style = MaterialTheme.typography.bodyLarge.fit(sub), textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            BigButton("🔁", tr(lang, "Play again", "फिर से खेलो"), onAgain, bg = Color(WORDS_TONE), fg = Color.White)
            Spacer(Modifier.height(10.dp))
            BigButton("🔤", tr(lang, "More topics", "और विषय"), onMore, bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface)
        }
        CelebrationHost(party)
    }
}
