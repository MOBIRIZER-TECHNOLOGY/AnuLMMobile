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

/** "शब्दों का खेल" (WordPlay.kt): the five steps for Hindi or English words ([of]) with their stars, or a round of the one named [id]. */
@Composable
fun WordPlayScreen(vm: ChatViewModel, kid: KidViewModel, id: String?, of: String) {
    val lang = vm.lang; val ctx = LocalContext.current
    val steps = remember(of) { WordPlay.load(ctx, of) }
    val step = steps.firstOrNull { it.id == id }
    Column(Modifier.fillMaxSize()) {
        KidTopBar(step?.name(lang) ?: if (of == "hi") tr(lang, "Word play", "शब्दों का खेल") else tr(lang, "English words", "अंग्रेज़ी शब्दों का खेल"), lang, onBack = { vm.speaker.stop(); kid.back() }, emoji = "🔠")
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (step != null) Round(vm, kid, steps, step, of) else {
                val t = tr(lang, "Six questions in each game. Pick any.", "हर खेल में छह सवाल। जो चाहो चुनो।")
                Text(t, Modifier.fillMaxWidth().padding(vertical = 10.dp), style = MaterialTheme.typography.bodyLarge.fit(t), color = MaterialTheme.colorScheme.onSurfaceVariant)
                StepList(kid, game(of), steps, WORD_PLAY_TONE, lang)
            }
            Spacer(Modifier.height(16.dp).navigationBarsPadding())
        }
    }
}

private fun game(of: String) = if (of == "hi") "wordplay" else "enwords"

@Composable
private fun Round(vm: ChatViewModel, kid: KidViewModel, steps: List<GameStep>, s: WordPlay.Step, of: String) {
    val lang = vm.lang
    var round by remember(s.id) { mutableIntStateOf(0) }
    val words = remember(s.id, round) { WordPlay.round(s) }
    val items = remember(words) { words.map { WordPlay.item(s, it) } }
    Drill(vm, items, WORD_PLAY_TONE, WORD_PLAY_SPEECH, why = { s.why(words[it]) }, prompt = { if (of == "hi" && s.id != "idiom") ANSWER_IS else null }, of = of) { missed ->
        StepDone(kid, lang, game(of), if (of == "hi") "शब्दों का खेल" to "Hindi word play" else "अंग्रेज़ी शब्दों का खेल" to "English word play", steps, s, missed.size, items.size, WORD_PLAY_TONE) { round++ }
    }
}
