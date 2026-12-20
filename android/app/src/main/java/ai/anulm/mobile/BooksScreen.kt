package ai.anulm.mobile

import ai.anulm.sdk.ChildSafety

import android.app.Application
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material3.FilledTonalButton
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background

/**
 * The books on this phone and the one being added (docs/review/AI_FIRST_PLAN.md §4). Owned by KidViewModel, so an
 * import keeps going while the child turns the phone. A new app session starts by dropping books that were not saved.
 */
class Shelf(private val app: Application) {
    val store = BookStore.of(app)
    var books by mutableStateOf(emptyList<Book>()); private set
    /** An import in progress: pages done, pages in all, null when idle. */
    var reading by mutableStateOf<Pair<Int, Int>?>(null); private set
    var error by mutableStateOf<String?>(null)
    @Volatile private var cancel = false

    init { runCatching { store.clearUnsaved() }; refresh() }
    fun refresh() { books = runCatching { store.all() }.getOrDefault(emptyList()) }
    fun stop() { cancel = true }

    /** Reads a PDF (the first [BookImport.MAX_PAGES] pages) into a new, not yet saved book; its id, or null. */
    suspend fun addPdf(uri: Uri, lang: String): String? {
        val n = withContext(Dispatchers.IO) { BookImport.pdfPages(app, uri) }
        if (n <= 0) { error = tr(lang, "This file could not be opened. Is it a PDF without a password?", "यह फ़ाइल नहीं खुली। क्या यह बिना पासवर्ड वाली PDF है?"); return null }
        val title = BookImport.name(app, uri) ?: tr(lang, "My book", "मेरी किताब")
        return add(title, Book.PDF, lang) { c, p -> BookImport.pdf(app, uri, 0, BookImport.MAX_PAGES, c, p) }
    }

    // ------------------------------------------------------------------ the camera scanner (Phase 2)
    /** Pages scanned so far with the camera, one photo a page, read as soon as each is taken; null when not scanning. */
    var scan by mutableStateOf<List<BookPage>?>(null); private set

    fun startScan() { scan = emptyList(); error = null }

    /** Reads one camera photo into the next page (the photo is deleted after, when it is ours to delete). */
    suspend fun scanPage(uri: Uri, deleteAfter: Boolean, lang: String) {
        val so = scan ?: emptyList()
        reading = so.size + 1 to so.size + 1; error = null
        try {
            val page = withContext(Dispatchers.Default) { BookImport.photos(app, listOf(uri), so.size + 1).firstOrNull() }
            if (page == null || page.text.isBlank()) error = tr(lang, "I could not read that page. Hold the phone straight over it, in good light, and try again.",
                "यह पन्ना पढ़ा नहीं गया। फ़ोन को पन्ने के ठीक ऊपर सीधा रखो, अच्छी रोशनी में, और फिर कोशिश करो।")
            else scan = so + page
        } catch (e: Throwable) {
            android.util.Log.w("AnuLM", "scan page", e)
            error = tr(lang, "Could not read this. Try again.", "यह पढ़ा नहीं जा सका। फिर कोशिश करो।")
        } finally {
            reading = null
            if (deleteAfter) withContext(Dispatchers.IO) { runCatching { app.contentResolver.delete(uri, null, null) } }
        }
    }

    /** The scanned pages as a new, not yet saved book; its id, or null when no page was read. */
    suspend fun finishScan(lang: String): String? {
        val pages = scan.orEmpty().ifEmpty { scan = null; return null }
        val id = "b" + System.currentTimeMillis()
        val first = BookChapters.split(pages).firstOrNull()?.title?.takeIf { it.contains('·') }
        withContext(Dispatchers.IO) { store.save(Book.of(id, first?.substringAfter("· ") ?: tr(lang, "My scanned pages", "मेरे स्कैन किए पन्ने"), Book.SCAN, pages)) }
        scan = null; refresh()
        return id
    }

    fun dropScan() { scan = null; error = null }

    suspend fun addPhotos(uris: List<Uri>, lang: String): String? =
        add(tr(lang, "My pages", "मेरे पन्ने"), Book.PHOTOS, lang) { c, p -> BookImport.photos(app, uris, 1, c, p) }

    /** Our own Class 6 text as a ready book to try at once (the seed Pawan asked to keep): one chunk a page. */
    fun sample(pack: StudyPack, lang: String): String {
        val rows = pack.chunks.filter { it.lang == lang }.ifEmpty { pack.chunks }
        var last = -1
        val pages = rows.mapIndexed { i, c ->
            val head = if (c.chapterNo != last) { last = c.chapterNo; tr(lang, "Chapter ", "अध्याय ") + c.chapterNo + "\n" + c.chapter + "\n" } else ""
            BookPage(i + 1, head + c.text)
        }
        val b = Book.of("sample_${pack.id}_$lang", tr(lang, "Sample: ", "नमूना: ") + pack.titleIn(lang), Book.SAMPLE, pages, saved = true)
        store.save(b); refresh()
        return b.id
    }

