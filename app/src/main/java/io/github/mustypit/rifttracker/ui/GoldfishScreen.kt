package io.github.mustypit.rifttracker.ui

import android.app.Activity
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.composed
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.key
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import io.github.mustypit.rifttracker.R
import io.github.mustypit.rifttracker.game.Battlefields
import io.github.mustypit.rifttracker.game.Cards
import io.github.mustypit.rifttracker.game.Goldfish
import io.github.mustypit.rifttracker.game.Zone
import kotlinx.coroutines.delay
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sqrt

/** What's being dragged: a card copy or a channeled rune. */
private sealed interface Piece {
    data class Card(val copy: Int) : Piece
    data class Rune(val rune: Int) : Piece
}

/** A piece under the finger, at [at] (root coordinates). */
private data class Lifted(val piece: Piece, val at: Offset)

/**
 * Where a dragged piece can land. Cards: any zone (the champion's only takes the champion); runes: the
 * rune deck (recycling) or, from the rune deck, the runes (channeling).
 */
private enum class Target(val zone: Zone?) {
    HAND(Zone.HAND), CHAMPION(Zone.CHAMPION), BASE(Zone.BASE), MINE(Zone.MINE), THEIRS(Zone.THEIRS), DECK(Zone.DECK), TRASH(Zone.TRASH),
    EXILE(Zone.EXILE), RUNE_DECK(null), RUNES(null)
}

/** Where a piece was drawn: its centre and width (root pixels). */
/** [tilt]: the lifted card's slant, which a drop straightens out; a drop settles a little faster. */
private data class Spot(val center: Offset, val width: Float, val tilt: Float = 0f, val drop: Boolean = false)

/**
 * Motion for every piece: each remembers where it was last laid out, by key (card copy, "r" + rune),
 * so a piece that moves by a button or undo (draw, next turn, channel), also into another zone, glides
 * there from its old place and grows or shrinks to its new size. A piece let go after a drag glides from
 * under the finger (its key and the lifted card's spot go in [from]), also back when the drop changes nothing. Off until the player first does something, so the board doesn't
 * fly in when the screen opens. Only a change of layout position starts a glide: the board is laid out
 * again many times while things animate, and restarting then froze the glide (cards sat still, then jumped).
 */
private class Flip {
    val last = HashMap<Any, Spot>()
    val from = mutableStateMapOf<Any, Spot>()
    /** Starts a piece's glide where it's laid out now (a drop that moves nothing gets no new layout). */
    val starts = HashMap<Any, (Spot) -> Unit>()
    /** Pieces gliding now, drawn by the board's overlay (above every zone) instead of in their zone. */
    val flying = mutableStateMapOf<Any, Flying>()
    /** Bumped on each drop: a piece whose drop moved nothing glides back from the finger on the next frame. */
    var drops by mutableIntStateOf(0)
    /** Where each pile is ("deck", "runes"): a piece seen for the first time comes out of its pile. */
    val piles = HashMap<String, Spot>()
    var on = false
}

/** A gliding piece: its picture ([layer], recorded where it's laid out in [here]) drawn centred on [pos], [wid] wide, tilted by [spin]. */
private class Flying(val layer: GraphicsLayer, val here: Array<Rect?>, val pos: Animatable<Offset, *>, val wid: Animatable<Float, *>, val spin: Animatable<Float, *>) {
    fun draw(scope: DrawScope, origin: Offset) = with(scope) {
        val at = here[0] ?: return@with
        val mid = Offset(at.width / 2, at.height / 2)
        val topLeft = pos.value - mid - origin
        translate(topLeft.x, topLeft.y) { rotate(spin.value, mid) { scale((wid.value / at.width).coerceIn(0.3f, 3f), mid) { drawLayer(layer) } } }
    }
}

private val LocalFlip = staticCompositionLocalOf { Flip() }

