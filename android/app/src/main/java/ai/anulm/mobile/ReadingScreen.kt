package ai.anulm.mobile

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import android.Manifest
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * "पढ़ने की रफ़्तार" (ReadingMeter.kt): a Hindi story at the child's level, the mic, up to a minute of reading, then
 * words right per minute against the NIPUN Bharat target, the words heard differently, and the last few results.
 * The Hindi ear does the listening on the phone; the big model is not needed.
 */
@Composable
fun ReadingScreen(vm: ChatViewModel, kid: KidViewModel) {
    val lang = vm.lang
    val ctx = LocalContext.current
    val all = remember { ReadingMeter.load(ctx) }
    val classNo = kid.profile.classNo
    var level by remember { mutableIntStateOf(ReadingMeter.levelFor(classNo)) }
    var passage by remember { mutableStateOf(ReadingMeter.next(all, level, null)) }
    LaunchedEffect(Unit) { vm.meterPrepare() }
    DisposableEffect(Unit) { onDispose { if (vm.meterState == "listening") vm.meterStop(classNo) {}; vm.meterReset() } }
    // the Hindi ear is not observable state: look every half second until it is ready
    var tries by remember { mutableIntStateOf(0) }
    val ready by produceState(vm.meterEarReady, tries) { while (!value) { delay(500); value = vm.meterEarReady } }
    // the ear gave up (no download, or it would not load): a note with a retry instead of a wait for ever (UI C1)
    val failed by produceState(false, tries) { delay(1500); while (!vm.meterEarReady) { value = vm.meterEarFailed; delay(500) }; value = false }
    val onScored: (ReadingMeter.Score) -> Unit = { s -> kid.readingFinished(level, s) }
    val mic = rememberExplainedPermission(Manifest.permission.RECORD_AUDIO, lang, PermissionText.mic(lang)) {
        passage?.let { vm.meterStart(it.text, classNo, onScored) }
    }
    val score = vm.meterScore

    Column(Modifier.fillMaxSize()) {
        KidTopBar(tr(lang, "Reading speed", "पढ़ने की रफ़्तार"), lang, onBack = { kid.back() }, emoji = "⏱️",
            say = tr(lang, "Read the passage aloud. I will count the words you read right in a minute.", "कहानी ज़ोर से पढ़ो। मैं गिनूँगी कि एक मिनट में कितने शब्द सही पढ़े।"))
        if (score != null) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
            ResultView(score, kid, lang, classNo, onAgain = {
                vm.meterReset(); passage = ReadingMeter.next(all, level, passage?.id)
            }, onHome = { vm.meterReset(); kid.go(Route.Home) })
        } else {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Anu(if (vm.meterState == "hearing") AnuMood.THINK else AnuMood.HELLO, Modifier.size(72.dp), lang)
                    Spacer(Modifier.width(10.dp))
                    val how = when (vm.meterState) {
                        "listening" -> tr(lang, "Reading… tap \"Done reading\" when you finish.", "पढ़ते जाओ… खत्म हो तो \"बस, पढ़ लिया\" दबाओ।")
                        "hearing" -> tr(lang, "Listening to your reading…", "तुम्हारी पढ़ाई सुन रही हूँ…")
                        else -> tr(lang, "Tap the mic and read aloud, for a minute or the whole story.", "माइक दबाओ और ज़ोर से पढ़ो, एक मिनट तक या पूरी कहानी।")
                    }
                    Text(how, style = MaterialTheme.typography.titleMedium.fit(how), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                }
                if (vm.meterState == null) {
                    SectionTitle(tr(lang, "Level", "स्तर"))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (lv in 1..ReadingMeter.LEVELS) {
                            val on = lv == level
                            val t = tr(lang, "Class $lv", "कक्षा $lv") + if (lv == ReadingMeter.LEVELS) "+" else ""
                            TapCard({ level = lv; passage = ReadingMeter.next(all, lv, null) }, Modifier.weight(1f).semantics { selected = on },
                                color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow, shape = Corner.M, label = t) {
                                Box(Modifier.fillMaxWidth().heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                                    Text(t, style = MaterialTheme.typography.labelLarge.fit(t), fontWeight = FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                passage?.let { p ->
                    Column(Modifier.fillMaxWidth().clip(Corner.XL).background(soft(0xFF00897B)).padding(18.dp)) {
                        Text(p.title, style = MaterialTheme.typography.titleLarge.fit(p.title), fontWeight = FontWeight.Bold, color = onSoft(0xFF00897B))
                        Spacer(Modifier.height(8.dp))
                        Text(p.text, style = MaterialTheme.typography.titleLarge.copy(lineHeight = 40.sp, fontWeight = FontWeight.Normal).fit(p.text))
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            // the button and the clock stay at the bottom, the story scrolls above them
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(horizontal = 18.dp, vertical = 10.dp).navigationBarsPadding()) {
                if (vm.meterState == "listening") {
                    var secs by remember { mutableIntStateOf(0) }
                    LaunchedEffect(vm.meterStartedAt) { while (true) { secs = ((System.currentTimeMillis() - vm.meterStartedAt) / 1000).toInt(); delay(250) } }
                    val s = secs.coerceAtMost(60); val c = "%d:%02d / 1:00".format(s / 60, s % 60)   // 1:00 at the end, not 0:60
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(c, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(12.dp))
                        LinearProgressIndicator(progress = { secs / 60f }, Modifier.weight(1f).height(8.dp).clip(Corner.Pill))
                    }
                    Spacer(Modifier.height(8.dp))
                    BigButton("⏹️", tr(lang, "Done reading", "बस, पढ़ लिया"), { vm.meterStop(classNo, onScored) }, bg = soft(0xFFE53935), fg = onSoft(0xFFE53935))
                } else if (vm.meterState == null) {
                    if (passage == null) Text(tr(lang, "No story for this level yet. Pick another level.", "इस स्तर की कहानी अभी नहीं है। कोई और स्तर चुनो।"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)   // no button that does nothing
                    else if (ready) BigButton("🎤", tr(lang, "Start reading", "पढ़ना शुरू करो"), { mic() }, bg = Color(0xFF00796B), fg = Color.White)
                    else if (failed) Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(tr(lang, "The Hindi ear could not be got ready on this phone. It needs the internet once to download (about 140 MB).",
                            "हिंदी कान इस फ़ोन पर तैयार नहीं हो पाया। पहली बार इसे डाउनलोड करने के लिए इंटरनेट चाहिए (लगभग 140 MB)।"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(10.dp))
                        BigButton("🔄", tr(lang, "Try again", "फिर कोशिश करो"), { vm.meterPrepare(); tries++ })
                    }
                    else SlowWait(tr(lang, "Getting the Hindi ear ready…", "हिंदी कान तैयार हो रहा है…"), lang, 10, Modifier.fillMaxWidth())   // A22
                }
                vm.meterNote?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 10.dp)) }
            }
        }
    }
}

@Composable
private fun ResultView(s: ReadingMeter.Score, kid: KidViewModel, lang: String, classNo: Int, onAgain: () -> Unit, onHome: () -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Anu(when (s.band) { ReadingMeter.Band.MET -> AnuMood.CHEER; ReadingMeter.Band.GROWING -> AnuMood.HELLO; ReadingMeter.Band.START -> AnuMood.OOPS },
            Modifier.size(120.dp), lang)
        Text("${s.wcpm}", style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
        Text(tr(lang, "correct words per minute", "सही शब्द प्रति मिनट"), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        val msg = when (s.band) {
            ReadingMeter.Band.MET -> tr(lang, "Well done! Target reached.", "शाबाश! लक्ष्य पूरा।")
            ReadingMeter.Band.GROWING -> tr(lang, "Good! A little practice and you'll reach the target.", "अच्छा! थोड़े अभ्यास से लक्ष्य तक पहुँच ${kid.profile.g("जाओगे", "जाओगी")}।"   /* C57 */)
            ReadingMeter.Band.START -> tr(lang, "Read one story aloud every day: your speed will grow.", "रोज़ एक कहानी ज़ोर से पढ़ो: रफ़्तार बढ़ेगी।")
        }
        Text(msg, style = MaterialTheme.typography.titleMedium.fit(msg), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        s.target?.let { t ->
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(progress = { (s.wcpm / t.toFloat()).coerceIn(0f, 1f) }, Modifier.fillMaxWidth().height(10.dp).clip(Corner.Pill),
                color = if (s.band == ReadingMeter.Band.MET) Color(0xFF2E7D32) else MaterialTheme.colorScheme.primary)
            // C38: from class 4 up the target is NIPUN's "by class 3", not "class 3" (a class 6 child is not told they are in class 3)
            val g = if (classNo <= 3) tr(lang, "Class $classNo target (NIPUN Bharat): $t a minute", "कक्षा $classNo का लक्ष्य (निपुण भारत): $t प्रति मिनट")
                    else tr(lang, "NIPUN Bharat target (by class 3): $t a minute", "निपुण भारत लक्ष्य (कक्षा 3 तक): $t प्रति मिनट")
            Text(g, style = MaterialTheme.typography.bodyMedium.fit(g), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        }
        Spacer(Modifier.height(14.dp))
        val acc = tr(lang, "${s.right} of ${s.reached} words right (${s.accuracy}%) in ${s.seconds.toInt()} s",
            "${s.reached} में से ${s.right} शब्द ठीक (${s.accuracy}%), ${s.seconds.toInt()} सेकंड में")
        Text(acc, style = MaterialTheme.typography.bodyLarge.fit(acc))
    }
    // the words as heard: different ones marked, so the child sees which to practise
    val changed = Color(0xFFE65100)
    Column(Modifier.fillMaxWidth().padding(top = 12.dp).clip(Corner.L).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(16.dp)) {
        val text = buildAnnotatedString {
            s.words.forEachIndexed { i, w ->
                val shown = s.shown[i]
                if (w.mark == ReadAloud.Mark.RIGHT) append(shown)
                else withStyle(SpanStyle(color = changed, fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline)) { append(shown) }
                append(" ")
            }
        }
        Text(text, style = MaterialTheme.typography.titleMedium.copy(lineHeight = 32.sp))
        Spacer(Modifier.height(6.dp))
        val note = tr(lang, "Underlined: heard differently, practise these. The phone's ear also slips, so this is a guide, not a mark.",
            "रेखा वाले शब्द अलग सुनाई दिए, इनका अभ्यास करो। फ़ोन का कान भी कभी चूकता है, इसलिए यह अंदाज़ा है, अंक नहीं।")
        Text(note, style = MaterialTheme.typography.bodySmall.fit(note), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    // the last results, as bars
    val log = remember(kid.readingVersion) { kid.reading.all().takeLast(6) }
    if (log.size > 1) {
        SectionTitle(tr(lang, "Your last readings", "पिछली पढ़ाई"))
        val top = log.maxOf { it.wcpm }.coerceAtLeast(1)
        val loc = if (lang == "hi") java.util.Locale("hi") else java.util.Locale.ENGLISH
        val fmt = java.time.format.DateTimeFormatter.ofPattern("d MMM", loc)
        val dates = log.map { java.time.LocalDate.ofEpochDay(it.day).format(fmt) }
        val said = log.indices.joinToString(", ") { i -> tr(lang, "${dates[i]}: ${log[i].wcpm} words a minute", "${dates[i]}: ${log[i].wcpm} शब्द प्रति मिनट") }
        Row(Modifier.fillMaxWidth().height(140.dp).clearAndSetSemantics { contentDescription = said },
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
            log.forEachIndexed { i, e -> Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                Text("${e.wcpm}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Box(Modifier.fillMaxWidth().weight(1f, fill = false).fillMaxHeight(0.75f * e.wcpm / top + 0.05f).clip(Corner.XS).background(Color(0xFF00897B)))
                Text(dates[i], style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            } }
        }
    }
    Spacer(Modifier.height(16.dp))
    // reading slowly: the step that is hard first (ReadBasics.kt)
    if (s.band == ReadingMeter.Band.START) { BigButton("📖", tr(lang, "Learn to read Hindi", "हिंदी पढ़ना सीखो"), { kid.go(Route.ReadBasics()) }, bg = Color(0xFF00695C), fg = Color.White,
        sub = tr(lang, "Letters, vowel signs, words, sentences", "अक्षर, मात्रा, शब्द, वाक्य")); Spacer(Modifier.height(10.dp)) }
    BigButton("🔁", tr(lang, "Read the next story", "अगली कहानी पढ़ो"), onAgain, bg = Color(0xFF00897B), fg = Color.White)
    Spacer(Modifier.height(10.dp))
    BigButton("🏠", tr(lang, "Home", "होम"), onHome, bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface)
    Spacer(Modifier.height(24.dp))
    Spacer(Modifier.navigationBarsPadding())
}
