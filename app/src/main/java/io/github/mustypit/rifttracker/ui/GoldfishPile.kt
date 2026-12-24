package io.github.mustypit.rifttracker.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import io.github.mustypit.rifttracker.game.Cards
import io.github.mustypit.rifttracker.game.Goldfish
import io.github.mustypit.rifttracker.game.Zone
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** The "+ 1 MORE" tile's key among the pieces. */
internal const val MORE = "more"
private val PILE_PANEL = Color(0xFF242629)

/**
 * The trash or exile, [open] to look through (owner-approved mockup): a panel over the board and the hand, everything
 * else dimmed but the pile it came from, with the pile's cards three across, the newest first. They fly out of the
 * pile and back. Tap a card to see it large, hold it for its menu; it stays open until a tap outside, or the pile is empty.
 * The deck opens the same way to predict: the [predicted] cards on top of it, in order, and "+ 1 MORE" for the next.
 */
@Composable
internal fun PileView(
    g: Goldfish, open: Zone?, predicted: List<Int>, zoomed: Int?, origin: Offset, frame: PanelFrame, pile: Rect?,
    onClose: () -> Unit, onZoom: (Int) -> Unit, onHold: (Int, Rect) -> Unit, onMore: () -> Unit,
) {
    val dim by animateFloatAsState(if (open != null) 1f else 0f, tween(100), label = "dim")
    if (open == null && dim == 0f) return
    // What it last showed, while it fades.
    var zone by remember { mutableStateOf(open ?: Zone.TRASH) }
    var count by remember { mutableIntStateOf(1) }
    val ids = when (open) { null -> emptyList(); Zone.DECK -> g.of(open).filter { it in predicted }; else -> g.of(open).reversed() }
    val more = open == Zone.DECK && g.of(open).size > ids.size
    if (open != null) { zone = open; count = ids.size + (if (more) 1 else 0) }
    val close by rememberUpdatedState(onClose)
    val name = when (zone) { Zone.TRASH -> "Trash"; Zone.EXILE -> "Exile"; else -> "Predict" }
    val density = LocalDensity.current
    val flip = LocalFlip.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = 0.72f * dim }.background(Color.Black))
        if (open != null) {
            Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { close() } }.semantics { contentDescription = "Close ${name.lowercase()}"; onClick { close(); true } })
            // The pile it came from stays lit.
            pile?.translate(-origin)?.let { r ->
                Box(with(density) { Modifier.offset { IntOffset(r.left.roundToInt(), r.top.roundToInt()) }.size(r.width.toDp(), r.height.toDp()) }) {
                    if (more) CardBack(Modifier.fillMaxSize().padding(bottom = 6.dp))
                    else Box(Modifier.fillMaxSize().padding(bottom = 6.dp).border(1.5.dp, ZoneLabel, RoundedCornerShape(6.dp)))
                    RollingNumber(g.of(open).size, Modifier.align(Alignment.BottomCenter).clip(RoundedCornerShape(9.dp)).background(Color.Black)
                        .border(1.5.dp, Color(0xFF333333), RoundedCornerShape(9.dp)).padding(horizontal = 8.dp)) {
                        Text("$it", color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp, lineHeight = 17.sp)
                    }
                }
            }
        }
        val gap = 8.dp
        val header = 18.dp
        val across = frame.across
        val width = frame.width
        val card = (width - gap * (across + 1)) / across
        val rows = (count + across - 1) / across
        val height = minOf((card * PIECE_RATIO + gap) * rows + gap + header, frame.maxHeight)
        val shape = RoundedCornerShape(16.dp)
        Box(Modifier.align(Alignment.BottomStart).padding(start = frame.left, bottom = frame.bottom).size(width, height).graphicsLayer { alpha = dim }
            .shadow(18.dp, shape).background(PILE_PANEL, shape).pointerInput(Unit) { detectTapGestures { } }) {
            Text(name.uppercase(), style = Caps.copy(fontSize = 10.sp, letterSpacing = 0.8.sp), color = Color(0xFFA9AEB3), modifier = Modifier.align(Alignment.TopCenter).padding(top = 7.dp))
        }
        if (open != null) key(open) {
            val scroll = rememberScrollState()
            // The next predicted card, and the tile after it, stay in sight.
            if (open == Zone.DECK) LaunchedEffect(scroll.maxValue) { if (scroll.maxValue in 1 until Int.MAX_VALUE) scroll.animateScrollTo(scroll.maxValue) }
            Box(Modifier.align(Alignment.BottomStart).padding(start = frame.left, bottom = frame.bottom).size(width, height).padding(top = header)
                .onPlaced { flip.window = Rect(it.positionInRoot(), it.size.toSize()) }
                .clip(RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)).verticalScroll(scroll)) {
                Layout({
                    ids.forEach { c ->
                        key(c) {
                            val face = Cards.bySlug(g.slug(c))
                            PileCard(Modifier.size(card, card * PIECE_RATIO).flip(c, scroll = scroll, clip = { flip.window }),
                                (if (open == Zone.DECK) "Predicted " else "In ${name.lowercase()} ") + (face?.name ?: g.slug(c)), onTap = { onZoom(c) }, onHold = { onHold(c, it) }) {
                                if (zoomed != c) TwoSided(c, face, up = true, 7.dp, Modifier.fillMaxSize().shadow(6.dp, RoundedCornerShape(7.dp)))
                            }
                        }
                    }
                    if (more) key(MORE) {
                        val source = remember { MutableInteractionSource() }
                        Column(Modifier.size(card, card * PIECE_RATIO).flip(MORE, scroll = scroll, clip = { flip.window }).squishWhenPressed(source, 0.95f)
                            .clip(RoundedCornerShape(7.dp)).background(Color(0xFF34373B)).clickable(interactionSource = source, indication = null, onClick = onMore)
                            .semantics { contentDescription = "1 more" }, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Add, null, tint = Color.White, modifier = Modifier.size(30.dp))
                            Text("1 MORE", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp, letterSpacing = 0.6.sp)
                        }
                    }
                }, Modifier.fillMaxWidth()) { ms, c ->
                    val ps = ms.map { it.measure(Constraints()) }
                    val g8 = gap.roundToPx()
                    val w = ps.firstOrNull()?.width ?: 0; val h = ps.firstOrNull()?.height ?: 0
                    layout(c.maxWidth, g8 + (h + g8) * ((ps.size + across - 1) / across)) {
                        ps.forEachIndexed { i, p -> p.place(g8 + (w + g8) * (i % across), g8 + (h + g8) * (i / across)) }
                    }
                }
            }
        }
    }
}

