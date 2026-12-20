package ai.anulm.mobile

import android.graphics.Bitmap
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/** Printed text in a photo, on the phone: ML Kit's bundled Devanagari recognizer (it reads Latin letters
 *  and digits too), and its Latin one for sums (CopySums). Offline; the photo goes nowhere. Call off the main thread. */
object Ocr {
    private val recognizer by lazy { TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build()) }

    private val latin by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    /** [width]: the line's box width in photo pixels (for marks drawn on the photo, PhotoMarks.kt). */
    class Line(val text: String, val top: Int, val left: Int, val height: Int, val confidence: Float, val width: Int = 0)

    /** Lines in reading order: top to bottom, then left to right within a band of one line height. */
    fun lines(bmp: Bitmap): List<Line> = page(bmp, recognizer).first

    /** A page of sums: its lines, and the same page word by word (sums written in columns). The Latin reader, unless the
     *  child writes most numbers in Hindi digits. */
    fun sums(bmp: Bitmap): Pair<List<Line>, List<Line>> {
        val hi = page(bmp, recognizer)
        val digits = hi.second.sumOf { w -> w.text.count { it.isDigit() } }
        return if (hi.second.sumOf { w -> w.text.count { it in '०'..'९' } } * 2 > digits) hi else page(bmp, latin)
    }

    private fun page(bmp: Bitmap, reader: TextRecognizer): Pair<List<Line>, List<Line>> {
        val r = Tasks.await(reader.process(InputImage.fromBitmap(bmp, 0)))
        val words = r.textBlocks.flatMap { b -> b.lines.flatMap { l -> l.elements.map { e ->
            val box = e.boundingBox
            Line(e.text, box?.top ?: 0, box?.left ?: 0, box?.height() ?: 0, e.confidence, box?.width() ?: 0)
        } } }
        val out = r.textBlocks.flatMap { b -> b.lines.map { l ->
            val box = l.boundingBox
            Line(l.text, box?.top ?: 0, box?.left ?: 0, box?.height() ?: 0, l.confidence, box?.width() ?: 0)
        } }
        val h = out.map { it.height }.sorted().getOrElse(out.size / 2) { 20 }.coerceAtLeast(1)
        return out.sortedWith(compareBy<Line> { it.top / h }.thenBy { it.left }) to words
    }
}
