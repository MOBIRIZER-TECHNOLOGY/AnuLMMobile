package ai.anulm.mobile

/**
 * Hindi (Devanagari) to IPA phonemes, for the Kokoro voice (NeuralVoice), which reads Hindi only as phonemes:
 * sherpa-onnx 2.x no longer has espeak-ng (GPL), and Kokoro was trained on espeak-style Hindi phonemes, so this
 * writes the same style. Written here instead of bundling espeak-ng (docs/VOICE_TTS_EVAL.md, owner decision 5).
 *
 * Per word: each consonant takes its vowel sign, or the inherent "a" (ə); the inherent ə is then dropped at the end
 * of a word and between a vowel-consonant and a consonant-vowel (Ohala's rule, right to left: चलता cəltaː,
 * अपना əpnaː, but कमल kəməl); anusvara becomes the nasal of the next stop (हिंदी hɪndiː, गंगा ɡəŋɡaː) or nasalises
 * its vowel (में mẽː); stress goes on the first heavy syllable (a long vowel, or closed: किताब kɪtˈaːb, अपना
 * ˈʌpnaː), else the first, and a stressed ə is ʌ.
 * Pure, so HindiG2pTest runs it on the PC.
 */
object HindiG2p {
    private const val VIRAMA = '\u094D'
    private const val NUKTA = '\u093C'
    private const val ANUSVARA = '\u0902'
    private const val CANDRABINDU = '\u0901'
    private const val VISARGA = '\u0903'
    private const val NASAL = "\u0303"
    private const val ANUSVARA_MARK = "\u0000"   // placeholder sound for an anusvara, resolved in [anusvara]

    private val CONS = mapOf(
        'क' to "k", 'ख' to "kʰ", 'ग' to "ɡ", 'घ' to "ɡʰ", 'ङ' to "ŋ",
        'च' to "c", 'छ' to "cʰ", 'ज' to "ɟ", 'झ' to "ɟʰ", 'ञ' to "ɲ",
        'ट' to "ʈ", 'ठ' to "ʈʰ", 'ड' to "ɖ", 'ढ' to "ɖʰ", 'ण' to "ɳ",
        'त' to "t", 'थ' to "tʰ", 'द' to "d", 'ध' to "dʰ", 'न' to "n", 'ऩ' to "n",
        'प' to "p", 'फ' to "pʰ", 'ब' to "b", 'भ' to "bʰ", 'म' to "m",
        'य' to "j", 'र' to "ɾ", 'ऱ' to "ɾ", 'ल' to "l", 'ळ' to "l", 'व' to "ʋ",
        'श' to "ʃ", 'ष' to "ʃ", 'स' to "s", 'ह' to "h",
        // with nukta, precomposed (U+0958..U+095F: क़ ख़ ग़ ज़ ड़ ढ़ फ़ य़)
        '\u0958' to "q", '\u0959' to "x", '\u095A' to "ɣ", '\u095B' to "z", '\u095C' to "ɽ", '\u095D' to "ɽʰ", '\u095E' to "f", '\u095F' to "j",
    )
    private val NUKTA_OF = mapOf('क' to "q", 'ख' to "x", 'ग' to "ɣ", 'ज' to "z", 'ड' to "ɽ", 'ढ' to "ɽʰ", 'फ' to "f")
    private val VOWEL = mapOf(
        'अ' to "ə", 'आ' to "aː", 'इ' to "ɪ", 'ई' to "iː", 'उ' to "ʊ", 'ऊ' to "uː", 'ऋ' to "ɾɪ",
        'ए' to "eː", 'ऐ' to "ɛː", 'ओ' to "oː", 'औ' to "ɔː", 'ऑ' to "ɔ", 'ऍ' to "ɛ", 'ऎ' to "e", 'ऒ' to "o",
    )
    private val SIGN = mapOf(
        'ा' to "aː", 'ि' to "ɪ", 'ी' to "iː", 'ु' to "ʊ", 'ू' to "uː", 'ृ' to "ɾɪ",
        'े' to "eː", 'ै' to "ɛː", 'ो' to "oː", 'ौ' to "ɔː", 'ॉ' to "ɔ", 'ॅ' to "ɛ", 'ॆ' to "e", 'ॊ' to "o",
    )
    // the nasal an anusvara becomes before a stop of each place
    private val PLACE_NASAL = mapOf(
        "k" to "ŋ", "kʰ" to "ŋ", "ɡ" to "ŋ", "ɡʰ" to "ŋ", "q" to "ŋ",
        "c" to "ɲ", "cʰ" to "ɲ", "ɟ" to "ɲ", "ɟʰ" to "ɲ",
        "ʈ" to "ɳ", "ʈʰ" to "ɳ", "ɖ" to "ɳ", "ɖʰ" to "ɳ",
        "t" to "n", "tʰ" to "n", "d" to "n", "dʰ" to "n",
        "p" to "m", "pʰ" to "m", "b" to "m", "bʰ" to "m",
    )
    private val LONG = setOf("aː", "iː", "uː", "eː", "ɛː", "oː", "ɔː")

