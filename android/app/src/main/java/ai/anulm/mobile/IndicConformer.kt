package ai.anulm.mobile

import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The Hindi ear IndicConformer (AI4Bharat, per-language int8 ONNX pack `nmukthap/vertexvoice-indic` hi/,
 * Apache-2.0): a CTC Conformer that hears the whole utterance in one pass. On FLEURS Hindi (239 clips of real
 * voices) it got 11.9 % of words wrong against 23.6 % for indic-lekhan (docs/HINDI_EAR_EVAL.md).
 *
 * Not streaming: [AsrStream.accept] only keeps the audio, and [AsrStream.finish] runs the model. That is all the
 * app asks of an ear today (a recorded question or a minute of reading, through [StreamingAsr] in one feed).
 * Runs on ONNX Runtime, already in the app for the meaning search; the 137 MB of weights stay file-mapped.
 */
object IndicConformerFiles {
    const val DIR = "asr_hi_conformer"
    const val MODEL = "model.int8.opt.onnx"
    const val DATA = "model.int8.opt.onnx.data"
    const val VOCAB = "vocab.txt"
    const val MEL = "mel_filters.json"
    const val WINDOW = "hanning_window.json"
    val ALL = listOf(MODEL, DATA, VOCAB, MEL, WINDOW)

    fun missing(dir: File) = ALL.filter { !File(dir, it).isFile }
}

class IndicConformerEngine(dir: File, threads: Int = 4) : AsrEngine {
    private val env = ai.onnxruntime.OrtEnvironment.getEnvironment()
    private val session = env.createSession(File(dir, IndicConformerFiles.MODEL).path,
        ai.onnxruntime.OrtSession.SessionOptions().apply { setIntraOpNumThreads(threads) })
    private val features = ConformerFeatures(
        readMatrix(File(dir, IndicConformerFiles.MEL)), readVector(File(dir, IndicConformerFiles.WINDOW)))
    private val vocab = File(dir, IndicConformerFiles.VOCAB).readLines().map { it.substringBeforeLast(' ') }

    init { require(IndicConformerFiles.missing(dir).isEmpty()) { "Hindi ear files missing: ${IndicConformerFiles.missing(dir)}" } }

    /** The words in [audio] (16 kHz mono, [-1, 1]). */
    fun hear(audio: FloatArray): String {
        if (audio.size < ConformerFeatures.N_FFT) return ""
        val (mel, frames) = features.of(audio)
        val input = ai.onnxruntime.OnnxTensor.createTensor(env, java.nio.FloatBuffer.wrap(mel),
            longArrayOf(1, ConformerFeatures.N_MELS.toLong(), frames.toLong()))
        val length = ai.onnxruntime.OnnxTensor.createTensor(env, longArrayOf(frames.toLong()))
        return input.use { length.use {
            session.run(mapOf("audio_signal" to input, "length" to length)).use { out ->
                @Suppress("UNCHECKED_CAST")
                val lp = (out[0].value as Array<Array<FloatArray>>)[0]
                Ctc.greedy(lp, vocab)
            }
        } }
    }

    override fun newStream(): AsrStream = Stream()

    override fun close() = session.close()

    private inner class Stream : AsrStream {
        private var buf = FloatArray(16_000 * 8)
        private var n = 0
        private var text = ""
        override fun accept(x: FloatArray, n: Int) {
            if (this.n + n > buf.size) buf = buf.copyOf(maxOf(buf.size * 2, this.n + n))
            System.arraycopy(x, 0, buf, this.n, n); this.n += n
        }
        override fun decode() {}
        override fun text() = text
        override fun isEndpoint() = false
        override fun finish() { text = hear(buf.copyOf(n)) }
        override fun close() {}
    }

    private companion object {
        fun readMatrix(f: File): Array<FloatArray> = org.json.JSONArray(f.readText()).let { a ->
            Array(a.length()) { i -> a.getJSONArray(i).let { r -> FloatArray(r.length()) { r.getDouble(it).toFloat() } } }
        }
        fun readVector(f: File): FloatArray = org.json.JSONArray(f.readText()).let { a -> FloatArray(a.length()) { a.getDouble(it).toFloat() } }
    }
}

