package ai.anulm.mobile

import android.app.ActivityManager
import android.content.Context
import android.os.StatFs
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * The test app's Models screen (Pawan, 24 Dec 2026): for AnuLM and Gemma, is the file here; Download checks the phone's free
 * space and memory first; then switch between them (one loaded at a time) and try a question or a tool call, with the times.
 * Everything goes through [TextModel], so the screen does not know which model it runs.
 */
object ModelPlayground {
    data class Spec(val id: String, val title: String, val sizeMb: Long, val ramMb: Long, val url: String)

    /** Gemma: Google's E2B build is 2,482 MB and peaks near 1.7 GB on a phone CPU (LiteRT-LM's page). [GEMMA_URL] stays empty
     *  until our fine-tuned file passes its tests and the GPU PC session puts it on Hugging Face; until then it comes by cable. */
    const val GEMMA_URL = ""
    fun specs(ctx: Context): List<Spec> = listOf(
        Spec(TextModels.ANULM, "AnuLM", runCatching { ModelStore.manifest(ctx).totalBytes shr 20 }.getOrDefault(900L), 1200, "app"),
        Spec(TextModels.GEMMA, "Gemma", 2482, 1700, GEMMA_URL))

    data class Check(val ok: Boolean, val freeMb: Long, val totalRamMb: Long, val availRamMb: Long, val why: String)