    /** One sound of a word: a consonant, or a vowel ([inherent]: the unwritten ə, which may be dropped). */
    private class Ph(var s: String, val vowel: Boolean, val inherent: Boolean = false, var nasal: Boolean = false)

    /** A Devanagari letter or sign (not the danda । ॥ or a digit). */
    fun isHindi(c: Char) = c in '\u0900'..'\u0963' || c in '\u0970'..'\u097F'

    /** IPA for one Devanagari word (no spaces or punctuation). */
    fun word(w: String): String {
        val ps = sounds(w)
        dropSchwas(ps)
        anusvara(ps)
        return stressed(ps)
    }


    private fun sounds(w: String): MutableList<Ph> {
        val out = ArrayList<Ph>()
        var i = 0
        while (i < w.length) {
            val c = w[i]
            val cons = CONS[c]
            when {
                // ज्ञ is said ɡj (विज्ञान ʋɪɡjaːn)
                c == 'ज' && w.startsWith("\u094D\u091E", i + 1) -> { out.add(Ph("ɡ", vowel = false)); out.add(Ph("j", vowel = false)); i += 3
                    when {
                        i < w.length && SIGN[w[i]] != null -> { out.add(Ph(SIGN.getValue(w[i]), vowel = true)); i++ }
                        i < w.length && w[i] == VIRAMA -> i++
                        else -> out.add(Ph("ə", vowel = true, inherent = true))
                    }
                }
                cons != null -> {
                    var s = cons
                    var j = i + 1
                    if (j < w.length && w[j] == NUKTA) { s = NUKTA_OF[c] ?: s; j++ }
                    out.add(Ph(s, vowel = false))
                    when {
                        j < w.length && w[j] == VIRAMA -> j++
                        j < w.length && SIGN[w[j]] != null -> { out.add(Ph(SIGN.getValue(w[j]), vowel = true)); j++ }
                        else -> out.add(Ph("ə", vowel = true, inherent = true))
                    }
                    i = j
                }
                VOWEL[c] != null -> { out.add(Ph(VOWEL.getValue(c), vowel = true)); i++ }
                c == CANDRABINDU -> { out.lastOrNull { it.vowel }?.nasal = true; i++ }
                c == ANUSVARA -> { out.add(Ph(ANUSVARA_MARK, vowel = false)); i++ }
                c == VISARGA -> { out.add(Ph("h", vowel = false)); i++ }
                else -> i++   // nukta alone, zero-width joiners, digits: nothing to say
            }
        }
        return out
    }