/** A card in an open pile: tap and hold, while a drag scrolls the pile. */
@Composable
private fun PileCard(modifier: Modifier, label: String, onTap: () -> Unit, onHold: (Rect) -> Unit, content: @Composable () -> Unit) {
    val tap by rememberUpdatedState(onTap)
    val hold by rememberUpdatedState(onHold)
    val haptics = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }
    val press by animateFloatAsState(if (pressed) 0.95f else 1f, spring(1f, Crisp.PRESS, 0.002f), label = "press")
    val at = remember { arrayOfNulls<() -> Rect>(1) }
    fun bounds() = at[0]?.invoke() ?: Rect.Zero
    Box(modifier.onPlaced { c -> at[0] = { Rect(c.positionInRoot(), c.size.toSize()) } }
        .semantics { contentDescription = label; onClick { tap(); true }; onLongClick { hold(bounds()); true } }
        .pointerInput(Unit) {
            detectTapGestures(
                onPress = { pressed = true; tryAwaitRelease(); pressed = false },
                onLongPress = { pressed = false; haptics.performHapticFeedback(HapticFeedbackType.LongPress); hold(bounds()) },
                onTap = { tap() },
            )
        }.graphicsLayer { scaleX = press; scaleY = press }) { content() }
}

/** A card of the open pile shown large to read it; a tap anywhere (or back) puts it back. */
@Composable
internal fun ZoomedCard(g: Goldfish, c: Int, origin: Offset, frame: PanelFrame, wide: Boolean, onDone: () -> Unit) {
    val flip = LocalFlip.current
    val card = Cards.bySlug(g.slug(c)) ?: return
    val from = remember { flip.where(c) } ?: return
    val way = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(Unit) { way.animateTo(1f, spring(1f, Crisp.MOVE, 0.001f)) }
    fun close() {
        if (closing) return
        closing = true
        scope.launch { way.animateTo(0f, spring(1f, Crisp.MOVE, 0.002f)); done() }
    }
    BoxWithConstraints(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { close() } }
        .semantics { contentDescription = "Put ${card.name} back"; onClick { close(); true } }) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = 0.5f * way.value.coerceIn(0f, 1f) }.background(Color.Black))
        val w = minOf(250.dp, (maxHeight - 16.dp) / PIECE_RATIO)
        val middle = with(LocalDensity.current) { Offset((frame.left + frame.width / 2).toPx(), if (wide) maxHeight.toPx() / 2 else (maxHeight - BAR).toPx() * 0.47f) }
        Box(Modifier.offset { IntOffset((middle.x - w.toPx() / 2).roundToInt(), (middle.y - w.toPx() * PIECE_RATIO / 2).roundToInt()) }.size(w, w * PIECE_RATIO).graphicsLayer {
            val d = (from.center - origin - middle) * (1f - way.value)
            translationX = d.x; translationY = d.y
            val k = 1f + (from.width / w.toPx() - 1f) * (1f - way.value)
            scaleX = k; scaleY = k
        }.shadow(18.dp, RoundedCornerShape(12.dp))) { CardImage(card, Modifier.fillMaxSize(), corner = 12.dp, showBanned = false) }
    }
}
