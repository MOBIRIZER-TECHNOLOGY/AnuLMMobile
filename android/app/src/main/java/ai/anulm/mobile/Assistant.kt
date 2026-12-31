package ai.anulm.mobile

import ai.anulm.sdk.Mel
import ai.anulm.sdk.Vision
import ai.anulm.sdk.AnuLMEngine
import ai.anulm.sdk.AdapterGate

/**
 * One question -> one answer, the way the app answers it. The UI and the on-device test runner
 * (DevTools.runScript) both call this, so what is tested is exactly what is shown.
 *
 * Order: no words at all -> a note; the date or time -> the clock; today's news, scores, weather -> "I can't know
 * that offline" (LiveGuard); arithmetic -> computed exactly; a scanned page; the study packs (a demo's own
 * question, our answer bank, then the reader or the best sentences: AnswerBank); then the knowledge pack's
 * plan: card (checked text), read (the model reads the passages; its short answer is kept only
 * if two readings agree and it is grounded), or free (the model's own answer, flagged).
 */
class Assistant(val engine: AnuLMEngine?, val kb: Knowledge, private val templates: Map<String, String>,
                val toolCalls: Boolean = false, val multiStep: Boolean = false, model: TextModel? = null,
                /** Word problems through the model's calculator steps ([reason]; anulm.json "calc_steps", on with "toolcall" when
                 *  unset, so v24 is unchanged). Off: the same questions go on to the other sum paths, to compare a model with and
                 *  without them on the phone (the GPU PC's v24 / v31 comparison, 31 Dec 2026). */
                val calcSteps: Boolean = toolCalls) {
    enum class Kind { CARD, READ, FREE, CALC, NOTE, LOOK, ACT }

    /** The model's own answers and tool calls go through [TextModel], so another model (Gemma, the test app) can stand in. */
    @Volatile var text: TextModel = model ?: AnuLMText(requireNotNull(engine) { "no model" }, templates)

    /** The AnuLM model, for what only it does: its ear, its eyes, intent labels and calculator steps. Null in the test app's Gemma
     *  chat (typed questions only, answered from the books by Gemma: [TextModel.fromBook]). */
    private fun needEngine() = engine ?: error("this needs the AnuLM model")

    fun close() = text.close()

    data class Answer(
        val kind: Kind,
        val lang: String,
        val text: String,                       // main text shown
        val source: Knowledge.Passage? = null,  // read mode: the matched passage
        val cards: List<Knowledge.Passage> = emptyList(),
        val grounded: Boolean = false,          // read mode: the short answer is shown
        val modelText: String = "",             // first reading / free answer, also when dropped
        val checkText: String = "",             // read mode: the second reading
        val stats: AnuLMEngine.Stats? = null,
        val stopped: Boolean = false,
        val roman: Boolean = false,             // a Hinglish question: Hindi text, shown in Roman letters
        val notInBook: Boolean = false,         // "book only": the books had nothing, so no answer of our own
    )

    fun langOf(q: String) = kb.langOf(q)

    // ---------------------------------------------------------------- the agent (Agent.kt)
    private val labelSeqs by lazy { val engine = needEngine(); Agent.LABELS.map { engine.tok.encode(" $it") + engine.tok.eosId } }

    /** The model's intent label for a command: its trained MASSIVE prompt, decoding held to label names. */
    fun intent(q: String): String {
        val engine = needEngine()
        return Agent.LABELS[engine.chooseSequence(engine.tok.encode(Agent.INTENT_PROMPT.replace("{m}", q.trim())), labelSeqs)]
    }

    /** The model's own tool call (ToolCall.kt), decoded inside the tool grammar; null if it is not one.
     *  A one-file model writes it with its adapter on (AdapterGate); everything else runs with it off. */
    fun toolCall(q: String): Pair<String, Map<String, String>>? {
        return text.toolCall(q, offTools())
    }

    /** Tools the person switched off (Settings); the token grammar never lets the model name them. */
    @Volatile var offTools: () -> Set<String> = { emptySet() }

    /** One step of the multi-step loop (MultiStep.runLoop): [question] is the trace so far ("फ़ोन टूल कॉल: …"
     *  and its "नतीजा i: …" lines), wrapped as in training (make_qa.PROMPTS: Hindi for Hindi and Hinglish);
     *  values may be copied from the message or from [results]; `done` ends the trace. */
    fun stepCall(question: String, msg: String, results: List<String>): String {
        val engine = needEngine()
        val hi = ToolCall.prompt(msg).startsWith("प्रश्न")
        val p = Prompts.chat(if (hi) "hi" else "en").replace("{q}", question)
        return engine.withAdapter(true) { ToolCall.decode(engine, p, msg, results, off = offTools()).text }
    }

    val agent = Agent(::intent, { kb.plan(it).mode }, { Calc.solve(it) }, if (toolCalls) ::toolCall else null,
                      if (toolCalls && multiStep) ::stepCall else null)

    data class Seen(val text: String, val prepMs: Long, val encMs: Long, val decMs: Long, val tokens: Int)

    /** An image -> a caption, or with [question] a short answer, as vision_encoder.caption does it:
     *  <|image|> patches <|/image|> [" Question: ... Answer:"], greedy, repetition penalty 1.2. */
    fun look(image: android.graphics.Bitmap, question: String = ""): Seen {
        val engine = needEngine()
        val t0 = System.nanoTime()
        val px = Vision.pixels(image)
        val t1 = System.nanoTime()
        var (prefix, n) = engine.imagePrefix(px)
        val q = question.trim()
        if (q.isNotEmpty()) {
            val ids = engine.tok.encode(" Question: $q Answer:")
            prefix = prefix + engine.embed(ids); n += ids.size
        }
        val t2 = System.nanoTime()
        val max = if (q.isEmpty()) 40 else 16
        val ids = engine.greedyFromEmbeds(prefix, n, max, 0, 1.2f)
        val t3 = System.nanoTime()
        val raw = engine.tok.bytesToText(engine.tok.bytes(ids)).substringBefore("\n").trim()
        val text = if (ids.size >= max && !raw.contains('\n')) whole(raw) else raw   // ran out mid-sentence
        return Seen(text, (t1 - t0) / 1_000_000, (t2 - t1) / 1_000_000, (t3 - t2) / 1_000_000, ids.size)
    }

    companion object {
        const val NOT_IN_BOOK_HI = "यह किताब में नहीं मिला। कौन सा पाठ पढ़ें?"
        const val NOT_IN_BOOK_EN = "I could not find this in the book. Which chapter shall we read?"
        const val NOT_IN_CHAPTER_HI = "यह इस पाठ में नहीं मिला। कौन सा पाठ पढ़ें?"
        const val NOT_IN_CHAPTER_EN = "I could not find this in this chapter. Which chapter shall we read?"
        const val NOISY_HI = "यहाँ शोर है, मैं ठीक से सुन नहीं पाई। लिखकर या छूकर बता दो।"
        const val NOISY_EN = "It's noisy here and I couldn't hear well. Type it, or tap a button."
        const val NEAR_HI = "इसका सीधा जवाब किताब में नहीं मिला। किताब में इससे मिलती-जुलती बात यह है:"
        const val NEAR_EN = "I could not find a direct answer in the book. The nearest thing it says is:"

        /** The "book only" reply when the books have nothing (the SDK's RagGraph.book words), in the question's language. */
        fun notInBook(lang: String, chapter: Boolean = false): Answer = if (lang == "hi")
            Answer(Kind.NOTE, "hi", if (chapter) NOT_IN_CHAPTER_HI else NOT_IN_BOOK_HI, notInBook = true)
            else Answer(Kind.NOTE, "en", if (chapter) NOT_IN_CHAPTER_EN else NOT_IN_BOOK_EN, notInBook = true)
        private val LABELS = setOf("unsupported", "answer", "tool")
        private val SNAKE = Regex("""[a-z]+(?:_[a-z]+)+""")

        private val REPEATED = Regex("""(.{2,40}?)(?:\s*\1){2,}\s*$""", RegexOption.DOT_MATCHES_ALL)

        /** The model's text with a tail it got stuck on said once ("उत्तर: उत्तर: उत्तर: …", OPPO 21 Dec); null when
         *  under three words are left, which is no answer. */
        internal fun unstuck(raw: String): String? {
            val t = REPEATED.replace(raw) { it.groupValues[1] }.trim()
            return t.takeIf { Regex("""[\p{L}\p{N}]+""").findAll(it).count() >= 3 }
        }

        /** "unsupported", "cooking_recipe", "set_alarm": a label or a tool name, never a sentence. */
        internal fun bareLabel(raw: String): Boolean {
            val t = raw.trim().trimEnd('.').lowercase()
            return t in LABELS || t in Agent.LABELS || t in Agent.TOOLS || SNAKE.matches(t)
        }
        private val DANGLING = Regex("""(?i)[\s,;:]+(and|or|with|of|the|a|an|to|in|on|at|for|from|by|is|are|its|their|which|that|while)$""")

        /** A caption that ran out of tokens mid-sentence: cut back to its last full sentence, or,
         *  with none, drop the dangling words and end with "…". "The rod faces right, and" ->
         *  "The rod faces right…". */
        fun whole(text: String): String {
            val t = text.trim()
            if (t.isEmpty() || t.last() in ".!?।") return t
            val end = t.indexOfLast { it in ".!?।" }
            if (end >= 20) return t.substring(0, end + 1)
            var u = t
            while (true) { val v = u.replace(DANGLING, ""); if (v == u) break; u = v }
            return u.trimEnd(',', ';', ':', ' ') + "…"
        }
    }

    data class Heard(val text: String, val seconds: Float, val melMs: Long, val encMs: Long, val decMs: Long,
                     val tokens: Int)

    /** Pronunciation (Pron.kt): how well each word of [target] was said in [audio], from the model's own
     *  ear with the known sentence fed in (no free decoding). Null when there is no speech or no words.
     *  Up to 30 s; the sentences of the English section are a few seconds. */
    fun pronounce(audio: FloatArray, target: String): Pron.Result? {
        if (!SpeechGate.hasSpeech(audio)) return null
        val words = Pron.wordsOf(target)
        if (words.isEmpty()) return null
        val engine = needEngine()
        val per = words.map { engine.tok.encode(" $it") }
        val gold = IntArray(per.sumOf { it.size } + 1)
        var k = 0
        for (ids in per) for (t in ids) gold[k++] = t
        gold[k] = engine.tok.eosId
        val (prefix, n) = lastPrefix?.takeIf { it.first === audio }?.second ?: run {
            val (mel, frames) = Mel.logMel(if (audio.size > 30 * 16000) audio.copyOf(30 * 16000) else audio)
            if (frames < 8) return null
            engine.audioPrefix(mel, frames)
        }
        val (lp, gop) = engine.scoreAfterEmbeds(prefix, n, gold)
        val p = Pron.pauses(audio)
        return Pron.Result(Pron.group(words, per.map { it.size }, lp, gop), p.count, p.longest, p.speechS)
    }

    /** The audio prefix of the last [hear] when it was one piece: [pronounce] on the same audio reuses it. */
    private var lastPrefix: Pair<FloatArray, Pair<FloatArray, Int>>? = null

    /** 16 kHz speech -> transcript, through the model's own ear (Whisper-small encoder + projector)
     *  and the same decoder that answers. At most 30 s is heard. */
    fun hear(audio: FloatArray): Heard {
        val engine = needEngine()
        val seconds = audio.size / 16000f
        // No speech (silence, hiss, a pocket tap): say nothing rather than let the model invent a sentence.
        if (!SpeechGate.hasSpeech(audio)) return Heard("", seconds, 0, 0, 0, 0)
        val parts = ArrayList<String>()
        lastPrefix = null
        var melMs = 0L; var encMs = 0L; var decMs = 0L; var tokens = 0
        for (r in SpeechGate.split(audio)) {            // over 15 s: pieces cut at pauses
            if (!SpeechGate.hasSpeech(audio, r.first, r.last + 1)) continue
            val piece = audio.copyOfRange(r.first, r.last + 1)
            val t0 = System.nanoTime()
            val (mel, frames) = Mel.logMel(piece)
            val t1 = System.nanoTime()
            if (frames < 8) continue
            val (prefix, n) = engine.audioPrefix(mel, frames)
            if (r.first == 0 && r.last + 1 == audio.size) lastPrefix = audio to (prefix to n)
            val t2 = System.nanoTime()
            val ids = engine.transcribe(prefix, n)
            val t3 = System.nanoTime()
            parts.add(engine.tok.bytesToText(engine.tok.bytes(ids)).substringBefore("\n").trim())
            melMs += (t1 - t0) / 1_000_000; encMs += (t2 - t1) / 1_000_000; decMs += (t3 - t2) / 1_000_000; tokens += ids.size
        }
        return Heard(parts.filter { it.isNotEmpty() }.joinToString(" "), seconds, melMs, encMs, decMs, tokens)
    }

    /** The chat screen's routing: a command becomes actions (the steps); a question, or one sum
     *  alone, goes to [answer] (null). The script mode uses this too, so tests see what users see. */
    fun actionPlan(q: String): List<Agent.Step>? {
        val steps = try { agent.plan(q) } catch (e: Throwable) { return null }
        val plain = steps.size == 1 && (steps[0].kind == "answer" || steps[0].tool == "calculator")
        return if (plain) null else steps
    }

    /** The app's screen language: a message with no words (a stray "*") is answered in it, not in
     *  the language guessed from the symbols (always English). */
    @Volatile var uiLang: String? = null

    /** A scanned book page (PageText pieces): while set, questions are first read against it. */
    @Volatile var page: List<String>? = null

    /** The chat's "book only" mode (Pawan, 20 Dec; the child picks it before a chat): answers come only from the
     *  class books, the child's page and our sums; anything else is "not in the book" instead of the model's own. */
    @Volatile var bookOnly = false

    /** [own]: may the model answer from its own knowledge when the books have nothing (off in "book only"). */
    /** Everyday Hindi words, as search words (WordList.fromTokenizer); empty: only the books' words are known. */
    @Volatile var commonWords: Set<String> = emptySet()
    /** English–Hindi pairs for translation asks (Translate.entries: words_en_v1, speak_en_v1). */
    @Volatile var glossary: List<Translate.Entry> = emptyList()

    /** The last question by voice that was answered with "say it again": the same words heard again are answered. */
    @Volatile private var askedAgain: String? = null

    /** A question by voice the ear probably got wrong: a word near a book word but not one, or words with nothing asked about
     *  ("क है"). The child hears what was heard and is asked to say it again; the same words a second time are answered as they are.
     *  On the voice check of 22 Dec 2026 the app answered such questions from the wrong passage ("चुमबक को बेच से तोड़ दे…" -> angles). */
    private fun askAgain(q: String, lang: String): Answer? {
        if (q == askedAgain) { askedAgain = null; return null }
        val packs = searched
        if (packs.isEmpty()) { askedAgain = null; return null }
        val bs = bookSearch(packs)
        val words = Regex("""[\p{L}\p{M}\p{N}]+""").findAll(q).map { it.value }.toList()
        val about = StudyPack.query(bs.asked(q)).filter { it.length > 1 && !AnswerBank.light(it) }
        // a Hindi word in neither the books nor everyday Hindi (commonWords), and not a number, but one letter from a book word
        val odd = words.filter { w -> w.all { it in 'ऀ'..'ॿ' } && w.none { it in '०'..'९' } && !NumWords.isWord(w) }.flatMap { StudyPack.tokens(it) }
            .filter { it !in commonWords && bs.misheard(it) }
        if (!(about.isEmpty() && words.size >= 2) && odd.isEmpty()) { askedAgain = null; return null }
        // each odd word one letter from a single book word ("चुमबक" → चुंबक): answered as fixed when the book is sure of it, with the
        // fixed question shown above the answer; else asked again as before
        if (odd.isNotEmpty()) fixHeard(q, words, bs, lang)?.let { askedAgain = null; return it }
        // a second miss in a row: no third "say it again" (the design doc), the child is asked to type or tap
        if (askedAgain != null) { askedAgain = null; return Answer(Kind.NOTE, lang, if (lang == "hi") NOISY_HI else NOISY_EN) }
        askedAgain = q
        return Answer(Kind.NOTE, lang, if (lang == "hi") "मैंने सुना: “$q”। शायद ठीक से नहीं सुन पाई। एक बार फिर से बोलो?"
            else "I heard: “$q”. I may not have heard it right. Can you say it again?")
    }

    private fun fixHeard(q: String, words: List<String>, bs: BookSearch, lang: String): Answer? {
        val fix = words.filter { w -> w.all { it in 'ऀ'..'ॿ' } && w.none { it in '०'..'९' } && !NumWords.isWord(w) &&
            StudyPack.tokens(w).any { it !in commonWords && bs.misheard(it) } }.associateWith { bs.bookWord(it) }
        if (fix.isEmpty() || fix.values.any { it == null }) return null
        var fixed = q
        for ((w, b) in fix) fixed = fixed.replace(Regex("""(?<![\p{L}\p{M}])${Regex.escape(w)}(?![\p{L}\p{M}])"""), b!!)
        val a = answer(fixed)
        if (a.kind != Kind.READ || a.notInBook || a.text.startsWith(NEAR_HI) || a.text.startsWith(NEAR_EN)) return null
        return a.copy(text = (if (lang == "hi") "मैंने इसे ऐसे समझा: “$fixed”\n\n" else "I took it as: “$fixed”\n\n") + a.text)
    }

    /** [heard]: the question came by voice (the ear's text), so a probably misheard one is asked again ([askAgain]). */
    fun answer(raw: String, onPartial: (String) -> Unit = {}, stop: () -> Boolean = { false }, own: Boolean = !bookOnly, heard: Boolean = false): Answer {
        val q = sentenceCase(raw.trim())
        val lang = kb.langOf(q)
        if (q.none { it.isLetterOrDigit() }) {
            val say = uiLang ?: lang
            return Answer(Kind.NOTE, say, if (say == "hi") "कृपया हिंदी या English में सवाल लिखें।"
                else "Please type a question in English or Hindi.")
        }
        // "250 plus 175", "पांच जमा दो": words become operators first (the model said 270).
        // Today's news, a match result, the weather: not knowable offline, so say so (the model made answers up).
        // The date and time come from the phone's clock.
        if (LiveGuard.isClock(q)) return Answer(Kind.NOTE, lang, LiveGuard.clockReply(lang == "hi"))
        if (LiveGuard.isLive(q)) return Answer(Kind.NOTE, lang, LiveGuard.liveReply(lang == "hi"))
        // "hello how are you", "धन्यवाद": a fixed reply, not "not in the book" (SmallTalk)
        SmallTalk.reply(q, lang == "hi")?.let { return Answer(Kind.NOTE, lang, it) }
        // "Remember that …", "what did I study yesterday?", "when is my exam?": the phone's own memory (StudyMemory).
        memory?.let { m -> runCatching { m.reply(q, lang == "hi") }.getOrNull()?.let { return Answer(Kind.NOTE, lang, it) } }
        (Calc.solve(q) ?: Calc.solve(Agent.wordsToOps(Spoken.spoken(q))) ?: Calc.solve(Agent.wordsToOps(NumWords.sumCommand(Spoken.spoken(q)))))
            ?.let { return Answer(Kind.CALC, lang, it) }
        ExamWorry.reply(q, lang == "hi")?.let { return Answer(Kind.NOTE, lang, it) }
        // HCF, LCM, a rectangle's perimeter, "is 9 prime?": the model guesses at these, code does not (MathFacts).
        MathFacts.solve(q, lang == "hi")?.let { return Answer(Kind.CALC, lang, it) }
        // "one W has N; how much do M W have?": N × M in code (Unitary), not the model's guess
        (Unitary.solve(q, lang == "hi") ?: Unitary.solve(HeardSum.digits(q), lang == "hi"))?.let { return Answer(Kind.CALC, lang, it) }
        // A trig ratio, a current from V and R, a quadratic's zeroes: worked out in code (Anim.solved).
        runCatching { Anim.solved(q, lang) }.getOrNull()?.let { return Answer(Kind.CALC, lang, it) }
        if (heard) askAgain(q, lang)?.let { return it }
        // A word problem, with the adapter that learnt calculator steps: the model picks the numbers and the
        // operation, the calculator does the sum (CalcSteps; experiments/reasoning, v11). Before the page and the
        // packs, whose nearest passage is no answer to a sum ("Reena is shorter than Meena…" found a passage on
        // shadows); a pack's own sample question still gets its worked answer.
        // Number words become digits first ("बारह आम थे, पाँच खा लिए"): the model learnt sums with digits only (NumWords).
        val sum = HeardSum.digits(q)
        if (toolCalls && CalcSteps.isWordProblem(sum)) {
            packQuestion(q)?.let { return it }
            if (calcSteps) reason(sum, lang)?.let { return it }
            wordSum(sum, lang)?.let { return it }
        }
        // English ↔ Hindi (Translate): our own word and sentence lists, a book passage only with the asked words in it; with
        // neither, book only says so, and "book + mine" lets the model translate (no passage that merely shares a word)
        val translation = Translate.ask(q)
        if (translation != null) {
            Translate.lookUp(translation, glossary)?.let { return Answer(Kind.NOTE, lang, Translate.reply(translation, it, lang == "hi")) }
            // the asked words in the passage itself: a reading model's answer (Gemma) may say it in other words ("BCE" -> ईसा पूर्व)
            fromPack(q)?.takeIf { Translate.has(it.text, translation) || it.source?.let { p -> Translate.has(p.text, translation) } == true }
                ?.let { return it }
            if (!own) return Answer(Kind.NOTE, lang, Translate.notInList(translation, lang == "hi"))
        } else {
            fromPage(q)?.let { return it }
            // Our own course material on the phone (study packs): the book's lines before the model's guess. A story
            // or poem to write is not looked up ("a short story about a farmer" found a passage on farming).
            if (!kb.wantsWriting(q)) fromPack(q)?.let { return it }
        }
        val plan = kb.plan(q)
        // Book only (the default, Pawan 22 Dec 2026): the model does not guess. Our checked cards still answer (a safety card, a
        // checked fact); anything else is "not in the book: which chapter?".
        if (!own) return if (plan.mode == "card") Answer(Kind.CARD, plan.lang, plan.hits.joinToString("\n\n") { it.text }, cards = plan.hits)
            else notInBook(lang, only != null)
        return when (plan.mode) {
            "card" -> Answer(Kind.CARD, plan.lang, plan.hits.joinToString("\n\n") { it.text }, cards = plan.hits)
            // No checked answer, and the passage lacks what was asked about ("the capital of Japan" found India's):
            // the model's own answer, marked unsure, instead of a blank one over the wrong passage.
            // A grounded span from a card that is not about the question is no answer either: "what is the temperature of the Sun" read
            // "3" off the summer card ("12 से 3 बजे"), OPPO 21 Dec.
            "read" -> read(plan).let { if (AnswerBank.covers(q, plan.hits[0].text)) it else free(q, plan.lang, onPartial, stop) }
            else -> free(q, plan.lang, onPartial, stop)
        }
    }

    /** "WHAT IS THE CAPITAL OF INDIA" reads as shouting to a model trained on normal text. */
    private fun sentenceCase(q: String): String {
        val letters = q.filter { it in 'A'..'Z' || it in 'a'..'z' }
        if (letters.length < 4 || letters.any { it.isLowerCase() }) return q
        return q.lowercase().replaceFirstChar { it.uppercase() }
    }

    private fun readOnce(question: String, passages: List<Knowledge.Passage>): Pair<String, AnuLMEngine.Stats> {
        val engine = engine ?: return (text.fromBook(question, kb.langOf(question), passages.map { it.text })
            ?.let { r -> BookRead.check(r.text, passages.map { it.text }, question).orEmpty() to stats(r) } ?: ("" to AnuLMEngine.Stats(0, 0, 0, 0)))
        val ids = engine.tok.encode(kb.readPrompt(question, passages))
        // Greedy, no repetition penalty: the answer is copied out of the prompt.
        val (out, st) = engine.generate(ids, maxNew = 48, temperature = 0f, repPenalty = 1f) { gen ->
            engine.tok.bytesToText(engine.tok.bytes(gen)).contains("\n")
        }
        return engine.tok.bytesToText(engine.tok.bytes(out)).substringBefore("\n").trim() to st
    }

    /** Study packs on the phone (StudyPack.loadAll), searched for every question. */
    @Volatile var packs: List<StudyPack> = emptyList()
        set(v) { field = v; warmSearch() }
    /** The open demo's pack: while set, only it is searched. */
    @Volatile var only: StudyPack? = null
    /** The kid app's class: free questions are searched in these packs (the child's class books, demo pages and
     *  all); null (the plain chat, no class chosen): every pack on the phone. The Class 6 books are demo packs;
     *  leaving them out sent "What is a magnet?" to the model's free answer, which made one up (OPPO, 18 Dec). */
    @Volatile var allow: Set<String>? = null
        set(v) { field = v; warmSearch() }
    private val searched get() = only?.let { listOf(it) } ?: allow?.let { a -> packs.filter { it.id in a } } ?: packs

    /** A question the study packs answer: the reader's checked answer from the best chunks, else those chunks
     *  shown as the source (the book's own words, no model text). Null when no chunk shares enough of the
     *  question's words (at least two, and at least half of them). */
    /** EmbeddingGemma for meaning search in the packs (optional download); null: keyword search only. */
    @Volatile var embedder: Embedder? = null

    /** The child's facts and study diary, on this phone (StudyMemory); null: no memory answers. */
    @Volatile var memory: StudyMemory? = null

    /** The question's EmbeddingGemma vector, made once per question (the bank and the chunk search both use it);
     *  null without the embedder. */
    private var lastVec: Pair<String, FloatArray?>? = null
    /** Tests only: a question's vector made elsewhere (the PC's rag_eval vectors), as if the embedder had made it. */
    @Volatile internal var vecFor: ((String) -> FloatArray?)? = null
    private fun queryVec(q: String): FloatArray? {
        lastVec?.let { (k, v) -> if (k == q) return v }
        val v = vecFor?.invoke(q) ?: embedder?.let { e -> runCatching { e.query(q) }.getOrNull() }
        lastVec = q to v
        return v
    }

    /** A question from a pack itself (a demo's sample question): its own worked answer, the book's words. */
    private fun packQuestion(q: String): Answer? {
        val key = PointCheck.norm(q)
        return searched.firstNotNullOfOrNull { p -> p.questions.firstOrNull { PointCheck.norm(it.question) == key }?.let { p to it } }?.let { (p, pq) ->
            val l = if (pq.lang == "hi") "hi" else kb.langOf(q)
            val body = (pq.steps + pq.answerText).map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("\n")
            val title = p.titleIn(l) + (p.chunks.firstOrNull { it.id.substringBeforeLast('_').substringAfterLast('_') ==
                pq.chapter.padStart(2, '0') && it.lang == pq.lang }?.chapter?.let { " · $it" } ?: "")
            Answer(Kind.READ, l, body, source = Knowledge.Passage(pq.id, l, false, title, body, emptySet(), emptySet(), emptySet()),
                grounded = true, modelText = body)
        }
    }

    /** The books' search, and the word list the ear's mistakes are checked against, made in the background as soon as the books
     *  are set: made by the first spoken question it took 12.6 s on the OPPO (22 Dec 2026), before the answer could start. */
    private fun warmSearch() {
        val p = searched.takeIf { it.isNotEmpty() } ?: return
        val n = warmed.incrementAndGet()
        searchReady = false
        // at start the books and the class are set one after the other: only the last set, still searched a moment later, is made
        Thread({ runCatching { Thread.sleep(800); if (warmed.get() != n || searched != p) return@Thread; val t0 = System.currentTimeMillis(); bookSearch(p).warm()
            if (warmed.get() == n) searchReady = true
            android.util.Log.i("AnuLM", "search ready in ${System.currentTimeMillis() - t0} ms (${p.size} packs)") } }, "anu-search-warm").apply { priority = Thread.NORM_PRIORITY - 1; isDaemon = true }.start()
    }
    private val warmed = java.util.concurrent.atomic.AtomicInteger()
    /** The books' search is made (warmSearch): the debug runner waits for it, as a child takes a moment to see the screen. */
    @Volatile var searchReady = false; private set

    @Volatile private var lastSearch: BookSearch? = null
    @Synchronized private fun bookSearch(packs: List<StudyPack>): BookSearch =   // one search, shared with the warm-up
        lastSearch?.takeIf { it.packs == packs } ?: BookSearch(packs).also { lastSearch = it }

    /** A question the books answer. A Hinglish one ("gehu ki jad kaisi hoti hai") is looked up in Devanagari, and its Hindi answer is shown in
     *  Roman letters ([Answer.roman]). */
    fun fromPack(raw: String): Answer? {
        val packs = searched
        if (packs.isEmpty()) return null
        val asked = bookSearch(packs).asked(raw.trim())
        return if (asked == raw.trim()) lookUp(raw, packs) else (packQuestion(sentenceCase(raw.trim())) ?: lookUp(asked, packs))?.copy(roman = true)
    }

    private fun lookUp(raw: String, packs: List<StudyPack>): Answer? {
        val q = sentenceCase(raw.trim())
        packQuestion(q)?.let { return it }
        // A question our own answer bank (qa.jsonl) answers closely, or "an example from <chapter>": that answer. But not a row whose
        // question leaves out a word of this one when a sure passage has them all: "वर्ग में कितनी सममिति रेखाएँ होती हैं?" got the row on
        // the digits 0, 1, 3, 4 and 8 though the passage on symmetry says "वर्ग में 4" (OPPO, 22 Dec 2026).
        val (bank, bankAsked) = fromBank(q, packs) ?: (null to null)
        if (bank != null && (bankAsked == null || AnswerBank.coversAll(q, bankAsked))) return bank
        // A question that names a chapter: that chapter's chunks, best first (one hit already counts).
        // Or one that names a passage's topic ("वाष्पन के बारे में बताओ", a chapter's suggestion): that passage.
        val byChapter = packs.firstNotNullOfOrNull { p -> p.chapter(q).takeIf { it.isNotEmpty() }?.let { p to it } }
            ?: packs.firstNotNullOfOrNull { p -> p.topic(q).takeIf { it.isNotEmpty() }?.let { p to it } }
        val qn = StudyPack.query(q).size
        val hits = byChapter?.let { (p, cs) -> cs.take(2).map { p to StudyPack.Hit(it, 1.0, qn) } }
            ?: run {
                // Meaning search when the embedder and the pack's vectors are there; the keyword rule otherwise.
                val bs = bookSearch(packs)
                val bq = bs.bookWay(q)
                val qv = queryVec(bq)
                // passages the pack's own rule takes come first, then those only BookSearch.accept's weighted rule takes; a sure one first
                bs.answering(bq, qv).take(2).map { it.pack to it.hit }
            }
        if (bank != null && (hits.isEmpty() || (byChapter == null && !BookSearch.sure(hits[0].second, q)) ||
                !AnswerBank.coversAll(q, hits[0].second.chunk.text))) return bank
        if (hits.isEmpty()) return null
        val lang = kb.langOf(q)
        val (pack, best) = hits[0]
        // the passage's chapter and topic above it, for the child (prompts.json passage_header; kept out of the model's prompt)
        val title = "${pack.titleIn(lang)} · ${best.chunk.chapter}" + best.chunk.topic.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
        val bookOnly = Knowledge.Passage(best.chunk.id, lang, false, title, best.chunk.text, emptySet(), emptySet(), emptySet())
        // The book's own sentences that fit the question. The model's reader is not asked here: with the two passages it said "not found" for 79 of
        // 80 questions these books answer (edtech/packs/rag_eval, 20 Dec 2026), so it only cost time. Bring it back when a version reads better.
        // A model that reads (Gemma, the test app) answers from the passages found, in its own words, kept only when they are the book's
        // (BookRead.check); "not in these passages", or words from elsewhere, leave the book's sentences below.
        // the passages in the question's language (the books give each in Hindi and English: both doubled the prompt for nothing)
        val read = (hits.filter { it.second.chunk.lang == lang }.ifEmpty { hits }).map { it.second.chunk.text }
        // Its source card is the passage in the question's language when one was found ("BCE का मतलब": the Hindi one, "ईसा पूर्व (BCE)").
        val reply = text.fromBook(q, lang, read)
        reply?.takeUnless { text.judgesOnly }?.let { r -> BookRead.check(r.text, read, q)?.let { a ->
            val (p, h) = hits.firstOrNull { it.second.chunk.lang == lang } ?: hits[0]
            val card = Knowledge.Passage(h.chunk.id, lang, false, "${p.titleIn(lang)} · ${h.chunk.chapter}" + h.chunk.topic.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty(), h.chunk.text, emptySet(), emptySet(), emptySet())
            return Answer(Kind.READ, lang, a, source = card, grounded = true, modelText = r.text, stats = stats(r)) } }
        val said = AnswerBank.sentences(q, best.chunk.text, 3)
        // A model that read the passages and said they do not answer it is believed: the passage is shown as the nearest thing, not as the
        // answer ("how deep is the Pacific Ocean" -> the passage on oceans). Pawan's choice, 25 Dec 2026; the Gemma test app on the OPPO, the
        // PC's 160: a passage shown as the answer for 11 of the 80 the books do not cover (22 before), 68 of 80 covered right (69).
        // A judge-only reader (v31r) that found a span is believed as well: the book's sentences, shown as the answer.
        val sure = byChapter != null || (BookSearch.sure(best, q) && reply?.let { BookRead.none(it.text) } != true) ||
            (text.judgesOnly && reply != null && !BookRead.none(reply.text))
        val text = if (sure) said else (if (lang == "hi") NEAR_HI else NEAR_EN) + "\n" + said
        return Answer(Kind.READ, lang, text, source = bookOnly, grounded = true)
    }

    /** Our own Q&A in the packs (StudyPack.bank, AnswerBank): the chapter-level row for "an example from
     *  <chapter>", else the closest bank question's answer; null when none is close. The source card names the
     *  question it answers. */
    private fun fromBank(q: String, packs: List<StudyPack>): Pair<Answer, String?>? {
        val lang = kb.langOf(q).let { if (it == "hi") "hi" else "en" }
        val named = packs.firstNotNullOfOrNull { p -> p.chapter(q).firstOrNull()?.let { p to it } }
        val hit = named?.let { (p, c) -> AnswerBank.forChapter(q, lang, p.bank, c.chapterNo, c.chapter)?.let { p to it } }
            // The closest bank question, as the PC measured it. AnswerBank.choose (it searches the answers too) is not used here: on the PC's
            // 160 questions it let 20 of 30 the books do not answer through as answers ("what does the heart do" -> a light-hearted story).
            ?: packs.mapNotNull { p -> AnswerBank.best(q, lang, p.bank)?.let { p to it } }.maxByOrNull { it.second.score }
            ?: queryVec(q)?.let { qv ->
                packs.mapNotNull { p ->
                    p.bankEmbedding?.takeIf { it.modelSha256.equals(Embedder.MODEL_SHA256, ignoreCase = true) }
                        ?.let { e -> AnswerBank.byMeaning(q, qv, lang, p.bank, e)?.takeIf { it.score >= AnswerBank.BOOK_COSINE }?.let { p to it } }
                }.maxByOrNull { it.second.score }
            }
            ?: return null
        val (p, m) = hit
        val chapter = p.chunks.firstOrNull { it.chapterNo == m.qa.chapterNo && it.lang == lang }?.chapter
        val title = p.titleIn(lang) + (chapter?.takeIf { m.qa.chapterNo > 0 }?.let { " · $it" } ?: "")
        val asked = (if (lang == "hi") "इस सवाल का जवाब: " else "Answer to: ") + m.qa.question
        val text = if (m.chapterLevel) "${m.qa.question}\n${m.qa.answer}" else AnswerBank.told(q, m)
        // with the row's question, which the caller weighs against a passage (null: a chapter's own row, always taken)
        return Answer(Kind.READ, lang, text, source = Knowledge.Passage(m.qa.id, lang, false, title, asked,
            emptySet(), emptySet(), emptySet()), grounded = true, modelText = m.qa.answer) to m.qa.question.takeUnless { m.chapterLevel }
    }

    /** A question while a page is set: the reader's checked answer, else the page's own sentences that fit
     *  the question best, shown as the source (no model text). Null when no sentence on the page shares at
     *  least two words with the question, so the normal answer (and the action planner) runs. */
    fun fromPage(raw: String): Answer? {
        val p = page ?: return null
        val q = sentenceCase(raw.trim())
        val sentences = p.flatMap { Regex("""(?<=[।.!?])\s+""").split(it) }.filter { it.isNotBlank() }
        val qw = PageText.words(q)
        val fit = sentences.mapIndexed { i, t -> Triple(i, t, PageText.words(t).count { it in qw }) }.filter { it.third >= 2 }
        if (fit.isEmpty()) return null
        readPage(q, p)?.let { return it }
        val lang = kb.langOf(q)
        val top = fit.sortedByDescending { it.third }.take(2).sortedBy { it.first }.map { it.second }
        // The page's own sentences that fit the question are the written answer; the page's best pieces below.
        val around = PageText.best(q, p, k = 3).joinToString(" ").ifBlank { top.joinToString(" ") }
        return Answer(Kind.READ, lang, top.joinToString(" "), source = Knowledge.Passage("page", lang, false,
            if (lang == "hi") "आपका पेज" else "Your page", around, emptySet(), emptySet(), emptySet()), grounded = true)
    }

    /** A question about the scanned page: the reader takes its answer from the pieces that fit the question
     *  best, and it counts only when its words are on the page (else the normal answer runs). */
    private fun readPage(q: String, page: List<String>): Answer? {
        val lang = kb.langOf(q)
        val best = PageText.best(q, page)
        if (best.isEmpty()) return null
        val ps = best.mapIndexed { i, t -> Knowledge.Passage("page$i", lang, false, "", t, emptySet(), emptySet(), emptySet()) }
        val (a, st) = readOnce(q, ps)
        val whole = Knowledge.Passage("page", lang, false, if (lang == "hi") "आपका पेज" else "Your page",
            best.joinToString(" "), emptySet(), emptySet(), emptySet())
        if (!kb.grounded(a, whole)) return null
        return Answer(Kind.READ, lang, a, source = whole, grounded = true, modelText = a, stats = st)
    }

    private fun read(plan: Knowledge.Plan): Answer {
        val right = plan.hits[0]
        val (a, st) = readOnce(plan.question, kb.readerPassages(plan))
        var ok = kb.grounded(a, right)
        var b = ""
        var stats = st
        if (ok) {
            // A second reading with the passages in another order: the int8 reader sometimes takes
            // a wrong span from the right passage, and such a slip rarely repeats in both orders.
            val (b2, st2) = readOnce(plan.question, kb.readerPassages(plan, alt = true))
            b = b2
            ok = kb.grounded(b, right) && kb.agree(a, b)
            stats = AnuLMEngine.Stats(st.promptTokens + st2.promptTokens, st.prefillMs + st2.prefillMs,
                st.genTokens + st2.genTokens, st.decodeMs + st2.decodeMs)
        }
        return Answer(Kind.READ, plan.lang, if (ok) a else "", source = right, grounded = ok,
            modelText = a, checkText = b, stats = stats)
    }

    private fun free(q: String, lang: String, onPartial: (String) -> Unit, stop: () -> Boolean): Answer {
        var lastUi = 0L
        val r = text.answer(q, lang, 200) { txt ->
            val now = System.currentTimeMillis()
            if (now - lastUi > 60) { lastUi = now; onPartial(txt) }
            stop()
        }
        val raw = r.text
        // A bare command label ("unsupported", "answer", or an intent such as "cooking_recipe", seen on the
        // OPPO on 17 Dec) is no answer to a question: say so plainly instead.
        val said = if (bareLabel(raw)) null else unstuck(raw)
        val txt = said ?: (if (lang == "hi") "यह मुझे नहीं पता।" else "I don't know that one.")
        return Answer(Kind.FREE, lang, txt, modelText = raw, stats = stats(r), stopped = r.stopped)
    }

    /** A word problem through a chat model (Gemma): its expression, numbers all the question's, worked out by [Calc]. */
    private fun wordSum(q: String, lang: String): Answer? {
        val r = text.sumText(q) ?: return null
        val txt = WordSum.expression(r.text, q)?.let { Calc.solve(it) } ?: return null
        return Answer(Kind.FREE, lang, txt, modelText = r.text, stats = stats(r))
    }

    private fun stats(r: TextModel.Reply) = AnuLMEngine.Stats(r.promptTokens, r.prefillMs, r.tokens, r.decodeMs)

    /** A word problem with calculator steps, the adapter on: "<<710 - 40 - 80=" -> 590 -> the answer.
     *  Null when the model writes no step and no number (the normal answer then runs). */
    private fun reason(q: String, lang: String): Answer? {
        val engine = engine ?: return null
        val prompt = templates[lang]!!.replace("{q}", q)
        var stats: AnuLMEngine.Stats? = null
        val raw = engine.withAdapter(true) {
            CalcSteps.generate(prompt, question = q) { text ->
                val (out, st) = engine.generate(engine.tok.encode(text), maxNew = 60, temperature = 0f, repPenalty = 1.1f) { gen ->
                    val t = engine.tok.bytesToText(engine.tok.bytes(gen))
                    t.contains('\n') || (t.lastIndexOf("<<") > t.lastIndexOf(">>") && t.endsWith("="))
                }
                stats = st
                engine.tok.bytesToText(engine.tok.bytes(out))
            }
        }
        if (!raw.contains("<<") && raw.none { it.isDigit() }) return null
        val txt = CalcSteps.show(CalcSteps.copyFinal(raw))
        return Answer(Kind.FREE, lang, txt, modelText = raw, stats = stats)
    }

}

