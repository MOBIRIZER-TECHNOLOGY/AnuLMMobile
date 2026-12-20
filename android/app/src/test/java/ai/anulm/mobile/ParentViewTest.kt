package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParentViewTest {
    @Test fun gateIsAHardTimesTable() {
        for (seed in 0L..50L) {
            val g = ParentView.Gate.of(seed)
            assertTrue(g.a in 12..19 && g.b in 12..19)
            assertTrue(g.ok(" ${g.a * g.b} "))
            assertFalse(g.ok("${g.a * g.b + 1}"))
            assertFalse(g.ok(""))
        }
    }

    @Test fun skillsToLookAtComeFirst() {
        var weak = Mastery.Skill(); repeat(3) { weak = Mastery.update(weak, false) }
        var strong = Mastery.Skill(); repeat(6) { strong = Mastery.update(strong, true) }
        val learning = Mastery.update(Mastery.Skill(), true)
        val names = mapOf("m:a" to ("गणित" to "भिन्न"), "m:b" to ("गणित" to "गुणा"))
        val rows = ParentView.skills(mapOf("m:a" to strong, "m:b" to weak, "gone:x" to learning)) { names[it] }
        assertEquals(listOf(Mastery.Level.WEAK, Mastery.Level.LEARNING, Mastery.Level.STRONG), rows.map { it.level })
        assertEquals("गुणा", rows[0].name)
        // a skill whose pack is gone can still be seen and removed
        assertEquals("gone" to "x", rows[1].group to rows[1].name)
        assertEquals(1, ParentView.counts(rows)[Mastery.Level.STRONG])
    }

    @Test fun levelReadsForAPerson() {
        assertNull(ParentView.level(null, 6, true))
        assertEquals(3, ParentView.levelNo("3|गुणा|multiplication"))
        assertNull(ParentView.level("x|y|z", 6, true))
        assertEquals("गणित कक्षा 3 जैसा (कक्षा 6 से 3 नीचे)। पहले: गुणा", ParentView.level("3|गुणा|multiplication", 6, true))
        assertEquals("Maths like class 3 (3 below class 6). First: multiplication", ParentView.level("3|गुणा|multiplication", 6, false))
        assertEquals("गणित कक्षा 6 जैसा (अपनी कक्षा के बराबर)", ParentView.level("6||", 6, true))
    }

    @Test fun factKindsAndNotes() {
        assertEquals(ParentView.FactKind.PLAN, ParentView.kindOf(mapOf("type" to "plan", "key" to "plan")))
        assertEquals(ParentView.FactKind.PARENT, ParentView.kindOf(mapOf("type" to "parent")))
        assertEquals(ParentView.FactKind.CHILD, ParentView.kindOf(emptyMap()))
        assertEquals("गुणा में मदद चाहिए", ParentView.note("  गुणा   में\nमदद चाहिए "))
        assertNull(ParentView.note(" a "))
        assertEquals(ParentView.NOTE_MAX, ParentView.note("x".repeat(500))!!.length)
    }

    @Test fun sizes() {
        assertEquals("484 MB", ParentView.size(484L shl 20))
        assertEquals("3.2 MB", ParentView.size((3.2 * 1048576).toLong()))
        assertEquals("12 KB", ParentView.size(12 * 1024L))
    }
}