private fun Modifier.flip(key: Any, pile: String? = null): Modifier = composed {
    val f = LocalFlip.current
    // Where the piece shows while it glides (root pixels: centre, width, tilt). It springs towards its layout
    // spot; when the spot moves mid-glide (the hand reflowing as cards come in) it carries on at its speed.
    val pos = remember(key) { Animatable(Offset.Zero, Offset.VectorConverter) }
    val wid = remember(key) { Animatable(1f) }
    val spin = remember(key) { Animatable(0f) }
    var shown by remember(key) { mutableStateOf(false) }
    val here = remember(key) { arrayOfNulls<Rect>(1) }
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    val me = remember(key) { Flying(layer, here, pos, wid, spin) }
    val runs = remember(key) { intArrayOf(0) }
    fun flying() = f.flying[key] === me
    fun glide(now: Rect, drop: Boolean = false) {
        val run = ++runs[0]
        f.flying[key] = me
        scope.launch {
            val stiff = if (drop) 520f else 380f
            // Keep only the speed towards the new spot, at most what the spring can stop without overshooting
            // (ω·distance): it carries on smoothly, never wobbling past its slot and back.
            val w = sqrt(stiff)
            fun keep(v: Float, d: Float) = if (abs(d) < 0.5f) 0f else (v * sign(d)).coerceIn(0f, w * abs(d)) * sign(d)
            val d = now.center - pos.value
            val dist = d.getDistance()
            val v = if (dist < 0.5f) Offset.Zero else (d / dist) * keep(pos.velocity.x * d.x / dist + pos.velocity.y * d.y / dist, dist)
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
    fun go(start: Spot, now: Rect) {
        shown = true
        if (f.from[key] == start) f.from.remove(key)
        f.flying[key] = me
        scope.launch {
            pos.snapTo(start.center); wid.snapTo(start.width); spin.snapTo(start.tilt)
            glide(now, start.drop)
        }
    }
    DisposableEffect(key) {
        f.starts[key] = { spot -> here[0]?.let { go(spot, it) } }
        onDispose { if (flying()) f.flying.remove(key); f.starts.remove(key) }
    }
    fun moved(a: Spot, b: Rect) = (a.center - b.center).getDistance() > 2f || abs(a.width - b.width) > 2f
    // Started at the drop already (starts); a new layout would have taken it by now.
    LaunchedEffect(f.drops) { withFrameNanos { }; f.from.remove(key) }
    onPlaced { c ->
        val now = Rect(c.positionInRoot(), c.size.toSize())
        val prev = here[0]
        here[0] = now
        val before = f.last[key]
        f.last[key] = Spot(now.center, now.width)
        val dropped = f.from.remove(key)
        when {
            dropped != null -> go(dropped, now)
            // Laid out again where it already was: leave any glide running.
            prev != null && !moved(Spot(prev.center, prev.width), now) -> Unit
            !f.on -> shown = true
            // Its spot moved while it glides: on towards the new one, without slowing down.
            prev != null && flying() -> glide(now)
            // Moved within its zone (the hand reflowing, a card raised).
            prev != null -> go(Spot(prev.center, prev.width), now)
            // New here (another zone): from where it was last laid out.
            before != null && moved(before, now) -> go(before, now)
            // Never seen yet (a second card drawn, a second rune channeled): out of its pile.
            before == null && pile != null && f.piles[pile] != null -> go(f.piles.getValue(pile), now)
            else -> shown = true
        }
    }.graphicsLayer {
        // Hidden from the drop until its glide from the finger starts.
        alpha = if (shown && key !in f.from) 1f else 0f
        val r = here[0]
        if (flying() && r != null) {
            translationX = pos.value.x - r.center.x; translationY = pos.value.y - r.center.y
            val k = (wid.value / r.width).coerceIn(0.3f, 3f)
            scaleX = k; scaleY = k; rotationZ = spin.value
        }
    }.drawWithContent {
        // In flight: recorded for the overlay, not drawn here.
        if (flying()) layer.record { this@drawWithContent.drawContent() } else drawContent()
    }
}

private val CARD_W = 56.dp
private val CARD_H = 78.dp
private val RUNE_W = 48.dp
private val RUNE_H = 67.dp
private val HAND_W = 112.dp
private val HAND_H = 156.dp
private val LIFT_W = 96.dp
private val LIFT_H = 134.dp
private val PILE_W = 60.dp
private val PILE_H = 84.dp
private val BAR = 124.dp
private val FIELD = 196.dp

/**
 * Heights for this phone. In the mockup's units (780 dp tall, 14 dp between hand and bar); extra height goes to the hand
 * (bigger cards, up to 1.2×) and then the base (bigger cards too), never the battlefields (owner).
 * On shorter phones the battlefields give way.
 */
private data class Fit(val field: Dp, val base: Dp, val baseCard: Dp, val hand: Dp) {
    companion object {
        fun of(height: Dp): Fit {
            val extra = height.value - 780f
            if (extra <= 0f) return Fit(maxOf(FIELD.value + extra, 110f).dp, 112.dp, CARD_W, HAND_W)
            val handGrowth = minOf(extra * 0.4f, HAND_H.value * 0.2f)
            val base = 112f + (extra - handGrowth)
            val baseCard = minOf((base - 34f) * CARD_W.value / CARD_H.value, CARD_W.value * 1.5f)
            return Fit(FIELD, base.dp, baseCard.dp, (HAND_W.value * (HAND_H.value + handGrowth) / HAND_H.value).dp)
        }
    }
}
private val TOP = 52.dp
private val Lane = Color(0xFF161719)

/**
 * Goldfishing a kept sample hand (owner's mockups, frames 1–10): two battlefields (tap "+" to pick),
 * base with the legend and champion, the rune pool in one row (overlapping as it grows) beside the
 * rune deck, the hand fanned at the bottom, then the deck, trash and exile piles and DRAW · NEXT TURN.
 * Drag any card anywhere (the lifted, tilted card is the only cue: owner, no outlines); tap exhausts or
 * readies; hold opens Buff · Exile · Inspect. Runes: tap exhausts, drop on the rune deck recycles.
 * Back or ⋮ → New hand asks first; ↶ undoes any change. Dark in both themes, full screen like the counter.
 */
@Composable
fun GoldfishScreen(vm: MainViewModel, id: Long) {
    // The approved mockup is a 360×780 dp phone: everything scales by the same factor to fit this one
    // (owner: proportionally); height still left over goes to the hand and base (see [Fit]).
    // Nothing under the camera cutout (owner): the board fits in what's left.
    Box(Modifier.fillMaxSize().background(Color.Black).windowInsetsPadding(WindowInsets.displayCutout)) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val scale = minOf(maxWidth.value / 360f, maxHeight.value / 780f)
            val density = LocalDensity.current
            val flip = remember { Flip() }
            CompositionLocalProvider(LocalDensity provides Density(density.density * scale, density.fontScale), LocalFlip provides flip) {
                GoldfishBoard(vm, id)
            }
        }
    }
}

