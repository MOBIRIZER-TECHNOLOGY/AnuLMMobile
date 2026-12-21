package ai.anulm.mobile

import org.json.JSONObject

/** Whole Hindi words the model's tokenizer knows (a byte-level BPE: a token "Ġ…" that decodes to a whole Devanagari word), as
 *  search words (StudyPack.tokens): about 7,000 everyday words beyond the class books ("राजधानी", "बनवाया"), so a word the ear
 *  wrote that is in neither is likely misheard (Assistant.askAgain). */
object WordList {
    fun fromTokenizer(json: String): Set<String> {
        val vocab = JSONObject(json).getJSONObject("model").getJSONObject("vocab")
        val dec = byteDecoder()
        val out = HashSet<String>()
        for (k in vocab.keys()) {
            if (!k.startsWith("Ġ") || k.length < 3) continue
            val bytes = ByteArray(k.length - 1)
            var ok = true
            for (i in 1 until k.length) { val b = dec[k[i]]; if (b == null) { ok = false; break }; bytes[i - 1] = b.toByte() }
            if (!ok) continue
            val w = runCatching { Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString() }.getOrNull() ?: continue
            if (w.all { it in '\u0900'..'\u097f' }) out += StudyPack.tokens(w)
        }
        return out
    }

    /** GPT-2's byte-to-character table, reversed. */
    private fun byteDecoder(): Map<Char, Int> {
        val bs = ((33..126) + (161..172) + (174..255)).toMutableList()
        val cs = bs.toMutableList()
        var n = 0
        for (b in 0..255) if (b !in bs) { bs += b; cs += 256 + n; n++ }
        return bs.indices.associate { cs[it].toChar() to bs[it] }
    }
}
