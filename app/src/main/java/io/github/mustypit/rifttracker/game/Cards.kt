package io.github.mustypit.rifttracker.game

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One lenient JSON reader for the card, legend and battlefield libraries (new fields are ignored). */
internal val LibraryJson = Json { ignoreUnknownKeys = true }

/**
 * One printing of a card (English): the newest standard one, a reprint, an alternate art, an
 * overnumbered or signed version, a promo. [kind] is "normal", "altart", "overnumbered", "signed" or
 * "promo". The picture is fetched by [imageId] when the app doesn't ship it.
 */
@Serializable
data class Printing(
    val code: String,
    val set: String = "",
    val imageId: String,
    val rarity: String? = null,
    val artist: String? = null,
    val kind: String = "normal",
    /** OpenRift's printing id: prices and store links are keyed by it. */
    val id: String? = null,
)

/** One card in the library, shown as its newest standard printing (from OpenRift, see build_legend_assets.py). */
@Serializable
data class Card(
    val slug: String,
    val name: String,
    val type: String,
    val superTypes: List<String> = emptyList(),
    val domains: List<String> = emptyList(),
    val energy: Int? = null,
    /** Rune cost: how many runes of the card's domains it needs. */
    val power: Int? = null,
    val might: Int? = null,
    val keywords: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val text: String = "",
    val set: String = "",
    val code: String? = null,
    val rarity: String? = null,
    val artist: String? = null,
    val maxCopies: Int? = null,
    val banned: Boolean = false,
    val image: String? = null,
    /** OpenRift's picture id, to fetch the picture when the app doesn't ship it (newer cards). */
    val imageId: String? = null,
    /** Other printings' card codes (reprints, promos), for deck codes. */
    val codes: List<String> = emptyList(),
    /** Every English printing with a picture, the one shown first (empty in older data). */
    val printings: List<Printing> = emptyList(),
) {
    /** The printing with this code, if the card has it. */
    fun printing(code: String?): Printing? = code?.let { c -> printings.firstOrNull { it.code == c } }

    val domainList: List<Domain> get() = domains.mapNotNull { d -> Domain.entries.firstOrNull { it.name.equals(d, true) } }
    val isChampion: Boolean get() = "champion" in superTypes
    val landscape: Boolean get() = type == "battlefield"
}

/** The filter chips: one per card type shown in the library. */
enum class CardType(val label: String, val types: Set<String>) {
    ALL("All", setOf("unit", "spell", "gear", "legend", "battlefield", "rune")),
    UNITS("Units", setOf("unit")),
    SPELLS("Spells", setOf("spell")),
    GEAR("Gear", setOf("gear")),
    LEGENDS("Legends", setOf("legend")),
    FIELDS("Fields", setOf("battlefield")),
    RUNES("Runes", setOf("rune")),
}

/** A number on a card that can be filtered; [max] stands for itself and anything above ("8+"). */
enum class Stat(val label: String, val max: Int) {
    ENERGY("Energy", 8), POWER("Power", 4), MIGHT("Might", 8);

    /** "Might 4", "Might 4–6", "Might 5+". */
    fun text(range: IntRange): String = "$label " + when {
        range.first == range.last -> "${range.first}" + if (range.first >= max) "+" else ""
        range.last >= max -> "${range.first}+"
        else -> "${range.first}–${range.last}"
    }

    /** Tapping [v] in the number row: one number, a second one makes a range, the only one again clears it. */
    fun tapped(range: IntRange?, v: Int): IntRange? = when {
        range == null -> v..v
        range.first != range.last -> v..v
        range.first == v -> null
        else -> minOf(v, range.first)..maxOf(v, range.first)
    }
}

enum class CardSort(val label: String) { ENERGY("Energy"), NAME("Name"), SET("Set") }

