package io.github.mustypit.rifttracker.game

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

/** A printing's Cardmarket price: the lowest listing, in euro cents. */
data class CardPrice(val cents: Int) {
    val eur: Double get() = cents / 100.0
}

/**
 * Cardmarket prices by OpenRift printing id (`GET /api/v1/prices`, updated once a day; loaded and
 * refreshed by CardUpdates). Empty until loaded: screens show nothing for an unpriced printing.
 */
object Prices {
    @Volatile var byPrinting: Map<String, CardPrice> = emptyMap()

    /** The price of [card] as [printing] (or its shown printing). */
    fun of(card: Card, printing: Printing? = null): CardPrice? =
        (printing ?: card.printings.firstOrNull())?.id?.let { byPrinting[it] }

    /** Deck value: each card at its chosen printing, legend, sideboard and battlefields included. Null if nothing is priced. */
    fun deckValue(deck: Deck): Pair<Double, List<Triple<Card, Int, CardPrice>>>? {
        val counts = LinkedHashMap<String, Int>()
        fun add(slug: String?, n: Int) { if (slug != null && n > 0) counts[slug] = (counts[slug] ?: 0) + n }
        add(deck.legend, 1)
        deck.main.forEach { (s, n) -> add(s, n) }
        deck.side.forEach { (s, n) -> add(s, n) }
        deck.battlefields.forEach { add(DeckRules.battlefieldCard(it)?.slug, 1) }
        val rows = counts.mapNotNull { (slug, n) -> Cards.bySlug(slug)?.let { c -> of(c, deck.printingOf(c))?.let { Triple(c, n, it) } } }
        if (rows.isEmpty()) return null
        return rows.sumOf { it.second * it.third.eur } to rows.sortedByDescending { it.second * it.third.cents }
    }

    /** Reads `/api/v1/prices`: {prices: {printingId: {cardmarket: cents, …}}}. */
    fun parse(json: String): Map<String, CardPrice> {
        val root = Json.parseToJsonElement(json) as? JsonObject ?: return emptyMap()
        val prices = root["prices"] as? JsonObject ?: return emptyMap()
        return prices.mapNotNull { (id, v) ->
            val cents = ((v as? JsonObject)?.get("cardmarket") as? JsonPrimitive)?.content?.toIntOrNull()
            cents?.let { id to CardPrice(it) }
        }.toMap()
    }

    fun format(eur: Double): String = "€" + "%.2f".format(Locale.ENGLISH, eur)
}

/** One day of a printing's Cardmarket price, in euro cents ([date] is YYYY-MM-DD). */
data class PricePoint(val date: String, val cents: Int)

/** The chart's range chips. */
enum class PriceRange(val label: String, val days: Long?) { WEEK("7D", 7), MONTH("30D", 30), QUARTER("90D", 90), ALL("All", null) }

/**
 * A printing's Cardmarket price history (`GET /api/v1/prices/<printingId>?range=all`, one request when
 * its card page opens) and its Cardmarket product page.
 */
data class PriceHistory(val points: List<PricePoint>, val url: String?) {
    /** The days in [range], counted back from the newest day. */
    fun within(range: PriceRange): List<PricePoint> {
        val days = range.days ?: return points
        val last = points.lastOrNull()?.let { LocalDate.parse(it.date) } ?: return emptyList()
        val from = last.minusDays(days)
        return points.filter { LocalDate.parse(it.date) > from }
    }

    companion object {
        /**
         * Reads the endpoint's `cardmarket` part: {url, snapshots: [{date, market, low}]}. Each day is the
         * lowest listing, else the market price (what OpenRift itself shows as the headline price).
         */
        fun parse(json: String): PriceHistory? = runCatching {
            val cm = (Json.parseToJsonElement(json) as JsonObject)["cardmarket"] as? JsonObject ?: return null
            val url = (cm["url"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.startsWith("https://") }
            val points = (cm["snapshots"] as? JsonArray).orEmpty().mapNotNull { e ->
                val o = e as? JsonObject ?: return@mapNotNull null
                val date = (o["date"] as? JsonPrimitive)?.contentOrNull?.takeIf { runCatching { LocalDate.parse(it) }.isSuccess } ?: return@mapNotNull null
                fun cents(k: String) = (o[k] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
                (cents("low") ?: cents("market"))?.let { PricePoint(date, it) }
            }.sortedBy { it.date }.distinctBy { it.date }
            PriceHistory(points, url)
        }.getOrNull()

        /** First to last day: the change in cents and in whole percent (null from 0). */
        fun change(points: List<PricePoint>): Pair<Int, Int?>? {
            if (points.size < 2) return null
            val a = points.first().cents
            val d = points.last().cents - a
            return d to (if (a > 0) (d * 100.0 / a).roundToInt() else null)
        }
    }
}
