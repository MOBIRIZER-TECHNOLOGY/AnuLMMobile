package ai.anulm.mobile

import ai.anulm.sdk.ChildSafety
import ai.anulm.sdk.Mel
import ai.anulm.study.DeviceEvents
import ai.anulm.study.EventKey
import ai.anulm.study.EventType
import ai.anulm.sdk.Vision
import ai.anulm.sdk.AnuLMEngine
import ai.anulm.sdk.BpeTokenizer
import ai.anulm.sdk.AdapterGate
import ai.anulm.sdk.DownloadException

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.Dispatchers
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** Holds the model across screen rotations; one background thread owns the engine. */
class ChatViewModel(app: Application) : AndroidViewModel(app) {
    /** On-device event log: ids, sizes and timings only, never the question or the answer (:anulm-study). */
    private val events = DeviceEvents.get(app).log
    data class Msg(
        val id: Long,
        val user: Boolean,
        val text: String,
        val answer: Assistant.Answer? = null,
        val pending: Boolean = false,       // waiting for the first text
        val image: android.graphics.Bitmap? = null,   // a photo the user asked about
        val streaming: Boolean = false,
        val ms: Long = 0,
        val actions: List<Action> = emptyList(),   // the agent's steps, when the message was a command
        val anim: String? = null,           // a live animation scene for the answer (Anim, assets/anim/engine.html)
        val tutor: HintFirst.Tutor? = null, // a sum the child tries first; the answer shows once revealed (HintFirst)
        val choices: List<Pair<String, String>> = emptyList(),   // tap-to-answer chips (key, label): the plan talk
        val plan: List<StudyPlan.Day>? = null,   // a made plan, drawn as PlanCard (its text is what is read aloud)
    ) {
        /** What is read aloud and shown: the hint while the child is still trying, else the answer. */
        val hidden: Boolean get() = tutor != null && !tutor.revealed
    }

    /** One agent step in a message: planned (a plan shown first, waiting for "do all"), ready
     *  (waits for a tap), done, failed, skipped, dropped (the person left it out), cancelled,
     *  off (the tool is turned off in agent settings), limit (past the most steps allowed), or
     *  expired (a restored chat: its button does not come back). [desc] is what a restored step showed. */
    data class Action(val step: Agent.Step, val state: String, val result: String = "", val value: String? = null,
                      val desc: String = "")

    sealed interface Load {
        data object Loading : Load
        /** First launch from a store install: copying the model out of the bundle (MB done, MB total or -1). */
        data class Unpacking(val doneMb: Long, val totalMb: Long) : Load
        data class Ready(val loadMs: Long, val mb: Long, val passages: Int) : Load
        data class Missing(val path: String) : Load
        /** [stopped]: not tried, because loading crashed the app before (ModelGuard); a grown-up can try again. */
        data class Failed(val error: String, val stopped: Boolean = false) : Load
    }

    private val worker = Executors.newSingleThreadExecutor().asCoroutineDispatcher()

    /** Answers read aloud: by the speaker button, and on their own after a spoken question. */
    val speaker = Speaker(app) { l -> note(noVoice(l), "tts") }
    private var voiceTurn = false
    /** The question of this turn was confirmed by the child ("यही सवाल है?"), so it is not checked as maybe misheard. */
    private var confirmedTurn = false

    private fun noVoice(l: String) =
        if (l == "hi") "इस फ़ोन पर हिंदी आवाज़ डाउनलोड नहीं है: सेटिंग्स › टेक्स्ट-टू-स्पीच › हिंदी आवाज़ इंस्टॉल करें"
        else "No offline voice for this language: install one in Settings › Text-to-speech"

    fun speak(m: Msg) {
        val a = m.answer ?: return
        if (speaker.speaking == m.id) speaker.stop()
        else if (m.hidden) { if (!speaker.speak(m.id, m.tutor!!.hint, a.lang)) note(noVoice(a.lang), "tts") }
        else if (!speaker.speak(m.id, a.text.ifBlank { if (a.kind == Assistant.Kind.READ) a.source?.text.orEmpty() else "" }, a.lang))
            note(noVoice(a.lang), "tts")
    }

    /** After a question asked by voice, the answer is read out too. */
    private fun speakIfVoice(id: Long, spoken: Boolean) {
        val early = earlySaid.remove(id)
        if (!spoken && !readAloud) return
        // Short sentences when listening: a free, read or photo answer is cut to its first two
        // sentences; a checked safety card and phone actions are read whole.
        messages.firstOrNull { it.id == id }?.let { m -> if (m.hidden) { speaker.speak(id, m.tutor!!.hint, m.answer?.lang ?: lang); return }; m.answer?.let {
            // A read answer with no short answer (the book's lines shown as the source): its first sentences are read.
            val text = if (it.kind == Assistant.Kind.READ && it.text.isBlank()) it.source?.text.orEmpty() else it.text
            val say = if (it.kind == Assistant.Kind.CARD || it.kind == Assistant.Kind.ACT) text else Speaker.brief(text)
            // The first sentence was read while the model was still writing: only the rest is queued.
            if (early != null && say.startsWith(early)) say.removePrefix(early).trim().takeIf { r -> r.isNotEmpty() }?.let { r -> speaker.speakMore(id, r, it.lang) }
            else if (!speaker.speak(id, (if (it.kind == Assistant.Kind.FREE) unsure(it.lang) else "") + say, it.lang)) note(noVoice(it.lang), "tts")
        } }
    }

    /** Said before the model's own (unchecked) answer, so a child hears that it is a guess. */
    private fun unsure(lang: String) = if (lang == "hi") "पक्का नहीं पता, पर मेरा अंदाज़ा है: " else "I'm not sure, but my guess is: "

    /** By voice: the first sentence of an answer still being written, already being read aloud. */
    private val earlySaid = java.util.concurrent.ConcurrentHashMap<Long, String>()

    /** By voice, a streamed answer's first full sentence is read at once (time to first sound), not after
     *  the whole answer. Called on the main thread with the text so far. */
    private fun speakEarly(id: Long, partial: String, lang: String) {
        if (earlySaid.containsKey(id)) return
        val m = Regex("""^(.{8,220}?[।.!?])(\s|$)""", RegexOption.DOT_MATCHES_ALL).find(partial.trim()) ?: return
        // The partial must already run past this sentence (the model is writing the next one), so the
        // sentence is final; a bare "3." or "Dr." is not a sentence.
        if (m.groupValues[2].isEmpty()) return
        val first = m.groupValues[1]
        if (!first.contains(Regex("""\p{L}{2}"""))) return
        earlySaid[id] = first
        speaker.speak(id, unsure(lang) + first, lang)
    }
    /** When the last voice answer started to sound (for the timing log of the hands-free loop); 0: not yet. */
    @Volatile var firstSoundAt = 0L
    /** When the last spoken question of the hands-free loop was done (its timings count from here). */
    @Volatile private var lastAskAt = 0L
    private val stopFlag = AtomicBoolean(false)
    private val LEARN_SPEECH = -7L
    private var nextId = 0L

    var assistant: Assistant? = null; private set

    companion object {
        /** "Book only" (no guess from the model when the books have nothing), on unless the child picks otherwise. */
        private const val BOOK_ONLY = "book_only_v2"
        /** The doubt flow's chips (where stuck, a hint): "doubt:start", "doubt:part", "doubt:answer", "doubt:hint". */
        private const val DOUBT = "doubt:"
        /** The book of pages kept from the chat's camera (मेरी किताबें). */
        private const val CHAT_BOOK = "chat_pages"
        /** The small question after a book answer: "follow:<step id>:<option>". */
        private const val FOLLOW = "follow:"
        private const val WRITE = "write:"
        /** "बाद में" on the new-model offer hides it this many days. */
        const val UPGRADE_LATER_DAYS = 3
        /** Debug only (`--ez nomodel true`): act as if no model were on the phone, to see the download screen
         *  (the model files are not touched). Set by MainActivity before the view model is made. */
        @Volatile var debugNoModel = false
    }
    /** The pack (or one chapter of it) the open demo, subject or chapter chat is answered from. Kept here too: a
     *  chat opened while the model is still loading (the packs are listed before the assistant is ready) gets it
     *  when the assistant arrives, instead of answering from every pack. */
    @Volatile private var onlyWanted: StudyPack? = null
    private fun setOnly(p: StudyPack?) { onlyWanted = p; assistant?.only = p }
    @Volatile private var allowWanted: Set<String>? = null
    /** The class whose packs are read (null: every pack, for adb test runs). Set by KidShell; when it changes only the
     *  packs are read again, the model stays loaded (docs/CLASS_PACKS.md §5). The packs do not wait for the model:
     *  Learn and Practice work from them alone. */
    @Volatile private var packClass: Int? = ProfileStore(PrefsKeyValue.of(app)).load().classNo
    @Volatile private var packsOf: Int? = -1
    @Volatile private var loadedPacks: List<StudyPack> = emptyList()
    // ---------------------------------------------------------------- "मेरा प्लान बनाओ" (StudyPlan.kt)
    private data class PlanTalk(val ask: StudyPlan.Ask, val hard: String? = null, val minutes: Int = 20, val exam: Boolean = false)
    private var planTalk: PlanTalk? = null
    private val PLAN_ASK = Regex("""प्लान\s*(बनाओ|बना\s*दो|बनाइए|बनाना)|\bmake\s+(a\s+|my\s+)?(study\s+)?plan\b|\bplan\s+bana""", RegexOption.IGNORE_CASE)

    private fun t(en: String, hi: String) = if (lang == "hi") hi else en
    /** The class's subject packs (the Class 6 ones are also demo packs, so no demo filter here). */
    private fun studyPacks() = allPacks
    private fun shortTitle(p: StudyPack) = p.titleIn(lang).replace(Regex("""^(कक्षा|Class)\s*\d+\s*"""), "")

    private fun say(text: String, choices: List<Pair<String, String>> = emptyList(), plan: List<StudyPlan.Day>? = null) {
        val l = if (text.any { it in 'ऀ'..'ॿ' }) "hi" else "en"
        messages.add(Msg(nextId++, user = false, text = text, answer = Assistant.Answer(Assistant.Kind.NOTE, l, text), choices = choices, plan = plan))
    }

    private fun startPlanTalk(q: String) {
        messages.add(Msg(nextId++, user = true, text = q))
        val subjects = studyPacks().map { p -> p.id to shortTitle(p) }
        planTalk = PlanTalk(StudyPlan.Ask.HARD)
        say(t("Let's make your plan together. Which subject feels hard?", "चलो साथ में तुम्हारा प्लान बनाते हैं। कौन सा विषय मुश्किल लगता है?"),
            subjects + ("none" to t("All are fine", "सब ठीक है")))
        busy = false
    }

    /** A chip tapped in the plan talk. */
    fun choose(msgId: Long, key: String) {
        if (key.startsWith(PhotoKind.KEY)) { photoChosen(msgId, key); return }
        if (key.startsWith(DOUBT)) { doubtChosen(msgId, key); return }
        if (key.startsWith(FOLLOW)) { followUpChosen(msgId, key); return }
        if (key.startsWith(WRITE)) { writeChosen(msgId, key); return }
        val talk = planTalk ?: return
        val m = messages.firstOrNull { it.id == msgId } ?: return
        val label = m.choices.firstOrNull { it.first == key }?.second ?: return
        update(msgId) { it.copy(choices = emptyList()) }
        messages.add(Msg(nextId++, user = true, text = label))
        when (talk.ask) {
            StudyPlan.Ask.HARD -> {
                planTalk = talk.copy(ask = StudyPlan.Ask.MINUTES, hard = key.takeIf { it != "none" })
                say(t("How many minutes a day can you study?", "रोज़ कितने मिनट पढ़ना है?"),
                    listOf("10" to t("10 minutes", "10 मिनट"), "20" to t("20 minutes", "20 मिनट"), "30" to t("30 minutes", "30 मिनट")))
            }
            StudyPlan.Ask.MINUTES -> {
                planTalk = talk.copy(ask = StudyPlan.Ask.EXAM, minutes = key.toIntOrNull() ?: 20)
                say(t("Is there an exam or a test soon?", "क्या जल्दी कोई परीक्षा या टेस्ट है?"),
                    listOf("yes" to t("Yes, soon", "हाँ, जल्दी"), "no" to t("No", "नहीं")))
            }
            StudyPlan.Ask.EXAM, StudyPlan.Ask.DONE -> { planTalk = null; makePlan(talk.copy(exam = key == "yes")) }
        }
    }

    private fun makePlan(talk: PlanTalk) {
        val chs = studyPacks().flatMap { p ->
            p.chunks.groupBy { it.chapterNo }.filterKeys { it > 0 }.toSortedMap().map { (no, cs) ->
                val pr = progress.chapter(p.id, no)
                val name = cs.firstOrNull { it.lang == lang }?.chapter ?: cs.first().chapter
                val weak = cs.any { skills.get("${p.id}:${it.id}").level == Mastery.Level.WEAK }
                StudyPlan.Ch(p.id, shortTitle(p), no, name, if (pr.stepsTotal > 0) pr.stepsDone / pr.stepsTotal.toFloat() else 0f, weak, pr.bestPracticePct >= 0)
            }
        }
        val wp = Words.Progress(PrefsKeyValue.of(getApplication()))
        val words = Words.load(getApplication()).sortedBy { wp.stars(it.id) }.map { if (lang == "hi") it.titleHi else it.title }
        // the level check's missed skill, when the child is below their class (LevelCheck, KidViewModel.levelFound)
        val lv = PrefsKeyValue.of(getApplication()).getString("level_maths")?.split('|')
        val cls = ProfileStore(PrefsKeyValue.of(getApplication())).load().classNo
        val basics = lv?.takeIf { (it[0].toIntOrNull() ?: 99) < cls }?.getOrNull(if (lang == "hi") 1 else 2)?.takeIf { it.isNotBlank() }
        val plan = StudyPlan.make(chs, talk.hard, talk.minutes, talk.exam, words, java.time.LocalDate.now(), foundation = basics)
        if (plan.isEmpty()) { say(t("Your class has no chapters on the phone yet, so ask me anything for now!", "तुम्हारी कक्षा के अध्याय अभी फ़ोन पर नहीं हैं, तब तक कुछ भी पूछो!")); return }
        val body = StudyPlan.text(plan, hi = lang == "hi")
        say(t("Here is your plan for 7 days:", "ये रहा तुम्हारा 7 दिन का प्लान:") + "\n" + body +
            "\n\n" + t("Today's part is ready on the home screen under \"Today's lesson\". Say \"make my plan\" again any time to change it.",
                "आज वाला हिस्सा होम पर \"आज का पाठ\" में तैयार है। बदलना हो तो फिर से \"प्लान बनाओ\" बोलो।"), plan = plan)
        // kept on the phone with the facts (the parents' section shows it), one plan at a time
        runCatching { memory.store.upsert(ai.anulm.sdk.memory.MemoryStore.Kind.FACT, "plan", t("Study plan: ", "पढ़ाई का प्लान: ") + StudyPlan.undated(body).replace("\n", "; "), mapOf("type" to "plan"), embedNow = false) }
        // "आज का पाठ" on the home follows it from now (TodayPlan.fromPlan)
        PrefsKeyValue.of(getApplication()).let { kv -> kv.putString(StudyPlan.KEY, StudyPlan.encode(plan)); TodayPlan.replan(kv) }
        events.log(EventType.ANSWER_SHOWN, EventKey.SOURCE to "PLAN", EventKey.DURATION_MS to 0)
    }

    /** Mastery per skill (topic), on the phone: the skill map the context graph and the plan read. */
    val skills = Mastery.Store(PrefsKeyValue.of(app))
    /** When each skill comes back (spaced repetition, Review.kt). */
    val reviews = Review.Store(PrefsKeyValue.of(app))

    /** The sum the child is trying (its message id), until it is revealed or a new question is asked. */
    private var openTry: Long? = null

    /** The child's try [q] at the hidden sum [open]: praise and the answer, a second hint, or the answer after two tries. */
    private fun answerTry(open: Msg, q: String, v: HintFirst.Verdict, byVoice: Boolean) {
        val t = open.tutor!!
        val hi = lang == "hi" || open.answer?.lang == "hi"      // a sum has no words: the screen's language
        val reply = when (v) {
            HintFirst.Verdict.RIGHT -> if (hi) "शाबाश! ⭐ बिल्कुल सही। पूरा हल ऊपर है।" else "Well done! ⭐ That's right. The full working is above."
            HintFirst.Verdict.WRONG -> if (hi) "करीब हो! एक बार और कोशिश करो। ${t.hint}" else "Close! Try once more. ${t.hint}"
            HintFirst.Verdict.REVEAL -> if (hi) "कोई बात नहीं। ऊपर पूरा हल देखो, फिर अगला सवाल खुद करके देखना।" else "That's okay. See the full working above, then try the next one yourself."
        }
        update(open.id) { it.copy(tutor = t.copy(tries = t.tries + if (v == HintFirst.Verdict.RIGHT) 0 else 1, revealed = v != HintFirst.Verdict.WRONG)) }
        messages.add(Msg(nextId++, user = true, text = q))
        val rid = nextId++
        messages.add(Msg(rid, user = false, text = reply, answer = Assistant.Answer(Assistant.Kind.NOTE, if (hi) "hi" else "en", reply)))
        busy = false
        events.log(EventType.ANSWER_SHOWN, EventKey.SOURCE to "TRY_${v.name}", EventKey.DURATION_MS to 0)
        speakIfVoice(rid, byVoice)
    }

    // ---- The doubt flow for a sum (Doubt.kt): where stuck, one help at that step, then a new sum without help ----

    private fun hiNow(m: Msg?) = lang == "hi" || m?.answer?.lang == "hi"

    private fun doubtSay(text: String, byVoice: Boolean, choices: List<Pair<String, String>> = emptyList()) {
        val rid = nextId++
        messages.add(Msg(rid, user = false, text = text, answer = Assistant.Answer(Assistant.Kind.NOTE, if (text.any { it in 'ऀ'..'ॿ' }) "hi" else "en", text), choices = choices))
        busy = false
        persist()
        speakIfVoice(rid, byVoice)
    }

    private fun whereStuck() = say(t("Where are you stuck?", "कहाँ अटके?"), listOf(
        DOUBT + "start" to t("I can't start", "शुरू ही नहीं हो रहा"),
        DOUBT + "part" to t("I got this far", "यहाँ तक किया"),
        DOUBT + "answer" to t("My answer is…", "मेरा जवाब यह आया")))

    private fun openSum(): Msg? = openTry?.let { id -> messages.firstOrNull { it.id == id } }?.takeIf { it.hidden && it.tutor?.sum != null }

    /** A doubt chip: where the child is stuck, or "hint चाहिए?". */
    private fun doubtChosen(msgId: Long, key: String) {
        val m = messages.firstOrNull { it.id == msgId } ?: return
        val label = m.choices.firstOrNull { it.first == key }?.second ?: return
        update(msgId) { it.copy(choices = emptyList()) }
        messages.add(Msg(nextId++, user = true, text = label))
        val k = key.removePrefix(DOUBT)
        if (k == "play" || k == "stop" || k.startsWith("guess:") || k.startsWith("pick:")) { played(k, label); return }
        val open = openSum() ?: return
        val tu = open.tutor!!; val s = tu.sum!!; val hi = hiNow(open)
        when (key.removePrefix(DOUBT)) {
            "start", "hint" -> {
                val help = if (tu.hints == 0) Doubt.firstHint(s, hi) else Doubt.nextHint(s, hi)
                update(open.id) { it.copy(tutor = tu.copy(hints = tu.hints + 1)) }
                doubtSay(help + t(" Now write your answer below.", " अब अपना जवाब नीचे लिखो।"), false)
            }
            "part" -> doubtSay(t("Write what you have so far below, like ", "जहाँ तक किया, वो नीचे लिखो, जैसे ") + workExample(s) + t(". I'll check it.", "। मैं जाँच दूँगी।"), false)
            else -> doubtSay(t("Write your answer below.", "अपना जवाब नीचे लिखो।"), false)
        }
    }

    /** "3 मिनट और खेलें?" after a cleared doubt (DoubtPlay): a guess, then two questions with three answers each. */
    private class Play(val sum: Doubt.Sum, val hi: Boolean, val seed: Long) {
        val guess = DoubtPlay.guess(sum)
        var questions: List<Doubt.Sum> = emptyList()
        var step = 0; var right = 0
    }
    private var play: Play? = null

    private fun played(k: String, label: String) {
        val p = play ?: return
        val hi = p.hi
        fun t(en: String, h: String) = if (hi) h else en
        fun ask() {
            val q = p.questions[p.step]
            val opts = DoubtPlay.options(q, p.seed + p.step)
            doubtSay(t("Question ${p.step + 1} of 2: ${q.shown} = ?", "सवाल ${p.step + 1} / 2: ${q.shown} = ?"), false,
                opts.map { DOUBT + "pick:$it" to it.toString() })
        }
        when {
            k == "stop" -> { play = null; doubtSay(t("All right! See you tomorrow.", "ठीक है! कल फिर मिलेंगे।"), false) }
            k == "play" -> {
                val g = p.guess
                doubtSay(t("Guess first: if it were ${g.changed.shown}, would the answer be bigger or smaller than ${p.sum.value}?",
                    "पहले अंदाज़ा लगाओ: अगर सवाल ${g.changed.shown} हो, तो जवाब ${p.sum.value} से बड़ा होगा या छोटा?"), false,
                    listOf(DOUBT + "guess:big" to t("Bigger", "बड़ा"), DOUBT + "guess:small" to t("Smaller", "छोटा")))
            }
            k.startsWith("guess:") -> {
                val g = p.guess
                val ok = (k == "guess:big") == g.bigger
                val why = if (g.pieces) t(" Cut a roti into more pieces and each piece is smaller.", " रोटी के ज़्यादा टुकड़े करो, तो हर टुकड़ा छोटा होता है।") else ""
                p.questions = DoubtPlay.questions(p.sum, DoubtReturn.all(PrefsKeyValue.of(getApplication())).map { it.sum }, p.seed)
                doubtSay((if (ok) t("Right! ", "सही अंदाज़ा! ") else t("Not quite. ", "ऐसा नहीं। ")) + "${g.changed.shown} = ${g.changed.value}." + why, false)
                ask()
            }
            else -> {
                val q = p.questions[p.step]
                val ok = label == q.value.toString()
                if (ok) p.right++
                events.log(EventType.ANSWER_SHOWN, EventKey.SOURCE to if (ok) "PLAY_RIGHT" else "PLAY_WRONG", EventKey.DURATION_MS to 0)
                val said = if (ok) t("Right! ⭐", "सही! ⭐") else t("The answer is ${q.value}.", "सही जवाब ${q.value} है।")
                p.step++
                if (p.step < p.questions.size) { doubtSay(said, false); ask() }
                else { play = null; doubtSay(said + t(" That's 3 minutes: ${p.right} of 2 right. Well played!", " 3 मिनट पूरे: 2 में से ${p.right} सही। बहुत बढ़िया खेले!"), false) }
            }
        }
    }

    private fun workExample(s: Doubt.Sum) = when {
        s.fractions && s.op in "+-" -> "?/? ${if (s.op == '+') "+" else "−"} ?/?"
        s.fractions -> "?/? × ?/?"
        s.op == '×' && s.bn >= 10 -> "${s.an} × ${s.bn % 10} = ?"
        else -> t("the ones place", "इकाई में क्या आया")
    }

    /** The child's answer, or their work so far, to the open sum [open]. */
    private fun doubtTry(open: Msg, q: String, byVoice: Boolean) {
        val tu = open.tutor!!; val s = tu.sum!!; val hi = hiNow(open)
        val r = Doubt.remainder(s, q) ?: Doubt.read(q)!!
        messages.add(Msg(nextId++, user = true, text = q))
        val right = r == s.value
        val work = Doubt.isWork(q)
        when {
            right && work && !tu.check -> doubtSay(t("Right so far! Now finish it.", "यहाँ तक बिल्कुल ठीक है! अब इसे पूरा करो।"), byVoice)
            right && tu.check -> {
                update(open.id) { it.copy(tutor = tu.copy(revealed = true)) }; openTry = null
                events.log(EventType.ANSWER_SHOWN, EventKey.SOURCE to "DOUBT_CLEARED", EventKey.DURATION_MS to 0)
                DoubtReturn.add(PrefsKeyValue.of(getApplication()), s, java.time.LocalDate.now().toEpochDay())   // "कल का doubt"
                play = Play(s, hi, open.id)
                doubtSay(t("Well done! ⭐ You did this one without any help: the doubt is cleared. 3 more minutes of play?",
                    "शाबाश! ⭐ यह तुमने बिना मदद के किया: doubt साफ़ हो गया। 3 मिनट और खेलें?"), byVoice,
                    listOf(DOUBT + "play" to t("Yes, let's play", "हाँ, खेलें"), DOUBT + "stop" to t("That's enough", "बस, आज इतना")))
            }
            right -> {
                update(open.id) { it.copy(tutor = tu.copy(revealed = true)) }
                val smaller = Doubt.notLowest(q)?.let { t(" You can also write it smaller: $it.", " इसे छोटा करके $it भी लिख सकते हो।") }.orEmpty()
                events.log(EventType.ANSWER_SHOWN, EventKey.SOURCE to "TRY_RIGHT", EventKey.DURATION_MS to 0)
                doubtSay(t("Right! ⭐", "सही! ⭐") + smaller, byVoice)
                checkSum(s, open.id, hi)
            }
            tu.check -> {
                update(open.id) { it.copy(tutor = tu.copy(revealed = true)) }; openTry = null
                doubtSay(t("Not yet. Here it is worked out:", "अभी नहीं। इसका हल यह है:") + "\n" + Doubt.worked(s, hi) + "\n" +
                    t("That's fine: we'll do one like it again.", "कोई बात नहीं, ऐसा एक फिर करेंगे।"), byVoice)
                events.log(EventType.ANSWER_SHOWN, EventKey.SOURCE to "DOUBT_NOT_YET", EventKey.DURATION_MS to 0)
                DoubtReturn.add(PrefsKeyValue.of(getApplication()), s, java.time.LocalDate.now().toEpochDay())
            }
            else -> {
                val tries = tu.tries + 1
                val named = Doubt.mistake(s, r, hi)?.let { "$it " }.orEmpty()
                val wrongWork = if (work) t("Something went wrong in the work so far. ", "यहाँ तक में कुछ गड़बड़ है। ") else ""
                update(open.id) { it.copy(tutor = tu.copy(tries = tries, hints = if (tries == 2) tu.hints + 1 else tu.hints, revealed = tries >= 4)) }
                when (tries) {
                    1 -> doubtSay(wrongWork + (named.ifEmpty { t("Not yet. ", "अभी सही नहीं है। ") }) + t("Try once more.", "एक बार और करो।"), byVoice,
                        listOf(DOUBT + "hint" to t("Need a hint?", "hint चाहिए?")))
                    2 -> doubtSay(wrongWork + named + (if (tu.hints == 0) Doubt.firstHint(s, hi) else Doubt.nextHint(s, hi)), byVoice)
                    3 -> doubtSay(wrongWork + named + t("Here is one like it, worked out:", "देखो, ऐसा ही एक सवाल हल किया हुआ:") + "\n" +
                        Doubt.worked(Doubt.similar(s, open.id), hi) + "\n" + t("Now finish yours the same way.", "अब अपना सवाल इसी तरह पूरा करो।"), byVoice)
                    else -> {
                        doubtSay(t("That's fine. Here is yours worked out:", "कोई बात नहीं। तुम्हारे सवाल का हल यह है:") + "\n" + Doubt.worked(s, hi), byVoice)
                        checkSum(s, open.id, hi)
                    }
                }
            }
        }
    }

