package ai.anulm.mobile

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * The kid app: onboarding, then the home for the child's class, subjects, chapters, progress, settings and the
 * "see it move" animations; Learn, Practice and the answer-sheet check (LearnUi.kt) and the chat (Ui.kt's AnuApp)
 * are places in it. Screens slide in from the right going deeper and back from the left.
 */
@Composable
fun KidApp(vm: ChatViewModel, kid: KidViewModel) {
    val lang = vm.lang
    val nav = kid.nav
    // Work for the chat that needs the packs, which load with the model: done as soon as they are there.
    var pending by remember { mutableStateOf<(() -> Boolean)?>(null) }
    LaunchedEffect(vm.allPacks, vm.otherPacks, pending) { pending?.let { if (it()) pending = null } }
    // "मेरी किताबें में जोड़ो" under a photo read in the chat
    LaunchedEffect(vm.booksChanged) { if (vm.booksChanged > 0) kid.shelf.refresh() }
    LaunchedEffect(vm.wantBooks) { if (vm.wantBooks) { vm.wantBooks = false; kid.go(Route.Books) } }
    // Anything learned (Learn, Practice) counts as a study day in the calendar.
    val progressVersion by vm.progress.version.collectAsState()
    LaunchedEffect(progressVersion) { if (progressVersion > 0) kid.studied() }

    BackHandler(enabled = nav.canBack) { kid.back() }
    // Free questions are answered from the child's class books (all books when the class has none yet), not from
    // another class's book that happens to share a word.
    LaunchedEffect(kid.profile.classNo, kid.subjects, kid.loaded) {
        if (kid.loaded && !kid.devChat) vm.setClassPacks(kid.classSubjects.map { it.packId }.toSet().ifEmpty { kid.subjects.map { it.packId }.toSet() }.ifEmpty { null })
        vm.setPackClass(if (kid.devChat) null else kid.profile.classNo)
    }

    LaunchedEffect(kid.profile.readAloud, kid.devChat) { vm.readAloud = kid.profile.readAloud && !kid.devChat }
    LaunchedEffect(kid.profile.learnStyle, kid.devChat) { vm.learnStyle = if (kid.devChat) LearnStyle.FULL else kid.profile.learnStyle }
    LaunchedEffect(kid.profile.voiceSpeed, kid.profile.classNo) { vm.speaker.rate = kid.profile.speechRate() }
    LaunchedEffect(kid.profile.voice) { vm.speaker.voice = kid.profile.voice }
    LaunchedEffect(kid.profile.phoneVoiceHi, kid.profile.phoneVoiceEn) { vm.speaker.picked = PhoneVoices.picked(kid.profile) }

    val actions = remember(vm, kid) { KidActions(vm, kid) { pending = it } }
    // a screen read aloud by "फिर सुनाओ" stops when the child goes to another screen
    LaunchedEffect(nav.top) { if (vm.speaker.speaking == SCREEN_SPEECH) vm.speaker.stop() }
    // The daily goal's minutes (Goals.kt): on a study screen, with the app in front, while the child touched the
    // screen in the last two minutes or अनु is speaking or listening; a phone left lying on a lesson does not count.
    var touched by remember { mutableStateOf(System.currentTimeMillis()) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val front by lifecycle.currentStateFlow.collectAsState()
    val counting = Goals.counts(nav.top) && !kid.devChat && front.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
    LaunchedEffect(counting) {
        while (counting) {
            kotlinx.coroutines.delay(STUDY_TICK_S * 1000L)
            val active = System.currentTimeMillis() - touched < IDLE_MS || vm.speaker.speaking != null || vm.listening || vm.busy
            if (active) kid.studySeconds(STUDY_TICK_S)
        }
    }
    // A Surface, so every text gets the theme's colour on the dark theme too (not black on dark).
    // home ends an open lesson or practice set as back does (progress saved): left open, the chat screen drew the
    // finished lesson over itself the next time "पूछो" was tapped (21 Dec, on the OPPO)
    val goHome: (() -> Unit)? = if (NavState.depth(nav.top) >= 2 && !kid.devChat) { { vm.speaker.stop(); vm.closeLearn(); vm.closePractice(); kid.go(Route.Home) } } else null
    androidx.compose.runtime.CompositionLocalProvider(LocalReplay provides vm.speaker, LocalGoHome provides goHome) {
    androidx.compose.material3.Surface(Modifier.fillMaxSize().pointerInput(Unit) {
        // every touch, seen before the screens get it and not used up (the study clock above)
        awaitPointerEventScope { while (true) { awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial); touched = System.currentTimeMillis() } }
    }, color = MaterialTheme.colorScheme.background) {
    // tablets: the window's width class for the screens below; on a wide window the tabs go down the side
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
    val wide = WidthClass.of(maxWidth)
    // the first screen keeps only camera, microphone and typing below; the tabs are on the old home ("सब कुछ") and the others
    val tabs = (nav.top in NavState.TABS && nav.top != Route.Home || nav.top == Route.Explore) && !kid.devChat
    androidx.compose.runtime.CompositionLocalProvider(LocalWidthClass provides wide) {
    Row(Modifier.fillMaxSize()) {
      if (tabs && wide == WidthClass.EXPANDED) KidTabRail(nav.top, lang) { r -> vm.speaker.stop(); kid.tab(r) }
      Column(Modifier.weight(1f).fillMaxHeight()) {
        AnimatedContent(modifier = Modifier.weight(1f), targetState = nav.top, label = "kid-nav", transitionSpec = {
            val fwd = NavState.depth(targetState) > NavState.depth(initialState) ||
                (NavState.depth(targetState) == NavState.depth(initialState) && kid.nav.forward)
            val d = 320
            (slideInHorizontally(tween(d)) { w -> if (fwd) w / 4 else -w / 4 } + fadeIn(tween(d)))
                .togetherWith(slideOutHorizontally(tween(d)) { w -> if (fwd) -w / 6 else w / 6 } + fadeOut(tween(d / 2)))
        }) { r ->
            // a big screen: the content centred at a width that reads well (Adaptive.kt); a phone is narrower than both
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = ContentWidth.of(r)).fillMaxSize()) {
            when (r) {
                Route.Onboarding -> VoiceOnboarding(vm, kid, onDone = { p -> kid.finishOnboarding(p); vm.closeTutorial() })
                Route.Home -> AnuHome(vm, kid, actions)
                Route.Explore -> KidHome(vm, kid, actions)
                Route.Check -> CheckScreen(vm, kid, actions)
                Route.Me -> MeScreen(vm, kid)
                is Route.Subject -> SubjectScreen(vm, kid, r.packId, actions)
                is Route.Chapter -> ChapterScreen(vm, kid, r.packId, r.no, actions)
                is Route.Progress -> ProgressScreen(vm, kid, r.packId)
                Route.Settings -> SettingsScreen(vm, kid)
                Route.Models -> ModelsScreen(vm, kid)
                Route.Memory -> MemoryScreen(vm, kid)
                Route.Parents -> ParentsScreen(vm, kid)
                Route.Reading -> ReadingScreen(vm, kid)
                Route.English -> EnglishScreen(vm, kid)
                Route.Todo -> TodoScreen(vm, kid)
                Route.MyGoals -> GoalsScreen(vm, kid)
                Route.MyDiary -> DiaryScreen(vm, kid)
                Route.LevelCheck -> LevelCheckScreen(vm, kid, actions)
                Route.CopyWork -> CopyWorkScreen(vm, kid)
                is Route.Dictation -> DictationScreen(vm, kid, r.of)
                is Route.ReadBasics -> ReadBasicsScreen(vm, kid, r.of, r.id)
                is Route.Games -> when (r.game) { "teach" -> TeachScreen(vm, kid); "build" -> WordBuildScreen(vm, kid, r.id ?: "hi"); "shop" -> ShopScreen(vm, kid); "clock" -> ClockScreen(vm, kid, Clock.step(r.id)); "calendar" -> DayCalendarScreen(vm, kid, DayCalendar.step(r.id)); "measure" -> MeasureScreen(vm, kid, Measure.step(r.id)); "shapes" -> ShapesScreen(vm, kid, Shapes.step(r.id)); "tales" -> TalesScreen(vm, kid, r.id); "wordplay", "enwords", "india" -> WordPlayScreen(vm, kid, r.id, WordPlay.Pack.entries.first { it.game == r.game }); "tables" -> TablesScreen(vm, kid, r.id?.toIntOrNull()?.takeIf { it in Tables.ALL }); "mystery" -> MysteryScreen(vm, kid, r.id.orEmpty()); else -> GamesScreen(vm, kid) }
                is Route.Basics -> if (r.skill == null) BasicsPathScreen(vm, kid) else BasicsScreen(vm, kid, r.skill)
                is Route.Words -> if (r.topic == null) WordTopicsScreen(vm, kid) else WordQuizScreen(vm, kid, r.topic)
                Route.Chat -> ChatPlace(vm, kid)
                is Route.Learn -> NeedsPack(vm, kid, r.packId) {
                    val book = BookLesson.bookId(r.packId) != null   // the child's own book: no practice set or scene
                    LearnScreen(vm, r.packId, r.no, if (book) lang else vm.studyLang(r.packId, r.no), onClose = { kid.back() }, onPractice = if (book) null else { { kid.replace(Route.Practice(r.packId, r.no)) } },
                        onScene = if (Anim.forChapter(r.packId, r.no).isNotEmpty()) { { actions.scene(r.packId, r.no) } } else null)
                }
                is Route.Practice -> NeedsPack(vm, kid, r.packId) { PracticeScreen(vm, r.packId, r.no, if (r.no == null) lang else vm.studyLang(r.packId, r.no), onClose = { kid.back() }) }
                Route.Missed -> kid.missedQuestions(lang).let { refs ->
                    val of = remember(kid.loaded, lang) { refs.firstOrNull()?.lang ?: lang }   // stays when the last one of a language is done
                    MissedScreen(vm, refs, kid.loaded && refs.all { vm.pack(it.packId) != null }, of) { kid.back() }
                }
                is Route.SheetCheck -> NeedsPack(vm, kid, r.packId) { SheetCheckScreen(vm, r.packId, vm.studyLang(r.packId, null), onClose = { kid.back() }) }
                is Route.Scene -> ScenePlayer(vm, kid, r.packId, r.no, r.index)
                Route.Books -> BooksScreen(vm, kid)
                is Route.Book -> BookScreen(vm, kid, r.id)
            }
            }
            }
        }
        // the four bottom tabs (UI point 8), on the four tab screens only: deeper screens keep the whole height
        if (tabs && wide != WidthClass.EXPANDED) KidTabBar(nav.top, lang) { r -> vm.speaker.stop(); kid.tab(r) }
      }
    }
    }
    }
      // अनु at the side while anything is read aloud (AnuTalk.kt); home shows its own अनु card
      Box(Modifier.fillMaxSize().padding(end = 10.dp, bottom = 120.dp), contentAlignment = Alignment.BottomEnd) {
          // also hidden where the screen has its own speaker buttons under the dock's corner (UI C5): words, level check, practice
          val ownSpeakers = nav.top is Route.Words || nav.top == Route.LevelCheck || nav.top is Route.Basics || nav.top is Route.Games || nav.top is Route.ReadBasics || nav.top is Route.Practice || vm.practiceSet != null || vm.live   // hands-free talk shows अनु itself
          AnuDock(vm.speaker, vm.listening, lang, hidden = kid.devChat || nav.top == Route.Home || nav.top == Route.Onboarding || ownSpeakers)
      }
      // first-run tour over the home screen, then the opening over everything on a cold start (Welcome.kt)
      if (kid.showTour && nav.top == Route.Explore) KidTour(lang) { kid.tourDone() }
      if (!kid.splashDone && !kid.devChat) AppSplash(kid.loaded, lang) { kid.splashDone = true }
    }
    }
}

