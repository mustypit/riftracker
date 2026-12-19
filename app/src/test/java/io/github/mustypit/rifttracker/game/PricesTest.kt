package io.github.mustypit.rifttracker.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PricesTest {
    private val sample = javaClass.getResource("/openrift/price_history_sample.json")!!.readText()

    @Test
    fun readsCardmarketHistoryAndLink() {
        val h = PriceHistory.parse(sample)!!
        assertEquals(150, h.points.size)
        assertEquals("https://www.cardmarket.com/en/Riftbound/Products?idProduct=867530&language=2", h.url)
        assertEquals("oldest first", h.points.map { it.date }.sorted(), h.points.map { it.date })
        assertEquals(PricePoint("2026-12-18", 8400), h.points.last())
        assertTrue(h.points.all { it.cents > 0 })
        // A day without a lowest listing falls back to the market price.
        val day = PriceHistory.parse("""{"cardmarket":{"snapshots":[{"date":"2026-01-01","market":900,"low":null}]}}""")!!
        assertEquals(listOf(PricePoint("2026-01-01", 900)), day.points)
    }

    @Test
    fun rangesCountBackFromTheNewestDay() {
        val h = PriceHistory.parse(sample)!!
        assertEquals(7, h.within(PriceRange.WEEK).size)
        val month = h.within(PriceRange.MONTH)
        assertEquals(30, month.size)
        assertEquals("2026-11-19", month.first().date)
        assertEquals(90, h.within(PriceRange.QUARTER).size)
        assertEquals(150, h.within(PriceRange.ALL).size)
        assertEquals(470 to 6, PriceHistory.change(month))
        assertNull("one day is no change", PriceHistory.change(month.takeLast(1)))
        assertEquals(-100 to null, PriceHistory.change(listOf(PricePoint("2026-01-01", 0), PricePoint("2026-01-02", -100))))
    }

    @Test
    fun badAnswersAreIgnored() {
        assertNull(PriceHistory.parse("not json"))
        assertNull(PriceHistory.parse("""{"tcgplayer":{}}"""))
        val h = PriceHistory.parse("""{"cardmarket":{"url":"http://insecure","snapshots":[{"date":"bad","low":5},{"date":"2026-01-02","low":null,"market":null},{"date":"2026-01-01","low":7}]}}""")!!
        assertNull("only https links", h.url)
        assertEquals(listOf(PricePoint("2026-01-01", 7)), h.points)
    }
}
