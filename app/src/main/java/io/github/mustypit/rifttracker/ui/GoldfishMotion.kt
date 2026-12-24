package io.github.mustypit.rifttracker.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import io.github.mustypit.rifttracker.game.Card
import io.github.mustypit.rifttracker.game.Cards
import io.github.mustypit.rifttracker.game.Goldfish
import io.github.mustypit.rifttracker.game.Zone
import androidx.compose.foundation.shape.RoundedCornerShape
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The goldfish board's motion ("Crisp", owner's pick from a playable mockup): quick springs that stop dead,
 * never past their place. Spring stiffnesses.
 */
internal object Crisp {
    const val MOVE = 1300f
    const val DROP = 1600f
    /** Exhausting and readying. */
    const val TURN = 1750f
    /** Turning face up or down. */
    const val FACE = 900f
    const val LIFT = 1450f
    const val PRESS = 3600f
}

/**
 * Where a piece was drawn: its centre and width (root pixels) and slant. [drop]: let go by the finger, moving at
 * [speed] (pixels per second); it settles a little faster.
 */
internal data class Spot(val center: Offset, val width: Float, val tilt: Float = 0f, val drop: Boolean = false, val speed: Offset = Offset.Zero)

/** A hand card's slant and size in the fan, both around the middle of its bottom edge. */
internal class Look(val tilt: Float, val zoom: Float, val height: Float)

/** A piece on its way into a pile where another one is on top, so nothing shows it there: it glides in and is gone. */
internal class Ghost(val card: Card?, val from: Spot, val to: Spot, val down: Boolean, val face: Float, val turn: Float)

/**
 * Motion for every piece: each remembers where it was last laid out, by key (card copy, "r" + rune),
 * so a piece that moves by a button or undo (draw, next turn, channel), also into another zone, glides
 * there from its old place and grows or shrinks to its new size. A piece let go after a drag glides from
 * under the finger (its key and the lifted card's spot go in [from]), also back when the drop changes nothing. Off until the player first does something, so the board doesn't
 * fly in when the screen opens. Only a change of layout position starts a glide: the board is laid out
 * again many times while things animate, and restarting then froze the glide (cards sat still, then jumped).
 */
internal class Flip {
    val last = HashMap<Any, Spot>()
    val from = mutableStateMapOf<Any, Spot>()
    /** Where each piece is laid out now (root pixels). */
    val here = HashMap<Any, () -> Rect?>()
    /** Starts a piece's glide where it's laid out now (a drop that moves nothing gets no new layout). */
    val starts = HashMap<Any, (Spot) -> Unit>()
    /** Pieces gliding now, drawn by the board's overlay (above every zone) instead of in their zone. */
    val flying = mutableStateMapOf<Any, Flying>()
    /** Pieces that glide above an open pile; the others stay under it. */
    val over = mutableStateMapOf<Any, Boolean>()
    val ghosts = mutableStateListOf<Ghost>()
    /** Bumped on each drop: a piece whose drop moved nothing glides back from the finger on the next frame. */
    var drops by mutableIntStateOf(0)
    /** Where each pile is ("deck", "trash", "exile", "runes"): what comes out of a pile starts there. */
    val piles = HashMap<String, Spot>()
    /** Milliseconds a piece waits before it sets off, and before it turns (next turn runs in quick steps). */
    val waits = HashMap<Any, Long>()
    val turnWaits = HashMap<Any, Long>()
    /** How far each piece was last drawn turned (1 = exhausted) and face up (1), carried into its next zone. */
    val turns = HashMap<Any, Float>()
    val faces = HashMap<Any, Float>()
    val looks = HashMap<Any, Look>()
    /** The piece under the finger: its place opens and closes without it. */
    var held: Any? = null
    var on = false

    /** Whether a piece laid out in a scrolling pile shows in its window. */
    fun inPile(key: Any): Boolean = here[key]?.invoke()?.let { r -> window?.overlaps(r) } ?: false
    /** The open pile's window. */
    var window: Rect? = null

    /** Where a piece is drawn now, also mid-glide or slanted in the fan. */
    fun where(key: Any): Spot? {
        val s = flying[key]?.let { Spot(it.at(), it.wid.value, it.spin.value) } ?: here[key]?.invoke()?.let { Spot(it.center, it.width) } ?: last[key] ?: return null
        val look = looks[key] ?: return s
        val a = look.tilt * PI.toFloat() / 180f
        val up = look.height / 2
        return Spot(s.center + Offset(sin(a) * up * look.zoom, up - cos(a) * up * look.zoom), s.width * look.zoom, s.tilt + look.tilt)
    }

