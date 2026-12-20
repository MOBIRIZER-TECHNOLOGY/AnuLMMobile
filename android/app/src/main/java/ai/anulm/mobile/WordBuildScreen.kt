package ai.anulm.mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private const val BUILD_SPEECH = -46L

/** "शब्द बनाओ" (WordBuild.kt): five words in Hindi or English ([of]), heard and built from tiles. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordBuildScreen(vm: ChatViewModel, kid: KidViewModel, of: String) {
    val lang = vm.lang
    val sounds = LocalSounds.current
    val track = kid.readTrack(of)
    var round by remember { mutableIntStateOf(0) }
    val puzzles = remember(round) { WordBuild.round(track.steps, track.found) }
    var n by remember(round) { mutableIntStateOf(0) }
    var first by remember(round) { mutableIntStateOf(0) }            // words built without a slip
    val p = puzzles.getOrNull(n)
    var put by remember(round, n) { mutableStateOf(emptyList<Int>()) }   // places in p.tiles, in the order tapped
    var slips by remember(round, n) { mutableIntStateOf(0) }
    fun say() { p?.let { vm.speaker.speak(BUILD_SPEECH, ReadBasics.cue(it.item, of), of) } }
    LaunchedEffect(round, n) { say() }
    val built = p?.let { q -> put.joinToString("") { q.tiles[it] } }.orEmpty()
    val shown = p != null && slips >= WordBuild.TRIES; val done = p != null && built == p.word
    LaunchedEffect(round, n, put) {
        if (p == null || put.size < p.pieces.size) return@LaunchedEffect
        if (done) { sounds?.play(Sound.RIGHT); if (slips == 0) first++; delay(1200); n++ }
        else { sounds?.play(Sound.WRONG); slips++; delay(700)
            // the pieces that are right up to the first slip stay
            put = put.take(WordBuild.right(p, put.map { p.tiles[it] }).takeWhile { it }.size); say() }
    }
    Column(Modifier.fillMaxSize()) {
        KidTopBar(tr(lang, "Build the word", "शब्द बनाओ"), lang, onBack = { vm.speaker.stop(); kid.back() }, emoji = "🧩")
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (p == null) {
                LaunchedEffect(round) { sounds?.play(Sound.DONE); kid.wordsBuilt(of, first, puzzles.size) }
                Anu(if (first >= puzzles.size - 1) AnuMood.CHEER else AnuMood.HELLO, Modifier.padding(top = 24.dp).size(140.dp), lang)
                val t = tr(lang, "$first of ${puzzles.size} words right the first time!", "${puzzles.size} में से $first शब्द पहली बार में सही!")
                Text(t, Modifier.padding(vertical = 16.dp), style = MaterialTheme.typography.headlineSmall.fit(t), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                BigButton("🔁", tr(lang, "More words", "और शब्द"), { round++ }, bg = Color(GAMES_TONE), fg = Color.White)
                Spacer(Modifier.height(10.dp))
                BigButton("🎮", tr(lang, "More games", "और खेल"), { kid.back() }, bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface)
                return@Column
            }
            FillBar(n / puzzles.size.toFloat(), Color(GAMES_TONE), Modifier.fillMaxWidth().padding(vertical = 8.dp), track = soft(GAMES_TONE))
            if (p.item.emoji.isNotEmpty()) Text(p.item.emoji, fontSize = Glyph.XXL)
            BigButton("🔊", tr(lang, "Hear the word", "शब्द सुनो"), { say() }, Modifier.padding(vertical = 8.dp), bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface)
            // the places to fill; a tap takes the last piece back
            FlowRow(Modifier.padding(vertical = 10.dp).semantics { liveRegion = LiveRegionMode.Polite }, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                p.pieces.indices.forEach { i ->
                    val t = put.getOrNull(i)?.let { p.tiles[it] }
                    val tone = if (done) 0xFF2E7D32 else GAMES_TONE
                    Tile(t ?: "", if (t != null) soft(tone) else MaterialTheme.colorScheme.surfaceContainerHighest, if (t != null) onSoft(tone) else MaterialTheme.colorScheme.onSurface,
                        enabled = t != null && i == put.lastIndex && put.size < p.pieces.size, label = t ?: tr(lang, "empty place", "खाली जगह")) { put = put.dropLast(1) }
                }
            }
            val t = if (shown) tr(lang, "It is written like this: ${p.word}. Build it once.", "ऐसे लिखते हैं: ${p.word}। एक बार बनाओ।")
                else if (slips > 0) tr(lang, "Almost! Listen once more.", "बस थोड़ा सा रह गया! एक बार और सुनो।") else tr(lang, "Tap the tiles in order", "टुकड़े सही क्रम में दबाओ")
            Text(t, Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.titleMedium.fit(t), textAlign = TextAlign.Center)
            FlowRow(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                p.tiles.forEachIndexed { i, x ->
                    val used = i in put
                    Tile(x, Color(GAMES_TONE), Color.White, Modifier.alpha(if (used) 0.25f else 1f), enabled = !used && put.size < p.pieces.size, label = x) { put = put + i }
                }
            }
            Spacer(Modifier.height(16.dp).navigationBarsPadding())
        }
    }
}

/** A piece to tap: a letter of a word, a note or a coin of the shop. */
@Composable
internal fun Tile(text: String, bg: Color, fg: Color, modifier: Modifier = Modifier, enabled: Boolean, label: String, onClick: () -> Unit) {
    val body: @Composable () -> Unit = { Box(Modifier.widthIn(min = 60.dp).heightIn(min = 64.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = fg) } }
    if (enabled) TapCard(onClick, modifier, color = bg, shape = Corner.L, label = label) { body() }
    else Box(modifier.clip(Corner.L).background(bg)) { body() }
}
