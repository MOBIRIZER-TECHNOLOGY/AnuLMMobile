package ai.anulm.mobile

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * "मेरी डायरी": one page a day that the child writes (Pawan, 19 Dec: "a daily diary", on the phone, offline).
 * How the day felt, what I learned, what was hard, what I will do tomorrow; each part may stay empty. Writing down
 * what was learned is itself retrieval practice, and "what was hard" tells the child (and अनु later) where to go back.
 *
 * Private to the child: it lives in the app's own files (diary.json) and is not shown on the parents' page, which
 * only counts the days written. It is not the study log on "मुझे क्या याद है" (StudyMemory), which the app writes.
 * Plain functions over [Page]s, tested on the PC; [DiaryStore] reads and writes.
 */
object Diary {
    const val MAX_LEN = 1000

    /** The moods, happiest first: emoji with its English and Hindi word (the word is what TalkBack reads). */
    val MOODS = listOf(
        Triple("😄", "Great", "बहुत अच्छा"),
        Triple("🙂", "Good", "अच्छा"),
        Triple("😐", "Okay", "ठीक-ठाक"),
        Triple("😕", "Not great", "कुछ खास नहीं"),
        Triple("😢", "Sad", "उदास"),
    )

    /** One day's page; [mood] is an index into [MOODS], or -1 when not picked. */
    data class Page(val day: Long, val mood: Int = -1, val learned: String = "", val hard: String = "", val next: String = "",
                    val at: Long = 0) {
        val empty get() = mood !in MOODS.indices && learned.isBlank() && hard.isBlank() && next.isBlank()
    }

    /** Sentence starters per part, so a child who finds a blank page hard has a way in (tap one, finish it). */
    fun starters(part: String, lang: String): List<String> = when (part) {
        LEARNED -> listOf(tr(lang, "Today I learned that ", "आज मैंने सीखा कि "), tr(lang, "I liked ", "मुझे अच्छा लगा "),
            tr(lang, "Something new: ", "एक नई बात: "))
        HARD -> listOf(tr(lang, "I did not understand ", "मुझे समझ नहीं आया "), tr(lang, "I need help with ", "मुझे इसमें मदद चाहिए: "))
        else -> listOf(tr(lang, "Tomorrow I will read ", "कल मैं पढ़ूँगा "), tr(lang, "Tomorrow I will practise ", "कल मैं अभ्यास करूँगा "))
    }
    const val LEARNED = "learned"; const val HARD = "hard"; const val NEXT = "next"

    /** Saves the day's page in place of that day's old one; an empty page removes it. Text is trimmed and kept to
     *  [MAX_LEN] letters. */
    fun put(pages: List<Page>, page: Page): List<Page> {
        val p = page.copy(learned = clean(page.learned), hard = clean(page.hard), next = clean(page.next),
            mood = if (page.mood in MOODS.indices) page.mood else -1)
        val rest = pages.filter { it.day != p.day }
        return if (p.empty) rest else rest + p
    }

    fun remove(pages: List<Page>, day: Long): List<Page> = pages.filter { it.day != day }

    /** Newest day first. */
    fun view(pages: List<Page>): List<Page> = pages.sortedByDescending { it.day }

    /** Days with a page among the [days] days ending [today] (the parents' page shows this count, not the words). */
    fun daysWritten(pages: List<Page>, today: Long, days: Int = 7): Int = pages.count { it.day in (today - days + 1)..today }

    private fun clean(s: String) = s.trim().take(MAX_LEN)

    fun parse(json: String): List<Page> = try {
        val a = JSONArray(json)
        List(a.length()) { a.getJSONObject(it) }.map { o ->
            Page(o.getLong("day"), o.optInt("mood", -1), o.optString("learned"), o.optString("hard"), o.optString("next"), o.optLong("at"))
        }
    } catch (_: Exception) { emptyList() }

    fun write(pages: List<Page>): String = JSONArray().apply {
        pages.forEach { p -> put(JSONObject().put("day", p.day).put("mood", p.mood).put("learned", p.learned).put("hard", p.hard)
            .put("next", p.next).put("at", p.at)) }
    }.toString()
}

/** Reads and writes the diary (files/diary.json, atomic like TodoStore). */
class DiaryStore(dir: File) {
    private val f = File(dir, "diary.json")
    @Synchronized fun all(): List<Diary.Page> = if (f.exists()) Diary.parse(f.readText()) else emptyList()
    @Synchronized fun update(change: (List<Diary.Page>) -> List<Diary.Page>): List<Diary.Page> = change(all()).also { save(it) }
    @Synchronized fun clear() { f.delete() }
    private fun save(pages: List<Diary.Page>) {
        val tmp = File(f.parentFile, "diary.json.tmp")
        tmp.writeText(Diary.write(pages))
        tmp.renameTo(f)
    }
}
