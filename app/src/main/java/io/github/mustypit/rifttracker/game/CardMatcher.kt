package io.github.mustypit.rifttracker.game

import java.util.stream.IntStream
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** A small RGB picture (0xRRGGBB per pixel, any alpha ignored): a camera frame or a card's picture. */
class Picture(val width: Int, val height: Int, val pixels: IntArray) {
    init { require(pixels.size == width * height) { "${pixels.size} pixels for ${width}x$height" } }

    /** Turned a quarter clockwise. */
    fun turned() = Picture(height, width, IntArray(pixels.size) { i -> pixels[(height - 1 - i % height) * width + i / height] })
}

/**
 * What a card looks like, as a [GX]×[GY] grid of brightness and two colour differences. Each of the three
 * is measured against its own average over the card, so the light's strength and tint drop out.
 */
object CardPrint {
    const val GX = 16
    const val GY = 22
    const val CELLS = GX * GY
    const val SIZE = CELLS * 3
    /** Colours count a little less than brightness: cameras shift them more. */
    private val WEIGHT = floatArrayOf(1f, 0.7f, 0.7f)
    /** Values this many deviations off are cut, so a glare spot can't outweigh the rest of the card. */
    private const val CUT = 2.5f

    /** The print of an upright card filling the whole [p]; a landscape card is turned a quarter first. */
    fun of(p: Picture): ByteArray {
        val card = if (p.width > p.height) p.turned() else p
        val v = FloatArray(SIZE)
        for (gy in 0 until GY) for (gx in 0 until GX) {
            val x0 = gx * card.width / GX; val x1 = maxOf(x0 + 1, (gx + 1) * card.width / GX)
            val y0 = gy * card.height / GY; val y1 = maxOf(y0 + 1, (gy + 1) * card.height / GY)
            var r = 0L; var g = 0L; var b = 0L
            for (y in y0 until y1) for (x in x0 until x1) {
                val c = card.pixels[y * card.width + x]
                r += c shr 16 and 255; g += c shr 8 and 255; b += c and 255
            }
            val n = ((x1 - x0) * (y1 - y0)).toFloat()
            put(v, gy * GX + gx, CELLS, r / n, g / n, b / n)
        }
        normalise(v, CELLS)
        return ByteArray(SIZE) { (v[it] * 50f).roundToInt().toByte() }
    }

    internal fun put(v: FloatArray, cell: Int, cells: Int, r: Float, g: Float, b: Float) {
        val y = 0.299f * r + 0.587f * g + 0.114f * b
        v[cell] = y; v[cells + cell] = r - y; v[2 * cells + cell] = b - y
    }

    /** Each channel to deviations from its mean, cut at [CUT] and weighted. */
    internal fun normalise(v: FloatArray, cells: Int) {
        for (ch in 0..2) {
            val from = ch * cells
            var sum = 0f; for (i in from until from + cells) sum += v[i]
            val mean = sum / cells
            var sq = 0f; for (i in from until from + cells) { val d = v[i] - mean; sq += d * d }
            // A nearly flat channel is noise: don't blow it up.
            val k = 1f / maxOf(sqrt(sq / cells), 3f)
            for (i in from until from + cells) v[i] = ((v[i] - mean) * k).coerceIn(-CUT, CUT) * WEIGHT[ch]
        }
    }
}

/** A card found in a camera frame: which entry, how alike (0–1) and how far ahead of the next different card. */
data class CardMatch(val key: String, val score: Float, val lead: Float)

/**
 * Finds which known card a camera frame shows, on the phone alone. The card should roughly fill the guide
 * (the middle [GUIDE_WIDTH] of the frame); the search tries it a little higher, lower, bigger, smaller, turned and
 * upside down against every known print on a coarse grid, then nudges the best few into place on the fine one.
 * Nothing is recognised unless it's alike enough and clearly ahead of every other card.
 *
 * [prints] are key → print; [cardOf] tells which keys are the same card. Printings of a
 * card that look the same (a promo stamp, a signature) can't be told apart: the one earlier in [prints] is taken.
 */
