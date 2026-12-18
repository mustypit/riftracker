package io.github.mustypit.rifttracker.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import io.github.mustypit.rifttracker.game.Board
import io.github.mustypit.rifttracker.game.Card
import io.github.mustypit.rifttracker.game.Cards
import io.github.mustypit.rifttracker.game.Deck
import io.github.mustypit.rifttracker.game.DeckRules
import kotlinx.coroutines.withTimeoutOrNull

/** The tray's own dark surface (the same in light and dark mode, like the counter's capsule). */
private val TrayColor = Color(0xFF151618)
private val TRAY_CARD = 70.dp
private val PEEK = 22.dp
/** Height of a whole card at [TRAY_CARD] wide. */
private val TRAY_CARD_HEIGHT = TRAY_CARD * (1039f / 744f)
/** Room above the piles for a tapped card's stepper, which sits on the card's top edge. */
private val STEPPER_ROOM = 20.dp
/** The piles' area: up to this tall, so the tray keeps one height whatever the deck holds. */
private val PILES_HEIGHT = 222.dp
val DECK_TRAY_HEIGHT = 22.dp + 44.dp + 6.dp + PILES_HEIGHT + 8.dp

/**
 * The cards of a board in tray order: one pile per energy cost, cheapest first, names A–Z in a pile
 * (no cost markers: the order is the cue). The chosen champion's own copy is shown in the header.
 */
fun trayPiles(deck: Deck, board: Board, extra: Card? = null): List<List<Pair<Card, Int>>> {
    val entries = DeckRules.entries(deck, board).mapNotNull { (c, n) ->
        val shown = if (board == Board.MAIN && c.slug == deck.champion) n - 1 else n
        if (shown > 0) c to shown else null
    } + listOfNotNull(extra?.takeIf { e -> deck.count(board, e.slug) == 0 }?.let { it to 0 })
    return entries.groupBy { it.first.energy ?: 0 }.toSortedMap().values.map { pile -> pile.sortedBy { it.first.name } }
}

/**
 * The deck tray (owner's pick "A3"): the board being added to, always in view while adding cards.
 * Tap a card to turn its count into a − / + stepper; [ghost] is a card being dragged over the tray
 * (shown as a "+1" slot where it will sort in).
 */