/** What the buttons on the kid screens do; one place, so home, subject and chapter screens agree. */
class KidActions(private val vm: ChatViewModel, private val kid: KidViewModel, private val later: ((() -> Boolean)?) -> Unit) {
    /** A fresh free chat: no subject, no demo. */
    fun askAnything() {
        if (!vm.busy) { vm.closeDemo(); vm.closeScope(); vm.clear() }
        kid.go(Route.Chat)
    }
    /** A question heard on the first screen, asked in the chat as a spoken one (read out, checked for a misheard word). */
    fun askSpoken(text: String, confirmed: Boolean = false) {
        askAnything()
        later { if (vm.assistant != null) { vm.askSpoken(text, confirmed); true } else false }
    }
    /** The first screen's camera: the page scanner, then अनु's guess of what the photo is, to confirm with one tap. */
    fun camera() { vm.photoChoice = true; chatTool("scan") }
    /** Scan a page, check a copy, the voice tutor: the chat's input bar owns the camera and the microphone. */
    fun chatTool(req: String) {
        if (!vm.busy) { vm.closeScope() }
        vm.studyRequest = req
        kid.go(Route.Chat)
    }
    fun subjectChat(packId: String) {
        kid.go(Route.Chat)
        later { if (vm.pack(packId) != null) { vm.openSubjectChat(packId, intro = false); true } else { packOf(packId); false } }
    }
    fun chapterChat(packId: String, no: Int) {
        kid.studied(packId, no, "chat")
        kid.go(Route.Chat)
        later { if (vm.pack(packId) != null) { vm.openChapterChat(packId, no, intro = false); true } else { packOf(packId); false } }
    }
    fun learn(packId: String, no: Int) { kid.studied(packId, no, "learn"); kid.go(Route.Learn(packId, no)) }
    fun practice(packId: String, no: Int?) { kid.studied(packId, no ?: 0, "practice"); kid.go(Route.Practice(packId, no)) }
    fun sheet(packId: String) { kid.studied(); kid.go(Route.SheetCheck(packId)) }
    fun scene(packId: String, no: Int, i: Int = 0) { kid.studied(packId, no, "scene"); kid.go(Route.Scene(packId, no, i)) }
    /** A pack of another class (a chapter opened from a link or after a class change) is read on its own: the chat
     *  waits for it, as NeedsPack does (night check 23 Dec: such a chapter's chat opened as the free chat). */
    private fun packOf(packId: String) { if (vm.allPacks.isNotEmpty()) vm.needPack(packId) }
    fun chapter(packId: String, no: Int) { kid.markOpened(packId, no); kid.go(Route.Chapter(packId, no)) }
}

