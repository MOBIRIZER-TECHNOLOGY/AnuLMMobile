package ai.anulm.mobile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

const val COPYWORK_TONE = 0xFF2E7D32
private const val COPY_SPEECH = -45L

/** "कॉपी में हल करो" (CopyWork.kt): the sums to write down, a photo of the page, then each sum with its mark. */
@Composable
fun CopyWorkScreen(vm: ChatViewModel, kid: KidViewModel) {
    val lang = vm.lang; val hi = lang == "hi"
    var asks by remember { mutableStateOf(kid.copyAsks()) }
    var result by remember { mutableStateOf<List<CopyWork.Line>?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    fun check(u: Uri, delete: Boolean) { note = null
        vm.checkCopyWork(u, asks, delete) { seen, why -> val lines = seen?.let { CopyWork.merge(result, it) }; result = lines ?: result; note = why
            if (lines != null) { kid.copyWorkDone(lines); vm.speaker.speak(COPY_SPEECH, head(lines, hi), lang) } } }
    val takePhoto = rememberPhotoTaker(lang, onNote = { note = it }) { u, delete -> check(u, delete) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u: Uri? -> if (u != null) check(u, false) }
    LaunchedEffect(vm.workPhoto) { vm.workPhoto?.let { vm.workPhoto = null; check(Uri.fromFile(it), false) } }
    val how = tr(lang, "Write these in your notebook and solve them. Write each sum in full, like ${asks.first()} = …, with a little space between them.", "इन्हें कॉपी में लिखकर हल करो। हर सवाल पूरा लिखो, जैसे ${asks.first()} = …, और बीच में थोड़ी जगह छोड़ो।")
    Column(Modifier.fillMaxSize()) {
        KidTopBar(tr(lang, "Solve in your notebook", "कॉपी में हल करो"), lang, onBack = { vm.speaker.stop(); kid.back() }, emoji = "📝", say = result?.let { head(it, hi) } ?: how)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            val top = result?.let { head(it, hi) } ?: how
            Text(top, Modifier.padding(vertical = 10.dp), style = (if (result == null) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.titleLarge).fit(top), fontWeight = if (result == null) null else FontWeight.Bold)
            asks.forEachIndexed { i, a -> AskRow(i + 1, a, result?.get(i), lang) }
            Spacer(Modifier.height(12.dp))
        }
        Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(horizontal = 20.dp, vertical = 10.dp).navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            note?.let { Text(it, Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.bodyLarge.fit(it), color = MaterialTheme.colorScheme.error) }
            val done = result?.all { it.mark == CopyCheck.Mark.RIGHT } == true
            if (vm.busy) Text(tr(lang, "Reading your page…", "तुम्हारा पन्ना पढ़ रही हूँ…"), style = MaterialTheme.typography.titleMedium)
            else if (!done) {
                BigButton("📷", if (result == null) tr(lang, "Done? Check with a photo", "हल कर लिया? फ़ोटो से जाँचो") else tr(lang, "Photo again", "फिर से फ़ोटो लो"), { takePhoto() }, bg = Color(COPYWORK_TONE), fg = Color.White)
                TextButton({ picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text(tr(lang, "Choose from the gallery", "गैलरी से चुनो")) }
            }
            if (!vm.busy && (done || result == null)) TextButton({ asks = kid.copyAsks(fresh = true); result = null; note = null }) { Text(tr(lang, "Give me new sums", "नए सवाल दो"), fontWeight = if (done) FontWeight.Bold else null) }
        }
    }
}

private fun head(r: List<CopyWork.Line>, hi: Boolean): String {
    val right = r.count { it.mark == CopyCheck.Mark.RIGHT }; val unread = r.count { it.mark == CopyCheck.Mark.UNCLEAR }; val n = r.size - unread
    val all = if (n == 0) (if (hi) "ये सवाल पन्ने पर साफ़ नहीं मिले। पास से, रोशनी में फिर से फ़ोटो लो।" else "I could not find these sums clearly on the page. Take the photo closer, in good light.")
        else if (right == n) (if (hi) "शाबाश! $right सवाल सही हैं।" else "Well done! $right right.") else if (hi) "अच्छी कोशिश! $n में से $right सही।" else "Good try! $right of $n right."
    return if (n == 0 || unread == 0) all else "$all " + (if (hi) (if (unread == 1) "1 साफ़ नहीं पढ़ा गया, उसे खुद जाँच लो।" else "$unread साफ़ नहीं पढ़े गए, उन्हें खुद जाँच लो।")
        else "$unread not read clearly: check ${if (unread == 1) "it" else "them"} yourself.")
}

@Composable
private fun AskRow(no: Int, ask: String, line: CopyWork.Line?, lang: String) {
    val tone = when (line?.mark) { null -> null; CopyCheck.Mark.RIGHT -> 0xFF2E7D32; CopyCheck.Mark.WRONG -> 0xFFC62828; else -> 0xFF546E7A }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(Corner.L).background(tone?.let { soft(it) } ?: MaterialTheme.colorScheme.surfaceContainerLow).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("$no.", Modifier.width(36.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(line?.sum?.text ?: "$ask =", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            val under = when { line == null || line.mark == CopyCheck.Mark.RIGHT -> null; line.mark == CopyCheck.Mark.WRONG -> CopySums.hint(line.sum?.slip, lang == "hi")
                line.sum == null -> tr(lang, "Not found on the page", "पन्ने पर नहीं मिला"); else -> tr(lang, "Not read clearly, check it yourself", "साफ़ नहीं पढ़ा गया, खुद जाँच लो") }
            if (under != null) Text(under, style = MaterialTheme.typography.bodyMedium.fit(under))
        }
        if (line != null) Text(when (line.mark) { CopyCheck.Mark.RIGHT -> "✅"; CopyCheck.Mark.WRONG -> "❌"; else -> "❔" }, fontSize = Glyph.L)
    }
}
