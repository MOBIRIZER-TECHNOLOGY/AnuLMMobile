package ai.anulm.mobile

import android.content.Context
import android.os.Debug
import android.util.Log
import org.json.JSONObject
import java.io.File
import java.util.concurrent.atomic.AtomicLong

/**
 * One model through [TextModel] on the phone, for `tools/e2e/models.py` (debug build: `--es modelbench <rows.jsonl>
 * --es model anulm|gemma --ez nomodel true`, so the app's own AnuLM is not loaded beside it).
 * Rows: {"id", "kind": "answer"|"tool", "q", "lang"}. Writes <rows>.<model>.out.jsonl beside them: first a "load" line
 * (ms, memory before and after, or the error), then a line per row (text, times, tokens) and a last "done" line with the
 * peak memory. Memory is the process's PSS in MB, read every 200 ms while the model works.
 */
object ModelBench {
    fun run(ctx: Context, rowsName: String, modelId: String) {
        val dir = ctx.getExternalFilesDir(null)!!
        val out = File(dir, "$rowsName.$modelId.out.jsonl").apply { delete() }
        fun put(o: JSONObject) { out.appendText(o.toString() + "\n"); Log.i("MODELBENCH", o.toString().take(300)) }
        val peak = AtomicLong(pssMb())
        val watch = Thread { while (!Thread.currentThread().isInterrupted) { peak.accumulateAndGet(pssMb(), ::maxOf)
            try { Thread.sleep(200) } catch (_: InterruptedException) { return@Thread } } }.apply { isDaemon = true; start() }
        val before = pssMb()
        val t0 = System.currentTimeMillis()
        val model = try { TextModels.open(ctx, modelId) } catch (e: Throwable) {
            put(JSONObject().put("load", "failed").put("error", "${e.javaClass.simpleName}: ${e.message}"))
            watch.interrupt(); put(JSONObject().put("done", true).put("peakMb", peak.get())); return
        }
        put(JSONObject().put("load", "ok").put("model", model.name).put("ms", System.currentTimeMillis() - t0)
            .put("beforeMb", before).put("afterMb", pssMb()).put("availMb", availMb(ctx)))
        model.use { m ->
            File(dir, rowsName).readLines().filter { it.isNotBlank() }.forEach { line ->
                val row = JSONObject(line)
                val q = row.getString("q")
                val o = JSONObject().put("id", row.getString("id"))
                try {
                    val r = if (row.optString("kind") == "tool") m.toolText(q) else m.answer(q, row.optString("lang", "hi"), 120)
                    o.put("text", r.text).put("firstMs", r.firstMs).put("totalMs", r.totalMs).put("tokens", r.tokens)
                        .put("decodeMs", r.decodeMs).put("promptTokens", r.promptTokens)
                    if (row.optString("kind") == "tool") o.put("call", ToolCall.call(r.text, q)?.first ?: "")
                } catch (e: Throwable) { o.put("error", "${e.javaClass.simpleName}: ${e.message}") }
                put(o.put("pssMb", pssMb()))
            }
        }
        watch.interrupt()
        put(JSONObject().put("done", true).put("peakMb", peak.get()))
    }

    private fun pssMb(): Long = Debug.getPss() / 1024

    private fun availMb(ctx: Context): Long {
        val mi = android.app.ActivityManager.MemoryInfo()
        (ctx.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager).getMemoryInfo(mi)
        return mi.availMem shr 20
    }
}