/** Everything the card search can narrow by. */
data class CardQuery(
    /** Searched in card names only. */
    val text: String = "",
    /** Words that must all appear in the rules text, in any order (Scryfall's "Text"). */
    val rulesText: String = "",
    /**
     * Type-line tags (champion, region, species…). Regions are alternatives (no card is from both Ionia and
     * Noxus); of the others the card needs every one.
     */
    val tags: Set<String> = emptySet(),
    val domains: Set<Domain> = emptySet(),
    val type: CardType = CardType.ALL,
    /** The numbers a stat may have. */
    val numbers: Map<Stat, IntRange> = emptyMap(),
    /** The card must have every one of these. */
    val keywords: Set<String> = emptySet(),
    /** Any of these sets, any of these rarities. */
    val sets: Set<String> = emptySet(),
    val rarities: Set<String> = emptySet(),
    val sort: CardSort = CardSort.ENERGY,
) {
    fun toggled(f: TagFilter): CardQuery = when (f.kind) {
        FilterKind.TAG -> copy(tags = if (f.name in tags) tags - f.name else tags + f.name)
        FilterKind.KEYWORD -> copy(keywords = if (f.name in keywords) keywords - f.name else keywords + f.name)
    }

    /** The picked tags and keywords, in the order they're shown. */
    val tagFilters: List<TagFilter>
        get() = tags.sorted().map { TagFilter(FilterKind.TAG, it) } + keywords.sorted().map { TagFilter(FilterKind.KEYWORD, it) }

    /** The filters behind the tokens under the search box, each with the search without it. */
    fun active(): List<ActiveFilter> = buildList {
        Stat.entries.forEach { s -> numbers[s]?.let { add(ActiveFilter(s.text(it), copy(numbers = numbers - s), s)) } }
        if (rulesText.isNotBlank()) add(ActiveFilter("Text: “${rulesText.trim()}”", copy(rulesText = "")))
        tagFilters.forEach { add(ActiveFilter(it.name, toggled(it))) }
        sets.sorted().forEach { add(ActiveFilter(it, copy(sets = sets - it))) }
        rarities.sortedBy(Cards.rarities::indexOf).forEach { add(ActiveFilter(it.capitalised(), copy(rarities = rarities - it))) }
    }
}

/** One filter in use: what it's called and the search [without] it. */
data class ActiveFilter(val label: String, val without: CardQuery, val stat: Stat? = null)

private fun String.capitalised() = replaceFirstChar { it.uppercase() }

enum class FilterKind { TAG, KEYWORD }

/** A tag or keyword to filter by, with how many cards adding it would leave. */
data class TagFilter(val kind: FilterKind, val name: String, val count: Int = 0)

/** A filter offered while typing in the search box: what it's called, how many cards it leaves, and the search with it. */
data class FilterSuggestion(val label: String, val count: Int, val next: CardQuery)

object Cards {
    var all: List<Card> = emptyList()
        private set

    // Lookups by slug, battlefield name and card code (every printing), built once per install.
    private var bySlugIndex: Map<String, Card> = emptyMap()
    private var battlefieldIndex: Map<String, Card> = emptyMap()
    private var byCodeIndex: Map<String, Card> = emptyMap()
    /** Lower-case [plainText] per slug, for searching; built the first time it's needed. */
    private var plainIndex: Lazy<Map<String, String>> = lazy { emptyMap() }

    /** Main sets newest first, then the starter and supplemental ones. */
    private val setOrder = listOf("Radiance", "Vendetta", "Unleashed", "Spiritforged", "Origins", "Proving Grounds")

    /** Loads assets/cards/cards.json. Token cards and rules reminders ("other") aren't shown. */
    fun install(json: String) {
        index(LibraryJson.decodeFromString<List<Card>>(json).filter { it.type != "other" })
    }

    private fun index(cards: List<Card>) {
        all = cards
        plainIndex = lazy { cards.associate { it.slug to plainText(it).lowercase() } }
        bySlugIndex = cards.associateBy { it.slug }
        battlefieldIndex = cards.filter { it.type == "battlefield" }.associateBy { it.name.lowercase() }
        // The main printing's code wins over another card's reprint code.
        byCodeIndex = cards.flatMap { c -> c.codes.map { it to c } }.toMap() + cards.mapNotNull { c -> c.code?.let { it to c } }.toMap()
    }

