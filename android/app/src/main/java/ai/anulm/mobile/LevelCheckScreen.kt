package ai.anulm.mobile

import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private const val LEVEL_TONE = 0xFF00897B
private const val LEVEL_SPEECH = -41L

/** "गणित का स्तर": the short level check (LevelCheck.kt), one question at a time, read aloud; then the level found. */
@Composable
fun LevelCheckScreen(vm: ChatViewModel, kid: KidViewModel, act: KidActions) {
    val lang = vm.lang
    val ctx = LocalContext.current
    val items = remember { LevelCheck.load(ctx) }
    var s by remember { mutableStateOf(LevelCheck.start(kid.profile.classNo)) }
    var picked by remember { mutableStateOf<String?>(null) }
    val q = LevelCheck.next(items, s)
    val speaker = LocalReplay.current
    Column(Modifier.fillMaxSize()) {
        KidTopBar(tr(lang, "My maths level", "मेरा गणित का स्तर"), lang, onBack = { kid.back() }, emoji = "🎯")
        if (q == null) {
            val r = LevelCheck.result(items, s)
            LaunchedEffect(r) { kid.levelFound(r) }
            LevelResult(r, kid.profile.classNo, lang, onPlan = { act.askAnything(); vm.send(tr(lang, "Make my plan", "मेरा प्लान बनाओ")) }, onHome = { kid.go(Route.Home) })
            return@Column
        }
        val text = tr(lang, q.q, q.qHi)
        LaunchedEffect(q.id) { picked = null; speaker?.speak(LEVEL_SPEECH, text, lang) }
        LaunchedEffect(picked) { if (picked != null) { delay(1500); s = LevelCheck.answer(s, q, picked!!) } }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            LinearProgressIndicator(progress = { (s.asked.size / 8f).coerceAtMost(1f) }, Modifier.fillMaxWidth().padding(vertical = 8.dp).height(8.dp)
                .clip(RoundedCornerShape(50)), color = Color(LEVEL_TONE), trackColor = soft(LEVEL_TONE))
            val intro = tr(lang, "A few quick questions, so I can teach from where you are. It's not a test!",
                "कुछ छोटे सवाल, ताकि मैं वहीं से पढ़ाऊँ जहाँ तुम हो। यह परीक्षा नहीं है!")
            if (s.asked.isEmpty()) Text(intro, Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.bodyLarge.fit(intro),
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            // no shadow here: the soft colour is see-through and a shadow would show through it as a box
            Column(Modifier.fillMaxWidth().padding(vertical = 14.dp).clip(RoundedCornerShape(26.dp)).background(soft(LEVEL_TONE)).padding(22.dp)) {
                Text(text, style = MaterialTheme.typography.headlineMedium.fit(text), fontWeight = FontWeight.Bold, color = onSoft(LEVEL_TONE))
                ReplayButton(text, lang, tint = Color(LEVEL_TONE))
            }
            for (o in q.options) {
                val state = when { picked == null -> 0; o == q.answer -> 1; o == picked -> 2; else -> 0 }
                val border = when (state) { 1 -> Color(0xFF2E7D32); 2 -> Color(0xFFC62828); else -> MaterialTheme.colorScheme.outlineVariant }
                TapCard({ if (picked == null) picked = o }, Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    color = if (state == 1) soft(0xFF2E7D32) else MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(18.dp),
                    label = o + when (state) { 1 -> tr(lang, ", right", ", सही"); 2 -> tr(lang, ", not right", ", सही नहीं"); else -> "" }) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).border(2.dp, border, RoundedCornerShape(18.dp)).padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(o, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                        // a mark, not the border colour alone
                        if (state == 1) Text("✓", color = border, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        if (state == 2) Text("✗", color = border, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

@Composable
private fun LevelResult(r: LevelCheck.Result, classNo: Int, lang: String, onPlan: () -> Unit, onHome: () -> Unit) {
    val (skillHi, skillEn) = r.missedSkill?.split("|")?.let { parts -> parts[0] to parts.getOrElse(1) { parts[0] } } ?: (null to null)
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Anu(if (r.level >= classNo) AnuMood.CHEER else AnuMood.HELLO, Modifier.size(140.dp), lang)
        Spacer(Modifier.height(12.dp))
        val head = when {
            r.level >= classNo -> tr(lang, "You're right at your class level. Well done!", "तुम अपनी कक्षा के स्तर पर हो। शाबाश!")
            r.level < LevelCheck.MIN -> tr(lang, "Let's start from the very first steps.", "चलो बिल्कुल शुरुआत से पक्का करते हैं।")
            else -> tr(lang, "Your maths is like Class ${r.level} for now.", "अभी तुम्हारा गणित कक्षा ${r.level} जैसा है।")
        }
        Text(head, style = MaterialTheme.typography.headlineSmall.fit(head), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        if (skillHi != null) {
            val sub = tr(lang, "First we make $skillEn strong, then your class chapters.", "पहले $skillHi पक्का करेंगे, फिर कक्षा के अध्याय।")
            Text(sub, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyLarge.fit(sub), textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(24.dp))
        BigButton("🗓️", tr(lang, "Make my plan", "मेरा प्लान बनाओ"), onPlan, bg = Color(LEVEL_TONE), fg = Color.White)
        Spacer(Modifier.height(10.dp))
        BigButton("🏠", tr(lang, "Home", "होम"), onHome, bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface)
    }
}