    /** Drops the inherent ə at the end of a word, then (right to left) in V C _ C V. */
    private fun dropSchwas(ps: MutableList<Ph>) {
        val vowels = ps.count { it.vowel }
        // the last sound: a final inherent ə goes, unless the word is a single consonant (न, व)
        val last = ps.lastIndex
        // and it stays after a cluster that ends in य or र (वाक्य ʋaːkjə, पत्र pətɾə, सूर्य suːɾjə)
        val cluster = last >= 2 && isCons(ps, last - 1) && isCons(ps, last - 2) && ps[last - 1].s in setOf("j", "ɾ")
        if (last >= 1 && ps[last].inherent && vowels > 1 && ps[last - 1].s != ANUSVARA_MARK && !cluster) ps.removeAt(last)
        var i = ps.lastIndex - 1
        while (i >= 2) {
            val p = ps[i]
            if (p.inherent && !p.nasal && isCons(ps, i - 1) && isVowel(ps, i - 2) && isCons(ps, i + 1) && isVowel(ps, i + 2)) {
                ps.removeAt(i)
                i -= 2          // the ə before can no longer drop: it is now followed by two consonants
            } else i--
        }
    }

    private fun isCons(ps: List<Ph>, i: Int) = i in ps.indices && !ps[i].vowel && ps[i].s != ANUSVARA_MARK
    private fun isVowel(ps: List<Ph>, i: Int) = i in ps.indices && ps[i].vowel

    /** An anusvara is the nasal of the stop after it, else it nasalises the vowel before it. */
    private fun anusvara(ps: MutableList<Ph>) {
        var i = 0
        while (i < ps.size) {
            if (ps[i].s != ANUSVARA_MARK) { i++; continue }
            val next = ps.getOrNull(i + 1)?.takeIf { !it.vowel }
            // before a stop, its own nasal; before s or ʃ an n (संश्लेषण sənʃleːʃəɳ); else the vowel is nasal
            val n = next?.let { PLACE_NASAL[it.s] ?: if (it.s == "s" || it.s == "ʃ") "n" else null }
            if (n != null) { ps[i].s = n; i++ }
            else { ps.getOrNull(i - 1)?.takeIf { it.vowel }?.nasal = true; ps.removeAt(i) }
        }
    }

    /** The phonemes, with ˈ before the stressed vowel (words of two or more syllables). */
    private fun stressed(ps: List<Ph>): String {
        // a word's last vowel: ई ऊ are said short (पानी paːni), and so is a nasal one but ए (हैं hɛ̃, में mẽː), as in
        // espeak's Hindi, which Kokoro learnt from
        ps.lastOrNull()?.takeIf { it.vowel && (it.s == "iː" || it.s == "uː" || (it.nasal && it.s in LONG && it.s != "eː")) }?.let { it.s = it.s.dropLast(1) }
        val vowelAt = ps.indices.filter { ps[it].vowel }
        var stress = -1
        if (vowelAt.size >= 2) {
            // heavy: a long vowel, or a vowel followed by a consonant that closes its syllable (C C or C at the end)
            fun heavy(k: Int): Boolean {
                val v = vowelAt[k]
                if (ps[v].s in LONG) return true
                val c1 = ps.getOrNull(v + 1) ?: return false
                if (c1.vowel) return false
                val c2 = ps.getOrNull(v + 2)
                return c2 == null || !c2.vowel
            }
            stress = vowelAt[vowelAt.indices.firstOrNull { heavy(it) } ?: 0]
        }
        val sb = StringBuilder()
        for ((k, p) in ps.withIndex()) {
            // a doubled consonant is one long one, as espeak writes it (बच्चे bʌcːeː, उत्तर ʊtːəɾ)
            if (!p.vowel && k > 0 && !ps[k - 1].vowel && ps[k - 1].s == p.s && p.s.length == 1) { sb.append('ː'); continue }
            if (k == stress) sb.append('ˈ')
            val v = if (k == stress && p.s == "ə") "ʌ" else p.s
            // a nasal vowel carries the tilde on the vowel itself, before any length mark: mẽː
            sb.append(if (p.vowel && p.nasal) (if (v.endsWith('ː')) v.dropLast(1) + NASAL + "ː" else v + NASAL) else v)
        }
        return sb.toString()
    }
}
