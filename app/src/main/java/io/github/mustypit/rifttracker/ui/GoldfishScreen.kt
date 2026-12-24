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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BackHand
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Recycling
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import io.github.mustypit.rifttracker.R
import io.github.mustypit.rifttracker.game.Battlefields
import io.github.mustypit.rifttracker.game.Cards
import io.github.mustypit.rifttracker.game.Goldfish
import io.github.mustypit.rifttracker.game.Zone
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** What's being dragged: a card copy or a channeled rune. */
private sealed interface Piece {
    data class Card(val copy: Int) : Piece
    data class Rune(val rune: Int) : Piece
}

/**
 * A piece under the finger, at [at] (root pixels). It comes up from where it lay ([start]) to the finger, growing to
 * [width] and turning upright and face up, and leans the way it's dragged. [over] and [index]: the zone under the
 * finger and the place it would take there, which that zone keeps open. [wide]: it would lie sideways there.
 */
private class Lift(val piece: Piece, val key: Any, at: Offset, start: Spot, turned: Float, face: Float, val width: Float, private val density: Float) {
    var at by mutableStateOf(at)
    var over by mutableStateOf<Target?>(null)
    var index by mutableIntStateOf(0)
    var wide by mutableStateOf(false)
    val off = Animatable(start.center - at, Offset.VectorConverter)
    val wid = Animatable(start.width)
    val lean = Animatable(start.tilt)
    val turn = Animatable(turned)
    val face = Animatable(face)
    private val tracker = VelocityTracker()

    fun start(scope: CoroutineScope) {
        fun up(a: Animatable<Float, *>, to: Float, s: Float = Crisp.LIFT) = scope.launch { a.animateTo(to, spring(1f, s, 0.002f)) }
        scope.launch { off.animateTo(Offset(0f, -width * PIECE_RATIO / 4), spring(1f, Crisp.LIFT, Offset(0.5f, 0.5f))) }
        scope.launch { wid.animateTo(width, spring(1f, Crisp.LIFT, 0.5f)) }
        up(lean, 0f, LEAN); up(turn, 0f); up(face, 1f, Crisp.FACE)
    }

    fun move(to: Offset, time: Long, scope: CoroutineScope) {
        at = to
        tracker.addPosition(time, to)
        val lean = (tracker.calculateVelocity().x / density * 0.016f).coerceIn(-9f, 9f)
        scope.launch { this@Lift.lean.animateTo(lean, spring(1f, LEAN, 0.1f)); this@Lift.lean.animateTo(0f, spring(1f, LEAN, 0.1f)) }
    }

    /** Where it's let go, and how fast it was going. */
    fun spot() = Spot(at + off.value, wid.value, lean.value, drop = true, speed = tracker.calculateVelocity().let { Offset(it.x, it.y) })

    private companion object { const val LEAN = 676f }
}

/**
 * Where a dragged piece can land. Cards: any zone (the champion's only takes the champion); runes: the
 * rune deck (recycling) or, from the rune deck, the runes (channeling).
 */
private enum class Target(val zone: Zone?) {
    HAND(Zone.HAND), CHAMPION(Zone.CHAMPION), BASE(Zone.BASE), MINE(Zone.MINE), THEIRS(Zone.THEIRS), DECK(Zone.DECK), TRASH(Zone.TRASH),
    EXILE(Zone.EXILE), RUNE_DECK(null), RUNES(null)
}

private val CARD_W = 76.dp
private val RUNE_W = 48.dp
private val RUNE_H = 67.dp
private val HAND_W = 112.dp
private val HAND_H = 156.dp
private val LIFT_W = 96.dp
private val PILE_W = 60.dp
private val PILE_H = 84.dp
internal val BAR = 124.dp
private val FIELD = 188.dp

/** Where an open pile's panel goes over the board. */
internal data class PanelFrame(val left: Dp, val width: Dp, val bottom: Dp, val maxHeight: Dp, val across: Int)

/**
 * Sizes for this phone, in the mockups' units. Upright (360×780): extra height goes to the hand (bigger cards, up to
 * 1.2×) and the base, never the battlefields (owner). On its side (740×360, [wide]): a rail with the turn and points,
 * the board, then the piles and buttons; the hand's cards reach [sink] below the edge and a tapped one comes all the way up.
 */
private class Fit(
    val wide: Boolean, val field: Dp, val band: Dp, val base: Dp, val baseCard: Dp, val legend: Dp, val runes: Dp,
    val hand: Dp, val sink: Dp, val panel: PanelFrame,
) {
    /** Battlefield cards, smaller when the battlefields are low. */
    val fieldCard: Dp
        get() = ((this.field - band).value - 17f).div(PIECE_RATIO).coerceIn(44f, CARD_W.value).dp

    companion object {
        fun upright(w: Dp, h: Dp): Fit {
            val extra = h.value - TALL
            val hand = minOf(maxOf(extra, 0f) * 0.4f, HAND_H.value * 0.2f)
            val base = 130f + maxOf(extra, 0f) - hand
            return Fit(false, maxOf(FIELD.value + minOf(extra, 0f), 110f).dp, 46.dp, base.dp, minOf((base - 14f) / PIECE_RATIO, 96f).dp, 60.dp, 94.dp,
                (HAND_W.value * (HAND_H.value + hand) / HAND_H.value).dp, 0.dp, PanelFrame(8.dp, w - 16.dp, BAR + 8.dp, h - BAR - 70.dp, 3))
        }

        fun sideways(w: Dp, h: Dp): Fit {
            // Extra height first shows more of the hand, then makes the battlefields and base taller.
            val hand = 104.dp
            val full = hand.value * HAND_H.value / HAND_W.value
            val row = (150f + maxOf(0f, h.value - 244f - full - 24f)).coerceAtMost(210f)
            val room = h.value - row - 94f - 16f
            return Fit(true, row.dp, 38.dp, row.dp, minOf((row - 50f) / PIECE_RATIO, 84f).dp, 51.dp, 80.dp, hand, maxOf(0f, full - room).dp,
                PanelFrame(RAIL, w - RAIL - SIDE - 6.dp, 8.dp, h - 16.dp, 5))
        }
    }
}
private const val TALL = 780f
/** On its side: the rail's and the piles' widths. */
private val RAIL = 58.dp
private val SIDE = 144.dp
private val TOP = 52.dp
internal val ZoneLabel = Color(0xFF8A8A8A)
private val Lane = Color(0xFF161719)
private val LaneShape = RoundedCornerShape(12.dp)