/** The chat (Ui.kt) under the kid top bar: back goes to the kid screens; the chat keeps its state. Its new-chat and
 *  menu buttons sit in the same bar; an empty chat suggests questions on the open chapter or subject. */
@Composable
private fun ChatPlace(vm: ChatViewModel, kid: KidViewModel) {
    val lang = vm.lang
    if (!kid.nav.canBack) { AnuApp(vm); return }
    val suggest = remember(lang, vm.scopePack, vm.scopeChapter, vm.allPacks, kid.subjects, kid.profile.classNo) { KidSuggest.questions(vm, kid, lang) }
    AnuApp(vm, kidBar = { actions ->
        KidTopBar(vm.scope ?: vm.demo?.titleIn(lang) ?: tr(lang, "Ask anything", "कुछ भी पूछो"), lang,
            onBack = { vm.speaker.stop(); kid.back() }, icon = Icons.AutoMirrored.Rounded.Chat, subject = vm.scopePack?.let { kid.subject(it)?.style },
            say = vm.messages.lastOrNull { !it.user && !it.pending }?.let { m -> m.answer?.text?.ifBlank { null } ?: m.text }?.ifBlank { null } ?: tr(lang, "Ask anything: type, speak, or take a photo.", "कुछ भी पूछो: लिखकर, बोलकर या फ़ोटो से।"),
            actions = actions)
    }, suggest = suggest)
}

