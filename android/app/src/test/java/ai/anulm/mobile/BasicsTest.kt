package ai.anulm.mobile

import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BasicsTest {
    private fun num(s: String): Double = if ('/' in s) s.split('/').let { it[0].toDouble() / it[1].toDouble() } else s.toDouble()

    /** The answer worked out again from the question's own words, not from the generator. */
    private fun solve(id: String, q: String): Double {
        val n = Regex("""\d+(?:[./]\d+)?""").findAll(q).map { num(it.value) }.toList()
        return when (id) {
            "place" -> if ("tens" in q) (n[0].toInt() / 10).toDouble() else n[0] % 10
            "add", "add_carry", "add_frac", "dec" -> n[0] + n[1]
            "sub", "sub_borrow" -> n[0] - n[1]
            "tables", "mul", "big_mul" -> n[0] * n[1]
            "div", "long_div" -> maxOf(n[0], n[1]) / minOf(n[0], n[1])
            "frac" -> maxOf(n[0], n[1])
            "lcm" -> generateSequence(1) { it + 1 }.first { it % n[0].toInt() == 0 && it % n[1].toInt() == 0 }.toDouble()
            "pct" -> n[0] * n[1] / 100
            else -> error(id)
        }
    }

    @Test fun everyQuestionIsRightWithThreeDifferentChoices() {
        val r = Random(7)
        for (s in Basics.SKILLS) repeat(800) { i ->
            val t = Basics.task(s, r, story = i % 2 == 1)
            assertEquals("${s.id} ${t.item.q}", solve(s.id, t.item.q), num(t.item.answer), 1e-9)
            assertEquals("${s.id} ${t.item.options}", 3, t.item.options.toSet().size)
            assertTrue(t.item.answer in t.item.options)
            val wrong = t.item.options.filter { it != t.item.answer && it != "=" }
            assertTrue("${s.id} ${t.item.q} $wrong", wrong.none { Math.abs(num(it) - num(t.item.answer)) < 1e-9 })
            assertTrue(t.steps.isNotEmpty() && t.steps.last().en.contains(t.item.answer))
            assertEquals(t.item.answer, LevelCheck.heard(t.item, t.item.answer))
        }
    }

    /** A wrong number in a worked step would teach it: every "a op b = c" in the steps is worked out again. */
    @Test fun theStepsAreRight() {
        val r = Random(11)
        val side = """\d+(?:[./]\d+)?(?: [+\-×÷] \d+(?:[./]\d+)?)*"""
        val eq = Regex("($side) = ($side)")
        fun value(t: String): Double {
            val p = t.split(' '); var v = num(p[0])
            for (i in 1 until p.size step 2) { val x = num(p[i + 1]); v = when (p[i]) { "+" -> v + x; "-" -> v - x; "×" -> v * x; else -> v / x } }
            return v
        }
        for (s in Basics.SKILLS) repeat(600) { i ->
            for (st in Basics.task(s, r, story = i % 2 == 1).steps) for (text in listOf(st.hi, st.en)) for (m in eq.findAll(text)) {
                assertEquals("${s.id}: $text", value(m.groupValues[1]), value(m.groupValues[2]), 1e-9)
            }
        }
    }

    /** The numbers of the story are those of the sum, in both languages, and the sum taken by mistake is a choice. */
    @Test fun storiesTellTheSameSum() {
        val r = Random(5); val num = Regex("""\d+(?:[./]\d+)?""")
        fun numbers(t: String) = num.findAll(t).map { it.value }.toList().sorted()
        val told = Basics.SKILLS.filter { s -> Basics.task(s, r, story = true).item.q.length > 30 }.map { it.id }
        assertEquals(listOf("add", "sub", "add_carry", "sub_borrow", "tables", "mul", "div", "big_mul", "long_div", "add_frac", "dec", "pct"), told)
        for (id in told) repeat(200) {
            val t = Basics.task(Basics.skill(id)!!, r, story = true); val n = numbers(t.item.q)
            assertEquals(2, n.size); assertEquals(n, numbers(t.item.qHi)); assertTrue('{' !in t.item.q + t.item.qHi + t.steps.joinToString { it.hi + it.en })
            assertTrue(t.item.qHi, t.item.qHi.none { it in 'A'..'Z' || it in 'a'..'z' })
            if (id.startsWith("sub")) assertTrue("${n[0].toInt() + n[1].toInt()}" in t.item.options)
        }
    }

    @Test fun skillsAreTheLevelChecks() {
        val items = LevelCheck.parse(File("src/main/assets/level_maths_v1.json").readText())
        assertEquals(items.map { Triple(it.level, it.skill, it.skillHi) }.distinct(), Basics.SKILLS.map { Triple(it.level, it.en, it.hi) })
    }

    /** Class 6, wrong at 24 × 3, then at 47 + 38, right at Class 2: carry is taught first, not multiplying. */
    @Test fun theEasiestSkillMissedComesFirst() {
        val items = LevelCheck.parse(File("src/main/assets/level_maths_v1.json").readText())
        var s = LevelCheck.start(6)
        while (true) { val q = LevelCheck.next(items, s) ?: break; s = LevelCheck.answer(s, q, if (q.level <= 2 || q.skill == "Taking away with borrowing") q.answer else "x") }
        val r = LevelCheck.result(items, s)
        assertEquals(2, r.level); assertEquals("हासिल वाला जोड़|Adding with carry", r.missedSkill)
        assertEquals("add_carry", Basics.path("${r.level}|${r.missedSkill}", 6).first().id)
    }

    @Test fun pathStartsAtTheSkillMissed() {
        assertEquals(listOf("sub_borrow", "add_carry", "tables", "mul", "div", "frac"), Basics.path("2|उधार वाला घटाना|Taking away with borrowing", 4).map { it.id })
        assertEquals("add_carry", Basics.path("2|गुणा|Multiplying", 6).first().id)   // a level saved before the easiest skill was kept
        assertEquals("place", Basics.path("1||", 6).first().id)
        assertTrue(Basics.path("6||", 6).isEmpty())
        assertTrue(Basics.path(null, 6).isEmpty())
    }
}