@Composable
fun DeckTray(
    deck: Deck, board: Board, onBoard: (Board) -> Unit,
    onAdd: (Card) -> Unit, onRemove: (Card) -> Unit,
    dropping: Boolean, ghost: Card?, scrollTo: Card?,
    onBounds: (Rect) -> Unit, modifier: Modifier = Modifier,
) {
    var selected by remember(board) { mutableStateOf<String?>(null) }
    val piles = trayPiles(deck, board, ghost.takeIf { dropping })
    val list = remember(board) { LazyListState() }
    // A card just added (tap or drop): bring its pile into view.
    LaunchedEffect(scrollTo, board) {
        val i = scrollTo?.let { c -> piles.indexOfFirst { p -> p.any { it.first.slug == c.slug } } } ?: -1
        if (i >= 0) list.animateScrollToItem(i)
    }
    val shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    Column(
        modifier.fillMaxWidth().shadow(18.dp, shape).clip(shape).background(TrayColor)
            // Lit while a card is dragged over it; otherwise a faint edge so it reads in dark mode too.
            .border(if (dropping) 2.dp else 1.dp, if (dropping) C.Accent else Color.White.copy(alpha = 0.08f), shape)
            .onGloballyPositioned { onBounds(it.boundsInRoot()) }
            // A tap on the tray's background puts a stepper away.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { selected = null }
            .semantics { contentDescription = "Deck tray" }
            .navigationBarsPadding(),
    ) {
        Box(Modifier.padding(top = 8.dp, bottom = 10.dp).align(Alignment.CenterHorizontally).size(40.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.3f)))
        TrayHeader(deck, board, onBoard)
        LazyRow(
            state = list, modifier = Modifier.padding(top = 6.dp, bottom = 8.dp).fillMaxWidth().height(PILES_HEIGHT),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = STEPPER_ROOM),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top,
        ) {
            items(piles, key = { p -> p.first().first.energy ?: 0 }) { pile ->
                // Many different cards at one cost: the strips get thinner so the pile still fits.
                val room = PILES_HEIGHT - STEPPER_ROOM - TRAY_CARD_HEIGHT - 8.dp
                val peek = if (pile.size <= 1) PEEK else minOf(PEEK, room / (pile.size - 1))
                Column(Modifier.width(TRAY_CARD)) {
                    pile.forEachIndexed { i, (card, n) ->
                        val last = i == pile.lastIndex
                        val isGhost = dropping && ghost?.slug == card.slug && n == 0
                        Box(Modifier.height(if (last) TRAY_CARD_HEIGHT else peek).zIndex(if (selected == card.slug) 2f else 0f)) {
                            if (isGhost) GhostSlot(if (last) TRAY_CARD_HEIGHT else peek)
                            else TrayCard(
                                card, n, deck, board, selected == card.slug,
                                onTap = { selected = if (selected == card.slug) null else card.slug },
                                onAdd = { onAdd(card) }, onRemove = { onRemove(card); if (n <= 1) selected = null },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrayHeader(deck: Deck, board: Board, onBoard: (Board) -> Unit) {
    Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val face = (deck.champion ?: deck.legend).let(Cards::bySlug)
        if (face != null) CardImage(face, Modifier.width(30.dp), corner = 5.dp, showBanned = false, printing = deck.printingOf(face))
        val n = deck.board(board).values.sum()
        val of = when (board) { Board.MAIN -> DeckRules.MAIN_SIZE; Board.SIDE -> DeckRules.SIDEBOARD; Board.MAYBE -> null }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "${board.label} $n" + (of?.let { " of $it" } ?: "") }) {
                RollingNumber(n) { Text("$it", color = Color.White, fontWeight = FontWeight.Black, fontSize = 22.sp, lineHeight = 22.sp) }
                if (of != null) Text(" / $of", color = Color.White.copy(alpha = 0.55f), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, modifier = Modifier.padding(bottom = 2.dp))
            }
            if (of != null) {
                val fill by animateFloatAsState((n.toFloat() / of).coerceIn(0f, 1f), tween(250), label = "tray fill")
                Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.12f))) {
                    Box(Modifier.fillMaxWidth(fill).height(5.dp).clip(RoundedCornerShape(3.dp)).background(if (n == of) C.Green else C.Red))
                }
            }
        }
        // Where taps and drops go.
        Row(Modifier.clip(RoundedCornerShape(11.dp)).background(Color.White.copy(alpha = 0.1f)).padding(3.dp)) {
            Board.entries.forEach { b ->
                val count = deck.board(b).values.sum()
                val on = b == board
                Text(
                    if (b == Board.MAIN) b.label else "${b.label} $count",
                    color = if (on) C.OnAccent else Color.White.copy(alpha = 0.7f), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (on) C.Accent else Color.Transparent)
                        .clickable { onBoard(b) }.semantics { contentDescription = "Add to ${b.label.lowercase()}, $count" + if (on) ", on" else "" }
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                )
            }
        }
    }
}

/**
 * One card in a pile. Its ×n count sits in the top-right corner; tapped, the card rises a little and
 * the count slides to the middle of the top edge, growing into the − ×n + stepper.
 */
