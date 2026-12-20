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

/** One step of a game that is learned step by step (the clock, the calendar, measuring). */
open class GameStep(val id: String, val emoji: String, val hi: String, val en: String) { fun name(lang: String) = tr(lang, en, hi) }

/** What the microphone asks for in Hindi: a word in a sentence is heard far more surely than alone (20 Dec 2026). */
const val ANSWER_IS = "बोलो: \"उत्तर … है\""

/**
 * A round of short questions (the tables, the clock), inside a screen's column, each read aloud: a right answer goes on by itself, a wrong one
 * shows [why], says [say] and is asked once more after the rest. [look] is drawn above a question; [prompt] is what the microphone asks for; [of] is the language
 * of the questions; [done] gets the places of
 * the [items] that were missed.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Drill(vm: ChatViewModel, items: List<LevelCheck.Item>, tone: Long, speech: Long, why: (Int) -> String, say: (Int) -> String = why, match: (LevelCheck.Item, String) -> String? = LevelCheck::heard,
          prompt: (Int) -> String? = { null }, of: String = vm.lang, look: @Composable (Int) -> Unit = {}, done: @Composable (List<Int>) -> Unit) {
    val lang = vm.lang; val sounds = LocalSounds.current
    var missed by remember(items) { mutableStateOf(emptyList<Int>()) }
    var at by remember(items) { mutableIntStateOf(0) }
    val asks = items.indices + missed
    val i = asks.getOrNull(at) ?: return done(missed)
    val q = items[i].copy(id = "${items[i].id}/$at")
    var picked by remember(items, at) { mutableStateOf<String?>(null) }
    val slip = picked != null && picked != q.answer
    val ask = tr(of, q.q, q.qHi).replace("…", tr(of, "blank", "खाली जगह"))
    LaunchedEffect(items, at, picked) {
        if (picked == null) { vm.speaker.speak(speech, ask, of); return@LaunchedEffect }
        sounds?.play(if (slip) Sound.WRONG else Sound.RIGHT)
        if (slip) vm.speaker.speak(speech, say(i), of) else { vm.speaker.stop(); delay(900); at++ }
    }
    // a child who scrolled down to the choices sees the next question from its top (the page of the calendar, the clock)
    val top = remember { BringIntoViewRequester() }
    LaunchedEffect(items, at) { withFrameNanos { }; top.bringIntoView() }
    FillBar(at / asks.size.toFloat(), Color(tone), Modifier.bringIntoViewRequester(top).fillMaxWidth().padding(vertical = 8.dp), track = soft(tone))
    look(i)
    ChoiceQuestion(vm, q, picked, tone, match, prompt(i), of, ask) { o -> if (picked == null) { if (o != q.answer && at < items.size) missed = missed + i; picked = o } }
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

/** The [steps] of [game] with their stars; the first one without stars stands out. */
@Composable
fun StepList(kid: KidViewModel, game: String, steps: List<GameStep>, tone: Long, lang: String) {
    val next = steps.firstOrNull { kid.gameStars("${game}_${it.id}") == 0 }
    for (s in steps) { val stars = kid.gameStars("${game}_${s.id}"); val here = s == next
        BigButton(s.emoji, s.name(lang), { kid.go(Route.Games(game, s.id)) }, Modifier.padding(vertical = 5.dp), bg = if (here) Color(tone) else MaterialTheme.colorScheme.surfaceContainerHigh,
            fg = if (here) Color.White else MaterialTheme.colorScheme.onSurface, sub = if (stars > 0) "⭐".repeat(stars) else if (here) tr(lang, "Start here", "यहाँ से शुरू करो") else null) }
}

/** The end of a round of step [s]: kept with its stars and told in the report as [what] (Hindi, English), then on to the next step or once more. */
@Composable
fun StepDone(kid: KidViewModel, lang: String, game: String, what: Pair<String, String>, steps: List<GameStep>, s: GameStep, missed: Int, total: Int, tone: Long, note: String? = null, onAgain: () -> Unit) {
    LaunchedEffect(Unit) { kid.drillDone("${game}_${s.id}", "${what.first}, ${s.hi}", "${what.second}, ${s.en.lowercase()}", total - missed, total) }
    DrillHead(lang, missed, total, note)
    val next = steps.getOrNull(steps.indexOf(s) + 1)
    if (next != null) BigButton(next.emoji, tr(lang, "Next: ${next.en}", "अगला: ${next.hi}"), { kid.replace(Route.Games(game, next.id)) }, bg = Color(tone), fg = Color.White)
    Spacer(Modifier.height(10.dp))
    BigButton("🔁", tr(lang, "Once more", "एक बार और"), onAgain, bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface)
}
