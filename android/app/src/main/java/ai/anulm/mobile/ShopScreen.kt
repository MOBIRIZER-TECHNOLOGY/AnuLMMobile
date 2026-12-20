package ai.anulm.mobile

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private const val SHOP_TONE = 0xFFBF360C
private const val SHOP_SPEECH = -49L

/** "दुकान" (Shop.kt): three things to pay for exactly, then four questions on the change. */
@Composable
fun ShopScreen(vm: ChatViewModel, kid: KidViewModel) {
    val lang = vm.lang; val hi = lang == "hi"
    var round by remember { mutableIntStateOf(0) }
    val buys = remember(round) { Shop.round(kid.profile.classNo) }
    var at by remember(round) { mutableIntStateOf(0) }
    var slips by remember(round) { mutableIntStateOf(0) }         // things not paid right the first time
    Column(Modifier.fillMaxSize()) {
        KidTopBar(tr(lang, "The shop", "दुकान"), lang, onBack = { vm.speaker.stop(); kid.back() }, emoji = "🛒")
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (at < Shop.PAYS) {
                FillBar(at / Shop.PAYS.toFloat(), Color(SHOP_TONE), Modifier.fillMaxWidth().padding(vertical = 8.dp), track = soft(SHOP_TONE))
                Pay(vm, buys[at]) { clean -> if (!clean) slips++; at++ }
            } else {
                val back = remember(round) { buys.drop(Shop.PAYS) }
                val items = remember(round) { back.map { Shop.change(it) } }
                Drill(vm, items, SHOP_TONE, SHOP_SPEECH, why = { Shop.why(back[it], hi) }, match = Shop::heard,
                    prompt = { tr(lang, "Say it: \"… rupees come back\"", "बोलो: \"… रुपये वापस मिलेंगे\"") }, look = { Text(back[it].goods.emoji, fontSize = Glyph.XXL) }) { missed ->
                    val total = buys.size; val wrong = missed.size + slips
                    LaunchedEffect(round) { kid.drillDone("shop", "दुकान का हिसाब", "shop sums", total - wrong, total) }
                    DrillHead(lang, wrong, total, null)
                    BigButton("🔁", tr(lang, "Shop again", "फिर से दुकान"), { round++ }, bg = Color(SHOP_TONE), fg = Color.White)
                }
            }
            Spacer(Modifier.height(16.dp).navigationBarsPadding())
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Pay(vm: ChatViewModel, b: Shop.Buy, onPaid: (clean: Boolean) -> Unit) {
    val lang = vm.lang; val hi = lang == "hi"; val sounds = LocalSounds.current
    var given by remember(b) { mutableStateOf(emptyList<Int>()) }
    var note by remember(b) { mutableStateOf<String?>(null) }
    var slipped by remember(b) { mutableStateOf(false) }
    var paid by remember(b) { mutableStateOf(false) }
    LaunchedEffect(b) { vm.speaker.speak(SHOP_SPEECH, if (hi) "${b.goods.name.hi}, दाम ${b.price} रुपये। सही पैसे दो।" else "${b.goods.name.en}, ${b.price} rupees. Give the exact money.", lang) }
    LaunchedEffect(paid) { if (paid) { sounds?.play(Sound.RIGHT); delay(1100); onPaid(!slipped) } }
    Text(b.goods.emoji, fontSize = Glyph.XXL)
    val price = "${b.goods.name.of(lang)}: ₹${b.price}"
    Text(price, Modifier.padding(vertical = 4.dp), style = MaterialTheme.typography.headlineMedium.fit(price), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    // what lies on the counter; a tap takes it back
    FlowRow(Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        given.forEachIndexed { i, m -> Tile("₹$m", soft(if (paid) 0xFF2E7D32 else SHOP_TONE), onSoft(if (paid) 0xFF2E7D32 else SHOP_TONE), enabled = !paid, label = tr(lang, "Take back ₹$m", "₹$m वापस लो")) { given = given.filterIndexed { k, _ -> k != i }; note = null } }
    }
    val t = if (paid) tr(lang, "Exactly right!", "बिल्कुल सही!") else note ?: if (given.isEmpty()) tr(lang, "Tap notes and coins to pay", "नोट और सिक्के दबाकर पैसे दो") else tr(lang, "Tap one to take it back", "वापस लेने के लिए उसी पर दबाओ")
    Text(t, Modifier.padding(vertical = 6.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleMedium.fit(t), textAlign = TextAlign.Center, color = if (note != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
    FlowRow(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (m in Shop.MONEY) Tile("₹$m", Color(SHOP_TONE), Color.White, enabled = !paid, label = tr(lang, "Give ₹$m", "₹$m दो")) { given = (given + m).sortedDescending(); note = null }
    }
    if (given.isNotEmpty() && !paid) BigButton("✅", tr(lang, "Pay", "पैसे दे दो"), {
        val off = Shop.off(b.price, given.sum(), hi)
        if (off == null) { note = null; vm.speaker.stop(); paid = true } else { note = off; slipped = true; sounds?.play(Sound.WRONG); vm.speaker.speak(SHOP_SPEECH, off, lang) }
    }, Modifier.padding(top = 6.dp), bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface)
}
