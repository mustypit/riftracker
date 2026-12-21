package io.github.mustypit.rifttracker.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GoldfishTest {
    private val deck = Deck(
        name = "d", legend = "legend", champion = "champ",
        main = mapOf("champ" to 3, "a" to 3, "b" to 3, "c" to 3) + (1..28).associate { "x$it" to 1 },
    )
    private val runes = List(6) { "fury-rune" } + List(6) { "calm-rune" }
    private fun game(seed: Int = 1): Goldfish {
        val h = SampleHand.deal(deck, Random(seed)).mulligan()
        return Goldfish.start(deck, h, runes, Random(seed))
    }

    @Test
    fun startsFromTheKeptHandWithLegendAndChampionInBaseAndTwoRunes() {
        val h = SampleHand.deal(deck, Random(3)).let { it.toggle(it.hand[0]).mulligan() }
        val g = Goldfish.start(deck, h, runes, Random(3))
        assertEquals(h.hand, g.of(Zone.HAND))
        assertEquals(h.deck, g.of(Zone.DECK))
        assertEquals(listOf("legend", "champ"), g.of(Zone.BASE).map(g::slug))
        assertEquals(2, g.pool.size)
        assertEquals(10, g.runeDeck.size)
        assertEquals((0 until 12).toSet(), (g.pool + g.runeDeck).toSet())
        assertEquals(1, g.turn)
        assertEquals(listOf(null, null), g.fields)
        // Every card is somewhere, once.
        assertEquals(g.cards.indices.toList(), g.zones.values.flatten().sorted())
    }

    @Test
    fun cardsMoveAnywhereAndOnlyOnce() {
        var g = game()
        val c = g.of(Zone.HAND).first()
        for (z in listOf(Zone.BASE, Zone.MINE, Zone.THEIRS, Zone.TRASH, Zone.EXILE, Zone.HAND)) {
            g = g.move(c, z)
            assertEquals(z, g.zoneOf(c))
            assertEquals(g.cards.indices.toList(), g.zones.values.flatten().sorted())
        }
        // Onto the deck: on top.
        g = g.move(c, Zone.DECK)
        assertEquals(c, g.of(Zone.DECK).first())
        // Where it already is: nothing changes.
        assertEquals(g, g.move(c, Zone.DECK))
    }

    @Test
    fun tapExhaustsAndReadiesOnlyOnTheBoard() {
        var g = game()
        val c = g.of(Zone.HAND).first()
        assertEquals(g, g.tap(c))
        g = g.move(c, Zone.MINE).tap(c)
        assertTrue(c in g.exhausted)
        // Moving across the board keeps it exhausted; leaving the board readies it.
        g = g.move(c, Zone.BASE)
        assertTrue(c in g.exhausted)
        assertFalse(c in g.tap(c).exhausted)
        g = g.move(c, Zone.TRASH)
        assertFalse(c in g.exhausted)
    }

    @Test
    fun buffsStayOnTheBoardAndGoWhenTheUnitLeaves() {
        var g = game()
        val c = g.of(Zone.HAND).first()
        assertEquals(g, g.buff(c))
        g = g.move(c, Zone.BASE).buff(c)
        assertTrue(c in g.buffed)
        assertFalse(c in g.buff(c).buffed)
        g = g.nextTurn()
        assertTrue(c in g.buffed)
        g = g.move(c, Zone.HAND)
        assertFalse(c in g.buffed)
    }

    @Test
    fun exileAndDraw() {
        var g = game()
        val c = g.of(Zone.HAND).first()
        g = g.exile(c)
        assertEquals(listOf(c), g.of(Zone.EXILE))
        val top = g.of(Zone.DECK).first()
        g = g.draw()
        assertEquals(top, g.of(Zone.HAND).last())
        repeat(50) { g = g.draw() }
        assertTrue(g.of(Zone.DECK).isEmpty())
        assertEquals(g, g.draw())
    }

    @Test
    fun nextTurnReadiesChannelsTwoAndDraws() {
        var g = game()
        val c = g.of(Zone.HAND).first()
        g = g.move(c, Zone.MINE).tap(c).tapRune(g.pool[0])
        val hand = g.of(Zone.HAND).size
        val n = g.nextTurn()
        assertEquals(2, n.turn)
        assertTrue(n.exhausted.isEmpty())
        assertTrue(n.runesExhausted.isEmpty())
        assertEquals(4, n.pool.size)
        assertEquals(g.runeDeck.take(2), n.pool.drop(2))
        assertEquals(hand + 1, n.of(Zone.HAND).size)
        // Out of runes: turns go on, nothing more is channeled.
        var late = n
        repeat(10) { late = late.nextTurn() }
        assertEquals(12, late.pool.size)
        assertTrue(late.runeDeck.isEmpty())
    }

    @Test
    fun runesExhaustAndRecycleToTheBottom() {
        var g = game()
        val r = g.pool[0]
        g = g.tapRune(r)
        assertTrue(r in g.runesExhausted)
        assertFalse(r in g.tapRune(r).runesExhausted)
        g = g.recycleRune(r)
        assertFalse(r in g.pool)
        assertEquals(r, g.runeDeck.last())
        assertFalse(r in g.runesExhausted)
        // A rune not in the pool can't be tapped or recycled.
        assertEquals(g, g.recycleRune(r))
        assertEquals(g, g.tapRune(r))
    }

    @Test
    fun pointsStayBetweenZeroAndEight() {
        var g = game()
        assertEquals(0, g.points(-1).points)
        repeat(12) { g = g.points(1) }
        assertEquals(8, g.points)
    }

    @Test
    fun battlefieldsArePickedPerSideAndCanBeCleared() {
        var g = game().field(0, "Zaun Warrens")
        assertEquals(listOf("Zaun Warrens", null), g.fields)
        g = g.field(1, "Void Gate").field(0, null)
        assertNull(g.fields[0])
        assertEquals("Void Gate", g.fields[1])
    }

    @Test
    fun aDeckWithoutLegendOrChampionStartsWithAnEmptyBase() {
        val d = Deck(name = "d", legend = "", main = mapOf("a" to 3, "b" to 3))
        val g = Goldfish.start(d, SampleHand.deal(d, Random(2)).mulligan(), emptyList(), Random(2))
        assertTrue(g.of(Zone.BASE).isEmpty())
        assertTrue(g.pool.isEmpty())
        assertTrue(g.nextTurn().pool.isEmpty())
    }
}
