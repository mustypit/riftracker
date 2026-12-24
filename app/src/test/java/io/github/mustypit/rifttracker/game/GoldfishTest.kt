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
        return Goldfish.start(deck, h, runes, Random(seed)) { it == "champ" || it == "a" }
    }

    @Test
    fun startsFromTheKeptHandWithLegendAndChampionInTheirZonesAndTwoRunes() {
        val h = SampleHand.deal(deck, Random(3)).let { it.toggle(it.hand[0]).mulligan() }
        val g = Goldfish.start(deck, h, runes, Random(3))
        assertEquals(h.hand, g.of(Zone.HAND))
        assertEquals(h.deck, g.of(Zone.DECK))
        assertEquals(listOf("legend"), g.of(Zone.LEGEND).map(g::slug))
        assertEquals(listOf("champ"), g.of(Zone.CHAMPION).map(g::slug))
        assertTrue(g.of(Zone.BASE).isEmpty())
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
    fun theLegendStaysAndOnlyTheChampionGoesBackToItsZone() {
        var g = game()
        val legend = g.legend!!
        val champ = g.champion!!
        for (z in Zone.entries) assertEquals(g, g.move(legend, z))
        // The legend exhausts and readies where it is.
        assertTrue(legend in g.tap(legend).exhausted)
        g = g.move(champ, Zone.MINE)
        assertTrue(g.of(Zone.CHAMPION).isEmpty())
        val other = g.of(Zone.HAND).first()
        assertEquals(g, g.move(other, Zone.CHAMPION))
        g = g.move(champ, Zone.CHAMPION)
        assertEquals(listOf(champ), g.of(Zone.CHAMPION))
        assertFalse(champ in g.exhausted)
        // The champion in its zone can't be tapped (it's not on the board yet).
        assertEquals(g, g.tap(champ))
    }

    @Test
    fun unitsComeInExhaustedAndMovingExhaustsThem() {
        var g = game()
        val unit = g.cards.indices.first { g.slug(it) == "a" && g.zoneOf(it) == Zone.DECK }
        val other = g.cards.indices.first { g.slug(it) == "b" && g.zoneOf(it) == Zone.DECK }
        g = g.move(unit, Zone.BASE).move(other, Zone.BASE)
        assertTrue(unit in g.exhausted)
        assertFalse(other in g.exhausted)
        g = g.tap(unit)
        assertFalse(unit in g.exhausted)
        g = g.move(unit, Zone.MINE)
        assertTrue(unit in g.exhausted)
        g = g.nextTurn().move(unit, Zone.THEIRS)
        assertTrue(unit in g.exhausted)
        // The champion, a unit, comes in exhausted too.
        assertTrue(g.champion!! in g.move(g.champion!!, Zone.BASE).exhausted)
    }

    @Test
    fun tapExhaustsAndReadiesOnlyOnTheBoard() {
        var g = game()
        val c = g.of(Zone.HAND).first { it !in g.units }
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
        // The rune deck's top one can be channeled by hand.
        val top = g.runeDeck.first()
        val c = g.channel()
        assertEquals(top, c.pool.last())
        assertEquals(g.runeDeck.drop(1), c.runeDeck)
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
    fun aDeckWithoutLegendOrChampionStartsWithEmptyZones() {
        val d = Deck(name = "d", legend = "", main = mapOf("a" to 3, "b" to 3))
        val g = Goldfish.start(d, SampleHand.deal(d, Random(2)).mulligan(), emptyList(), Random(2))
        assertTrue(g.of(Zone.LEGEND).isEmpty() && g.of(Zone.CHAMPION).isEmpty() && g.of(Zone.BASE).isEmpty())
        assertEquals(g, g.channel())
        assertTrue(g.pool.isEmpty())
        assertTrue(g.nextTurn().pool.isEmpty())
    }

    @Test
    fun cardsLandBetweenOthersAndZonesCanBeRearranged() {
        var g = game()
        val (a, b, c, d) = g.of(Zone.HAND)
        g = g.move(a, Zone.MINE).move(b, Zone.MINE).move(c, Zone.MINE, 1)
        assertEquals(listOf(a, c, b), g.of(Zone.MINE))
        // Rearranged: the same cards, nothing exhausted or readied by it.
        val before = g.exhausted
        g = g.move(a, Zone.MINE, 2)
        assertEquals(listOf(c, b, a), g.of(Zone.MINE))
        assertEquals(before, g.exhausted)
        // A place past the end is the end.
        g = g.move(a, Zone.HAND, 9)
        assertEquals(listOf(d, a), g.of(Zone.HAND))
        assertEquals(listOf(a, d), g.move(a, Zone.HAND, 0).of(Zone.HAND))
        val (r, q) = g.pool
        assertEquals(listOf(q, r), g.arrangeRune(r, 1).pool)
        assertEquals(g, g.arrangeRune(g.runeDeck.first(), 0))
        assertEquals(g.cards.indices.toList(), g.zones.values.flatten().sorted())
    }

    @Test
    fun recyclingPutsACardUnderTheDeck() {
        var g = game()
        val c = g.of(Zone.HAND).first()
        g = g.move(c, Zone.TRASH)
        val top = g.of(Zone.DECK).first()
        g = g.recycle(c)
        assertEquals(c, g.of(Zone.DECK).last())
        assertEquals(top, g.of(Zone.DECK).first())
        assertTrue(g.of(Zone.TRASH).isEmpty())
        assertEquals(g, g.recycle(g.legend!!))
        assertEquals(g.cards.indices.toList(), g.zones.values.flatten().sorted())
    }

    @Test
    fun predictingMovesCardsWithinTheDeckAndOutOfIt() {
        val g = game()
        val (a, b, c) = g.of(Zone.DECK)
        assertEquals(listOf(c, a, b), g.toTop(c).of(Zone.DECK).take(3))
        assertEquals(g, g.toTop(a))
        assertEquals(g, g.toTop(g.of(Zone.HAND).first()))
        val r = g.recycle(a)
        assertEquals(b, r.of(Zone.DECK).first()); assertEquals(a, r.of(Zone.DECK).last())
        assertEquals(b, g.move(b, Zone.HAND).of(Zone.HAND).last())
        assertEquals(Zone.EXILE, g.exile(b).zoneOf(b))
        for (x in listOf(g.toTop(c), r)) assertEquals(g.cards.indices.toList(), x.zones.values.flatten().sorted())
    }
}
