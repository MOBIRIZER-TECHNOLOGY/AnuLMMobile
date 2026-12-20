package ai.anulm.mobile

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MissedQuestionsTest {
    private val packs = File("src/main/assets/packs").listFiles { f -> f.name.startsWith("class6_") && f.name.endsWith(".pack") }!!.sortedBy { it.name }.map { f -> f.inputStream().use { StudyPack.read(it) } }
    private fun pack(id: String) = packs.firstOrNull { it.id == id }

    @Test fun everyPracticeQuestionIsFoundAgain() {
        for (p in packs) for (l in listOf("hi", "en")) for (ch in ChapterInfo.of(p)) {
            val set = Practice.fromChapter(p, ch.no, l); val refs = set.map { MissedQuestions.ref(p.id, ch.no, l, it) }
            val kv = MapKeyValue(); MissedQuestions.Store(kv).mark(refs.associateWith { false }); assertEquals(refs, MissedQuestions.Store(kv).all)
            val r = MissedQuestions.round(refs, ::pack)
            assertEquals("${p.id} ${ch.no} $l", set.take(MissedQuestions.ROUND).map { Triple(it.q, it.options, it.answer) }, r.qs.map { Triple(it.q, it.options, it.answer) }); assertTrue(r.gone.isEmpty())
            for (q in r.qs) assertEquals(refs[q.no - 1], r.from[q.no])
        }
    }

    @Test fun oneLeavesWhenItIsRightButNotOnARetry() {
        fun ref(q: String) = MissedQuestions.Ref("class6_maths", 1, "hi", q)
        val s = MissedQuestions.Store(MapKeyValue()); val a = ref("a"); val b = ref("b")
        s.mark(mapOf(a to false, b to false, ref("c") to true)); assertEquals(listOf(a, b), s.all)
        s.mark(mapOf(a to true, b to false), retry = true); assertEquals(listOf(a, b), s.all)
        s.mark(mapOf(a to true)); assertEquals(listOf(b), s.all)
        s.mark((1..80).associate { ref("$it") to false }); assertEquals(60, s.all.size)
    }

    @Test fun aQuestionThatLeftTheBookIsForgotten() {
        val old = MissedQuestions.Ref(packs[0].id, 1, "hi", "यह सवाल अब नहीं है?"); val other = MissedQuestions.Ref("class9_maths", 1, "hi", "x")
        val r = MissedQuestions.round(listOf(old, other), ::pack); assertEquals(listOf(old), r.gone); assertTrue(r.qs.isEmpty())
        val s = MissedQuestions.Store(MapKeyValue()); s.mark(mapOf(old to false, other to false)); s.forget(r.gone); assertEquals(listOf(other), s.all)
    }
}