    fun resetForTests() = index(emptyList())

    fun bySlug(slug: String): Card? = bySlugIndex[slug]

    /** The battlefield card with this name, any case (decks and games store battlefields by name). */
    fun battlefield(name: String): Card? = battlefieldIndex[name.trim().lowercase()]

    /** The card a card code names (its main printing or any other), without a variant suffix. */
    fun byCode(code: String): Card? = byCodeIndex[code]

    val sets: List<String> get() = all.map { it.set }.distinct().sortedWith(compareBy({ setRank(it) }, { it }))
    private fun setRank(set: String) = setOrder.indexOf(set).let { if (it < 0) 99 else it }

    /** Rarities offered as filters (OpenRift's "showcase" is a handful of special printings). */
    val rarities = listOf("common", "uncommon", "rare", "epic")

    /** The tags that are regions: picking several finds cards from any of them. */
    private val regions = setOf(
        "Ionia", "Noxus", "Bilgewater", "Demacia", "Shurima", "Bandle City", "Shadow Isles", "Freljord",
        "Piltover", "Mount Targon", "Zaun", "The Void", "Ixtal",
    )

    private val symbolWords = Regex(""":rb_(?:energy_(\d+)|rune_([a-z]+)|([a-z]+)):""")

    /** Rules text as plain words: markup dropped, symbols as words ("2 energy", "fury rune", "might"). */
    fun plainText(card: Card): String = card.text
        .replace(symbolWords) { m ->
            val (energy, rune, other) = m.destructured
            when { energy.isNotEmpty() -> " $energy energy "; rune.isNotEmpty() -> " $rune rune "; else -> " $other " }
        }
        .replace("_(", "(").replace(")_", ")").replace("[", "").replace("]", "")

    /**
     * The tags and keywords that can still be added to [q], with how many cards of [pool] each would leave:
     * those with a word starting with [typed] (names starting with it first), most common first.
     */
    fun tagFilters(typed: String = "", q: CardQuery = CardQuery(), pool: List<Card> = all): List<TagFilter> {
        val t = typed.trim()
        val left = pool.filter(matcher(q))
        // Another region is an alternative, so its count doesn't depend on the regions already picked.
        val anyRegion = if (q.tags.any { it in regions }) pool.filter(matcher(q.copy(tags = q.tags - regions))) else left
        fun counted(kind: FilterKind, cards: List<Card>, names: (Card) -> List<String>) =
            cards.flatMap { names(it).distinct() }.groupingBy { it }.eachCount().map { TagFilter(kind, it.key, it.value) }
        return (counted(FilterKind.TAG, anyRegion) { c -> c.tags.filter { it in regions } } +
            counted(FilterKind.TAG, left) { c -> c.tags.filter { it !in regions } } +
            counted(FilterKind.KEYWORD, left) { it.keywords })
            .filter { (if (it.kind == FilterKind.TAG) it.name !in q.tags else it.name !in q.keywords) && wordStarts(it.name, t) }
            .sortedWith(compareBy({ !it.name.startsWith(t, ignoreCase = true) }, { -it.count }, { it.name }))
    }

    private fun wordStarts(name: String, typed: String) = name.split(' ', '-').any { it.startsWith(typed, ignoreCase = true) } || name.startsWith(typed, ignoreCase = true)

    /** How many cards of [pool] each set would leave (several sets are alternatives). */
    fun setCounts(q: CardQuery, pool: List<Card> = all): Map<String, Int> =
        pool.filter(matcher(q.copy(sets = emptySet()))).groupingBy { it.set }.eachCount()

    fun rarityCounts(q: CardQuery, pool: List<Card> = all): Map<String, Int> =
        pool.filter(matcher(q.copy(rarities = emptySet()))).groupingBy { it.rarity ?: "" }.eachCount()

