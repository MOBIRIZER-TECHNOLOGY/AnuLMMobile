package ai.anulm.study

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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

/** The events stored on this phone, newest first, with a button that deletes them. [lang] is "hi" or "en". */
@Composable
fun EventsView(file: FileEventSink, lang: String, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var events by remember { mutableStateOf<List<Event>>(emptyList()) }
    val time = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM) }
    fun t(en: String, hi: String) = if (lang == "hi") hi else en
    BackHandler(onBack = onClose)
    LaunchedEffect(file) { events = withContext(Dispatchers.IO) { file.recent() } }
    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(Modifier.safeDrawingPadding(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text(t("Activity on this phone", "इस फ़ोन की गतिविधि"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(t("Stays on the phone. Questions and answers are not recorded.", "फ़ोन में ही रहती है। सवाल और जवाब दर्ज नहीं होते।"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row {
                    TextButton(onClose) { Text(t("Close", "बंद करें")) }
                    TextButton({ scope.launch { withContext(Dispatchers.IO) { file.clear() }; events = emptyList() } }) { Text(t("Delete all", "सब मिटाएँ")) }
                }
                if (events.isEmpty()) Text(t("Nothing recorded yet.", "अभी कुछ दर्ज नहीं है।"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(events) { e ->
                Column {
                    Text("${time.format(Date(e.timeMs))}  ${e.type.name}", fontWeight = FontWeight.SemiBold)
                    if (e.details.isNotEmpty()) Text(e.details.entries.joinToString("  ") { "${it.key.name.lowercase()}=${it.value}" },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
