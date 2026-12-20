package ai.anulm.mobile

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShopTest {
    private fun buy(price: Int, note: Int) = Shop.round(5, Random(1)).first().let { Shop.Buy(it.goods, price, note) }

    @Test fun aRoundFitsTheClassAndItsChangeCanBeCounted() {
        for (c in listOf(2, 3, 4, 8)) repeat(100) { seed -> val r = Random(seed); val b = Shop.round(c, r)
            assertEquals(Shop.PAYS + Shop.CHANGES, b.size); assertEquals(b.size, b.map { it.goods.emoji }.toSet().size); assertEquals(b.size, b.map { it.price }.toSet().size)
            assertTrue(b.all { it.price in 6 until (if (c <= 3) 50 else 200) && it.note > it.price && it.price in it.goods.cost })
            for (x in b) { val q = Shop.change(x, r); assertEquals("₹${x.note - x.price}", q.answer); assertEquals("${x.note}-${x.price} ${q.options}", 3, q.options.toSet().size)
                assertTrue(q.answer in q.options && q.options.all { it.drop(1).toInt() > 0 }) } }
    }

    @Test fun theShopkeeperSaysWhatIsOff() {
        assertNull(Shop.off(37, 37, true)); assertEquals("अभी 7 रुपये कम हैं।", Shop.off(37, 30, true)); assertEquals("3 रुपये ज़्यादा हो गए।", Shop.off(37, 40, true))
    }

    @Test fun theChangeIsCountedUp() {
        assertEquals("37 में 3 जोड़ो तो 40, फिर 10 जोड़ो तो 50। वापस 13 रुपये।", Shop.why(buy(37, 50), true))
        assertEquals("16 में 4 जोड़ो तो 20। वापस 4 रुपये।", Shop.why(buy(16, 20), true))
    }

    @Test fun theChangeCanBeSaid() {
        val q = Shop.change(buy(37, 50), Random(2))
        for (s in listOf("तेरह", "तेरह रुपये", "13 रुपये", "thirteen rupees")) assertEquals(s, "₹13", Shop.heard(q, s))
        // what the app's ear wrote for अनु's voice (20 Dec 2026)
        assertEquals("₹34", Shop.heard(q.copy(options = listOf("₹34", "₹44", "₹32"), answer = "₹34"), "चौतीस रुपएे वापस मिलेंगे"))
        assertEquals("₹58", Shop.heard(q.copy(options = listOf("₹48", "₹58", "₹59"), answer = "₹58"), "अठावन रूपए वापस मिलेंगे"))
    }
}