    /**
     * After a change from [old] to [new] (before it's drawn): what left a pile starts there, face down from a
     * deck; what went into one without landing on top becomes a ghost gliding in. [dropped]: the piece let go
     * and where it was. [open]: the pile on show, whose cards start from where they lie in it.
     */
    fun changed(old: Goldfish, new: Goldfish, dropped: Pair<Any, Spot>?, open: Zone?) {
        fun leaves(key: Any, pile: String, down: Boolean) {
            // Dragged out, it's already face up under the finger.
            if (key == dropped?.first) return
            piles[pile]?.let { last[key] = it }
            faces[key] = if (down) 0f else 1f; turns[key] = 0f
        }
        fun enters(key: Any, slug: String, pile: String, down: Boolean) {
            val start = dropped?.takeIf { it.first == key }?.second ?: where(key) ?: return
            val end = piles[pile] ?: return
            ghosts += Ghost(Cards.bySlug(slug), start, end, down, faces[key] ?: 1f, turns[key] ?: 0f)
            from.remove(key)
        }
        for (c in new.cards.indices) {
            val a = old.zoneOf(c); val b = new.zoneOf(c)
            if (a == b) continue
            if (a != null && a == open) last[c] = where(c) ?: continue
            else PILES[a]?.let { leaves(c, it, a == Zone.DECK) }
            val top = if (b == Zone.DECK) new.of(b).first() else b?.let { new.of(it).last() }
            PILES[b]?.let { if (top != c) enters(c, new.slug(c), it, b == Zone.DECK) }
        }
        for (r in new.runes.indices) {
            if (r in old.runeDeck && r in new.pool) leaves("r$r", "runes", down = true)
            if (r in old.pool && r in new.runeDeck && r != new.runeDeck.first()) enters("r$r", new.runeSlug(r), "runes", down = true)
        }
    }

    companion object {
        val PILES = mapOf(Zone.DECK to "deck", Zone.TRASH to "trash", Zone.EXILE to "exile")
    }
}

/**
 * A gliding piece: its picture ([layer], recorded where it's laid out, [here]) drawn centred on [pos], [wid] wide,
 * tilted by [spin]. [clip]: a scrolling pile's window, which cuts off a piece whose place is partly outside it.
 * [scrolled]: how far its pile was scrolled since it set off, so it follows a pile that scrolls meanwhile.
 */
internal class Flying(
    val layer: GraphicsLayer, val here: () -> Rect?, val clip: (() -> Rect?)?,
    val pos: Animatable<Offset, *>, val wid: Animatable<Float, *>, val spin: Animatable<Float, *>, val scrolled: () -> Float,
) {
    /** Where it's drawn now (root pixels). */
    fun at() = pos.value - Offset(0f, scrolled())

    /** [fade]: disappears over the last this many pixels (into a hand that's covered). */
    fun draw(scope: DrawScope, origin: Offset, fade: Float = 0f) = with(scope) {
        val spot = here() ?: return@with
        val mid = Offset(spot.width / 2, spot.height / 2)
        val now = at()
        val topLeft = now - mid - origin
        layer.alpha = if (fade > 0f) ((now - spot.center).getDistance() / fade).coerceIn(0f, 1f) else 1f
        fun piece() = translate(topLeft.x, topLeft.y) { rotate(spin.value, mid) { scale((wid.value / spot.width).coerceIn(0.2f, 4f), mid) { drawLayer(layer) } } }
        val window = clip?.invoke()?.takeIf { spot.top < it.top || spot.bottom > it.bottom }?.translate(-origin)
        if (window == null) piece() else clipRect(window.left, window.top, window.right, window.bottom) { piece() }
    }
}

internal val LocalFlip = staticCompositionLocalOf { Flip() }

/**
 * Makes a piece glide (see [Flip]). [pile]: where it comes from when it was never seen before. In a [scroll]ing
 * pile, scrolling moves it without a glide; [clip] is that pile's window.
 */
