package io.github.mustypit.rifttracker.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SampleHandTest {
    private val deck = Deck(
        name = "d", legend = "l", champion = "champ",
        main = mapOf("champ" to 3, "a" to 3, "b" to 3, "c" to 3) + (1..28).associate { "x$it" to 1 },
    )

    @Test
    fun theLibraryIsTheMainDeckWithoutTheChosenChampion() {
        val lib = SampleHand.library(deck)
        assertEquals(39, lib.size)
        assertEquals(2, lib.count { it == "champ" })
        assertEquals(37, SampleHand.library(deck.copy(champion = null, main = deck.main - "champ")).size)
    }

    @Test
    fun dealsFourAndKeepsEveryCard() {
        val h = SampleHand.deal(deck, Random(1))
        assertEquals(4, h.hand.size)
        assertEquals(35, h.deck.size)
        assertEquals((0 until 39).toSet(), (h.hand + h.deck).toSet())
        assertFalse(h.kept)
    }

    @Test
    fun picksAtMostTwoAndOnlyFromTheHand() {
        val h = SampleHand.deal(deck, Random(2))
        val (a, b, c) = h.hand
        val two = h.toggle(a).toggle(b).toggle(c)
        assertEquals(setOf(a, b), two.picked)
        assertEquals(setOf(b), two.toggle(a).picked)
        assertEquals(h, h.toggle(h.deck.first()))
    }

    @Test
    fun aMulliganReplacesInPlaceAndPutsThePickedOnTheBottom() {
        val h = SampleHand.deal(deck, Random(3))
        val (a, b, c, d) = h.hand
        val top = h.deck.take(2)
        val m = h.toggle(d).toggle(b).mulligan()
        assertEquals(listOf(a, top[0], c, top[1]), m.hand)
        assertEquals(listOf(b, d), m.deck.takeLast(2))
        assertEquals(35, m.deck.size)
        assertTrue(m.kept)
        assertTrue(m.picked.isEmpty())
        // No second mulligan; picking does nothing after.
        assertEquals(m, m.mulligan())
        assertEquals(m, m.toggle(a))
    }

    @Test
    fun keepingWithNothingPickedChangesNoCards() {
        val h = SampleHand.deal(deck, Random(4))
        val k = h.mulligan()
        assertEquals(h.hand, k.hand)
        assertEquals(h.deck, k.deck)
        assertTrue(k.kept)
    }

    @Test
    fun drawsOnlyAfterKeepingUntilTheDeckIsEmpty() {
        val h = SampleHand.deal(deck, Random(5))
        assertEquals(h, h.draw())
        var k = h.mulligan()
        val top = k.deck.first()
        k = k.draw()
        assertEquals(top, k.hand.last())
        repeat(40) { k = k.draw() }
        assertEquals(39, k.hand.size)
        assertTrue(k.deck.isEmpty())
    }

    @Test
    fun dealingAnotherHandStartsOver() {
        val h = SampleHand.deal(deck, Random(6)).mulligan().draw()
        val n = h.again(Random(7))
        assertEquals(4, n.hand.size)
        assertEquals(35, n.deck.size)
        assertFalse(n.kept)
        assertEquals(h.round + 1, n.round)
    }

    @Test
    fun aSmallDeckDealsWhatItHas() {
        val h = SampleHand.deal(Deck(name = "d", legend = "l", main = mapOf("a" to 3)), Random(8))
        assertEquals(3, h.hand.size)
        val m = h.toggle(h.hand[0]).mulligan()
        assertEquals(h.hand, m.hand)
    }
}