/** Exact arithmetic, because a 400M model cannot add: "What is 2+2?", "15% of 200", "200 का 15%". */
object Calc {
    private val pctOf = Regex("""(\d+(?:\.\d+)?)\s*%\s*(?:of|का|की|के|ka|ki)\s*(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE)
    private val ofPct = Regex("""(\d+(?:\.\d+)?)\s*(?:का|की|के|ka|ki)\s*(\d+(?:\.\d+)?)\s*%""", RegexOption.IGNORE_CASE)
    // a minus before the first number is its sign ("-5 और 8 का योग" was 5 + 8 = 13), not when it follows a word or a number
    private val expr = Regex("""(?:(?<![\p{L}\p{N})])-\s?)?[\d(][\d\s.+\-*/x×÷^()]*[\d)]""")

    fun solve(q: String): String? {
        pctOf.find(q)?.let { m -> return show("${m.groupValues[1]}% × ${m.groupValues[2]}",
            m.groupValues[1].toDouble() / 100 * m.groupValues[2].toDouble()) }
        ofPct.find(q)?.let { m -> return show("${m.groupValues[2]}% × ${m.groupValues[1]}",
            m.groupValues[2].toDouble() / 100 * m.groupValues[1].toDouble()) }
        for (m in expr.findAll(q)) {
            val e = m.value.trim()
            // Needs an operator between numbers; "1800-180-1551" (a helpline) is not a sum.
            val norm = e.replace(Regex("""(?<=[\d)])\s*[x×]\s*(?=[\d(])"""), "*").replace('÷', '/')
            if (!Regex("""\d\s*[+*/^]\s*[\d(]|\d\s+-\s+\d""").containsMatchIn(norm)) continue
            // A lone fraction in a question with other numbers ("2/5 और 1/5 को जोड़ो") is a number, not the sum asked for.
            if (LONE_FRACTION.matches(norm) && Regex("""\d""").containsMatchIn(q.removeRange(m.range))) continue
            // A fraction written tight ("3/4") is one number: "3/4 ÷ 2/5" is (3/4) ÷ (2/5) = 15/8, not ((3/4) ÷ 2) / 5.
            val v = try { Parser(norm.replace(TIGHT_FRACTION, "($1/$2)")).parse() } catch (_: Exception) { continue }
            if (v.isNaN() || v.isInfinite()) continue
            return show(e, v)
        }
        return null
    }

    private fun show(e: String, v: Double): String {
        val s = if (v == Math.rint(v) && kotlin.math.abs(v) < 1e15) v.toLong().toString()
                else "%.4f".format(v).trimEnd('0').trimEnd('.')
        // A sum of fractions ("1/2 + 1/8") answers as a fraction, as a class 6 copy writes it: 5/8 (0.625).
        if (v != Math.rint(v) && FRACTION.containsMatchIn(e)) fraction(v)?.let { return "$e = $it ($s)" }
        return "$e = $s"
    }

    private val FRACTION = Regex("""\d\s*/\s*\d""")
    private val LONE_FRACTION = Regex("""\d+\s*/\s*\d+""")
    private val TIGHT_FRACTION = Regex("""(?<![\d.])(\d+)/(\d+)(?![\d.])""")

    /** [v] as n/d in lowest terms with d up to 1000, or null. */
    fun fraction(v: Double): String? {
        for (d in 2..1000) {
            val n = Math.rint(v * d)
            if (kotlin.math.abs(n / d - v) < 1e-9) return "${n.toLong()}/$d"
        }
        return null
    }

    class Parser(val s: String) {
        var i = 0
        fun parse(): Double { val v = sum(); ws(); if (i != s.length) throw IllegalArgumentException(); return v }
        private fun ws() { while (i < s.length && s[i] == ' ') i++ }
        private fun sum(): Double {
            var v = prod()
            while (true) { ws(); if (i < s.length && (s[i] == '+' || s[i] == '-')) { val op = s[i++]; val r = prod(); v = if (op == '+') v + r else v - r } else return v }
        }
        private fun prod(): Double {
            var v = pow()
            while (true) { ws(); if (i < s.length && (s[i] == '*' || s[i] == '/')) { val op = s[i++]; val r = pow(); v = if (op == '*') v * r else v / r } else return v }
        }
        private fun pow(): Double { val b = atom(); ws(); return if (i < s.length && s[i] == '^') { i++; Math.pow(b, pow()) } else b }
        private fun atom(): Double {
            ws()
            if (i < s.length && s[i] == '(') { i++; val v = sum(); ws(); if (i >= s.length || s[i] != ')') throw IllegalArgumentException(); i++; return v }
            if (i < s.length && s[i] == '-') { i++; return -atom() }
            val st = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            return s.substring(st, i).toDouble()
        }
    }
}