    /** The numbers of [stat]'s row that would find something with the other filters. */
    fun numbersLeft(q: CardQuery, stat: Stat, pool: List<Card> = all): Set<Int> =
        pool.filter(matcher(q.copy(numbers = q.numbers - stat))).mapNotNullTo(mutableSetOf()) { c -> value(c, stat)?.coerceAtMost(stat.max) }

    // "4", "4+", "2-4", "might 5+", "energy <= 3"
    private val numberSearch = Regex("""(energy|might|power|e|m|p)?\s*(<=|>=|≤|≥|<|>|=)?\s*(\d{1,2})\s*(\+|[-–]\s*(\d{1,2}))?""", RegexOption.IGNORE_CASE)

    /** The number ranges the typed text could mean, one per stat; null when it isn't about a number. */
    private fun typedNumbers(text: String): Map<Stat, IntRange>? {
        val (stat, compare, number, plus, to) = (numberSearch.matchEntire(text) ?: return null).destructured
        val v = number.toInt()
        val range = when {
            compare == "<=" || compare == "≤" -> 0..v
            compare == "<" -> 0..v - 1
            compare == ">" -> v + 1..99
            compare == ">=" || compare == "≥" || plus == "+" -> v..99
            to.isNotEmpty() -> minOf(v, to.toInt())..maxOf(v, to.toInt())
            else -> v..v
        }
        if (range.isEmpty()) return emptyMap()
        return listOf(Stat.ENERGY, Stat.MIGHT, Stat.POWER).filter { it.label.startsWith(stat, ignoreCase = true) }
            .associateWith { range.first.coerceAtMost(it.max)..range.last.coerceAtMost(it.max) }
    }

    /**
     * What the text typed in the search box could mean as a filter, for one tap: a number (each stat), or a
     * tag, keyword, set or rarity with a word starting with it ("ion" offers Ionia, not Reaction), then the
     * words in the rules text. Only filters that leave some card of [pool].
     */
    fun suggest(q: CardQuery, pool: List<Card> = all, max: Int = 7): List<FilterSuggestion> {
        val t = q.text.trim()
        val rest = q.copy(text = "")
        fun option(label: String, next: CardQuery) = FilterSuggestion(label, pool.count(matcher(next)), next)
        typedNumbers(t)?.let { found ->
            return found.map { (s, r) -> option(s.text(r), rest.copy(numbers = q.numbers + (s to r))) }.filter { it.count > 0 }
        }
        if (t.length < 2) return emptyList()
        val named = tagFilters(t, rest, pool).map { option(it.name, rest.toggled(it)) } +
            sets.filter { it !in q.sets && wordStarts(it, t) }.map { option(it, rest.copy(sets = q.sets + it)) } +
            rarities.filter { it !in q.rarities && wordStarts(it, t) }.map { option(it.capitalised(), rest.copy(rarities = q.rarities + it)) }
        val inText = if (t.length < 3) emptyList() else listOf(option("“${t.lowercase()}” in text", rest.copy(rulesText = "${q.rulesText} $t".trim())))
        return (named.sortedWith(compareBy({ !it.label.startsWith(t, ignoreCase = true) }, { -it.count }, { it.label })).take(max) + inText).filter { it.count > 0 }
    }

    /**
     * A card's value for [stat], or null when it has none (it then never matches that stat, like
     * Scryfall). A card with an energy cost but no power cost has power 0.
     */
    fun value(card: Card, stat: Stat): Int? = when (stat) {
        Stat.ENERGY -> card.energy
        Stat.POWER -> card.power ?: if (card.energy != null) 0 else null
        Stat.MIGHT -> card.might
    }