/**
 * Goldfishing a kept sample hand (owner's mockups): two battlefields (tap "+" to pick), the base, then one row with
 * the legend, the champion (until it's played) and the runes (overlapping as they grow) beside the rune deck, the
 * hand fanned at the bottom, then the deck, trash and exile piles and DRAW · NEXT TURN. On its side, the turn and
 * points are on the left, the piles and buttons on the right, and the base is beside the battlefields.
 * Drag any card anywhere (the lifted card and the place that opens for it are the only cues: owner, no
 * outlines); tap exhausts or readies; hold opens Buff · Recycle · Exile · Inspect. Runes: tap exhausts, drop on the
 * rune deck recycles. Tap the trash or exile to look through it; hold the deck and pick Predict to look at its top
 * cards ([PileView]).
 * Back or ⋮ → New hand asks first; ↶ undoes any change. Dark in both themes, full screen like the counter.
 */
@Composable
fun GoldfishScreen(vm: MainViewModel, id: Long) {
    // The approved mockups are a 360×780 dp phone, and one 360 dp high on its side: everything scales by the same factor to fit this one
    // (owner: proportionally); height still left over goes to the hand and base (see [Fit]).
    // Nothing under the camera cutout (owner): the board fits in what's left.
    Box(Modifier.fillMaxSize().background(Color.Black).windowInsetsPadding(WindowInsets.displayCutout)) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val scale = if (maxWidth > maxHeight) minOf(maxWidth.value / 740f, maxHeight.value / 360f) else minOf(maxWidth.value / 360f, maxHeight.value / TALL)
            val density = LocalDensity.current
            val flip = remember { Flip() }
            val view = LocalViewConfiguration.current
            // A hold opens its menu sooner than the phone's own long press.
            val quick = remember(view) { object : ViewConfiguration by view { override val longPressTimeoutMillis get() = 300L } }
            CompositionLocalProvider(LocalDensity provides Density(density.density * scale, density.fontScale), LocalFlip provides flip, LocalViewConfiguration provides quick) {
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
    var lifted by remember { mutableStateOf<Lift?>(null) }
    // The trash or exile, open to look through (or the deck, predicting), and the card in it shown large.
    var open by rememberSaveable { mutableStateOf<Zone?>(null) }
    // The deck's cards seen while predicting: its top ones.
    var predicted by rememberSaveable { mutableStateOf(emptyList<Int>()) }
    var zoomed by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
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

    FullScreen()

    // Changes the game; pieces glide from where they are now, the [dropped] one from the finger.
    fun change(dropped: Pair<Any, Spot>? = null, f: (Goldfish) -> Goldfish) {
        flip.on = true; raised = null
        // A glide left from an earlier drop (a rune recycled out of sight) is forgotten first.
        flip.from.clear()
        if (open == null) flip.over.clear()
        val old = vm.fish.value ?: return
        dropped?.let { (key, spot) -> flip.from[key] = spot }
        vm.changeFish(f)
        vm.fish.value?.let { flip.changed(old, it, dropped, open) }
    }
    fun undo() {
        val old = vm.fish.value ?: return
        flip.on = true; raised = null; flip.over.clear(); flip.waits.clear(); flip.turnWaits.clear()
        vm.undoFish()
        vm.fish.value?.let { flip.changed(old, it, null, null) }
    }
    /** In quick steps: what's exhausted readies from left to right, the runes come one after the other, then the card. */
    fun nextTurn() {
        (g.exhausted.toList<Any>() + g.runesExhausted.map { "r$it" }).sortedBy { flip.last[it]?.center?.x ?: 0f }.forEachIndexed { i, k -> flip.turnWaits[k] = i * 14L }
        g.runeDeck.take(Goldfish.CHANNEL).forEachIndexed { i, r -> flip.waits["r$r"] = 70L + i * 45L }
        g.of(Zone.DECK).firstOrNull()?.let { flip.waits[it] = 170L }
        change { it.nextTurn() }
    }

    /** Opens a pile: its cards spread out from it, the newest first. */
    fun openPile(z: Zone) {
        val spot = flip.piles[Flip.PILES[z]] ?: return
        flip.on = true; raised = null; flip.over.clear()
        g.of(z).reversed().forEachIndexed { i, c ->
            flip.last[c] = spot; flip.turns[c] = 0f; flip.faces[c] = 1f; flip.over[c] = true
            if (i > 0) flip.waits[c] = minOf(i, 14) * 9L
        }
        open = z
    }
    /** Predicting: turns up the deck's next card, flying out of it. */
    fun predictMore() {
        val c = g.of(Zone.DECK).firstOrNull { it !in predicted } ?: return
        flip.piles["deck"]?.let { flip.last[c] = it }
        flip.on = true; flip.turns[c] = 0f; flip.faces[c] = 0f; flip.over[c] = true
        predicted = predicted + c
    }
    fun predict() {
        raised = null; flip.over.clear(); flip.last.remove(MORE); flip.over[MORE] = true
        predicted = emptyList()
        open = Zone.DECK
        predictMore()
    }
    fun closePile() {
        val z = open ?: return
        val spot = flip.piles[Flip.PILES[z]]
        val deck = z == Zone.DECK
        val ids = if (deck) g.of(z).filter { it in predicted } else g.of(z).reversed()
        // All but the top card (the pile shows that one) glide back as ghosts.
        ids.forEachIndexed { i, c ->
            val at = flip.where(c) ?: return@forEachIndexed
            flip.last[c] = at
            if (i > 0 && spot != null && flip.inPile(c)) flip.ghosts += Ghost(Cards.bySlug(g.slug(c)), at, spot, down = deck, face = 1f, turn = 0f)
        }
        open = null; zoomed = null
    }
    /** Something done with a card out of the open pile (or the top one, closed). */
    fun take(c: Int, f: (Goldfish) -> Goldfish) {
        flip.over[c] = true
        change(f = f)
        open?.let { z -> if (vm.fish.value?.of(z).orEmpty().none { z != Zone.DECK || it in predicted }) open = null }
    }
    /** A predicted card, to the bottom of the deck. */
    fun recyclePredicted(c: Int) {
        val at = flip.where(c); val pile = flip.piles["deck"]
        predicted = predicted - c
        take(c) { it.recycle(c) }
        if (at != null && pile != null) flip.ghosts += Ghost(Cards.bySlug(g.slug(c)), at, pile, down = true, face = 1f, turn = 0f)
    }
    BackHandler {
        when {
            picking != null -> picking = null
            menu != null -> menu = null
            zoomed != null -> zoomed = null
            open != null -> closePile()
            else -> ending = false
        }
    }

    fun targetAt(at: Offset, p: Piece): Target? = when (p) {
        is Piece.Card -> listOf(Target.DECK, Target.TRASH, Target.EXILE, Target.MINE, Target.THEIRS, Target.CHAMPION, Target.BASE, Target.HAND)
        is Piece.Rune -> listOf(Target.RUNE_DECK, Target.RUNES)
    }.firstOrNull { targets[it]?.contains(at) == true }
    /** Opens a place for the lifted piece in the zone under the finger, between the pieces beside it. */
    fun track(l: Lift) {
        val t = targetAt(l.at, l.piece)
        val row: List<Any>? = when (val p = l.piece) {
            is Piece.Card -> t?.zone?.takeIf { p.copy != g.legend && (it in Goldfish.BOARD || it == Zone.HAND) }?.let { g.of(it) }
            is Piece.Rune -> if (t == Target.RUNES) g.pool.map { "r$it" } else null
        }
        l.over = if (row != null) t else null
        if (row != null) {
            val rest = row.filter { it != l.key }
            l.index = if (l.piece is Piece.Rune && l.piece.rune !in g.pool) rest.size else rest.count { (flip.last[it]?.center?.x ?: 0f) < l.at.x }
        }
        // Units come in, and move, exhausted; rearranging leaves a card as it is.
        l.wide = (l.piece as? Piece.Card)?.let { it.copy in g.exhausted || (it.copy in g.units && g.zoneOf(it.copy) != t?.zone) } ?: false
    }
    fun lift(p: Piece, at: Offset) {
        val key: Any = when (p) { is Piece.Card -> p.copy; is Piece.Rune -> "r${p.rune}" }
        val width = with(density) { (if (p is Piece.Card) LIFT_W else RUNE_W * 1.12f).toPx() }
        val start = flip.where(key) ?: Spot(at, width)
        flip.on = true; menu = null; raised = null
        flip.over.clear(); flip.flying.remove(key); flip.held = key
        lifted = Lift(p, key, at, start, flip.turns[key] ?: 0f, flip.faces[key] ?: 1f, width, density.density).also { it.start(scope); track(it) }
    }
    fun drop() {
        val l = lifted ?: return
        lifted = null; flip.held = null
        // The dropped piece glides from where it was under the finger to its place.
        val spot = l.spot()
        flip.turns[l.key] = l.turn.value; flip.faces[l.key] = l.face.value; flip.looks.remove(l.key)
        val t = targetAt(l.at, l.piece)
        val i = l.index.takeIf { l.over != null }
        var stays = true
        when (val p = l.piece) {
            is Piece.Card -> if (t != null) {
                stays = g.zoneOf(p.copy) == t.zone
                if (!stays) change(l.key to spot) { it.move(p.copy, t.zone!!, i) }
                else if (i != null) vm.arrangeFish { it.move(p.copy, t.zone!!, i) }
            }
            is Piece.Rune -> when {
                p.rune in g.pool && t == Target.RUNE_DECK -> { stays = false; change(l.key to spot) { it.recycleRune(p.rune) } }
                p.rune == g.runeDeck.firstOrNull() && t == Target.RUNES -> { stays = false; change(l.key to spot) { it.channel() } }
                p.rune in g.pool && i != null -> vm.arrangeFish { it.arrangeRune(p.rune, i) }
            }
        }
        // Still in its zone: no new place to be laid out in, so it starts back from the finger where it is.
        if (stays || vm.fish.value === g) {
            flip.from[l.key] = spot
            flip.starts[l.key]?.invoke(spot)
        }
        flip.drops++
    }
    val handlers = Handlers(
        lift = ::lift,
        move = { at, time -> lifted?.let { it.move(at, time, scope); track(it) } },
        drop = ::drop,
    )
    fun Modifier.target(t: Target) = onGloballyPositioned { targets[t] = it.boundsInRoot() }

    BoxWithConstraints(Modifier.fillMaxSize().background(C.Stage).onGloballyPositioned { origin = it.positionInRoot() }) {
        val fit = if (maxWidth > maxHeight) Fit.sideways(maxWidth, maxHeight) else Fit.upright(maxWidth, maxHeight)
        val hold = { c: Int, r: Rect -> menu = c to r }
        val field: @Composable (Int, Modifier) -> Unit = { side, m ->
            val zone = if (side == 0) Zone.MINE else Zone.THEIRS
            val t = if (side == 0) Target.MINE else Target.THEIRS
            Column(m.background(Lane, LaneShape).target(t).semantics { contentDescription = if (side == 0) "Your battlefield" else "Their battlefield" }) {
                FieldBand(g.fields[side], side, fit.band) { picking = side }
                ZoneRow(g, zone, lifted, handlers, onTap = { c -> change { it.tap(c) } }, onHold = hold,
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = if (fit.wide) 5.dp else 8.dp), cardWidth = fit.fieldCard, target = t)
            }
        }
        // A zone's name shows while it's empty.
        val zoneBox: @Composable (Zone, String, Dp, Modifier) -> Unit = { zone, label, card, m ->
            val target = when (zone) { Zone.CHAMPION -> Target.CHAMPION; Zone.BASE -> Target.BASE; else -> null }
            Box(m.fillMaxHeight().background(Lane, LaneShape).then(if (target != null) Modifier.target(target) else Modifier)
                .semantics { contentDescription = when (zone) { Zone.LEGEND -> "Legend zone"; Zone.CHAMPION -> "Champion zone"; else -> "Base" } }) {
                val named by animateFloatAsState(if (g.of(zone).isEmpty()) 1f else 0f, tween(120), label = "label")
                Text(label, style = Caps.copy(fontSize = 9.sp, letterSpacing = 0.8.sp), color = ZoneLabel, maxLines = 1,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp).alpha(named))
                ZoneRow(g, zone, lifted, handlers, onTap = { c -> change { it.tap(c) } }, onHold = hold,
                    modifier = Modifier.fillMaxSize().padding(horizontal = if (zone == Zone.BASE) 8.dp else 5.dp), cardWidth = card, target = target?.takeIf { it == Target.BASE })
            }
        }
        // Legend, champion and runes in one row (owner). The champion's zone is there while it's in it, or held (to put it back).
        val runeRow: @Composable (Modifier) -> Unit = { m ->
            Row(m.height(fit.runes)) {
                if (g.legend != null) {
                    zoneBox(Zone.LEGEND, "LEGEND", fit.legend, Modifier.width(fit.legend + 10.dp))
                    Spacer(Modifier.width(6.dp))
                }
                val champion = g.champion != null && (g.of(Zone.CHAMPION).isNotEmpty() || lifted?.key == g.champion)
                if (champion) {
                    zoneBox(Zone.CHAMPION, "CHAMPION", fit.legend, Modifier.width(fit.legend + 10.dp))
                    Spacer(Modifier.width(6.dp))
                }
                // The runes glide over when the champion's zone comes or goes; their lane's edge goes with them.
                val edge by animateFloatAsState(if (champion) 0f else 1f, spring(1f, Crisp.MOVE, 0.002f), label = "lane")
                Row(Modifier.weight(1f).fillMaxHeight().drawBehind {
                    val shift = (fit.legend + 16.dp).toPx() * ((if (champion) 0f else 1f) - edge)
                    drawRoundRect(Lane, Offset(shift, 0f), Size(size.width - shift, size.height), CornerRadius(12.dp.toPx()))
                }.target(Target.RUNES).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RunePool(g, lifted, handlers, Modifier.weight(1f).height(RUNE_H)) { r -> change { it.tapRune(r) } }
                    // The top rune drags out onto the runes to be channeled by hand.
                    val liftedRune = (lifted?.piece as? Piece.Rune)?.rune
                    val top = g.runeDeck.firstOrNull { it != liftedRune }
                    val first = g.runeDeck.firstOrNull()
                    Row(Modifier.target(Target.RUNE_DECK).semantics { contentDescription = "Rune deck ${g.runeDeck.size}" }, verticalAlignment = Alignment.CenterVertically) {
                        Pile(g.runeDeck.size, RUNE_W, RUNE_H, if (first != null) Modifier.piece("rd$first", Piece.Rune(first), handlers, onTap = null, onHold = null) else Modifier,
                            faceKey = top?.let { "r$it" }, name = "runes") { if (top != null) TwoSided("r$top", Cards.bySlug(g.runeSlug(top)), up = false, 4.dp, Modifier.fillMaxSize()) else EmptyPile() }
                    }
                }
            }
        }
        val hand: @Composable (Modifier) -> Unit = { m ->
            Hand(g, lifted, handlers, fit.hand, fit.sink, fit.wide, raised, m.target(Target.HAND), onTap = { c -> raised = if (raised == c) null else c }, onHold = hold)
        }
        val back = { ending = false }
        val more1 = { more = true }
        val points = { d: Int -> change { it.points(d) } }
        val pile: @Composable (Zone) -> Unit = { z ->
            if (z == Zone.DECK) DeckPile(g, lifted, open == z, g.of(z).size > predicted.size, handlers, Modifier.target(Target.DECK), onHold = hold)
            else DiscardPile(g, z, lifted, open == z, handlers, Modifier.target(if (z == Zone.TRASH) Target.TRASH else Target.EXILE), onOpen = { openPile(z) }, onHold = hold)
        }
        val buttons: @Composable (Modifier) -> Unit = { m ->
            Column(m, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BarButton("DRAW", Color(0xFF262626), Color.White, 44.dp, enabled = g.of(Zone.DECK).isNotEmpty(), onClick = { change { it.draw() } })
                BarButton("NEXT TURN", C.Accent, C.OnAccent, 54.dp, onClick = ::nextTurn)
            }
        }
        if (fit.wide) Row(Modifier.fillMaxSize()) {
            Rail(g, canUndo, onBack = back, onUndo = ::undo, onMore = more1, onPoints = points)
            Column(Modifier.weight(1f).fillMaxHeight().padding(top = 8.dp)) {
                Row(Modifier.height(fit.field).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    field(0, Modifier.weight(0.315f).fillMaxHeight()); field(1, Modifier.weight(0.315f).fillMaxHeight())
                    zoneBox(Zone.BASE, "BASE", fit.baseCard, Modifier.weight(0.5f))
                }
                runeRow(Modifier.padding(top = 6.dp).fillMaxWidth())
                hand(Modifier.fillMaxWidth().weight(1f))
            }
            Column(Modifier.padding(start = 6.dp).width(SIDE).fillMaxHeight().background(Color.Black).padding(horizontal = 9.dp, vertical = 10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { pile(Zone.DECK); pile(Zone.TRASH) }
                Spacer(Modifier.height(10.dp))
                pile(Zone.EXILE)
                Spacer(Modifier.weight(1f))
                buttons(Modifier.fillMaxWidth())
            }
        } else Column(Modifier.fillMaxSize()) {
            TopBar(g, canUndo, onBack = back, onUndo = ::undo, onMore = more1, onPoints = points)
            Row(Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp).height(fit.field).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                field(0, Modifier.weight(1f).fillMaxHeight()); field(1, Modifier.weight(1f).fillMaxHeight())
            }
            Row(Modifier.padding(start = 8.dp, end = 8.dp, top = 6.dp).height(fit.base)) { zoneBox(Zone.BASE, "BASE", fit.baseCard, Modifier.fillMaxWidth()) }
            runeRow(Modifier.padding(start = 8.dp, end = 8.dp, top = 6.dp).fillMaxWidth())
            hand(Modifier.fillMaxWidth().weight(1f).padding(bottom = 8.dp))
            Row(Modifier.fillMaxWidth().height(BAR).background(Color.Black).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pile(Zone.DECK); pile(Zone.TRASH); pile(Zone.EXILE)
                Spacer(Modifier.weight(1f))
                buttons(Modifier.width(122.dp))
            }
        }

        // Pieces in flight are drawn over every zone and the bar (each zone would cover what passes under it), but
        // under an open pile, except those going in or out of it.
        fun Modifier.flights(over: Boolean) = drawWithContent {
            drawContent()
            flip.flying.forEach { (key, fl) ->
                // Into the hand under the open pile: gone by the time it's there.
                val covered = open != null && key is Int && g.zoneOf(key) == Zone.HAND
                if ((key in flip.over) == over) fl.draw(this, origin, fade = if (over && covered) 70.dp.toPx() else 0f)
            }
        }
        Box(Modifier.fillMaxSize().flights(over = false))
        PileView(g, open, predicted, zoomed, origin, fit.panel, when (open) { Zone.TRASH -> targets[Target.TRASH]; Zone.EXILE -> targets[Target.EXILE]; else -> targets[Target.DECK] },
            onClose = ::closePile, onZoom = { zoomed = it }, onHold = hold, onMore = ::predictMore)
        flip.ghosts.toList().forEach { key(it) { GhostPiece(it, origin) } }
        Box(Modifier.fillMaxSize().flights(over = true))
        lifted?.let { l -> key(l) { LiftedPiece(g, l, origin) } }
        zoomed?.let { c -> key(c) { ZoomedCard(g, c, origin, fit.panel, fit.wide) { zoomed = null } } }
        menu?.let { (c, r) ->
            val zone = g.zoneOf(c)
            val pile = zone == Zone.TRASH || zone == Zone.EXILE || zone == Zone.DECK
            fun done(f: (Goldfish) -> Goldfish): () -> Unit = { menu = null; if (pile) take(c, f) else change(f = f) }
            val toHand = MenuItem(Icons.Default.BackHand, "To hand", done { it.move(c, Zone.HAND) })
            val exile = MenuItem(Icons.Default.Block, "Exile", done { it.exile(c) })
            val rows = when {
                // Nothing is looked at before it's asked for.
                zone == Zone.DECK && open == null -> listOf(MenuItem(Icons.Default.Visibility, "Predict") { menu = null; predict() })
                zone == Zone.DECK -> listOf(MenuItem(Icons.Default.VerticalAlignTop, "Top of deck", done { it.toTop(c) }), toHand,
                    MenuItem(Icons.Default.Recycling, "Recycle") { menu = null; recyclePredicted(c) }, exile)
                else -> buildList {
                    if (zone in Goldfish.BOARD) add(MenuItem(Icons.Default.Add, if (c in g.buffed) "Remove buff" else "Buff", done { it.buff(c) }))
                    if (zone != Zone.LEGEND) add(MenuItem(Icons.Default.Recycling, "Recycle", done { it.recycle(c) }))
                    if (zone != Zone.EXILE && zone != Zone.LEGEND) add(exile)
                    if (pile) add(toHand) else add(MenuItem(Icons.Default.Search, "Inspect") { menu = null; vm.push(Screen.CardDetail(g.slug(c))) })
                }
            }
            CardMenu(g, c, r, origin, beside = !pile || fit.wide, down = zone == Zone.DECK && open == null, onDismiss = { menu = null }, rows = rows)
        }
        picking?.let { side ->
            FieldSheet(side, g.fields[side], deck?.battlefields.orEmpty(), onPick = { n -> change { it.field(side, n) }; picking = null }, onClose = { picking = null })
        }
        if (more) Box(if (fit.wide) Modifier.align(Alignment.BottomStart).padding(start = RAIL, bottom = 72.dp).width(236.dp) else Modifier.align(Alignment.TopEnd).padding(top = 6.dp)) {
            DarkMenu(onDismiss = { more = false }, below = if (fit.wide) 0.dp else 44.dp) {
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

private class Handlers(val lift: (Piece, Offset) -> Unit, val move: (Offset, Long) -> Unit, val drop: () -> Unit)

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

/** The top bar's controls down the left side, with the phone on its side. */
@Composable
private fun Rail(g: Goldfish, canUndo: Boolean, onBack: () -> Unit, onUndo: () -> Unit, onMore: () -> Unit, onPoints: (Int) -> Unit) {
    Column(Modifier.width(RAIL).fillMaxHeight().padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White) }
        RollingText("Turn ${g.turn}", Modifier) { Text(it, color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp, maxLines = 1) }
        Column(Modifier.width(46.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF1D1E20)), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("+", color = Color(0xFFBBBBBB), fontSize = 18.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().clickable { onPoints(1) }.semantics { contentDescription = "More points" }.padding(vertical = 5.dp))
            Row(Modifier.semantics(mergeDescendants = true) { contentDescription = "Points ${g.points}" }) {
                RollingNumber(g.points) { Text("$it", color = Color.White, fontWeight = FontWeight.Black, fontSize = 15.sp) }
                Text("/${Goldfish.WIN}", color = Color(0xFF777777), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            Text("−", color = Color(0xFFBBBBBB), fontSize = 18.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().clickable { onPoints(-1) }.semantics { contentDescription = "Fewer points" }.padding(vertical = 5.dp))
        }
        IconButton(onClick = onUndo, enabled = canUndo) { Icon(Icons.AutoMirrored.Filled.Undo, "Undo", tint = Color.White.copy(alpha = if (canUndo) 0.9f else 0.3f)) }
        IconButton(onClick = onMore) { Icon(Icons.Default.MoreVert, "Game options", tint = Color.White.copy(alpha = 0.9f)) }
    }
}

/** A short label that rolls up when it changes (the turn). */
@Composable
private fun RollingText(text: String, modifier: Modifier, content: @Composable (String) -> Unit) {
    AnimatedContent(text, modifier, transitionSpec = {
        (slideInVertically(tween(130)) { it } + fadeIn(tween(130))) togetherWith (slideOutVertically(tween(130)) { -it } + fadeOut(tween(130)))
    }, label = "turn") { content(it) }
}

/** A battlefield's band: its art and name, or "+" to pick one. */
@Composable
private fun FieldBand(name: String?, side: Int, height: Dp, onClick: () -> Unit) {
    val who = if (side == 0) "your" else "their"
    Box(Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)).clickable(onClick = onClick)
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

/** A zone's cards in one row, spread out, overlapping when they don't fit; [target]: where a lifted card finds a place opening for it. */
@Composable
private fun ZoneRow(
    g: Goldfish, zone: Zone, lifted: Lift?, h: Handlers,
    onTap: (Int) -> Unit, onHold: (Int, Rect) -> Unit, modifier: Modifier, cardWidth: Dp, target: Target? = null,
) {
    val label = when (zone) { Zone.MINE -> "Your battlefield"; Zone.THEIRS -> "Their battlefield"; Zone.LEGEND -> "Legend"; Zone.CHAMPION -> "Champion"; else -> "Base" }
    val narrow = zone == Zone.LEGEND || zone == Zone.CHAMPION
    PieceRow(g.of(zone), cardWidth, 8.dp, modifier, lifted, target, keyOf = { it }, wide = { !narrow && it in g.exhausted }) { c ->
        BoardCard(g, c, label, cardWidth, narrow, hidden = lifted?.key == c, h, onTap = { onTap(c) }, onHold = { r -> onHold(c, r) })
    }
}

/**
 * Lays out [ids] in a row, [gap] apart, closer (overlapping) when the row is too narrow; centred vertically.
 * [wide] ones lie sideways and take that much room. The lifted one takes none, and over [target] a place opens
 * where it would land.
 */
@Composable
private fun PieceRow(
    ids: List<Int>, itemWidth: Dp, gap: Dp, modifier: Modifier, lifted: Lift?, target: Target?,
    keyOf: (Int) -> Any, wide: (Int) -> Boolean, item: @Composable (Int) -> Unit,
) {
    val held = ids.indexOfFirst { keyOf(it) == lifted?.key }
    val ghost = lifted?.takeIf { target != null && it.over == target }?.index
    val ghostWide = lifted?.wide == true
    Layout({ ids.forEach { id -> key(id) { Box { item(id) } } } }, modifier) { ms, c ->
        val ps = ms.map { it.measure(Constraints()) }
        val iw = itemWidth.toPx()
        // The row as it shows: indices of ids, -1 for the open place.
        val row = ids.indices.filter { it != held }.toMutableList()
        if (ghost != null) row.add(minOf(ghost, row.size), -1)
        val widths = row.map { i -> if (if (i < 0) ghostWide else wide(ids[i])) maxOf(iw, iw * PIECE_RATIO * 0.9f) else iw }
        val centers = FloatArray(row.size)
        var x = 0f
        widths.forEachIndexed { k, w -> centers[k] = x + w / 2; x += w + gap.toPx() }
        val height = if (c.hasBoundedHeight) c.maxHeight else ps.maxOfOrNull { it.height } ?: 0
        val width = if (c.hasBoundedWidth) c.maxWidth else x.roundToInt()
        if (row.isNotEmpty()) {
            val first = centers.first(); val span = centers.last() - first
            val room = (width - widths.first() / 2 - widths.last() / 2).coerceAtLeast(0f)
            if (span > room) for (k in centers.indices) centers[k] = first + (centers[k] - first) * room / span
        }
        layout(width, height) {
            ps.forEachIndexed { i, p ->
                // The lifted one waits, unseen, in its open place.
                val k = row.indexOf(if (i == held) -1 else i).takeIf { it >= 0 } ?: minOf(held, row.size - 1)
                p.place((centers.getOrElse(k) { iw / 2 } - p.width / 2f).roundToInt(), (height - p.height) / 2)
            }
        }
    }
}

/** A card on the board: exhausted ones lie sideways and darker; a buff is a green +1. */
@Composable
private fun BoardCard(g: Goldfish, c: Int, where: String, width: Dp, narrow: Boolean = false, hidden: Boolean, h: Handlers, onTap: () -> Unit, onHold: (Rect) -> Unit) {
    val card = Cards.bySlug(g.slug(c))
    val ex = c in g.exhausted
    val buffed = c in g.buffed
    val flip = LocalFlip.current
    val turn by rememberTurn(c, ex, held = hidden)
    val height = width * PIECE_RATIO
    Box(
        Modifier.size(width, height).flip(c)
            .piece(c, Piece.Card(c), h, onTap = onTap, onHold = onHold)
            .semantics { contentDescription = "$where ${card?.name ?: g.slug(c)}" + (if (ex) ", exhausted" else "") + (if (buffed) ", buffed" else "") },
    ) {
        // While dragged the piece stays (its gesture lives here) but draws nothing, shadow included.
        if (hidden) return@Box
        Box(Modifier.fillMaxSize().graphicsLayer {
            // Sideways it's wider than tall: in the legend and champion zones it shrinks to stay inside.
            val small = if (narrow) 0.24f else 0.1f
            flip.turns[c] = turn
            rotationZ = 90f * turn; scaleX = 1f - small * turn; scaleY = 1f - small * turn
        }) {
            TwoSided(c, card, up = true, 5.dp, Modifier.fillMaxSize().shadow(4.dp, RoundedCornerShape(5.dp)))
            if (turn > 0f) Box(Modifier.fillMaxSize().clip(RoundedCornerShape(5.dp)).background(Color.Black.copy(alpha = 0.28f * turn)))
        }
        // On the card's top right corner, also when it lies sideways.
        AnimatedVisibility(buffed, Modifier.align(Alignment.TopEnd).offset {
            val side = (height * 0.9f - width).toPx() / 2 * turn; val down = (height - width * 0.9f).toPx() / 2 * turn
            IntOffset((6.dp.toPx() + side).roundToInt(), (-6.dp.toPx() + down).roundToInt())
        }, enter = scaleIn(tween(110)) + fadeIn(tween(60)), exit = scaleOut(tween(90)) + fadeOut(tween(90))) {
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
    // It answers the finger at once.
    var pressed by remember { mutableStateOf(false) }
    val press by animateFloatAsState(if (pressed) 0.95f else 1f, spring(1f, Crisp.PRESS, 0.002f), label = "press")
    onGloballyPositioned { coords = it }
        .semantics {
            onTap?.let { onClick { tap?.invoke(); true } }
            onHold?.let { onLongClick { hold?.invoke(bounds()); true } }
        }
        .pointerInput(key) {
            awaitEachGesture {
                val down = awaitFirstDown()
                pressed = true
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
                pressed = false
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
                            handlers.move(root(change.position), change.uptimeMillis)
                        }
                        handlers.drop()
                    }
                }
            }
        }
        .graphicsLayer { scaleX = press; scaleY = press }
}

/** The channeled runes in one row, bigger than board cards, overlapping as the pool grows. */
@Composable
private fun RunePool(g: Goldfish, lifted: Lift?, h: Handlers, modifier: Modifier, onTap: (Int) -> Unit) {
    val flip = LocalFlip.current
    PieceRow(g.pool, RUNE_W, 5.dp, modifier, lifted, Target.RUNES, keyOf = { "r$it" }, wide = { false }) { r ->
        val card = Cards.bySlug(g.runeSlug(r))
        val ex = r in g.runesExhausted
        val hidden = lifted?.key == "r$r"
        val turn by rememberTurn("r$r", ex, held = hidden)
        Box(
            Modifier.size(RUNE_W, RUNE_H).flip("r$r", "runes")
                .piece("r$r", Piece.Rune(r), h, onTap = { onTap(r) }, onHold = null)
                .semantics { contentDescription = "Rune ${card?.name ?: g.runeSlug(r)}" + if (ex) ", exhausted" else "" }
        ) {
            if (hidden) return@Box
            Box(Modifier.fillMaxSize().graphicsLayer { flip.turns["r$r"] = turn; rotationZ = 90f * turn; scaleX = 1f - 0.1f * turn; scaleY = 1f - 0.1f * turn }) {
                TwoSided("r$r", card, up = true, 4.dp, Modifier.fillMaxSize().shadow(4.dp, RoundedCornerShape(4.dp)))
                if (turn > 0f) Box(Modifier.fillMaxSize().clip(RoundedCornerShape(4.dp)).background(Color.Black.copy(alpha = 0.4f * turn)))
            }
        }
    }
}

/**
 * The hand, fanned gently from the bottom (cards nearly straight). A tap raises a card above the fan,
 * straight and bigger, and its neighbours part (owner: with 7+ cards they were hard to read); a tap
 * on it again, or anything else done, lowers it. With the phone on its side ([wide]) the cards spread out, straighter,
 * and reach [sink] below the edge; a raised one comes all the way up.
 */
@Composable
private fun Hand(g: Goldfish, lifted: Lift?, h: Handlers, cardWidth: Dp, sink: Dp, wide: Boolean, raised: Int?, modifier: Modifier, onTap: (Int) -> Unit, onHold: (Int, Rect) -> Unit) {
    val flip = LocalFlip.current
    val ids = g.of(Zone.HAND)
    val cardHeight = cardWidth * HAND_H.value / HAND_W.value
    // The fan closes without the lifted card, and opens a place for one held over it.
    val held = ids.indexOfFirst { it == lifted?.key }
    val ghost = lifted?.takeIf { it.over == Target.HAND }?.index
    val row = ids.filter { it != lifted?.key }.toMutableList()
    if (ghost != null) row.add(minOf(ghost, row.size), -1)
    BoxWithConstraints(modifier) {
        val n = row.size
        val gap = if (n <= 1) 0.dp else min((if (wide) 0.9f else 0.554f) * cardWidth.value, (maxWidth.value - cardWidth.value - 72f) / (n - 1)).dp
        // Big hands tilt less, so the outer cards stay on screen, and curve less, so they stay above the bar.
        val step = (if (n <= 5) 3.8f else minOf(3f, 16f / (n - 1))) * (if (wide) 0.55f else 1f)
        val far = maxOf(1f, (n - 1) / 2f)
        val curve = minOf(3f, 14f / (far * far)) * (if (wide) 0.55f else 1f)
        val r = row.indexOf(raised)
        ids.forEachIndexed { at, c ->
            key(c) {
                val card = Cards.bySlug(g.slug(c))
                val i = if (at == held) ghost?.coerceAtMost(n - 1) ?: at else row.indexOf(c)
                val d = i - (n - 1) / 2f
                val up = i == r
                // Neighbours part around a raised card, more when the fan is tight.
                val part = if (r < 0 || up) 0.dp else minOf(20f, maxOf(0f, cardWidth.value * 0.5f - gap.value)).dp * (if (i < r) -1f else 1f)
                // A card coming in tilts into the fan on its way.
                var coming by remember { mutableStateOf(flip.on) }
                LaunchedEffect(Unit) { coming = false }
                val tilt by animateFloatAsState(if (up || coming || at == held) 0f else d * step, spring(1f, Crisp.MOVE, 0.1f), label = "tilt")
                val zoom by animateFloatAsState(if (up) 1.2f else 1f, spring(1f, Crisp.MOVE, 0.002f), label = "zoom")
                val turn by rememberTurn(c, false, held = at == held)
                DisposableEffect(c) { onDispose { flip.looks.remove(c) } }
                Box(
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp).zIndex(if (up) 100f else i.toFloat())
                        .offset(x = gap * d + part, y = if (!up) sink + (d * d * curve).dp else if (wide) 0.dp else -(cardHeight * 0.3f))
                        .wrapContentSize(Alignment.BottomCenter, unbounded = true)
                        .flip(c, "deck")
                        .graphicsLayer {
                            if (at != held) flip.looks[c] = Look(tilt, zoom, size.height)
                            rotationZ = tilt; scaleX = zoom; scaleY = zoom; transformOrigin = TransformOrigin(0.5f, 1f)
                        }
                        .size(cardWidth, cardHeight)
                        .piece(c, Piece.Card(c), h, onTap = { onTap(c) }, onHold = { rect -> onHold(c, rect) })
                        .semantics { contentDescription = "In hand ${card?.name ?: g.slug(c)}" + if (up) ", raised" else "" },
                ) {
                    if (at != held) TwoSided(c, card, up = true, 8.dp, Modifier.fillMaxSize().graphicsLayer { flip.turns[c] = turn; rotationZ = 90f * turn }
                        .shadow(if (up) 18.dp else 10.dp, RoundedCornerShape(8.dp)))
                }
            }
        }
    }
}