@Composable
private fun GoldfishBoard(vm: MainViewModel, id: Long) {
    val g = vm.fish.collectAsState().value ?: return
    val canUndo by vm.canUndoFish.collectAsState()
    val deck = vm.deck(id)
    var lifted by remember { mutableStateOf<Lifted?>(null) }
    var menu by remember { mutableStateOf<Pair<Int, Rect>?>(null) }
    var picking by remember { mutableStateOf<Int?>(null) }
    var ending by remember { mutableStateOf<Boolean?>(null) }
    var more by remember { mutableStateOf(false) }
    // A hand card tapped to read it: raised above the fan (owner: big hands were hard to read).
    var raised by remember { mutableStateOf<Int?>(null) }
    val flip = LocalFlip.current
    val density = LocalDensity.current
    val targets = remember { mutableStateMapOf<Target, Rect>() }
    var origin by remember { mutableStateOf(Offset.Zero) }

    BackHandler {
        when {
            picking != null -> picking = null
            menu != null -> menu = null
            else -> ending = false
        }
    }
    FullScreen()

    // A glide left from an earlier drop (a rune recycled out of sight) is forgotten first.
    fun change(f: (Goldfish) -> Goldfish) { flip.on = true; flip.from.clear(); raised = null; vm.changeFish(f) }
    fun drop() {
        val l = lifted ?: return
        lifted = null
        val hit = targets.filterValues { it.contains(l.at) }.keys
        // The dropped piece glides from where it was under the finger (as LiftedPiece draws it) to its place.
        val (key, size) = when (val p = l.piece) { is Piece.Card -> p.copy to liftSize(l.piece); is Piece.Rune -> "r${p.rune}" to liftSize(l.piece) }
        val (w, h, tilt) = size
        val spot = with(density) { Spot(l.at - Offset(0f, (h * 0.25f).toPx()), w.toPx(), tilt, drop = true) }
        when (val p = l.piece) {
            is Piece.Card -> {
                val t = listOf(Target.DECK, Target.TRASH, Target.EXILE, Target.MINE, Target.THEIRS, Target.CHAMPION, Target.BASE, Target.HAND).firstOrNull { it in hit }
                if (t != null) change { it.move(p.copy, t.zone!!) }
            }
            is Piece.Rune -> when {
                p.rune in g.pool && Target.RUNE_DECK in hit -> change { it.recycleRune(p.rune) }
                p.rune == g.runeDeck.firstOrNull() && Target.RUNES in hit && Target.RUNE_DECK !in hit -> change { it.channel() }
            }
        }
        flip.from[key] = spot
        flip.drops++
        // Nothing changed: no new layout comes, so the piece starts back from the finger where it is.
        if (vm.fish.value === g) flip.starts[key]?.invoke(spot)
    }
    val handlers = Handlers(
        lift = { p, at -> flip.on = true; menu = null; raised = null; lifted = Lifted(p, at) },
        move = { at -> lifted = lifted?.copy(at = at) },
        drop = ::drop,
    )
    fun Modifier.target(t: Target) = onGloballyPositioned { targets[t] = it.boundsInRoot() }

    BoxWithConstraints(Modifier.fillMaxSize().background(C.Stage).onGloballyPositioned { origin = it.positionInRoot() }) {
        val fit = Fit.of(maxHeight)
        Column(Modifier.fillMaxSize()) {
            TopBar(g, canUndo, onBack = { ending = false }, onUndo = { flip.on = true; raised = null; vm.undoFish() }, onMore = { more = true }, onPoints = { d -> change { it.points(d) } })
            Row(Modifier.height(fit.field + 10.dp).fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Zone.MINE to Target.MINE, Zone.THEIRS to Target.THEIRS).forEachIndexed { side, (zone, t) ->
                    Column(Modifier.weight(1f).fillMaxHeight().background(Lane, RoundedCornerShape(12.dp)).target(t)
                        .semantics { contentDescription = if (side == 0) "Your battlefield" else "Their battlefield" }) {
                        FieldBand(g.fields[side], side) { picking = side }
                        ZoneRow(g, zone, lifted, handlers, onTap = { c -> change { it.tap(c) } }, onHold = { c, r -> menu = c to r },
                            modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 8.dp))
                    }
                }
            }
            // Legend and champion in zones of their own (owner), then the base.
            Row(Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp).fillMaxWidth().height(fit.base), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Zone.LEGEND to "LEGEND", Zone.CHAMPION to "CHAMPION").forEach { (zone, label) ->
                    Column(Modifier.width(fit.baseCard + 20.dp).fillMaxHeight().background(Lane, RoundedCornerShape(12.dp))
                        .then(if (zone == Zone.CHAMPION) Modifier.target(Target.CHAMPION) else Modifier)
                        .semantics { contentDescription = if (zone == Zone.LEGEND) "Legend zone" else "Champion zone" }.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(label, style = Caps.copy(fontSize = 9.sp, letterSpacing = 0.8.sp), color = Color(0xFF8A8A8A), maxLines = 1)
                        ZoneRow(g, zone, lifted, handlers, onTap = { c -> change { it.tap(c) } }, onHold = { c, r -> menu = c to r },
                            modifier = Modifier.width(fit.baseCard).weight(1f), cardWidth = fit.baseCard)
                    }
                }
                Column(Modifier.weight(1f).fillMaxHeight().background(Lane, RoundedCornerShape(12.dp))
                    .target(Target.BASE).semantics { contentDescription = "Base" }.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Text("BASE", style = Caps.copy(fontSize = 10.sp), color = Color(0xFF8A8A8A))
                    ZoneRow(g, Zone.BASE, lifted, handlers, onTap = { c -> change { it.tap(c) } }, onHold = { c, r -> menu = c to r },
                        modifier = Modifier.fillMaxWidth().weight(1f), cardWidth = fit.baseCard)
                }
            }
            Row(Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp).fillMaxWidth().height(88.dp).background(Lane, RoundedCornerShape(12.dp))
                .target(Target.RUNES).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RunePool(g, lifted, handlers, Modifier.weight(1f).height(RUNE_H)) { r -> change { it.tapRune(r) } }
                // The top rune drags out onto the runes to be channeled by hand.
                val liftedRune = (lifted?.piece as? Piece.Rune)?.rune
                val top = g.runeDeck.firstOrNull { it != liftedRune }
                val first = g.runeDeck.firstOrNull()
                Row(Modifier.target(Target.RUNE_DECK).semantics { contentDescription = "Rune deck ${g.runeDeck.size}" }, verticalAlignment = Alignment.CenterVertically) {
                    Pile(g.runeDeck.size, RUNE_W, RUNE_H, if (first != null) Modifier.piece("rd$first", Piece.Rune(first), handlers, onTap = null, onHold = null) else Modifier,
                        faceKey = top?.let { "r$it" }, name = "runes") { if (top != null) CardBack(Modifier.fillMaxSize()) else EmptyPile() }
                }
            }
            // The hand sits just under the runes (its cards' tops 8 dp below them), whatever the phone's height.
            Hand(g, lifted, handlers, fit.hand, raised, Modifier.fillMaxWidth().height(fit.hand * HAND_H.value / HAND_W.value + 40.dp).offset(y = (-28).dp).target(Target.HAND),
                onTap = { c -> raised = if (raised == c) null else c }, onHold = { c, r -> menu = c to r })
            Spacer(Modifier.height(BAR))
        }
        Box(Modifier.align(Alignment.BottomCenter)) {
            Bar(g, lifted, handlers, { t, m -> m.target(t) }, onDraw = { change { it.draw() } }, onNext = { change { it.nextTurn() } })
        }
        TurnToast(g.turn, Modifier.align(Alignment.TopCenter).padding(top = TOP + 10.dp))

        // Pieces in flight are drawn here, over every zone and the bar (each zone would cover what passes under it).
        Box(Modifier.fillMaxSize().drawWithContent {
            drawContent()
            flip.flying.values.forEach { fl -> fl.draw(this, origin) }
        })
        lifted?.let { l -> LiftedPiece(g, l, origin) }
        menu?.let { (c, r) ->
            CardMenu(g, c, r, origin,
                onDismiss = { menu = null },
                onBuff = { change { it.buff(c) }; menu = null },
                onExile = { change { it.exile(c) }; menu = null },
                onInspect = { menu = null; vm.push(Screen.CardDetail(g.slug(c))) })
        }
        picking?.let { side ->
            FieldSheet(side, g.fields[side], deck?.battlefields.orEmpty(), onPick = { n -> change { it.field(side, n) }; picking = null }, onClose = { picking = null })
        }
        if (more) Box(Modifier.align(Alignment.TopEnd).padding(top = 6.dp)) {
            DarkMenu(onDismiss = { more = false }, below = 44.dp) {
                MenuRow(Icons.Default.Refresh, "New hand") { more = false; ending = true }
            }
        }
    }
    ending?.let { newHand ->
        Prompt("End this game?", onCancel = { ending = null }, cancel = null) {
            BigButton("END GAME", C.Accent, C.OnAccent) { ending = null; vm.endGoldfish(newHand) }
            BigButton("KEEP PLAYING", C.Solid, C.OnSolid) { ending = null }
        }
    }
}

