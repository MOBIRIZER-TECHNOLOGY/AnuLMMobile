package ai.anulm.mobile

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private const val TABLES_TONE = 0xFF4527A0
private const val TABLE_SPEECH = -47L

/** "पहाड़े" (Tables.kt): all tables with their stars, or table [n]: its lines to hear, then its questions. */
@Composable
fun TablesScreen(vm: ChatViewModel, kid: KidViewModel, n: Int?) {
    val lang = vm.lang
    var asking by remember(n) { mutableStateOf(false) }
    fun back() { vm.speaker.stop(); if (asking) asking = false else kid.back() }
    Column(Modifier.fillMaxSize()) {
        KidTopBar(if (n == null) tr(lang, "Times tables", "पहाड़े") else tr(lang, "Table of $n", "$n का पहाड़ा"), lang, onBack = ::back, emoji = "✖️")
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            when { n == null -> AllTables(lang, kid); asking -> Quiz(vm, kid, n) { asking = false }; else -> Lines(vm, n) { vm.speaker.stop(); asking = true } }
            Spacer(Modifier.height(16.dp).navigationBarsPadding())
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AllTables(lang: String, kid: KidViewModel) {
    val next = Tables.next(kid::tableStars)
    val t = tr(lang, "Hear a table, then answer its questions.", "पहाड़ा सुनो, फिर उसके सवाल बताओ।")
    Text(t, Modifier.fillMaxWidth().padding(vertical = 10.dp), style = MaterialTheme.typography.bodyLarge.fit(t), color = MaterialTheme.colorScheme.onSurfaceVariant)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (n in Tables.ALL) {
            val stars = kid.tableStars(n); val here = n == next
            TapCard({ kid.go(Route.Games("tables", "$n")) }, color = if (here) Color(TABLES_TONE) else MaterialTheme.colorScheme.surfaceContainerHigh, shape = Corner.L, label = tr(lang, "Table of $n, $stars stars", "$n का पहाड़ा, $stars सितारे")) {
                Column(Modifier.widthIn(min = 92.dp).heightIn(min = 76.dp).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text("$n", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = if (here) Color.White else MaterialTheme.colorScheme.onSurface)
                    if (stars > 0) Text("⭐".repeat(stars), style = MaterialTheme.typography.bodySmall)
                    else if (here) tr(lang, "Start", "शुरू करो").let { Text(it, style = MaterialTheme.typography.bodyMedium.fit(it), color = Color.White) }
                }
            }
        }
    }
}

@Composable
private fun Lines(vm: ChatViewModel, n: Int, onAsk: () -> Unit) {
    val lang = vm.lang; val hi = lang == "hi"
    val on = vm.speaker.speaking == TABLE_SPEECH
    BigButton(if (on) "⏹️" else "🔊", if (on) tr(lang, "Stop", "रोको") else tr(lang, "Hear the whole table", "पूरा पहाड़ा सुनो"),
        { if (on) vm.speaker.stop() else for (k in 1..10) vm.speaker.speakMore(TABLE_SPEECH, Tables.say(n, k, hi), lang) }, Modifier.padding(vertical = 8.dp),
        bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface, sub = tr(lang, "Say it along with Anu", "अनु के साथ-साथ बोलो"))
    for (k in 1..10) TapCard({ vm.speaker.speak(TABLE_SPEECH, Tables.say(n, k, hi), lang) }, Modifier.fillMaxWidth().padding(vertical = 3.dp), shape = Corner.L, label = Tables.say(n, k, hi)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 18.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(Tables.line(n, k), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            val s = Tables.say(n, k, hi).dropLast(1); Text(s, Modifier.weight(1.2f), style = MaterialTheme.typography.bodyLarge.fit(s), textAlign = TextAlign.End, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    BigButton("✍️", tr(lang, "Now ask me", "अब मुझसे पूछो"), onAsk, Modifier.padding(vertical = 12.dp), bg = Color(TABLES_TONE), fg = Color.White)
}

@Composable
private fun Quiz(vm: ChatViewModel, kid: KidViewModel, n: Int, onLines: () -> Unit) {
    val lang = vm.lang; val hi = lang == "hi"
    val sounds = LocalSounds.current
    var round by remember { mutableIntStateOf(0) }
    val first = remember(round) { Tables.round(n) }
    var missed by remember(round) { mutableStateOf(emptyList<Int>()) }    // asked once more after the rest
    var at by remember(round) { mutableIntStateOf(0) }
    val asks = first + missed
    val k = asks.getOrNull(at)
    if (k == null) {
        val right = first.size - missed.size; val stars = Games.stars(missed.size)
        LaunchedEffect(round) { sounds?.play(Sound.DONE); kid.tableDone(n, right, first.size, stars) }
        Anu(if (missed.size <= 2) AnuMood.CHEER else AnuMood.HELLO, Modifier.padding(top = 24.dp).size(140.dp), lang)
        Text("⭐".repeat(stars), fontSize = Glyph.XL)
        val t = tr(lang, "$right of ${first.size} right the first time!", "${first.size} में से $right पहली बार में सही!")
        Text(t, Modifier.padding(top = 10.dp), style = MaterialTheme.typography.headlineSmall.fit(t), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        if (missed.isNotEmpty()) { val m = tr(lang, "Look at these again: ", "इन्हें फिर देखो: ") + missed.joinToString(", ") { Tables.line(n, it) }
            Text(m, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium.fit(m), textAlign = TextAlign.Center) }
        Spacer(Modifier.height(16.dp))
        if (n < Tables.ALL.last) BigButton("➡️", tr(lang, "Table of ${n + 1}", "${n + 1} का पहाड़ा"), { kid.replace(Route.Games("tables", "${n + 1}")) }, bg = Color(TABLES_TONE), fg = Color.White)
        Spacer(Modifier.height(10.dp))
        BigButton("🔁", tr(lang, "Ask me again", "फिर से पूछो"), { round++ }, bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(10.dp))
        BigButton("👀", tr(lang, "See the table", "पहाड़ा देखो"), onLines, bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface)
        return
    }
    val q = remember(round, at) { Tables.ask(n, k).let { it.copy(id = "${it.id}:$round/$at") } }
    var picked by remember(round, at) { mutableStateOf<String?>(null) }
    val slip = picked != null && picked != q.answer
    LaunchedEffect(round, at, picked) {
        if (picked == null) return@LaunchedEffect
        sounds?.play(if (slip) Sound.WRONG else Sound.RIGHT)
        if (slip) vm.speaker.speak(TABLE_SPEECH, Tables.say(n, k, hi), lang) else { delay(900); at++ }
    }
    FillBar(at / asks.size.toFloat(), Color(TABLES_TONE), Modifier.fillMaxWidth().padding(vertical = 8.dp), track = soft(TABLES_TONE))
    ChoiceQuestion(vm, q, picked, TABLES_TONE) { o -> if (o != q.answer && at < first.size) missed = missed + k; picked = o }
    if (slip) {
        val t = "${Tables.line(n, k)}\n${Tables.say(n, k, hi)}"
        Text(t, Modifier.padding(vertical = 10.dp), style = MaterialTheme.typography.titleLarge.fit(t), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        BigButton("➡️", tr(lang, "Next", "आगे"), { vm.speaker.stop(); at++ }, bg = Color(TABLES_TONE), fg = Color.White)
    }
}
