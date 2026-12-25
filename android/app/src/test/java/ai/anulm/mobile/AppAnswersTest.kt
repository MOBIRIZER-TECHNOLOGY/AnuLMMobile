package ai.anulm.mobile

import ai.anulm.sdk.AnuLMEngine
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The app's own answer path (Assistant.answer, as the kid chat asks: class 6 packs) with no model: the engine is made without its
 * constructor, so a step that needs the model throws and is counted as "model" instead of an answer. What the books, the bank and the
 * sums in code answer here is what the phone answers (OPPO, 22 Dec 2026: the same 14 misses). Three sets:
 *  - e2e: android/tools/e2e/questions.jsonl, parts book, held, sum, fresh and story (marked as run.py marks them)
 *  - pc: the PC's 160 (rag_eval.jsonl: 80 the books answer, 80 they do not), with its query vectors (meaning search on) and without
 *  - heard: the spoken questions as the app's ear wrote them (voiceq.py, Mac voices, 22 Dec 2026)
 * Writes build/app_answers.md. The floors are the numbers of the last kept change: a change may not lower any of them.
 */
class AppAnswersTest {
    private val packs = File("src/main/assets/packs").listFiles { f -> f.name.endsWith(".pack") }!!.sortedBy { it.name }
        .map { f -> f.inputStream().use { StudyPack.read(it) } }

    private fun assistant(): Assistant {
        val uc = Class.forName("sun.misc.Unsafe")
        val unsafe = uc.getDeclaredField("theUnsafe").apply { isAccessible = true }.get(null)
        val engine = uc.getMethod("allocateInstance", Class::class.java).invoke(unsafe, AnuLMEngine::class.java) as AnuLMEngine
        val a = Assistant(engine, Knowledge(File("src/main/assets/knowledge.json").readText()),
            mapOf("en" to "Question: {q}\nAnswer:", "hi" to "प्रश्न: {q}\nउत्तर:"), toolCalls = true, multiStep = true)
        a.packs = packs
        a.allow = packs.map { it.id }.filter { it.startsWith("class6_") }.toSet()
        a.commonWords = WordList.fromTokenizer(File("../anulm-sdk/src/main/assets/tokenizer.json").readText())
        return a
    }

    /** Route ("read", "calc", "note", "card", "near", "notinbook", "model") and the text shown. */
    private fun ask(a: Assistant, q: String, heard: Boolean = false): Pair<String, String> = try {
        val r = a.answer(q, heard = heard)
        val route = when {
            r.notInBook -> "notinbook"
            r.kind == Assistant.Kind.READ && (r.text.startsWith(Assistant.NEAR_HI) || r.text.startsWith(Assistant.NEAR_EN)) -> "near"
            else -> r.kind.name.lowercase()
        }
        route to r.text
    } catch (e: Throwable) { "model" to "" }

    private fun JSONObject.rx(k: String) = optJSONArray(k)?.let { a -> (0 until a.length()).map { Regex(a.getString(it)) } } ?: emptyList()

    class E2e(val part: String, val right: Int, val model: Int, val n: Int)

    private fun e2e(a: Assistant, out: StringBuilder): Map<String, E2e> {
        val rows = File("../tools/e2e/questions.jsonl").readLines().filter { it.isNotBlank() }.map { JSONObject(it) }
            .filter { it.getString("part") in setOf("book", "held", "sum", "fresh", "story") }
        val res = rows.map { r ->
            val (route, text) = ask(a, r.getString("q"))
            val ok = route != "model" && if (r.getString("part") == "sum")
                Regex("""\d+(?:\.\d+)?""").findAll(text.replace(",", "")).lastOrNull()?.value?.toDouble() == r.getDouble("number")
            else r.rx("all").all { it.containsMatchIn(text) } && r.rx("none").none { it.containsMatchIn(text) }
            Triple(r, route, ok)
        }
        out.append("\n## e2e (no model)\n\n| id | route | right | answer |\n|---|---|---|---|\n")
        res.filter { !it.third }.forEach { (r, route, _) -> out.append("| ${r.getString("id")} | $route | no | |\n") }
        return res.groupBy { it.first.getString("part") }.mapValues { (p, v) -> E2e(p, v.count { it.third }, v.count { it.second == "model" }, v.size) }
    }

