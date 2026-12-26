package ai.anulm.mobile

/**
 * The v31r pointer reader's answer from its start and end scores (AnuLMEngine.readerScores), the PC's best_span and snap
 * exactly (no softmax, no token left out, so the scores match theirs). Position 0 is the EOS before the question: its start
 * score plus [NF_BIAS] and its end score are "not in the passages".
 */
object PointerReader {
    const val NF_BIAS = 0.5f      // anulm.json reader.nf_bias
    const val MAX_ANS = 30        // reader.max_answer_tokens

    /** The best span (first and last id, both counted) with 1 <= i <= j < i + [maxAns], or null when it scores no more than
     *  "not found". [s] is used as given: add [NF_BIAS] to s[0] first. */
    fun bestSpan(s: FloatArray, e: FloatArray, n: Int = s.size, maxAns: Int = MAX_ANS): Pair<Int, Int>? {
        val na = s[0] + e[0]
        var best = Float.NEGATIVE_INFINITY; var bi = -1; var bj = -1
        for (i in 1 until n) for (j in i until minOf(n, i + maxAns)) {
            val v = s[i] + e[j]
            if (v > best) { best = v; bi = i; bj = j }
        }
        return if (bi < 0 || best <= na) null else bi to bj
    }

    private fun word(c: Char) = c.isLetterOrDigit() || c in '\u0900'..'\u097f'

    /** [out] widened to whole words of [body] (its first place there), with the quotes and brackets around it; as it is when not found. */
    fun snap(out: String, body: String): String {
        val k = body.indexOf(out)
        if (k < 0) return out
        var a = k; var b = k + out.length
        while (a > 0 && (word(body[a - 1]) || body[a - 1] in "'’‘\"“(")) a--
        while (b < body.length && (word(body[b]) || body[b] in "'\"’‘”“)%")) b++
        return body.substring(a, b).trim()
    }
}
