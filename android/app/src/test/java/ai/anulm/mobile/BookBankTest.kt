package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Every row of every pack the app ships: the data is whole, and a bank question asked as written comes back with its own answer through the
 *  book path of Assistant.lookUp with no vectors and no model (chapter row, then the closest bank question). 21 Dec 2026: 4410 of 4416. */
class BookBankTest {
    private val packs = File("src/main/assets/packs").listFiles { f -> f.name.endsWith(".pack") }!!.sortedBy { it.name }
        .map { f -> f.inputStream().use { StudyPack.read(it) } }
    /** Letters, digits and Hindi vowel signs (without them बकरा and बकरी are one word). */
    private fun norm(s: String) = s.lowercase().filter {
        it.isLetterOrDigit() || Character.getType(it).let { t -> t == Character.NON_SPACING_MARK.toInt() || t == Character.COMBINING_SPACING_MARK.toInt() }
    }

    @Test fun theDataIsWhole() {
        val bad = ArrayList<String>()
        for (p in packs) {
            for (r in p.bank) {
                if (r.question.isBlank() || r.answer.isBlank()) bad += "${r.id}: blank"
                if (r.lang !in setOf("hi", "en")) bad += "${r.id}: lang ${r.lang}"
                if ('\uFFFD' in r.question + r.answer) bad += "${r.id}: broken text"
            }
            for (s in p.learn) {
                if (s.q.isBlank()) bad += "${s.id}: blank step"
                if (s.type == "mcq") {
                    if (s.options.size < 2) bad += "${s.id}: under 2 options"
                    if (norm(s.answer) !in s.options.map(::norm)) bad += "${s.id}: answer not an option"
                    if (s.options.map(::norm).toSet().size != s.options.size) bad += "${s.id}: options repeat"
                } else if (s.answer.isBlank() && s.accept.isEmpty()) bad += "${s.id}: no answer"
            }
            for (q in p.questions) if (q.question.isBlank() || (q.answers.isEmpty() && q.answerText.isBlank() && q.points.isEmpty())) bad += "${q.id}: no answer key"
            for (c in p.chunks) if (c.text.isBlank()) bad += "${c.id}: blank passage"
        }
        assertEquals(bad.take(10).joinToString("\n"), 0, bad.size)
    }

    @Test fun aBankQuestionAskedAsWrittenGetsItsOwnAnswer() {
        var own = 0; var total = 0
        val miss = ArrayList<String>()
        for ((_, ps) in packs.groupBy { it.id.substringBefore('_') }) {
            val search = BookSearch(ps)
            for (p in ps) for (r in p.bank) {
                total++
                val asked = search.asked(r.question.trim())
                val hit = ps.firstNotNullOfOrNull { x -> x.chapter(asked).firstOrNull()?.let { x to it } }
                    ?.let { (x, ch) -> AnswerBank.forChapter(asked, r.lang, x.bank, ch.chapterNo, ch.chapter) }
                    ?: ps.mapNotNull { x -> AnswerBank.best(asked, r.lang, x.bank) }.maxByOrNull { it.score }
                if (hit != null && (hit.qa === r || norm(hit.qa.answer) == norm(r.answer))) own++ else miss += "${r.id} ${r.question} -> ${hit?.qa?.id}"
            }
        }
        // Known: "'its' and 'it's'" finds 'their/there' (quoted function words are dropped); "−3 °C का क्या अर्थ है?" finds nothing;
        // near-twin questions in two chapters or two subjects.
        assertTrue("$own of $total\n" + miss.joinToString("\n"), own >= 4410)
    }
}
