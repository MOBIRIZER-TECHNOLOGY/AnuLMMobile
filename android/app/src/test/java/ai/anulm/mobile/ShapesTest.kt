package ai.anulm.mobile

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShapesTest {
    private fun value(t: String) = t.split('/').map { it.toInt() }.let { if (it.size == 2) it[0].toDouble() / it[1] else it[0].toDouble() }

    @Test fun everyQuestionHasOneRightAnswer() {
        for (s in Shapes.STEPS) for (seed in 0 until 300) for (lang in listOf("hi", "en")) {
            val round = Shapes.round(s, Random(seed), lang)
            assertEquals(Shapes.ROUND, round.map { it.item.id }.toSet().size)
            for (t in round) { val i = t.item; val q = "${i.q} ${i.options}"
                assertEquals(q, 3, i.options.toSet().size); assertTrue(q, i.answer in i.options)
                if (i.options.all { it[0].isDigit() }) assertEquals(q, 3, i.options.map(::value).toSet().size)
                if (lang == "hi") assertTrue(q, (i.q + t.why + i.options + t.look?.words(lang).orEmpty()).none { it in 'a'..'z' }) else assertTrue(q, (i.q + t.why + i.options + t.look?.words(lang).orEmpty()).none { it in 'ऀ'..'ॿ' })
            }
        }
    }

    @Test fun theAnswerIsWhatIsDrawn() {
        for (s in Shapes.STEPS) for (seed in 0 until 300) for (t in Shapes.round(s, Random(seed), "en")) { val a = t.item.answer
            when (val l = t.look) {
                is Shapes.Figure -> if (s.id == "name") assertEquals(l.shape.en, a) else assertEquals("${l.shape.sides}", a)
                is Shapes.Part -> assertEquals("${if ("not" in t.item.q) l.of - l.coloured else l.coloured}/${l.of}", a)
                is Shapes.Grid -> assertEquals("${if ("around" in t.item.q) 2 * (l.long + l.wide) else l.long * l.wide}", a)
                null -> if (s.id == "count") assertEquals(Shapes.Shape.entries.first { it.en == a }.sides, t.item.q.filter { it.isDigit() }.toInt())
                    else { val (x, y) = Regex("\\d+").findAll(t.item.q).map { it.value.toInt() }.toList(); assertEquals("${if ("wire" in t.item.q) 2 * (x + y) else x * y}", a) }
            } }
    }

    @Test fun aSquareIsNeverAskedAgainstARectangle() {
        for (f in Shapes.Shape.entries) { assertFalse(f in f.unlike); assertEquals(2, f.unlike.toSet().size) }
        assertFalse(Shapes.Shape.RECTANGLE in Shapes.Shape.SQUARE.unlike || Shapes.Shape.RHOMBUS in Shapes.Shape.SQUARE.unlike)
    }

    @Test fun theSameRoundInBothLanguages() {
        for (s in Shapes.STEPS) assertEquals(Shapes.round(s, Random(5), "hi").map { it.item.id }, Shapes.round(s, Random(5), "en").map { it.item.id })
    }
}
