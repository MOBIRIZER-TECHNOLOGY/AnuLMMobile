package ai.anulm.mobile

import ai.anulm.study.DeviceEvents
import ai.anulm.study.EventKey
import ai.anulm.study.EventType
import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Where the kid app is. The chat (Ui.kt's AnuApp) is one of the places, not the whole app. */
sealed interface Route {
    data object Onboarding : Route
    data object Home : Route
    /** "सब कुछ": the old home (subjects, today's lesson, tools, games), from the first screen's dashboard (KidHome.kt). */
    data object Explore : Route
    /** "जाँचो" tab (UI point 8): copy check, page scan and answer-sheet check in one place (CheckScreen.kt). */
    data object Check : Route
    /** "मेरा" tab: progress, tasks, what the app remembers, settings (CheckScreen.kt). */
    data object Me : Route
    data class Subject(val packId: String) : Route
    data class Chapter(val packId: String, val no: Int) : Route
    /** Progress of one subject, or of every subject of the class when [packId] is null. */
    data class Progress(val packId: String? = null) : Route
    data object Settings : Route
    /** AnuLM or Gemma: download, check space and memory, switch, try (ModelsScreen.kt; the Gemma test app). */
    data object Models : Route
    /** "What Anu remembers": the facts the child told and the study diary, to see and delete (MemoryScreen.kt). */
    data object Memory : Route
    /** "बड़ों के लिए": behind a grown-up check, what the app knows about the child, to change (ParentsScreen.kt). */
    data object Parents : Route
    /** "English सीखो": spoken English practice for Hindi speakers (EnglishScreen.kt). */
    data object English : Route
    /** "मेरा गणित का स्तर": the short level check (LevelCheckScreen.kt). */
    data object LevelCheck : Route
    /** "मेरी बुनियाद": the skills to make strong, or one of them when [skill] is set (BasicsScreen.kt). */
    data class Basics(val skill: String? = null) : Route
    /** "कॉपी में हल करो": sums for the notebook, checked from a photo (CopyWorkScreen.kt). */
    data object CopyWork : Route
    /** "इमला": words to write in the notebook, in Hindi or English ([of]); without it, the choice (DictationScreen.kt). */
    data class Dictation(val of: String? = null) : Route
    /** "पढ़ना सीखो" in Hindi or English ([of]): the steps, the "check", or one step by its [id] (ReadBasicsScreen.kt). */
    data class ReadBasics(val of: String = "hi", val id: String? = null) : Route
    /** "खेल": the games, or one of them: "teach", "shop", "build" with the language as [id], "tables", "clock", "calendar", "measure", "shapes", "wordplay", "enwords", "india" and "tales" with the table or the step as [id] or all of them, or "mystery" with the story's (GamesScreen.kt). */
    data class Games(val game: String? = null, val id: String? = null) : Route
    /** "पढ़ने की रफ़्तार": a minute of reading aloud, words right per minute (ReadingScreen.kt). */
    data object Reading : Route
    /** "शब्द सीखो": the word topics, or one topic's quiz when [topic] is set (WordsScreen.kt). */
    data class Words(val topic: String? = null) : Route
    /** "मेरे काम": to-do lists on the phone (TodoScreen.kt). */
    data object Todo : Route
    /** "मेरे लक्ष्य": the daily goal in minutes and the child's own goals (Goals.kt, GoalsScreen.kt). */
    data object MyGoals : Route
    /** "मेरी डायरी": one page a day the child writes (Diary.kt, DiaryScreen.kt). */
    data object MyDiary : Route
    /** The chat screen (free questions, page scan, copy check, voice tutor, a subject's or chapter's chat). */
    data object Chat : Route
    data class Learn(val packId: String, val no: Int) : Route
    data class Practice(val packId: String, val no: Int?) : Route
    /** "छूटे हुए सवाल": the practice questions missed before, of all subjects (MissedQuestions.kt). */
    data object Missed : Route
    data class SheetCheck(val packId: String) : Route
    /** "See it move": the chapter's live animations, starting at scene [index]. */
    data class Scene(val packId: String, val no: Int, val index: Int = 0) : Route
    /** मेरी किताबें: the books the child added (BooksScreen.kt). */
    data object Books : Route
    /** One book the child added, by its id. */
    data class Book(val id: String) : Route
}

/** A back stack, immutable, so the moves are tested on the PC; [forward] says which way the last move went (the
 *  slide animation follows it). */
data class NavState(val stack: List<Route>, val forward: Boolean = true) {
    val top: Route get() = stack.last()
    val canBack: Boolean get() = stack.size > 1

    /** Opens [r] on top; going to the screen already open does nothing; going Home clears the stack. */
    fun go(r: Route): NavState = when {
        r == top -> this
        r == Route.Home -> NavState(listOf(Route.Home), forward = false)
        else -> NavState(stack.filter { it != r } + r, forward = true)
    }

    /** A bottom tab (UI point 8): home alone, or home under the tab, so back from a tab goes home and back again
     *  closes the app. The slide follows the tabs' order. */
    fun tab(r: Route): NavState {
        if (r == top) return this
        val from = TABS.indexOf(stack.lastOrNull { it in TABS } ?: Route.Home)
        val to = TABS.indexOf(r).coerceAtLeast(0)
        return NavState(if (r == Route.Home) listOf(Route.Home) else listOf(Route.Home, r), forward = to > from)
    }

    /** One step back, or null at the root (the activity then closes as usual). */
    fun back(): NavState? = if (canBack) NavState(stack.dropLast(1), forward = false) else null

    /** Swaps the open screen for [r] (the next animation in a row, onboarding done → home). */
    fun replace(r: Route): NavState = NavState(stack.dropLast(1) + r, forward = true)

    companion object {
        /** The four bottom tabs, in order: पढ़ो, जाँचो, बोलो, मेरा. */
        val TABS: List<Route> = listOf(Route.Home, Route.Check, Route.English, Route.Me)
        /** The first screen: the chat alone for adb test runs and `--es open tutorial` (as before the kid app); the
         *  chat over home when opened to listen (Quick Settings tile); onboarding the first time; else home. */
        fun start(onboarded: Boolean, devChat: Boolean, voice: Boolean = false): NavState = when {
            devChat -> NavState(listOf(Route.Chat))
            // a new child talks to अनु first; name, class and board are asked after the first talk (AnuHome)
            !onboarded -> NavState(listOf(Route.Home))
            voice -> NavState(listOf(Route.Home, Route.Chat))
            else -> NavState(listOf(Route.Home))
        }
        /** A route from debug text: home, subject:<pack>, chapter:<pack>:<no>, progress[:<pack>], settings,
         *  scene:<pack>:<no>[:<i>], chat, onboarding, learn:<pack>:<no>, practice:<pack>:<no>; null if not understood. */
        fun route(spec: String): Route? {
            val p = spec.trim().split(':')
            fun n(i: Int) = p.getOrNull(i)?.toIntOrNull()
            return when (p[0]) {
                "home" -> Route.Home
                "explore" -> Route.Explore
                "check" -> Route.Check
                "me" -> Route.Me
                "onboarding" -> Route.Onboarding
                "settings" -> Route.Settings
                "models" -> Route.Models
                "memory" -> Route.Memory
                "parents" -> Route.Parents
                "english" -> Route.English
                "todo" -> Route.Todo
                "goals" -> Route.MyGoals
                "diary" -> Route.MyDiary
                "words" -> Route.Words(p.getOrNull(1))
                "level" -> Route.LevelCheck
                "basics" -> Route.Basics(p.getOrNull(1))
                "copywork" -> Route.CopyWork
                "dictation" -> Route.Dictation(p.getOrNull(1))
                "readbasics" -> Route.ReadBasics(p.getOrNull(1) ?: "hi", p.getOrNull(2))
                "games" -> Route.Games(p.getOrNull(1), p.getOrNull(2))
                "reading" -> Route.Reading
                "chat" -> Route.Chat
                "books" -> Route.Books
                "book" -> p.getOrNull(1)?.let { Route.Book(it) }
                "progress" -> Route.Progress(p.getOrNull(1))
                "subject" -> p.getOrNull(1)?.let { Route.Subject(it) }
                "chapter" -> p.getOrNull(1)?.let { id -> n(2)?.let { Route.Chapter(id, it) } }
                "learn" -> p.getOrNull(1)?.let { id -> n(2)?.let { Route.Learn(id, it) } }
                "practice" -> p.getOrNull(1)?.let { id -> Route.Practice(id, n(2)) }
                "missed" -> Route.Missed
                "sheet" -> p.getOrNull(1)?.let { Route.SheetCheck(it) }
                "scene" -> p.getOrNull(1)?.let { id -> n(2)?.let { Route.Scene(id, it, n(3) ?: 0) } }
                else -> null
            }
        }

        /** The text for [r] that [route] reads back (the back stack is kept this way when Android ends the app in
         *  the background). */
        fun spec(r: Route): String = when (r) {
            Route.Home -> "home"
            Route.Explore -> "explore"
            Route.Check -> "check"
            Route.Me -> "me"
            Route.Onboarding -> "onboarding"
            Route.Settings -> "settings"
            Route.Models -> "models"
            Route.Memory -> "memory"
            Route.Parents -> "parents"
            Route.English -> "english"
            Route.Todo -> "todo"
            Route.MyGoals -> "goals"
            Route.MyDiary -> "diary"
            is Route.Words -> if (r.topic == null) "words" else "words:${r.topic}"
            Route.LevelCheck -> "level"
            is Route.Basics -> if (r.skill == null) "basics" else "basics:${r.skill}"
            Route.CopyWork -> "copywork"
            is Route.Dictation -> listOfNotNull("dictation", r.of).joinToString(":")
            is Route.ReadBasics -> listOfNotNull("readbasics", r.of, r.id).joinToString(":")
            is Route.Games -> listOfNotNull("games", r.game, r.id).joinToString(":")
            Route.Reading -> "reading"
            Route.Chat -> "chat"
            Route.Books -> "books"
            is Route.Book -> "book:${r.id}"
            is Route.Progress -> if (r.packId == null) "progress" else "progress:${r.packId}"
            is Route.Subject -> "subject:${r.packId}"
            is Route.Chapter -> "chapter:${r.packId}:${r.no}"
            is Route.Learn -> "learn:${r.packId}:${r.no}"
            is Route.Practice -> if (r.no == null) "practice:${r.packId}" else "practice:${r.packId}:${r.no}"
            Route.Missed -> "missed"
            is Route.SheetCheck -> "sheet:${r.packId}"
            is Route.Scene -> "scene:${r.packId}:${r.no}:${r.index}"
        }

        /** A saved back stack read back; null if empty or any part is not understood (then the app starts afresh). */
        fun restore(specs: List<String>?): NavState? {
            val rs = specs?.map { route(it) ?: return null }?.takeIf { it.isNotEmpty() } ?: return null
            return NavState(rs, forward = false)
        }

        /** Depth for the slide direction: deeper screens come in from the right. */
        fun depth(r: Route): Int = when (r) {
            Route.Onboarding, Route.Home, Route.Check, Route.Me -> 0
            is Route.Subject, is Route.Progress, Route.Settings, Route.Chat, Route.Explore, Route.English, Route.Todo, Route.Books,
                Route.MyGoals, Route.MyDiary -> 1
            is Route.Chapter, Route.Memory, Route.Parents, is Route.Book -> 2
            is Route.Words -> if (r.topic == null) 2 else 3
            Route.LevelCheck, Route.Reading -> 2
            is Route.Basics -> if (r.skill == null) 2 else 3
            is Route.Games -> if (r.game == null) 2 else 3
            is Route.ReadBasics -> if (r.id == null) 2 else 3
            Route.CopyWork -> 2
            is Route.Dictation -> if (r.of == null) 2 else 3
            else -> 3
        }
    }
}

/**
 * The kid app's state: the profile, the subjects on the phone and where the child is. Lives as long as the
 * activity (survives turning the phone). The model, chat and study logic stay in [ChatViewModel].
 */
class KidViewModel(app: Application, private val saved: androidx.lifecycle.SavedStateHandle) : AndroidViewModel(app) {
    val store = ProfileStore(PrefsKeyValue.of(app))
    /** मेरी किताबें (BooksScreen.kt): books stay on this phone; unsaved ones go when a new session starts. */
    val shelf by lazy { Shelf(app) }
    var profile by mutableStateOf(store.load()); private set
    private val events = DeviceEvents.get(app).log
    var subjects by mutableStateOf<List<KidSubject>>(emptyList()); private set
    var loaded by mutableStateOf(false); private set
    private var navState by mutableStateOf(NavState(listOf(Route.Home)))
    /** Where the child is. Every move is also written to the saved state, so a screen comes back after Android ends
     *  the app in the background (a swipe from recents or a force stop starts at home, as it should). */
    var nav: NavState
        get() = navState
        private set(n) { navState = n; saved[NAV_KEY] = ArrayList(n.stack.map(NavState::spec)); lists.keys.retainAll(n.stack.toSet()) }
    /** C7: the list position of each screen on the back stack, so back lands where the child was, not at the top. */
    private val lists = HashMap<Route, androidx.compose.foundation.lazy.LazyListState>()
    fun listState(r: Route) = lists.getOrPut(r) { androidx.compose.foundation.lazy.LazyListState() }
    private var started = false
    /** Study days, re-read after [studied] so the streak chip moves at once. */
    var days by mutableStateOf(store.studiedDays()); private set

    init {
        viewModelScope.launch {
            val t0 = System.currentTimeMillis()
            val s = withContext(Dispatchers.IO) {
                runCatching { KidCatalog.load(getApplication()) }.onFailure { events.error("catalog", it) }.getOrDefault(emptyList())
            }
            subjects = s; loaded = true
            events.log(EventType.PACK_LOADED, EventKey.CLASS_ID to profile.classNo, EventKey.DURATION_MS to System.currentTimeMillis() - t0)
        }
    }

    /** Called once by the activity: the first screen. */
    /** Started for an adb test run (the chat alone, as before the kid app): the kid app's class scoping stays off. */
    var devChat = false; private set

    fun start(devChat: Boolean, forceOnboarding: Boolean, voice: Boolean = false) {
        if (started) return
        started = true
        this.devChat = devChat
        val back = if (devChat || forceOnboarding || voice || !profile.onboarded) null else NavState.restore(saved.get<ArrayList<String>>(NAV_KEY))
        nav = back ?: NavState.start(profile.onboarded && !forceOnboarding, devChat, voice)
    }

    fun go(r: Route) { nav = nav.go(r) }

    /** A PDF or photos shared to the app, or opened with it: read into a new book, then open it (BooksScreen.kt). */
    fun importShared(pdf: android.net.Uri?, photos: List<android.net.Uri>, lang: String) {
        if (!profile.onboarded) return
        go(Route.Books)
        viewModelScope.launch {
            val id = if (pdf != null) shelf.addPdf(pdf, lang) else if (photos.isNotEmpty()) shelf.addPhotos(photos, lang) else null
            if (id != null) go(Route.Book(id))
        }
    }
    fun tab(r: Route) { nav = nav.tab(r) }
    fun back(): Boolean { val b = nav.back() ?: return false; nav = b; return true }
    fun replace(r: Route) { nav = nav.replace(r) }

    fun save(p: Profile) {
        val before = profile
        store.save(p); profile = store.load()
        ClassEvent.of(before, profile)?.let { events.log(it, EventKey.CLASS_ID to profile.classNo) }
    }
    /** Confetti on the home screen right after onboarding. */
    var welcome by mutableStateOf(false)
    fun finishOnboarding(p: Profile) {
        save(p.copy(onboarded = true)); welcome = true; nav = NavState(listOf(Route.Home), forward = true)
    }
    /** The child has talked with अनु (a question asked, a question answered): a new child is asked their name, class
     *  and board after this, not before (the design doc: as Read Along does). */
    var talkedOnce by mutableStateOf(false); private set
    fun talked() { talkedOnce = true }
    /** The opening has played (once per process; a turned phone does not play it again). */
    var splashDone by mutableStateOf(false)
    /** The first-run tour of the four tabs (Welcome.kt): after onboarding once, and from Settings. */
    var showTour by mutableStateOf(false)
    fun tourDone() { showTour = false; store.kv.putBool(TOUR_SEEN, true) }
    /** Debug and Settings: show onboarding again (nothing is deleted). */
    fun redoOnboarding() { store.reset(); profile = store.load(); nav = NavState(listOf(Route.Onboarding), forward = true) }

    fun studied(packId: String? = null, chapterNo: Int? = null, what: String = "chapter") {
        store.markStudied()
        days = store.studiedDays()
        if (packId != null && chapterNo != null && ownClass(packId)) store.setLast(packId, chapterNo, what)
    }

    /** A pack of the child's class (or any, when the class has none): only those are "where you left off" on the first screen; a
     *  chapter of another class opened by a link left the first screen greeting the child as new (OPPO, 22 Dec 2026). */
    private fun ownClass(packId: String) = classSubjects.isEmpty() || classSubjects.any { it.packId == packId }

    /** The chapter opened last, for the "continue" card (not a study day by itself). */
    /** The skill map (Mastery), the same store as ChatViewModel.skills. */
    val skills = Mastery.Store(store.kv)
    /** What was finished each day, and the grown-ups' PIN (DayReport.kt). */
    val dayLog = DayLog(store.kv)
    val parentPin = ParentPin(store.kv)
    val reviews = Review.Store(store.kv)
    /** Best stars per word topic ("शब्द सीखो"). */
    val words = ai.anulm.mobile.Words.Progress(store.kv)
    /** The maths level found by the check ("level|skill hi|skill en"), or null before the first check. */
    var level by mutableStateOf(store.kv.getString(LEVEL_KEY)); private set
    fun levelFound(r: LevelCheck.Result) {
        val v = "${r.level}|${r.missedSkill.orEmpty()}"
        if (v == level) return
        store.kv.putString(LEVEL_KEY, v); level = v
        events.log(EventType.LESSON_FINISHED, EventKey.LESSON_ID to "level:maths", EventKey.STARS to r.level)
    }
    /** A parent's "remove" in the parents' section: the plan stops adding the basics until the next check. */
    fun clearLevel() { store.kv.putString(LEVEL_KEY, null); level = null; basics.clear(); basicsPassed = emptySet() }
    /** "मेरी बुनियाद" (Basics.kt): what the level check found missing, up to the child's class, and what is strong now. */
    private val basics = Basics.Store(store.kv)
    var basicsPassed by mutableStateOf(basics.passed()); private set
    val basicsPath: List<Basics.Skill> get() = Basics.path(level, profile.classNo)
    val basicsNext: Basics.Skill? get() = basicsPath.firstOrNull { it.id !in basicsPassed }
    fun basicsFinished(id: String, right: Int) {
        if (right >= Basics.PASS) { basics.pass(id); basicsPassed = basics.passed() }
        studied()
        Basics.skill(id)?.let { dayLog.add(DayLog.Kind.BASICS, id, it.hi, it.en, right, Basics.ROUND) }
        events.log(EventType.LESSON_FINISHED, EventKey.LESSON_ID to "basics:$id", EventKey.STARS to right)
    }
    /** Reading-speed results (ReadingMeter.Log); re-read after each so the cards update. */
    val reading = ReadingMeter.Log(store.kv)
    var readingVersion by mutableStateOf(0); private set
    fun readingFinished(level: Int, s: ReadingMeter.Score) {
        reading.add(ReadingMeter.Entry(java.time.LocalDate.now().toEpochDay(), level, s.wcpm, s.accuracy))
        readingVersion++
        dayLog.add(DayLog.Kind.READING, "hi", "पढ़ना", "Reading", s.wcpm, 0)
        studied()
        events.log(EventType.LESSON_FINISHED, EventKey.LESSON_ID to "reading:$level", EventKey.STARS to s.wcpm)
    }
    /** The study plan was removed (parents' section): "आज का पाठ" goes back to following where the child is. */
    fun planCleared() { store.kv.putString(StudyPlan.KEY, null); TodayPlan.replan(store.kv) }

    fun readingCleared() { reading.clear(); readingVersion++; readHi.clear(); readEn.clear() }

    /** "पढ़ना सीखो" (ReadBasics.kt) in one language: its steps, how many the check found fine, and those made strong since. */
    inner class ReadTrack(val of: String) {
        val steps by lazy { ReadBasics.load(getApplication(), of) }
        private val kept = ReadBasics.Store(store.kv, of)
        var found by mutableStateOf(kept.found); private set
        var passed by mutableStateOf(kept.passed()); private set
        val next: ReadBasics.Step? get() = steps.drop(found ?: 0).firstOrNull { it.id !in passed }
        fun checked(n: Int) {
            kept.found = n; found = n
            studied()
            events.log(EventType.LESSON_FINISHED, EventKey.LESSON_ID to "readcheck:$of", EventKey.STARS to n)
        }
        fun finished(s: ReadBasics.Step, right: Int) {
            if (right >= ReadBasics.PASS) { kept.pass(s.id); passed = kept.passed() }
            dayLog.add(DayLog.Kind.LETTERS, "$of:${s.id}", (if (of == "hi") "हिंदी, " else "अंग्रेज़ी, ") + s.hi, (if (of == "hi") "Hindi, " else "English, ") + s.en, right, ReadBasics.ROUND)
            studied()
            events.log(EventType.LESSON_FINISHED, EventKey.LESSON_ID to "readbasics:$of:${s.id}", EventKey.STARS to right)
        }
        fun clear() { kept.clear(); found = null; passed = emptySet() }
    }
    private val readHi = ReadTrack("hi"); private val readEn = ReadTrack("en")
    fun readTrack(of: String) = if (of == "en") readEn else readHi

    /** The child's goals and study minutes (Goals.kt); [studyTime] is re-read after each tick so home's chip moves. */
    val goals = GoalStore(store.kv)
    var dailyGoal by mutableStateOf(goals.daily); private set
    var studyTime by mutableStateOf(goals.time()); private set
    fun pickDailyGoal(minutes: Int) { goals.daily = minutes; dailyGoal = minutes }
    /** [secs] more of study today (KidShell's clock, on study screens only). */
    fun studySeconds(secs: Int) {
        studyTime = goals.addSeconds(java.time.LocalDate.now().toEpochDay(), secs)
        // C34: a day with study minutes is a study day (streak and calendar), the same rule as the diary's "आज की पढ़ाई"
        if (todayMinutes() > 0 && java.time.LocalDate.now() !in days) studied()
    }
    fun todayMinutes(): Int = Goals.minutes(studyTime, java.time.LocalDate.now().toEpochDay())
    /** The parents' "clear what the app knows". */
    fun goalsCleared() { goals.clear(); dailyGoal = 0; studyTime = emptyMap() }
    /** The sums to solve in the notebook (CopyWork.kt): those given before, or new ones at the child's level. */
    fun copyAsks(fresh: Boolean = false): List<String> {
        val kept = CopyWork.Store(store.kv)
        if (fresh || kept.asks.isEmpty()) {
            val path = basicsPath
            val strong = Basics.SKILLS.filter { if (level == null) it.level <= (profile.classNo - 2).coerceAtLeast(2) else it.level <= profile.classNo && (it !in path || it.id in basicsPassed) }
            kept.asks = CopyWork.make(basicsNext, strong)
        }
        return kept.asks
    }
    fun copyWorkDone(lines: List<CopyWork.Line>) {
        val read = lines.count { it.mark != CopyCheck.Mark.UNCLEAR }; if (read == 0) return
        dayLog.add(DayLog.Kind.PRACTICE, "copywork", "कॉपी में लिखे हिसाब", "sums in the notebook", lines.count { it.mark == CopyCheck.Mark.RIGHT }, read)
        studied()
    }
    /** The practice questions missed before in the subjects of the child's class: those in [lang], or else the ones in the other language. */
    fun missedQuestions(lang: String) = MissedQuestions.Store(store.kv).all.filter { r -> classSubjects.any { it.packId == r.packId } }.let { a -> a.filter { it.lang == lang }.ifEmpty { a } }
    /** The words missed before in a dictation or a step of a word game (WeakWords.kt). */
    fun missedWords(key: String) = WeakWords.Store(store.kv, key)
    /** The words of a dictation (Dictation.kt), the ones missed before first; then what the child marked. */
    fun dictationWords(of: String): List<ReadBasics.Item> = readTrack(of).let { t -> Dictation.round(WordBuild.words(t.steps, t.found), missedWords("dictation_$of").weak) }
    fun dictationDone(of: String, marks: Map<String, Boolean>) {
        missedWords("dictation_$of").mark(marks)
        dayLog.add(DayLog.Kind.PRACTICE, "dictation:$of", if (of == "hi") "हिंदी इमला" else "अंग्रेज़ी इमला", if (of == "hi") "Hindi dictation" else "English dictation", marks.count { it.value }, marks.size)
        studied()
        events.log(EventType.LESSON_FINISHED, EventKey.LESSON_ID to "dictation:$of", EventKey.STARS to Games.stars(marks.count { !it.value }))
    }
    /** "आज का खेल" and whether it was played today. */
    fun gameToday(): Pair<GameList.Game, Boolean> { val day = java.time.LocalDate.now().toEpochDay(); val log = dayLog.all(); return GameList.today(log, day).let { it to GameList.doneToday(log, it, day) } }
    /** The games (Games.kt): best stars of a story, and what was played, for the daily report. */
    fun gameStars(story: String): Int = store.kv.getInt("game_stars_$story", 0)
    fun storySolved(s: Games.Story, stars: Int) {
        if (stars > gameStars(s.id)) store.kv.putInt("game_stars_${s.id}", stars)
        dayLog.add(DayLog.Kind.GAME, s.id, s.title.hi, s.title.en, 0, 0)
        studied()
        events.log(EventType.LESSON_FINISHED, EventKey.LESSON_ID to "mystery:${s.id}", EventKey.STARS to stars)
    }
    fun wordsBuilt(of: String, right: Int, total: Int) {
        dayLog.add(DayLog.Kind.GAME, "build:$of", if (of == "hi") "हिंदी शब्द बनाओ" else "अंग्रेज़ी शब्द बनाओ", if (of == "hi") "building Hindi words" else "building English words", right, total)
        studied()
        events.log(EventType.LESSON_FINISHED, EventKey.LESSON_ID to "build:$of", EventKey.STARS to right)
    }
    /** A finished round of a table or of the clock (Drill.kt): [id] as in [gameStars]. */
    fun drillDone(id: String, hi: String, en: String, right: Int, total: Int) {
        val stars = Games.stars(total - right)
        if (stars > gameStars(id)) store.kv.putInt("game_stars_$id", stars)
        dayLog.add(DayLog.Kind.GAME, id, hi, en, right, total)
        studied()
        events.log(EventType.LESSON_FINISHED, EventKey.LESSON_ID to id, EventKey.STARS to stars)
    }
    fun taught(r: Games.Round) {
        dayLog.add(DayLog.Kind.GAME, "teach:${r.q.id}", "अनु को सिखाया, ${r.q.chapter}", "taught Anu, ${r.q.chapter}", r.found.size, r.q.points.size)
        studied()
        events.log(EventType.LESSON_FINISHED, EventKey.LESSON_ID to "teach:${r.q.id}", EventKey.STARS to r.stars)
    }
    fun wordsOpened(topic: String) = events.log(EventType.LESSON_OPENED, EventKey.LESSON_ID to "words:$topic")
    fun wordsFinished(topic: Words.Topic, stars: Int) {
        words.finished(topic.id, stars)
        dayLog.add(DayLog.Kind.WORDS, topic.id, topic.titleHi, topic.title, stars, 0)
        studied()
        events.log(EventType.LESSON_FINISHED, EventKey.LESSON_ID to "words:${topic.id}", EventKey.STARS to stars)
    }

    fun markOpened(packId: String, chapterNo: Int) {
        if (ownClass(packId)) store.setLast(packId, chapterNo, "chapter")
        events.log(EventType.LESSON_OPENED, EventKey.CLASS_ID to profile.classNo, EventKey.LESSON_ID to "$packId:$chapterNo")
    }

    /** Debug: open a screen from text ("chapter:class6_maths:7"); see MainActivity. */
    fun debugOpen(spec: String) { NavState.route(spec)?.let { r -> nav = NavState(if (r == Route.Home) listOf(Route.Home) else listOf(Route.Home, r)) } }

    val classSubjects: List<KidSubject> get() = KidCatalog.forClass(subjects, profile.classNo)

    private companion object { const val NAV_KEY = "kid_nav"; const val TOUR_SEEN = "tour_seen"; const val LEVEL_KEY = "level_maths" }
    fun subject(packId: String) = subjects.firstOrNull { it.packId == packId }
}