/** Status and navigation bars hidden while playing (swipe to show), screen kept on: like the counter. */
@Composable
private fun FullScreen() {
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        val window = generateSequence(view.context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()?.window
        val bars = window?.let { WindowCompat.getInsetsController(it, view) }
        bars?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { view.keepScreenOn = false; bars?.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

private class Handlers(val lift: (Piece, Offset) -> Unit, val move: (Offset) -> Unit, val drop: () -> Unit)

@Composable
private fun TopBar(g: Goldfish, canUndo: Boolean, onBack: () -> Unit, onUndo: () -> Unit, onMore: () -> Unit, onPoints: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().height(TOP).background(Color.Black).padding(start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White) }
        RollingText("Turn ${g.turn}", Modifier.weight(1f)) { Text(it, color = Color.White, fontWeight = FontWeight.Black, fontSize = 19.sp) }
        Row(Modifier.height(32.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF1D1E20)), verticalAlignment = Alignment.CenterVertically) {
            Text("−", color = Color(0xFFBBBBBB), fontSize = 18.sp, modifier = Modifier.clickable { onPoints(-1) }.semantics { contentDescription = "Fewer points" }.padding(horizontal = 10.dp))
            Row(Modifier.semantics(mergeDescendants = true) { contentDescription = "Points ${g.points}" }) {
                RollingNumber(g.points) { Text("$it", color = Color.White, fontWeight = FontWeight.Black, fontSize = 15.sp) }
                Text("/${Goldfish.WIN}", color = Color(0xFF777777), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            Text("+", color = Color(0xFFBBBBBB), fontSize = 18.sp, modifier = Modifier.clickable { onPoints(1) }.semantics { contentDescription = "More points" }.padding(horizontal = 10.dp))
        }
        IconButton(onClick = onUndo, enabled = canUndo) { Icon(Icons.AutoMirrored.Filled.Undo, "Undo", tint = Color.White.copy(alpha = if (canUndo) 0.9f else 0.3f)) }
        IconButton(onClick = onMore) { Icon(Icons.Default.MoreVert, "Game options", tint = Color.White.copy(alpha = 0.9f)) }
    }
}

/** A short label that rolls up when it changes (the turn). */
@Composable
private fun RollingText(text: String, modifier: Modifier, content: @Composable (String) -> Unit) {
    AnimatedContent(text, modifier, transitionSpec = {
        (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut())
    }, label = "turn") { content(it) }
}

/** A battlefield's band: its art and name, or "+" to pick one. */
@Composable
private fun FieldBand(name: String?, side: Int, onClick: () -> Unit) {
    val who = if (side == 0) "your" else "their"
    Box(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)).clickable(onClick = onClick)
        .semantics { contentDescription = name?.let { "Battlefield $it, change $who battlefield" } ?: "Pick $who battlefield" }) {
        if (name == null) {
            Box(Modifier.fillMaxSize().background(Color(0xFF202124)), contentAlignment = Alignment.Center) {
                Text("+", color = Color(0xFF9A9A9A), fontSize = 26.sp, fontWeight = FontWeight.Light)
            }
        } else {
            BattlefieldThumb(name, Modifier.fillMaxSize(), corner = 0)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.3f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.75f))))
            Text(name, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 8.dp, end = 8.dp, bottom = 5.dp))
        }
    }
}

