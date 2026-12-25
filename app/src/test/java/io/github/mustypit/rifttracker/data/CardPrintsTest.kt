package io.github.mustypit.rifttracker.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.mustypit.rifttracker.game.Card
import io.github.mustypit.rifttracker.game.CardMatcher
import io.github.mustypit.rifttracker.game.CardPrint
import io.github.mustypit.rifttracker.game.Cards
import io.github.mustypit.rifttracker.game.Picture
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs
import kotlin.random.Random

/** The scanner against the shipped card library, with made-up photos: tilted, off-centre, tinted, dim, noisy. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class CardPrintsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun recognisesCardsAndNothingElse() = runBlocking {
        CardUpdates.installStartup(context)
        val known = CardPrints.load(context)
        assertEquals("a print of every printing", Cards.all.flatMap { c -> c.printings.map { it.imageId } }.toSet(), known.prints.keys)

        val matcher = CardMatcher(known.prints) { known.cards.getValue(it).slug }
        val random = Random(3)
        val picked = Cards.all.shuffled(random).take(30) + Cards.all.filter { it.landscape }.take(4)
        val wrong = mutableListOf<String>(); var found = 0
        picked.forEachIndexed { i, c ->
            val m = matcher.match(photo(c, random, upsideDown = i % 6 == 0))
            if (m != null) { if (known.cards.getValue(m.key).slug == c.slug) found++ else wrong += "${c.name} -> $m" }
        }
        assertEquals("never the wrong card", emptyList<String>(), wrong)
        assertTrue("$found of ${picked.size} recognised", found >= picked.size * 9 / 10)

        assertNull("an empty table", matcher.match(Picture(240, 320, IntArray(240 * 320) { 0x806040 })))
        assertNull("noise", matcher.match(Picture(240, 320, IntArray(240 * 320) { random.nextInt() })))
    }

    /** build_card_prints.py and the phone's own code must agree, upright and landscape. */
    @Test
    fun shippedPrintsMatchThePhones() = runBlocking {
        CardUpdates.installStartup(context)
        val shipped = CardPrints.load(context).prints
        (Cards.all.filter { !it.landscape }.take(20) + Cards.all.filter { it.landscape }.take(5)).forEach { c ->
            val here = CardPrint.of(context.assets.open("cards/${c.image}").use { BitmapFactory.decodeStream(it) }.toPicture())
            val there = shipped.getValue(c.printings.first().imageId)
            val off = here.indices.sumOf { abs(here[it] - there[it]) } / here.size.toDouble()
            assertTrue("${c.name}: $off off", off < 2)
        }
    }

    @Test
    fun aCardFromALaterUpdateGetsItsPrintOnThePhone() = runBlocking {
        Cards.install("""[{"slug":"new","name":"New","type":"unit","image":"abandon.webp","printings":[{"code":"NEW-001","imageId":"new-picture"}]}]""")
        File(context.cacheDir, "card-prints.bin").delete()
        var made = 0
        assertEquals(setOf("new-picture"), CardPrints.load(context) { made++ }.prints.keys)
        assertEquals("the second time it comes from the cache", setOf("new-picture"), CardPrints.load(context) { made++ }.prints.keys)
        assertEquals(1, made)
    }

    private fun photo(c: Card, random: Random, upsideDown: Boolean): Picture {
        fun r(by: Float) = (random.nextFloat() - 0.5f) * 2 * by
        val card = context.assets.open("cards/${c.image}").use { BitmapFactory.decodeStream(it) }
        val out = Bitmap.createBitmap(240, 320, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out).apply { drawColor(0xFF000000.toInt() or random.nextInt(0xFFFFFF)) }
        val w = 240 * CardMatcher.GUIDE_WIDTH * (0.95f + r(0.08f)); val h = w * CardMatcher.CARD_RATIO
        val iw = card.width.toFloat(); val ih = card.height.toFloat()
        // The card's corners on the frame, each off by a little; battlefields lie on their side.
        val to = listOf(-w to -h, w to -h, w to h, -w to h).map { (x, y) -> 120 + x / 2 + r(4f) to 160 + y / 2 + r(4f) }
        val turn = (if (upsideDown) 2 else 0) + (if (c.landscape) 1 else 0)
        val corners = (to.drop(turn) + to.take(turn)).flatMap { listOf(it.first, it.second) }.toFloatArray()
        val place = Matrix().apply { setPolyToPoly(floatArrayOf(0f, 0f, iw, 0f, iw, ih, 0f, ih), 0, corners, 0, 4); postTranslate(r(8f), r(8f)) }
        val light = 0.8f + r(0.25f)
        val tint = ColorMatrix().apply { setScale(light * (1 + r(0.15f)), light, light * (1 + r(0.15f)), 1f) }
        canvas.drawBitmap(card, place, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply { colorFilter = ColorMatrixColorFilter(tint) })
        val p = out.toPicture()
        for (i in p.pixels.indices) {
            val n = r(10f).toInt()
            fun ch(shift: Int) = ((p.pixels[i] shr shift and 255) + n).coerceIn(0, 255) shl shift
            p.pixels[i] = ch(16) or ch(8) or ch(0)
        }
        return p
    }
}
