package ai.anulm.mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * "भाषा सीखो" (the भाषा tab): English for Hindi speakers, offline. Words by topic with a quiz and the word of the
 * day (Words.kt, no model needed), then speaking: listen and repeat, say a Hindi sentence in English, and
 * role-play conversations where the app speaks and the microphone opens by itself (SpeakEnglish.kt, in the chat
 * screen, where the voice turns happen).
 */
@Composable
fun EnglishScreen(vm: ChatViewModel, kid: KidViewModel) {
    val lang = vm.lang
    val blue = 0xFF1E88E5
    fun open(go: () -> Unit) { if (!vm.busy) { vm.closeDemo(); vm.closeScope(); vm.clear() }; kid.go(Route.Chat); go() }
    val ls = androidx.compose.foundation.lazy.rememberLazyListState()
    // B85: the tab roots share one bar (the tab's icon and name, "read again", no back arrow), as जाँचो and मेरा do;
    // the blue banner is now a card under it
    Column(Modifier.fillMaxSize()) {
    KidTopBar(tr(lang, "Speak", "बोलो"), lang, onBack = null, icon = Icons.Rounded.RecordVoiceOver,
        say = tr(lang, "Speak. Learn a new word every day, and practise English by speaking: listen and say, Hindi to English, or talk.",
            "बोलो। रोज़ नए शब्द सीखो, और बोलकर English का अभ्यास करो: सुनो और बोलो, हिंदी से English, या बातचीत।"))
    LazyColumn(Modifier.fillMaxWidth().weight(1f), state = ls, contentPadding = PaddingValues(bottom = 28.dp)) {
        item {
            Box(Modifier.padding(horizontal = 18.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF1565C0), Color(0xFF00897B))))) {
                Column(Modifier.padding(start = 8.dp, end = 20.dp, bottom = 20.dp)) {
                    Spacer(Modifier.height(18.dp))
                    Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("🗣️", fontSize = 40.sp, modifier = Modifier.clearAndSetSemantics {})
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(tr(lang, "Learn English", "भाषा सीखो · English"), style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold, color = Color.White)
                            Text(tr(lang, "By speaking · free · works offline", "बोलकर · मुफ़्त · बिना इंटरनेट"),
                                style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f))
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    val done = vm.speakDone
                    // nothing yet: an invitation, not "0 sentences"
                    val line = if (done == 0) tr(lang, "Say your first sentence today! 🎤", "आज पहला वाक्य बोलकर देखो! 🎤")
                        else tr(lang, "$done ${if (done == 1) "sentence" else "sentences"} said right so far ⭐", "अब तक $done वाक्य सही बोले ⭐")
                    Text(line, Modifier.padding(start = 12.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.2f))
                        .padding(horizontal = 14.dp, vertical = 6.dp), color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        item { SectionTitle(tr(lang, "Words", "शब्द"), Modifier.padding(horizontal = 18.dp)) }
        item { WordsEntry(lang, kid, Modifier.padding(horizontal = 18.dp)) }
        item { SectionTitle(tr(lang, "Speak", "बोलकर अभ्यास"), Modifier.padding(horizontal = 18.dp)) }
        item {
            Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Mode("🔊", tr(lang, "Listen and say", "सुनो और बोलो"), tr(lang, "Hear a sentence, say it after the phone", "फ़ोन से वाक्य सुनो, फिर वैसे ही बोलो"), blue) {
                    open { vm.speakPractice("repeat") } }
                Mode("🔁", tr(lang, "Hindi to English", "हिंदी से English"), tr(lang, "See it in Hindi, say it in English", "हिंदी में पढ़ो, English में बोलो"), 0xFF7C4DFF) {
                    open { vm.speakPractice("translate") } }
                Mode("💬", tr(lang, "Talk (free-style)", "बातचीत (फ़्री-स्टाइल)"), tr(lang, "The phone talks to you; answer in your own words", "फ़ोन तुमसे बात करेगा, अपने शब्दों में जवाब दो"), 0xFF00A884) {
                    open { vm.startTalk() } }
            }
        }
        if (vm.talkScenes.isNotEmpty()) item { SectionTitle(tr(lang, "Conversations", "बातचीत चुनो"), Modifier.padding(horizontal = 18.dp)) }
        item {
            Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (row in vm.talkScenes.chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (sc in row) TapCard({ open { vm.startTalk(sc.id) } }, Modifier.weight(1f), color = soft(0xFF00A884),
                        shape = RoundedCornerShape(20.dp), label = tr(lang, sc.title, sc.titleHi)) {
                        Column(Modifier.fillMaxWidth().heightIn(min = 96.dp).padding(14.dp)) {
                            Text(sc.emoji, fontSize = 28.sp)
                            Spacer(Modifier.height(6.dp))
                            // the UI's language on top; the other one below as the helper line
                            val (top, under) = if (lang == "hi") sc.titleHi to sc.title else sc.title to sc.titleHi
                            Text(top, style = MaterialTheme.typography.titleSmall.fit(top), fontWeight = FontWeight.Bold)
                            Text(under, style = MaterialTheme.typography.bodySmall.fit(under), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        item {
            val how = tr(lang, "How it works: tap a practice; the phone speaks, then the microphone opens by itself. Speak, and you get tips in Hindi. Nothing leaves the phone.",
                "कैसे चलता है: कोई अभ्यास दबाओ। फ़ोन बोलेगा, फिर माइक अपने-आप खुलेगा। तुम बोलो, सुझाव हिंदी में मिलेंगे। कुछ भी फ़ोन से बाहर नहीं जाता।")
            Text(how, Modifier.padding(horizontal = 22.dp, vertical = 18.dp), style = MaterialTheme.typography.bodyMedium.fit(how), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item { Spacer(Modifier.navigationBarsPadding()) }
    }
    }
}

@Composable
private fun Mode(emoji: String, title: String, sub: String, tone: Long, onClick: () -> Unit) {
    TapCard(onClick, Modifier.fillMaxWidth(), color = soft(tone), shape = RoundedCornerShape(22.dp), label = title) {
        Row(Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(Color(tone)), contentAlignment = Alignment.Center) {
                Text(emoji, fontSize = 26.sp)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium.fit(title), fontWeight = FontWeight.Bold, color = onSoft(tone))
                Text(sub, style = MaterialTheme.typography.bodySmall.fit(sub), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Rounded.PlayArrow, null, tint = Color(tone), modifier = Modifier.size(30.dp))
        }
    }
}

/** The word of the day (tap to hear it) and the way into "शब्द सीखो" with the stars so far. */
@Composable
private fun WordsEntry(lang: String, kid: KidViewModel, modifier: Modifier) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val topics = androidx.compose.runtime.remember { Words.load(ctx) }
    val today = androidx.compose.runtime.remember(topics) { Words.ofTheDay(topics) }
    val speaker = LocalReplay.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (today != null) TapCard({ speaker?.speak(-32L, today.en + ". " + today.exEn, "en") }, Modifier.fillMaxWidth(), color = soft(0xFFFFB627),
            shape = RoundedCornerShape(22.dp), label = tr(lang, "Word of the day: ${today.en}. Tap to hear it.", "आज का शब्द: ${today.en}। छूकर सुनो।")) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr(lang, "Word of the day", "आज का शब्द"), style = MaterialTheme.typography.labelLarge, color = onSoft(0xFFB37800))
                    Text("${today.en} = ${today.hi}", style = MaterialTheme.typography.headlineSmall.fit(today.hi), fontWeight = FontWeight.Bold)
                    Text(today.exEn, style = MaterialTheme.typography.bodyMedium)
                    Text(today.exHi, style = MaterialTheme.typography.bodySmall.fit(today.exHi), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                // B105: a real speaker icon in a circle, not only an emoji
                Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, Modifier.size(48.dp).background(onSoft(0xFFB37800), CircleShape).padding(11.dp),
                    tint = MaterialTheme.colorScheme.surface)
            }
        }
        val got = kid.words.total(topics)
        Mode("🔤", tr(lang, "Learn words", "शब्द सीखो"),
            tr(lang, "${topics.size} topics · ${topics.sumOf { it.words.size }} words · $got stars", "${topics.size} टॉपिक · ${topics.sumOf { it.words.size }} शब्द · $got सितारे"),
            0xFF7C4DFF) { kid.go(Route.Words()) }
        val last = kid.reading.last()
        Mode("⏱️", tr(lang, "Reading speed", "पढ़ने की रफ़्तार"),
            last?.let { tr(lang, "Last time: ${it.wcpm} words a minute", "पिछली बार: ${it.wcpm} शब्द प्रति मिनट") }
                ?: tr(lang, "Read a Hindi story for a minute", "एक मिनट हिंदी कहानी पढ़ो"),
            0xFF00897B) { kid.go(Route.Reading) }
    }
}