    class Pc(val coveredRight: Int, val coveredModel: Int, val notCoveredClaimed: Int, val notCoveredModel: Int, val notCoveredHonest: Int)

    private fun pc(a: Assistant, vectors: Boolean, out: StringBuilder): Pc {
        val rows = File("src/test/resources/rag_eval.jsonl").readLines().filter { it.isNotBlank() }.map { JSONObject(it) }
        val vecs = VecMath.readF16(File("src/test/resources/rag_eval_vecs.f16").readBytes(), rows.size, 256)
        val byText = HashMap<String, FloatArray>()
        // the vector of the child's words stands for that of the same question in the books' words (BookSearch.bookWay); the phone makes its own
        val bs = BookSearch(packs.filter { it.id.startsWith("class6_") })
        rows.forEachIndexed { i, r -> vecs.copyOfRange(i * 256, (i + 1) * 256).let { v ->
            for (t in listOf(r.getString("q"), r.getString("asked"))) { byText[t] = v; byText[bs.bookWay(t)] = v; byText[bs.bookWay(bs.asked(t))] = v } } }
        a.vecFor = if (vectors) { q -> byText[q] } else null
        var cr = 0; var cm = 0; var nc = 0; var nm = 0; var nh = 0
        out.append("\n## PC 160, vectors ${if (vectors) "on" else "off"}: not right\n\n| q | route | |\n|---|---|---|\n")
        for (r in rows) {
            val (route, text) = ask(a, r.getString("q"))
            val covered = r.getJSONArray("gold").length() > 0
            if (covered) {
                val ok = route in setOf("read", "calc") && Regex(r.getString("must"), RegexOption.IGNORE_CASE).containsMatchIn(text)
                if (ok) cr++ else out.append("| ${r.getString("q")} | $route | covered |\n")
                if (route == "model") cm++
            } else when (route) {
                "model" -> { nm++; out.append("| ${r.getString("q")} | model | not covered: guessed |\n") }
                "near", "notinbook", "note" -> nh++
                else -> { nc++; out.append("| ${r.getString("q")} | $route | not covered: shown as the book's answer |\n") }
            }
        }
        a.vecFor = null
        return Pc(cr, cm, nc, nm, nh)
    }

    private fun askAgain(t: String) = "फिर से बोलो" in t || "say it again" in t.lowercase() || "यह मुझे नहीं पता" in t || "I don't know" in t ||
        t == Assistant.NOISY_HI || t == Assistant.NOISY_EN

    class Heard(val right: Int, val honest: Int, val wrong: Int, val model: Int, val n: Int)

    /** The spoken questions as heard: right (marked as typed), honest (asks again, says it does not know or not in the book), wrong. */
    private fun heard(a: Assistant, out: StringBuilder): Heard {
        val want = File("../tools/e2e/questions.jsonl").readLines().filter { it.isNotBlank() }.map { JSONObject(it) }.associateBy { it.getString("id") }
        val rows = File("src/test/resources/heard_voiceq_2026-12-22.jsonl").readLines().filter { it.isNotBlank() }.map { JSONObject(it) }
        var right = 0; var honest = 0; var wrong = 0; var model = 0
        out.append("\n## Heard (no model)\n\n| id | heard | route | |\n|---|---|---|---|\n")
        for (h in rows) {
            val r = want.getValue(h.getString("id"))
            val (route, text) = ask(a, h.getString("heard"), heard = true)
            val ok = route != "model" && if (r.getString("part") == "sum")
                Regex("""\d+(?:\.\d+)?""").findAll(text.replace(",", "")).lastOrNull()?.value?.toDouble() == r.getDouble("number")
            else r.rx("all").all { it.containsMatchIn(text) } && r.rx("none").none { it.containsMatchIn(text) }
            // nothing heard: the chat sends nothing (ChatViewModel.ask), so nothing wrong is said
            val isHonest = !ok && (h.getString("heard").isBlank() || route != "model" && (route in setOf("notinbook", "near") || askAgain(text) || text.isBlank()))
            when { ok -> right++; isHonest -> honest++; route == "model" -> model++; else -> wrong++ }
            if (!ok) out.append("| ${h.getString("id")} | ${h.getString("heard")} | $route | ${if (isHonest) "honest" else if (route == "model") "model" else "WRONG"} |\n")
        }
        return Heard(right, honest, wrong, model, rows.size)
    }