/** The deck, face down: its top card drags off it, a hold offers to predict. [open]: predicting, with cards [left] under those seen. */
@Composable
private fun DeckPile(g: Goldfish, lifted: Lift?, open: Boolean, left: Boolean, h: Handlers, modifier: Modifier, onHold: (Int, Rect) -> Unit) {
    val deck = g.of(Zone.DECK)
    Box(modifier.semantics { contentDescription = "Deck ${deck.size}" }) {
        val top = deck.firstOrNull()
        // Predicting, the cards seen are all in the view over the board.
        val shown = if (open) null else deck.firstOrNull { lifted?.key != it }
        Pile(deck.size, PILE_W, PILE_H, if (top != null) Modifier.piece("deck$top", Piece.Card(top), h, onTap = null, onHold = { r -> onHold(top, r) }) else Modifier, faceKey = shown, name = "deck") {
            if (shown != null) TwoSided(shown, Cards.bySlug(g.slug(shown)), up = false, 6.dp, Modifier.fillMaxSize())
            else if (open && left) CardBack(Modifier.fillMaxSize()) else EmptyPile()
        }
    }
}

/** The trash, or exile (once something is exiled): the last card on top; a tap opens it ([open]). */
@Composable
private fun DiscardPile(g: Goldfish, z: Zone, lifted: Lift?, open: Boolean, h: Handlers, modifier: Modifier, onOpen: () -> Unit, onHold: (Int, Rect) -> Unit) {
    val ids = g.of(z)
    if (z == Zone.EXILE && ids.isEmpty()) return
    // Open, its cards are all in the view over the board.
    val top = if (open) null else ids.lastOrNull { lifted?.key != it }
    val name = if (z == Zone.TRASH) "Trash" else "Exile"
    Box(modifier.semantics { contentDescription = "$name ${ids.size}" }) {
        val last = ids.lastOrNull()
        Pile(ids.size, PILE_W, PILE_H, if (last != null) Modifier.piece("$name$last", Piece.Card(last), h, onTap = onOpen, onHold = { r -> onHold(last, r) }) else Modifier,
            faceKey = top, name = name.lowercase()) {
            if (top != null) TwoSided(top, Cards.bySlug(g.slug(top)), up = true, 6.dp, Modifier.fillMaxSize().graphicsLayer { if (z == Zone.EXILE) alpha = 0.6f })
            else EmptyPile()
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
            val turn = rememberTurn(faceKey ?: Unit, false)
            Box(Modifier.size(w, h).then(if (faceKey != null) Modifier.flip(faceKey) else Modifier).graphicsLayer { rotationZ = 90f * (if (faceKey != null) turn.value else 0f) }.shadow(6.dp, RoundedCornerShape(6.dp))) { face() }
        }
        RollingNumber(count, Modifier.align(Alignment.BottomCenter).clip(RoundedCornerShape(9.dp)).background(Color.Black)
            .border(1.5.dp, Color(0xFF333333), RoundedCornerShape(9.dp)).padding(horizontal = 8.dp)) {
            Text("$it", color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
internal fun EmptyPile() = Box(Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)).border(1.5.dp, Color(0xFF333333), RoundedCornerShape(6.dp)))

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

/** The piece under the finger (see [Lift]), with a deep shadow. */
@Composable
private fun LiftedPiece(g: Goldfish, l: Lift, origin: Offset) {
    val slug = when (val p = l.piece) { is Piece.Card -> g.slug(p.copy); is Piece.Rune -> g.runeSlug(p.rune) }
    val card = Cards.bySlug(slug) ?: return
    val h = l.width * PIECE_RATIO
    val size = with(LocalDensity.current) { Modifier.size(l.width.toDp(), h.toDp()) }
    Box(Modifier.offset {
        val at = l.at + l.off.value - origin
        IntOffset((at.x - l.width / 2).roundToInt(), (at.y - h / 2).roundToInt())
    }.then(size).graphicsLayer { rotationZ = l.lean.value + 90f * l.turn.value; val s = l.wid.value / l.width; scaleX = s; scaleY = s }
        .shadow(18.dp, RoundedCornerShape(7.dp))) {
        TwoSides(card, l.face.asState(), 7.dp, Modifier.fillMaxSize())
    }
}

private class MenuItem(val icon: ImageVector, val label: String, val onClick: () -> Unit)

/** Hold menu over a dimmed board: the card raised where it lies, the [rows] [beside] it, or under it (over it near the bottom). [down]: the card stays face down. */
@Composable
private fun CardMenu(g: Goldfish, c: Int, at: Rect, origin: Offset, beside: Boolean, down: Boolean, onDismiss: () -> Unit, rows: List<MenuItem>) {
    val density = LocalDensity.current
    val card = Cards.bySlug(g.slug(c))
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(90)) }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f * appear.value)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)) {
        val r = at.translate(-origin)
        val menuW = 180.dp
        with(density) {
            if (card != null) Box(Modifier.offset { IntOffset(r.left.roundToInt(), r.top.roundToInt()) }.size(r.width.toDp(), r.width.toDp() * PIECE_RATIO)
                .graphicsLayer { val s = 1f + 0.08f * appear.value; scaleX = s; scaleY = s }) {
                if (down) CardBack(Modifier.fillMaxSize())
                else CardImage(card, Modifier.fillMaxSize().then(if (beside) Modifier.border(2.dp, Color.White, RoundedCornerShape(5.dp)) else Modifier), corner = 5.dp, showBanned = false)
            }
            val edge = 8.dp.toPx(); val gap = 12.dp.toPx()
            val menuH = (rows.size * 52 + 14).dp.toPx()
            val lowest = (constraints.maxHeight - menuH - edge).coerceAtLeast(edge)
            val (x, y) = if (beside) {
                val right = r.right + gap
                (if (right + menuW.toPx() < constraints.maxWidth) right else (r.left - gap - menuW.toPx()).coerceAtLeast(edge)) to r.top.coerceIn(edge, lowest)
            } else {
                val under = r.bottom + r.height * 0.04f + edge
                (r.center.x - menuW.toPx() / 2).coerceIn(edge, constraints.maxWidth - menuW.toPx() - edge) to
                    if (under <= lowest) under else (r.top - r.height * 0.04f - edge - menuH).coerceAtLeast(edge)
            }
            Column(
                Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) }.width(menuW)
                    .graphicsLayer { alpha = appear.value; val s = 0.9f + 0.1f * appear.value; scaleX = s; scaleY = s }.shadow(18.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp))
                    .background(C.Panel).border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp)).padding(vertical = 6.dp),
            ) { rows.forEach { MenuRow(it.icon, it.label, onClick = it.onClick) } }
        }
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
