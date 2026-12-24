package io.github.mustypit.rifttracker.game

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

/** The card library, against the cards.json the app ships. */
class CardsTest {
    private val dir = File("src/main/assets/cards")

    @Before fun load() = Cards.install(File(dir, "cards.json").readText())
    @After fun reset() = Cards.resetForTests()

    @Test
    fun shippedLibraryIsComplete() {
        assertTrue("over a thousand cards", Cards.all.size > 1000)
        assertEquals("slugs are unique", Cards.all.size, Cards.all.map { it.slug }.toSet().size)
        assertFalse("rules reminders and tokens aren't cards", Cards.all.any { it.type == "other" })
        val missing = Cards.all.filter { it.image == null || !File(dir, it.image!!).exists() }
        assertTrue("every card has its picture: missing ${missing.take(5).map { it.slug }}", missing.isEmpty())
        assertEquals("newest set first", "Radiance", Cards.sets.first())
    }

    private fun find(q: CardQuery) = Cards.search(q)

    @Test
    fun filtersAndSearch() {
        val units = find(CardQuery(type = CardType.UNITS))
        assertTrue(units.isNotEmpty() && units.all { it.type == "unit" })
        val furyMind = find(CardQuery(domains = setOf(Domain.FURY, Domain.MIND)))
        assertTrue(furyMind.all { c -> c.domainList.any { it == Domain.FURY || it == Domain.MIND } })
        assertTrue("a two-domain legend counts for either", furyMind.any { it.name == "Boy Who Shattered Time" })
        assertTrue("search by name", find(CardQuery("kai'sa, surv")).any { it.name == "Kai'Sa, Survivor" })
        val shadow = find(CardQuery("shadow"))
        assertTrue("the search box looks at names only", shadow.isNotEmpty() && shadow.all { it.name.contains("shadow", ignoreCase = true) })
        assertTrue("so a legend isn't found by its champion's name", find(CardQuery("ekko", type = CardType.LEGENDS)).isEmpty())
        assertTrue("tags find it", find(CardQuery(tags = setOf("Ekko"), type = CardType.LEGENDS)).any { it.name == "Boy Who Shattered Time" })
        assertTrue("nothing for nonsense", find(CardQuery("zzzzqq")).isEmpty())
        val bySet = find(CardQuery(sort = CardSort.SET))
        assertEquals("Radiance first when sorted by set", "Radiance", bySet.first().set)
        val byEnergy = find(CardQuery())
        assertEquals("cheapest first", byEnergy.mapNotNull { it.energy }, byEnergy.mapNotNull { it.energy }.sorted())
        assertTrue("cards without a cost come last", byEnergy.dropWhile { it.energy != null }.all { it.energy == null })
    }

    private fun suggest(text: String, q: CardQuery = CardQuery()) = Cards.suggest(q.copy(text = text))
    private fun labels(text: String, q: CardQuery = CardQuery()) = suggest(text, q).map { it.label }

    @Test
    fun typingSuggestsFilters() {
        val ion = suggest("ion")
        assertEquals("a name starting with it comes first", "Ionia", ion.first().label)
        assertEquals("the box is cleared and the filter is on", CardQuery(tags = setOf("Ionia")), ion.first().next)
        assertTrue("keywords too", suggest("shi").any { it.next.keywords == setOf("Shield") })
        assertTrue("a word inside the name counts as a start", "Shadow Isles" in labels("isles"))
        assertTrue("the whole name can be typed", "Shadow Isles" in labels("shadow is"))
        assertTrue("only word starts, not the middle of a word", "Reaction" !in labels("ion"))
        assertTrue("one letter is too little", labels("i").isEmpty())
        assertTrue("picked ones aren't offered again", "Ionia" !in labels("ion", CardQuery(tags = setOf("Ionia"))))
        assertEquals(CardQuery(sets = setOf("Unleashed")), suggest("unl").first { it.label == "Unleashed" }.next)
        assertEquals(CardQuery(rarities = setOf("epic")), suggest("epi").first { it.label == "Epic" }.next)
        assertEquals("rules text comes last", "“draw” in text", labels("draw").last())
        assertEquals("added to the text already there", "buff draw", suggest("draw", CardQuery(rulesText = "buff")).last().next.rulesText)
        // Every count is what tapping it finds, also on top of other filters; nothing leads to an empty page.
        val on = CardQuery(type = CardType.UNITS, tags = setOf("Noxus"), numbers = mapOf(Stat.MIGHT to 4..6))
        listOf("ion", "sh", "un", "4", "ra", "dra", "energy 2-4").forEach { t ->
            suggest(t, on).forEach { assertTrue("$t: ${it.label}", it.count > 0 && it.count == find(it.next).size) }
            assertTrue(suggest(t, on).size <= 8)
        }
    }

