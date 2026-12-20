package ai.anulm.mobile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private const val WORD_PLAY_TONE = 0xFF6A1B9A
private const val WORD_PLAY_SPEECH = -53L

/** A game of [pack] (WordPlay.kt): its steps with their stars, or a round of the one named [id]. */
@Composable
fun WordPlayScreen(vm: ChatViewModel, kid: KidViewModel, id: String?, pack: WordPlay.Pack) {
    val lang = vm.lang; val ctx = LocalContext.current; val of = pack.own ?: lang
    val steps = remember(of) { WordPlay.load(ctx, pack, of) }
    val step = steps.firstOrNull { it.id == id }
    Column(Modifier.fillMaxSize()) {
        KidTopBar(step?.name(lang) ?: tr(lang, pack.en, pack.hi), lang, onBack = { vm.speaker.stop(); kid.back() }, emoji = pack.emoji)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (step != null) Round(vm, kid, pack, steps, step, of) else {
                val t = tr(lang, "Six questions in each game. Pick any.", "हर खेल में छह सवाल। जो चाहो चुनो।")
                Text(t, Modifier.fillMaxWidth().padding(vertical = 10.dp), style = MaterialTheme.typography.bodyLarge.fit(t), color = MaterialTheme.colorScheme.onSurfaceVariant)
                StepList(kid, pack.game, steps, WORD_PLAY_TONE, lang)
            }
            Spacer(Modifier.height(16.dp).navigationBarsPadding())
        }
    }
}

@Composable
private fun Round(vm: ChatViewModel, kid: KidViewModel, pack: WordPlay.Pack, steps: List<GameStep>, s: WordPlay.Step, of: String) {
    val lang = vm.lang
    var round by remember(s.id) { mutableIntStateOf(0) }
    val missedBefore = remember(s) { kid.missedWords("${pack.game}_${s.id}_$of") }
    val words = remember(s, round) { WordPlay.round(s, missedBefore.weak) }
    val items = remember(words) { words.map { WordPlay.item(s, it) } }
    Drill(vm, items, WORD_PLAY_TONE, WORD_PLAY_SPEECH, why = { s.why(words[it]) }, prompt = { if (of == "hi" && s.id != "idiom") ANSWER_IS else null }, of = of) { missed ->
        LaunchedEffect(words) { missedBefore.mark(words.withIndex().associate { (i, w) -> w.word to (i !in missed) }) }
        StepDone(kid, lang, pack.game, pack.hi to pack.en, steps, s, missed.size, items.size, WORD_PLAY_TONE, if (missed.isEmpty()) null else tr(lang, "What you missed comes first the next time.", "जो छूटा, वह अगली बार सबसे पहले आएगा।")) { round++ }
    }
}
