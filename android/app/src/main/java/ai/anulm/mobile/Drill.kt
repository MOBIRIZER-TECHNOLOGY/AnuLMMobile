package ai.anulm.mobile

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * A round of short questions (the tables, the clock), inside a screen's column: a right answer goes on by itself, a wrong one
 * shows [why], says [say] and is asked once more after the rest. [look] is drawn above a question; [prompt] is what the microphone asks for; [done] gets the places of
 * the [items] that were missed.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Drill(vm: ChatViewModel, items: List<LevelCheck.Item>, tone: Long, speech: Long, why: (Int) -> String, say: (Int) -> String = why, match: (LevelCheck.Item, String) -> String? = LevelCheck::heard,
          prompt: (Int) -> String? = { null }, look: @Composable (Int) -> Unit = {}, done: @Composable (List<Int>) -> Unit) {
    val lang = vm.lang; val sounds = LocalSounds.current
    var missed by remember(items) { mutableStateOf(emptyList<Int>()) }
    var at by remember(items) { mutableIntStateOf(0) }
    val asks = items.indices + missed
    val i = asks.getOrNull(at) ?: return done(missed)
    val q = items[i].copy(id = "${items[i].id}/$at")
    var picked by remember(items, at) { mutableStateOf<String?>(null) }
    val slip = picked != null && picked != q.answer
    LaunchedEffect(items, at, picked) {
        if (picked == null) return@LaunchedEffect
        sounds?.play(if (slip) Sound.WRONG else Sound.RIGHT)
        if (slip) vm.speaker.speak(speech, say(i), lang) else { delay(900); at++ }
    }
    FillBar(at / asks.size.toFloat(), Color(tone), Modifier.fillMaxWidth().padding(vertical = 8.dp), track = soft(tone))
    look(i)
    ChoiceQuestion(vm, q, picked, tone, match, prompt(i)) { o -> if (picked == null) { if (o != q.answer && at < items.size) missed = missed + i; picked = o } }
    if (slip) {
        val t = why(i)
        Text(t, Modifier.padding(vertical = 10.dp), style = MaterialTheme.typography.titleLarge.fit(t), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        // on a small phone the button would be below the edge: the child would not know how to go on
        val view = remember { BringIntoViewRequester() }
        LaunchedEffect(Unit) { withFrameNanos { }; view.bringIntoView() }
        BigButton("➡️", tr(lang, "Next", "आगे"), { vm.speaker.stop(); at++ }, Modifier.bringIntoViewRequester(view), bg = Color(tone), fg = Color.White)
    }
}

/** The head of a finished round: अनु, the stars, [t] (how many were right the first time) and the [again] line, if any. */
@Composable
fun DrillHead(lang: String, missed: Int, total: Int, again: String?,
              t: String = tr(lang, "${total - missed} of $total right the first time!", "$total में से ${total - missed} पहली बार में सही!")) {
    val sounds = LocalSounds.current
    LaunchedEffect(Unit) { sounds?.play(Sound.DONE) }
    Anu(if (missed <= 2) AnuMood.CHEER else AnuMood.HELLO, Modifier.padding(top = 24.dp).size(140.dp), lang)
    Text("⭐".repeat(Games.stars(missed)), fontSize = Glyph.XL)
    Text(t, Modifier.padding(top = 10.dp), style = MaterialTheme.typography.headlineSmall.fit(t), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    if (again != null) Text(again, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium.fit(again), textAlign = TextAlign.Center)
    Spacer(Modifier.height(16.dp))
}