/** A zone's cards in one row, spread out, overlapping when they don't fit. */
@Composable
private fun ZoneRow(
    g: Goldfish, zone: Zone, lifted: Lifted?, h: Handlers,
    onTap: (Int) -> Unit, onHold: (Int, Rect) -> Unit, modifier: Modifier, cardWidth: Dp = CARD_W,
) {
    val ids = g.of(zone)
    val label = when (zone) { Zone.MINE -> "Your battlefield"; Zone.THEIRS -> "Their battlefield"; Zone.LEGEND -> "Legend"; Zone.CHAMPION -> "Champion"; else -> "Base" }
    Spread(ids.size, cardWidth, 8.dp, modifier) { i ->
        val c = ids[i]
        key(c) { BoardCard(g, c, label, cardWidth, narrow = zone == Zone.LEGEND || zone == Zone.CHAMPION, hidden = (lifted?.piece as? Piece.Card)?.copy == c, h, onTap = { onTap(c) }, onHold = { r -> onHold(c, r) }) }
    }
}

/** Lays out [n] items of [itemWidth] in a row, [gap] apart, closer (overlapping) when the row is too narrow; centred vertically. */
@Composable
private fun Spread(n: Int, itemWidth: Dp, gap: Dp, modifier: Modifier, item: @Composable (Int) -> Unit) {
    Layout({ repeat(n) { i -> Box { item(i) } } }, modifier) { ms, c ->
        val ps = ms.map { it.measure(Constraints()) }
        val w = if (c.hasBoundedWidth) c.maxWidth else ps.sumOf { it.width }
        val iw = itemWidth.roundToPx()
        val step = if (n <= 1) 0f else min((iw + gap.roundToPx()).toFloat(), (w - iw).toFloat().coerceAtLeast(0f) / (n - 1))
        val height = if (c.hasBoundedHeight) c.maxHeight else ps.maxOfOrNull { it.height } ?: 0
        layout(w, height) { ps.forEachIndexed { i, p -> p.place((i * step).roundToInt(), (height - p.height) / 2) } }
    }
}

/** A card on the board: exhausted ones lie sideways and darker; a buff is a green +1. */
@Composable
private fun BoardCard(g: Goldfish, c: Int, where: String, width: Dp, narrow: Boolean = false, hidden: Boolean, h: Handlers, onTap: () -> Unit, onHold: (Rect) -> Unit) {
    val card = Cards.bySlug(g.slug(c))
    val ex = c in g.exhausted
    val buffed = c in g.buffed
    val turn by animateFloatAsState(if (ex) 1f else 0f, tween(220), label = "exhaust")
    Box(
        Modifier.size(width, width * CARD_H.value / CARD_W.value).flip(c)
            .piece(c, Piece.Card(c), h, onTap = onTap, onHold = onHold)
            .semantics { contentDescription = "$where ${card?.name ?: g.slug(c)}" + (if (ex) ", exhausted" else "") + (if (buffed) ", buffed" else "") },
    ) {
        // While dragged the piece stays (its gesture lives here) but draws nothing, shadow included.
        if (hidden) return@Box
        Box(Modifier.fillMaxSize().graphicsLayer {
            // Sideways it's wider than tall: in the legend and champion zones it shrinks to stay inside.
            val small = if (narrow) 0.24f else 0.1f
            rotationZ = 90f * turn; scaleX = 1f - small * turn; scaleY = 1f - small * turn
        }) {
            if (card != null) CardImage(card, Modifier.fillMaxSize().shadow(4.dp, RoundedCornerShape(5.dp)), corner = 5.dp, showBanned = false)
            if (turn > 0f) Box(Modifier.fillMaxSize().clip(RoundedCornerShape(5.dp)).background(Color.Black.copy(alpha = 0.45f * turn)))
        }
        AnimatedVisibility(buffed, Modifier.align(Alignment.TopEnd).offset(6.dp, (-6).dp),
            enter = scaleIn(spring(dampingRatio = 0.45f, stiffness = 500f)) + fadeIn(), exit = scaleOut() + fadeOut()) {
            Text("+1", color = Color.White, fontWeight = FontWeight.Black, fontSize = 11.sp,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(C.Green).padding(horizontal = 6.dp, vertical = 1.dp))
        }
    }
}

/**
 * Drag, tap and hold on a piece. Moving past the touch slop lifts it (it follows the finger until let go);
 * letting go quickly is a tap; holding still opens its menu. Positions are in root coordinates.
 */
private fun Modifier.piece(key: Any, p: Piece, h: Handlers, onTap: (() -> Unit)?, onHold: ((Rect) -> Unit)?): Modifier = composed {
    val tap by rememberUpdatedState(onTap); val hold by rememberUpdatedState(onHold)
    val handlers by rememberUpdatedState(h); val piece by rememberUpdatedState(p)
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val haptics = LocalHapticFeedback.current
    fun bounds() = coords?.boundsInRoot() ?: Rect.Zero
    onGloballyPositioned { coords = it }
        .semantics {
            onTap?.let { onClick { tap?.invoke(); true } }
            onHold?.let { onLongClick { hold?.invoke(bounds()); true } }
        }
        .pointerInput(key) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val first = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    var result: String? = null
                    while (result == null) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                        result = when {
                            change == null -> "cancel"
                            !change.pressed -> { change.consume(); "tap" }
                            (change.position - down.position).getDistance() > viewConfiguration.touchSlop -> "drag"
                            else -> null
                        }
                    }
                    result
                }
                val root = { o: Offset -> coords?.localToRoot(o) ?: o }
                when (first) {
                    "tap" -> tap?.invoke()
                    "cancel" -> Unit
                    null -> if (hold != null) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        hold?.invoke(bounds())
                    }
                    else -> {
                        handlers.lift(piece, root(down.position))
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            if (!change.pressed) break
                            handlers.move(root(change.position))
                        }
                        handlers.drop()
                    }
                }
            }
        }
}

