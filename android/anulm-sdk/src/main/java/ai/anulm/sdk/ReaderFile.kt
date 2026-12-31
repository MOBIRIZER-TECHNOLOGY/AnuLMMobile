package ai.anulm.sdk

import org.pytorch.executorch.EValue
import org.pytorch.executorch.Module
import org.pytorch.executorch.Tensor

/**
 * The pointer reader as a second model file (the GPU PC's reader kit, 31 Dec 2026; its PointerReader.kt, renamed: the app has a PointerReader) next to the chat model (anulm_reader_v31_nf_c.pte): it marks the answer in the passages, or says it is
 * not there. The chat model and its file are not touched. Same steps as experiments/tutor/pointer_fixes.py + shrunk_sweep.py on the PC.
 *
 *     val reader = ReaderFile(File(dir, "anulm_reader.pte").path, tok, cutHi = -0.25f, cutEn = 0f)   // "cut" in the reader's .json
 *     val answer = reader.read("पतंग कहाँ अटकी?", listOf(passage1, passage2), hindi = true)          // null: not in the passages
 *
 * Call it off the main thread, one call at a time (the model keeps its own memory of the prompt).
 */
class ReaderFile(ptePath: String, private val tok: BpeTokenizer, private val cutHi: Float, private val cutEn: Float) {
    private val module = Module.load(ptePath, Module.LOAD_MODE_MMAP).also { it.loadMethod("token_embedding"); it.loadMethod("text_reader") }

    fun read(question: String, passages: List<String>, hindi: Boolean): String? {
        val ask = (if (hindi) "प्रश्न: " else "Question: ") + question
        val body = passages.withIndex().joinToString("\n\n") { (i, p) -> "[${i + 1}] $p" }
        val head = intArrayOf(tok.eosId) + tok.encode(ask + "\n\n")
        val all = head + tok.encode(body)
        val ids = if (all.size > MAX_LEN) all.copyOf(MAX_LEN) else all
        val start = FloatArray(ids.size); val end = FloatArray(ids.size)
        var none = 0f
        var p = 0
        while (p < ids.size) {
            val n = minOf(CHUNK, ids.size - p)
            val t = LongArray(n) { ids[p + it].toLong() }
            val x = module.execute("token_embedding", EValue.from(Tensor.fromBlob(t, longArrayOf(1, n.toLong()))))[0]
            val o = module.execute("text_reader", x, EValue.from(Tensor.fromBlob(longArrayOf(p.toLong()), longArrayOf(1))))[0].toTensor().dataAsFloatArray
            check(o.size == n * 3) { "not a three-score reader file" }
            for (i in 0 until n) { start[p + i] = o[i * 3]; end[p + i] = o[i * 3 + 1] }
            none = o[(n - 1) * 3 + 2]                                    // counts at the prompt's last token only
            p += n
        }
        val sizes = IntArray(ids.size - head.size) { tok.bytes(listOf(ids[head.size + it])).size }
        return pick(body, head.size, sizes, start, end, none, if (hindi) cutHi else cutEn)
    }

    fun close() = module.destroy()

    companion object {
        const val MAX_LEN = 1024
        const val CHUNK = 128
        const val MAX_ANS = 30
        private val MARK = Regex("(?:^|\n\n)\\[\\d+\\](?= )")

        /** The best span inside one passage, widened to whole words; null when it does not beat [none] by more than [cut].
         *  [head]: tokens before the passages. [sizes]: bytes of each passage token. */
        fun pick(body: String, head: Int, sizes: IntArray, start: FloatArray, end: FloatArray, none: Float, cut: Float): String? {
            val owner = IntArray(body.length)                            // passage of each character, -1 for "[1]" markers and gaps
            var k = -1; var c = 0
            val marks = MARK.findAll(body).associate { it.range.first to it.range.last + 1 }
            while (c < body.length) {
                val m = marks[c]
                if (m != null) { k++; while (c < m) owner[c++] = -1 } else owner[c++] = maxOf(k, 0)
            }
            val at = ArrayList<Int>()                                    // character of each byte
            var i = 0
            while (i < body.length) {
                val cp = body.codePointAt(i)
                repeat(if (cp < 0x80) 1 else if (cp < 0x800) 2 else if (cp < 0x10000) 3 else 4) { at.add(i) }
                i += Character.charCount(cp)
            }
            val from = IntArray(sizes.size); val to = IntArray(sizes.size); val part = IntArray(sizes.size)
            var b = 0
            for (t in sizes.indices) {
                from[t] = at[b]
                val last = at[b + sizes[t] - 1]
                to[t] = last + Character.charCount(body.codePointAt(last))
                part[t] = owner[from[t]]
                for (x in from[t] until to[t]) if (owner[x] != part[t]) part[t] = -1
                b += sizes[t]
            }
            var best = Float.NEGATIVE_INFINITY; var s = -1; var e = -1
            for (x in sizes.indices) {
                var y = x
                while (y < sizes.size && y < x + MAX_ANS && part[y] >= 0 && part[y] == part[x]) {
                    val v = start[head + x] + end[head + y]
                    if (v > best) { best = v; s = x; e = y }
                    y++
                }
            }
            if (s < 0 || best - none <= cut) return null
            return widen(body, from[s], to[e])
        }

        private fun word(ch: Char) = ch.isLetterOrDigit() || ch in '\u0900'..'\u097f'

        private fun widen(body: String, from: Int, to: Int): String {
            var a = from; var b = to
            while (a < b && body[a].isWhitespace()) a++
            while (b > a && body[b - 1].isWhitespace()) b--
            while (a > 0 && (word(body[a - 1]) || body[a - 1] in "'’‘\"“(")) a--
            while (b < body.length && (word(body[b]) || body[b] in "'\"’‘”“)%")) b++
            return body.substring(a, b).trim()
        }
    }
}
