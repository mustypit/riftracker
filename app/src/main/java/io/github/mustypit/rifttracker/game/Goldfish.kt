package io.github.mustypit.rifttracker.game

import kotlin.random.Random

/**
 * Where a card can be in a goldfish game. [MINE] and [THEIRS] are the two battlefields; [DECK] is top first.
 * [LEGEND] and [CHAMPION] hold only the legend and the chosen champion (owner: their own zones).
 */
enum class Zone { HAND, LEGEND, CHAMPION, BASE, MINE, THEIRS, DECK, TRASH, EXILE }

/**
 * Goldfishing a deck (owner's flow, from the mockups): a kept sample hand starts a game on PLAY. The
 * board is free-form: any card goes anywhere by dragging, a tap exhausts or readies it, a hold offers
 * Buff · Recycle · Exile · Inspect. Units come onto the board exhausted, and moving one exhausts it (owner). The
 * legend stays in its zone (tap exhausts it); the champion starts in its zone and only it goes back
 * there. NEXT TURN readies everything, channels 2 runes and draws 1; DRAW draws one any time. Points
 * are set by hand (0 to 8). Predicting looks at the deck's top cards: back on top, to the hand, recycled or exiled. Runes: tap exhausts or readies; dropped on the rune deck they're recycled
 * (to its bottom); the rune deck's top one dragged out is channeled. No rules engine: nothing checks
 * costs, timing or targets.
 *
 * Cards are numbered copies like [SampleHand]: `cards[i]` is copy i's slug, the sample hand's library
 * first, then the legend and the chosen champion. Runes are numbered the same way in [runes].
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
    /** Copies that are units (they come in exhausted). */
    val units: Set<Int> = emptySet(),
    val legend: Int? = null,
    val champion: Int? = null,
) {
    fun slug(copy: Int) = cards[copy]
    fun runeSlug(rune: Int) = runes[rune]
    fun of(z: Zone): List<Int> = zones[z].orEmpty()
    fun zoneOf(copy: Int): Zone? = zones.entries.firstOrNull { copy in it.value }?.key

    companion object {
        const val CHANNEL = 2
        const val WIN = 8
        val BOARD = setOf(Zone.BASE, Zone.MINE, Zone.THEIRS)
        /** Where a tap exhausts or readies: the board and the legend. */
        val TAPPABLE = BOARD + Zone.LEGEND

        /** The deck's runes as rune-card slugs ([runeCard] finds the card for a domain), in domain order. */
        fun runeSlugs(deck: Deck, runeCard: (Domain) -> String?): List<String> =
            DeckRules.domains(deck).flatMap { d -> runeCard(d)?.let { s -> List(deck.runesOf(d)) { s } }.orEmpty() }

        /**
         * Turn 1 from a kept [hand]: its hand and deck as they are, the legend and the chosen champion in
         * their zones, the runes shuffled with the first [CHANNEL] channeled. No battlefields yet.
         * [isUnit] says which slugs are units.
         */
        fun start(deck: Deck, hand: SampleHand, runes: List<String>, random: Random, isUnit: (String) -> Boolean = { false }): Goldfish {
            val n = hand.cards.size
            val legend = deck.legend.ifBlank { null }
            val cards = hand.cards + listOfNotNull(legend, deck.champion)
            val legendCopy = if (legend != null) n else null
            val championCopy = if (deck.champion != null) n + (if (legend != null) 1 else 0) else null
            val order = runes.indices.shuffled(random)
            return Goldfish(
                cards = cards,
                zones = mapOf(Zone.HAND to hand.hand, Zone.DECK to hand.deck,
                    Zone.LEGEND to listOfNotNull(legendCopy), Zone.CHAMPION to listOfNotNull(championCopy)),
                runes = runes, runeDeck = order.drop(CHANNEL), pool = order.take(CHANNEL),
                units = cards.indices.filter { isUnit(cards[it]) }.toSet(), legend = legendCopy, champion = championCopy,
            )
        }
    }

    /**
     * Puts a card in [to]: at the end, or on top of the deck; on the board and in the hand at place [index] if
     * given, also to rearrange the zone it's in (nothing else changes then). A unit arriving on the board, or moving
     * across it, is exhausted; other cards on the board keep whether they're exhausted; a buff stays on
     * the board. Anywhere else a card comes back ready and unbuffed. Without an [index], dropping it where it
     * already is changes nothing; the legend never leaves its zone and only the champion goes in its zone.
     */
    fun move(copy: Int, to: Zone, index: Int? = null): Goldfish {
        val from = zoneOf(copy) ?: return this
        if (from == to && index != null && (to in BOARD || to == Zone.HAND)) return copy(zones = zones + (to to of(to).placed(copy, index)))
        if (from == to || from == Zone.LEGEND || to == Zone.LEGEND || (to == Zone.CHAMPION && copy != champion)) return this
        val z = zones.toMutableMap()
        z[from] = of(from) - copy
        z[to] = if (to == Zone.DECK) listOf(copy) + of(to) else of(to).placed(copy, index ?: of(to).size)
        val onBoard = to in BOARD
        val ex = when {
            onBoard && copy in units -> exhausted + copy
            onBoard -> exhausted
            else -> exhausted - copy
        }
        return copy(zones = z, exhausted = ex, buffed = if (onBoard) buffed else buffed - copy)
    }

    private fun List<Int>.placed(id: Int, index: Int) = (this - id).toMutableList().also { it.add(index.coerceIn(0, it.size), id) }

    /** Recycles a card: to the bottom of the deck. */
    fun recycle(copy: Int): Goldfish {
        val g = if (zoneOf(copy) == Zone.DECK) this else move(copy, Zone.DECK).also { if (it === this) return this }
        return g.copy(zones = g.zones + (Zone.DECK to g.of(Zone.DECK) - copy + copy))
    }

    /** Predicting: puts a card of the deck on its top. */
    fun toTop(copy: Int): Goldfish = if (zoneOf(copy) != Zone.DECK) this else
        copy(zones = zones + (Zone.DECK to listOf(copy) + (of(Zone.DECK) - copy)))

    /** Exhausts or readies a card on the board or the legend. */
    fun tap(copy: Int): Goldfish = if (zoneOf(copy) !in TAPPABLE) this else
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

    /** Channels the rune deck's top rune. */
    fun channel(): Goldfish = runeDeck.firstOrNull()?.let { copy(runeDeck = runeDeck.drop(1), pool = pool + it) } ?: this

    /** Recycles a channeled rune: to the bottom of the rune deck. */
    fun recycleRune(rune: Int): Goldfish = if (rune !in pool) this else
        copy(pool = pool - rune, runeDeck = runeDeck + rune, runesExhausted = runesExhausted - rune)

    /** Moves a channeled rune to place [index] in the row. */
    fun arrangeRune(rune: Int, index: Int): Goldfish = if (rune !in pool) this else copy(pool = pool.placed(rune, index))

    fun points(delta: Int) = copy(points = (points + delta).coerceIn(0, WIN))

    /** Picks battlefield [name] for side 0 (yours) or 1 (the opponent's); null clears it. */
    fun field(side: Int, name: String?) = copy(fields = fields.toMutableList().also { it[side] = name })
}