/** Questions a child can tap in an empty chat: on the open chapter's topics, the open subject's chapters, or one
 *  topic from each subject of the class. Short, in the screen's language, and askable of the book packs. */
object KidSuggest {
    fun questions(vm: ChatViewModel, kid: KidViewModel, lang: String): List<String> {
        val pack = vm.scopePack
        val no = vm.scopeChapter
        // C14: a topic with no Hindi (an English chapter) is asked in English, not put in the middle of a Hindi sentence
        fun en(t: String) = lang != "hi" || t.none { it in '\u0900'..'\u097F' }
        // a topic inside an English sentence: "Tell me about poles of a magnet" (not "Poles"; "DNA" stays)
        fun about(t: String) = if (en(t)) "Tell me about ${if (t.length > 1 && t[1].isLowerCase()) t.replaceFirstChar { it.lowercaseChar() } else t}"
            else HindiAsk.about(t)   // C13: "संख्याओं के बारे में", not "संख्याएँ के बारे में"
        fun explain(t: String) = if (en(t)) "Explain $t in simple words" else "$t आसान शब्दों में समझाओ"
        if (pack != null) {
            val chs = vm.chapters(pack)
            if (no != null) {
                val ch = chs.firstOrNull { it.no == no } ?: return emptyList()
                val topics = (if (lang == "hi") ch.topicsHi else ch.topics).ifEmpty { ch.topics }.filter { it.isNotBlank() }.distinct()
                return (topics.take(2).map { about(it) } + explain(ch.title(lang)) +
                    if (en(ch.title(lang))) "Give me an example from ${ch.title(lang)}" else "${ch.title(lang)} का एक उदाहरण दो").distinct().take(4)
            }
            return chs.take(4).map { explain(it.title(lang)) }
        }
        // C87: the study questions first, the 7-day plan last
        return kid.classSubjects.ifEmpty { kid.subjects }.mapNotNull { s -> s.chapters.firstOrNull()?.let { ch -> ch.topics(lang).firstOrNull()?.let { about(it) } ?: explain(ch.title(lang)) } }.take(4) +
            tr(lang, "Make my plan", "मेरा प्लान बनाओ")
    }
}