    private suspend fun add(title: String, kind: String, lang: String, read: (cancelled: () -> Boolean, onPage: (Int, Int) -> Unit) -> List<BookPage>): String? {
        if (reading != null) return null
        if (BookImport.freeMb(app) < 50) { error = tr(lang, "The phone is almost full. Free some space first.", "फ़ोन भर गया है। पहले थोड़ी जगह खाली करो।"); return null }
        cancel = false; error = null; reading = 0 to 1
        return try {
            val pages = withContext(Dispatchers.Default) { read({ cancel }) { d, t -> reading = d to t } }
                .filter { it.text.isNotBlank() }
            if (pages.isEmpty()) {
                if (!cancel) error = tr(lang, "No writing found on these pages. Try a clearer photo in good light.", "इन पन्नों पर कुछ लिखा नहीं मिला। अच्छी रोशनी में साफ़ फ़ोटो लो।")
                null
            } else {
                val id = "b" + System.currentTimeMillis()
                val first = BookChapters.split(pages).firstOrNull()?.title?.takeIf { kind != Book.PDF && it.contains('·') }
                withContext(Dispatchers.IO) { store.save(Book.of(id, first?.substringAfter("· ") ?: title, kind, pages)) }
                refresh(); id
            }
        } catch (e: Throwable) {
            android.util.Log.w("AnuLM", "book import", e)
            error = tr(lang, "Could not read this. Try again, or fewer pages.", "यह पढ़ा नहीं जा सका। फिर कोशिश करो, या कम पन्ने चुनो।"); null
        } finally { reading = null }
    }
}