    /** Correct text sent as if heard: every "say it again" here is one a child would get for no reason. */
    private fun askedAgainForNothing(a: Assistant, out: StringBuilder): Int {
        val qs = File("../tools/e2e/questions.jsonl").readLines().filter { it.isNotBlank() }.map { JSONObject(it) }.map { it.getString("q") } +
            File("src/test/resources/rag_eval.jsonl").readLines().filter { it.isNotBlank() }.map { JSONObject(it).getString("q") }
        val hit = qs.filter { q -> ask(a, q, heard = true).second.let(::askAgain) && ask(a, q, heard = false).second.let { !askAgain(it) } }
        out.append("\n## Typed questions asked again as if heard\n\n").append(hit.joinToString("\n") { "- $it" }).append("\n")
        return hit.size
    }

    /** Book only, the app's default from 22 Dec 2026: what the books do not have, the model does not guess. Every question that
     *  went to the model's own answer is asked again in book only; it may get a checked card or "not in the book: which chapter?",
     *  or stay with the model only as a word problem (the model picks the sum, the calculator works it out). */
    @Test fun bookOnlyNeverGuesses() {
        val free = assistant(); val strict = assistant().apply { bookOnly = true }
        val e2e = File("../tools/e2e/questions.jsonl").readLines().filter { it.isNotBlank() }.map { JSONObject(it) }
            .filter { it.getString("part") in setOf("book", "held", "fresh", "sum", "story") }.map { it.getString("part") to it.getString("q") }
        val pcRows = File("src/test/resources/rag_eval.jsonl").readLines().filter { it.isNotBlank() }.map { JSONObject(it) }
            .map { (if (it.getJSONArray("gold").length() > 0) "pc covered" else "pc not covered") to it.getString("q") }
        val moved = (e2e + pcRows).mapNotNull { (part, q) ->
            if (ask(free, q).first != "model") null else Triple(part, q, ask(strict, q).first)
        }
        val out = StringBuilder("# Book only: where the model's own answers go (AppAnswersTest)\n\n| Set | To the model before | Not in the book | Card | Still the model (word problems) |\n|---|---|---|---|---|\n")
        moved.groupBy { it.first }.forEach { (part, ms) ->
            out.append("| $part | ${ms.size} | ${ms.count { it.third == "notinbook" }} | ${ms.count { it.third == "card" }} | ${ms.count { it.third == "model" }} |\n")
        }
        out.append("\n| Set | Question | Book only |\n|---|---|---|\n")
        moved.forEach { (part, q, r) -> out.append("| $part | $q | $r |\n") }
        File("build/book_only.md").writeText(out.toString())
        println(out.lines().take(10).joinToString("\n"))
        // the model never answers on its own in book only, but for a word problem it works out with the calculator
        val guessed = moved.filter { it.third == "model" && !CalcSteps.isWordProblem(HeardSum.digits(it.second)) }
        assertTrue(guessed.joinToString("\n"), guessed.isEmpty())
    }

