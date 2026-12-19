package ai.anulm.mobile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns

/**
 * Reads a book the child brings into pages of text, on the phone: a PDF through Android's own PdfRenderer (each page
 * drawn, then read by the on-phone OCR, which also handles scanned PDFs), photos from the gallery, or camera shots.
 * Nothing is sent anywhere; the pictures are dropped once read, only the text is kept (Book.kt).
 */
object BookImport {
    /** Pages read from one PDF at most, so a whole textbook does not keep a low-end phone busy for half an hour. */
    const val MAX_PAGES = 60
    /** Width a PDF page is drawn at for OCR: sharp enough for a textbook's small print, small enough for 3 GB phones. */
    private const val PAGE_WIDTH = 1400

    class TooBig(val pages: Int) : Exception("PDF has $pages pages")

    /** The file's own name without ".pdf", for the book's first title. */
    fun name(ctx: Context, uri: Uri): String? = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()?.substringBeforeLast('.')?.replace('_', ' ')?.trim()?.ifEmpty { null }

    /** Number of pages in the PDF; -1 when it cannot be opened (not a PDF, or locked with a password). */
    fun pdfPages(ctx: Context, uri: Uri): Int = runCatching {
        ctx.contentResolver.openFileDescriptor(uri, "r")!!.use { fd -> PdfRenderer(fd).use { it.pageCount } }
    }.getOrDefault(-1)

    /** Text of PDF pages [from]..[from]+[count]-1 (0-based), one by one; [onPage] after each; stops when [cancelled]. */
    fun pdf(ctx: Context, uri: Uri, from: Int = 0, count: Int = MAX_PAGES, cancelled: () -> Boolean = { false },
            onPage: (done: Int, total: Int) -> Unit = { _, _ -> }): List<BookPage> {
        val out = ArrayList<BookPage>()
        ctx.contentResolver.openFileDescriptor(uri, "r")!!.use { fd ->
            PdfRenderer(fd).use { r ->
                val end = minOf(r.pageCount, from + count)
                for (i in from until end) {
                    if (cancelled()) break
                    val text = r.openPage(i).use { p ->
                        val w = PAGE_WIDTH; val h = (w.toFloat() * p.height / p.width).toInt().coerceIn(1, w * 3)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)   // a PDF page has no background of its own: OCR needs white paper
                        p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        try { read(bmp) } finally { bmp.recycle() }
                    }
                    out.add(BookPage(i + 1, text))
                    onPage(i - from + 1, end - from)
                }
            }
        }
        return out
    }

    /** Text of photos (gallery or camera), numbered from [firstNo]. */
    fun photos(ctx: Context, uris: List<Uri>, firstNo: Int = 1, cancelled: () -> Boolean = { false },
               onPage: (done: Int, total: Int) -> Unit = { _, _ -> }): List<BookPage> {
        val out = ArrayList<BookPage>()
        for ((k, u) in uris.withIndex()) {
            if (cancelled()) break
            val bmp = bitmap(ctx, u) ?: continue
            out.add(BookPage(firstNo + k, try { read(bmp) } finally { bmp.recycle() }))
            onPage(k + 1, uris.size)
        }
        return out
    }

    /** OCR lines in reading order, one per line. */
    fun read(bmp: Bitmap): String = Ocr.lines(bmp).joinToString("\n") { PageText.fixDanda(it.text.trim()) }

    /** A photo at most 2000 px on its long side, turned upright (ImageDecoder reads the camera's rotation). */
    fun bitmap(ctx: Context, uri: Uri, max: Int = 2000): Bitmap? = runCatching {
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(ctx.contentResolver, uri)) { d, info, _ ->
                val s = maxOf(info.size.width, info.size.height)
                if (s > max) d.setTargetSize(info.size.width * max / s, info.size.height * max / s)
                d.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, o) }
            var sample = 1; while (maxOf(o.outWidth, o.outHeight) / sample > max) sample *= 2
            ctx.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }) }
        }
    }.getOrNull()

    /** Free space in the app's folder, in MB, to say so before a big import. */
    fun freeMb(ctx: Context): Long = ctx.noBackupFilesDir.usableSpace / (1024 * 1024)
}