/** मेरी किताबें: add a book (the camera scanner, a PDF, photos), the books saved on this phone, and the sample. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BooksScreen(vm: ChatViewModel, kid: KidViewModel) {
    val lang = vm.lang
    val shelf = kid.shelf
    val scope = rememberCoroutineScope()
    val open: (String?) -> Unit = { id -> if (id != null) kid.go(Route.Book(id)) }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u: Uri? ->
        if (u != null) scope.launch { open(shelf.addPdf(u, lang)) }
    }
    val photos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(30)) { us: List<Uri> ->
        if (us.isNotEmpty()) scope.launch { open(shelf.addPhotos(us, lang)) }
    }
    // the scanner: the camera app takes one page, अनु reads it at once, then the next page or "done"
    val snap = rememberPhotoTaker(lang, onNote = { shelf.error = it }) { u, del -> scope.launch { shelf.scanPage(u, del, lang) } }
    val c = MaterialTheme.colorScheme
    BackHandler(shelf.scan != null) { shelf.dropScan() }
    val say = tr(lang, "Give me your own book: scan its pages with the camera, or a PDF, or photos. I read it on this phone, find its chapters, and teach you from it. Nothing leaves your phone.",
        "अपनी किताब मुझे दो: कैमरे से पन्ने स्कैन करो, या PDF, या फ़ोटो। मैं इसी फ़ोन पर पढ़ूँगी, अध्याय ढूँढूँगी, और उसी से तुम्हें पढ़ाऊँगी। कुछ भी फ़ोन से बाहर नहीं जाता।")
    Column(Modifier.fillMaxSize()) {
        // C97: "फिर सुनाओ" as on the other kid screens; it also ends the title before the right gutter
        KidTopBar(tr(lang, "My books", "मेरी किताबें"), lang, onBack = { if (shelf.scan != null) shelf.dropScan() else kid.back() }, emoji = "📚", say = say)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 28.dp)) {
            item {
                AnuCard(say, lang, Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(14.dp))
                val r = shelf.reading
                val scanned = shelf.scan
                if (scanned != null) ScanPanel(scanned, reading = r != null, lang,
                    onNext = { snap() }, onDone = { scope.launch { open(shelf.finishScan(lang)) } }, onCancel = { shelf.dropScan() })
                else if (r != null) {
                    Column(Modifier.fillMaxWidth()) {
                        val t = tr(lang, "Reading page ${r.first} of ${r.second}…", "पन्ना ${r.first} / ${r.second} पढ़ रही हूँ…")
                        Text(t, style = MaterialTheme.typography.titleMedium.fit(t), fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator({ if (r.second == 0) 0f else r.first.toFloat() / r.second }, Modifier.fillMaxWidth().height(8.dp))
                        TextButton({ shelf.stop() }, Modifier.align(Alignment.End)) { Text(tr(lang, "Stop", "रोको")) }
                    }
                } else Column {
                  AddTile("📷", tr(lang, "Scan pages with the camera", "कैमरे से पन्ने स्कैन करो"), 0xFF2E7D32, Modifier.fillMaxWidth()) { shelf.startScan(); snap() }
                  Spacer(Modifier.height(10.dp))
                  Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AddTile("📄", tr(lang, "Choose a PDF", "PDF चुनो"), 0xFFC62828, Modifier.weight(1f)) { pdf.launch(arrayOf("application/pdf")) }
                    AddTile("🖼️", tr(lang, "Page photos", "पन्नों की फ़ोटो"), 0xFF1565C0, Modifier.weight(1f)) {
                        photos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                  }
                }
                shelf.error?.let { e ->
                    Spacer(Modifier.height(10.dp))
                    Text(e, style = MaterialTheme.typography.bodyMedium.fit(e), color = c.error)
                }
                val tip = tr(lang, "A PDF from WhatsApp or Files can also be opened with AnuLM. Up to ${BookImport.MAX_PAGES} pages at a time: a chapter or two is best.",
                    "WhatsApp या Files से आई PDF को भी AnuLM से खोल सकते हो। एक बार में ${BookImport.MAX_PAGES} पन्ने तक: एक-दो अध्याय सबसे अच्छे।")
                Spacer(Modifier.height(10.dp))
                Text(tip, style = MaterialTheme.typography.bodySmall.fit(tip), color = c.onSurfaceVariant)
            }
            val mine = shelf.books.filter { it.kind != Book.SAMPLE }
            if (mine.isNotEmpty()) {
                item { SectionTitle(tr(lang, "On this phone", "इस फ़ोन पर")) }
                items(mine, key = { it.id }) { b -> BookRow(b, lang) { kid.go(Route.Book(b.id)) }; Spacer(Modifier.height(10.dp)) }
            }
            item {
                SectionTitle(tr(lang, "Try a sample book", "नमूना किताब आज़माओ"))
                val packs = remember(vm.allPacks) { listOf("class6_science", "class6_social", "class6_maths").mapNotNull { vm.pack(it) } }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    packs.forEach { p ->
                        OutlinedButton({ kid.go(Route.Book(shelf.sample(p, lang))) }, Modifier.heightIn(min = 48.dp)) { Text(p.titleIn(lang)) }
                    }
                }
                if (packs.isEmpty()) Text(tr(lang, "The sample books are still opening…", "नमूना किताबें खुल रही हैं…"), style = MaterialTheme.typography.bodySmall)
            }
            item { Spacer(Modifier.navigationBarsPadding()) }
        }
    }
}

/** While scanning: the pages read so far (their first words, so a child sees अनु read them), the next page, done, cancel. */
@Composable
private fun ScanPanel(pages: List<BookPage>, reading: Boolean, lang: String, onNext: () -> Unit, onDone: () -> Unit, onCancel: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().clip(Corner.L).background(c.surfaceContainerLow).padding(16.dp)) {
        val head = if (pages.isEmpty()) tr(lang, "Scanning", "स्कैन") else tr(lang, "${pages.size} page(s) read", "${pages.size} पन्ने पढ़े")
        Text(head, style = MaterialTheme.typography.titleMedium.fit(head), fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
        val tip = tr(lang, "Lay the page flat, hold the phone straight above it, in good light. One page a photo.",
            "पन्ने को सपाट रखो, फ़ोन ठीक ऊपर सीधा, अच्छी रोशनी में। एक फ़ोटो में एक पन्ना।")
        Text(tip, style = MaterialTheme.typography.bodySmall.fit(tip), color = c.onSurfaceVariant)
        pages.takeLast(4).forEach { p ->
            Spacer(Modifier.height(6.dp))
            val first = p.text.lineSequence().map { it.trim() }.firstOrNull { it.length >= 4 }.orEmpty()
            val t = tr(lang, "Page ${p.no}: ", "पन्ना ${p.no}: ") + first
            Text("✓ $t", style = MaterialTheme.typography.bodyMedium.fit(t), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(12.dp))
        if (reading) {
            val t = tr(lang, "Reading page ${pages.size + 1}…", "पन्ना ${pages.size + 1} पढ़ रही हूँ…")
            Text(t, style = MaterialTheme.typography.bodyMedium.fit(t), modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(Modifier.fillMaxWidth())
        } else {
            Button(onNext, Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(if (pages.isEmpty()) tr(lang, "📷  Take a page", "📷  पन्ने की फ़ोटो लो") else tr(lang, "📷  Next page", "📷  अगला पन्ना"))
            }
            if (pages.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                FilledTonalButton(onDone, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(tr(lang, "✓  Done: make my book", "✓  हो गया: मेरी किताब बनाओ")) }
            }
            TextButton(onCancel, Modifier.align(Alignment.End).heightIn(min = 48.dp)) { Text(tr(lang, "Cancel", "रद्द करो")) }
        }
    }
}

@Composable
private fun AddTile(emoji: String, text: String, color: Long, modifier: Modifier, onClick: () -> Unit) {
    TapCard(onClick, modifier, color = soft(color), label = text) {
        Column(Modifier.fillMaxWidth().padding(vertical = 18.dp, horizontal = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(emoji, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(6.dp))
            Text(text, style = MaterialTheme.typography.titleSmall.fit(text), fontWeight = FontWeight.Bold, color = onSoft(color))
        }
    }
}

@Composable
private fun BookRow(b: Book, lang: String, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val sub = listOfNotNull(subjectName(b.tags.subject, lang), tr(lang, "${b.pages.size} pages", "${b.pages.size} पन्ने"),
        tr(lang, "${b.chapters.size} parts", "${b.chapters.size} भाग"), if (!b.saved) tr(lang, "not saved", "सेव नहीं") else null).joinToString(" · ")
    TapCard(onClick, Modifier.fillMaxWidth(), color = c.surfaceContainerHigh, label = "${b.title}, $sub") {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (b.kind == Book.PDF) "📄" else "🖼️", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(b.title, style = MaterialTheme.typography.titleMedium.fit(b.title), fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(sub, style = MaterialTheme.typography.bodySmall.fit(sub), color = c.onSurfaceVariant)
            }
        }
    }
}

private fun subjectName(s: String?, lang: String): String? = when (s) {
    "maths" -> tr(lang, "Maths", "गणित"); "science" -> tr(lang, "Science", "विज्ञान"); "social" -> tr(lang, "Social science", "सामाजिक विज्ञान")
    "english" -> tr(lang, "English", "अंग्रेज़ी"); "hindi" -> tr(lang, "Hindi", "हिंदी"); else -> null
}

private enum class BookTool { SUMMARY, QUIZ, VIVA, ASK, PAGES }

/**
 * One book: its tags, one chapter at a time, and the utilities on that chapter (summary, quiz, viva, ask, the pages as
 * read). Leaving a book that was not saved asks "इसे आगे के लिए सेव करें?"; no deletes it at once.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookScreen(vm: ChatViewModel, kid: KidViewModel, id: String) {
    val lang = vm.lang
    val c = MaterialTheme.colorScheme
    val shelf = kid.shelf
    var book by remember(id) { mutableStateOf(shelf.store.load(id)) }
    // back from अनु's lesson: read the book again for the stars it just kept
    androidx.lifecycle.compose.LifecycleResumeEffect(id) { book = shelf.store.load(id); onPauseOrDispose { } }
    LaunchedEffect(vm.lesson) { if (vm.lesson == null) book = shelf.store.load(id) }
    val b = book
    var ask by remember { mutableStateOf(false) }
    val leave: () -> Unit = { if (b != null && !b.saved) ask = true else kid.back() }
    BackHandler(b != null && !b.saved) { ask = true }
    if (ask && b != null) SaveDialog(b, lang, onSave = { name -> shelf.store.keep(b.id, name); shelf.refresh(); ask = false; kid.back() },
        onDrop = { shelf.store.delete(b.id); shelf.refresh(); ask = false; kid.back() }, onDismiss = { ask = false })
    var confirmDelete by remember { mutableStateOf(false) }
    if (confirmDelete && b != null) AlertDialog({ confirmDelete = false },
        title = { Text(tr(lang, "Delete this book?", "यह किताब हटाएँ?")) },
        text = { Text(tr(lang, "Its pages and text go from this phone.", "इसके पन्ने और लिखा हुआ इस फ़ोन से हट जाएगा।")) },
        confirmButton = { TextButton({ shelf.store.delete(b.id); shelf.refresh(); confirmDelete = false; kid.back() }) { Text(tr(lang, "Delete", "हटाओ")) } },
        dismissButton = { TextButton({ confirmDelete = false }) { Text(tr(lang, "Keep", "रहने दो")) } })

    Column(Modifier.fillMaxSize()) {
        KidTopBar(b?.title ?: tr(lang, "Book", "किताब"), lang, onBack = leave, emoji = "📖") {
            if (b != null && b.kind != Book.SAMPLE) IconButton({ confirmDelete = true }) { Icon(Icons.Rounded.Delete, tr(lang, "Delete this book", "यह किताब हटाओ")) }
        }
        if (b == null) { Text(tr(lang, "This book is no longer on the phone.", "यह किताब अब फ़ोन पर नहीं है।"), Modifier.padding(24.dp)); return@Column }
        var ch by remember(id) { mutableIntStateOf(0) }
        var tool by remember(id) { mutableStateOf<BookTool?>(null) }
        val chapter = b.chapters.getOrNull(ch) ?: b.chapters.firstOrNull()
        val pages = remember(b, chapter) { chapter?.let { b.chapterPages(it) } ?: b.pages }
        val terms = remember(pages) { BookTagger.tag(pages.joinToString("\n") { it.text }).terms.ifEmpty { b.tags.terms } }
        val bookLang = b.tags.lang
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 28.dp)) {
            item {
                // what अनु found, said by अनु: the tags make the book feel read, not just stored
                val found = buildString {
                    append(tr(lang, "I read ${b.pages.size} pages", "मैंने ${b.pages.size} पन्ने पढ़े"))
                    subjectName(b.tags.subject, lang)?.let { append(tr(lang, ". It looks like $it", "। यह $it लगती है")) }
                    append(tr(lang, ", in ${b.chapters.size} parts.", ", ${b.chapters.size} भागों में।"))
                    if (b.tags.terms.isNotEmpty()) append(tr(lang, " Main words: ", " मुख्य शब्द: ") + b.tags.terms.take(5).joinToString(", ") + "।".takeIf { lang == "hi" }.orEmpty())
                }
                AnuCard(found, lang, Modifier.padding(top = 4.dp))
                if (!b.saved) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton({ ask = true }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr(lang, "Save for later", "आगे के लिए सेव करो")) }
                }
                if (b.chapters.size > 1) {
                    SectionTitle(tr(lang, "One part at a time", "एक बार में एक भाग"))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(b.chapters.size) { i ->
                            FilterChip(i == ch, { ch = i; tool = null }, { Text(b.chapters[i].title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                Modifier.heightIn(min = 48.dp))
                        }
                    }
                }
                // Phase 2 "किताब दो, अनु पढ़ाए + quiz": अनु teaches this part a sentence or two at a time, with a question
                // on each (LearnScreen, BookLesson); the main thing to do with a book, so the big button
                Spacer(Modifier.height(14.dp))
                val part = (b.chapters.indexOf(chapter).takeIf { it >= 0 } ?: 0) + 1
                val got = b.stars[part]
                val teach = tr(lang, "Learn this part with Anu", "अनु से यह भाग पढ़ो")
                TapCard({ vm.closeLearn(); kid.go(Route.Learn(BookLesson.packId(b.id), part)) }, Modifier.fillMaxWidth(),
                    color = c.primary, shape = Corner.L, label = teach + (got?.let { tr(lang, ", best $it stars", ", अब तक $it सितारे") } ?: "")) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Anu(AnuMood.HELLO, Modifier.size(44.dp), lang)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(teach, style = MaterialTheme.typography.titleMedium.fit(teach), fontWeight = FontWeight.Bold, color = c.onPrimary)
                            val sub = got?.let { tr(lang, "Best so far: ⭐ $it", "अब तक: ⭐ $it") } ?: tr(lang, "A little at a time, with questions", "थोड़ा-थोड़ा, सवालों के साथ")
                            Text(sub, style = MaterialTheme.typography.bodySmall.fit(sub), color = c.onPrimary.copy(alpha = 0.9f))
                        }
                        Icon(Icons.Rounded.PlayArrow, null, tint = c.onPrimary, modifier = Modifier.size(30.dp))
                    }
                }
                SectionTitle(tr(lang, "More with this book", "किताब के साथ और"))
                val tools = listOf(
                    Triple(BookTool.SUMMARY, "📝", tr(lang, "Summary", "सारांश")),
                    Triple(BookTool.QUIZ, "❓", tr(lang, "Quiz", "क्विज़")),
                    Triple(BookTool.VIVA, "🎤", tr(lang, "Viva", "मौखिक परीक्षा")),
                    Triple(BookTool.ASK, "💬", tr(lang, "Ask", "पूछो")),
                    Triple(BookTool.PAGES, "📄", tr(lang, "Pages read", "पढ़े पन्ने")),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    tools.forEach { (t, e, name) ->
                        FilterChip(tool == t, { tool = if (tool == t) null else t }, { Text("$e  $name") }, Modifier.heightIn(min = 48.dp))
                    }
                }
                Spacer(Modifier.height(14.dp))
                when (tool) {
                    BookTool.SUMMARY -> SummaryPart(pages, bookLang, lang)
                    BookTool.QUIZ -> QuizPart(pages, terms, lang)
                    BookTool.VIVA -> VivaPart(vm, pages, terms, bookLang, lang)
                    BookTool.ASK -> AskPart(vm, pages, bookLang, lang)
                    BookTool.PAGES -> PagesPart(pages, lang)
                    null -> {}
                }
            }
            item { Spacer(Modifier.navigationBarsPadding()) }
        }
    }
}

@Composable
private fun SaveDialog(b: Book, lang: String, onSave: (String) -> Unit, onDrop: () -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(b.title) }
    AlertDialog(onDismiss,
        title = { Text(tr(lang, "Save this for later?", "इसे आगे के लिए सेव करें?")) },
        text = {
            Column {
                Text(tr(lang, "Saved books stay in My books on this phone. If not, it goes when you leave.", "सेव की गई किताब इसी फ़ोन पर मेरी किताबें में रहेगी। नहीं तो, बाहर जाते ही हट जाएगी।"))
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(name, { name = it }, label = { Text(tr(lang, "Name", "नाम")) }, singleLine = true)
            }
        },
        confirmButton = { Button({ onSave(name) }) { Text(tr(lang, "Yes, save", "हाँ, सेव करो")) } },
        dismissButton = { TextButton(onDrop) { Text(tr(lang, "No", "नहीं")) } })
}

/** "पन्ना 3": where a line came from. */
@Composable
private fun PageTag(no: Int, lang: String) {
    Text(tr(lang, "page $no", "पन्ना $no"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun SummaryPart(pages: List<BookPage>, bookLang: String, lang: String) {
    val lines = remember(pages) { BookStudy.summary(pages, 5) }
    val sp = LocalReplay.current
    if (lines.isEmpty()) { Text(tr(lang, "Too little text here for a summary.", "सारांश के लिए यहाँ बहुत कम लिखा है।")); return }
    Column(Modifier.fillMaxWidth()) {
        OutlinedButton({ sp?.speak(SCREEN_SPEECH, lines.joinToString(" ") { it.text }, bookLang) }, Modifier.heightIn(min = 48.dp)) {
            Text(tr(lang, "🔊 Anu, read it to me", "🔊 अनु, सुनाओ"))
        }
        Spacer(Modifier.height(8.dp))
        lines.forEach { l ->
            Column(Modifier.padding(vertical = 6.dp)) {
                Text("•  " + l.text, style = MaterialTheme.typography.bodyLarge.fit(l.text))
                PageTag(l.page, lang)
            }
        }
        Text(tr(lang, "These are your book's own sentences, the ones that carry its main words.", "ये तुम्हारी किताब के अपने वाक्य हैं, जिनमें उसके मुख्य शब्द आते हैं।"),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun QuizPart(pages: List<BookPage>, terms: List<String>, lang: String) {
    val qs = remember(pages, terms) { BookStudy.quiz(pages, terms, 5) }
    if (qs.isEmpty()) { Text(tr(lang, "Not enough key words here for a quiz yet. Try a longer part.", "क्विज़ के लिए यहाँ अभी काफ़ी शब्द नहीं हैं। कोई लंबा भाग चुनो।")); return }
    var k by remember(qs) { mutableIntStateOf(0) }
    var picked by remember(qs, k) { mutableStateOf<String?>(null) }
    // the hint ladder (HintLadder, Phase 2): a wrong choice is crossed out and the page is named; the answer shows
    // only after a second wrong choice (or when one choice is left)
    var struck by remember(qs, k) { mutableStateOf(emptyList<String>()) }
    var score by remember(qs) { mutableIntStateOf(0) }
    val c = MaterialTheme.colorScheme
    if (k >= qs.size) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Anu(if (score * 2 >= qs.size) AnuMood.CHEER else AnuMood.HELLO, Modifier.size(110.dp), lang)
            val t = tr(lang, "$score of ${qs.size} right!", "${qs.size} में से $score सही!")
            Text(t, style = MaterialTheme.typography.titleLarge.fit(t), fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Button({ k = 0; score = 0 }, Modifier.heightIn(min = 48.dp)) { Text(tr(lang, "Again", "फिर से")) }
        }
        return
    }
    val q = qs[k]
    Column(Modifier.fillMaxWidth()) {
        Text(tr(lang, "Question ${k + 1} of ${qs.size}", "सवाल ${k + 1} / ${qs.size}"), style = MaterialTheme.typography.labelLarge, color = c.primary)
        Spacer(Modifier.height(6.dp))
        Text(q.question, style = MaterialTheme.typography.titleMedium.fit(q.question), modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(10.dp))
        q.options.forEach { o ->
            val state = when { picked == null -> if (o in struck) 2 else 0; o == q.answer -> 1; o == picked || o in struck -> 2; else -> 0 }
            val bg = when (state) { 1 -> soft(0xFF2E7D32); 2 -> soft(0xFFEF6C00); else -> c.surfaceContainerHigh }
            val mark = when (state) { 1 -> " ✓"; 2 -> " ✗"; else -> "" }
            TapCard({ if (picked == null && o !in struck) when {
                    o == q.answer -> { picked = o; score++ }
                    struck.isEmpty() && q.options.size - 1 >= 2 -> struck = struck + o
                    else -> picked = o
                } }, Modifier.fillMaxWidth().padding(vertical = 4.dp), color = bg,
                label = o + when (state) { 1 -> tr(lang, ", right", ", सही"); 2 -> tr(lang, ", not this", ", यह नहीं"); else -> "" }) {
                Text(o + mark, style = MaterialTheme.typography.titleMedium.fit(o), modifier = Modifier.padding(16.dp))
            }
        }
        if (picked == null && struck.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            val t = tr(lang, "Not this one. Read page ${q.page} again: the answer is there. Try again.",
                "यह नहीं। पन्ना ${q.page} फिर से पढ़ो: जवाब वहीं है। फिर से कोशिश करो।")
            Text("💡 $t", style = MaterialTheme.typography.bodyLarge.fit(t), modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        if (picked != null) {
            val right = picked == q.answer
            val t = if (right) tr(lang, "Right! Your book says:", "सही! तुम्हारी किताब में लिखा है:") else tr(lang, "Not quite. Your book says:", "ऐसा नहीं। तुम्हारी किताब में लिखा है:")
            Spacer(Modifier.height(8.dp))
            Text(t, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = if (right) Color(0xFF0E7A50) else c.onSurface)
            Text(q.sentence, style = MaterialTheme.typography.bodyMedium.fit(q.sentence))
            PageTag(q.page, lang)
            Spacer(Modifier.height(8.dp))
            Button({ k++ }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(if (k + 1 < qs.size) tr(lang, "Next", "अगला") else tr(lang, "See score", "नतीजा देखो")) }
        }
    }
}

/** Viva / mock interview: अनु asks aloud, the child answers by voice or typing, the answer is checked against the page. */
@Composable
private fun VivaPart(vm: ChatViewModel, pages: List<BookPage>, terms: List<String>, bookLang: String, lang: String) {
    val qs = remember(pages, terms) { BookStudy.viva(pages, terms, 5) }
    if (qs.isEmpty()) { Text(tr(lang, "No viva questions here yet. Try a longer part.", "यहाँ अभी मौखिक सवाल नहीं बने। कोई लंबा भाग चुनो।")); return }
    var k by remember(qs) { mutableIntStateOf(0) }
    var answer by remember(qs, k) { mutableStateOf("") }
    var judged by remember(qs, k) { mutableStateOf<BookStudy.Judged?>(null) }
    var safe by remember(qs, k) { mutableStateOf<ChildSafety.Card?>(null) }
    val sp = LocalReplay.current
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    if (k >= qs.size) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Anu(AnuMood.CHEER, Modifier.size(110.dp), lang)
            Text(tr(lang, "Viva done! Well spoken.", "मौखिक परीक्षा पूरी! बढ़िया बोला।"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Button({ k = 0 }, Modifier.heightIn(min = 48.dp)) { Text(tr(lang, "Again", "फिर से")) }
        }
        return
    }
    val q = qs[k]
    // अनु asks each question aloud, like an examiner
    LaunchedEffect(q) { sp?.speak(ANU_SPEECH, q.question, bookLang) }
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AnuTalking(sp?.speaking == ANU_SPEECH, sp?.word, Modifier.size(84.dp), mood = AnuMood.THINK, listening = vm.listening, lang = lang)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(tr(lang, "Question ${k + 1} of ${qs.size}", "सवाल ${k + 1} / ${qs.size}"), style = MaterialTheme.typography.labelLarge, color = c.primary)
                Text(q.question, style = MaterialTheme.typography.titleMedium.fit(q.question), fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(answer, { answer = it }, Modifier.weight(1f), placeholder = { Text(tr(lang, "Say or type your answer", "उत्तर बोलो या लिखो")) }, enabled = judged == null)
            IconButton({
                if (vm.listening) vm.stopListening()
                else if (!vm.listenTo(bookLang) { t -> answer = t; safe = vm.safety(t); if (safe == null) judged = BookStudy.judge(t, q.expected) })
                    android.widget.Toast.makeText(ctx, tr(lang, "The microphone needs Anu's brain: open Ask once to load it.", "बोलने के लिए पहले 'पूछो' एक बार खोलो।"), android.widget.Toast.LENGTH_LONG).show()
            }, Modifier.size(56.dp), enabled = judged == null) {
                Icon(Icons.Rounded.Mic, if (vm.listening) tr(lang, "Stop", "रोको") else tr(lang, "Speak the answer", "उत्तर बोलो"), tint = if (vm.listening) Color(0xFF2E7D32) else c.primary)
            }
            IconButton({ if (answer.isNotBlank()) { safe = vm.safety(answer); if (safe == null) judged = BookStudy.judge(answer, q.expected) } }, Modifier.size(56.dp), enabled = judged == null && answer.isNotBlank()) {
                Icon(Icons.AutoMirrored.Rounded.Send, tr(lang, "Check", "जाँचो"))
            }
        }
        safe?.let { SafetyNote(it) }
        judged?.let { j ->
            Spacer(Modifier.height(10.dp))
            val (t, col) = when (j.verdict) {
                BookStudy.Verdict.GOOD -> tr(lang, "Very good! You covered the main points.", "बहुत बढ़िया! मुख्य बातें आ गईं।") to Color(0xFF0E7A50)
                BookStudy.Verdict.PART -> tr(lang, "Good start. A little more:", "अच्छी शुरुआत। थोड़ा और:") to Color(0xFF9A6400)
                BookStudy.Verdict.MISS -> tr(lang, "Let's see what your book says:", "चलो देखें तुम्हारी किताब क्या कहती है:") to c.onSurface
            }
            LaunchedEffect(j) { sp?.speak(ANU_SPEECH, t, lang) }
            Text(t, style = MaterialTheme.typography.titleSmall.fit(t), fontWeight = FontWeight.Bold, color = col)
            if (j.missing.isNotEmpty() && j.verdict != BookStudy.Verdict.GOOD)
                Text(tr(lang, "Words to add: ", "ये शब्द भी जोड़ो: ") + j.missing.joinToString(", "), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(6.dp))
            TapCard({}, Modifier.fillMaxWidth(), color = c.surfaceContainerHigh) {
                Column(Modifier.padding(14.dp)) { Text(q.expected, style = MaterialTheme.typography.bodyMedium.fit(q.expected)); PageTag(q.page, lang) }
            }
            Spacer(Modifier.height(8.dp))
            Button({ k++ }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(tr(lang, "Next question", "अगला सवाल")) }
        }
    }
}

@Composable
private fun AskPart(vm: ChatViewModel, pages: List<BookPage>, bookLang: String, lang: String) {
    var q by remember { mutableStateOf("") }
    var safe by remember { mutableStateOf<ChildSafety.Card?>(null) }
    var hits by remember { mutableStateOf<List<BookStudy.Line>?>(null) }
    val sp = LocalReplay.current
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(q, { q = it }, Modifier.weight(1f), placeholder = { Text(tr(lang, "Ask about this part", "इस भाग के बारे में पूछो")) })
            IconButton({ safe = vm.safety(q); hits = if (safe != null) null else BookStudy.ask(q, pages); hits?.firstOrNull()?.let { sp?.speak(SCREEN_SPEECH, it.text, bookLang) } }, Modifier.size(56.dp), enabled = q.isNotBlank()) {
                Icon(Icons.AutoMirrored.Rounded.Send, tr(lang, "Ask", "पूछो"))
            }
        }
        safe?.let { SafetyNote(it) }
        hits?.let { h ->
            Spacer(Modifier.height(10.dp))
            if (h.isEmpty()) Text(tr(lang, "I could not find this in your book's pages. Ask in other words, or ask in the chat.",
                "यह तुम्हारी किताब के इन पन्नों में नहीं मिला। दूसरे शब्दों में पूछो, या चैट में पूछो।"), style = MaterialTheme.typography.bodyMedium)
            else {
                Text(tr(lang, "From your book:", "तुम्हारी किताब से:"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                h.forEach { l -> Column(Modifier.padding(vertical = 6.dp)) { Text(l.text, style = MaterialTheme.typography.bodyLarge.fit(l.text)); PageTag(l.page, lang) } }
            }
        }
    }
}

@Composable
private fun PagesPart(pages: List<BookPage>, lang: String) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        Text(tr(lang, "What I read on each page. If a page reads wrong, take a clearer photo of it.", "हर पन्ने पर मैंने यह पढ़ा। कोई पन्ना ग़लत पढ़ा गया हो तो उसकी साफ़ फ़ोटो लो।"),
            style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        pages.forEach { p ->
            Spacer(Modifier.height(8.dp))
            androidx.compose.material3.Surface(shape = Corner.M, border = BorderStroke(1.dp, c.outlineVariant)) {
                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                    PageTag(p.no, lang)
                    Text(p.text.take(1200), style = MaterialTheme.typography.bodySmall.fit(p.text))
                }
            }
        }
    }
}

/** The fixed child-safety card (SDK ChildSafety, hand-over 2) for something a child typed or said here: shown as
 *  written and read aloud in Devanagari for a Hindi or Hinglish card. Nothing is graded or searched. */
@Composable
private fun SafetyNote(card: ChildSafety.Card) {
    val sp = LocalReplay.current
    LaunchedEffect(card) { sp?.speak(ANU_SPEECH, if (card.lang == "en") card.text else card.textHi, if (card.lang == "en") "en" else "hi") }
    androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = Corner.L, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text(card.title, style = MaterialTheme.typography.titleMedium.fit(card.title), fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(card.text, style = MaterialTheme.typography.bodyLarge.fit(card.text))
        }
    }
}