    /** The test for [q], prepared once for a whole list of cards. */
    fun matcher(q: CardQuery): (Card) -> Boolean {
        val text = q.text.trim()
        val words = q.rulesText.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val (anyOf, allOf) = q.tags.partition { it in regions }
        return { c ->
            c.type in q.type.types &&
                (q.domains.isEmpty() || c.domainList.any { it in q.domains }) &&
                (text.isEmpty() || c.name.contains(text, ignoreCase = true)) &&
                (anyOf.isEmpty() || anyOf.any { it in c.tags }) && c.tags.containsAll(allOf) &&
                c.keywords.containsAll(q.keywords) &&
                (q.sets.isEmpty() || c.set in q.sets) && (q.rarities.isEmpty() || c.rarity in q.rarities) &&
                q.numbers.all { (s, range) -> value(c, s)?.let { it.coerceAtMost(s.max) in range } ?: false } &&
                (words.isEmpty() || (plainIndex.value[c.slug] ?: plainText(c).lowercase()).let { t -> words.all { it in t } })
        }
    }

    /** The cards of [pool] matching [q], in its sort order (cards without an energy cost last when sorting by energy). */
    fun search(q: CardQuery, pool: List<Card> = all): List<Card> {
        val byNumber = compareBy<Card>({ setRank(it.set) }, { it.code ?: "" }, { it.name })
        val order = when (q.sort) {
            CardSort.ENERGY -> compareBy<Card>({ it.energy ?: Int.MAX_VALUE }, { it.name })
            CardSort.NAME -> compareBy { it.name }
            CardSort.SET -> byNumber
        }
        return pool.filter(matcher(q)).sortedWith(order)
    }
}

/** Card rules text split into what to draw: words (plain, keyword, reminder) and symbols. */
object RulesText {
    sealed interface Part
    data class Words(val text: String, val keyword: Boolean = false, val reminder: Boolean = false) : Part
    data class Energy(val amount: Int) : Part
    data class Rune(val domain: Domain?) : Part // null = any domain
    data object Might : Part
    data object Exhaust : Part

    private val token = Regex(""":rb_([a-z0-9_]+):""")
    private val arrow = Regex("""\[>](\s*\[>>])?""")

    /**
     * OpenRift's markup: `[Keyword]`, `_(reminder text)_` and `:rb_…:` symbols (energy_N, might, exhaust,
     * rune_<domain>, rune_rainbow). Unknown symbols are dropped rather than shown as code.
     */
    fun parse(text: String): List<Part> {
        val out = mutableListOf<Part>()
        var reminder = false
        var i = 0
        val buf = StringBuilder()
        var keyword = false
        fun flush() { if (buf.isNotEmpty()) { out += Words(buf.toString(), keyword, reminder); buf.clear() } }
        while (i < text.length) {
            when {
                text.startsWith("_(", i) -> { flush(); reminder = true; buf.append('('); i += 2 }
                text.startsWith(")_", i) && reminder -> { buf.append(')'); flush(); reminder = false; i += 2 }
                // "[Reaction][>]": the arrow that ends the printed keyword's tag.
                arrow.matchAt(text, i) != null -> {
                    val m = arrow.matchAt(text, i)!!
                    flush()
                    // "[Empowered][>][>>][Deathknell]": a keyword inside a keyword.
                    out += Words(if (m.groupValues[1].isEmpty()) " ›" else " › ", keyword = true, reminder)
                    i += m.value.length
                }
                text[i] == '[' && !keyword -> { flush(); keyword = true; i++ }
                text[i] == ']' && keyword -> { flush(); keyword = false; i++ }
                text[i] == ':' && token.matchAt(text, i) != null -> {
                    val m = token.matchAt(text, i)!!
                    flush()
                    symbol(m.groupValues[1])?.let { out += it }
                    i += m.value.length
                }
                else -> { buf.append(text[i]); i++ }
            }
        }
        flush()
        return out
    }

    private fun symbol(name: String): Part? = when {
        name == "might" -> Might
        name == "exhaust" -> Exhaust
        name.startsWith("energy_") -> name.removePrefix("energy_").toIntOrNull()?.let { Energy(it) }
        name == "rune_rainbow" -> Rune(null)
        name.startsWith("rune_") -> Domain.entries.firstOrNull { it.name.equals(name.removePrefix("rune_"), true) }?.let { Rune(it) }
        else -> null
    }
}
