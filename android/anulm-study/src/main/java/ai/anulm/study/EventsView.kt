package ai.anulm.study

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

/** The events stored on this phone, newest first and grouped by day, in words a parent reads, with "Delete all" and,
 *  when the app gives [onShare], "Share" (for example to send the log to the team after a problem). */
@Composable
fun EventsView(file: FileEventSink, lang: String, onClose: () -> Unit, modifier: Modifier = Modifier, onShare: (() -> Unit)? = null) {
    val scope = rememberCoroutineScope()
    var events by remember { mutableStateOf<List<Event>>(emptyList()) }
    val day = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }
    val time = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }
    fun t(en: String, hi: String) = if (lang == "hi") hi else en
    BackHandler(onBack = onClose)
    LaunchedEffect(file) { events = withContext(Dispatchers.IO) { file.recent() } }
    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(Modifier.safeDrawingPadding(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                TextButton(onClose, contentPadding = PaddingValues(0.dp)) { Text(t("‹ Back", "‹ पीछे")) }
                Text(t("Activity on this phone", "इस फ़ोन की गतिविधि"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(t("Stays on the phone. Questions and answers are not recorded.", "फ़ोन में ही रहती है। सवाल और जवाब दर्ज नहीं होते।"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
                if (events.isEmpty()) Text(t("Nothing recorded yet.", "अभी कुछ दर्ज नहीं है।"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onShare != null) OutlinedButton(onShare) { Text(t("Share", "भेजें")) }
                    OutlinedButton({ scope.launch { withContext(Dispatchers.IO) { file.clear() }; events = emptyList() } }) {
                        Text(t("Delete all", "सब मिटाएँ"))
                    }
                }
            }
            events.groupBy { day.format(Date(it.timeMs)) }.forEach { (d, list) ->
                item(key = "day-$d") {
                    Text(d, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
                }
                items(list) { e ->
                    val (emoji, what) = describe(e.type, ::t)
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(emoji, fontSize = 22.sp, modifier = Modifier.width(36.dp))
                            Column(Modifier.weight(1f)) {
                                Text(what, fontWeight = FontWeight.SemiBold)
                                val more = details(e.details, ::t)
                                if (more.isNotEmpty()) Text(more, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(time.format(Date(e.timeMs)), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

private fun describe(type: EventType, t: (String, String) -> String): Pair<String, String> = when (type) {
    EventType.CLASS_CHOSEN -> "🎒" to t("Class chosen", "कक्षा चुनी")
    EventType.CLASS_CHANGED -> "🔁" to t("Class changed", "कक्षा बदली")
    EventType.PACK_LOADED -> "📚" to t("Subjects loaded", "विषय खुले")
    EventType.LESSON_OPENED -> "📖" to t("Lesson opened", "पाठ खोला")
    EventType.LESSON_FINISHED -> "🏁" to t("Lesson finished", "पाठ पूरा किया")
    EventType.QUESTION_ASKED -> "❓" to t("Question asked", "सवाल पूछा")
    EventType.ANSWER_SHOWN -> "💡" to t("Answer shown", "जवाब दिखा")
    EventType.VOICE_USED -> "🎤" to t("Voice used", "आवाज़ से बात")
    EventType.MODEL_LOADED -> "🧠" to t("Tutor ready", "ट्यूटर तैयार")
    EventType.SAFETY -> "🛡️" to t("Unsafe question stopped", "असुरक्षित सवाल रोका")
    EventType.ERROR -> "⚠️" to t("Something failed", "कुछ नहीं चला")
    EventType.CRASH -> "💥" to t("App closed suddenly", "ऐप अचानक बंद हुआ")
}

private fun details(d: Map<EventKey, String>, t: (String, String) -> String): String = d.entries.joinToString(" · ") { (k, v) ->
    when (k) {
        EventKey.CLASS_ID -> t("Class $v", "कक्षा $v")
        EventKey.DURATION_MS -> v.toLongOrNull()?.let { if (it < 1000) "$it ms" else "%.1f s".format(java.util.Locale.ROOT, it / 1000.0) } ?: v
        EventKey.LENGTH -> t("$v letters", "$v अक्षर")
        EventKey.SIZE_MB -> "$v MB"
        EventKey.STARS -> "⭐ $v"
        else -> v
    }
}