    private fun followUp(q: String, res: Assistant.Answer) {
        val packs = assistant?.allow?.let { ok -> allPacks.filter { it.id in ok } } ?: allPacks
        val step = FollowUp.forAnswer(packs, res.source?.id, q, res.text, res.lang) ?: return
        val hi = res.lang == "hi"
        say((if (hi) "अब एक छोटा सवाल: " else "Now a small question: ") + step.q, step.options.mapIndexed { i, o -> "$FOLLOW${step.id}:$i" to o })
    }

    /** The child's tap on the small question after a book answer. */
    private fun followUpChosen(msgId: Long, key: String) {
        val m = messages.firstOrNull { it.id == msgId } ?: return
        val label = m.choices.firstOrNull { it.first == key }?.second ?: return
        val stepId = key.removePrefix(FOLLOW).substringBeforeLast(':')
        val step = allPacks.asSequence().flatMap { it.learn }.firstOrNull { it.id == stepId } ?: return
        update(msgId) { it.copy(choices = emptyList()) }
        messages.add(Msg(nextId++, user = true, text = label))
        val hi = step.lang == "hi"
        val right = label == step.answer
        events.log(EventType.ANSWER_SHOWN, EventKey.SOURCE to if (right) "FOLLOW_RIGHT" else "FOLLOW_WRONG", EventKey.DURATION_MS to 0)
        doubtSay((if (right) (if (hi) "सही! ⭐ " else "Right! ⭐ ") else (if (hi) "सही जवाब है \"${step.answer}\"। " else "The answer is \"${step.answer}\". ")) +
            step.explain, false)
    }

    /** One new sum like [s], other numbers, to do without help. */
    private fun checkSum(s: Doubt.Sum, seed: Long, hi: Boolean) {
        val c = Doubt.similar(s, seed)
        val tu = HintFirst.checkOf(c, hi)
        val id = nextId++
        val text = "${c.shown} = ${c.value}"
        messages.add(Msg(id, user = false, text = text, answer = Assistant.Answer(Assistant.Kind.CALC, if (hi) "hi" else "en", text), tutor = tu))
        openTry = id
        persist()
    }

    /** "हल दिखाओ": shows the hidden sum's answer. */
    fun reveal(id: Long) { update(id) { m -> m.tutor?.let { m.copy(tutor = it.copy(revealed = true)) } ?: m }; if (openTry == id) openTry = null }

    /** The child's learning style (LearnStyle), set by KidShell from the profile. */
    @Volatile var learnStyle: String = LearnStyle.FULL
    fun setPackClass(classNo: Int?) {
        packClass = classNo
        if (packsOf == classNo) return
        viewModelScope.launch(worker) { if (packsOf != classNo) usePacks(assistant, classNo) }
    }

    /** Reads [classNo]'s packs into the screens' lists and [a] (when the model is loaded); on the model's worker, so no
     *  answer reads half-swapped packs. */
    private suspend fun usePacks(a: Assistant?, classNo: Int?) {
        val t0 = System.currentTimeMillis()
        val packs = runCatching { StudyPack.loadAll(getApplication(), classNo) }.onFailure { events.error("packs", it) }.getOrDefault(emptyList())
        loadedPacks = packs
        a?.packs = packs
        packsOf = classNo
        val study = packs.filter { it.demo == null }
        val info = study.map { p -> p.title to p.chunks.map { it.chapter }.filter { it.isNotBlank() }.distinct() }
        val pq = study.flatMap { pk -> pk.questions.filter { it.answers.isNotEmpty() }.map { q ->
            Practice(q.id, q.lang, q.marks, q.question, q.answers) } }
        fun order(p: StudyPack) = DEMO_ORDER.indexOf(p.subject).let { if (it < 0) 99 else it }
        set {
            allPacks = packs.sortedBy(::order); packInfo = info; packPractice = pq; demos = packs.filter { it.demo != null }.sortedBy(::order)
            if (onlyWanted != null && packs.none { it.id == onlyWanted?.id }) setOnly(null)
        }
        android.util.Log.i("AnuLM", "study packs for class ${classNo ?: "all"} in ${System.currentTimeMillis() - t0} ms: " +
            packs.joinToString { "${it.id} v${it.version} ${it.chunks.size} chunks ${it.questions.size} questions" })
    }
    /** The kid app: free questions search the child's class packs ([ids]; every pack when the class has none). */
    fun setClassPacks(ids: Set<String>?) { allowWanted = ids; assistant?.allow = ids }
    var load by mutableStateOf<Load>(Load.Loading); private set
    var busy by mutableStateOf(false); private set
    private val prefs = app.getSharedPreferences("ui", android.content.Context.MODE_PRIVATE)
    /** The screen's language: the one the person chose last, else the phone's own (Hindi or English). */
    private var langState = mutableStateOf(prefs.getString("lang", null)
        ?: if (java.util.Locale.getDefault().language == "hi") "hi" else "en")
    var lang: String
        get() = langState.value
        set(v) { langState.value = v; assistant?.uiLang = v; prefs.edit().putString("lang", v).apply() }
    var selfTest by mutableStateOf<String?>(null); private set
    /** The tutorial (Tutorial.kt) over the chat: once on the first launch, then from the menu or `--es open tutorial`. */
    var showTutorial by mutableStateOf(false); private set
    val tutorialSeen: Boolean get() = prefs.getBoolean(Tutorial.PREF_SEEN, false)
    fun openTutorial() { showTutorial = true }
    fun closeTutorial() { showTutorial = false; prefs.edit().putBoolean(Tutorial.PREF_SEEN, true).apply() }
    /** The person's rules for the agent (agent settings). */
    val agentPrefs = AgentPrefs(app)
    /** Study mode (the default): a learning app first. The home screen is the study home, and messages are
     *  questions to the tutor, never phone actions (alarms, calls, messages); the full assistant is one
     *  switch away in the menu. */
    /** The kid app's "read every answer aloud" (Profile.readAloud); off in the plain chat. */
    @Volatile var readAloud = false
    var studyMode by mutableStateOf(prefs.getBoolean("study_mode", true)); private set

    /** How this chat answers (Pawan, 20 Dec): false = from the books, and Anu's own answer when they have nothing
     *  (the default); true = book only, "not in the book" otherwise. The child picks it on the empty chat, before the
     *  first question; the last pick is kept for the next chat. */
    // Pawan, 22 Dec 2026: what the books do not have, the model does not guess; "किताब + मेरी जानकारी" stays a choice
    var bookOnly by mutableStateOf(prefs.getBoolean(BOOK_ONLY, true)); private set
    fun pickBookOnly(on: Boolean) {
        bookOnly = on; prefs.edit().putBoolean(BOOK_ONLY, on).apply()
        assistant?.bookOnly = on
    }
    fun setStudy(on: Boolean) { studyMode = on; prefs.edit().putBoolean("study_mode", on).apply() }
    /** The study packs' titles and chapters, for the study home (set when the model has loaded). */
    var packInfo by mutableStateOf<List<Pair<String, List<String>>>>(emptyList()); private set
    /** A study action the home screen asked for ("scan", "copy", "live"), done by the input bar, which owns
     *  the camera and microphone launchers. */
    var studyRequest by mutableStateOf<String?>(null)
    /** Set when the app is opened to listen (the Quick Settings tile, the launcher shortcut). */
    var autoListen by mutableStateOf(false)
    val messages = mutableStateListOf<Msg>()

    init { viewModelScope.launch { loadModel() } }

    // ---------------------------------------------------------------- past chats (ChatStore)
    private val store = ChatStore(app)
    private var chatId = System.currentTimeMillis()
    /** Past chats: read off the main thread at start (dozens of files slow the first frame). */
    var chats by mutableStateOf<List<ChatStore.Summary>>(emptyList()); private set
    init { viewModelScope.launch(Dispatchers.IO) { val l = runCatching { store.list() }.getOrDefault(emptyList()); withContext(Dispatchers.Main) { if (chats.isEmpty()) chats = l } } }

    /** Saves the open chat; called when an answer is complete. */
    private fun persist() {
        val snapshot = messages.toList(); val id = chatId
        viewModelScope.launch(Dispatchers.IO) {
            try { store.save(id, snapshot) } catch (_: Throwable) {}
            snapshot.firstOrNull { it.user }?.let { first -> runCatching { memory.chatted(id, first.text) } }
            val l = store.list()
            withContext(Dispatchers.Main) { chats = l }
        }
    }

    fun openChat(id: Long) {
        if (busy) return
        val loaded = try { store.load(id, assistant?.kb) } catch (_: Throwable) { return }
        speaker.stop()
        messages.clear(); messages.addAll(loaded)
        chatId = id
        nextId = (loaded.maxOfOrNull { it.id } ?: 0L) + 1
    }

    fun deleteChat(id: Long) {
        store.delete(id)
        viewModelScope.launch(Dispatchers.IO) { runCatching { memory.chatGone(id) } }
        if (id == chatId) { messages.clear(); chatId = System.currentTimeMillis() }
        chats = store.list()
    }

    fun deleteAllChats() {
        store.deleteAll()
        viewModelScope.launch(Dispatchers.IO) { runCatching { memory.chatsGone() } }
        messages.clear(); chatId = System.currentTimeMillis()
        chats = emptyList()
    }

    /** Offline mode: the one-time model download. done/total in decimal MB; error is a plain message. */
    data class Download(val doneMb: Long, val totalMb: Long, val running: Boolean, val error: String? = null,
                        val placeholder: Boolean = false, val metered: Boolean = false)
    var download by mutableStateOf<Download?>(null); private set
    @Volatile private var downloadStop = false

    /** What is already on the phone for the bundled manifest (a paused download), for the Offline mode screen. */
    private fun downloadState(running: Boolean, error: String? = null): Download {
        val ctx = getApplication<Application>()
        val m = ModelStore.manifest(ctx)
        val cm = ctx.getSystemService(android.net.ConnectivityManager::class.java)
        // With no network Android calls the (missing) network metered: say "no internet" instead, at once.
        val on = online()
        return Download(ModelStore.downloader().have(m, ModelStore.downloadDir(ctx)) / 1_000_000, m.totalBytes / 1_000_000,
                        running, error ?: if (!on && !running) downloadProblem(null) else null, m.placeholder, on && cm?.isActiveNetworkMetered == true)
    }

