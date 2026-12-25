package io.github.mustypit.rifttracker.game

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CollectionTest {
    private fun printing(code: String, id: String? = "id-$code") = Printing(code, set = "Origins", imageId = "img-$code", id = id)
    private val jinx = Card("jinx", "Jinx", "unit", set = "Origins", printings = listOf(printing("OGN-001"), printing("OGN-001a")))
    private val vi = Card("vi", "Vi", "unit", set = "Origins", printings = listOf(printing("OGN-002", id = null)))

    @After fun reset() { Prices.byPrinting = emptyMap(); Cards.resetForTests() }

    @Test
    fun countsPerPrintingAndPerCard() {
        val c = Collection(listOf(Owned(jinx, jinx.printings[1], 3), Owned(vi, vi.printings[0], 1)))
        assertEquals(0, c.count(jinx.printings[0])); assertEquals(3, c.count(jinx.printings[1])); assertEquals(3, c.count(jinx))
        assertEquals("without an OpenRift id, the code is the key", 1, c.count(vi.printings[0]))
        assertEquals(4, c.copies)
        assertEquals("the owned printing is the one shown", "OGN-001a", c.shown(jinx)!!.code)
    }

    @Test
    fun valueCountsEveryPricedCopy() {
        val c = Collection(listOf(Owned(jinx, jinx.printings[1], 3), Owned(vi, vi.printings[0], 1)))
        assertNull(c.value())
        Prices.byPrinting = mapOf("id-OGN-001a" to CardPrice(250), "id-OGN-001" to CardPrice(9900))
        assertEquals(7.5, c.value()!!, 0.001)
    }

    @Test
    fun progressPerSet() {
        Cards.install("""[{"slug":"jinx","name":"Jinx","type":"unit","set":"Origins"},{"slug":"vi","name":"Vi","type":"unit","set":"Origins"},{"slug":"zed","name":"Zed","type":"unit","set":"Radiance"}]""")
        assertEquals(listOf(SetProgress("Radiance", 0, 1), SetProgress("Origins", 1, 2)), Collection(listOf(Owned(jinx, jinx.printings[0], 2))).progress())
    }

    @Test
    fun aCardIsScannedOnceUntilItLeaves() {
        val w = ScanWatch()
        fun see(vararg cards: String?) = cards.mapNotNull { w.see(it) }
        assertEquals("one frame isn't enough", emptyList<String>(), see("a"))
        assertEquals(listOf("a"), see("a"))
        assertEquals("held still, with a frame or two missed", emptyList<String>(), see("a", "a", null, null, "a", null, "a"))
        assertEquals("the next card needs no gap", listOf("b"), see("b", "b", "b"))
        assertEquals("a second copy, after the first is taken away", listOf("b"), see(null, null, null, "b", "b"))
        assertEquals("cards flickering by aren't scanned", emptyList<String>(), see("c", "d", "c", "d"))
    }

    @Test
    fun scannedListCountsCorrectsAndSwitchesPrintings() {
        val (normal, alt) = jinx.printings
        var l = ScanList().add(jinx, normal).add(vi, vi.printings[0]).add(jinx, normal)
        assertEquals(listOf("Jinx" to 2, "Vi" to 1), l.rows.map { it.card.name to it.count })
        l = l.switch(normal, alt)
        assertEquals("OGN-001a", l.rows[0].printing.code)
        l = l.add(jinx, normal).switch(normal, alt)
        assertEquals("joins the row that was there", listOf(3, 1), l.rows.map { it.count })
        l = l.change(vi.printings[0], -1)
        assertEquals(listOf("Jinx"), l.rows.map { it.card.name })
        assertEquals(listOf(Owned("id-OGN-001a", "jinx", "OGN-001a", 3)), l.toOwned())
    }
}
