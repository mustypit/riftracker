package io.github.mustypit.rifttracker.data

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.mustypit.rifttracker.game.Battlefields
import io.github.mustypit.rifttracker.game.Cards
import io.github.mustypit.rifttracker.game.Legends
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File
import io.github.mustypit.rifttracker.game.Prices

/**
 * Card updates from OpenRift with a fake network: checked when the app opens but at most hourly,
 * ETag sent so unchanged data costs a 304, saved and installed, failures keep what's there, card
 * pictures fetched one at a time and kept, new legends' art cropped.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class CardUpdatesTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val sample = javaClass.getResource("/openrift/catalog_sample.json")!!.readBytes()
    private val requests = mutableListOf<Pair<String, Map<String, String>>>()
    private var catalogReply: (Map<String, String>) -> CardUpdates.Response = { CardUpdates.Response(200, sample, "\"e1\"") }
    // No prices unless a test serves them (keeps the card tests' counts simple).
    private var historyReply: () -> CardUpdates.Response = {
        CardUpdates.Response(200, javaClass.getResource("/openrift/price_history_sample.json")!!.readBytes(), null)
    }
    private var pricesReply: (Map<String, String>) -> CardUpdates.Response = { CardUpdates.Response(404, null, null) }

    private fun picture(w: Int, h: Int): ByteArray =
        ByteArrayOutputStream().also { Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()

    @Before
    fun setUp() {
        File(context.filesDir, "openrift").deleteRecursively(); File(context.filesDir, "openrift-prices.json").delete()
        context.getSharedPreferences("card_updates", Context.MODE_PRIVATE).edit().clear().commit()
        CardUpdates.minLegends = 1; CardUpdates.minCards = 1
        CardUpdates.fetch = { url, headers ->
            requests += url to headers
            when {
                url == CardUpdates.CATALOG_URL -> catalogReply(headers)
                url == CardUpdates.PRICES_URL -> pricesReply(headers)
                url == CardUpdates.HISTORY_URL + "p7" + CardUpdates.HISTORY_RANGE -> historyReply()
                url.endsWith("-full.webp") -> CardUpdates.Response(200, picture(300, 420), null) // a portrait card
                url.contains("img-axe") -> CardUpdates.Response(404, null, null) // OpenRift has no picture
                url.endsWith("-400w.webp") -> CardUpdates.Response(200, picture(40, 56), null)
                else -> CardUpdates.Response(404, null, null)
            }
        }
    }

    @After
    fun tearDown() {
        CardUpdates.resetForTests()
        Cards.resetForTests(); Legends.resetForTests(); Battlefields.resetForTests()
    }

    private fun check(now: Long, force: Boolean = false) = runBlocking { CardUpdates.check(context, now, force) }
    private fun catalogRequests() = requests.filter { it.first == CardUpdates.CATALOG_URL }

    @Test
    fun pricesComeWithTheCheck() {
        pricesReply = { CardUpdates.Response(200, """{"prices":{"p7":{"cardmarket":380}}}""".encodeToByteArray(), "\"pe1\"") }
        CardUpdates.installStartup(context)
        check(now = 1_000)
        assertEquals(380, Prices.byPrinting["p7"]?.cents)
        // Saved for the next start, and asked again with the ETag an hour later.
        Prices.byPrinting = emptyMap()
        CardUpdates.installStartup(context)
        assertEquals(380, Prices.byPrinting["p7"]?.cents)
        pricesReply = { CardUpdates.Response(304, null, null) }
        check(now = 1_000 + 61 * 60_000)
        assertEquals("\"pe1\"", requests.last { it.first == CardUpdates.PRICES_URL }.second["If-None-Match"])
        assertEquals(380, Prices.byPrinting["p7"]?.cents)
        Prices.byPrinting = emptyMap()
    }

    @Test
    fun priceHistoryIsAskedForOncePerDay() {
        fun history(now: Long, id: String = "p7") = runBlocking { CardUpdates.priceHistory(id, now) }
        fun asked() = requests.count { it.first.startsWith(CardUpdates.HISTORY_URL) }
        val h = history(now = 1_000)!!
        assertEquals(150, h.points.size)
        assertEquals("https://www.cardmarket.com/en/Riftbound/Products?idProduct=867530&language=2", h.url)
        assertEquals(h, CardUpdates.histories.value["p7"])
        assertTrue(requests.last().second.getValue("User-Agent").contains("github.com/mustypit/riftracker"))
        // Kept for a day, then asked again; a failure keeps the one we have.
        history(now = 1_000 + 23 * 3_600_000L)
        assertEquals(1, asked())
        historyReply = { CardUpdates.Response(500, null, null) }
        assertEquals(h, history(now = 1_000 + 25 * 3_600_000L))
        assertEquals(2, asked())
        // Unknown printings and odd ids give nothing.
        assertNull(history(now = 1_000, id = "unknown"))
        assertNull(history(now = 1_000, id = "../x"))
        assertEquals(3, asked())
    }

    @Test
    fun downloadsSavesAndInstallsNewCards() {
        CardUpdates.installStartup(context)
        check(now = 1_000)
        val first = catalogRequests().single()
        assertTrue(first.second.getValue("User-Agent").startsWith("RiftTracker/"))
        assertTrue(first.second.getValue("User-Agent").contains("github.com/mustypit/riftracker"))
        assertFalse("no ETag before there's data", "If-None-Match" in first.second)
        // Installed now, and saved for the next start.
        assertNotNull(Cards.bySlug("chemtech-enforcer"))
        assertNotNull(Legends.byName("Nova"))
        assertEquals(1_000L, CardUpdates.status.value.updatedAt)
        assertEquals(1, CardUpdates.version.value)
        assertTrue(File(context.filesDir, "openrift/cards.json").exists())
        // A brand-new legend's art was cropped from its card and kept (one per new legend, no bulk).
        assertNotNull(CardUpdates.art(context, "legends", "nova"))
        // Next start: the saved data, without the network.
        Cards.resetForTests(); Legends.resetForTests()
        CardUpdates.installStartup(context)
        assertNotNull(Cards.bySlug("chemtech-enforcer"))
        assertEquals(1_000L, CardUpdates.status.value.updatedAt)
    }

    @Test
    fun checksAtMostHourlyAndSendsTheEtag() {
        check(now = 1_000)
        check(now = 1_000 + 10 * 60_000) // opened again 10 minutes later: no request
        assertEquals(1, catalogRequests().size)
        catalogReply = { CardUpdates.Response(304, null, null) }
        check(now = 1_000 + 61 * 60_000) // an hour later: asks, with the ETag
        assertEquals("\"e1\"", catalogRequests().last().second["If-None-Match"])
        assertEquals(2, catalogRequests().size)
        assertEquals(1, CardUpdates.version.value) // nothing new installed
        assertEquals(1_000L, CardUpdates.status.value.updatedAt)
        // "Check now" asks even within the hour.
        check(now = 1_000 + 62 * 60_000, force = true)
        assertEquals(3, catalogRequests().size)
    }

    @Test
    fun failuresKeepTheCurrentData() {
        check(now = 1_000)
        catalogReply = { CardUpdates.Response(503, null, null) }
        check(now = 5_000_000, force = true)
        assertTrue(CardUpdates.status.value.failed)
        assertNotNull(Cards.bySlug("chemtech-enforcer"))
        // Too little data (something's off upstream) is ignored too.
        CardUpdates.minLegends = 20
        catalogReply = { CardUpdates.Response(200, sample, "\"e2\"") }
        check(now = 9_000_000, force = true)
        assertTrue(CardUpdates.status.value.failed)
        assertEquals(1_000L, CardUpdates.status.value.updatedAt)
        // And no network at all.
        CardUpdates.fetch = { _, _ -> throw java.io.IOException("offline") }
        check(now = 13_000_000, force = true)
        assertTrue(CardUpdates.status.value.failed)
        assertNotNull(Cards.bySlug("chemtech-enforcer"))
    }

    @Test
    fun cardPicturesAreFetchedOnceWhenShown() {
        check(now = 1_000)
        requests.clear()
        val bytes = CardUpdates.cardImage(context, "chemtech-enforcer.webp")
        assertNotNull(bytes)
        assertEquals(listOf("https://openrift.app/media/cards/img-unit-new-400w.webp"), requests.map { it.first })
        // Kept: the second time comes from the phone.
        CardUpdates.cardImage(context, "chemtech-enforcer.webp")
        assertEquals(1, requests.size)
        // A picture OpenRift doesn't have is asked for once, not every time the card is drawn.
        requests.clear()
        repeat(3) { assertNull(CardUpdates.cardImage(context, "draven-s-axe.webp")) }
        assertEquals(1, requests.size)
        // A card the app doesn't know: nothing to fetch.
        assertNull(CardUpdates.cardImage(context, "no-such-card.webp"))
    }

    /** An app update that reads more from the catalog downloads it again, even when OpenRift has nothing new. */
    @Test
    fun aNewImportFormatDownloadsAgain() {
        CardUpdates.installStartup(context)
        check(now = 1_000)
        check(now = 2_000)
        assertEquals("nothing within the hour", 1, catalogRequests().size)
        context.getSharedPreferences("card_updates", Context.MODE_PRIVATE).edit().putInt("format", CardUpdates.FORMAT - 1).commit()
        check(now = 3_000)
        assertEquals(2, catalogRequests().size)
        assertFalse("in full, without the ETag", "If-None-Match" in catalogRequests().last().second)
        check(now = 4_000)
        assertEquals("then hourly again", 2, catalogRequests().size)
    }

    @Test
    fun aBrokenSavedFileFallsBackToTheBundledCards() {
        File(context.filesDir, "openrift").mkdirs()
        File(context.filesDir, "openrift/cards.json").writeText("[{\"slug\": ")
        CardUpdates.installStartup(context)
        assertTrue(Cards.all.size > 500)
    }

    /** The screen that started a check can go away (rotation): the check still finishes and installs. */
    @Test
    fun aCheckFinishesWhenItsScreenCloses() = runBlocking {
        CardUpdates.installStartup(context)
        lateinit var job: Job
        val reply = catalogReply
        catalogReply = { job.cancel(); reply(it) }
        job = launch(start = CoroutineStart.LAZY) { CardUpdates.check(context, 1_000) }
        job.start(); job.join()
        assertFalse(CardUpdates.status.value.failed)
        assertEquals(1_000L, CardUpdates.status.value.updatedAt)
        assertNotNull(Cards.bySlug("chemtech-enforcer"))
        assertEquals(1, CardUpdates.version.value)
    }
}