/** Learn, Practice and the sheet check need the subject's pack, which loads with the model: wait for it here. */
@Composable
private fun NeedsPack(vm: ChatViewModel, kid: KidViewModel, packId: String, content: @Composable () -> Unit) {
    if (vm.pack(packId) != null || BookLesson.bookId(packId) != null) { content(); return }
    val lang = vm.lang
    Column(Modifier.fillMaxSize()) {
        KidTopBar(kid.subject(packId)?.title(lang) ?: tr(lang, "Study", "पढ़ाई"), lang, onBack = { kid.back() }, subject = kid.subject(packId)?.style)
        Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(60.dp))
            val st = kid.subject(packId)?.style
            Box(Modifier.size(112.dp).clip(CircleShape).background(if (st != null) subjectBrush(st) else androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary)),
                contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.MenuBook, null, tint = Color.White, modifier = Modifier.size(56.dp))
            }
            Spacer(Modifier.height(20.dp))
            when (vm.load) {
                is ChatViewModel.Load.Missing, is ChatViewModel.Load.Failed -> {
                    // a load that failed is not a missing download: say which, in a child's words
                    val t = if (vm.load is ChatViewModel.Load.Failed)
                        tr(lang, "Your study buddy did not open this time. Open the chat and try again.", "पढ़ाई का साथी इस बार नहीं खुला। चैट खोलकर फिर से कोशिश करो।")
                    else tr(lang, "Your study buddy needs one download first. Open the chat to get it.", "पढ़ाई के साथी को पहले एक बार डाउनलोड करना है। उसके लिए चैट खोलो।")
                    Text(t, style = MaterialTheme.typography.titleMedium.fit(t), textAlign = TextAlign.Center)
                    Spacer(Modifier.height(16.dp))
                    // a real button (it was a small text link): this is the only way on from here
                    Button(onClick = { kid.go(Route.Chat) }, Modifier.heightIn(min = 56.dp).fillMaxWidth(0.8f), shape = Corner.XXL) {
                        Icon(Icons.AutoMirrored.Rounded.Chat, null); Spacer(Modifier.width(10.dp))
                        val b = tr(lang, "Open the chat", "चैट खोलो")
                        Text(b, style = MaterialTheme.typography.titleMedium.fit(b))
                    }
                }
                // a pack of another class (a link, a class change): read on its own; never a wait with no end (TODO 9)
                else -> if (packId in vm.noSuchPacks) {
                    val t = tr(lang, "This book is not on this phone.", "यह किताब इस फ़ोन पर नहीं है।")
                    Text(t, style = MaterialTheme.typography.titleMedium.fit(t), textAlign = TextAlign.Center)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { kid.back() }, Modifier.heightIn(min = 56.dp).fillMaxWidth(0.8f), shape = Corner.XXL) {
                        val b = tr(lang, "Go back", "वापस चलो")
                        Text(b, style = MaterialTheme.typography.titleMedium.fit(b))
                    }
                } else {
                    if (vm.allPacks.isNotEmpty()) LaunchedEffect(packId) { vm.needPack(packId) }
                    SlowWait(tr(lang, "Getting your book ready…", "तुम्हारी किताब तैयार हो रही है…"), lang, 10)   // A23
                }
            }
        }
    }
}

/** The study clock's step, and how long without a touch before it stops counting. */
private const val STUDY_TICK_S = 10
private const val IDLE_MS = 120_000L