class CardMatcher(prints: Map<String, ByteArray>, private val cardOf: (String) -> String = { it }) {
    private val keys = prints.keys.toTypedArray()
    private val cards = Array(keys.size) { cardOf(keys[it]) }
    private val fine = Array(keys.size) { unit(FloatArray(CardPrint.SIZE).also { v -> prints.getValue(keys[it]).forEachIndexed { i, b -> v[i] = b.toFloat() } }) }
    private val coarse = Array(keys.size) { unit(halve(fine[it])) }

    private class Pose(val x: Float, val y: Float, val w: Float, val turn: Float, val leanX: Float = 0f, val leanY: Float = 0f)

    /** The best match in [frame], or null when no card is recognised for sure. */
    fun match(frame: Picture): CardMatch? = best(frame)?.takeIf { it.score >= MIN_SCORE && it.lead >= MIN_LEAD }

    /** The most similar card, however unsure. */
    fun best(frame: Picture): CardMatch? {
        if (keys.isEmpty()) return null
        val guide = frame.width * GUIDE_WIDTH
        val soft = Blurred(frame, (guide / CX / 2).roundToInt())
        val poses = SCALES.flatMap { scale -> TURNS.flatMap { turn -> SHIFTS.flatMap { dy -> SHIFTS.map { dx ->
            Pose(frame.width / 2f + dx * guide, frame.height / 2f + dy * guide, guide * scale, turn)
        } } } }
        val views = poses.map { p -> unit(FloatArray(CCELLS * 3).also { soft.sample(p, CX, CY, it) }) }
        val backs = views.map { v -> FloatArray(v.size).also { reverse(v, it) } }
        // Every card against every pose, keeping each card's best. Spread over the phone's cores: it's most of the work.
        val top = FloatArray(keys.size)
        val at = IntArray(keys.size)
        val flipped = BooleanArray(keys.size)
        IntStream.range(0, keys.size).parallel().forEach { i ->
            var most = -1f
            for (p in poses.indices) {
                val a = dot(coarse[i], views[p]); val b = dot(coarse[i], backs[p])
                if (a > most) { most = a; at[i] = p; flipped[i] = false }
                if (b > most) { most = b; at[i] = p; flipped[i] = true }
            }
            top[i] = most
        }
        // The best few, nudged into place on the fine grid.
        val sharp = Blurred(frame, (guide / CardPrint.GX / 2).roundToInt())
        val f = FloatArray(CardPrint.SIZE); val fb = FloatArray(CardPrint.SIZE)
        fun fineScore(i: Int, p: Pose): Float {
            sharp.sample(p, CardPrint.GX, CardPrint.GY, f); unit(f)
            return if (flipped[i]) { reverse(f, fb); dot(fine[i], fb) } else dot(fine[i], f)
        }
        val found = keys.indices.sortedByDescending { top[it] }.take(FINALISTS).map { i ->
            var p = poses[at[i]]; var s = fineScore(i, p)
            var step = 1f
            repeat(ROUNDS) {
                var moved = false
                for (n in nudges(p, step, guide)) { val t = fineScore(i, n); if (t > s) { s = t; p = n; moved = true } }
                if (!moved) step /= 2
            }
            i to s
        }.sortedByDescending { it.second }
        val (first, score) = found.first()
        val next = found.firstOrNull { cards[it.first] != cards[first] }?.second ?: 0f
        val shown = found.filter { cards[it.first] == cards[first] && it.second >= score - SAME }.minOf { it.first }
        return CardMatch(keys[shown], score, score - next)
    }

    private fun nudges(p: Pose, k: Float, guide: Float): List<Pose> {
        val d = guide * 0.03f * k
        val z = 1f + 0.03f * k
        val t = 0.03f * k
        fun p(x: Float = p.x, y: Float = p.y, w: Float = p.w, turn: Float = p.turn, lx: Float = p.leanX, ly: Float = p.leanY) = Pose(x, y, w, turn, lx, ly)
        return listOf(
            p(x = p.x - d), p(x = p.x + d), p(y = p.y - d), p(y = p.y + d), p(w = p.w * z), p(w = p.w / z), p(turn = p.turn - t), p(turn = p.turn + t),
            p(lx = p.leanX - t), p(lx = p.leanX + t), p(ly = p.leanY - t), p(ly = p.leanY + t),
        )
    }

    /** A frame averaged over [radius] pixels around each pixel, one plane per colour. */
    private class Blurred(p: Picture, radius: Int) {
        private val w = p.width; private val h = p.height
        private val r = blur(p, 16, radius); private val g = blur(p, 8, radius); private val b = blur(p, 0, radius)