    /** Room for the file with 300 MB to spare, and a phone with the memory to run it (total RAM at least twice what the model
     *  needs, since Android and other apps keep the rest). Available memory right now is shown, not required. */
    fun check(ctx: Context, s: Spec, hi: Boolean): Check {
        val free = StatFs(ctx.getExternalFilesDir(null)!!.path).availableBytes shr 20
        val mi = ActivityManager.MemoryInfo().also { (ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(it) }
        val total = mi.totalMem shr 20
        val avail = mi.availMem shr 20
        val why = when {
            free < s.sizeMb + 300 -> if (hi) "जगह कम है: ${s.sizeMb + 300} MB चाहिए, $free MB खाली है।" else "Not enough space: ${s.sizeMb + 300} MB needed, $free MB free."
            total < s.ramMb * 2 -> if (hi) "इस फ़ोन की मेमोरी कम है: कुल $total MB, इस मॉडल को करीब ${s.ramMb} MB चाहिए।"
                else "This phone's memory is too small: $total MB in all, the model needs about ${s.ramMb} MB."
            else -> ""
        }
        return Check(why.isEmpty(), free, total, avail, why)
    }

    private val worker = Executors.newSingleThreadExecutor()
    @Volatile var loaded: TextModel? = null
    @Volatile var loadedId: String? = null

    /** Closes the model in use and loads [id]; [done] gets a line to show. */
    fun use(ctx: Context, id: String, done: (String) -> Unit) = worker.execute {
        loaded?.close(); loaded = null; loadedId = null
        val t0 = System.currentTimeMillis()
        val line = try {
            loaded = TextModels.open(ctx, id); loadedId = id
            "${loaded!!.name}: loaded in ${(System.currentTimeMillis() - t0) / 100 / 10.0} s · memory ${android.os.Debug.getPss() / 1024} MB"
        } catch (e: Throwable) { "$id did not load: ${e.javaClass.simpleName}: ${e.message}" }
        done(line)
    }

    /** Closes the model tried here (the chat's model is about to load: one at a time on a 4 GB phone). */
    fun free() = worker.execute { loaded?.close(); loaded = null; loadedId = null }

    /** A question ([tool] false) or a tool call through the loaded model; [done] gets the reply and its times. */
    fun ask(q: String, lang: String, tool: Boolean, done: (String) -> Unit) = worker.execute {
        val m = loaded ?: return@execute done("No model loaded.")
        val line = try {
            val r = if (tool) m.toolText(q) else m.answer(q, lang, 160)
            val call = if (tool) "\n→ " + (ToolCall.call(r.text, q)?.let { "${it.first} ${it.second}" } ?: "not a call") else ""
            "${r.text}$call\n\nfirst word ${r.firstMs} ms · ${r.tokens} tokens · ${"%.1f".format(r.tokPerSec)} tok/s · " +
                "all ${r.totalMs} ms · memory ${android.os.Debug.getPss() / 1024} MB"
        } catch (e: Throwable) { "Failed: ${e.javaClass.simpleName}: ${e.message}" }
        done(line)
    }

    /** A plain resumable download to [to] (a .part file renamed when whole). */
    fun download(url: String, to: File, progress: (Long, Long) -> Unit) {
        val part = File(to.path + ".part")
        val c = URL(url).openConnection() as HttpURLConnection
        if (part.length() > 0) c.setRequestProperty("Range", "bytes=${part.length()}-")
        c.connect()
        val append = c.responseCode == 206
        if (c.responseCode !in listOf(200, 206)) error("HTTP ${c.responseCode}")
        val total = (if (append) part.length() else 0L) + c.contentLengthLong
        var done = if (append) part.length() else 0L
        c.inputStream.use { inp -> java.io.FileOutputStream(part, append).use { out ->
            val buf = ByteArray(1 shl 16)
            while (true) { val n = inp.read(buf); if (n < 0) break; out.write(buf, 0, n); done += n; progress(done, total) }
        } }
        if (total > 0 && done < total) error("incomplete")
        if (!part.renameTo(to)) error("could not rename")
    }
}

@Composable
fun ModelsScreen(vm: ChatViewModel, kid: KidViewModel) {
    val lang = vm.lang
    val hi = lang == "hi"
    val ctx = LocalContext.current
    var status by remember { mutableStateOf(ModelPlayground.loadedId?.let { "${ModelPlayground.loaded?.name} loaded" } ?: "") }
    var note by remember { mutableStateOf(mapOf<String, String>()) }
    var q by remember { mutableStateOf(if (hi) "पौधे भोजन कैसे बनाते हैं?" else "How do plants make food?") }
    var reply by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var tick by remember { mutableStateOf(0) }
    var chat by remember { mutableStateOf(TextModels.chat(ctx)) }
    var gpu by remember { mutableStateOf(TextModels.gemmaGpu(ctx)) }
    val main = android.os.Handler(android.os.Looper.getMainLooper())
    fun onMain(f: () -> Unit) { main.post(f) }

    Column(Modifier.fillMaxSize()) {
        KidTopBar(tr(lang, "Models", "मॉडल"), lang, onBack = { kid.back() }, emoji = "🧪")
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
            ModelPlayground.specs(ctx).forEach { s ->
                val file = remember(tick) { TextModels.file(ctx, s.id) }
                val built = s.id != TextModels.GEMMA || TextModels.gemmaBuilt
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(ModelPlayground.loadedId == s.id, onClick = null)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.title, style = MaterialTheme.typography.titleLarge)
                        Text(when {
                            !built -> tr(lang, "Not in this build (the Gemma test app has it).", "इस build में नहीं (Gemma टेस्ट ऐप में है)।")
                            file != null -> tr(lang, "On the phone · ${file.length() shr 20} MB", "फ़ोन पर है · ${file.length() shr 20} MB")
                            else -> tr(lang, "Not on the phone · about ${s.sizeMb} MB", "फ़ोन पर नहीं · करीब ${s.sizeMb} MB")
                        }, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Row {
                    if (built && file == null) OutlinedButton({
                        val c = ModelPlayground.check(ctx, s, hi)
                        val room = "${c.freeMb} MB free · RAM ${c.totalRamMb} MB (${c.availRamMb} MB available now)"
                        note = note + (s.id to when {
                            !c.ok -> c.why + "\n" + room
                            s.id == TextModels.ANULM -> { vm.startDownload(); tr(lang, "Downloading in the app (the chat screen shows how far).", "ऐप में डाउनलोड हो रहा है (चैट screen पर कितना हुआ दिखेगा)।") + "\n" + room }
                            s.url.isEmpty() -> tr(lang, "Not on Hugging Face yet. Copy it by cable:\nadb push gemma.litertlm ${TextModels.gemmaFile(ctx).path}",
                                "अभी Hugging Face पर नहीं है। cable से डालें:\nadb push gemma.litertlm ${TextModels.gemmaFile(ctx).path}") + "\n" + room
                            else -> { Thread {
                                val r = runCatching { ModelPlayground.download(s.url, TextModels.gemmaFile(ctx)) { d, t ->
                                    if (d % (32L shl 20) < (1 shl 16)) onMain { note = note + (s.id to "${d shr 20} / ${t shr 20} MB") } } }
                                onMain { note = note + (s.id to (r.exceptionOrNull()?.let { "Download stopped: ${it.message}" } ?: "Downloaded.")); tick++ }
                            }.start(); "…" }
                        })
                    }) { Text(tr(lang, "Download", "डाउनलोड")) }
                    if (built && file != null) Button({
                        busy = true; status = tr(lang, "Loading ${s.title}…", "${s.title} लोड हो रहा है…")
                        ModelPlayground.use(ctx, s.id) { onMain { status = it; busy = false } }
                    }, enabled = !busy && ModelPlayground.loadedId != s.id) { Text(tr(lang, "Use ${s.title}", "${s.title} चलाओ")) }
                }
                note[s.id]?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            if (TextModels.gemmaBuilt) {
                Spacer(Modifier.height(20.dp))
                Text(tr(lang, "The chat answers with", "चैट किससे जवाब दे"), style = MaterialTheme.typography.titleMedium)
                listOf(TextModels.ANULM to "AnuLM", TextModels.GEMMA to "Gemma").forEach { (id, title) ->
                    val there = TextModels.file(ctx, id) != null
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(chat == id, enabled = there && !busy, onClick = {
                            TextModels.setChat(ctx, id); chat = TextModels.chat(ctx)
                            ModelPlayground.free(); status = ""; vm.reloadModel()
                        })
                        Text(title + if (there) "" else tr(lang, " (not on the phone)", " (फ़ोन पर नहीं)"))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(gpu, enabled = !busy, onCheckedChange = {
                        TextModels.setGemmaGpu(ctx, it); gpu = it
                        ModelPlayground.free(); status = ""
                        if (chat == TextModels.GEMMA) vm.reloadModel()
                    })
                    Text(tr(lang, "Gemma on the GPU (the CPU if it does not start)", "Gemma GPU पर (न चले तो CPU पर)"))
                }
                Text(tr(lang, "Gemma's chat: typed questions only, answered from the books (no listening or photos yet).",
                    "Gemma वाली चैट: सिर्फ़ लिखे सवाल, जवाब किताब से (सुनना और फ़ोटो अभी नहीं)।"), style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(16.dp))
            if (status.isNotEmpty()) Text(status, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), label = { Text(tr(lang, "Try a question or a command", "कोई सवाल या काम लिखो")) })
            Row {
                Button({ busy = true; reply = "…"; ModelPlayground.ask(q, if (Regex("[ऀ-ॿ]").containsMatchIn(q)) "hi" else "en", false) { onMain { reply = it; busy = false } } },
                    enabled = !busy && ModelPlayground.loaded != null) { Text(tr(lang, "Answer", "जवाब")) }
                Spacer(Modifier.width(8.dp))
                OutlinedButton({ busy = true; reply = "…"; ModelPlayground.ask(q, lang, true) { onMain { reply = it; busy = false } } },
                    enabled = !busy && ModelPlayground.loaded != null) { Text(tr(lang, "Tool call", "टूल कॉल")) }
            }
            if (reply.isNotEmpty()) Text(reply, Modifier.padding(vertical = 10.dp), style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(40.dp))
        }
    }
}
