package io.github.mustypit.rifttracker.game

import kotlinx.serialization.Serializable

/** What a printing is stored under in the collection: OpenRift's printing id, as prices are. */
val Printing.key: String get() = id ?: code

/** Copies of one printing (its [key]); [slug] and [code] find the card again if OpenRift changes its ids. */
@Serializable
data class Owned(val printing: String, val slug: String, val code: String, val count: Int) {
    constructor(card: Card, p: Printing, count: Int) : this(p.key, card.slug, p.code, count)
}

/** The cards the owner has, per printing. */
class Collection(val rows: List<Owned> = emptyList()) {
    private val byPrinting = rows.associateBy { it.printing }
    private val bySlug = rows.groupBy { it.slug }.mapValues { (_, l) -> l.sumOf { it.count } }

    /** Copies of this printing. */
    fun count(p: Printing): Int = byPrinting[p.key]?.count ?: 0
    /** Copies of this card, all printings together. */
    fun count(card: Card): Int = bySlug[card.slug] ?: 0
    val copies: Int get() = rows.sumOf { it.count }

    /** What the priced copies are worth on Cardmarket, in euros; null when none has a price. */
    fun value(): Double? = rows.mapNotNull { o -> Prices.byPrinting[o.printing]?.let { it.eur * o.count } }.takeIf { it.isNotEmpty() }?.sum()

    /** The printing of [card] to show in the collection: the shown one if owned, else the first owned. */
    fun shown(card: Card): Printing? = card.printings.firstOrNull { count(it) > 0 }

    /** Cards owned out of all, per set, in the library's set order. */
    fun progress(cards: List<Card> = Cards.all): List<SetProgress> {
        val sets = cards.groupBy { it.set }
        return Cards.sets.mapNotNull { s -> sets[s]?.let { l -> SetProgress(s, l.count { count(it) > 0 }, l.size) } }
    }
}

data class SetProgress(val set: String, val owned: Int, val total: Int)

/**
 * Turns what the camera sees, frame by frame, into cards scanned. A card counts once it's recognised in
 * [SURE] frames in a row, and again only after it's been out of sight for [GONE] frames: held still, it's one card;
 * a second copy counts when it's shown after the first is taken away.
 */
class ScanWatch {
    private var candidate: String? = null
    private var seen = 0
    private var counted: String? = null
    private var away = 0

    /** The card this frame shows (null for none); returns it when it has just been scanned. */
    fun see(card: String?): String? {
        if (card != null && card == counted) { away = 0; candidate = null; seen = 0; return null }
        if (counted != null && ++away >= GONE) counted = null
        if (card == null) { candidate = null; seen = 0; return null }
        if (card == candidate) seen++ else { candidate = card; seen = 1 }
        if (seen < SURE) return null
        counted = card; away = 0; candidate = null; seen = 0
        return card
    }

    companion object {
        const val SURE = 2
        const val GONE = 3
    }
}

/** The cards scanned but not yet in the collection, latest first. */
data class ScanList(val rows: List<Row> = emptyList()) {
    data class Row(val card: Card, val printing: Printing, val count: Int)

    val copies: Int get() = rows.sumOf { it.count }

    /** One more copy, moved to the top. */
    fun add(card: Card, printing: Printing): ScanList {
        val n = rows.firstOrNull { it.printing.key == printing.key }?.count ?: 0
        return ScanList(listOf(Row(card, printing, n + 1)) + rows.filter { it.printing.key != printing.key })
    }

    /** One copy more or less where it is; at 0 the row goes. */
    fun change(printing: Printing, by: Int) =
        ScanList(rows.map { if (it.printing.key == printing.key) it.copy(count = it.count + by) else it }.filter { it.count > 0 })

    /** The row's copies are another printing of the card; joins that printing's row when there is one. */
    fun switch(from: Printing, to: Printing): ScanList {
        if (from.key == to.key) return this
        val there = rows.firstOrNull { it.printing.key == to.key }?.count ?: 0
        return ScanList(rows.filter { it.printing.key != to.key }.map { if (it.printing.key == from.key) it.copy(printing = to, count = it.count + there) else it })
    }

    fun toOwned(): List<Owned> = rows.map { Owned(it.card, it.printing, it.count) }
}