/** The channeled runes in one row, bigger than board cards, overlapping as the pool grows. */
@Composable
private fun RunePool(g: Goldfish, lifted: Lifted?, h: Handlers, modifier: Modifier, onTap: (Int) -> Unit) {
    Spread(g.pool.size, RUNE_W, 5.dp, modifier) { i ->
        val r = g.pool[i]
        val card = Cards.bySlug(g.runeSlug(r))
        val ex = r in g.runesExhausted
        val hidden = (lifted?.piece as? Piece.Rune)?.rune == r
        key(r) {
            val turn by animateFloatAsState(if (ex) 1f else 0f, tween(220), label = "exhaust")
            Box(
                Modifier.size(RUNE_W, RUNE_H).flip("r$r", "runes")
                    .piece("r$r", Piece.Rune(r), h, onTap = { onTap(r) }, onHold = null)
                    .semantics { contentDescription = "Rune ${card?.name ?: g.runeSlug(r)}" + if (ex) ", exhausted" else "" }
                    .graphicsLayer { rotationZ = 90f * turn; scaleX = 1f - 0.1f * turn; scaleY = 1f - 0.1f * turn },
            ) {
                if (hidden) return@Box
                if (card != null) CardImage(card, Modifier.fillMaxSize().shadow(4.dp, RoundedCornerShape(4.dp)), corner = 4.dp, showBanned = false)
                if (turn > 0f) Box(Modifier.fillMaxSize().clip(RoundedCornerShape(4.dp)).background(Color.Black.copy(alpha = 0.55f * turn)))
            }
        }
    }
}

/**
 * The hand, fanned gently from the bottom (cards nearly straight). A tap raises a card above the fan,
 * straight and bigger, and its neighbours part (owner: with 7+ cards they were hard to read); a tap
 * on it again, or anything else done, lowers it.
 */
@Composable
private fun Hand(g: Goldfish, lifted: Lifted?, h: Handlers, cardWidth: Dp, raised: Int?, modifier: Modifier, onTap: (Int) -> Unit, onHold: (Int, Rect) -> Unit) {
    val ids = g.of(Zone.HAND)
    val cardHeight = cardWidth * HAND_H.value / HAND_W.value
    BoxWithConstraints(modifier) {
        val n = ids.size
        val gap = if (n <= 1) 0.dp else min(62f * cardWidth.value / HAND_W.value, (maxWidth.value - cardWidth.value - 72f) / (n - 1)).dp
        // Big hands tilt less, so the outer cards stay on screen.
        val step = if (n <= 5) 3.8f else minOf(3f, 16f / (n - 1))
        val r = ids.indexOf(raised)
        ids.forEachIndexed { i, c ->
            key(c) {
                val card = Cards.bySlug(g.slug(c))
                val d = i - (n - 1) / 2f
                val up = i == r
                // Neighbours part around a raised card, more when the fan is tight.
                val part = if (r < 0 || up) 0.dp else minOf(20f, maxOf(0f, cardWidth.value * 0.5f - gap.value)).dp * (if (i < r) -1f else 1f)
                val tilt by animateFloatAsState(if (up) 0f else d * step, spring(1f, 380f, 0.1f), label = "tilt")
                val zoom by animateFloatAsState(if (up) 1.2f else 1f, spring(1f, 380f, 0.002f), label = "zoom")
                Box(
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp).zIndex(if (up) 100f else i.toFloat())
                        .offset(x = gap * d + part, y = if (up) -(cardHeight * 0.3f) else (d * d * 3f).dp)
                        .flip(c, "deck")
                        .graphicsLayer { rotationZ = tilt; scaleX = zoom; scaleY = zoom; transformOrigin = TransformOrigin(0.5f, 1f) }
                        .size(cardWidth, cardHeight)
                        .piece(c, Piece.Card(c), h, onTap = { onTap(c) }, onHold = { rect -> onHold(c, rect) })
                        .semantics { contentDescription = "In hand ${card?.name ?: g.slug(c)}" + if (up) ", raised" else "" },
                ) {
                    if (card != null && (lifted?.piece as? Piece.Card)?.copy != c) CardImage(card, Modifier.fillMaxSize().shadow(if (up) 18.dp else 10.dp, RoundedCornerShape(8.dp)), corner = 8.dp, showBanned = false)
                }
            }
        }
    }
}

/** Deck, trash and exile (once something is exiled), then DRAW over NEXT TURN. */
@Composable
private fun Bar(g: Goldfish, lifted: Lifted?, h: Handlers, target: (Target, Modifier) -> Modifier, onDraw: () -> Unit, onNext: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(BAR).background(Color.Black).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        val deck = g.of(Zone.DECK)
        Box(target(Target.DECK, Modifier).semantics { contentDescription = "Deck ${deck.size}" }) {
            val top = deck.firstOrNull()
            val shown = deck.firstOrNull { (lifted?.piece as? Piece.Card)?.copy != it }
            Pile(deck.size, PILE_W, PILE_H, Modifier.then(if (top != null) Modifier.piece("deck$top", Piece.Card(top), h, onTap = null, onHold = null) else Modifier), faceKey = shown, name = "deck") {
                if (shown != null) CardBack(Modifier.fillMaxSize()) else EmptyPile()
            }
        }
        Spacer(Modifier.width(10.dp))
        listOf(Target.TRASH to Zone.TRASH, Target.EXILE to Zone.EXILE).forEach { (t, z) ->
            val ids = g.of(z)
            if (z == Zone.EXILE && ids.isEmpty()) return@forEach
            val top = ids.lastOrNull()?.takeIf { (lifted?.piece as? Piece.Card)?.copy != it } ?: ids.getOrNull(ids.size - 2)
            val name = if (z == Zone.TRASH) "Trash" else "Exile"
            Box(target(t, Modifier).semantics { contentDescription = "$name ${ids.size}" }) {
                val last = ids.lastOrNull()
                Pile(ids.size, PILE_W, PILE_H, if (last != null) Modifier.piece("$name$last", Piece.Card(last), h, onTap = null, onHold = null) else Modifier, faceKey = top) {
                    val card = top?.let { Cards.bySlug(g.slug(it)) }
                    if (card != null) Box(Modifier.fillMaxSize().graphicsLayer { if (z == Zone.EXILE) alpha = 0.6f }) { CardImage(card, Modifier.fillMaxSize(), corner = 6.dp, showBanned = false) }
                    else EmptyPile()
                }
            }
            Spacer(Modifier.width(10.dp))
        }
        Spacer(Modifier.weight(1f))
        Column(Modifier.width(122.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BarButton("DRAW", Color(0xFF262626), Color.White, 44.dp, enabled = g.of(Zone.DECK).isNotEmpty(), onClick = onDraw)
            BarButton("NEXT TURN", C.Accent, C.OnAccent, 54.dp, onClick = onNext)
        }
    }
}

