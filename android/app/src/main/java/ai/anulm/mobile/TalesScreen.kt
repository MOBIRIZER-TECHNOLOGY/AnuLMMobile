package ai.anulm.mobile

import androidx.compose.foundation.background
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private const val TALES_TONE = 0xFFBF360C
private const val TALE_SPEECH = -54L

/** "कहानी सुनो" (Tales.kt): all tales with their stars, or the one named [id]: अनु tells it with the spoken word lit, then asks. */
@Composable
fun TalesScreen(vm: ChatViewModel, kid: KidViewModel, id: String?) {
    val lang = vm.lang; val ctx = LocalContext.current
    val tales = remember(lang) { Tales.load(ctx, lang) }
    val tale = tales.firstOrNull { it.id == id }
    Column(Modifier.fillMaxSize()) {
        KidTopBar(tale?.title ?: tr(lang, "Hear a story", "कहानी सुनो"), lang, onBack = { vm.speaker.stop(); kid.back() }, emoji = tale?.emoji ?: "📚")
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (tale != null) Telling(vm, kid, tales, tale) else {
                Spacer(Modifier.height(8.dp))
                Grid(tales) { t, m -> GameTile(t.emoji, t.title, kid.gameStars("tale_${t.id}").let { if (it > 0) "⭐".repeat(it) else tr(lang, "3 questions", "3 सवाल") }, m) { kid.go(Route.Games("tales", t.id)) } }
            }
            Spacer(Modifier.height(16.dp).navigationBarsPadding())
        }
    }
}

@Composable
private fun Telling(vm: ChatViewModel, kid: KidViewModel, tales: List<Tales.Tale>, t: Tales.Tale) {
    val lang = vm.lang; val c = MaterialTheme.colorScheme
    var asking by remember(t) { mutableStateOf(false) }
    if (!asking) {
        val on = vm.speaker.speaking == TALE_SPEECH
        // just after the app starts no voice is ready yet: tried again for some seconds
        LaunchedEffect(t) { for (i in 0 until 20) { if (vm.speaker.speaking != null || vm.speaker.speak(TALE_SPEECH, t.text, lang)) break; delay(500) } }
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp).clip(Corner.XL).background(soft(TALES_TONE)).padding(20.dp)) {
            Text(lit(t.text, if (on) vm.speaker.word else null), style = MaterialTheme.typography.titleLarge.fit(t.text), color = c.onSurface)
        }
        BigButton(if (on) "⏹️" else "🔊", if (on) tr(lang, "Stop", "रोको") else tr(lang, "Tell it again", "फिर सुनाओ"), { if (on) vm.speaker.stop() else vm.speaker.speak(TALE_SPEECH, t.text, lang) },
            Modifier.padding(bottom = 10.dp), bg = c.surfaceContainerHigh, fg = c.onSurface)
        BigButton("❓", tr(lang, "Now ask me", "अब मुझसे पूछो"), { vm.speaker.stop(); asking = true }, bg = Color(TALES_TONE), fg = Color.White)
        return
    }
    val items = remember(t) { Tales.items(t) }
    Drill(vm, items, TALES_TONE, TALE_SPEECH, why = { tr(lang, "The answer: ", "सही उत्तर: ") + t.asks[it].answer }) { missed ->
        LaunchedEffect(t) { kid.drillDone("tale_${t.id}", "कहानी सुनी, ${t.title}", "heard a story, ${t.title}", items.size - missed.size, items.size) }
        DrillHead(lang, missed.size, items.size, tr(lang, "The story tells us: ", "कहानी की सीख: ") + t.moral)
        val next = tales[(tales.indexOf(t) + 1) % tales.size]
        BigButton(next.emoji, tr(lang, "Next story: ", "अगली कहानी: ") + next.title, { kid.replace(Route.Games("tales", next.id)) }, bg = Color(TALES_TONE), fg = Color.White)
        Spacer(Modifier.height(10.dp))
        BigButton("🔁", tr(lang, "Hear it again", "यही कहानी फिर से"), { asking = false }, bg = c.surfaceContainerHigh, fg = c.onSurface)
    }
}