internal fun Modifier.flip(key: Any, pile: String? = null, scroll: ScrollState? = null, clip: (() -> Rect?)? = null): Modifier = composed {
    val f = LocalFlip.current
    // Where the piece shows while it glides (root pixels: centre, width, tilt). It springs towards its layout
    // spot; when the spot moves mid-glide (the hand reflowing as cards come in) it carries on at its speed.
    val pos = remember(key) { Animatable(Offset.Zero, Offset.VectorConverter) }
    val wid = remember(key) { Animatable(1f) }
    val spin = remember(key) { Animatable(0f) }
    var shown by remember(key) { mutableStateOf(false) }
    // Waiting to set off: out of sight, at its start.
    var pending by remember(key) { mutableStateOf(false) }
    // The layout spot, as if the pile weren't scrolled.
    val spot = remember(key) { arrayOfNulls<Rect>(1) }
    val here = remember(key) { { spot[0]?.translate(0f, -(scroll?.value ?: 0).toFloat()) } }
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    // Its pile's scroll when it set off: positions in flight are as of then.
    val base = remember(key) { intArrayOf(0) }
    val me = remember(key) { Flying(layer, here, clip, pos, wid, spin) { (scroll?.value ?: 0) - base[0].toFloat() } }
    val runs = remember(key) { intArrayOf(0) }
    fun flying() = f.flying[key] === me
    fun glide(drop: Boolean = false, speed: Offset? = null) {
        val run = ++runs[0]
        f.flying[key] = me
        scope.launch {
            // Its place now: a newer layout may have moved it since the glide was asked for.
            val now = spot[0]?.translate(0f, -base[0].toFloat()) ?: return@launch
            val stiff = if (drop) Crisp.DROP else Crisp.MOVE
            // Keep only the speed towards the new spot, at most what the spring can stop without overshooting
            // (ω·distance): it carries on smoothly, never wobbling past its slot and back.
            val w = sqrt(stiff)
            fun keep(v: Float, d: Float) = if (abs(d) < 0.5f) 0f else (v * sign(d)).coerceIn(0f, w * abs(d)) * sign(d)
            val d = now.center - pos.value
            val dist = d.getDistance()
            val going = speed ?: pos.velocity
            val v = if (dist < 0.5f) Offset.Zero else (d / dist) * keep(going.x * d.x / dist + going.y * d.y / dist, dist)
            try {
                coroutineScope {
                    launch { pos.animateTo(now.center, spring(1f, stiff, Offset(0.5f, 0.5f)), v) }
                    launch { spin.animateTo(0f, spring(1f, stiff, 0.1f), keep(spin.velocity, -spin.value)) }
                    wid.animateTo(now.width, spring(1f, stiff, 0.5f), keep(wid.velocity, now.width - wid.value))
                }
            } finally {
                if (runs[0] == run && flying()) f.flying.remove(key)
            }
        }
    }
    fun go(start: Spot, wait: Long = 0) {
        if (f.from[key] == start) f.from.remove(key)
        val run = ++runs[0]
        pending = wait > 0
        shown = wait == 0L
        if (wait == 0L) f.flying[key] = me
        scope.launch {
            base[0] = scroll?.value ?: 0
            pos.snapTo(start.center); wid.snapTo(start.width); spin.snapTo(start.tilt)
            if (wait > 0) {
                delay(wait)
                if (runs[0] != run) return@launch
                pending = false; shown = true
            }
            glide(start.drop, start.speed)
        }
    }
    DisposableEffect(key) {
        val start = { s: Spot -> go(s) }
        f.starts[key] = start; f.here[key] = here
        onDispose {
            if (flying()) f.flying.remove(key)
            if (f.starts[key] === start) f.starts.remove(key)
            if (f.here[key] === here) f.here.remove(key)
        }
    }
    fun moved(a: Offset, aw: Float, b: Rect) = (a - b.center).getDistance() > 2f || abs(aw - b.width) > 2f
    // Started at the drop already (starts); a new layout would have taken it by now.
    LaunchedEffect(f.drops) { withFrameNanos { }; f.from.remove(key) }
    onPlaced { c ->
        val now = Rect(c.positionInRoot(), c.size.toSize())
        val prev = spot[0]
        val flat = now.translate(0f, (scroll?.value ?: 0).toFloat())
        spot[0] = flat
        // Under the finger: only its place moves.
        if (f.held == key) { shown = true; return@onPlaced }
        val before = f.last[key]
        f.last[key] = Spot(now.center, now.width)
        val dropped = f.from.remove(key)
        fun wait() = f.waits.remove(key) ?: 0L
        when {
            dropped != null -> go(dropped)
            // Laid out again where it already was: leave any glide running.
            prev != null && !moved(prev.center, prev.width, flat) -> Unit
            // Still waiting: it sets off for its new spot.
            pending -> Unit
            !f.on -> shown = true
            // Its spot moved while it glides: on towards the new one, without slowing down.
            prev != null && flying() -> glide()
            // Moved within its zone (the hand reflowing, a card raised).
            prev != null -> go(Spot(prev.translate(0f, -(scroll?.value ?: 0).toFloat()).center, prev.width))
            // Outside the pile's window: nothing to see.
            clip?.invoke()?.overlaps(now) == false -> { wait(); shown = true }
            // New here (another zone): from where it was last laid out.
            before != null && moved(before.center, before.width, now) -> go(before, wait())
            // Never seen yet (a second card drawn, a second rune channeled): out of its pile.
            before == null && pile != null && f.piles[pile] != null -> go(f.piles.getValue(pile), wait())
            else -> shown = true
        }
    }.graphicsLayer {
        // Hidden from the drop until its glide from the finger starts.
        alpha = if (shown && key !in f.from) 1f else 0f
        val r = here()
        if ((flying() || pending) && r != null) {
            val at = me.at()
            translationX = at.x - r.center.x; translationY = at.y - r.center.y
            val k = (wid.value / r.width).coerceIn(0.2f, 4f)
            scaleX = k; scaleY = k; rotationZ = spin.value
        }
    }.drawWithContent {
        // In flight: recorded for the overlay, not drawn here.
        if (flying()) layer.record { this@drawWithContent.drawContent() } else drawContent()
    }
}

