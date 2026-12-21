package io.github.mustypit.rifttracker.game

import kotlin.random.Random

/** Where a card can be in a goldfish game. [MINE] and [THEIRS] are the two battlefields; [DECK] is top first. */
enum class Zone { HAND, BASE, MINE, THEIRS, DECK, TRASH, EXILE }

/**
 * Goldfishing a deck (owner's flow, from the mockups): a kept sample hand starts a game on PLAY. The
 * board is free-form: any card goes anywhere by dragging, a tap exhausts or readies it, a hold offers
 * Buff · Exile · Inspect. NEXT TURN readies everything, channels 2 runes and draws 1; DRAW draws one
 * any time. Points are set by hand (0 to 8). Runes: tap exhausts or readies, dropped on the rune deck
 * they're recycled (to its bottom). No rules engine: nothing checks costs, timing or targets.
 *
 * Cards are numbered copies like [SampleHand]: `cards[i]` is copy i's slug, the sample hand's library
 * first, then the legend and the chosen champion (both start in base). Runes are numbered the same way
 * in [runes].
 */
data class Goldfish(
    val cards: List<String>,
    val zones: Map<Zone, List<Int>>,
    val exhausted: Set<Int> = emptySet(),
    /** Units with a buff (+1 might, one each). */
    val buffed: Set<Int> = emptySet(),
    val runes: List<String> = emptyList(),
    /** The rune deck, top first. */
    val runeDeck: List<Int> = emptyList(),
    /** Channeled runes, in the order they came. */
    val pool: List<Int> = emptyList(),
    val runesExhausted: Set<Int> = emptySet(),
    val turn: Int = 1,
    val points: Int = 0,
    /** The battlefields in play: yours, then the opponent's; null until picked (playing without is fine). */
    val fields: List<String?> = listOf(null, null),
) {
    fun slug(copy: Int) = cards[copy]
    fun runeSlug(rune: Int) = runes[rune]
    fun of(z: Zone): List<Int> = zones[z].orEmpty()
    fun zoneOf(copy: Int): Zone? = zones.entries.firstOrNull { copy in it.value }?.key

    companion object {
        const val CHANNEL = 2
        const val WIN = 8
        val BOARD = setOf(Zone.BASE, Zone.MINE, Zone.THEIRS)

        /** The deck's runes as rune-card slugs ([runeCard] finds the card for a domain), in domain order. */
        fun runeSlugs(deck: Deck, runeCard: (Domain) -> String?): List<String> =
            DeckRules.domains(deck).flatMap { d -> runeCard(d)?.let { s -> List(deck.runesOf(d)) { s } }.orEmpty() }

        /**
         * Turn 1 from a kept [hand]: its hand and deck as they are, the legend and the chosen champion in
         * base, the runes shuffled with the first [CHANNEL] channeled. No battlefields yet.
         */
        fun start(deck: Deck, hand: SampleHand, runes: List<String>, random: Random): Goldfish {
            val n = hand.cards.size
            val extra = listOfNotNull(deck.legend.ifBlank { null }, deck.champion)
            val order = runes.indices.shuffled(random)
            return Goldfish(
                cards = hand.cards + extra,
                zones = mapOf(Zone.HAND to hand.hand, Zone.DECK to hand.deck, Zone.BASE to extra.indices.map { n + it }),
                runes = runes, runeDeck = order.drop(CHANNEL), pool = order.take(CHANNEL),
            )
        }
    }

    /**
     * Puts a card in [to]: at the end, or on top of the deck. On the board it keeps whether it's
     * exhausted or buffed; anywhere else it comes back ready and unbuffed. Dropping it where it already
     * is changes nothing.
     */
    fun move(copy: Int, to: Zone): Goldfish {
        val from = zoneOf(copy) ?: return this
        if (from == to) return this
        val z = zones.toMutableMap()
        z[from] = of(from) - copy
        z[to] = if (to == Zone.DECK) listOf(copy) + of(to) else of(to) + copy
        val onBoard = to in BOARD
        return copy(zones = z, exhausted = if (onBoard) exhausted else exhausted - copy, buffed = if (onBoard) buffed else buffed - copy)
    }

    /** Exhausts or readies a card on the board. */
    fun tap(copy: Int): Goldfish = if (zoneOf(copy) !in BOARD) this else
        copy(exhausted = if (copy in exhausted) exhausted - copy else exhausted + copy)

    /** Gives a card on the board its buff, or takes it away. */
    fun buff(copy: Int): Goldfish = if (zoneOf(copy) !in BOARD) this else
        copy(buffed = if (copy in buffed) buffed - copy else buffed + copy)

    fun exile(copy: Int) = move(copy, Zone.EXILE)

    fun draw(): Goldfish = of(Zone.DECK).firstOrNull()?.let { move(it, Zone.HAND) } ?: this

    /** Everything readies, [CHANNEL] runes are channeled and a card is drawn. */
    fun nextTurn(): Goldfish {
        val channeled = runeDeck.take(CHANNEL)
        return copy(turn = turn + 1, exhausted = emptySet(), runesExhausted = emptySet(), runeDeck = runeDeck.drop(channeled.size), pool = pool + channeled).draw()
    }

    fun tapRune(rune: Int): Goldfish = if (rune !in pool) this else
        copy(runesExhausted = if (rune in runesExhausted) runesExhausted - rune else runesExhausted + rune)

    /** Recycles a channeled rune: to the bottom of the rune deck. */
    fun recycleRune(rune: Int): Goldfish = if (rune !in pool) this else
        copy(pool = pool - rune, runeDeck = runeDeck + rune, runesExhausted = runesExhausted - rune)

    fun points(delta: Int) = copy(points = (points + delta).coerceIn(0, WIN))

    /** Picks battlefield [name] for side 0 (yours) or 1 (the opponent's); null clears it. */
    fun field(side: Int, name: String?) = copy(fields = fields.toMutableList().also { it[side] = name })
}