@Composable
private fun TrayCard(card: Card, n: Int, deck: Deck, board: Board, open: Boolean, onTap: () -> Unit, onAdd: () -> Unit, onRemove: () -> Unit) {
    val p by animateFloatAsState(if (open) 1f else 0f, tween(240), label = "tray card")
    val canAdd = DeckRules.add(deck, board, card) != deck
    // Taller than its strip in a pile: pinned to the strip's top, so the strip shows the card's top.
    Box(Modifier.width(TRAY_CARD).wrapContentHeight(Alignment.Top, unbounded = true)) {
        CardImage(
            card,
            Modifier.width(TRAY_CARD)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    translationY = -6.dp.toPx() * p
                    scaleX = 1f + 0.14f * p; scaleY = 1f + 0.14f * p
                    shadowElevation = 14.dp.toPx() * p
                    shape = RoundedCornerShape(6.dp); clip = true
                }
                .clickable(onClick = onTap)
                .semantics { contentDescription = "Tray card ${card.name}, $n" },
            corner = 6.dp, printing = deck.printingOf(card),
        )
        // The count, morphing into the stepper: from a small pill in the top-right corner to a wider one
        // centred on the (raised) top edge. − and + have identical slots, so the count stays centred.
        val w = lerp(26.dp, 92.dp, p)
        val h = lerp(17.dp, 28.dp, p)
        val x = lerp(TRAY_CARD - 3.dp - 26.dp, (TRAY_CARD - 92.dp) / 2, p)
        val y = lerp(3.dp, -6.dp - 14.dp, p)
        val side = ((p - 0.45f) / 0.55f).coerceIn(0f, 1f)
        Row(
            Modifier.zIndex(3f)
                // Placed exactly (x, y from the card's top-left), whatever its width: no automatic centring.
                .layout { m, _ ->
                    val placeable = m.measure(Constraints.fixed(w.roundToPx(), h.roundToPx()))
                    layout(0, 0) { placeable.place(x.roundToPx(), y.roundToPx()) }
                }
                .shadow(6.dp * p, RoundedCornerShape(h / 2)).clip(RoundedCornerShape(h / 2))
                .background(Color(0xFF111111).copy(alpha = 0.78f + 0.22f * p))
                .border(1.dp, Color.White.copy(alpha = 0.18f * p), RoundedCornerShape(h / 2))
                .padding(horizontal = 3.dp * p),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepperButton("−", 24.dp * side, side, enabled = open, "Remove one ${card.name}", onRemove)
            Text(
                "×$n", color = Color.White, fontWeight = FontWeight.Black, fontSize = (10 + 3 * p).sp, lineHeight = 14.sp,
                textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.weight(1f),
            )
            StepperButton("+", 24.dp * side, side * if (canAdd) 1f else 0.35f, enabled = open && canAdd, "Add one ${card.name}", onAdd)
        }
    }
}

@Composable
private fun StepperButton(label: String, size: Dp, alpha: Float, enabled: Boolean, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(size).graphicsLayer { this.alpha = alpha }.clip(CircleShape).background(Color.White.copy(alpha = 0.14f))
            .clickable(enabled = enabled, onClick = onClick)
            .let { if (enabled) it.semantics { contentDescription = description } else it },
        contentAlignment = Alignment.Center,
    ) { Text(label, color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp, lineHeight = 16.sp) }
}

/** Where a dragged card will land: a dashed slot with "+1". */
@Composable
private fun GhostSlot(height: Dp) {
    val accent = C.Accent
    Box(
        Modifier.width(TRAY_CARD).height(height).clip(RoundedCornerShape(6.dp)).background(accent.copy(alpha = 0.12f))
            .drawBehind {
                drawRoundRect(accent, cornerRadius = CornerRadius(6.dp.toPx()), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))))
            }
            .semantics { contentDescription = "Drop here" },
        contentAlignment = Alignment.Center,
    ) { Text("+1", color = accent, fontWeight = FontWeight.Black, fontSize = if (height < 40.dp) 11.sp else 18.sp, lineHeight = 12.sp) }
}

/**
 * Library card gestures while adding to a deck: a tap adds a copy; a long press lifts the card so it
 * can be dragged onto the tray (dropping there adds it); a long press released without moving opens
 * the card page. Moving before the long press is a scroll, left to the grid. Positions are in root
 * coordinates ([toRoot] maps from the card's own).
 */
fun Modifier.dragToTray(
    key: Any, toRoot: (Offset) -> Offset,
    onTap: () -> Unit, onOpen: () -> Unit,
    onLift: (Offset) -> Unit, onMove: (Offset) -> Unit, onDrop: () -> Unit,
): Modifier = composed {
    val tap by rememberUpdatedState(onTap); val open by rememberUpdatedState(onOpen)
    val lift by rememberUpdatedState(onLift); val move by rememberUpdatedState(onMove); val drop by rememberUpdatedState(onDrop)
    val root by rememberUpdatedState(toRoot)
    semantics { onClick { tap(); true }; onLongClick { open(); true } }.pointerInput(key) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            // "tap", "scroll", or null when the long press came first.
            val first = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                var result: String? = null
                while (result == null) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                    result = when {
                        change == null || change.isConsumed -> "scroll"
                        !change.pressed -> "tap"
                        (change.position - down.position).getDistance() > viewConfiguration.touchSlop -> "scroll"
                        else -> null
                    }
                }
                result
            }
            when (first) {
                "tap" -> tap()
                "scroll" -> Unit
                else -> {
                    lift(root(down.position))
                    var travelled = 0f
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) { change.consume(); if (travelled < viewConfiguration.touchSlop) open() else drop(); break }
                        travelled += change.positionChange().getDistance()
                        change.consume()
                        move(root(change.position))
                    }
                }
            }
        }
    }
}