/** 1 = lying [sideways] (exhausted), 0 = upright, turning in between; from how it lay in its last zone. [held]: under the finger, upright. */
@Composable
internal fun rememberTurn(key: Any, sideways: Boolean, held: Boolean = false): State<Float> {
    val f = LocalFlip.current
    val to = if (sideways) 1f else 0f
    val turn = remember(key) { Animatable(if (f.on) f.turns[key] ?: to else to) }
    LaunchedEffect(to, held) {
        if (held) { turn.snapTo(0f); return@LaunchedEffect }
        f.turnWaits.remove(key)?.let { delay(it) }
        turn.animateTo(to, spring(1f, Crisp.TURN, 0.002f))
    }
    return turn.asState()
}

/** A card or rune with two sides, turning over when it goes face [up] or down on its way. */
@Composable
internal fun TwoSided(key: Any, card: Card?, up: Boolean, corner: Dp, modifier: Modifier = Modifier) {
    val f = LocalFlip.current
    val to = if (up) 1f else 0f
    val wait = remember(key) { f.waits[key] ?: 0L }
    val face = remember(key) { Animatable(if (f.on) f.faces[key] ?: to else to) }
    LaunchedEffect(to) {
        if (wait > 0 && face.value != to) delay(wait)
        face.animateTo(to, spring(1f, Crisp.FACE, 0.002f))
    }
    TwoSides(card, face.asState(), corner, modifier) { f.faces[key] = it }
}

@Composable
internal fun TwoSides(card: Card?, face: State<Float>, corner: Dp, modifier: Modifier = Modifier, drawn: (Float) -> Unit = {}) {
    val front by remember(face) { derivedStateOf { face.value > 0.5f } }
    Box(modifier.graphicsLayer { drawn(face.value); scaleX = abs(cos(PI.toFloat() * face.value)).coerceAtLeast(0.04f) }) {
        if (!front) CardBack(Modifier.fillMaxSize()) else if (card != null) CardImage(card, Modifier.fillMaxSize(), corner = corner, showBanned = false)
    }
}

/** Draws a [Ghost] on its way into its pile, then forgets it. */
@Composable
internal fun GhostPiece(g: Ghost, origin: Offset) {
    val f = LocalFlip.current
    val way = remember { Animatable(0f) }
    val turn = remember { Animatable(g.turn) }
    val face = remember { Animatable(g.face) }
    LaunchedEffect(Unit) {
        launch { turn.animateTo(0f, spring(1f, Crisp.TURN, 0.002f)) }
        if (g.down) launch { face.animateTo(0f, spring(1f, Crisp.FACE, 0.002f)) }
        way.animateTo(1f, spring(1f, Crisp.MOVE, 0.002f))
        f.ghosts.remove(g)
    }
    val w = g.from.width
    val h = w * PIECE_RATIO
    val size = with(LocalDensity.current) { Modifier.size(w.toDp(), h.toDp()) }
    val at = g.from.center - origin
    Box(Modifier.offset { IntOffset((at.x - w / 2).roundToInt(), (at.y - h / 2).roundToInt()) }.then(size).graphicsLayer {
        val d = (g.to.center - g.from.center) * way.value
        translationX = d.x; translationY = d.y
        val k = 1f + (g.to.width / w - 1f) * way.value
        scaleX = k; scaleY = k
        rotationZ = g.from.tilt * (1f - way.value) + 90f * turn.value
    }.shadow(6.dp, RoundedCornerShape(6.dp))) { TwoSides(g.card, face.asState(), 6.dp, Modifier.fillMaxSize()) }
}

/** A card's height over its width. */
internal const val PIECE_RATIO = 78f / 56f