@Composable
private fun BarButton(text: String, color: Color, ink: Color, height: Dp, enabled: Boolean = true, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier.fillMaxWidth().height(height).squishWhenPressed(source, 0.95f).clip(RoundedCornerShape(14.dp)).background(color)
            .clickable(enabled = enabled, interactionSource = source, indication = ripple(), onClick = onClick).semantics { contentDescription = text },
        contentAlignment = Alignment.Center,
    ) { Text(text, color = ink.copy(alpha = if (enabled) 1f else 0.4f), fontWeight = FontWeight.Black, fontSize = 13.sp, letterSpacing = 0.6.sp, maxLines = 1) }
}

/** A pile with its count in a badge under it (the number rolls); its top card ([faceKey]) glides in and out. */
@Composable
private fun Pile(count: Int, w: Dp, h: Dp, modifier: Modifier = Modifier, faceKey: Any? = null, name: String? = null, face: @Composable () -> Unit) {
    val f = LocalFlip.current
    Box(modifier.size(w, h + 6.dp)) {
        if (name != null) Box(Modifier.size(w, h).onPlaced { c -> f.piles[name] = Rect(c.positionInRoot(), c.size.toSize()).let { Spot(it.center, it.width) } })
        key(faceKey) {
            Box(Modifier.size(w, h).then(if (faceKey != null) Modifier.flip(faceKey) else Modifier).shadow(6.dp, RoundedCornerShape(6.dp))) { face() }
        }
        RollingNumber(count, Modifier.align(Alignment.BottomCenter).clip(RoundedCornerShape(9.dp)).background(Color.Black)
            .border(1.5.dp, Color(0xFF333333), RoundedCornerShape(9.dp)).padding(horizontal = 8.dp)) {
            Text("$it", color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun EmptyPile() = Box(Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)).border(1.5.dp, Color(0xFF333333), RoundedCornerShape(6.dp)))

/**
 * The app's card back: the icon's vortex in gold on the warm dark face of the icon's cards, a gold
 * frame and a ruby at the top (colours sampled from the icon render).
 */
@Composable
fun CardBack(modifier: Modifier) {
    val vortex = painterResource(R.drawable.ic_launcher_monochrome)
    Canvas(modifier) {
        val w = size.width
        val s = w / 100f
        val r = CornerRadius(9 * s)
        drawRoundRect(Color(0xFF1C1A1B), cornerRadius = r)
        inset(3 * s) {
            drawRoundRect(Brush.radialGradient(listOf(Color(0xFF6A4C33), Color(0xFF40342B), Color(0xFF1E1916)), center = center, radius = size.maxDimension * 0.62f), cornerRadius = CornerRadius(7 * s))
            drawRoundRect(Brush.linearGradient(listOf(Color(0xFFE8CF86), Color(0xFFB19558), Color(0xFFDFB86F)), Offset.Zero, Offset(size.width, size.height)),
                cornerRadius = CornerRadius(7 * s), style = Stroke(3 * s))
        }
        inset(8.5f * s) { drawRoundRect(Color(0xFFB19558).copy(alpha = 0.45f), cornerRadius = CornerRadius(4 * s), style = Stroke(1 * s)) }
        drawCircle(Brush.radialGradient(listOf(Color(0xFFE8B84A).copy(alpha = 0.5f), Color.Transparent), center = center, radius = w * 0.45f), radius = w * 0.45f, center = center)
        // The vortex spans 49.4 of the icon's 108 units: drawn 64% of the card wide.
        val ps = w * 0.64f * 108f / 49.4f
        translate(center.x - ps / 2, center.y - ps / 2) { with(vortex) { draw(Size(ps, ps), colorFilter = ColorFilter.tint(Color(0xFFF0D77A))) } }
        val ruby = Path().apply { moveTo(50 * s, 2.5f * s); lineTo(55 * s, 8 * s); lineTo(50 * s, 13.5f * s); lineTo(45 * s, 8 * s); close() }
        drawPath(ruby, Color(0xFFB3451F))
        drawPath(ruby, Color(0xFFDFB86F), style = Stroke(1.4f * s))
    }
}

/** The lifted piece's width, height and tilt. */
private fun liftSize(p: Piece): Triple<Dp, Dp, Float> = when (p) { is Piece.Card -> Triple(LIFT_W, LIFT_H, -6f); is Piece.Rune -> Triple(RUNE_W * 1.12f, RUNE_H * 1.12f, -8f) }

/** The piece under the finger: a little bigger, tilted, with a deep shadow (the only drag cue). */
@Composable
private fun LiftedPiece(g: Goldfish, l: Lifted, origin: Offset) {
    val density = LocalDensity.current
    val (w, h, tilt) = liftSize(l.piece)
    val pop = remember { Animatable(0f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, tween(140)) }
    val slug = when (val p = l.piece) { is Piece.Card -> g.slug(p.copy); is Piece.Rune -> g.runeSlug(p.rune) }
    val card = Cards.bySlug(slug) ?: return
    val at = l.at - origin
    val x = with(density) { (at.x - (w / 2).toPx()).roundToInt() }
    val y = with(density) { (at.y - (h * 0.75f).toPx()).roundToInt() }
    Box(Modifier.offset { IntOffset(x, y) }.size(w, h).graphicsLayer { rotationZ = tilt * pop.value; val s = 0.85f + 0.15f * pop.value; scaleX = s; scaleY = s }
        .shadow(18.dp, RoundedCornerShape(7.dp))) {
        CardImage(card, Modifier.fillMaxSize(), corner = 7.dp, showBanned = false)
    }
}

/** Hold menu over a dimmed board: the card raised where it lies, Buff · Exile · Inspect beside it. */
@Composable
private fun CardMenu(g: Goldfish, c: Int, at: Rect, origin: Offset, onDismiss: () -> Unit, onBuff: () -> Unit, onExile: () -> Unit, onInspect: () -> Unit) {
    val density = LocalDensity.current
    val card = Cards.bySlug(g.slug(c))
    val zone = g.zoneOf(c)
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(160)) }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f * appear.value)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)) {
        val r = at.translate(-origin)
        val menuW = 180.dp
        with(density) {
            if (card != null) Box(Modifier.offset { IntOffset(r.left.roundToInt(), r.top.roundToInt()) }.size(r.width.toDp(), r.height.toDp())
                .graphicsLayer { val s = 1f + 0.08f * appear.value; scaleX = s; scaleY = s }) {
                CardImage(card, Modifier.fillMaxSize().border(2.dp, Color.White, RoundedCornerShape(5.dp)), corner = 5.dp, showBanned = false)
            }
            val right = r.right + 12.dp.toPx()
            val x = if (right + menuW.toPx() < constraints.maxWidth) right else (r.left - 12.dp.toPx() - menuW.toPx()).coerceAtLeast(8.dp.toPx())
            val exile = zone != Zone.EXILE && zone != Zone.LEGEND
            val rows = (if (zone in Goldfish.BOARD) 1 else 0) + (if (exile) 1 else 0) + 1
            val y = r.top.coerceIn(8.dp.toPx(), (constraints.maxHeight - (rows * 52 + 16).dp.toPx()).coerceAtLeast(8.dp.toPx()))
            Column(
                Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) }.width(menuW)
                    .graphicsLayer { alpha = appear.value; val s = 0.92f + 0.08f * appear.value; scaleX = s; scaleY = s }.shadow(18.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp))
                    .background(C.Panel).border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp)).padding(vertical = 6.dp),
            ) {
                if (zone in Goldfish.BOARD) MenuRow(Icons.Default.Add, if (c in g.buffed) "Remove buff" else "Buff", onClick = onBuff)
                if (exile) MenuRow(Icons.Default.Block, "Exile", onClick = onExile)
                MenuRow(Icons.Default.Search, "Inspect", onClick = onInspect)
            }
        }
    }
}