    @Test
    fun typingANumberOffersStats() {
        assertEquals(listOf("Energy 4", "Might 4", "Power 4+"), labels("4"))
        assertEquals(listOf("Might 5+"), labels("might 5+"))
        assertEquals(listOf("Energy 2–4"), labels("energy 4-2"))
        assertEquals(listOf("Energy 0–3"), labels("e <= 3"))
        assertEquals(listOf("Might 0–2"), labels("Might<3"))
        assertEquals(listOf("Might 6+"), labels("might > 5"))
        assertEquals("above the row's end it's the last number", listOf("Energy 8+"), labels("energy 12"))
        assertTrue("less than nothing", labels("might < 0").isEmpty())
        assertEquals("replaces that stat's numbers", mapOf(Stat.MIGHT to 5..8), suggest("might 5+", CardQuery(numbers = mapOf(Stat.MIGHT to 1..1))).single().next.numbers)
    }

    @Test
    fun countsInTheFilterSheet() {
        val q = CardQuery(type = CardType.UNITS, tags = setOf("Ionia"), numbers = mapOf(Stat.ENERGY to 3..5), sets = setOf("Origins"))
        val offered = Cards.tagFilters(q = q)
        assertTrue(offered.isNotEmpty() && offered.none { it.name == "Ionia" })
        val regions = setOf("Noxus", "Bilgewater", "Demacia", "Shurima", "Bandle City", "Shadow Isles", "Freljord", "Piltover", "Mount Targon", "Zaun", "The Void", "Ixtal")
        offered.forEach { f ->
            // A region counts its own cards (it's an alternative to Ionia), anything else narrows.
            val with = if (f.name in regions) q.copy(tags = setOf(f.name)) else q.toggled(f)
            assertEquals(f.name, find(with).size, f.count)
        }
        assertEquals("most common first", offered.map { it.count }.sortedDescending(), offered.map { it.count })
        Cards.sets.forEach { assertEquals(find(q.copy(sets = setOf(it))).size, Cards.setCounts(q)[it] ?: 0) }
        Cards.rarities.forEach { assertEquals(find(q.copy(rarities = setOf(it))).size, Cards.rarityCounts(q)[it] ?: 0) }
        Stat.entries.forEach { s ->
            (0..s.max).forEach { v -> assertEquals("$s $v", find(q.copy(numbers = q.numbers + (s to v..v))).isNotEmpty(), v in Cards.numbersLeft(q, s)) }
        }
        val fields = Cards.all.filter { it.type == "battlefield" }
        assertTrue("only counts the cards given", Cards.tagFilters(pool = fields).all { f -> f.count <= fields.size })
    }

    @Test
    fun removingAFilter() {
        val q = CardQuery(tags = setOf("Ionia"), keywords = setOf("Tank"), numbers = mapOf(Stat.MIGHT to 5..8), sets = setOf("Origins"), rarities = setOf("rare"), rulesText = "draw")
        assertEquals(listOf("Might 5+", "Text: “draw”", "Ionia", "Tank", "Origins", "Rare"), q.active().map { it.label })
        assertEquals("taking them off one by one ends with none", CardQuery(), generateSequence(q) { it.active().firstOrNull()?.without }.last())
    }

