package io.github.mustypit.rifttracker.game

import kotlin.random.Random

/**
 * A sample opening hand from a deck (owner: "sample hand", in the deck's ⋮ menu). Riftbound: draw 4,
 * then one mulligan of up to 2 cards: set them aside, draw as many, put the set-aside cards on the
 * bottom of the deck. After that, cards are drawn one at a time. No turns, runes or first/second
 * player: the owner handles those by hand.
 *
 * Cards are copies, numbered (`cards[i]` is copy i's slug) so the same card twice stays two cards.
 * [deck] is the rest of the main deck, top first; [hand] in the order shown; a replacement takes the
 * place of the card it replaced.
 */
data class SampleHand(
    val cards: List<String>,
    val deck: List<Int>,
    val hand: List<Int>,
    val picked: Set<Int> = emptySet(),
    /** Mulligan taken or the hand kept: no more picking, cards are drawn. */
    val kept: Boolean = false,
    /** Counts "Deal another hand"s, so a copy dealt again into the same place is still a new card on screen. */
    val round: Int = 0,
) {
    fun slug(copy: Int) = cards[copy]

    companion object {
        const val HAND = 4
        const val MULLIGAN = 2

        /** The cards shuffled into the deck: the main deck without the chosen champion's one copy (it starts in play). */
        fun library(d: Deck): List<String> {
            val counts = d.main.toMutableMap()
            d.champion?.let { c -> counts[c]?.let { n -> if (n > 1) counts[c] = n - 1 else counts.remove(c) } }
            return counts.entries.sortedBy { it.key }.flatMap { (slug, n) -> List(n) { slug } }
        }

        fun deal(d: Deck, random: Random): SampleHand {
            val cards = library(d)
            val order = cards.indices.shuffled(random)
            return SampleHand(cards, order.drop(HAND), order.take(HAND))
        }
    }

    /** Pick or unpick a card to mulligan (at most two, only before keeping). */
    fun toggle(copy: Int): SampleHand = when {
        kept || copy !in hand -> this
        copy in picked -> copy(picked = picked - copy)
        picked.size < MULLIGAN -> copy(picked = picked + copy)
        else -> this
    }

    /** The main button: mulligans the picked cards, or keeps the hand when none are picked. */
    fun mulligan(): SampleHand {
        if (kept) return this
        val out = hand.filter { it in picked }
        val drawn = deck.take(out.size)
        var i = 0
        val newHand = hand.map { if (it in picked && i < drawn.size) drawn[i++] else it }
        return copy(deck = deck.drop(drawn.size) + out, hand = newHand, picked = emptySet(), kept = true)
    }

    fun draw(): SampleHand =
        if (!kept || deck.isEmpty()) this else copy(deck = deck.drop(1), hand = hand + deck.first())

    /** "Deal another hand": everything back, shuffled again. */
    fun again(random: Random): SampleHand {
        val order = cards.indices.shuffled(random)
        return SampleHand(cards, order.drop(HAND), order.take(HAND), round = round + 1)
    }
}