/** "Turn 4" for a moment after NEXT TURN (owner: just the turn, nothing else). */
@Composable
private fun TurnToast(turn: Int, modifier: Modifier) {
    var shown by remember { mutableStateOf<Int?>(null) }
    var last by remember { mutableIntStateOf(turn) }
    LaunchedEffect(turn) {
        // Only when a turn starts (not on opening or undoing back a turn).
        if (turn <= last) { last = turn; return@LaunchedEffect }
        last = turn; shown = turn; delay(1400); shown = null
    }
    AnimatedVisibility(shown != null, modifier, enter = fadeIn(), exit = fadeOut()) {
        Text("Turn ${shown ?: turn}", color = C.OnAccent, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp,
            modifier = Modifier.shadow(8.dp, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp)).background(C.Accent).padding(horizontal = 16.dp, vertical = 8.dp))
    }
}

/**
 * Picking a battlefield (a sheet over the board). Yours: the deck's battlefields first, a line, then
 * every other one A–Z; the opponent's: every battlefield A–Z. "None" clears a pick, and stands first
 * when the deck has no battlefields.
 */
@Composable
private fun FieldSheet(side: Int, current: String?, deckFields: List<String>, onPick: (String?) -> Unit, onClose: () -> Unit) {
    val all = remember { Battlefields.all.map { it.name }.distinct().sorted() }
    val first = if (side == 0) deckFields.distinct() else emptyList()
    val rest = all.filter { n -> first.none { it.equals(n, ignoreCase = true) } }
    val none = current != null || (side == 0 && deckFields.isEmpty())
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(240, easing = FastOutSlowInEasing)) }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f * appear.value)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)) {
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.72f).graphicsLayer { translationY = size.height * (1f - appear.value) }
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(C.Panel).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}.padding(horizontal = 14.dp),
        ) {
            Box(Modifier.padding(vertical = 10.dp).align(Alignment.CenterHorizontally).size(40.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF444444)))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (none) item("none") {
                    Box(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF24252A)).clickable { onPick(null) }
                        .semantics { contentDescription = "No battlefield" }, contentAlignment = Alignment.Center) {
                        Text("None", color = Color(0xFFCCCCCC), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    }
                }
                items(first, key = { "d$it" }) { FieldRow(it, it == current) { onPick(it) } }
                if (first.isNotEmpty()) item("line") { Box(Modifier.padding(horizontal = 4.dp, vertical = 4.dp).fillMaxWidth().height(1.dp).background(Color(0xFF2E2F33))) }
                items(rest, key = { "a$it" }) { FieldRow(it, it == current) { onPick(it) } }
                item("end") { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun FieldRow(name: String, chosen: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(Modifier.fillMaxWidth().height(62.dp).clip(shape).then(if (chosen) Modifier.border(2.5.dp, C.Accent, shape) else Modifier)
        .clickable(onClick = onClick).semantics { contentDescription = "Battlefield $name" + if (chosen) ", chosen" else "" }) {
        BattlefieldThumb(name, Modifier.fillMaxSize(), corner = 0)
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color.Black.copy(alpha = 0.75f), 0.7f to Color.Transparent)))
        Text(name, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 14.dp))
    }
}