        private fun blur(p: Picture, shift: Int, rad: Int): FloatArray {
            val row = FloatArray(w * h); val out = FloatArray(w * h)
            for (y in 0 until h) {
                var sum = 0; var n = 0
                for (x in 0 until minOf(rad, w)) { sum += p.pixels[y * w + x] shr shift and 255; n++ }
                for (x in 0 until w) {
                    if (x + rad < w) { sum += p.pixels[y * w + x + rad] shr shift and 255; n++ }
                    if (x - rad - 1 >= 0) { sum -= p.pixels[y * w + x - rad - 1] shr shift and 255; n-- }
                    row[y * w + x] = sum.toFloat() / n
                }
            }
            for (x in 0 until w) {
                var sum = 0f; var n = 0
                for (y in 0 until minOf(rad, h)) { sum += row[y * w + x]; n++ }
                for (y in 0 until h) {
                    if (y + rad < h) { sum += row[(y + rad) * w + x]; n++ }
                    if (y - rad - 1 >= 0) { sum -= row[(y - rad - 1) * w + x]; n-- }
                    out[y * w + x] = sum / n
                }
            }
            return out
        }

        /** The card at [pose] as a normalised gx×gy grid. Leaning = one side further away than the other. */
        fun sample(pose: Pose, gx: Int, gy: Int, out: FloatArray) {
            val c = cos(pose.turn); val s = sin(pose.turn)
            val cw = pose.w; val ch = pose.w * CARD_RATIO
            for (j in 0 until gy) for (i in 0 until gx) {
                val u = (i + 0.5f) / gx - 0.5f; val t = (j + 0.5f) / gy - 0.5f
                val far = 1f + pose.leanX * u + pose.leanY * t
                val px = u * cw / far; val py = t * ch / far
                val x = (pose.x + px * c - py * s).roundToInt().coerceIn(0, w - 1)
                val y = (pose.y + px * s + py * c).roundToInt().coerceIn(0, h - 1)
                val k = y * w + x
                CardPrint.put(out, j * gx + i, gx * gy, r[k], g[k], b[k])
            }
            CardPrint.normalise(out, gx * gy)
        }
    }

    companion object {
        /** How wide the guide is, as a share of the frame's width (the screen draws it to match). */
        const val GUIDE_WIDTH = 0.62f
        /** A card's height over its width. */
        const val CARD_RATIO = 1039f / 744f
        const val MIN_SCORE = 0.65f
        const val MIN_LEAD = 0.07f

        private const val CX = CardPrint.GX / 2
        private const val CY = CardPrint.GY / 2
        private const val CCELLS = CX * CY
        private val SCALES = floatArrayOf(0.84f, 0.92f, 1.01f, 1.1f)
        private val TURNS = floatArrayOf(-0.1f, 0f, 0.1f)
        private val SHIFTS = floatArrayOf(-0.12f, -0.06f, 0f, 0.06f, 0.12f)
        /** Enough for a card with many printings and the cards after it. */
        private const val FINALISTS = 24
        /** Printings of one card this close in score look the same. */
        private const val SAME = 0.03f
        private const val ROUNDS = 9

        private fun dot(a: FloatArray, b: FloatArray): Float { var s = 0f; for (i in a.indices) s += a[i] * b[i]; return s }

        private fun unit(v: FloatArray): FloatArray {
            val n = sqrt(dot(v, v)); if (n > 0f) for (i in v.indices) v[i] /= n
            return v
        }

        /** The same card upside down: every channel's cells in reverse. */
        private fun reverse(v: FloatArray, out: FloatArray) {
            val n = v.size / 3
            for (ch in 0..2) for (i in 0 until n) out[ch * n + i] = v[ch * n + n - 1 - i]
        }

        /** The fine grid at half the size: each coarse cell the average of four. */
        private fun halve(v: FloatArray) = FloatArray(CCELLS * 3) { i ->
            val ch = i / CCELLS; val x = i % CCELLS % CX * 2; val y = i % CCELLS / CX * 2; val at = ch * CardPrint.CELLS + y * CardPrint.GX + x
            (v[at] + v[at + 1] + v[at + CardPrint.GX] + v[at + CardPrint.GX + 1]) / 4
        }
    }
}