    /** The small question after a book answer (FollowUp): on the saved questions, how many get one, and whether it is on the
     *  chapter the answer came from (the chapter number in the source id, "c6sci_hi_04_01", "sci6_hi_04_…", and the step's). */
    @Test fun theSmallQuestionIsOnTheAnswersChapter() {
        val a = assistant()
        val qs = File("../tools/e2e/questions.jsonl").readLines().filter { it.isNotBlank() }.map { JSONObject(it) }
            .filter { it.getString("part") in setOf("book", "held", "fresh") }.map { it.getString("q") }
        var read = 0; var asked = 0; var same = 0
        val out = StringBuilder("| question | answer from | small question |\n|---|---|---|\n")
        for (q in qs) {
            val r = try { a.answer(q) } catch (e: Exception) { continue }
            if (r.kind != Assistant.Kind.READ || r.notInBook) continue
            read++
            val src = r.source?.id.orEmpty()
            val step = FollowUp.forAnswer(packs, src, q, r.text, r.lang) ?: continue
            asked++
            val p = packs.first { pk -> pk.rows.any { it.id == src } }
            val ok = step in p.learn && p.rows.first { it.id == src }.chapterNo.let { it == 0 || it == step.chapterNo }
            if (ok) same++
            out.append("| $q | $src | ${if (ok) "" else "OTHER: "}${step.id} ${step.q} |\n")
        }
        File("build/follow_up.md").writeText("# The small question after a book answer\n\n$read book answers, $asked with a small question, $same of them on the answer's chapter\n\n$out")
        println("follow-up: $read book answers, $asked with a small question, $same on the answer's chapter")
        assertTrue("$same of $asked", asked >= read / 3 && same * 10 >= asked * 9)
    }

    @Test fun theAppsOwnPath() {
        val a = assistant()
        val detail = StringBuilder()
        val e = e2e(a, detail)
        val off = pc(a, false, detail)
        val on = pc(a, true, detail)
        val h = heard(a, detail)
        val again = askedAgainForNothing(a, detail)
        val head = StringBuilder("# The app's answers without the model (AppAnswersTest)\n\n| Set | Right | To the model |\n|---|---|---|\n")
        e.values.forEach { head.append("| e2e ${it.part} | ${it.right} of ${it.n} | ${it.model} |\n") }
        for ((name, p) in listOf("PC 160, words only" to off, "PC 160, meaning search" to on))
            head.append("| $name: covered | ${p.coveredRight} of 80 | ${p.coveredModel} |\n| $name: not covered, honest | ${p.notCoveredHonest} of 80 | ${p.notCoveredModel} guessed, ${p.notCoveredClaimed} shown as the book's |\n")
        head.append("| heard, Mac voices | ${h.right} of ${h.n} right, ${h.honest} honest, ${h.wrong} wrong | ${h.model} |\n")
        head.append("| typed questions (e2e and PC, 272) asked again as if heard | $again | |\n")
        File("build/app_answers.md").writeText(head.toString() + detail)
        println(head)
        // Floors: the numbers of the last kept change (22 Dec 2026). Raise them with each kept fix; never lower them.
        val m = head.toString()
        assertTrue(m, e.getValue("book").right >= 24 && e.getValue("held").right >= 41 && e.getValue("sum").right >= 5 && e.getValue("fresh").right >= 36)
        assertTrue(m, off.coveredRight >= 66 && on.coveredRight >= 69)
        assertTrue(m, off.notCoveredHonest >= 0 && on.notCoveredHonest >= 29 && off.notCoveredClaimed <= 30 && on.notCoveredClaimed <= 19)
        // 22 Dec: a misheard book word one letter off is fixed when the book is sure ("स्ट्रेिलिंग" → स्त्रीलिंग): one "say it again" became right
        assertTrue(m, h.right >= 18 && h.honest >= 5 && h.right + h.honest >= 23 && h.wrong <= 2 && again <= 1)
    }
}