    /** Is there a network that reaches the internet? (Wi-Fi and mobile data off: no.) */
    private fun online(): Boolean {
        val cm = getApplication<Application>().getSystemService(android.net.ConnectivityManager::class.java) ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /** A download problem in plain words, in the screen's language (never an exception's text). */
    private fun downloadProblem(e: Throwable?): String {
        val hi = lang == "hi"
        val kind = (e as? DownloadException)?.kind
        return when {
            e == null || kind == DownloadException.Kind.NETWORK || e is java.net.UnknownHostException || e is java.net.SocketTimeoutException ||
                e is java.net.ConnectException || !online() ->
                if (hi) "इंटरनेट नहीं मिल रहा। Wi-Fi या मोबाइल डेटा चालू करके फिर से दबाओ। जितना आ चुका है, वह रखा रहेगा।"
                else "No internet right now. Turn on Wi-Fi or mobile data and press again. What came in so far is kept."
            kind == DownloadException.Kind.NO_SPACE -> if (hi) "फ़ोन में जगह कम है। कुछ फ़ोटो या ऐप हटाकर फिर से कोशिश करो।"
                else "Not enough space on the phone. Free some space and try again."
            kind == DownloadException.Kind.CHECKSUM -> if (hi) "डाउनलोड पूरा ठीक नहीं आया। फिर से दबाओ, वह दोबारा लेगा।"
                else "The download came in damaged. Press again to fetch it once more."
            kind == DownloadException.Kind.HTTP -> if (hi) "डाउनलोड सर्वर अभी जवाब नहीं दे रहा। थोड़ी देर बाद फिर से कोशिश करो।"
                else "The download server is not answering. Try again a little later."
            else -> if (hi) "डाउनलोड नहीं हो पाया। फिर से कोशिश करो।" else "The download did not work. Please try again."
        }
    }

    /** Starts or resumes the download; when the files are in and checked, loads the model. With no internet it says
     *  so at once instead of waiting on the network. */
    fun startDownload() {
        if (download?.running == true) return
        downloadStop = false
        val ctx = getApplication<Application>()
        if (!online()) { download = runCatching { downloadState(false, downloadProblem(null)) }.getOrElse { Download(0, 0, false, downloadProblem(null)) }; return }
        viewModelScope.launch(Dispatchers.IO) {
            val start = runCatching { downloadState(true) }.getOrElse { set { download = Download(0, 0, false, downloadProblem(it)) }; return@launch }
            set { download = start }
            try {
                var shown = -1L
                ModelStore.downloader().download(ModelStore.manifest(ctx), ModelStore.downloadDir(ctx),
                    progress = { done, total ->
                        val mb = done / 1_000_000
                        if (mb / 4 != shown / 4) { shown = mb
                            viewModelScope.launch(Dispatchers.Main) { download = download?.copy(doneMb = mb, totalMb = total / 1_000_000) } }
                    },
                    cancelled = { downloadStop })
                ModelUpdate.stamp(ModelStore.downloadDir(ctx), ModelStore.manifest(ctx).version)
                set { download = null; load = Load.Loading }
                loadModel()
                // the download screen says so: on Wi-Fi अनु's own voice comes next
                if (!start.metered) set { getVoice() }
            } catch (e: DownloadException) {
                android.util.Log.w("AnuLM", "model download stopped", e)
                val msg = if (e.kind == DownloadException.Kind.CANCELLED) null else if (e.kind == DownloadException.Kind.NOT_ALLOWED) e.message else downloadProblem(e)
                set { download = runCatching { downloadState(false, msg) }.getOrElse { Download(0, 0, false, msg) } }
            } catch (e: Exception) {
                android.util.Log.w("AnuLM", "model download failed", e)
                val msg = downloadProblem(e)
                set { download = runCatching { downloadState(false, msg) }.getOrElse { Download(0, 0, false, msg) } }
            }
        }
    }

    /** Stops the download; what came in so far is kept and the next start resumes from there. */
    fun pauseDownload() { downloadStop = true }

    /** A newer model to offer while the older one keeps working (ModelUpdate); null when there is none, or the
     *  child said "later" in the last [UPGRADE_LATER_DAYS] days. done/total in decimal MB. */
    data class Upgrade(val version: String, val doneMb: Long, val totalMb: Long, val running: Boolean = false,
                       val error: String? = null, val metered: Boolean = false)
    var upgrade by mutableStateOf<Upgrade?>(null); private set
    @Volatile private var upgradeStop = false
    private val upgradePrefs by lazy { getApplication<Application>().getSharedPreferences("model_update", android.content.Context.MODE_PRIVATE) }

    /** Looks for a newer model (online at most once a day) once अनु is ready. */
    private fun lookForUpgrade() = viewModelScope.launch(Dispatchers.IO) {
        val ctx = getApplication<Application>()
        // अनु's voice from before reads with the US lexicon: the UK one (6 MB) comes on Wi-Fi, without asking
        val cm0 = ctx.getSystemService(android.net.ConnectivityManager::class.java)
        if (KokoroFiles.needsUk(KokoroFiles.dir(ctx)) && online() && cm0?.isActiveNetworkMetered != true) set { getVoice() }
        if (online()) ModelStore.checkLatest(ctx)
        val m = ModelStore.upgrade(ctx) ?: return@launch
        if (System.currentTimeMillis() < upgradePrefs.getLong("later_until", 0)) return@launch
        val have = ModelStore.downloader().have(m, ModelUpdate.nextDir(ctx))
        val cm = ctx.getSystemService(android.net.ConnectivityManager::class.java)
        set { upgrade = Upgrade(m.version, have / 1_000_000, m.totalBytes / 1_000_000, metered = cm?.isActiveNetworkMetered == true) }
    }

    /** "बाद में": the offer comes back after [UPGRADE_LATER_DAYS] days (or with a still newer model's app update). */
    fun upgradeLater() {
        upgradeStop = true
        upgradePrefs.edit().putLong("later_until", System.currentTimeMillis() + UPGRADE_LATER_DAYS * 24 * 3600_000L).apply()
        upgrade = null
    }

    fun pauseUpgrade() { upgradeStop = true }

    /** Downloads the newer model beside the one in use, then puts it in its place and wakes अनु with it. */
    fun startUpgrade() {
        val u = upgrade ?: return
        if (u.running) return
        val ctx = getApplication<Application>()
        if (!online()) { upgrade = u.copy(error = downloadProblem(null)); return }
        upgradeStop = false
        upgrade = u.copy(running = true, error = null)
        viewModelScope.launch(Dispatchers.IO) {
            val m = ModelStore.manifest(ctx); val next = ModelUpdate.nextDir(ctx)
            try {
                var shown = -1L
                ModelStore.downloader().download(m, next, progress = { done, total ->
                    val mb = done / 1_000_000
                    if (mb / 4 != shown / 4) { shown = mb
                        viewModelScope.launch(Dispatchers.Main) { upgrade = upgrade?.copy(doneMb = mb, totalMb = total / 1_000_000) } }
                }, cancelled = { upgradeStop })
                ModelUpdate.stamp(next, m.version)
                // the new model takes the old one's place between answers
                while (busy) kotlinx.coroutines.delay(500)
                set { upgrade = null; load = Load.Loading }
                withContext(worker) { assistant?.close(); assistant = null }
                if (!ModelUpdate.swap(next, ModelStore.downloadDir(ctx))) android.util.Log.w("AnuLM", "model upgrade: could not swap folders")
                loadModel()
            } catch (e: DownloadException) {
                val msg = if (e.kind == DownloadException.Kind.CANCELLED) null else downloadProblem(e)
                set { upgrade = upgrade?.copy(running = false, error = msg) }
            } catch (e: Exception) {
                android.util.Log.w("AnuLM", "model upgrade failed", e)
                set { upgrade = upgrade?.copy(running = false, error = downloadProblem(e)) }
            }
        }
    }

    /** Progress text while model files are copied in from the phone's storage; null when idle. */
    var importing by mutableStateOf<String?>(null); private set

    /**
     * Installs the model from files the person picked (the .pte, and optionally its .json), for a
     * phone with no PC at hand. Copies to a temporary name and renames, so a cancelled or failed
     * copy never leaves a half model behind; checks the ExecuTorch header before keeping it.
     */
    fun importModel(uris: List<android.net.Uri>) {
        if (uris.isEmpty() || importing != null) return
        val ctx = getApplication<Application>()
        importing = "…"
        viewModelScope.launch {
            val err = withContext(worker) {
                try {
                    val dir = ctx.getExternalFilesDir(null)!!
                    var gotPte = false
                    for (u in uris) {
                        val name = ctx.contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: u.lastPathSegment ?: ""
                        val target = when {
                            name.endsWith(".pte", true) -> "anulm.pte"
                            name.endsWith(".json", true) -> "anulm.json"
                            else -> return@withContext "Not a model file: $name (choose the .pte and its .json)"
                        }
                        val tmp = File(dir, "$target.part")
                        var n = 0L
                        ctx.contentResolver.openInputStream(u)!!.use { inp -> tmp.outputStream().use { out ->
                            val buf = ByteArray(1 shl 20)
                            while (true) {
                                val k = inp.read(buf); if (k < 0) break
                                out.write(buf, 0, k); n += k
                                if (n % (32L shl 20) < k) set { importing = "$name · ${n shr 20} MB" }
                            }
                        } }
                        if (target == "anulm.pte") {
                            val head = tmp.inputStream().use { val b = ByteArray(8); it.read(b); String(b, 4, 2, Charsets.US_ASCII) }
                            if (head != "ET") { tmp.delete(); return@withContext "$name is not an ExecuTorch model" }
                            gotPte = true
                        }
                        File(dir, target).delete()
                        if (!tmp.renameTo(File(dir, target))) return@withContext "Could not save $name"
                    }
                    if (!gotPte && !File(dir, "anulm.pte").exists()) "Choose the .pte model file" else null
                } catch (e: Throwable) { e.toString() }
            }
            importing = null
            if (err != null) load = Load.Failed(err)
            else {
                load = Load.Loading
                withContext(worker) { assistant?.close() }
                assistant = null; loadModel()
            }
        }
    }

    /** The test app's Models screen changed the chat's model ([TextModels.setChat]): the one in use is closed after the
     *  answer in progress and the other loaded. */
    fun reloadModel() {
        viewModelScope.launch {
            while (busy) kotlinx.coroutines.delay(300)
            load = Load.Loading
            withContext(worker) { assistant?.close() }
            assistant = null
            loadModel()
        }
    }

    /** Set by [retryModelLoad]: the next load is tried even after crashes. */
    @Volatile private var retryModel = false

    /** A grown-up's "try again" after the model was stopped for crashing the app (ModelGuard). */
    fun retryModelLoad() {
        if (load !is Load.Failed) return
        retryModel = true; load = Load.Loading
        viewModelScope.launch { loadModel() }
    }

    private suspend fun loadModel() = withContext(worker) {
        val ctx = getApplication<Application>()
        try {
            // the test app's chat on Gemma (the Models screen): typed questions, answered from the books by Gemma, no AnuLM loaded
            val gemma = !debugNoModel && TextModels.chat(ctx) == TextModels.GEMMA
            var found = if (debugNoModel) null else if (gemma) TextModels.gemmaFile(ctx) else ModelStore.find(ctx)
            if (found == null && !debugNoModel && ModelStore.packed(ctx)) {
                var shown = -1L
                found = ModelStore.unpack(ctx) { done, total ->
                    val mb = done / 1_000_000                    // decimal MB, as About shows the size
                    if (mb / 16 != shown / 16) { shown = mb; viewModelScope.launch(Dispatchers.Main) {
                        load = Load.Unpacking(mb, if (total > 0) total / 1_000_000 else -1) } }
                }
                set { load = Load.Loading }
            }
            if (found == null) {
                val dl = runCatching { downloadState(false) }.getOrNull()
                set { load = Load.Missing(ModelStore.external(ctx).absolutePath); if (download?.running != true) download = dl }
                return@withContext
            }
            val f: File = found
            val tokJson = ctx.assets.open("tokenizer.json").bufferedReader().readText()
            val tok = BpeTokenizer(tokJson)
            val kb = Knowledge(ctx.assets.open("knowledge.json").bufferedReader().readText())
            var templates = Prompts.chatTemplates
            var toolCalls = false               // a model trained to write tool calls (anulm.json "toolcall": true)
            var multiStep = false               // and multi-step traces (anulm.json "multistep": true; MultiStep.kt)
            var adapter = false                 // one file, switchable adapter (anulm.json "adapter": true; AdapterGate.kt)
            var calcSteps: Boolean? = null       // word problems by calculator steps (anulm.json "calc_steps"; unset: as "toolcall")
            File(f.parentFile, "anulm.json").takeIf { !gemma && it.exists() }?.let {
                val meta = JSONObject(it.readText())
                val t = meta.getJSONObject("templates")
                templates = mapOf("en" to t.getString("en"), "hi" to t.getString("hi"))
                // the model's own templates are used; one that differs from prompts.json is said in the log (the PC trains from that file)
                if (templates != Prompts.chatTemplates) android.util.Log.w("AnuLM", "anulm.json templates differ from prompts.json: $templates")
                kb.readingLayout = meta.optString("reading_layout", "last").ifEmpty { "last" }
                toolCalls = meta.optBoolean("toolcall", false)
                multiStep = meta.optBoolean("multistep", false)
                adapter = meta.optBoolean("adapter", false)
                if (meta.has("calc_steps")) calcSteps = meta.optBoolean("calc_steps")
            }
            TextModels.calcSteps(ctx)?.let { calcSteps = it }   // the debug extra "calcsteps" (run.py --calcsteps on|off)
            // a load that crashed the app twice is not tried again by itself (ModelGuard): the rest of the app works
            if (!ModelGuard.begin(ctx, retry = retryModel.also { retryModel = false })) {
                set { load = Load.Failed(if (lang == "hi") "पिछली दो बार अनु के जागते समय ऐप बंद हो गया।" else "The app closed twice while Anu was waking up.", stopped = true) }
                return@withContext
            }
            val t0 = System.currentTimeMillis()
            val a = try {
                if (gemma) Assistant(null, kb, templates, toolCalls = true, model = TextModels.open(ctx, TextModels.GEMMA))
                else Assistant(AnuLMEngine(f.absolutePath, tok, adapter = adapter), kb, templates, toolCalls, multiStep,
                    calcSteps = calcSteps ?: toolCalls)
            }
                finally { ModelGuard.end(ctx) }
            // tools switched off in the agent settings are left out of the tool-call grammar (Assistant.offTools)
            a.offTools = { AgentPrefs.TOOLS.filter { agentPrefs.mode(it) == AgentPrefs.Mode.OFF }.toSet() }
            a.commonWords = runCatching { WordList.fromTokenizer(tokJson) }.getOrDefault(emptySet())
            // the PC's reader file beside the model, only by the developer switch (TextModels.readerMode, off by default)
            (a.text as? AnuLMText)?.let { t -> TextModels.readerMode(ctx).takeIf { it != "off" }?.let { mode ->
                File(f.parentFile, TextModels.READER_FILE).takeIf { it.exists() }?.let { rf -> runCatching {
                    val cut = File(f.parentFile, "anulm_reader.json").takeIf { it.exists() }
                        ?.let { JSONObject(it.readText()).optJSONObject("reader")?.optJSONObject("cut") }
                    val r = ai.anulm.sdk.ReaderFile(rf.absolutePath, tok, cut?.optDouble("hi", -0.25)?.toFloat() ?: -0.25f,
                        cut?.optDouble("en", 0.0)?.toFloat() ?: 0f)
                    t.fileReaderJudges = mode == "judge"
                    t.fileReader = { q, ps, hi -> synchronized(r) { r.read(q, ps, hi) } }
                    android.util.Log.i("AnuLM", "reader file on ($mode): ${rf.length() shr 20} MB")
                }.onFailure { android.util.Log.w("AnuLM", "reader file not loaded", it) } } } }
            a.glossary = runCatching { fun asset(n: String) = ctx.assets.open(n).bufferedReader().readText()
                Translate.entries(asset("words_en_v1.json"), asset("speak_en_v1.json"), asset("glossary_en_hi_v1.tsv")) }.getOrDefault(emptyList())
            // the class's books before the books: the search made in the background is then the one asked (Assistant.warmSearch);
            // set after, a search of every pack was made first, slowing the first spoken question (OPPO, 22 Dec 2026)
            a.only = onlyWanted
            a.allow = allowWanted
            if (packsOf == packClass) a.packs = loadedPacks else usePacks(a, packClass)
            a.embedder = if (NativeGuard.translated) null else runCatching { Embedder.open(getApplication()) }.getOrNull()
            a.memory = memory
            memory.store.embedder = a.embedder?.let { GemmaQueryEmbedder(it) }
            set { betterSearch = if (a.embedder != null) "on" else "off"; searchOffer = a.embedder == null && a.packs.isNotEmpty() && offerSearchNow() }
            android.util.Log.i("AnuLM", "meaning search: " + (if (a.embedder != null) "on" else "off (keyword search)"))
            val ms = System.currentTimeMillis() - t0
            assistant = a
            a.uiLang = lang
            a.bookOnly = bookOnly
            a.only = onlyWanted
            a.allow = allowWanted
            // the class may have changed while the model loaded
            if (packClass != packsOf) usePacks(a, packClass)
            events.log(EventType.MODEL_LOADED, EventKey.SIZE_MB to f.length() / 1_000_000, EventKey.DURATION_MS to ms)
            set {
                load = Load.Ready(ms, f.length() / 1_000_000, kb.passages.size)
                waitingPhoto?.let { (u, q, d) -> waitingPhoto = null; lookUri(u, q, d) }
            }
            if (!debugNoModel && !gemma) lookForUpgrade()
        } catch (e: Throwable) {
            events.error("model", e)
            // the error text can carry file paths: shown in full only in debug builds
            set { load = Load.Failed(loadErrorText(e, hi = lang == "hi", debug = BuildConfig.DEBUG)) }
        }
    }

    private suspend fun set(block: () -> Unit) = withContext(Dispatchers.Main) { block() }

    private fun update(id: Long, f: (Msg) -> Msg) {
        val i = messages.indexOfFirst { it.id == id }
        if (i >= 0) messages[i] = f(messages[i])
    }

    fun ask(raw: String) {
        val q = raw.trim()
        if (q.isEmpty() || busy) return
        // ChildSafety first, in every mode and before the model is even needed
        if (safetyCard(q, voiceTurn)) { voiceTurn = false; return }
        val a = assistant ?: return
        speakTarget = null; talk = null   // a typed question ends spoken-English practice
        busy = true
        stopFlag.set(false)
        speaker.stop()
        val byVoice = voiceTurn
        voiceTurn = false
        // the child already said "यही सवाल है" to it: not asked again as maybe misheard
        val confirmed = confirmedTurn
        confirmedTurn = false
        // Guardrails first (KidSafety.kt): in the kid app an unsafe question never reaches the planner, packs or model,
        // and a phone number typed in is hidden in the chat and not kept.
        val stop = if (studyMode) KidSafety.check(q, hi = q.any { it in 'ऀ'..'ॿ' } || Roman.isHinglish(q)) else null
        if (stop != null) {
            messages.add(Msg(nextId++, user = true, text = KidSafety.mask(q)))
            val sid = nextId++
            val sl = if (stop.reply.any { it in 'ऀ'..'ॿ' }) "hi" else "en"
            messages.add(Msg(sid, user = false, text = stop.reply, answer = Assistant.Answer(Assistant.Kind.NOTE, sl, stop.reply)))
            busy = false
            events.log(EventType.SAFETY, EventKey.WHERE to stop.kind.name.lowercase())
            speakIfVoice(sid, byVoice)
            return
        }
        // Hint first: a number typed after a sum's hint is the child's try at that sum, not a new question.
        val open = openTry?.let { tid -> messages.firstOrNull { it.id == tid } }?.takeIf { it.hidden }
        if (open?.tutor?.sum != null && (Doubt.read(q) != null || Doubt.remainder(open.tutor.sum, q) != null)) { doubtTry(open, q, byVoice); return }
        val verdict = open?.takeIf { it.tutor?.sum == null }?.let { HintFirst.check(it.tutor!!, q) }
        if (open != null && verdict != null) { answerTry(open, q, verdict, byVoice); return }
        openTry = null                       // a new question leaves the sum behind
        if (studyMode && byVoice && HomeVoice.writeIt(q)) { writeItAsk(q); return }
        if (studyMode && PLAN_ASK.containsMatchIn(q)) { startPlanTalk(q); return }
        messages.add(Msg(nextId++, user = true, text = q))
        val id = nextId++
        messages.add(Msg(id, user = false, text = "", pending = true))
        events.log(EventType.QUESTION_ASKED, EventKey.LENGTH to q.length, EventKey.SOURCE to if (byVoice) "voice" else "typed")
        viewModelScope.launch {
            val t0 = System.currentTimeMillis()
            // A command becomes actions; a question (or a plan that is one answer) goes to answer().
            // With a page set, a question about it is answered from the page first (not planned as actions).
            val fromPage = if (a.page != null) withContext(worker) { runCatching { a.fromPage(q) }.getOrNull() } else null
            if (fromPage != null) {
                update(id) { it.copy(text = fromPage.text, answer = fromPage, pending = false, ms = System.currentTimeMillis() - t0,
                    anim = runCatching { Anim.forQuestion(q, fromPage.lang) }.getOrNull()) }
                busy = false; persist(); speakIfVoice(id, byVoice)
                return@launch
            }
            // A sum worked out in code (a trig ratio, a current, a quadratic's zeroes) is an answer, not actions.
            val worked = runCatching { Anim.solved(q, a.langOf(q)) }.getOrNull() != null
            // In study mode nothing is a phone action: every message is a question for the tutor.
            val steps = if (worked || studyMode) null else withContext(worker) { a.actionPlan(q) }
            if (steps != null) {
                // "kal 6 baje alarm laga do": the Hindi texts, shown in Roman letters (and read in Hindi).
                val roman = Roman.isHinglish(q)
                val lang = if (roman) "hi" else a.langOf(q)
                val p = agentPrefs
                val live = steps.filterIndexed { i, s -> s.kind == "tool" && !off(s) && i < p.maxSteps }
                // Several things to do, or a tool set to "Ask": the plan is shown first and nothing
                // runs until "do all".
                val acts = if (live.size >= 2 || live.any { p.mode(it.tool) == AgentPrefs.Mode.ASK })
                    steps.mapIndexed { i, s -> Action(s, when {
                        s.kind == "unsupported" -> "unsupported"; s.kind == "answer" -> "skipped"
                        i >= p.maxSteps -> "limit"; off(s) -> "off"; else -> "planned" }) }
                else runLocalSteps(steps, lang)
                val ans = Assistant.Answer(Assistant.Kind.ACT, lang, acts.joinToString("\n") { Tools.describe(it.step, lang) }, roman = roman)
                markFresh(id, acts)
                update(id) { it.copy(text = ans.text, answer = ans, actions = acts, pending = false, ms = System.currentTimeMillis() - t0) }
                busy = false
                persist()
                speakIfVoice(id, byVoice)
                return@launch
            }
            val res = try {
                withContext(worker) {
                    val started = System.currentTimeMillis()
                    android.util.Log.i("AnuLM", "ANSWER timing: waited ${started - t0} ms for the worker")
                    a.answer(q, onPartial = { partial ->
                        viewModelScope.launch(Dispatchers.Main) {
                            update(id) { if (it.answer == null) it.copy(text = partial, pending = false, streaming = true) else it }
                            if (byVoice || readAloud) speakEarly(id, partial, a.langOf(q))
                        }
                    }, stop = { stopFlag.get() }, heard = byVoice && !confirmed)
                        .also { android.util.Log.i("AnuLM", "ANSWER timing: answered in ${System.currentTimeMillis() - started} ms") }
                }
            } catch (e: Throwable) {
                android.util.Log.e("AnuLM", "answer failed", e)
                events.error("answer", e)
                val t = if (lang == "hi") "माफ़ करना, अभी जवाब नहीं बन पाया। फिर से पूछकर देखो।" else "Sorry, I could not make an answer just now. Please ask again."
                update(id) { it.copy(text = t, answer = Assistant.Answer(Assistant.Kind.NOTE, lang, t), pending = false, streaming = false) }
                busy = false
                return@launch
            }
            val ms = System.currentTimeMillis() - t0
            val anim = runCatching { Anim.forQuestion(q, res.lang) }.getOrNull()
            // the child's learning style (Settings): short or step by step, for written answers
            val styled = if (res.kind == Assistant.Kind.FREE || res.kind == Assistant.Kind.READ) res.copy(text = LearnStyle.apply(res.text, learnStyle)) else res
            // a sum in the kid app: a hint first, the child tries (HintFirst)
            // (not in live voice, where there are no buttons to tap: there the hint is spoken and the child says a number)
            val tutor = if (studyMode && res.kind == Assistant.Kind.CALC) HintFirst.forCalc(res.text, hi = lang == "hi" || res.lang == "hi", doubt = !live) else null
            update(id) { it.copy(text = styled.text, answer = styled, pending = false, streaming = false, ms = ms, anim = anim, tutor = tutor) }
            if (tutor != null) openTry = id
            if (tutor?.sum != null) whereStuck()
            // a book answer, then one small question on it (FollowUp), in the chat with buttons (not in live voice)
            if (studyMode && !live && res.kind == Assistant.Kind.READ && !res.notInBook) followUp(q, res)
            events.log(EventType.ANSWER_SHOWN, EventKey.SOURCE to res.kind.name, EventKey.DURATION_MS to ms)
            busy = false
            persist()
            if (!res.stopped) speakIfVoice(id, byVoice)
        }
    }

    fun stop() = stopFlag.set(true)

    /** A question heard on the first screen (AnuHome): asked as a spoken one. */
    /** A heard question; [confirmed] when the child said "हाँ, सही है" to it, so it is not asked again as maybe misheard. */
    fun askSpoken(text: String, confirmed: Boolean = false) { if (busy) return; voiceTurn = true; confirmedTurn = confirmed; ask(text) }

    /** The next page read by the camera is the first screen's: अनु says what she thinks it is, the child confirms. */
    var photoChoice by mutableStateOf(false)
    /** "मेरी किताबें में जोड़ो" from a photo: the kid app opens the books (where the full scanner adds pages). */
    var wantBooks by mutableStateOf(false)

    // ---------------------------------------------------------------- "not in the book: which chapter?"
    /** The child's question that [msgId] answers. */
    fun questionOf(msgId: Long): String = messages.takeWhile { it.id != msgId }.lastOrNull { it.user }?.text.orEmpty()

    /** The class's chapters, for "which chapter shall we read?": pack id, chapter number, "subject · chapter". */
    fun classChapters(): List<Triple<String, Int, String>> = allPacks.filter { p -> allowWanted?.contains(p.id) ?: true }
        .flatMap { p -> chapters(p.id).map { c -> Triple(p.id, c.no, "${shortTitle(p)} · ${c.title(lang)}") } }

    /** The question again, answered from the chapter the child picked (the chapter chat's scope). */
    fun askInChapter(packId: String, chapterNo: Int, q: String) {
        if (busy || q.isBlank()) return
        openChapterChat(packId, chapterNo, intro = false)
        ask(q)
    }

    /** The question again, from a photo of the page: the scanner opens, and once the page is read it is asked. */
    private var askAfterPage: String? = null
    fun askFromPage(q: String) { askAfterPage = q.ifBlank { null }; studyRequest = "scan" }

    /** Kept for the teacher (what अनु remembers, where the child and the parents see it). */
    fun noteForTeacher(q: String) {
        if (q.isBlank()) return
        memoryWork({ memory.store.add(ai.anulm.sdk.memory.MemoryStore.Kind.FACT, t("Ask the teacher: ", "टीचर से पूछना: ") + q,
            mapOf("type" to "ask_teacher"), embedNow = false) })
        say(t("Written down. You'll find it under \"What Anu remembers\".", "लिख लिया। यह \"अनु को क्या याद है\" में मिलेगा।"))
    }

    /** The first screen's photo, kept (uri, delete after) until the child says what it is. */
    private var choicePhoto: Pair<android.net.Uri, Boolean>? = null
    private fun dropChoicePhoto() {
        val (uri, delete) = choicePhoto ?: return
        choicePhoto = null
        if (delete) runCatching { getApplication<Application>().contentResolver.delete(uri, null, null) }
    }

    /** A spoken sum (HomeVoice.writeIt): अनु asks for it typed, or for a photo of the copy, which she then checks. */
    private fun writeItAsk(q: String) {
        messages.add(Msg(nextId++, user = true, text = q))
        val id = nextId
        say(t("Sums are easier to get right in writing. Type this one, or show me a photo of your copy and I'll check it.",
            "गणित का सवाल लिखकर ज़्यादा ठीक होता है। इसे लिख दो, या अपनी copy की फ़ोटो दिखाओ, मैं जाँच दूँगी।"),
            listOf("${WRITE}type:${HomeVoice.shown(q)}" to t("Type it", "लिखकर भेजो"), "${WRITE}photo" to t("Photo of my copy", "copy की फ़ोटो")))
        busy = false
        speakIfVoice(id, true)
    }

    private fun writeChosen(msgId: Long, key: String) {
        val m = messages.firstOrNull { it.id == msgId } ?: return
        val label = m.choices.firstOrNull { it.first == key }?.second ?: return
        update(msgId) { it.copy(choices = emptyList()) }
        messages.add(Msg(nextId++, user = true, text = label))
        if (key == "${WRITE}photo") { studyRequest = "copy"; return }
        heard = nextId++ to key.removePrefix("${WRITE}type:")   // in the box below, to put right and send (the box says so)
    }

    private fun photoChosen(msgId: Long, key: String) {
        val m = messages.firstOrNull { it.id == msgId } ?: return
        val label = m.choices.firstOrNull { it.first == key }?.second ?: return
        update(msgId) { it.copy(choices = emptyList()) }
        messages.add(Msg(nextId++, user = true, text = label))
        if (PhotoKind.of(key) != PhotoKind.WORK) dropChoicePhoto()
        when (PhotoKind.of(key)) {
            PhotoKind.PAGE -> say(t("Ask me anything from this page. To keep it, add it to My books.", "इस पन्ने से कुछ भी पूछो। रखना हो तो मेरी किताबें में जोड़ लो।"),
                listOf(PhotoKind.BOOKS to t("Add to My books", "मेरी किताबें में जोड़ो")))
            PhotoKind.QUESTION -> { val q = pageRaw.joinToString(" ").trim(); clearPage(); if (q.isNotEmpty()) ask(q) }
            PhotoKind.WORK -> {
                clearPage()
                val photo = choicePhoto.also { choicePhoto = null }
                if (photo != null) { checkCopy(photo.first, "", photo.second); return }
                say(t("Let's match your answer. Take the photo of your written work once more.", "चलो जवाब मिलाते हैं। अपनी लिखी copy की फ़ोटो एक बार फिर लो।")); studyRequest = "copy"
            }
            null -> when (key) {
                PhotoKind.BOOKS -> if (keepPage()) say(t("Kept in My books, in \"Pages from the chat\". Ask me anything from it.",
                        "\"मेरी किताबें\" में \"चैट से पन्ने\" में रख लिया। इससे कुछ भी पूछो।"), listOf(PhotoKind.OPEN to t("Open My books", "मेरी किताबें खोलो")))
                    else say(t("There was no writing on this page to keep.", "इस पन्ने पर रखने लायक कुछ लिखा नहीं मिला।"))
                PhotoKind.OPEN -> wantBooks = true
            }
        }
    }

    /** Bumped when a page is kept from the chat, so मेरी किताबें reads the shelf again (KidShell). */
    var booksChanged by mutableStateOf(0); private set

    /** The page photo just read, kept in मेरी किताबें: one book of pages from the chat, a page added each time. False when it
     *  has no writing. */
    private fun keepPage(): Boolean {
        val text = pageRaw.joinToString("\n").trim()
        if (text.isEmpty()) return false
        return runCatching {
            val store = BookStore.of(getApplication())
            val old = store.load(CHAT_BOOK)
            val pages = old?.pages.orEmpty()
            store.save(Book.of(CHAT_BOOK, t("Pages from the chat", "चैट से पन्ने"), Book.PHOTOS, pages + BookPage((pages.maxOfOrNull { it.no } ?: 0) + 1, text),
                created = old?.created ?: System.currentTimeMillis(), saved = true))
            booksChanged++
        }.onFailure { android.util.Log.w("AnuLM", "keep page", it) }.isSuccess
    }

    /** "अनु से अपनी तरफ़ से पूछो" under a book-only "not in the book": that one question, answered by the model from
     *  its own knowledge, in place of the note (the chat stays book only). */
    fun askOwn(msgId: Long) {
        val a = assistant ?: return
        if (busy) return
        val i = messages.indexOfFirst { it.id == msgId }.takeIf { it > 0 } ?: return
        val q = messages.subList(0, i).lastOrNull { it.user }?.text ?: return
        busy = true
        stopFlag.set(false)
        speaker.stop()
        update(msgId) { it.copy(text = "", answer = null, pending = true) }
        events.log(EventType.QUESTION_ASKED, EventKey.LENGTH to q.length, EventKey.SOURCE to "own_after_book")
        viewModelScope.launch {
            val t0 = System.currentTimeMillis()
            val res = try {
                withContext(worker) {
                    a.answer(q, own = true, stop = { stopFlag.get() }, onPartial = { partial ->
                        viewModelScope.launch(Dispatchers.Main) {
                            update(msgId) { if (it.answer == null) it.copy(text = partial, pending = false, streaming = true) else it }
                        }
                    })
                }
            } catch (e: Throwable) {
                events.error("answer", e)
                val t = if (lang == "hi") "माफ़ करना, अभी जवाब नहीं बन पाया। फिर से पूछकर देखो।" else "Sorry, I could not make an answer just now. Please ask again."
                Assistant.Answer(Assistant.Kind.NOTE, lang, t)
            }
            val styled = if (res.kind == Assistant.Kind.FREE || res.kind == Assistant.Kind.READ) res.copy(text = LearnStyle.apply(res.text, learnStyle)) else res
            update(msgId) { it.copy(text = styled.text, answer = styled, pending = false, streaming = false, ms = System.currentTimeMillis() - t0) }
            events.log(EventType.ANSWER_SHOWN, EventKey.SOURCE to res.kind.name, EventKey.DURATION_MS to System.currentTimeMillis() - t0)
            busy = false
            persist()
            if (!res.stopped) speakIfVoice(msgId, false)
        }
    }

    // ---------------------------------------------------------------- agent actions
    /** Local steps run at once, in order; a step that "uses" another gets its value (a sum, a time). */
    private fun runLocalSteps(steps: List<Agent.Step>, lang: String): List<Action> {
        val ctx = getApplication<Application>()
        val out = ArrayList<Action>()
        for ((i, s) in steps.withIndex()) {
            val input = s.uses?.let { out.getOrNull(it)?.value }
            out += when {
                s.kind == "unsupported" -> Action(s, "unsupported")
                s.kind == "answer" -> Action(s, "skipped")
                i >= agentPrefs.maxSteps -> Action(s, "limit")
                off(s) -> Action(s, "off")
                s.tool in Tools.HANDOFF -> Action(s, "ready")
                else -> Tools.runLocal(ctx, s, lang, input).let { Action(s, if (it.ok) "done" else "failed", it.text, it.value) }
            }
        }
        return out
    }

    /** "Do all" on a plan: local steps run now, in order (a step that uses another gets its value);
     *  hand-off steps become buttons, since each opens another app the person finishes in. */
    fun runPlan(msgId: Long) {
        val m = messages.firstOrNull { it.id == msgId } ?: return
        val ctx = getApplication<Application>()
        val lang = m.answer?.lang ?: lang
        val out = m.actions.toMutableList()
        for ((i, act) in out.withIndex()) {
            if (act.state != "planned") continue
            val s = act.step
            out[i] = if (s.tool in Tools.HANDOFF) act.copy(state = "ready")
                     else Tools.runLocal(ctx, s, lang, s.uses?.let { out.getOrNull(it)?.value })
                         .let { act.copy(state = if (it.ok) "done" else "failed", result = it.text, value = it.value) }
        }
        markFresh(msgId, out, m.actions)
        update(msgId) { it.copy(actions = out) }
        persist()
    }

    /** Steps finished just now ("id:i"): their tick springs in once, with a buzz; restored ones do not. */
    private val freshDone = HashSet<String>()
    fun takeFresh(id: Long, i: Int) = freshDone.remove("$id:$i")
    private fun markFresh(id: Long, acts: List<Action>, before: List<Action>? = null) {
        acts.forEachIndexed { i, a -> if (a.state == "done" && before?.getOrNull(i)?.state != "done") freshDone += "$id:$i" }
    }

    /** A tool the person turned off in agent settings (the calculator changes nothing and stays on). */
    private fun off(s: Agent.Step) = s.kind == "tool" && s.tool != "calculator" && agentPrefs.mode(s.tool) == AgentPrefs.Mode.OFF

    /** "Always allow" on a plan shown because a tool is set to Ask: those tools become Allow, and the plan runs. */
    fun allowAlways(msgId: Long) {
        val m = messages.firstOrNull { it.id == msgId } ?: return
        for (act in m.actions) if (act.state == "planned" && agentPrefs.mode(act.step.tool) == AgentPrefs.Mode.ASK)
            act.step.tool?.let { agentPrefs.set(it, AgentPrefs.Mode.ALLOW) }
        runPlan(msgId)
    }

    /** "Answer again" on the last answer: the same question is asked once more (free answers sample). */
    fun regenerate(msgId: Long) {
        if (busy) return
        val i = messages.indexOfFirst { it.id == msgId }
        if (i < 1 || i != messages.lastIndex || !messages[i - 1].user || messages[i - 1].image != null) return
        val q = messages[i - 1].text
        messages.removeAt(i); messages.removeAt(i - 1)
        ask(q)
    }

    /** A past question back in the input box, to change and send again. */
    fun editQuestion(q: String) { if (!busy) heard = (nextId++ to q) }

    /** Leave one step out of a plan before "do all", or put it back. */
    fun toggleStep(msgId: Long, i: Int) {
        update(msgId) { msg -> msg.copy(actions = msg.actions.toMutableList().also { l ->
            val a = l[i]
            l[i] = a.copy(state = when (a.state) { "planned" -> "dropped"; "dropped" -> "planned"; else -> a.state })
        }) }
    }

    fun cancelPlan(msgId: Long) {
        update(msgId) { msg -> msg.copy(actions = msg.actions.map { if (it.state == "planned" || it.state == "dropped") it.copy(state = "cancelled") else it }) }
        persist()
    }

    /** The person tapped a hand-off card: open the phone's own screen for it. */
    fun openAction(msgId: Long, i: Int, ctx: android.content.Context) {
        val m = messages.firstOrNull { it.id == msgId } ?: return
        val act = m.actions.getOrNull(i) ?: return
        val r = Tools.open(ctx, act.step, m.answer?.lang ?: lang)
        if (r.ok) freshDone += "$msgId:$i"
        update(msgId) { msg -> msg.copy(actions = msg.actions.toMutableList().also { it[i] = act.copy(state = if (r.ok) "done" else "failed", result = r.text, value = r.value) }) }
        persist()
    }

    /** Undo a saved note, or cancel a reminder the app is keeping. */
    fun undo(msgId: Long, i: Int) {
        val m = messages.firstOrNull { it.id == msgId } ?: return
        val act = m.actions.getOrNull(i) ?: return
        val v = act.value ?: return
        val hi = (m.answer?.lang ?: lang) == "hi"
        val msg = if (act.step.tool == "set_reminder") { Reminders.cancel(getApplication(), v.toInt()); if (hi) "याद दिलाना रद्द" else "Reminder cancelled" }
                  else if (act.step.tool == "save_contact") { v.split("\t").let { People(getApplication()).remove(it[0], it.getOrElse(1) { "" }) }; if (hi) "नंबर हटा दिया" else "Number removed" }
                  else { Notes(getApplication()).removeLast(v); if (hi) "नोट हटा दिया" else "Note removed" }
        update(msgId) { x -> x.copy(actions = x.actions.toMutableList().also { it[i] = act.copy(state = "undone", result = msg) }) }
        persist()
    }

    // ---------------------------------------------------------------- voice and photos
    private val recorder = Recorder()
    var listening by mutableStateOf(false); private set
    /** The latest transcript for the input box, with a counter so the same words twice still land. */
    var heard by mutableStateOf<Pair<Long, String>?>(null); private set
    var hearing by mutableStateOf(false); private set
    private var noteText by mutableStateOf<String?>(null)
    var voiceNote: String?
        get() = noteText
        set(v) { noteText = v; noteFix = null }
    /** UI point 89: the one thing to do about [voiceNote], shown as its single button: "copy" or "scan" (take the
     *  photo again), "tts" (the phone's voice settings), "mic" (try the microphone again), "settings" (this app's
     *  permissions). Null: the note only has its cross. A new note clears it. */
    var noteFix by mutableStateOf<String?>(null); private set
    fun note(text: String, fix: String) { voiceNote = text; noteFix = fix }
    /** Says the note aloud when answers are read aloud (the child is looking at the paper, not the screen). */
    private fun speakNote() { if (readAloud) voiceNote?.let { speaker.speak(GUIDE_SPEECH, it, lang) } }
    /** Spoken as the camera opens for a copy check or a page scan (UI point 26). */
    fun guideCamera(copy: Boolean) { if (readAloud) speaker.speak(GUIDE_SPEECH, PhotoQuality.guide(copy, lang), lang) }
    /** Microphone loudness, 0..1, while listening: the wave in the input bar. */
    var level by mutableStateOf(0f); private set

    // ---------------------------------------------------------------- live voice (hands-free)
    /** The hands-free voice loop: the microphone stays open like a call; each pause sends what was said,
     *  the answer is read aloud, and speaking over it stops the voice (barge-in). */
    var live by mutableStateOf(false); private set
    /** The last hands-free turn's timings (audio length, speech recognition, answer, first sound). */
    var lastLiveTiming = ""; private set
    /** From the end of the last spoken question to अनु's first sound (or the answer on screen, when nothing is read), in ms. */
    var lastAnswerMs = 0L; private set
    private var lastEar = "model"
    /** What the loop is doing, for the screen: listening, hearing (speech to text), thinking, speaking. */
    var liveState by mutableStateOf("listening"); private set
    /** A sum heard in live voice, waiting for "यही सवाल है?" (HomeVoice.isSum); null when none is. */
    var liveSum by mutableStateOf<String?>(null); private set
    private var liveVoice: LiveVoice? = null

    /** Hindi ear: indic-lekhan (sherpa-onnx), used for hands-free turns when the language is Hindi and its
     *  files are on the phone (private asr_hi, or asr_hi in the external files dir for a dev push).
     *  Twice as accurate as the model's own ear on Hindi (WER 24% vs 45%) and ~100x faster; see
     *  docs/REVIEW_indic_lekhan_asr.md. English and Hinglish stay on the model's ear.
     *  IndicConformer is used instead when its files are on the phone (half the word errors of indic-lekhan on
     *  FLEURS Hindi, docs/HINDI_EAR_EVAL.md). */
    private var hindiEar: AsrEngine? = null
    private var hindiEarLoading = false
    /** The Hindi ear's download (137 MB, once) in percent, null when none runs: shown over the answer bar. */
    var earDownload by mutableStateOf<Int?>(null); private set
    /** Which Hindi ear is loaded, for the logs. */
    private var hindiEarName = "indic-lekhan"

    private fun conformerDir(): java.io.File? {
        val ctx = getApplication<android.app.Application>()
        return listOfNotNull(java.io.File(ctx.filesDir, IndicConformerFiles.DIR), ctx.getExternalFilesDir(null)?.let { java.io.File(it, IndicConformerFiles.DIR) })
            .firstOrNull { IndicConformerFiles.missing(it).isEmpty() }
    }

    private fun hindiDir(): java.io.File? {
        val ctx = getApplication<android.app.Application>()
        return listOfNotNull(java.io.File(ctx.filesDir, "asr_hi"), ctx.getExternalFilesDir(null)?.let { java.io.File(it, "asr_hi") })
            .firstOrNull { IndicLekhanFiles.missing(it).isEmpty() }
    }

    /** Loads the Hindi ear: IndicConformer if it is on the phone, else indic-lekhan if that is (an older install),
     *  else IndicConformer is downloaded first (137 MB, checksummed, resumable). */
    private fun prepareHindiEar() {
        if (hindiEar != null || hindiEarLoading) return
        if (NativeGuard.translated) { android.util.Log.i("AnuLM", "hindi ear off: arm translation (emulator)"); return }
        hindiEarLoading = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val ctx = getApplication<android.app.Application>()
                val lekhan = hindiDir()
                var cd = conformerDir()
                if (cd == null && lekhan == null) {
                    val m = ai.anulm.sdk.ModelManifest.parse(ctx.assets.open("asr_conformer_manifest.json").bufferedReader().readText())
                    val d = java.io.File(ctx.filesDir, IndicConformerFiles.DIR).apply { mkdirs() }
                    ModelStore.downloader().download(m, d, progress = { done, total ->
                        val pct = if (total > 0) (done * 100 / total).toInt() else 0
                        if (pct != earDownload) viewModelScope.launch(Dispatchers.Main) { if (hindiEarLoading) earDownload = pct } })
                    cd = d
                }
                val t0 = System.currentTimeMillis()
                if (cd != null) { hindiEar = IndicConformerEngine(cd); hindiEarName = "indic-conformer" }
                else { hindiEar = SherpaEngine(lekhan!!); hindiEarName = "indic-lekhan" }
                android.util.Log.i("AnuLM", "hindi ear $hindiEarName ready in ${System.currentTimeMillis() - t0} ms from ${cd ?: lekhan}")
            } catch (e: Throwable) {
                android.util.Log.w("AnuLM", "hindi ear not ready: ${e.message}")
            } finally { hindiEarLoading = false; viewModelScope.launch(Dispatchers.Main) { earDownload = null } }
        }
    }

    /** The English ear (MoonshineFiles), only when its files are on the phone: a trial, not downloaded (26 Dec 2026). */
    @Volatile private var englishEar: MoonshineEngine? = null
    @Volatile private var englishEarTried = false
    private fun englishDir(): java.io.File? {
        val ctx = getApplication<android.app.Application>()
        return listOfNotNull(java.io.File(ctx.filesDir, MoonshineFiles.DIR), ctx.getExternalFilesDir(null)?.let { java.io.File(it, MoonshineFiles.DIR) })
            .firstOrNull { MoonshineFiles.missing(it).isEmpty() }
    }

    /** The English ear, loaded on first use (about a second); null when its files are not here or it will not load. */
    private fun englishEar(): MoonshineEngine? {
        if (englishEar != null || englishEarTried || NativeGuard.translated) return englishEar
        synchronized(this) {
            if (englishEar != null || englishEarTried) return englishEar
            englishEarTried = true
            val d = englishDir() ?: return null
            val t0 = System.currentTimeMillis()
            englishEar = runCatching { MoonshineEngine(d) }.onFailure { android.util.Log.w("AnuLM", "english ear not ready: ${it.message}") }.getOrNull()
            android.util.Log.i("AnuLM", "english ear ${if (englishEar != null) "moonshine-tiny ready" else "off"} in ${System.currentTimeMillis() - t0} ms")
        }
        return englishEar
    }

    /** The whole utterance through the English ear (null: no English ear, or it heard nothing). */
    private fun hearEnglish(audio: FloatArray): String? = englishEar()?.hear(audio)?.takeIf { it.isNotBlank() }

    /** The whole utterance through the Hindi ear (null: not ready or it heard nothing). The live-mode cap of 20 s
     *  is lifted to the recording's length: with it, a minute of reading (or a long spoken question) ended inside
     *  feed() and came back empty (OPPO, 19 Dec). */
    private fun hearHindi(audio: FloatArray): String? {
        val e = hindiEar ?: return null
        val asr = StreamingAsr(e, maxMs = audio.size / 16 + 1_000)
        asr.begin(); asr.feed(audio)
        return asr.end().takeIf { it.isNotBlank() }
    }

    fun startLive() {
        if (live || assistant?.engine?.multimodal != true) return
        if (listening) stopListening()
        if (lang == "hi") prepareHindiEar()
        val v = LiveVoice(
            onStart = { viewModelScope.launch(Dispatchers.Main) {
                // Barge-in: the person talks over the answer being read.
                if (speaker.speaking != null) speaker.stop()
                if (live && !busy) liveState = "listening"
            } },
            onUtterance = { audio -> viewModelScope.launch(Dispatchers.Main) { liveHeard(audio) } },
            onLevel = { l -> viewModelScope.launch(Dispatchers.Main) { level = l } },
        )
        v.phoneTalking = { speaker.speaking != null }
        try { v.start() } catch (e: Throwable) { android.util.Log.w("AnuLM", "live mic", e); note(if (lang == "hi") "माइक शुरू नहीं हो पाया। कोई दूसरा ऐप माइक चला रहा हो तो उसे बंद करके फिर दबाओ।" else "The microphone did not start. If another app is using it, close that app and tap again.", "mic"); return }
        liveVoice = v; live = true; liveState = "listening"; voiceNote = null
        events.log(EventType.VOICE_USED, EventKey.WHERE to "live")
    }

    fun stopLive() {
        liveVoice?.stop(); liveVoice = null; liveSum = null
        live = false; level = 0f
        speaker.stop()
    }

    private fun sumCheck(q: String) = if (lang == "hi") "मैंने सुना: ${HomeVoice.shown(q)}। यही सवाल है?" else "I heard: ${HomeVoice.shown(q)}. Is that the question?"

    /** अनु asks something in live voice and listens again. */
    private fun liveAsk(say: String) {
        voiceNote = say
        speaker.speak(-1L, say, lang)
        liveVoice?.paused = false
        liveState = if (speaker.speaking != null) "speaking" else "listening"
    }

    /** The sum waiting in live voice, as it was heard or as the child typed it over: answered now. */
    fun liveSumSend(text: String) {
        val q = text.trim().ifEmpty { return }
        if (busy) return
        liveSum = null; voiceNote = null; speaker.stop()
        liveVoice?.paused = true
        voiceTurn = true; confirmedTurn = true; liveState = "thinking"
        ask(q)
        viewModelScope.launch {
            while (busy) kotlinx.coroutines.delay(50)
            liveVoice?.paused = false
            liveState = if (speaker.speaking != null) "speaking" else "listening"
        }
    }

    private fun liveHeard(audio: FloatArray) {
        val a = assistant ?: return
        if (!live || busy) return                    // still answering the last one: this was dropped
        liveVoice?.paused = true
        busy = true; liveState = "hearing"
        viewModelScope.launch {
            val t0 = System.currentTimeMillis()
            val hi = if (lang == "hi") try { withContext(Dispatchers.Default) { hearHindi(audio) } } catch (e: Throwable) { null }
                else try { withContext(Dispatchers.Default) { hearEnglish(audio) } } catch (e: Throwable) { null }
            val h = if (hi != null) null else try { withContext(worker) { a.hear(audio) } } catch (e: Throwable) { null }
            val heardMs = System.currentTimeMillis() - t0
            busy = false
            val text = (hi ?: h?.text)?.trim().orEmpty()
            lastEar = if (hi == null) "model" else if (lang == "hi") hindiEarName else "moonshine-tiny"
            if (text.isEmpty() || !live) { liveVoice?.paused = false; liveState = "listening"; return@launch }
            // A lone "यह" or a stray "*" (room noise): ask again, in the app's language, instead of answering it.
            if (HeardCheck.tooLittle(text) && (liveSum == null || HomeVoice.confirms(text) == null)) {   // a lone "हाँ" answers "यही सवाल है?"
                android.util.Log.i("AnuLM", "LIVE heard too little: \"$text\" (asked again)")
                val again = HeardCheck.sayAgain(lang == "hi")
                voiceNote = again
                speaker.speak(-1L, again, lang)
                liveVoice?.paused = false
                liveState = if (speaker.speaking != null) "speaking" else "listening"
                return@launch
            }
            voiceNote = null
            // A sum waits for "यही सवाल है?": a yes sends it, a no asks for it again, anything else is a new question.
            val pending = liveSum
            val said = pending?.let { HomeVoice.confirms(text) }
            val q = when (said) {
                true -> HomeVoice.shown(pending)            // what was shown and said yes to
                false -> { liveSum = null; liveAsk(if (lang == "hi") "ठीक है, सवाल फिर से बोलो, या नीचे लिख दो।" else "All right, say the question again, or type it below."); return@launch }
                null -> text
            }
            if (HomeVoice.CONFIRM_SUMS && said != true && HomeVoice.isSum(q)) { liveSum = q; liveAsk(sumCheck(q)); return@launch }
            liveSum = null
            firstSoundAt = 0L
            // Hands-free: no check in the input box; the question goes straight in, the answer is read aloud.
            voiceTurn = true; confirmedTurn = said == true; liveState = "thinking"
            ask(q)
            // ask() runs on; listen again once the answer is ready (it is being read aloud by then).
            while (busy) kotlinx.coroutines.delay(50)
            val doneMs = System.currentTimeMillis() - t0
            // the first sound is when audio comes out, not when the speaking was asked for (अनु's own voice takes seconds to
            // make a sentence; 22 Dec, voiceq counted from the ask). Not waited for here: the microphone opens again below,
            // so the child can cut in; runVoiceQuestion waits for it ([lastAskAt])
            lastAskAt = t0
            firstSoundAt = speaker.soundAt.takeIf { it >= t0 } ?: 0L
            lastAnswerMs = if (firstSoundAt > 0) firstSoundAt - t0 else doneMs
            lastLiveTiming = "ear=$lastEar heard=\"$text\" audio=${audio.size * 1000L / Mel.RATE}ms hear=${heardMs}ms answer_done=${doneMs}ms " +
                "first_sound=${if (firstSoundAt > 0) (firstSoundAt - t0).toString() + "ms" else "none"}"
            android.util.Log.i("AnuLM", "LIVE timing $lastLiveTiming")
            liveVoice?.paused = false
            liveState = if (speaker.speaking != null) "speaking" else "listening"
        }
    }

    /** Onboarding by voice (VoiceOnboarding): listens until a pause and gives the words to [onText] (null: nothing
     *  understood). Needs only an ear, not the model, which a first start may not have yet: the Hindi ear, or for
     *  English the model's ear when it is loaded (else the Hindi ear, which writes English words in Devanagari, and
     *  OnboardHear knows those spellings). Only an ear already on the phone is used: a first start never downloads
     *  140 MB unasked. False when there is no ear or the microphone could not start (the screen then asks by taps). */
    fun earOnce(lang: String, onText: (String?) -> Unit): Boolean {
        if (listening || live) return false
        val modelEar = lang == "en" && assistant != null
        if (!modelEar && hindiEar == null && !hindiEarLoading && conformerDir() == null && hindiDir() == null) return false
        if (!modelEar) prepareHindiEar()
        try {
            recorder.start(onLevel = { v -> viewModelScope.launch(Dispatchers.Main) { level = v } },
                onEnd = { viewModelScope.launch(Dispatchers.Main) { earOnceEnd(lang, onText) } }, maxSeconds = 8)
        } catch (e: Throwable) { android.util.Log.w("AnuLM", "onboarding mic", e); return false }
        listening = true
        android.util.Log.i("AnuLM", "ONBOARD listening")
        return true
    }

    /** Stops [earOnce] early without hearing (the child tapped a choice instead). */
    fun earOnceCancel() { if (listening) { listening = false; level = 0f; recorder.stop() } }

    private fun earOnceEnd(lang: String, onText: (String?) -> Unit) {
        if (!listening) return
        listening = false; level = 0f
        val audio = recorder.stop()
        if (audio.size < Mel.RATE / 3) { onText(null); return }
        hearing = true
        viewModelScope.launch {
            val t0 = System.currentTimeMillis()
            while (hindiEar == null && hindiEarLoading && System.currentTimeMillis() - t0 < 15_000) kotlinx.coroutines.delay(200)
            val a = assistant
            val text = try {
                if (lang == "en" && a != null) withContext(worker) { a.hear(audio).text }
                else withContext(Dispatchers.Default) { hearHindi(audio) }
            } catch (e: Throwable) { null }
            hearing = false
            android.util.Log.i("AnuLM", "ONBOARD heard=\"$text\" ear=${if (lang == "en" && a != null) "model" else hindiEarName}")
            onText(text?.trim()?.takeIf { it.isNotEmpty() })   // one word ("हाँ", a name) is a whole answer here
        }
    }

    /** Where the next spoken words go instead of the chat (a book's viva answer, BooksScreen), and their language. */
    private var voiceTo: ((String) -> Unit)? = null
    private var voiceToLang = "hi"
    /** Listens until a pause and hands the words to [onText]; false when the microphone could not start. */
    fun listenTo(lang: String, onMiss: (() -> Unit)? = null, onText: (String) -> Unit): Boolean {
        voiceTo = onText; voiceToLang = lang; voiceMiss = onMiss
        startListening()
        if (!listening) { voiceTo = null; voiceMiss = null }
        return listening
    }
    /** Told when [listenTo] heard nothing usable (too short, or noise). */
    private var voiceMiss: (() -> Unit)? = null
    /** Spoken turns in a row that gave nothing usable: the second says so and asks for a tap (no third "say it again"). */
    private var earMisses = 0
    private fun earMissed(): String {
        earMisses++
        return if (earMisses >= 2) t("It's noisy here and I couldn't hear well. Type it, or tap a button.", "यहाँ शोर है, मैं ठीक से सुन नहीं पाई। लिखकर या छूकर बता दो।")
            else t("Didn't catch that, try again", "समझ नहीं आया, फिर से बोलें")
    }

    fun startListening() {
        if (live || busy || listening || assistant?.engine?.multimodal != true) return
        if (lang == "hi" || lesson?.lang == "hi" || (voiceTo != null && voiceToLang == "hi")) prepareHindiEar()
        // Stops by itself after a pause (the person can still tap ■ sooner).
        try {
            recorder.start(onLevel = { v -> viewModelScope.launch(Dispatchers.Main) { level = v } },
                            onEnd = { viewModelScope.launch(Dispatchers.Main) { stopListening() } })
            listening = true; voiceNote = null
            events.log(EventType.VOICE_USED, EventKey.WHERE to "mic")
        } catch (e: Throwable) { android.util.Log.w("AnuLM", "mic", e); note(if (lang == "hi") "माइक शुरू नहीं हो पाया। कोई दूसरा ऐप माइक चला रहा हो तो उसे बंद करके फिर दबाओ।" else "The microphone did not start. If another app is using it, close that app and tap again.", "mic") }
    }

    /** Stops the microphone and puts the transcript in the input box, for the user to check and send. */
    fun stopListening() {
        if (!listening) return
        listening = false; level = 0f
        val audio = recorder.stop()
        val a = assistant ?: return
        if (audio.size < Mel.RATE / 2) { voiceTo = null; voiceMiss?.invoke(); voiceMiss = null; voiceNote = if (earMisses >= 1) earMissed() else { earMisses++; if (lang == "hi") "बहुत छोटा — बटन दबाकर बोलें" else "Too short — hold on and speak" }; return }
        busy = true; hearing = true
        val forLearn = learnVoice && lesson?.waiting == true
        val learnLang = lesson?.lang ?: lang
        viewModelScope.launch {
            // Hindi goes to the Hindi ear when it is ready (on the OPPO, 18 Dec: WER 23.9% against the model's ear
            // 43.1% on the 25 Hindi clips): a Learn answer in Hindi, and a question spoken while the app is in Hindi
            // (as hands-free voice does). Reading practice keeps the model's ear.
            val toCaller = voiceTo; voiceTo = null
            val onMiss = voiceMiss; voiceMiss = null
            val hindiTurn = if (toCaller != null) voiceToLang == "hi" else if (forLearn) learnLang == "hi" else readTarget == null && speakTarget == null && talk == null && lang == "hi"
            // English, likewise, goes to the English ear when it is on the phone (a question or a Learn answer; reading and speaking practice keep the model's ear)
            val englishTurn = !hindiTurn && (if (toCaller != null) voiceToLang != "hi" else if (forLearn) learnLang != "hi" else readTarget == null && speakTarget == null && talk == null)
            val hiText = if (hindiTurn) try { withContext(Dispatchers.Default) { hearHindi(audio) } } catch (e: Throwable) { null }
                else if (englishTurn) try { withContext(Dispatchers.Default) { hearEnglish(audio) } } catch (e: Throwable) { null } else null
            val h = if (hiText != null) Assistant.Heard(hiText, audio.size / 16000f, 0, 0, 0, 0) else try { withContext(worker) { a.hear(audio) } } catch (e: Throwable) { null }
            hearing = false; busy = false
            val target = readTarget
            if (h == null || HeardCheck.junk(h.text)) { learnVoice = false; onMiss?.invoke(); voiceNote = earMissed() }
            else if (toCaller != null) { earMisses = 0; toCaller(h.text.trim()) }
            else if (forLearn) learnHeardText(h.text.trim())
            else if (target != null) readResult(target, h.text, audio)
            else if (speakTarget != null) {
                val item = speakTarget!!
                val r0 = SpeakEnglish.check(item, h.text)
                val pron = if (r0.percent >= 50 && !SpeakEnglish.notEnglish(h.text))
                    try { withContext(worker) { a.pronounce(audio, r0.target) } } catch (e: Throwable) { null } else null
                speakResult(item, h.text, pron)
            }
            else if (talk != null) talkResult(h.text)
            else { earMisses = 0; heard = (nextId++ to h.text); voiceTurn = true }
        }
    }

    /** A photo that arrived before the model was ready (the app was restarted while the camera was
     *  open): read once the model has loaded. */
    private var waitingPhoto: Triple<android.net.Uri, String, Boolean>? = null

    /** A photo from the picker or the camera: decoded (at a reduced size) off the main thread, then
     *  [look]. [deleteAfter]: the camera's temporary MediaStore item, removed once read. */
    fun lookUri(uri: android.net.Uri, question: String, deleteAfter: Boolean = false) {
        val a = assistant
        if (a == null || busy) {
            waitingPhoto = Triple(uri, question, deleteAfter)
            voiceNote = if (lang == "hi") "फ़ोटो मिल गई: मॉडल तैयार होते ही देखी जाएगी" else "Got the photo: it will be read once the model is ready"
            return
        }
        if (a.engine?.multimodal != true) return
        busy = true
        viewModelScope.launch {
            val cr = getApplication<Application>().contentResolver
            val bmp = try { withContext(Dispatchers.IO) { Vision.load(cr, uri) } }
                catch (e: Throwable) { null }
            if (deleteAfter) withContext(Dispatchers.IO) { runCatching { cr.delete(uri, null, null) } }
            busy = false
            voiceNote = null
            if (bmp == null) voiceNote = if (lang == "hi") "फ़ोटो नहीं खुल सकी" else "Could not open that photo"
            else look(bmp, question)
        }
    }

    // ---------------------------------------------------------------- page scan
    /** Lines read from the scanned page, while one is set (for the bar above the input). */
    var pageLines by mutableStateOf(0); private set

    /** A photo of a book page: its text is read on the phone and becomes the context for the next questions. */
    fun scanPage(uri: android.net.Uri, deleteAfter: Boolean = false) {
        val a = assistant ?: return
        if (busy) return
        busy = true
        val hi = lang == "hi"
        viewModelScope.launch {
            val cr = getApplication<Application>().contentResolver
            val photo = try { withContext(Dispatchers.IO) { Vision.load(cr, uri) } } catch (e: Throwable) { null }
            val lines = try { photo?.let { withContext(Dispatchers.IO) { Ocr.lines(it) } } } catch (e: Throwable) { null }
            // the first screen's photo is kept until the child says what it is: "my written answer" checks this same photo
            dropChoicePhoto()
            if (photoChoice && !lines.isNullOrEmpty()) choicePhoto = uri to deleteAfter
            else if (deleteAfter) withContext(Dispatchers.IO) { runCatching { cr.delete(uri, null, null) } }
            busy = false
            val pieces = PageText.pieces(lines?.map { it.text }.orEmpty())
            if (pieces.isEmpty()) {
                val why = photo?.let { p -> runCatching { withContext(Dispatchers.Default) { PhotoQuality.advice(PhotoQuality.problem(p), lang) } }.getOrNull() }
                note(why ?: if (hi) "इस फ़ोटो में पढ़ने लायक कुछ नहीं मिला। पेज सीधा रखकर, रोशनी में फिर से फ़ोटो लो।" else "I could not find words in that photo. Hold the page straight, in good light, and try again.", "scan")
                speakNote()
                return@launch
            }
            a.page = pieces; pageLines = lines!!.size; pageRaw = lines.map { it.text }
            if (photoChoice) {
                // the first screen's camera: no mode picked before the photo; अनु's guess first, one tap to confirm
                photoChoice = false
                say(t("I read the photo. What is it?", "फ़ोटो पढ़ ली। यह क्या है?"), PhotoKind.order(PhotoKind.guess(pageRaw)).map { k -> k.key to k.label(lang) })
                return@launch
            }
            val ans = Assistant.Answer(Assistant.Kind.NOTE, lang, if (hi) "पेज पढ़ लिया (${lines.size} पंक्तियाँ)। अब इस पेज के बारे में पूछिए।"
                else "Page read (${lines.size} lines). Now ask about it.")
            messages.add(Msg(nextId++, user = false, text = ans.text, answer = ans))
            askAfterPage?.let { q -> askAfterPage = null; ask(q) }
        }
    }

    fun clearPage() { assistant?.page = null; pageLines = 0 }

    // ---------------------------------------------------------------- read aloud
    // ---------------------------------------------------------------- reading-speed meter (ReadingMeter.kt)
    /** "listening", "hearing" (the Hindi ear at work), or null; [meterScore] / [meterNote] after a reading. */
    var meterState by mutableStateOf<String?>(null); private set
    var meterScore by mutableStateOf<ReadingMeter.Score?>(null); private set
    var meterNote by mutableStateOf<String?>(null); private set
    var meterStartedAt by mutableStateOf(0L); private set
    private var meterText: String? = null

    /** Back to a fresh reading (next story, or leaving the screen). */
    fun meterReset() { meterScore = null; meterNote = null }

    /** Gets the Hindi ear ready (downloading it the first time) before the child starts. */
    fun meterPrepare() = prepareHindiEar()
    val meterEarReady: Boolean get() = hindiEar != null
    /** The Hindi ear is neither ready nor on its way (no download, a failed load, or an emulator): the reading
     *  screen says so with a retry instead of waiting for ever (UI C1). */
    val meterEarFailed: Boolean get() = hindiEar == null && !hindiEarLoading

    /** Starts a one-minute reading of [passage]; it ends after 3 s of quiet, at 60 s, or with [meterStop]. */
    fun meterStart(passage: String, classNo: Int, onScored: (ReadingMeter.Score) -> Unit) {
        if (meterState != null || listening || live) return
        meterScore = null; meterNote = null; meterText = passage
        meterWav?.let { f ->
            // debug: a recorded reading stands in for the microphone (MainActivity --es readwav)
            meterState = "listening"; meterStartedAt = System.currentTimeMillis()
            viewModelScope.launch { kotlinx.coroutines.delay(1500); meterHeard(Mel.readWav(f), classNo, onScored) }
            return
        }
        try {
            recorder.start(onLevel = { v -> viewModelScope.launch(Dispatchers.Main) { level = v } },
                onEnd = { viewModelScope.launch(Dispatchers.Main) { meterStop(classNo, onScored) } }, maxSeconds = 60, quietSeconds = 3.0)
            meterState = "listening"; meterStartedAt = System.currentTimeMillis()
            events.log(EventType.VOICE_USED, EventKey.WHERE to "reading_meter")
        } catch (e: Throwable) {
            android.util.Log.w("AnuLM", "meter mic", e)
            meterNote = t("The microphone did not start. Close any app using it and tap again.", "माइक शुरू नहीं हो पाया। कोई दूसरा ऐप माइक चला रहा हो तो उसे बंद करके फिर दबाओ।")
        }
    }

    fun meterStop(classNo: Int, onScored: (ReadingMeter.Score) -> Unit) {
        if (meterState != "listening") return
        val audio = recorder.stop(); level = 0f
        meterHeard(audio, classNo, onScored)
    }

    /** Debug: a WAV file in the external files folder read instead of the microphone. */
    var meterWav: java.io.File? = null

    private fun meterHeard(audio: FloatArray, classNo: Int, onScored: (ReadingMeter.Score) -> Unit) {
        val passage = meterText ?: return
        meterState = "hearing"
        viewModelScope.launch {
            val heard = try { withContext(Dispatchers.Default) { hearHindi(audio) } } catch (e: Throwable) { android.util.Log.w("AnuLM", "reading meter ear", e); null }
            val secs = ReadAloud.pauses(audio).second
            val s = heard?.let { ReadingMeter.score(passage, it, secs, classNo) }
            android.util.Log.i("AnuLM", "reading meter: ${"%.1f".format(secs)} s, heard=${heard?.take(80)}, wcpm=${s?.wcpm}")
            meterState = null
            if (s == null) meterNote = if (hindiEar == null) t("The Hindi ear is not ready yet. Try again in a minute.", "हिंदी कान अभी तैयार नहीं है। एक मिनट बाद फिर कोशिश करो।")
                                       else t("I couldn't hear enough. Read a little louder, from the start.", "ठीक से सुनाई नहीं दिया। शुरू से थोड़ा ज़ोर से पढ़ो।")
            else { meterScore = s; onScored(s) }
        }
    }

    /** Our own short passages to read aloud (assets/read_v1.json; anulm_written). */
    private val passages: List<Pair<String, String>> by lazy {
        val a = org.json.JSONObject(getApplication<Application>().assets.open("read_v1.json").bufferedReader().readText()).getJSONArray("items")
        (0 until a.length()).map { a.getJSONObject(it) }.map { it.getString("lang") to it.getString("text") }
    }
    /** The passage the next recording is checked against (set by [readPractice], used once). */
    var readTarget by mutableStateOf<String?>(null); private set

    /** Shows a passage in the student's language; the next mic recording is checked against it. */
    fun readPractice() {
        val mine = passages.filter { it.first == lang }.ifEmpty { passages }
        val p = mine.map { it.second }.filter { it != readTarget }.random()
        readTarget = p
        val hi = lang == "hi"
        val t = (if (hi) "इसे ज़ोर से पढ़िए (माइक दबाकर):\n\n" else "Read this aloud (tap the mic):\n\n") + p
        messages.add(Msg(nextId++, user = false, text = t, answer = Assistant.Answer(Assistant.Kind.NOTE, lang, t)))
    }

    // ---------------------------------------------------------------- spoken English (बोलकर English)
    private val speakItems: List<SpeakEnglish.Item> by lazy {
        SpeakEnglish.parse(getApplication<Application>().assets.open("speak_en_v1.json").bufferedReader().readText())
    }
    private val speakPrefs get() = getApplication<Application>().getSharedPreferences("speak_en", 0)
    /** The sentence the next recording is checked against (set by [speakPractice]). */
    var speakTarget by mutableStateOf<SpeakEnglish.Item?>(null); private set

    /** "repeat": the English is shown and said, the child says it after; "translate": only the Hindi is shown, the
     *  child says it in English (the English is shown and said after a try). */
    var speakMode by mutableStateOf("repeat"); private set
    /** Sentences said right (80% or more) in this practice, for the English section's header. */
    val speakDone: Int get() = speakPrefs.getInt("done", 0)

    /** Shows the next sentence and, in repeat mode, says the English; then the microphone opens by itself. */
    fun speakPractice(mode: String = speakMode) {
        talk = null; speakMisses = 0
        speakMode = mode
        val items = speakItems
        val i = speakPrefs.getInt("next", 0).mod(items.size)
        val it = items[i]
        speakTarget = it
        speakPrefs.edit().putInt("next", (i + 1) % items.size).apply()
        val head = "🗣️ ${if (mode == "translate") "हिंदी से English" else "सुनो और बोलो"} · ${it.topicHi} (${i + 1}/${items.size})\n\n«${it.hi}»"
        val t = if (mode == "translate") "$head\n\n🎤 इसे English में बोलो।" else "$head\n\nEnglish में: ${it.en[0]}\n\n🔊 सुनो, फिर बोलो।"
        val id = nextId++
        messages.add(Msg(id, user = false, text = t, answer = Assistant.Answer(Assistant.Kind.NOTE, "hi", t)))
        if (mode == "translate") listenSoon() else { speaker.speak(id, it.en[0], "en"); listenAfterSpeech() }
    }

    /** Tries in a row that were not right: after two the microphone waits for a tap (no endless listening). */
    private var speakMisses = 0

    private fun speakResult(item: SpeakEnglish.Item, heardText: String, pron: Pron.Result? = null) {
        if (SpeakEnglish.notEnglish(heardText)) {
            speakMisses++
            val t = "🙂 मुझे हिंदी सुनाई दी: \"${heardText.trim()}\"\nइसे English में बोलो: ${item.en[0]}" +
                if (speakMisses >= 2) "\n🎤 तैयार हो तो माइक दबाओ।" else ""
            val id = nextId++
            messages.add(Msg(id, user = false, text = t, answer = Assistant.Answer(Assistant.Kind.NOTE, "hi", t)))
            speakTarget = item
            if (speakMisses < 2) { speaker.speak(id, item.en[0], "en"); listenAfterSpeech() }
            return
        }
        val r = SpeakEnglish.check(item, heardText)
        val ok = r.percent >= 80
        if (ok) speakPrefs.edit().putInt("done", speakDone + 1).apply()
        val t = SpeakEnglish.report(r, heardText, SpeakEnglish.unclear(r, pron)) + if (ok) "\n\nअगला वाक्य 👇" else "\n\n🔊 सुनो और फिर से बोलो: ${r.target}"
        messages.add(Msg(nextId++, user = true, text = heardText))
        val id = nextId++
        messages.add(Msg(id, user = false, text = t, answer = Assistant.Answer(Assistant.Kind.NOTE, "hi", t)))
        persist()
        if (ok) { speakMisses = 0; speakPractice() }
        else {
            speakTarget = item; speakMisses++
            speaker.speak(id, r.target, "en")
            if (speakMisses < 2) listenAfterSpeech() else voiceNote = "🎤 तैयार हो तो माइक दबाकर बोलो"
        }
    }

    // ---------------------------------------------------------------- बातचीत: voice role-plays
    private val scenes: List<SpeakEnglish.Scene> by lazy {
        SpeakEnglish.parseTalk(getApplication<Application>().assets.open("talk_en_v1.json").bufferedReader().readText())
    }
    val talkScenes: List<SpeakEnglish.Scene> get() = scenes
    /** The role-play going on: scene, turn, tries on this turn and the answers so far; null when none. */
    class Talk(val scene: SpeakEnglish.Scene, val turn: Int, val tries: Int = 0, val said: List<SpeakEnglish.Said> = emptyList())
    /** Best stars of a conversation, 0 before it is finished once. */
    fun talkStars(sceneId: String): Int = speakPrefs.getInt("talk_stars_$sceneId", 0)
    var talk by mutableStateOf<Talk?>(null); private set

    /** Starts a role-play ([sceneId], or the next one not yet done): the app says its first line. */
    fun startTalk(sceneId: String? = null) {
        speakTarget = null
        val sc = scenes.firstOrNull { it.id == sceneId } ?: scenes[speakPrefs.getInt("talk_next", 0).mod(scenes.size)]
        speakPrefs.edit().putInt("talk_next", (scenes.indexOf(sc) + 1) % scenes.size).apply()
        val t = "${sc.emoji} बातचीत: ${sc.titleHi} (${sc.title})\nजवाब English में, अपने शब्दों में बोलो। माइक अपने-आप खुलेगा।"
        messages.add(Msg(nextId++, user = false, text = t, answer = Assistant.Answer(Assistant.Kind.NOTE, "hi", t)))
        talkSay(Talk(sc, 0))
    }

    private fun talkSay(t: Talk) {
        talk = t
        val turn = t.scene.turns[t.turn]
        val text = "🧑‍🏫 ${turn.say}\n(${turn.hi})\n💡 ${turn.hint}"
        val id = nextId++
        messages.add(Msg(id, user = false, text = text, answer = Assistant.Answer(Assistant.Kind.NOTE, "hi", text)))
        speaker.speak(id, turn.say, "en")
        listenAfterSpeech()
    }

    private fun talkResult(heardText: String) {
        val t = talk ?: return
        val turn = t.scene.turns[t.turn]
        messages.add(Msg(nextId++, user = true, text = heardText))
        val ok = !SpeakEnglish.notEnglish(heardText) && SpeakEnglish.answers(turn, heardText)
        val last = t.turn + 1 >= t.scene.turns.size
        val better = if (ok) BetterEnglish.of(heardText) else null
        val said = t.said + SpeakEnglish.Said(heardText, ok && t.tries == 0, better?.text ?: turn.sample.takeIf { !ok })
        val reply = when {
            better != null -> "✅ बढ़िया! समझ में आ गया।\n✨ और अच्छा: ${better.text}" + better.tips.joinToString("") { "\n💡 $it" }
            ok -> "✅ बढ़िया!"
            t.tries == 0 && SpeakEnglish.notEnglish(heardText) -> "🙂 जवाब English में दो, जैसे: ${turn.sample}\n🎤 फिर से बोलो।"
            t.tries == 0 -> "🙂 ऐसे बोलकर देखो: ${turn.sample}\n🎤 फिर से बोलो।"
            else -> "👍 कोई बात नहीं। ऐसे कहते हैं: ${turn.sample}\nआगे चलते हैं।"
        }.trim()
        if (reply.isNotEmpty()) {
            val id = nextId++
            messages.add(Msg(id, user = false, text = reply, answer = Assistant.Answer(Assistant.Kind.NOTE, "hi", reply)))
            (better?.text ?: turn.sample.takeIf { !ok && t.tries == 0 })?.let { speaker.speak(id, it, "en") }
        }
        if (ok) speakPrefs.edit().putInt("done", speakDone + 1).apply()
        persist()
        when {
            !ok && t.tries == 0 -> { talk = Talk(t.scene, t.turn, 1, t.said); listenAfterSpeech() }
            last -> { talk = null; talkEnd(t.scene, said) }
            else -> viewModelScope.launch {
                kotlinx.coroutines.delay(if (ok && better == null) 400 else 2500)
                withTimeoutOrNull(15_000) { while (speaker.speaking != null) kotlinx.coroutines.delay(100) }   // the better sentence is heard to its end
                if (talk === t) talkSay(Talk(t.scene, t.turn + 1, said = said))
            }
        }
    }

    private fun talkEnd(scene: SpeakEnglish.Scene, said: List<SpeakEnglish.Said>) {
        val stars = SpeakEnglish.talkStars(said)
        if (stars > talkStars(scene.id)) speakPrefs.edit().putInt("talk_stars_${scene.id}", stars).apply()
        DayLog(PrefsKeyValue.of(getApplication())).add(DayLog.Kind.TALK, scene.id, scene.titleHi, scene.title, said.count { it.first }, said.size)
        val t = SpeakEnglish.talkEnd(said)
        messages.add(Msg(nextId++, user = false, text = t, answer = Assistant.Answer(Assistant.Kind.NOTE, "hi", t)))
        persist()
    }

    /** Debug (`--es talk "friend|my name Riya|I in class six"`): a conversation with typed answers in place of the ear. */
    fun runTalk(spec: String) = viewModelScope.launch {
        while (load is Load.Loading) kotlinx.coroutines.delay(200)
        val p = spec.split('|'); typedTalk = true; startTalk(p[0])
        for (a in p.drop(1)) {
            kotlinx.coroutines.delay(600)
            withTimeoutOrNull(30_000) { while (speaker.speaking != null) kotlinx.coroutines.delay(100) }
            val before = talk ?: break
            talkResult(a)
            withTimeoutOrNull(30_000) { while (talk === before) kotlinx.coroutines.delay(100) }
        }
        typedTalk = false
        android.util.Log.i("AnuLM", "TALK DONE " + messages.filter { !it.user }.joinToString(" | ") { it.text.replace("\n", " / ") })
    }
    private var typedTalk = false

    /** Opens the microphone once the phone has finished speaking (hands-free practice). */
    private fun listenAfterSpeech() {
        if (typedTalk) return
        viewModelScope.launch {
            kotlinx.coroutines.delay(400)
            val t0 = System.currentTimeMillis()
            while (speaker.speaking != null && System.currentTimeMillis() - t0 < 20_000) kotlinx.coroutines.delay(100)
            kotlinx.coroutines.delay(250)
            if ((speakTarget != null || talk != null) && !listening && !busy) startListening()
        }
    }

    private fun listenSoon() {
        viewModelScope.launch { kotlinx.coroutines.delay(1200); if (speakTarget != null && !listening && !busy) startListening() }
    }

    private fun readResult(passage: String, heardText: String, audio: FloatArray) {
        readTarget = null
        val (pauses, secs) = ReadAloud.pauses(audio)
        val r = ReadAloud.check(passage, heardText, secs, pauses)
        val hi = lang == "hi"
        val t = (if (hi) "पढ़ने की जाँच\n\n" else "Reading check\n\n") + ReadAloud.report(r, hi)
        messages.add(Msg(nextId++, user = true, text = heardText))
        messages.add(Msg(nextId++, user = false, text = t, answer = Assistant.Answer(Assistant.Kind.NOTE, lang, t)))
        persist()
    }

    // ---------------------------------------------------------------- copy check
    /** Our own practice questions (assets/practice_v1.json; edtech/licences.json: anulm_written). */
    class Practice(val id: String, val lang: String, val marks: Int, val question: String, val answers: List<Double>)
    private val practice: List<Practice> by lazy {
        val j = org.json.JSONObject(getApplication<Application>().assets.open("practice_v1.json").bufferedReader().readText())
        val a = j.getJSONArray("items")
        (0 until a.length()).map { a.getJSONObject(it) }.map { o ->
            Practice(o.getString("id"), o.getString("lang"), o.getInt("marks"), o.getString("question"),
                o.getJSONArray("answers").let { x -> (0 until x.length()).map { x.getDouble(it) } })
        }
    }
    /** Meaning search (EmbeddingGemma, 193 MB, optional): "off", "downloading 40%", "on", or an error line. */
    var betterSearch by mutableStateOf("off"); private set

    /** The better-search offer on the chat screen, once अनु is ready (so right after the model download) and the books are in but
     *  the 193 MB meaning search is not: on the PC's 160 questions it found the right page for more questions and showed a wrong
     *  one for fewer (docs/TODO.md). "बाद में" asks again after [UPGRADE_LATER_DAYS] days. Pawan's choice, 26 Dec 2026. */
    var searchOffer by mutableStateOf(false); private set
    private val searchPrefs by lazy { getApplication<Application>().getSharedPreferences("search_offer", android.content.Context.MODE_PRIVATE) }
    private fun offerSearchNow() = !NativeGuard.translated && Embedder.runtimeAvailable() &&
        System.currentTimeMillis() >= searchPrefs.getLong("later_until", 0)

    fun searchLater() {
        searchPrefs.edit().putLong("later_until", System.currentTimeMillis() + UPGRADE_LATER_DAYS * 24 * 3600_000L).apply()
        searchOffer = false
    }

    /** The offer's "ठीक है" once the better search is on. */
    fun searchDone() { searchOffer = false }

    /** अनु's own voice (Kokoro, 148 MB): "" not asked for, "40%" coming in, "on", or "error: ..." in plain words. */
    var voiceDownload by mutableStateOf(""); private set

    /** Downloads अनु's voice (checksummed, resumable); until it is in, the phone's voice reads. */
    fun getVoice() {
        val ukToCome = KokoroFiles.needsUk(KokoroFiles.dir(getApplication()))
        if (voiceDownload.endsWith("%") || (speaker.anuVoiceHere() && !ukToCome)) return
        if (!online()) { voiceDownload = "error: " + downloadProblem(null); return }
        voiceDownload = "0%"
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val ctx = getApplication<android.app.Application>()
                val m = ai.anulm.sdk.ModelManifest.parse(ctx.assets.open("kokoro_manifest.json").bufferedReader().readText())
                var shown = -1L
                ModelStore.downloader().download(m, KokoroFiles.dir(ctx).apply { mkdirs() }, progress = { done, total ->
                    val pct = if (total > 0) done * 100 / total else 0
                    if (pct != shown) { shown = pct; viewModelScope.launch(Dispatchers.Main) { if (voiceDownload.endsWith("%")) voiceDownload = "$pct%" } } })
                set { voiceDownload = "on"; if (ukToCome) speaker.reload() else speaker.voice = speaker.voice }   // loads it if अनु's voice is the chosen one
            } catch (e: Throwable) {
                android.util.Log.w("AnuLM", "voice download failed", e)
                set { voiceDownload = "error: " + downloadProblem(e) }
            }
        }
    }

    /** Downloads the meaning-search model (checksummed, resumable) and turns it on. */
    fun getBetterSearch() {
        if (betterSearch == "on" || betterSearch.startsWith("downloading")) return
        if (NativeGuard.translated) { betterSearch = "error: not on this device (emulator)"; return }
        if (!online()) { betterSearch = "error: " + downloadProblem(null); return }
        betterSearch = "downloading 0%"
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val ctx = getApplication<android.app.Application>()
                val m = ai.anulm.sdk.ModelManifest.parse(ctx.assets.open("embed_manifest.json").bufferedReader().readText())
                val d = File(ctx.getExternalFilesDir(null), Embedder.DIR)
                ModelStore.downloader().download(m, d, progress = { done, total ->
                    val pct = if (total > 0) done * 100 / total else 0
                    viewModelScope.launch(Dispatchers.Main) { betterSearch = "downloading $pct%" } })
                val e = Embedder.open(ctx) ?: error("the model did not open")
                assistant?.embedder = e
                memory.store.embedder = e?.let { GemmaQueryEmbedder(it) }
                set { betterSearch = "on" }
            } catch (e: Throwable) {
                android.util.Log.w("AnuLM", "meaning search download failed", e)
                set { betterSearch = "error: " + downloadProblem(e) }
            }
        }
    }

    /** Practice questions with numeric answers from the study packs (set when the model has loaded). */
    private var packPractice: List<Practice> = emptyList()
    private val allPractice get() = practice + packPractice

    /** The question the next copy photo answers: the last practice question shown, or the text typed. */
    private var copyQuestion: Practice? = null

    /** Shows a practice question in the student's language; the next "check my copy" photo is checked against it. */
    fun practiceQuestion() {
        val mine = allPractice.filter { it.lang == lang }.ifEmpty { allPractice }
        val p = mine.filter { it.id != copyQuestion?.id }.random()
        copyQuestion = p
        val hi = lang == "hi"
        val t = (if (hi) "अभ्यास प्रश्न (${p.marks} अंक):\n" else "Practice question (${p.marks} marks):\n") + p.question +
            (if (hi) "\n\nकॉपी पर हल कीजिए, फिर फ़ोटो मेनू › कॉपी जाँचें।" else "\n\nSolve it in your copy, then photo menu › Check my copy.")
        messages.add(Msg(nextId++, user = false, text = t, answer = Assistant.Answer(Assistant.Kind.NOTE, lang, t)))
    }

    /** A photo of the student's written working for [typed] (or the last practice question): read on the
     *  phone, then each line checked (CopyCheck). The marks are a practice estimate, worked out in code.
     *  With no question, the page says it: an equation at the top is the question, else each sum is checked (CopySums). */
    fun checkCopy(uri: android.net.Uri, typed: String, deleteAfter: Boolean = false) {
        if (busy) return
        val hi = lang == "hi"
        val asked = typed.trim().takeIf { it.isNotEmpty() }?.let { t -> allPractice.firstOrNull { it.question == t }
            ?: Practice("typed", lang, 2, t, CopyCheck.solve(t)) } ?: copyQuestion
        busy = true
        viewModelScope.launch {
            val cr = getApplication<Application>().contentResolver
            val bmp = try { withContext(Dispatchers.IO) { Vision.load(cr, uri, Vision.WRITING) } } catch (e: Throwable) { null }
            val lines = try { bmp?.let { withContext(Dispatchers.IO) { Ocr.lines(it) } } } catch (e: Throwable) { null }
            if (deleteAfter) withContext(Dispatchers.IO) { runCatching { cr.delete(uri, null, null) } }
            if (bmp == null || lines.isNullOrEmpty()) {
                val why = bmp?.let { p -> runCatching { withContext(Dispatchers.Default) { PhotoQuality.advice(PhotoQuality.problem(p), lang) } }.getOrNull() }
                note(why ?: if (hi) "कॉपी का लिखा पढ़ नहीं पाया। कॉपी सीधी रखकर, पास से और रोशनी में फिर से फ़ोटो लो।" else "I could not read the writing. Take the photo straight, close up and in good light, and try again.", "copy")
                speakNote()
                busy = false
                return@launch
            }
            val page = if (asked == null) runCatching { withContext(Dispatchers.IO) { Ocr.sums(bmp) } }.getOrNull() else null
            val q = asked ?: CopySums.equation(page?.first ?: lines)?.let { Practice("photo", lang, 2, it, CopyCheck.solve(it)) }
            val mine = if (hi) "मेरी कॉपी जाँचें" else "Check my copy"
            if (q == null) {
                val sums = page?.let { CopySums.check(it.first, it.second) }.orEmpty()
                android.util.Log.i("AnuLM", "COPY sums=${sums.joinToString { "${it.text} ${it.mark} ${it.slip ?: ""}" }}")
                val t = if (sums.isEmpty()) (if (hi) "इस पन्ने पर मुझे कोई हिसाब नहीं मिला। सवाल नीचे लिखो (जैसे 2x + 3 = 11), फिर \"कॉपी जाँचो\" दबाओ।"
                        else "I found no sums on this page. Type the question below (like 2x + 3 = 11), then press \"Check my copy\".") else CopySums.report(sums, hi)
                val marked = if (sums.isEmpty()) null else runCatching { withContext(Dispatchers.Default) { PhotoMarks.draw(bmp, CopySums.boxes(sums)) } }.getOrNull()
                messages.add(Msg(nextId++, user = true, text = mine, image = small(bmp)))
                messages.add(Msg(nextId++, user = false, text = t, answer = Assistant.Answer(Assistant.Kind.NOTE, lang, t), image = marked?.let(::small)))
                busy = false
                if (readAloud) speaker.speak(GUIDE_SPEECH, if (sums.isEmpty()) t else CopySums.spoken(sums, hi), lang)
                persist()
                return@launch
            }
            val read = if (q.id == "photo") page!!.first else lines   // an equation read from the page: checked as it was read
            val r = CopyCheck.check(read.map { it.text }, q.answers, q.marks, q.question, read.map { it.confidence })
            android.util.Log.i("AnuLM", "COPY confidence " + read.joinToString { "%.2f".format(it.confidence) })
            val head = if (hi) "कॉपी जाँच — ${q.question}\n(फ़ोटो से पढ़ी पंक्तियाँ; कोई शब्द गलत पढ़ा गया हो तो उस पर अंक नहीं कटे)\n\n"
                else "Copy check — ${q.question}\n(lines read from the photo; a misread word costs no marks)\n\n"
            val t = head + CopyCheck.report(r, hi)
            // UI point 30: the marks on the photo itself, next to the lines the child wrote
            val marked = runCatching { withContext(Dispatchers.Default) { PhotoMarks.draw(bmp, PhotoMarks.boxes(read, r.lines.map { it.mark }, r.firstWrong)) } }.getOrNull()
            // a question done right is finished: the next photo is a new page
            if (r.finalOk == true && r.firstWrong == null) copyQuestion = null
            messages.add(Msg(nextId++, user = true, text = mine, image = small(bmp)))
            messages.add(Msg(nextId++, user = false, text = t, answer = Assistant.Answer(Assistant.Kind.NOTE, lang, t), image = marked?.let(::small)))
            busy = false   // only now: the marks are drawn off the main thread first (a second photo waits)
            if (readAloud) speaker.speak(GUIDE_SPEECH, CopyCheck.spoken(r, hi), lang)   // UI point 32
            persist()
        }
    }

    /** Debug only (`--es workphoto <file>`): a page used in place of the camera on "कॉपी में हल करो". */
    var workPhoto by mutableStateOf<java.io.File?>(null)

    /** The notebook page with the sums of [asks] (CopyWork.kt): the lines, or why the photo could not be read. */
    fun checkCopyWork(uri: android.net.Uri, asks: List<String>, deleteAfter: Boolean, done: (List<CopyWork.Line>?, String?) -> Unit) {
        if (busy) return
        val hi = lang == "hi"
        busy = true
        viewModelScope.launch {
            val cr = getApplication<Application>().contentResolver
            val bmp = runCatching { withContext(Dispatchers.IO) { Vision.load(cr, uri, Vision.WRITING) } }.getOrNull()
            val page = bmp?.let { b -> runCatching { withContext(Dispatchers.IO) { Ocr.sums(b) } }.getOrNull() }
            if (deleteAfter) withContext(Dispatchers.IO) { runCatching { cr.delete(uri, null, null) } }
            val why = if (page != null) null else bmp?.let { p -> runCatching { withContext(Dispatchers.Default) { PhotoQuality.advice(PhotoQuality.problem(p), lang) } }.getOrNull() }
                ?: if (hi) "पन्ना पढ़ नहीं पाई। कॉपी सीधी रखकर, पास से और रोशनी में फिर से फ़ोटो लो।" else "I could not read the page. Take the photo straight, close up and in good light."
            val lines = page?.let { CopyWork.match(asks, CopySums.check(it.first, it.second), it.first) }
            android.util.Log.i("AnuLM", "COPYWORK ${lines?.joinToString { "${it.ask}: ${it.mark} ${it.sum?.slip ?: ""}" }}")
            busy = false
            done(lines, why)
        }
    }

    /** A photo read large, for the chat: no more than 800 pixels on its short side. */
    private fun small(b: android.graphics.Bitmap): android.graphics.Bitmap {
        val k = 800f / minOf(b.width, b.height)
        return if (k >= 1) b else android.graphics.Bitmap.createScaledBitmap(b, (b.width * k).toInt(), (b.height * k).toInt(), true)
    }

    /** A photo, with an optional question from the input box: caption or short answer. */
    fun look(bitmap: android.graphics.Bitmap, question: String) {
        val a = assistant ?: return
        if (busy || a.engine?.multimodal != true) return
        val q = question.trim()
        // the photo's question is checked like a typed one (hand-over 2); KidSafety covers the phone numbers and the rest
        if (safetyCard(q, false, bitmap)) return
        KidSafety.check(q, hi = q.any { it in 'ऀ'..'ॿ' } || Roman.isHinglish(q))?.let { stop ->
            messages.add(Msg(nextId++, user = true, text = KidSafety.mask(q), image = bitmap))
            val sl = if (stop.reply.any { it in 'ऀ'..'ॿ' }) "hi" else "en"
            messages.add(Msg(nextId++, user = false, text = stop.reply, answer = Assistant.Answer(Assistant.Kind.NOTE, sl, stop.reply)))
            events.log(EventType.SAFETY, EventKey.WHERE to stop.kind.name.lowercase())
            return
        }
        busy = true
        messages.add(Msg(nextId++, user = true, text = q, image = bitmap))
        val id = nextId++
        messages.add(Msg(id, user = false, text = "", pending = true))
        viewModelScope.launch {
            val t0 = System.currentTimeMillis()
            try {
                val s = withContext(worker) { a.look(bitmap, q) }
                val lang = a.langOf(q.ifEmpty { "x" })
                val ans = Assistant.Answer(Assistant.Kind.LOOK, lang, s.text.ifBlank { "…" })
                update(id) { it.copy(text = ans.text, answer = ans, pending = false, ms = System.currentTimeMillis() - t0) }
                persist()
            } catch (e: Throwable) {
                android.util.Log.e("AnuLM", "look failed", e)
                val t = if (lang == "hi") "माफ़ करना, यह फ़ोटो समझ नहीं पाया। फिर से फ़ोटो लेकर देखो।" else "Sorry, I could not understand that photo. Please try another one."
                update(id) { it.copy(text = t, answer = Assistant.Answer(Assistant.Kind.NOTE, lang, t), pending = false) }
            }
            busy = false
        }
    }

    /** New chat: the open one is already saved; start an empty one. */
    fun clear() { if (!busy) { speaker.stop(); messages.clear(); speakTarget = null; talk = null; chatId = System.currentTimeMillis() } }

    fun runSelfTest() {
        val a = assistant ?: return
        if (busy) return
        busy = true
        selfTest = "Running…"
        viewModelScope.launch {
            val (ok, report) = withContext(worker) { DevTools.selfTest(getApplication(), a) }
            selfTest = (if (ok) "All checks passed\n" else "SOME CHECKS FAILED\n") + report
            busy = false
        }
    }

    /** adb entry points run on the engine thread too. */
    fun runScript(name: String) = viewModelScope.launch {
        while (assistant == null && load is Load.Loading) kotlinx.coroutines.delay(200)
        val a = assistant ?: return@launch
        busy = true
        withContext(worker) { DevTools.runScript(getApplication(), a, name) }
        busy = false
    }

    fun runAsr(name: String) = viewModelScope.launch {
        while (assistant == null && load is Load.Loading) kotlinx.coroutines.delay(200)
        val a = assistant ?: return@launch
        busy = true
        // Rows marked "ear":"hindi" go through the app's Hindi ear (IndicConformer or indic-lekhan), as a Hindi voice turn does.
        prepareHindiEar()
        var waited = 0
        while (hindiEar == null && hindiEarLoading && waited < 120_000) { kotlinx.coroutines.delay(200); waited += 200 }
        val ear: ((FloatArray) -> String?)? = if (hindiEar != null) { audio -> hearHindi(audio) } else null
        val en = withContext(Dispatchers.IO) { englishEar() }
        withContext(worker) { DevTools.runAsr(getApplication(), a, name, ear, en?.let { e -> { audio: FloatArray -> e.hear(audio) } }) }
        busy = false
    }

    fun runAgent() = viewModelScope.launch {
        while (assistant == null && load is Load.Loading) kotlinx.coroutines.delay(200)
        val a = assistant ?: return@launch
        busy = true
        withContext(worker) { DevTools.runAgent(getApplication(), a) }
        busy = false
    }

    fun runLook(name: String) = viewModelScope.launch {
        while (assistant == null && load is Load.Loading) kotlinx.coroutines.delay(200)
        val a = assistant ?: return@launch
        busy = true
        withContext(worker) { DevTools.runLook(getApplication(), a, name) }
        busy = false
    }

    /** Debug: the 2 GB memory check (android/tools/phone_check/mem_check.sh). With the model kept loaded, as a child
     *  would use it: the model's load, one chat answer from the model, one practice quiz on its screen, one page scan
     *  with a question on it. Each step is logged "MEMCHECK <step> START|END …" (tag AnuLMBench) with the app's own
     *  PSS and the phone's free memory, so the script's samples line up with the steps. [open] shows a screen. */
    fun runMemCheck(open: (String) -> Unit) = viewModelScope.launch {
        val am = getApplication<Application>().getSystemService(android.app.ActivityManager::class.java)
        fun mark(step: String, what: String, extra: String = "") {
            val mi = android.app.ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
            android.util.Log.i(DevTools.TAG, ("MEMCHECK $step $what pss_mb=${android.os.Debug.getPss() / 1024} " +
                "avail_mb=${mi.availMem shr 20} low=${mi.lowMemory} $extra").trim())
        }
        val hi = lang == "hi"
        var t = System.currentTimeMillis()
        mark("load", "START")
        while (load is Load.Loading || load is Load.Unpacking) kotlinx.coroutines.delay(200)
        mark("load", "END", "state=${load::class.simpleName} ms=${System.currentTimeMillis() - t}")
        if (assistant == null) { mark("all", "STOP", "reason=no_model"); return@launch }
        // the model's own answer, whatever the child last chose (put back at the end)
        val wasBookOnly = bookOnly
        if (wasBookOnly) pickBookOnly(false)
        kotlinx.coroutines.delay(3000)
        open("chat"); kotlinx.coroutines.delay(1500)
        t = System.currentTimeMillis(); mark("chat", "START")
        ask(if (hi) "इंद्रधनुष में सात रंग क्यों दिखते हैं? अपने शब्दों में समझाओ।" else "Why does a rainbow show seven colours? Explain in your own words.")
        idleWait()
        val last = messages.lastOrNull()?.answer
        mark("chat", "END", "ms=${System.currentTimeMillis() - t} kind=${last?.kind} model=${last?.modelText != null} chars=${last?.text?.length ?: 0} " +
            "text=\"${last?.text?.take(60)?.replace('\n', ' ')}\"")
        kotlinx.coroutines.delay(3000)
        val sci = pack("class6_science")
        if (sci == null) mark("quiz", "SKIP", "reason=no_class6_science_pack")
        else {
            open("practice:class6_science:4"); kotlinx.coroutines.delay(2500)
            t = System.currentTimeMillis(); mark("quiz", "START")
            val s = practiceSet?.takeIf { it.packId == sci.id } ?: startPractice(sci.id, 4, lang)
            s?.qs?.forEach { q -> practiceAnswer(q.no, q.answer) }
            submitPractice(); kotlinx.coroutines.delay(2500)
            mark("quiz", "END", "ms=${System.currentTimeMillis() - t} questions=${s?.qs?.size ?: 0}")
        }
        kotlinx.coroutines.delay(3000)
        val page = sci?.let { demoFile(it, "page_$lang.jpg") }
        if (page == null) mark("scan", "SKIP", "reason=no_page_photo")
        else {
            open("chat"); kotlinx.coroutines.delay(1500)
            t = System.currentTimeMillis(); mark("scan", "START")
            scanPage(android.net.Uri.fromFile(page)); idleWait()
            mark("scan", "READ", "ms=${System.currentTimeMillis() - t} lines=$pageLines")
            if (pageLines > 0) { ask(if (hi) "इस पेज में क्या बताया गया है?" else "What does this page tell us?"); idleWait() }
            mark("scan", "END", "ms=${System.currentTimeMillis() - t}")
        }
        if (wasBookOnly) pickBookOnly(true)
        kotlinx.coroutines.delay(3000)
        mark("all", "DONE")
    }

    // ---------------------------------------------------------------- Class 6 demos
    /** Demo packs (edtech/packs/class6_*): one per subject, each with sample questions and four worked examples. */
    var demos by mutableStateOf<List<StudyPack>>(emptyList()); private set
    private val DEMO_ORDER = listOf("maths", "science", "english", "hindi", "social")
    /** The open demo: its pack is the only one searched while it is open. */
    var demo by mutableStateOf<StudyPack?>(null); private set

    private fun demoPart(p: StudyPack, key: String): org.json.JSONObject? =
        p.demo?.optJSONObject(key)?.let { it.optJSONObject(lang) ?: it.optJSONObject("en") }

    /** Opens a subject's demo in a new chat (study mode); its pack alone answers until [closeDemo]. */
    fun openDemo(id: String) {
        val p = demos.firstOrNull { it.id == id } ?: return
        if (busy) return
        if (live) stopLive()
        clear(); clearPage(); setStudy(true)
        demo = p; setOnly(p); scopePack = null; scopeChapter = null
        val hi = lang == "hi"
        val intro = p.demo?.optJSONObject("intro")?.optString(lang).orEmpty()
        val t = "${p.titleIn(lang)} · ${if (hi) "डेमो" else "demo"}\n\n$intro\n\n" +
            (if (hi) "नीचे से कोई सवाल चुनें, या पेज स्कैन, कॉपी जाँच या आवाज़ वाला उदाहरण आज़माएँ।"
             else "Pick a question below, or try the page scan, copy check or voice example.")
        messages.add(Msg(nextId++, user = false, text = t, answer = Assistant.Answer(Assistant.Kind.NOTE, lang, t)))
    }

    fun closeDemo() { demo = null; setOnly(null); clearPage() }

    /** The open demo's sample questions in the app's language. */
    fun demoQuestions(): List<String> {
        val p = demo ?: return emptyList()
        val a = p.demo?.optJSONObject("samples")?.optJSONArray(lang) ?: return emptyList()
        return (0 until a.length()).mapNotNull { i -> p.questions.firstOrNull { it.id == a.getString(i) }?.question }
    }

    private suspend fun demoFile(p: StudyPack, name: String): File? = withContext(Dispatchers.IO) {
        val b = p.extra(name) ?: return@withContext null
        File(getApplication<Application>().cacheDir, "demo_${p.id}_$name").apply { writeBytes(b) }
    }

    private fun note(t: String) { messages.add(Msg(nextId++, user = false, text = t, answer = Assistant.Answer(Assistant.Kind.NOTE, lang, t))) }

    private suspend fun idleWait(maxMs: Long = 180_000) {
        val t = System.currentTimeMillis(); kotlinx.coroutines.delay(150)
        while (busy && System.currentTimeMillis() - t < maxMs) kotlinx.coroutines.delay(100)
    }

    /** Page-scan example: the demo's printed page is read as a camera photo would be, then its first question asked. */
    fun demoPage(): kotlinx.coroutines.Job? {
        val p = demo ?: return null
        if (busy) return null
        return viewModelScope.launch {
            val f = demoFile(p, "page_$lang.jpg") ?: return@launch
            val bmp = withContext(Dispatchers.IO) { android.graphics.BitmapFactory.decodeFile(f.path) }
            messages.add(Msg(nextId++, user = true, text = if (lang == "hi") "📄 पेज स्कैन (उदाहरण पेज)" else "📄 Page scan (example page)", image = bmp))
            scanPage(android.net.Uri.fromFile(f)); idleWait()
            val ask = demoPart(p, "page_scan")?.optJSONArray("ask") ?: return@launch
            if (pageLines == 0 || ask.length() == 0) return@launch
            ask(ask.getString(0)); idleWait()
            if (ask.length() > 1) note((if (lang == "hi") "यह भी पूछ सकते हैं: " else "You can also ask: ") +
                (1 until ask.length()).joinToString(" · ") { ask.getString(it) })
        }
    }

    /** Copy-check example: a child's answer with one mistake, checked as a photo of the copy is (maths: each line
     *  worked out, CopyCheck; other subjects: the key points, PointCheck). */
    fun demoCopy(): kotlinx.coroutines.Job? {
        val p = demo ?: return null
        if (busy) return null
        val cc = demoPart(p, "copy_check") ?: return null
        val q = p.questions.firstOrNull { it.id == cc.optString("question_id") } ?: return null
        return viewModelScope.launch {
            val f = demoFile(p, "copy_$lang.jpg") ?: return@launch
            val hi = lang == "hi"
            note((if (hi) "प्रश्न (${q.marks} अंक): " else "Question (${q.marks} marks): ") + q.question)
            val bmp = withContext(Dispatchers.IO) { android.graphics.BitmapFactory.decodeFile(f.path) }
            messages.add(Msg(nextId++, user = true, text = if (hi) "📝 बच्चे की कॉपी (उदाहरण)" else "📝 A child's copy (example)", image = bmp))
            if (q.points.isEmpty()) { copyQuestion = Practice(q.id, q.lang, q.marks, q.question, q.answers); checkCopy(android.net.Uri.fromFile(f), "") }
            else checkPoints(android.net.Uri.fromFile(f), q)
            idleWait()
        }
    }

    /** A photo of a written answer checked against the question's key points (PointCheck); a practice estimate. */
    fun checkPoints(uri: android.net.Uri, q: StudyPack.Question) {
        if (busy) return
        val hi = lang == "hi"
        busy = true
        viewModelScope.launch {
            val cr = getApplication<Application>().contentResolver
            val lines = try { withContext(Dispatchers.IO) { Ocr.lines(Vision.load(cr, uri, Vision.WRITING)).map { it.text } } } catch (e: Throwable) { null }
            busy = false
            if (lines.isNullOrEmpty()) {
                voiceNote = if (hi) "कॉपी का लिखा पढ़ नहीं पाया। कॉपी सीधी रखकर, पास से और रोशनी में फिर से फ़ोटो लो।" else "I could not read the writing. Take the photo straight, close up and in good light, and try again."
                return@launch
            }
            note(PointCheck.report(PointCheck.check(lines, q.points), q.question, q.answerText, hi))
            persist()
        }
    }

    /** Voice-tutor example: the phone's own offline voice asks the demo question into a file, as a child would
     *  aloud; the hands-free tutor hears that recording (the Hindi ear for Hindi), answers from the pack and
     *  reads the answer aloud. The real microphone is the voice tutor button. */
    fun demoVoice(): kotlinx.coroutines.Job? {
        val p = demo ?: return null
        if (busy || live) return null
        val q = p.demo?.optJSONObject("voice")?.optString(lang).orEmpty()
        if (q.isEmpty()) return null
        val hi = lang == "hi"
        return viewModelScope.launch {
            note(if (hi) "🎙 आवाज़ वाला उदाहरण: फ़ोन की आवाज़ बच्चे की तरह पूछती है: \"$q\"। ट्यूटर सुनकर किताब से जवाब देगा और पढ़कर सुनाएगा।"
                 else "🎙 Voice example: the phone's voice asks, as a child would: \"$q\". The tutor hears it, answers from the book and reads the answer aloud.")
            if (hi) {
                prepareHindiEar()
                val t0 = System.currentTimeMillis()
                while (hindiEar == null && hindiEarLoading && System.currentTimeMillis() - t0 < 90_000) kotlinx.coroutines.delay(200)
            }
            val f = File(getApplication<Application>().cacheDir, "demo_voice.wav")
            if (!speaker.synthesize(q, lang, f)) {
                voiceNote = if (hi) "इस फ़ोन पर ऑफ़लाइन हिंदी आवाज़ नहीं है: सेटिंग › टेक्स्ट-टू-स्पीच में जोड़ें" else "No offline voice for this language: add one in Settings › Text-to-speech"
                return@launch
            }
            hearAndAnswer(withContext(Dispatchers.IO) { Mel.readWav(f) })
            android.util.Log.i("AnuLM", "DEMO voice ${p.id} $lang $lastLiveTiming")
        }
    }

    /** The hands-free tutor hears [audio] as if from the microphone, answers, and reads the answer aloud; returns
     *  when the voice has finished (at most a minute). */
    private suspend fun hearAndAnswer(audio: FloatArray) {
        live = true; liveState = "listening"
        liveHeard(audio); idleWait()
        kotlinx.coroutines.delay(300)
        val t1 = System.currentTimeMillis()
        while (speaker.speaking != null && System.currentTimeMillis() - t1 < 60_000) kotlinx.coroutines.delay(200)
        live = false; liveState = "listening"
    }

    /** Debug (`--es voiceq q.wav`, a 16 kHz wav in the external files folder): a spoken question through the whole
     *  voice path, ear → अनु → voice, in the chat on screen; logs "VOICEQ" with the timings. */
    fun runVoiceQuestion(name: String, classNo: Int = 6) = viewModelScope.launch {
        // the class's books only, as the kid app searches (KidShell) and the typed script's "study" rows do: all of them let the
        // class 10 pack answer a class 6 question it misheard ("के सभी गुण बताओ" -> probability, 22 Dec). Set as KidShell does,
        // before the model is ready, so the search made in the background is this one.
        for (i in 0 until 100) { if (allPacks.isNotEmpty()) break; kotlinx.coroutines.delay(200) }
        if (onlyWanted == null) setClassPacks(allPacks.map { it.id }.filter { it.startsWith("class${classNo}_") }.toSet())
        while (assistant == null && load is Load.Loading) kotlinx.coroutines.delay(200)
        val a0 = assistant ?: return@launch
        // a child sees the screen for a moment before asking: the answer is timed after the books' search is made, not against it
        for (i in 0 until 100) { if (a0.searchReady) break; kotlinx.coroutines.delay(200) }
        if (lang == "hi") {
            prepareHindiEar()
            val t0 = System.currentTimeMillis()
            while (hindiEar == null && hindiEarLoading && System.currentTimeMillis() - t0 < 90_000) kotlinx.coroutines.delay(200)
        }
        val f = File(getApplication<Application>().getExternalFilesDir(null), name)
        val t0 = System.currentTimeMillis()
        hearAndAnswer(withContext(Dispatchers.IO) { Mel.readWav(f) })
        // a heard sum waits for "यही सवाल है?" (live voice): note what was shown, then say yes as the child would
        val shown = liveSum?.let { HomeVoice.shown(it) }
        liveSum?.let { live = true; liveSumSend(HomeVoice.shown(it)); idleWait(); live = false }
        // the answer's first sound, when it comes later than the answer (अनु's own voice making its first sentence)
        val asked = lastAskAt
        while (asked > 0 && speaker.soundAt < asked && speaker.speaking != null && System.currentTimeMillis() - asked < 60_000) kotlinx.coroutines.delay(50)
        if (asked > 0 && speaker.soundAt >= asked) lastAnswerMs = speaker.soundAt - asked
        val q = messages.lastOrNull { it.user }?.text.orEmpty()
        android.util.Log.i("AnuLM", "VOICEQ $name heard=\"$q\" total_ms=${System.currentTimeMillis() - t0} $lastLiveTiming")
        // the answer, one JSON line, for tools/e2e/voiceq.py to mark as run.py marks a typed one
        // a sum's card, not the doubt flow's "कहाँ अटके?" under it; a spoken sum asked for in writing is its own reply
        val a = messages.lastOrNull { !it.user && (it.choices.isEmpty() || it.choices.any { c -> c.first.startsWith(WRITE) }) }
        android.util.Log.i("AnuLM", "VOICEQ ANSWER " + org.json.JSONObject().put("wav", name).put("heard", q).put("confirm", shown ?: "").put("answer", a?.text.orEmpty()).put("answer_ms", lastAnswerMs)
            .put("total_ms", System.currentTimeMillis() - t0).put("voice", if (speaker.anuVoiceOn) "anu" else "phone").toString())
    }

    /** Debug (`--es copy page.jpg`, a photo in the external files folder): the copy check with no question typed. */
    fun runCopy(name: String) = viewModelScope.launch {
        while (load is Load.Loading) kotlinx.coroutines.delay(200)
        val f = File(getApplication<Application>().getExternalFilesDir(null), name)
        val (lines, words) = withContext(Dispatchers.IO) { Ocr.sums(android.graphics.BitmapFactory.decodeFile(f.path)) }
        for ((k, ls) in listOf("LINE" to lines, "WORD" to words)) for (l in ls) android.util.Log.i("AnuLM", "COPY $k ${l.left},${l.top} ${l.width}x${l.height} %.2f ${l.text}".format(l.confidence))
        checkCopy(android.net.Uri.fromFile(f), ""); idleWait()
        android.util.Log.i("AnuLM", "COPY DONE $name")
    }

    // ---------------------------------------------------------------- subjects and chapters
    /** Every pack on the phone (study packs and the Class 6 demo packs), for Learn, Practice and subject chats. */
    var allPacks by mutableStateOf<List<StudyPack>>(emptyList()); private set
    fun pack(id: String): StudyPack? = allPacks.firstOrNull { it.id == id } ?: otherPacks.firstOrNull { it.id == id }

    /** Packs of another class than the child's, opened by a link or a class change (NeedsPack, a chapter's chat): read
     *  one at a time when asked. */
    var otherPacks by mutableStateOf<List<StudyPack>>(emptyList()); private set
    /** Packs asked for that this phone does not have. */
    var noSuchPacks by mutableStateOf<Set<String>>(emptySet()); private set
    private val askedPacks = HashSet<String>()
    fun needPack(id: String) {
        if (pack(id) != null || !askedPacks.add(id)) return
        viewModelScope.launch(Dispatchers.IO) {
            val p = runCatching { StudyPack.loadOne(getApplication(), id) }.getOrNull()
            set { if (p != null) otherPacks = otherPacks + p else noSuchPacks = noSuchPacks + id }
        }
    }

    /** The language to study [chapterNo] of a pack in (Learn.langFor). */
    fun studyLang(packId: String, chapterNo: Int?): String = pack(packId)?.let { Learn.langFor(it, chapterNo, lang) } ?: lang

    /** The chapters of a pack, with names in English and Hindi and their topics. */
    fun chapters(packId: String): List<ChapterInfo> = pack(packId)?.let { ChapterInfo.of(it) }.orEmpty()

    /** The class-pack chapter an answer was read from, for [NextSteps]: its passage is a chunk of the book, a row of
     *  the pack's answer bank or one of the pack's own questions. The topic is the chunk's, else the chapter topic
     *  the question names. Null for anything else. */
    fun answeredFrom(a: Assistant.Answer, question: String): NextSteps.From? {
        val id = a.source?.id ?: return null
        for (p in allPacks) {
            val chunk = p.chunks.firstOrNull { it.id == id }
            val no = chunk?.chapterNo ?: p.bank.firstOrNull { it.id == id }?.chapterNo
                ?: p.questions.firstOrNull { it.id == id }?.chapter?.toIntOrNull() ?: continue
            val ch = chapters(p.id).firstOrNull { it.no == no } ?: return null
            val topic = chunk?.topic ?: (ch.topicsHi + ch.topics).filter { it.isNotBlank() }.maxByOrNull { if (question.contains(it)) it.length else -1 }
                ?.takeIf { question.contains(it) }.orEmpty()
            return NextSteps.From(p.id, ch, topic)
        }
        return null
    }

    /** A next step offered under an answer (NextSteps): ask it, or open the chapter's quiz or lesson over the chat. */
    fun goNext(g: NextSteps.Go) {
        if (busy) return
        when (g) {
            is NextSteps.Go.Ask -> ask(g.q)
            is NextSteps.Go.Quiz -> startPractice(g.packId, g.no, lang)
            is NextSteps.Go.Learn -> startLearn(g.packId, g.no, lang, resume = true)
        }
    }

    /** The child's progress (stars, streak, chapter progress): on this phone only. */
    val progress = Progress(Progress.prefs(app))

    /** Facts the child asked to keep and the study diary (StudyMemory, ai.anulm.sdk.memory.MemoryStore): this
     *  phone only, in the app's private files. */
    val memory = StudyMemory(ai.anulm.sdk.memory.MemoryStore(File(app.filesDir, "memory.json")))

    /** Past chats become diary lines (search_chats reads them by date and meaning); chats saved before that,
     *  once, at start. */
    init {
        Tools.chatMemory = memory
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { memory.backfillChats(store.list().map { Triple(it.id, it.title, it.updated) }) }
                .onSuccess { if (it > 0) android.util.Log.i("AnuLM", "memory: $it past chats added to the diary") }
        }
    }

    /** Bumped after the memory screen deletes or restores a line, so it reads the list again. */
    var memoryVersion by mutableStateOf(0)
        private set
    /** The lines last deleted on the memory screen (one question's copies together), for "undo" (empty after
     *  undo, or once deleting everything). */
    var memoryUndo by mutableStateOf<List<ai.anulm.sdk.memory.MemoryStore.Item>>(emptyList())
        private set

    /** Disk work off the main thread; then (on the main thread) [after] and a fresh list. */
    private fun <T> memoryWork(work: () -> T, after: (T?) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val r = runCatching(work).getOrNull()
            withContext(Dispatchers.Main) { after(r); memoryVersion++ }
        }
    }
    fun forgetMemory(id: Long) = forgetMemories(listOf(id))
    fun forgetMemories(ids: List<Long>) = memoryWork({ ids.mapNotNull { memory.forget(it) } }) { gone -> if (!gone.isNullOrEmpty()) memoryUndo = gone }
    fun undoForget() { val back = memoryUndo; if (back.isEmpty()) return; memoryUndo = emptyList(); memoryWork({ back.forEach { memory.restore(it) } }) }
    fun forgetAllMemory(everything: Boolean = false) { memoryUndo = emptyList(); memoryWork({ memory.forgetAll(everything) }) }
    fun dropUndo() { memoryUndo = emptyList() }
    /** The parents' section: a grown-up's note added, or a saved line's words changed (same kind and tags; a new id).
     *  Kept with the facts, so the chat's "what do you remember" finds it too. */
    fun saveNote(text: String, replace: Long? = null) = memoryWork({
        val old = replace?.let { id -> memory.store.all().firstOrNull { it.id == id } }
        old?.let { memory.store.forget(it.id) }
        memory.store.add(ai.anulm.sdk.memory.MemoryStore.Kind.FACT, text, old?.tags ?: mapOf("type" to ParentView.PARENT_TAG), embedNow = false)
    })

    /** A Learn step or practice set into the diary; never fails the session. */
    /** Finished work on a chapter, for the grown-ups' daily report (DayReport.kt). */
    private fun dayWork(kind: DayLog.Kind, packId: String, chapterNo: Int?, right: Int, of: Int) {
        val c = chapterNo?.let { n -> chapters(packId).firstOrNull { it.no == n } }
        val p = pack(packId) ?: return
        DayLog(PrefsKeyValue.of(getApplication())).add(kind, "$packId:${chapterNo ?: 0}", c?.title("hi") ?: p.titleIn("hi"), c?.title("en") ?: p.titleIn("en"), right, of)
    }

    private fun diary(packId: String, chapterNo: Int?, write: (String, String, Int, String, String) -> Unit) {
        runCatching {
            val n = chapterNo ?: return
            val p = pack(packId) ?: return
            val c = chapters(packId).firstOrNull { it.no == n }
            write(p.titleIn("en"), p.titleIn("hi"), n, c?.title("en") ?: "chapter $n", c?.title("hi") ?: "अध्याय $n")
        }
    }

    /** The open subject or chapter chat (not a demo): its title, for the screen. */
    val scope: String? get() = scopePack?.let { id -> pack(id)?.let { p ->
        scopeChapter?.let { n -> chapters(id).firstOrNull { it.no == n }?.let { "${p.titleIn(lang)} · ${it.title(lang)}" } } ?: p.titleIn(lang) } }
    /** The pack and chapter of the open subject or chapter chat (the title follows the screen's language; the kid
     *  app's suggested questions come from them). */
    var scopePack by mutableStateOf<String?>(null); private set
    var scopeChapter by mutableStateOf<Int?>(null); private set

    /** A chat answered only from one subject's pack (like a demo, without the demo examples). [intro] adds a
     *  first line saying so (the kid app shows its own empty screen instead). */
    fun openSubjectChat(packId: String, intro: Boolean = true) {
        val p = pack(packId) ?: return
        if (busy) return
        if (live) stopLive()
        clear(); clearPage(); setStudy(true); closeDemo()
        setOnly(p)
        scopePack = p.id; scopeChapter = null
        if (intro) note((if (lang == "hi") "${p.titleIn(lang)}: इस विषय के बारे में कुछ भी पूछो।" else "${p.titleIn(lang)}: ask anything about this subject."))
    }

    /** A chat answered only from one chapter of a pack. */
    fun openChapterChat(packId: String, chapterNo: Int, intro: Boolean = true) {
        val p = pack(packId) ?: return
        if (busy) return
        if (live) stopLive()
        clear(); clearPage(); setStudy(true); closeDemo()
        val ch = chapters(packId).firstOrNull { it.no == chapterNo } ?: return
        setOnly(p.onlyChapter(chapterNo))
        scopePack = p.id; scopeChapter = chapterNo
        if (intro) note(if (lang == "hi") "${ch.title(lang)}: इस अध्याय के बारे में पूछो।" else "${ch.title(lang)}: ask about this chapter.")
    }

    fun closeScope() { scopePack = null; scopeChapter = null; if (demo == null) setOnly(null) }

    // ---------------------------------------------------------------- Learn mode
    /** The Learn session on screen; null when none. */
    var lesson by mutableStateOf<Lesson?>(null); private set
    /** What the ear heard for the last spoken Learn answer (shown under the question). */
    var learnHeard by mutableStateOf<String?>(null); private set
    private var learnVoice = false

    /** The Learn session in progress, kept on the phone after every finished step, so a session cut short (the app
     *  closed, the phone off, Android ending the app) goes on from the next step. */
    private val lessonPrefs = app.getSharedPreferences("lesson", android.content.Context.MODE_PRIVATE)

    private fun keepLesson(l: Lesson?) {
        if (l == null || l.done || l.results.isEmpty()) { lessonPrefs.edit().remove("open").apply(); return }
        lessonPrefs.edit().putString("open", JSONObject().put("pack", l.packId).put("ch", l.chapterNo).put("lang", l.lang)
            .put("n", l.steps.size).put("results", org.json.JSONArray(l.results)).put("at", System.currentTimeMillis()).toString()).apply()
    }

    /** The finished steps of a session of this chapter cut short in the last week, or empty. */
    private fun keptResults(packId: String, chapterNo: Int, lang: String, steps: Int): List<Int> = runCatching {
        val o = JSONObject(lessonPrefs.getString("open", null) ?: return emptyList())
        // the other language's steps are the same steps in the same order (the chapter card counts them as one)
        if (o.getString("pack") != packId || o.getInt("ch") != chapterNo || o.getInt("n") != steps ||
            System.currentTimeMillis() - o.getLong("at") > 7L * 86_400_000) return emptyList()
        val a = o.getJSONArray("results")
        (0 until a.length()).map { a.getInt(it) }.takeIf { it.size < steps }.orEmpty()
    }.getOrDefault(emptyList())

    /** Starts chapter [chapterNo] of [packId] in [lang]: the pack's learn steps, or steps made from its chunks.
     *  [resume]: go on after the steps of a session cut short (the screens do; "again" and the tests start afresh). */
    fun startLearn(packId: String, chapterNo: Int, lang: String = this.lang, resume: Boolean = false): Lesson? {
        BookLesson.bookId(packId)?.let { return startBookLesson(it, chapterNo) }
        val p = pack(packId) ?: return null
        val steps = Learn.steps(p, chapterNo, lang)
        if (steps.isEmpty()) { voiceNote = if (lang == "hi") "इस अध्याय के लिए अभी पाठ नहीं है" else "No lessons for this chapter yet"; return null }
        speaker.stop()
        val ch = chapters(packId).firstOrNull { it.no == chapterNo }
        val kept = if (resume) keptResults(p.id, chapterNo, lang, steps.size) else emptyList()
        if (!resume) keepLesson(null)
        // "guess first" only on a chapter never opened: once it has been studied the child already knows the answer
        val seen = progress.chapter(p.id, chapterNo).stepsDone > 0
        lesson = Lesson(p.id, p.titleIn(lang), lang, chapterNo, ch?.title(lang) ?: steps.first().chapter, steps, i = kept.size, results = kept,
            guess = if (seen) "" else null)
        learnHeard = null
        if (lang == "hi") prepareHindiEar()
        return lesson
    }

    private val books by lazy { BookStore.of(getApplication()) }

    /** अनु teaches part [part] (from 1) of the child's own book [bookId] (BookLesson), in the book's language. */
    private fun startBookLesson(bookId: String, part: Int): Lesson? {
        val b = books.load(bookId) ?: run { voiceNote = if (lang == "hi") "यह किताब अब फ़ोन पर नहीं है" else "This book is no longer on the phone"; return null }
        val steps = BookLesson.steps(b, part - 1)
        if (steps.isEmpty()) { voiceNote = if (lang == "hi") "इस भाग में सवाल बनाने लायक वाक्य नहीं मिले। कोई लंबा भाग चुनो।"
            else "I found no sentences here to make questions from. Try a longer part."; return null }
        speaker.stop()
        lesson = Lesson(BookLesson.packId(b.id), b.title, steps.first().lang, part, steps.first().chapter, steps, guess = "")
        learnHeard = null
        if (steps.first().lang == "hi") prepareHindiEar()
        return lesson
    }

    /** The child's guess before the lesson ("" = skipped); the answer opens at that step and at the end. */
    fun learnGuess(option: String) {
        val l = lesson ?: return
        if (!l.needsGuess) return
        lesson = l.copy(guess = option)
        events.log(EventType.ANSWER_SHOWN, EventKey.SOURCE to if (option.isEmpty()) "GUESS_SKIP" else "GUESS", EventKey.DURATION_MS to 0)
    }

    /** The child's answer to the step on screen (typed, tapped or heard). */
    fun learnAnswer(text: String) {
        val l = lesson ?: return
        if (!l.waiting) return
        // a child's typed or spoken answer is checked too (hand-over 2's request): the card is shown, nothing is graded
        safety(text)?.let { card -> voiceNote = card.title + "\n" + card.text; noteFix = null
            speaker.speak(GUIDE_SPEECH, if (card.lang == "en") card.text else card.textHi, if (card.lang == "en") "en" else "hi"); return }
        val n = l.answer(text)
        lesson = n
        val f = n.feedback ?: return
        // the skill map (Mastery): only the first try at a step counts, right or not
        // the child's own book: only its best stars per part, kept in the book (not the class's progress or plan)
        BookLesson.bookId(l.packId)?.let { id -> if (n.results.size == n.steps.size) books.stars(id, n.chapterNo, n.stars); return }
        val s = l.step
        if (s != null && l.tries == 0 && f.kind != Lesson.Kind.PICK) {
            val id = Mastery.ofStep(l.packId, s.chunk, s.chapterNo)
            skills.answered(id, f.kind == Lesson.Kind.RIGHT)
            reviews.answered(id, Review.grade(f.kind == Lesson.Kind.RIGHT), java.time.LocalDate.now().toEpochDay(), s.chapterNo)
        }
        if (n.step != null && (f.kind == Lesson.Kind.RIGHT || f.kind == Lesson.Kind.REVEAL)) {
            // every finished step is saved at once (best kept), not only when the session ends
            val finished = n.results.size
            progress.learned(n.packId, n.chapterNo, finished, n.steps.size, n.stars, n.revisit.map { it.q })
            diary(n.packId, n.chapterNo) { pe, ph, c, ce, chh -> memory.learned(pe, ph, c, ce, chh, finished, n.steps.size, n.stars) }
            if (finished > 0) dayWork(DayLog.Kind.LESSON, n.packId, n.chapterNo, 0, 0)
            keepLesson(if (finished == n.steps.size) null else n)
            if (finished == n.steps.size) TodayPlan.finished(PrefsKeyValue.of(getApplication()), n.packId, n.chapterNo, setOf(TodayPlan.Kind.LEARN))
        }
    }

    /** Child-safety rules from the SDK (hand-over 2): self-harm, abuse, violence, bullying, weapons, sexual content.
     *  Needs no model. Null only if the asset cannot be read, which a unit test guards against. */
    private val childSafety: ChildSafety? by lazy {
        runCatching { ChildSafety(getApplication<Application>().assets.open(ChildSafety.ASSET).bufferedReader().use { it.readText() }) }.getOrNull()
    }

    /** The card for [text], or null. Logged on device only (the card's id, never the text). */
    fun safety(text: String): ChildSafety.Card? =
        childSafety?.check(text)?.also { events.log(EventType.SAFETY, EventKey.WHERE to it.id) }

    /** Shows the fixed card for an unsafe message in the chat and returns true; the message never reaches the planner,
     *  the packs or the model. Shown as written; read aloud in Devanagari when the card is Hindi or Hinglish. */
    private fun safetyCard(q: String, byVoice: Boolean, image: android.graphics.Bitmap? = null): Boolean {
        val card = safety(q) ?: return false
        speakTarget = null; talk = null; speaker.stop()
        messages.add(Msg(nextId++, user = true, text = KidSafety.mask(q), image = image))
        val sid = nextId++
        val shown = card.title + "\n\n" + card.text
        val sl = if (card.lang == "en") "en" else "hi"
        messages.add(Msg(sid, user = false, text = shown, answer = Assistant.Answer(Assistant.Kind.NOTE, sl, shown)))
        if (byVoice || readAloud) speaker.speak(sid, if (card.lang == "en") card.text else card.textHi, sl)
        persist()
        return true
    }

    fun learnNext() {
        val l = lesson ?: return
        speaker.stop(); learnHeard = null
        lesson = l.next()
    }

    fun closeLearn() {
        val l = lesson
        if (l != null && BookLesson.bookId(l.packId) == null && l.results.isNotEmpty() && l.results.size < l.steps.size) {
            progress.learned(l.packId, l.chapterNo, l.results.size, l.steps.size, l.stars, l.revisit.map { it.q })
            diary(l.packId, l.chapterNo) { pe, ph, c, ce, chh -> memory.learned(pe, ph, c, ce, chh, l.results.size, l.steps.size, l.stars) }
            if (l.results.isNotEmpty()) dayWork(DayLog.Kind.LESSON, l.packId, l.chapterNo, 0, 0)
        }
        speaker.stop(); lesson = null; learnHeard = null
        if (listening) { listening = false; level = 0f; runCatching { recorder.stop() } }
    }

    /** Reads the step's bit and question aloud (the phone's offline voice). */
    fun speakStep() {
        val l = lesson ?: return
        val s = l.step ?: return
        if (speaker.speaking == LEARN_SPEECH) { speaker.stop(); return }
        if (!speaker.speak(LEARN_SPEECH, s.bit + " " + s.q.replace("____", if (l.lang == "hi") "खाली जगह" else "blank"), l.lang)) voiceNote = noVoice(l.lang)
    }

    /** Speaks the answer: the microphone until a pause, then the ear's words are the answer. */
    fun learnListen() {
        if (lesson?.waiting != true) return
        learnVoice = true
        startListening()
        if (!listening) learnVoice = false
    }

    private fun learnHeardText(text: String) {
        learnVoice = false
        learnHeard = text
        learnAnswer(text)
    }

    /** The send button: a Learn answer while a lesson waits for one, else a question. */
    fun send(text: String) { if (lesson?.waiting == true) learnAnswer(text) else ask(text) }

    // ---------------------------------------------------------------- Practice mode and the answer sheet
    /** A practice set on screen: its questions, the child's answers, and once submitted the marks; [sheet] is the
     *  check of a photographed answer sheet. */
    data class PracticeState(val packId: String, val lang: String, val chapterNo: Int?, val title: String, val qs: List<ai.anulm.mobile.Practice.Q>,
                             val answers: Map<Int, String> = emptyMap(), val marked: List<ai.anulm.mobile.Practice.Marked>? = null,
                             val sheet: List<ai.anulm.mobile.Practice.Marked>? = null, val sheetLines: List<String> = emptyList(),
                             val sheetImage: android.graphics.Bitmap? = null, val sheetExample: Boolean = false, val ms: Long = 0,
                             /** Showing the answer-sheet check (write on paper, photo, marks) rather than the in-app answers. */
                             val sheetMode: Boolean = false,
                             /** Where each question is from, when the set is the questions missed before (MissedQuestions.kt). */
                             val missed: Map<Int, MissedQuestions.Ref> = emptyMap(),
                             /** The same set again, its right answers just seen. */
                             val retry: Boolean = false) {
        /** Enough was answered to count as today's practice. */
        val enough: Boolean get() = ai.anulm.mobile.Practice.enough(answers.count { it.value.isNotBlank() }, qs.size)
    }
    var practiceSet by mutableStateOf<PracticeState?>(null); private set
    /** The OCR lines of the last scanned page (for a practice set from it). */
    var pageRaw: List<String> = emptyList(); private set

    fun startPractice(packId: String, chapterNo: Int, lang: String = this.lang): PracticeState? {
        val p = pack(packId) ?: return null
        val t0 = System.currentTimeMillis()
        val qs = ai.anulm.mobile.Practice.fromChapter(p, chapterNo, lang)
        if (qs.isEmpty()) { voiceNote = if (lang == "hi") "इस अध्याय से सवाल नहीं बन सके" else "Could not make questions for this chapter"; return null }
        val ch = chapters(packId).firstOrNull { it.no == chapterNo }
        practiceSet = PracticeState(p.id, lang, chapterNo, "${p.titleIn(lang)} · ${ch?.title(lang) ?: ""}", qs, ms = System.currentTimeMillis() - t0)
        return practiceSet
    }

    /** A set of the questions missed before ([refs]). */
    fun startMissed(refs: List<MissedQuestions.Ref>, lang: String) {
        val r = MissedQuestions.round(refs, ::pack)
        if (r.gone.isNotEmpty()) missed.forget(r.gone)
        practiceSet = if (r.qs.isEmpty()) null else PracticeState("", lang, null, if (lang == "hi") "छूटे हुए सवाल" else "Questions I missed", r.qs, missed = r.from)
        if (r.qs.isEmpty()) voiceNote = if (lang == "hi") "अभी कोई छूटा हुआ सवाल नहीं है। शाबाश!" else "No missed questions right now. Well done!"
    }
    private val missed get() = MissedQuestions.Store(PrefsKeyValue.of(getApplication()))

    /** A practice set from page lines (a scanned page's, else [lines]); [packId] gives the subject's key words. */
    fun startPracticeFromPage(packId: String?, lang: String = this.lang, lines: List<String> = pageRaw): PracticeState? {
        val p = packId?.let { pack(it) }
        if (lines.isEmpty()) { voiceNote = if (lang == "hi") "पहले किताब का पेज स्कैन करो" else "Scan a book page first"; return null }
        val t0 = System.currentTimeMillis()
        val qs = ai.anulm.mobile.Practice.fromPage(lines, lang, p)
        if (qs.isEmpty()) { voiceNote = if (lang == "hi") "इस पेज से सवाल नहीं बन सके" else "Could not make questions from this page"; return null }
        practiceSet = PracticeState(p?.id ?: "", lang, null, if (lang == "hi") "आपके पेज से अभ्यास" else "Practice from your page", qs,
            ms = System.currentTimeMillis() - t0)
        return practiceSet
    }

    /** The demo's example page, read by the phone's OCR as a camera photo would be, then a practice set from it. */
    fun practiceDemoPage(packId: String, lang: String = this.lang): kotlinx.coroutines.Job? {
        val p = pack(packId) ?: return null
        if (busy) return null
        busy = true
        return viewModelScope.launch {
            val f = demoFile(p, "page_$lang.jpg")
            val lines = f?.let { runCatching { withContext(Dispatchers.IO) { Ocr.lines(android.graphics.BitmapFactory.decodeFile(it.path)).map { l -> l.text } } }.getOrNull() }
            busy = false
            if (lines.isNullOrEmpty()) { voiceNote = if (lang == "hi") "पेज पढ़ नहीं पाया। फिर से कोशिश करो।" else "I could not read the page. Please try again."; return@launch }
            pageRaw = lines
            startPracticeFromPage(p.id, lang, lines)
        }
    }

    fun practiceAnswer(no: Int, text: String) {
        val s = practiceSet ?: return
        if (s.marked != null) return
        practiceSet = s.copy(answers = s.answers + (no to text))
    }

    /** Marks every answer; the best score is kept for the chapter. */
    fun submitPractice() {
        val s = practiceSet ?: return
        val m = s.qs.map { q -> ai.anulm.mobile.Practice.mark(q, s.answers[q.no].orEmpty(), s.lang) }
        practiceSet = s.copy(marked = m)
        val (sc, of) = ai.anulm.mobile.Practice.total(m)
        missed.mark(m.filter { it.given.isNotBlank() && !it.unclear }.mapNotNull { a ->
            (s.missed[a.q.no] ?: s.chapterNo?.let { MissedQuestions.ref(s.packId, it, s.lang, a.q) })?.let { it to a.ok } }.toMap(), s.retry)
        if (s.missed.isNotEmpty()) { DayLog(PrefsKeyValue.of(getApplication())).add(DayLog.Kind.PRACTICE, "missed", "छूटे हुए सवाल", "questions missed before", sc, of); return }
        progress.practised(s.packId, s.chapterNo, sc, of, m.filter { !it.ok }.map { it.q.topic.ifEmpty { it.q.q } }.distinct())
        if (s.enough) s.chapterNo?.let { TodayPlan.finished(PrefsKeyValue.of(getApplication()), s.packId, it, setOf(TodayPlan.Kind.QUIZ, TodayPlan.Kind.REVIEW)) }
        diary(s.packId, s.chapterNo) { pe, ph, c, ce, chh -> memory.practised(pe, ph, c, ce, chh, sc, of) }
        dayWork(DayLog.Kind.PRACTICE, s.packId, s.chapterNo, sc, of)
    }

    fun closePractice() { practiceSet = null }

    /** After the marks: the blank questions open again, the given answers kept (UI C4). */
    fun practiceContinue() { practiceSet = practiceSet?.copy(marked = null) }

    /** After the marks: the same set from the start (UI C4). */
    fun practiceRetry() { practiceSet = practiceSet?.copy(marked = null, answers = emptyMap(), retry = true) }

    /** The answer-sheet check for the set on screen, or for the demo sheet's set of [packId] when none is open. */
    fun openSheet(packId: String, lang: String = this.lang) {
        val s = practiceSet
        practiceSet = if (s != null && s.packId == packId) s.copy(sheetMode = true) else sheetSet(packId, lang)?.copy(sheetMode = true) ?: return
    }

    fun closeSheet() { practiceSet = practiceSet?.copy(sheetMode = false) }

    /** The demo answer sheet's question set (demo.json answer_sheet.<lang>.questions), or one made from the pack's questions. */
    fun sheetSet(packId: String, lang: String = this.lang): PracticeState? {
        val p = pack(packId) ?: return null
        val ids = p.demo?.optJSONObject("answer_sheet")?.optJSONObject(lang)?.optJSONArray("questions")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
        val qs = ai.anulm.mobile.Practice.fromIds(p, ids).ifEmpty { ai.anulm.mobile.Practice.paper(p, lang) }
        if (qs.isEmpty()) { voiceNote = if (lang == "hi") "इस किताब का टेस्ट पेपर अभी नहीं है" else "No test paper for this book yet"; return null }
        return PracticeState(p.id, lang, null, (if (lang == "hi") "टेस्ट पेपर · " else "Test paper · ") + p.titleIn(lang), qs)
    }

    /** Checks a photographed answer sheet against the practice set on screen (or the demo sheet's set). */
    fun checkSheet(uri: android.net.Uri, deleteAfter: Boolean = false, example: Boolean = false): kotlinx.coroutines.Job? {
        val s = practiceSet ?: return null
        if (busy) return null
        busy = true
        val hi = s.lang == "hi"
        return viewModelScope.launch {
            val t0 = System.currentTimeMillis()
            val cr = getApplication<Application>().contentResolver
            val bmp = try { withContext(Dispatchers.IO) { Vision.load(cr, uri, Vision.WRITING) } } catch (e: Throwable) { null }
            val lines = try { bmp?.let { withContext(Dispatchers.IO) { Ocr.lines(it).map { l -> l.text } } } } catch (e: Throwable) { null }
            if (deleteAfter) withContext(Dispatchers.IO) { runCatching { cr.delete(uri, null, null) } }
            busy = false
            if (bmp == null || lines.isNullOrEmpty()) {
                voiceNote = if (hi) "उत्तर-पत्र पढ़ नहीं पाया। पेज सीधा रखकर, पास से और रोशनी में फिर से फ़ोटो लो।" else "I could not read the sheet. Take the photo straight, close up and in good light, and try again."
                return@launch
            }
            val m = Paper.check(s.qs, lines, s.lang)
            practiceSet = practiceSet?.copy(sheet = m, sheetLines = lines, sheetImage = bmp, sheetExample = example, ms = System.currentTimeMillis() - t0)
            val (sc, of) = ai.anulm.mobile.Practice.total(m)
            if (!example) {
                progress.practised(s.packId, s.chapterNo, sc, of)
                diary(s.packId, s.chapterNo) { pe, ph, c, ce, chh -> memory.practised(pe, ph, c, ce, chh, sc, of) }
                dayWork(DayLog.Kind.PRACTICE, s.packId, s.chapterNo, sc, of)
            }
            android.util.Log.i("AnuLM", "SHEET lines=${lines.size} score=$sc/$of")
        }
    }

    /** The demo's bundled answer sheet (sheet_<lang>.jpg) checked against its question set. */
    fun demoSheet(packId: String, lang: String = this.lang): kotlinx.coroutines.Job? {
        val p = pack(packId) ?: return null
        val set = sheetSet(packId, lang) ?: return null
        if (busy) return null
        practiceSet = set.copy(sheetMode = true)
        return viewModelScope.launch {
            val f = demoFile(p, "sheet_$lang.jpg") ?: run { voiceNote = "no example sheet"; return@launch }
            checkSheet(android.net.Uri.fromFile(f), example = true)?.join()
        }
    }

    /** Debug builds only (adb `--es study <files>`): every study feature through the same functions the
     *  buttons call, with test files from the external files folder in place of the camera and the mic:
     *  study_page.jpg (page scan, then a question on it), study_copy_ok.jpg / study_copy_bad.jpg (copy
     *  check of practice question p02), study_read.wav (read-aloud check of passage r05), study_live*.wav
     *  (hands-free turns: heard, answered, read aloud) and an animation question. One "STUDY" log line
     *  per step; files/study.out.txt gets the same lines. Only the microphone and camera are left out.
     *  [what] is a comma list: "all" the steps above; "model" first downloads the Offline-mode model
     *  (model_manifest.json) into private storage as the button does, and checks it; "search" downloads
     *  the meaning-search model as the "Better book search" row does, then asks reworded questions. */
    fun runStudy(what: String = "all") = viewModelScope.launch {
        val flags = what.split(',').map { it.trim() }.toSet()
        while (assistant == null && load is Load.Loading) kotlinx.coroutines.delay(200)
        val a = assistant ?: return@launch
        val app = getApplication<Application>()
        val dir = app.getExternalFilesDir(null)!!
        val out = File(dir, "study.out.txt").apply { writeText("") }
        fun log(s: String) { android.util.Log.i("AnuLM", "STUDY $s"); out.appendText(s + "\n") }
        suspend fun idle() { kotlinx.coroutines.delay(100); while (busy) kotlinx.coroutines.delay(100) }
        fun last() = messages.lastOrNull()?.let { (if (it.user) "U: " else "A: ") + it.text.replace("\n", " | ").take(600) }
        fun uri(n: String) = File(dir, n).takeIf { it.exists() }?.let { android.net.Uri.fromFile(it) }
        log("START model=${load} demos=${demos.size} flags=$flags abi=${android.os.Build.SUPPORTED_ABIS.joinToString()} translated=${NativeGuard.translated}")
        // 0a. Offline mode: the model download (same downloader, manifest and folder as the button), checked
        if ("model" in flags) {
            val m = ModelStore.manifest(app); val d = ModelStore.downloadDir(app)
            val t0 = System.currentTimeMillis(); var lastPct = -1L
            val r = runCatching { withContext(Dispatchers.IO) {
                ModelStore.downloader().download(m, d, progress = { done, total ->
                    val pct = if (total > 0) done * 100 / total else 0
                    if (pct / 10 != lastPct / 10) { lastPct = pct; android.util.Log.i("AnuLM", "STUDY DL_MODEL $pct%") } })
                ModelStore.downloader().ready(m, d) } }
            val ms = System.currentTimeMillis() - t0
            log("DL_MODEL ok=${r.getOrNull()} error=${r.exceptionOrNull()?.message} ms=$ms MB=${m.totalBytes / 1_000_000} " +
                "MBps=${if (ms > 0) "%.1f".format(m.totalBytes / 1e3 / ms) else "-"} files=${d.listFiles()?.joinToString { "${it.name}:${it.length()}" }}")
        }
        // 0c. Class 6 demos: each subject in English and Hindi: sample questions, page scan, copy check, voice
        if ("demo" in flags) {
            val before = lang
            fun lastAns() = messages.lastOrNull()?.let { m -> "kind=${m.answer?.kind} grounded=${m.answer?.grounded} title=${m.answer?.source?.title} text=${m.text.replace("\n", " | ").take(220)} model=${m.answer?.modelText?.replace("\n", " | ")?.take(120)} src=${m.answer?.source?.text?.take(140)}" }
            for (p in demos) for (l in listOf("en", "hi")) {
                lang = l; openDemo(p.id)
                for (q in demoQuestions().take(3)) { ask(q); idle(); log("DEMO ${p.id} $l Q q=$q ${lastAns()}") }
                // the kid chat's own suggestions for a chapter, and questions the phone cannot know (AnswerBank, LiveGuard)
                val ch = p.chunks.firstOrNull { it.lang == l }?.chapter.orEmpty()
                val extra = if (l == "hi") listOf("$ch का एक उदाहरण दो", "$ch आसान शब्दों में समझाओ", "आज क्रिकेट मैच कौन जीता?")
                    else listOf("Give me an example from $ch", "Explain $ch in simple words", "Who won the cricket match today?")
                for (q in extra) { ask(q); idle(); log("DEMO ${p.id} $l X q=$q ${lastAns()}") }
                demoPage()?.join(); idle()
                val pa = messages.lastOrNull { it.answer?.kind == Assistant.Kind.READ || it.answer?.kind == Assistant.Kind.FREE }
                log("DEMO ${p.id} $l PAGE lines=$pageLines note=$voiceNote kind=${pa?.answer?.kind} title=${pa?.answer?.source?.title} text=${pa?.text?.replace("\n", " | ")?.take(160)} src=${pa?.answer?.source?.text?.replace("\n", " | ")?.take(200)}")
                voiceNote = null
                demoCopy()?.join(); idle()
                log("DEMO ${p.id} $l COPY note=$voiceNote ${messages.lastOrNull()?.text?.replace("\n", " | ")?.take(600)}")
                voiceNote = null
                demoVoice()?.join(); idle()
                log("DEMO ${p.id} $l VOICE note=$voiceNote $lastLiveTiming ${lastAns()}")
                voiceNote = null
                closeDemo()
            }
            lang = before
            if (flags == setOf("demo")) { log("DONE"); return@launch }
        }
        // 0d. Word problems with calculator steps (Assistant.reason, CalcSteps.copyFinal): written here, not
        //     taken from any eval set. Logs the answer shown and the model's raw text.
        if ("words" in flags) {
            val before = lang
            val qs = mapOf(
                "en" to listOf("Asha has 450 rupees. She spends 120 on a bag and 75 on a book. How many rupees are left?",
                    "There are 14 boxes with 25 pencils in each. How many pencils are there in all?",
                    "Today is Thursday. What day will it be after 9 days?",
                    "Mohan is taller than Gita. Gita is taller than Sunil. Who is the tallest?"),
                "hi" to listOf("सीमा के पास 600 रुपये हैं। उसने 150 रुपये की चप्पल और 80 रुपये की किताब ली। कितने रुपये बचे?",
                    "एक कक्षा में 6 कतारें हैं और हर कतार में 8 बच्चे हैं। कुल कितने बच्चे हैं?",
                    "आज मंगलवार है। 10 दिन बाद कौन सा दिन होगा?",
                    "रीना, मीना से छोटी है। मीना, टीना से छोटी है। सबसे छोटी कौन है?"))
            for ((l, list) in qs) { lang = l
                for (q in list) { ask(q); idle()
                    val m = messages.lastOrNull()
                    log("WORDS $l q=$q kind=${m?.answer?.kind} text=${m?.text?.replace("\n", " | ")?.take(200)} raw=${m?.answer?.modelText?.take(160)}") } }
            lang = before
            if (flags == setOf("words")) { log("DONE"); return@launch }
        }
        // 0e. Hands-free: too little speech is asked again (HeardCheck), in each language. Short clips are
        //     spoken by the phone's own voice, plus silence and room noise if pushed; each goes through the
        //     live ear exactly as a microphone utterance would.
        if ("heard" in flags) {
            val before = lang
            for (l in listOf("hi", "en")) {
                lang = l
                if (l == "hi") { prepareHindiEar(); val t0 = System.currentTimeMillis()
                    while (hindiEar == null && hindiEarLoading && System.currentTimeMillis() - t0 < 90_000) kotlinx.coroutines.delay(200) }
                val said = if (l == "hi") listOf("यह", "हम्म", "चुंबक क्या होता है?") else listOf("um", "this", "What is a magnet?")
                val clips = said.map { s -> s to File(app.cacheDir, "heard_${l}_${said.indexOf(s)}.wav").takeIf { speaker.synthesize(s, l, it) } } +
                    listOf("silence-3s.wav", "noise-3s.wav").map { it to File(dir, it).takeIf { f -> f.exists() } }
                live = true; liveState = "listening"
                for ((name, f) in clips) {
                    if (f == null) { log("HEARD $l \"$name\" skipped (no clip)"); continue }
                    val n0 = messages.size; voiceNote = null
                    liveHeard(withContext(Dispatchers.IO) { Mel.readWav(f) }); idle()
                    kotlinx.coroutines.delay(300)
                    log("HEARD $l said=\"$name\" note=${voiceNote} new_msgs=${messages.size - n0} state=$liveState " +
                        "timing=$lastLiveTiming ${if (messages.size > n0) last() else ""}")
                    while (speaker.speaking != null) kotlinx.coroutines.delay(200)
                }
                stopLive()
            }
            lang = before
            if (flags == setOf("heard")) { log("DONE"); return@launch }
        }
        // 0f. Past chats as diary lines: two typed chats, then "what did I ask today / about X" in each language
        //     (the agent's search_chats tool reads StudyMemory). The test chats are deleted again at the end.
        if ("chats" in flags) {
            val before = lang
            val made = ArrayList<Long>()
            suspend fun chat(q: String): String? { clear(); made += chatId; ask(q); idle(); kotlinx.coroutines.delay(500); return last() }
            for ((l, qs) in listOf("en" to listOf("What is a magnet?", "Why do plants need sunlight?", "what did I ask today?",
                                                  "did we talk about magnets before?", "did we talk about volcanoes before?"),
                                   "hi" to listOf("मैंने आज क्या पूछा?", "पिछली बातचीत में पौधों के बारे में क्या पूछा था?"))) {
                lang = l
                for (q in qs) log("CHATS $l Q=$q ${chat(q)}")
            }
            log("CHATS diary=${memory.store.all(ai.anulm.sdk.memory.MemoryStore.Kind.EPISODE).count { it.tags["type"] == "chat" }} lines")
            clear(); for (id in made) deleteChat(id)
            kotlinx.coroutines.delay(500)
            log("CHATS after delete: ${memory.store.all(ai.anulm.sdk.memory.MemoryStore.Kind.EPISODE).count { it.tags["chat"]?.toLongOrNull() in made }} test lines left")
            lang = before
            if (flags == setOf("chats")) { log("DONE"); return@launch }
        }
        // 0d. Learn, Practice and the answer sheet, per Class 6 pack and language; "show_*" leaves one screen open
        if ("learn" in flags || flags.any { it.startsWith("show_") }) {
            learnTest(flags) { log(it) }
            if (flags.none { it == "all" || it == "search" || it == "model" }) { log("DONE"); return@launch }
        }
        // 0b. Meaning search: the "Better book search" download, then the model opened and handed to the assistant
        if ("search" in flags || "all" in flags) {
            val t0 = System.currentTimeMillis()
            getBetterSearch()
            var shown = ""
            while (betterSearch.startsWith("downloading")) { if (betterSearch != shown) { shown = betterSearch; android.util.Log.i("AnuLM", "STUDY SEARCH $shown") }; kotlinx.coroutines.delay(500) }
            log("SEARCH state=$betterSearch embedder=${a.embedder != null} ms=${System.currentTimeMillis() - t0}")
        }
        // 1. page scan, then a question answered from the page
        uri("study_page.jpg")?.let { u ->
            voiceNote = null; scanPage(u); idle()
            log("PAGE lines=$pageLines note=$voiceNote ${last()} | ${a.page?.joinToString(" / ")}")
            ask("ओम का नियम क्या है?"); idle(); log("PAGE_Q ${last()} src=${messages.last().answer?.source?.text}")
            ask("If V = 12 volt and R = 4 ohm, what is the current?"); idle(); log("PAGE_Q2 ${last()} src=${messages.last().answer?.source?.text}")
            ask("विद्युत धारा को किसमें मापा जाता है?"); idle(); log("PAGE_Q3 ${last()} src=${messages.last().answer?.source?.text}")
            clearPage()
        } ?: log("PAGE skipped: no study_page.jpg")
        // 2. copy check against practice question p02 (typed, as a student would)
        val p02 = practice.firstOrNull { it.id == "p02" }
        for (n in listOf("study_copy_ok.jpg", "study_copy_bad.jpg")) {
            val u = uri(n) ?: run { log("COPY skipped: no $n"); null } ?: continue
            voiceNote = null; checkCopy(u, p02?.question ?: "Solve: 5x + 4 = 2x + 19"); idle()
            log("COPY $n note=$voiceNote ${last()}")
        }
        practiceQuestion(); log("PRACTICE ${last()}")
        // 3. read aloud: the passage is shown, the recording checked against it
        File(dir, "study_read.wav").takeIf { it.exists() }?.let { f ->
            val target = passages.firstOrNull { it.second.startsWith("A triangle") }?.second ?: passages.first().second
            readTarget = target
            val audio = Mel.readWav(f)
            val h = withContext(worker) { a.hear(audio) }
            log("READ heard=${h.text}")
            readResult(target, h.text, audio); log("READ ${last()}")
        } ?: log("READ skipped: no study_read.wav")
        // 4. hands-free: each clip as one utterance from the voice loop (heard, asked, read aloud)
        live = true; liveState = "listening"
        for (n in listOf("study_live.wav", "study_live2.wav", "study_live3.wav")) {
            val f = File(dir, n).takeIf { it.exists() } ?: continue
            liveHeard(Mel.readWav(f)); idle()
            kotlinx.coroutines.delay(300)
            log("LIVE $n $lastLiveTiming state=$liveState speaking=${speaker.speaking != null} tts=${speaker.available} ${last()}")
            speaker.stop()
        }
        stopLive()
        // 4b. Hindi hands-free through the Hindi ear (downloaded on first use)
        val hiClips = listOf("study_live_hi1.wav", "study_live_hi2.wav").map { File(dir, it) }.filter { it.exists() }
        if (hiClips.isNotEmpty()) {
            val before = lang; lang = "hi"
            val t0 = System.currentTimeMillis()
            prepareHindiEar()
            while (hindiEar == null && hindiEarLoading) kotlinx.coroutines.delay(200)
            log("HINDI_EAR ready=${hindiEar != null} prepare_ms=${System.currentTimeMillis() - t0}")
            live = true; liveState = "listening"
            for (f in hiClips) {
                liveHeard(Mel.readWav(f)); idle()
                kotlinx.coroutines.delay(300)
                log("LIVE_HI ${f.name} $lastLiveTiming ${last()}")
                speaker.stop()
            }
            stopLive(); lang = before
        }
        // 5. questions the study pack should answer (our own Class 10 maths pack), and one it should not
        log("PACKS ${packInfo.joinToString { "${it.first}: ${it.second.size} chapters" }}")
        for (q in listOf("द्विघात समीकरण के मूल कैसे निकालते हैं?", "समांतर श्रेढ़ी का n वाँ पद कैसे निकालें?",
                         "बेलन का आयतन और वक्र पृष्ठीय क्षेत्रफल का सूत्र क्या है?", "What is the formula for the probability of an event?",
                         "${packInfo.firstOrNull()?.second?.getOrNull(5) ?: "त्रिभुज"}: आसान भाषा में समझाइए", "भारत की राजधानी क्या है?",
                         // reworded, no textbook words: keyword search missed these, meaning search should not
                         "सिक्का उछालने पर चित आने का चांस कितना होता है?", "पाइप की टंकी में कितना पानी आएगा कैसे पता करें?",
                         "how do I find how tall a tower is if I know the angle from the ground?", "आज क्रिकेट मैच कौन जीता?")) {
            ask(q); idle()
            val m = messages.lastOrNull()
            log("PACK q=$q kind=${m?.answer?.kind} grounded=${m?.answer?.grounded} title=${m?.answer?.source?.title} text=${m?.text?.replace("\n", " | ")?.take(160)} src=${m?.answer?.source?.text?.take(160)}")
        }
        // 6. live animation for maths and science questions
        for (q in listOf("Find the zeroes of x² − 5x + 6 and draw its graph", "sin 30 का मान क्या है?",
                         "A 12 V battery is connected to a 4 Ω resistor. Find the current.", "Show 3/4 as a fraction")) {
            ask(q); idle()
            val m = messages.lastOrNull()
            log("ANIM q=$q anim=${m?.anim} kind=${m?.answer?.kind} text=${m?.text?.replace("\n", " | ")?.take(200)}")
        }
        log("DONE")
    }

    /** The study test's Learn part (adb `--es study learn`): for every Class 6 pack in English and Hindi, a whole
     *  Learn chapter with scripted answers (step 1 right, step 2 wrong then right, step 3 wrong twice, the rest
     *  right), one spoken answer (the phone's voice says it into a file, the ear hears it), a practice set from the
     *  chapter (two answers wrong) and from the demo page read by OCR (all right), and the bundled answer sheet
     *  checked (its `wrong` questions must be the ones losing marks). LEARN / PRACTICE / SHEET lines with timings
     *  and a PASS/FAIL count. "show_learn", "show_retry", "show_summary", "show_practice", "show_marked",
     *  "show_sheet" (with "hi" and "pack_<subject>") instead leave that screen open for a screenshot. */
    private suspend fun learnTest(flags: Set<String>, log: (String) -> Unit) {
        val before = lang
        suspend fun idle() { kotlinx.coroutines.delay(100); while (busy) kotlinx.coroutines.delay(100) }
        val show = flags.firstOrNull { it.startsWith("show_") }
        if (show != null) {
            val l = if ("hi" in flags) "hi" else "en"
            lang = l
            val p = flags.firstOrNull { it.startsWith("pack_") }?.let { pack("class6_" + it.removePrefix("pack_")) } ?: demos.firstOrNull() ?: return
            closeLearn(); closePractice()
            val no = chapters(p.id).map { it.no }.firstOrNull { Learn.steps(p, it, l).size >= 3 } ?: return
            when (show) {
                "show_learn", "show_retry", "show_summary" -> {
                    startLearn(p.id, no, l)
                    if (show == "show_learn") lesson?.step?.let { learnAnswer(it.answer) }
                    if (show == "show_retry") lesson?.step?.let { s -> learnAnswer(wrongFor(s.type, s.options, s.answer, 0)) }
                    if (show == "show_summary") while (lesson?.done == false) { val s = lesson!!.step!!
                        learnAnswer(if (lesson!!.i == 1) wrongFor(s.type, s.options, s.answer, 0) else s.answer)
                        if (lesson!!.feedback?.kind == Lesson.Kind.RETRY) learnAnswer(wrongFor(s.type, s.options, s.answer, 1)); learnNext() }
                }
                "show_practice", "show_marked" -> {
                    startPractice(p.id, no, l)
                    practiceSet?.qs?.forEachIndexed { k, q -> practiceAnswer(q.no, if (k == 1) wrongFor(q.kind, q.options, q.answer, 0) else rightFor(q)) }
                    if (show == "show_marked") submitPractice()
                }
                "show_sheet" -> { demoSheet(p.id, l)?.join(); idle() }
            }
            log("SHOW $show ${p.id} $l ch=$no")
            return
        }
        var pass = 0; var fail = 0
        fun check(ok: Boolean, what: String) { if (ok) pass++ else { fail++; log("FAIL $what") } }
        for (p in demos) for (l in listOf("en", "hi")) {
            lang = l
            val chs = chapters(p.id)
            val no = chs.map { it.no }.firstOrNull { Learn.steps(p, it, l).size >= 3 }
            if (no == null) { log("LEARN ${p.id} $l no chapter with 3 steps"); fail++; continue }
            // 1. a Learn chapter
            val t0 = System.nanoTime()
            val les = startLearn(p.id, no, l) ?: run { fail++; null } ?: continue
            val own = p.learn.any { it.chapterNo == no && it.lang == l }
            var judgeNs = 0L
            fun say(text: String): Lesson.Kind? { val t = System.nanoTime(); learnAnswer(text); judgeNs += System.nanoTime() - t; return lesson?.feedback?.kind }
            val kinds = ArrayList<String>()
            while (lesson?.done == false) {
                val k = lesson!!.i; val s = lesson!!.step!!
                when (k) {
                    1 -> { val a = say(wrongFor(s.type, s.options, s.answer, 0)); val b = say(s.answer)
                        check(a == Lesson.Kind.RETRY && b == Lesson.Kind.RIGHT, "${p.id} $l step2 $a,$b q=${s.q}"); kinds += "${s.type}:$a>$b" }
                    2 -> { val a = say(wrongFor(s.type, s.options, s.answer, 0)); val b = say(wrongFor(s.type, s.options, s.answer, 1))
                        check(a == Lesson.Kind.RETRY && b == Lesson.Kind.REVEAL, "${p.id} $l step3 $a,$b q=${s.q}"); kinds += "${s.type}:$a>$b" }
                    else -> { val a = say(s.answer); check(a == Lesson.Kind.RIGHT, "${p.id} $l step${k + 1} $a q=${s.q} a=${s.answer}"); kinds += "${s.type}:$a" }
                }
                learnNext()
            }
            val l2 = lesson!!
            val pr = progress.chapter(p.id, no)
            check(l2.stars == l2.steps.size - 1 && l2.revisit.size == 2 && pr.stepsDone == l2.steps.size, "${p.id} $l summary stars=${l2.stars}/${l2.steps.size} revisit=${l2.revisit.size} progress=${pr.stepsDone}")
            log("LEARN ${p.id} $l ch=$no own=$own steps=${les.steps.size} stars=${l2.stars} revisit=${l2.revisit.size} judge_ms=${"%.2f".format(judgeNs / 1e6)} " +
                "total_ms=${(System.nanoTime() - t0) / 1_000_000} ${kinds.joinToString(" ")}")
            // a spoken answer: the first step's answer said by the phone's voice, heard by the ear Learn uses
            val s0 = les.steps.first()
            val wav = File(getApplication<Application>().cacheDir, "learn_voice.wav")
            val tv = System.currentTimeMillis()
            if (assistant?.engine?.multimodal == true && speaker.synthesize(s0.answer, l, wav)) {
                if (l == "hi") { prepareHindiEar(); val tw = System.currentTimeMillis(); while (hindiEar == null && hindiEarLoading && System.currentTimeMillis() - tw < 90_000) kotlinx.coroutines.delay(200) }
                val audio = withContext(Dispatchers.IO) { Mel.readWav(wav) }
                val th = System.currentTimeMillis()
                val heardText = (if (l == "hi") withContext(Dispatchers.Default) { hearHindi(audio) } else null)
                    ?: runCatching { withContext(worker) { assistant!!.hear(audio).text } }.getOrDefault("")
                val v = Learn.judge(s0, heardText)
                log("LEARN_VOICE ${p.id} $l said=\"${s0.answer}\" heard=\"$heardText\" verdict=$v ear=${if (l == "hi" && hindiEar != null) hindiEarName else "model"} " +
                    "synth_ms=${th - tv} hear_ms=${System.currentTimeMillis() - th}")
            } else log("LEARN_VOICE ${p.id} $l skipped (no voice or no ear)")
            closeLearn()
            // 2. practice from the chapter: two answers wrong
            val ps = startPractice(p.id, no, l)
            if (ps == null) { fail++; log("PRACTICE ${p.id} $l chapter: no set") } else {
                ps.qs.forEachIndexed { k, q -> practiceAnswer(q.no, if (k < 2) wrongFor(q.kind, q.options, q.answer, 0) else rightFor(q)) }
                val tm = System.nanoTime(); submitPractice(); val markMs = (System.nanoTime() - tm) / 1e6
                val m = practiceSet!!.marked!!
                val (sc, of) = ai.anulm.mobile.Practice.total(m)
                val want = of - ps.qs.take(2).sumOf { it.marks }
                check(sc == want && ps.qs.size in 5..10, "${p.id} $l practice chapter score=$sc want=$want n=${ps.qs.size} " +
                    m.filter { it.score != if (it.q.no <= 2) 0 else it.q.marks }.joinToString { "${it.q.no}:${it.q.kind}:${it.given}=${it.score}/${it.q.marks} ${it.note}" })
                log("PRACTICE ${p.id} $l chapter=$no n=${ps.qs.size} kinds=${ps.qs.groupingBy { it.kind }.eachCount()} score=$sc/$of want=$want make_ms=${ps.ms} mark_ms=${"%.2f".format(markMs)}")
            }
            closePractice()
            // 3. practice from the demo page (read by OCR from its photo): all right
            val tp = System.currentTimeMillis()
            practiceDemoPage(p.id, l)?.join(); idle()
            val pp = practiceSet
            if (pp == null) { fail++; log("PRACTICE ${p.id} $l page: no set note=$voiceNote"); voiceNote = null } else {
                pp.qs.forEach { q -> practiceAnswer(q.no, rightFor(q)) }
                submitPractice()
                val (sc, of) = ai.anulm.mobile.Practice.total(practiceSet!!.marked!!)
                check(sc == of && pp.qs.size >= 4, "${p.id} $l practice page score=$sc/$of n=${pp.qs.size}")
                log("PRACTICE ${p.id} $l page lines=${pageRaw.size} n=${pp.qs.size} kinds=${pp.qs.groupingBy { it.kind }.eachCount()} score=$sc/$of ocr+make_ms=${System.currentTimeMillis() - tp} " +
                    "sample=${pp.qs.take(2).joinToString(" | ") { it.q.take(70) + " -> " + it.answer }}")
            }
            closePractice()
            // 4. the bundled answer sheet
            val sh = p.demo?.optJSONObject("answer_sheet")?.optJSONObject(l)
            if (sh != null) {
                val ts = System.currentTimeMillis()
                demoSheet(p.id, l)?.join(); idle()
                val r = practiceSet?.sheet
                if (r == null) { fail++; log("SHEET ${p.id} $l no result note=$voiceNote"); voiceNote = null } else {
                    val want = sh.optJSONArray("wrong")?.let { a -> (0 until a.length()).map { a.getInt(it) } }.orEmpty().sorted()
                    val lost = r.filter { !it.ok }.map { it.q.no }.sorted()
                    val (sc, of) = ai.anulm.mobile.Practice.total(r)
                    check(lost == want, "${p.id} $l sheet lost=$lost want=$want lines=${practiceSet?.sheetLines}")
                    log("SHEET ${p.id} $l score=$sc/$of lost=$lost want=$want ms=${System.currentTimeMillis() - ts} " +
                        r.joinToString(" ") { "${it.q.no}:${if (it.ok) "✓" else "✗"}${it.score}/${it.q.marks}[${it.given.replace("\n", "/")}]" } +
                        " ocr=${practiceSet?.sheetLines?.joinToString(" / ")}")
                }
                closePractice()
            }
        }
        lang = before
        log("LEARN_RESULT pass=$pass fail=$fail")
    }

    /** A right answer to type for a practice question (the number for maths, else the answer text). */
    private fun rightFor(q: ai.anulm.mobile.Practice.Q): String =
        if (q.kind == "short" && q.numbers.isNotEmpty()) Learn.fmt(q.numbers.first()) else q.answer

    /** A plainly wrong answer: another option of an mcq, else a number off by [n] + 1, else a made-up word. */
    private fun wrongFor(type: String, options: List<String>, answer: String, n: Int): String {
        if (type == "mcq" && options.size > 1) return options.filter { it != answer }.let { it[n % it.size] }
        Answers.num(answer)?.let { return Learn.fmt(it + 7 + n) }
        return listOf("zebra", "pencil box")[n % 2]
    }

    override fun onCleared() {
        liveVoice?.stop()
        speaker.shutdown()
        // The model may be in the middle of an answer on the worker, and closing it there and then throws. So the
        // answer is told to stop, and the model is closed on the worker, after it.
        stopFlag.set(true)
        val model = assistant
        worker.executor.execute { runCatching { model?.close() } }
        worker.close()
    }
}