/** Greedy CTC: the best token per frame, repeats merged, blanks (the last vocabulary entry) dropped. */
object Ctc {
    fun greedy(logprobs: Array<FloatArray>, vocab: List<String>): String {
        val blank = logprobs.firstOrNull()?.size?.minus(1) ?: return ""
        val sb = StringBuilder(); var prev = -1
        for (row in logprobs) {
            var best = 0
            for (k in 1 until row.size) if (row[k] > row[best]) best = k
            if (best != prev && best != blank) sb.append(vocab.getOrElse(best) { "" })
            prev = best
        }
        return sb.toString().replace('▁', ' ').trim().replace(Regex(" +"), " ")
    }
}

/**
 * NeMo's log-mel featurizer as IndicConformer was trained with: pre-emphasis 0.97, 25 ms Hann window in a
 * 512-point FFT every 10 ms (centred, zero padded), power spectrum, 80 mel filters, log(x + 2^-24), then each
 * mel band scaled to mean 0 and standard deviation 1 over the utterance. Checked against the Python reference
 * (scratchpad asrtools/indicconf.py, same transcripts on the test clips).
 * [mel] is [257][80] (FFT bin × band); [window] has 400 values.
 */
class ConformerFeatures(private val mel: Array<FloatArray>, window: FloatArray) {
    private val win = FloatArray(N_FFT).also { w -> val o = (N_FFT - window.size) / 2; window.copyInto(w, o) }
    private val cosT = DoubleArray(N_FFT / 2) { cos(2 * PI * it / N_FFT) }
    private val sinT = DoubleArray(N_FFT / 2) { sin(2 * PI * it / N_FFT) }
    private val bits = Integer.numberOfTrailingZeros(N_FFT)

    /** Features in [band][frame] order, flattened, and the frame count. */
    fun of(audio: FloatArray): Pair<FloatArray, Int> {
        val pad = N_FFT / 2
        val x = FloatArray(audio.size + 2 * pad)
        x[pad] = audio[0]
        for (i in 1 until audio.size) x[pad + i] = audio[i] - PREEMPH * audio[i - 1]
        val frames = 1 + (x.size - N_FFT) / HOP
        val out = FloatArray(N_MELS * frames)
        val re = DoubleArray(N_FFT); val im = DoubleArray(N_FFT); val pow = DoubleArray(BINS)
        for (f in 0 until frames) {
            val s = f * HOP
            for (i in 0 until N_FFT) { re[i] = (x[s + i] * win[i]).toDouble(); im[i] = 0.0 }
            fft(re, im)
            for (k in 0 until BINS) pow[k] = re[k] * re[k] + im[k] * im[k]
            for (m in 0 until N_MELS) {
                var e = 0.0
                for (k in 0 until BINS) { val w = mel[k][m]; if (w != 0f) e += pow[k] * w }
                out[m * frames + f] = ln(e + GUARD).toFloat()
            }
        }
        for (m in 0 until N_MELS) {                                 // per band: mean 0, std 1 (n - 1, as NeMo)
            val o = m * frames
            var sum = 0.0; for (f in 0 until frames) sum += out[o + f]
            val mean = sum / frames
            var sq = 0.0; for (f in 0 until frames) { val d = out[o + f] - mean; sq += d * d }
            val sd = sqrt(sq / maxOf(1, frames - 1)) + 1e-5
            for (f in 0 until frames) out[o + f] = ((out[o + f] - mean) / sd).toFloat()
        }
        return out to frames
    }

    /** In-place radix-2 FFT of length [N_FFT]. */
    private fun fft(re: DoubleArray, im: DoubleArray) {
        for (i in 0 until N_FFT) {
            val j = Integer.reverse(i) ushr (32 - bits)
            if (j > i) { var t = re[i]; re[i] = re[j]; re[j] = t; t = im[i]; im[i] = im[j]; im[j] = t }
        }
        var len = 2
        while (len <= N_FFT) {
            val step = N_FFT / len
            for (i in 0 until N_FFT step len) for (k in 0 until len / 2) {
                val c = cosT[k * step]; val sn = -sinT[k * step]
                val a = i + k; val b = a + len / 2
                val tr = re[b] * c - im[b] * sn; val ti = re[b] * sn + im[b] * c
                re[b] = re[a] - tr; im[b] = im[a] - ti; re[a] += tr; im[a] += ti
            }
            len *= 2
        }
    }

    companion object {
        const val N_FFT = 512
        const val HOP = 160
        const val N_MELS = 80
        const val BINS = N_FFT / 2 + 1
        private const val PREEMPH = 0.97f
        private const val GUARD = 5.960464477539063E-8   // 2^-24, NeMo's log zero guard
    }
}
