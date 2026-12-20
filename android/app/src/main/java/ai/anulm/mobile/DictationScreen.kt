package ai.anulm.mobile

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

const val DICTATION_TONE = 0xFF6A1B9A
private const val DICTATION_SPEECH = -50L
private const val RIGHT_TONE = 0xFF2E7D32
private const val WRONG_TONE = 0xFFC62828

/** "इमला" (Dictation.kt) in Hindi or English ([of]); with neither, the choice between them. */
@Composable
fun DictationScreen(vm: ChatViewModel, kid: KidViewModel, of: String?) {
    val lang = vm.lang
    Column(Modifier.fillMaxSize()) {
        KidTopBar(when (of) { null -> tr(lang, "Dictation", "इमला लिखो"); "hi" -> tr(lang, "Hindi dictation", "हिंदी इमला"); else -> tr(lang, "English dictation", "अंग्रेज़ी इमला") },
            lang, onBack = { vm.speaker.stop(); kid.back() }, emoji = "✍️")
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (of != null) Round(vm, kid, of) else {
                val t = tr(lang, "Take your notebook and pencil. Anu says a word, you write it. At the end you compare.", "कॉपी और पेंसिल ले लो। अनु शब्द बोलेगी, तुम लिखना। आखिर में मिलाकर देखेंगे।")
                Text(t, Modifier.fillMaxWidth().padding(vertical = 14.dp), style = MaterialTheme.typography.titleMedium.fit(t))
                BigButton("🪔", tr(lang, "Hindi words", "हिंदी के शब्द"), { kid.go(Route.Dictation("hi")) }, Modifier.padding(vertical = 5.dp), bg = Color(DICTATION_TONE), fg = Color.White)
                BigButton("🔤", tr(lang, "English words", "अंग्रेज़ी के शब्द"), { kid.go(Route.Dictation("en")) }, Modifier.padding(vertical = 5.dp), bg = Color(DICTATION_TONE), fg = Color.White)
            }
            Spacer(Modifier.height(16.dp).navigationBarsPadding())
        }
    }
}

@Composable
private fun Round(vm: ChatViewModel, kid: KidViewModel, of: String) {
    val lang = vm.lang; val sounds = LocalSounds.current
    var round by remember(of) { mutableIntStateOf(0) }
    val words = remember(of, round) { kid.dictationWords(of) }
    var at by remember(of, round) { mutableIntStateOf(0) }
    var marks by remember(of, round) { mutableStateOf(emptyMap<String, Boolean>()) }
    var done by remember(of, round) { mutableStateOf(false) }
    val w = words.getOrNull(at)
    if (w != null) {
        fun say() { vm.speaker.speak(DICTATION_SPEECH, ReadBasics.cue(w, of), of) }
        LaunchedEffect(round, at) { say() }
        FillBar(at / words.size.toFloat(), Color(DICTATION_TONE), Modifier.fillMaxWidth().padding(vertical = 8.dp), track = soft(DICTATION_TONE))
        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp).clip(Corner.XL).background(soft(DICTATION_TONE)).padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val n = tr(lang, "Word ${at + 1} of ${words.size}", "शब्द ${at + 1} / ${words.size}")
            Text(n, style = MaterialTheme.typography.titleMedium, color = onSoft(DICTATION_TONE))
            if (w.emoji.isNotEmpty()) Text(w.emoji, Modifier.padding(top = 8.dp), fontSize = Glyph.XXL)
            val t = tr(lang, "Listen and write it in your notebook", "सुनो और कॉपी में लिखो")
            Text(t, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.headlineSmall.fit(t), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = onSoft(DICTATION_TONE))
        }
        BigButton("🔊", tr(lang, "Say it again", "फिर से बोलो"), { say() }, Modifier.padding(vertical = 5.dp), bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface)
        BigButton("✏️", if (at < words.lastIndex) tr(lang, "Written, next word", "लिख लिया, अगला शब्द") else tr(lang, "Written, now compare", "लिख लिया, अब मिलाओ"), { vm.speaker.stop(); at++ }, Modifier.padding(vertical = 5.dp), bg = Color(DICTATION_TONE), fg = Color.White)
        return
    }
    val right = marks.count { it.value }
    if (done) DrillHead(lang, words.size - right, words.size, null, tr(lang, "$right of ${words.size} words right!", "${words.size} में से $right शब्द सही!")) else {
        val t = tr(lang, "Look at each word in your notebook. Is it written just like this?", "कॉपी में हर शब्द देखो। क्या बिल्कुल ऐसे ही लिखा है?")
        Text(t, Modifier.fillMaxWidth().padding(vertical = 12.dp), style = MaterialTheme.typography.titleMedium.fit(t))
    }
    words.forEachIndexed { i, x -> Compare(i + 1, x.answer, marks[x.answer], if (done) null else { ok -> marks = marks + (x.answer to ok) }, lang) }
    Spacer(Modifier.height(10.dp))
    if (!done) {
        if (marks.size == words.size) BigButton("✅", tr(lang, "All compared", "सब मिला लिया"), { done = true; kid.dictationDone(of, marks) }, bg = Color(DICTATION_TONE), fg = Color.White)
    } else {
        if (right < words.size) { val t = tr(lang, "Write the red words once more. They will come again next time.", "लाल वाले शब्द एक बार और लिख लो। अगली बार ये फिर आएँगे।")
            Text(t, Modifier.padding(bottom = 12.dp), style = MaterialTheme.typography.titleMedium.fit(t), textAlign = TextAlign.Center) }
        BigButton("🔁", tr(lang, "More words", "और शब्द"), { round++ }, bg = Color(DICTATION_TONE), fg = Color.White)
    }
}

/** A word with its mark; [onMark] null: the marks are given. */
@Composable
private fun Compare(no: Int, word: String, mark: Boolean?, onMark: ((Boolean) -> Unit)?, lang: String) {
    val tone = when (mark) { null -> null; true -> RIGHT_TONE; else -> WRONG_TONE }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(Corner.L).background(tone?.let { soft(it) } ?: MaterialTheme.colorScheme.surfaceContainerLow).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("$no. $word", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (onMark == null) Text(if (mark == true) "✅" else "❌", fontSize = Glyph.L)
        else for (ok in listOf(true, false)) Pick(if (ok) tr(lang, "Same", "सही है") else tr(lang, "Not same", "गलत है"), "$word: ", mark == ok, if (ok) RIGHT_TONE else WRONG_TONE) { onMark(ok) }
    }
}

@Composable
private fun Pick(text: String, of: String, on: Boolean, tone: Long, onClick: () -> Unit) =
    TapCard(onClick, color = if (on) Color(tone) else MaterialTheme.colorScheme.surfaceContainerHighest, shape = Corner.L, label = of + text) {
        Text(text, Modifier.padding(horizontal = 14.dp, vertical = 14.dp), style = MaterialTheme.typography.titleSmall.fit(text), fontWeight = FontWeight.Bold, color = if (on) Color.White else MaterialTheme.colorScheme.onSurface)
    }