    @Test
    fun rulesTextAndTags() {
        val draw2 = find(CardQuery(rulesText = "draw 2"))
        assertTrue(draw2.isNotEmpty())
        assertTrue("all words, any order", draw2.all { Cards.plainText(it).lowercase().let { t -> "draw" in t && "2" in t } })
        assertEquals("word order doesn't matter", draw2.toSet(), find(CardQuery(rulesText = "2 DRAW")).toSet())
        assertTrue("symbols count as words", find(CardQuery(rulesText = "might")).any { ":rb_might:" in it.text })
        assertTrue("markup isn't searchable", find(CardQuery(rulesText = "rb_")).isEmpty())
        val poro = find(CardQuery(tags = setOf("Poro")))
        assertTrue(poro.isNotEmpty() && poro.all { "Poro" in it.tags })
        // Two regions: cards from either. A region and a species: both.
        val either = find(CardQuery(tags = setOf("Ionia", "Noxus")))
        assertEquals(Cards.all.count { "Ionia" in it.tags || "Noxus" in it.tags }, either.size)
        val ionianFae = find(CardQuery(tags = setOf("Ionia", "Fae")))
        assertTrue(ionianFae.isNotEmpty() && ionianFae.all { "Ionia" in it.tags && "Fae" in it.tags })
        assertTrue(find(CardQuery(sets = setOf("Origins", "Radiance"), rarities = setOf("epic"))).let { l -> l.isNotEmpty() && l.all { it.set in setOf("Origins", "Radiance") && it.rarity == "epic" } })
    }

    @Test
    fun statFiltersCombine() {
        val between = find(CardQuery(numbers = mapOf(Stat.MIGHT to 4..6)))
        assertEquals("every card with might 4, 5 or 6 is found", Cards.all.filter { it.might in 4..6 }.toSet(), between.toSet())
        assertEquals("the last number means that and more", Cards.all.count { (it.energy ?: 0) >= 8 }, find(CardQuery(numbers = mapOf(Stat.ENERGY to 8..8))).size)
        // Tapping the row: one, a range, one again, none.
        assertEquals(4..4, Stat.MIGHT.tapped(null, 4))
        assertEquals(2..4, Stat.MIGHT.tapped(4..4, 2))
        assertEquals(3..3, Stat.MIGHT.tapped(2..4, 3))
        assertEquals(null, Stat.MIGHT.tapped(3..3, 3))
        // A card with an energy cost but no power cost has power 0; legends have neither.
        val power0 = find(CardQuery(numbers = mapOf(Stat.POWER to 0..0)))
        assertTrue(power0.isNotEmpty() && power0.all { it.energy != null && (it.power ?: 0) == 0 })
        assertTrue(power0.none { it.type == "legend" })
        // Stats with other filters, and keywords: a card needs every keyword picked.
        val shieldTank = find(CardQuery(keywords = setOf("Shield", "Tank")))
        assertTrue(shieldTank.all { "Shield" in it.keywords && "Tank" in it.keywords })
        assertTrue(find(CardQuery(keywords = setOf("Shield"))).size >= shieldTank.size)
        val cheapFury = find(CardQuery(domains = setOf(Domain.FURY), type = CardType.UNITS, numbers = mapOf(Stat.ENERGY to 0..2)))
        assertTrue(cheapFury.isNotEmpty() && cheapFury.all { it.type == "unit" && Domain.FURY in it.domainList && it.energy!! <= 2 })
    }

    @Test
    fun rulesTextBecomesWordsAndSymbols() {
        val parts = RulesText.parse("[Accelerate] _(You may pay :rb_energy_1: :rb_rune_fury: as an additional cost.)_ :rb_exhaust:: +2 :rb_might:, :rb_rune_rainbow: :rb_unknown:")
        assertEquals(RulesText.Words("Accelerate", keyword = true), parts[0])
        assertTrue((parts[2] as RulesText.Words).reminder)
        assertTrue(RulesText.Energy(1) in parts)
        assertTrue(RulesText.Rune(Domain.FURY) in parts)
        assertTrue(RulesText.Rune(null) in parts)
        assertTrue(RulesText.Exhaust in parts && RulesText.Might in parts)
        assertEquals("Reaction › Kill this", RulesText.parse("[Reaction][>] Kill this").joinToString("") { (it as RulesText.Words).text })
        assertEquals("Empowered › Deathknell › Draw", RulesText.parse("[Empowered][>][>>][Deathknell][>] Draw").joinToString("") { (it as RulesText.Words).text })
        assertFalse("no raw codes left", parts.filterIsInstance<RulesText.Words>().any { ":rb_" in it.text })
        // Every symbol on every shipped card is one we can draw.
        val leftovers = Cards.all.filter { c -> RulesText.parse(c.text).filterIsInstance<RulesText.Words>().any { ":rb_" in it.text } }
        assertTrue(leftovers.map { it.slug }.toString(), leftovers.isEmpty())
    }
}
