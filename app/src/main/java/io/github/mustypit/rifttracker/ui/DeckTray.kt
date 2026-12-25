package io.github.mustypit.rifttracker.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.layout.LayoutCoordinates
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Card width in the tray at its normal height, and when pulled all the way up. */
private val CARD_NORMAL = 84.dp
private val CARD_BIG = 104.dp
private const val CARD_RATIO = 1039f / 744f
/** Room above the piles for a tapped card's stepper, which sits on the card's top edge. */
private val STEPPER_ROOM = 20.dp
/** Handle + header, above the piles. */
private val TRAY_TOP = 22.dp + 44.dp + 6.dp
/** On its side: the header's two rows, above the piles. */
private val SIDE_TOP = 10.dp + 42.dp + 6.dp + 34.dp + 6.dp
private val TRAY_COLLAPSED = TRAY_TOP + 10.dp
/** Normal height: a whole card plus three strips above it. */
private val TRAY_NORMAL = TRAY_TOP + STEPPER_ROOM + CARD_NORMAL * CARD_RATIO + CARD_NORMAL * 0.31f * 3 + 16.dp

/** The tray's height and scroll positions, kept by the screen's owner so a trip to a card page doesn't reset them. */
class TrayState {
    val height = Animatable(TRAY_NORMAL, Dp.VectorConverter)
    private val lists = mutableMapOf<Pair<Board, Boolean>, LazyListState>()
    fun list(board: Board, grid: Boolean) = lists.getOrPut(board to grid) { LazyListState() }
}

/** Where a card being dragged would go if let go now (drawn by the screen, resolved by [CardsScreen]). */
data class TrayDrag(val card: Card, val fromTray: Boolean)

/** One group of the tray (Units, Spells, Gear; or, by cost, a single group without a label) and its piles. */
data class TrayGroup(val label: String?, val count: Int, val piles: List<List<Pair<Card, Int>>>)

private val TYPE_GROUPS = listOf("unit" to "Units", "spell" to "Spells", "gear" to "Gear")

/**
 * The cards of a board in tray order: grouped by type (Units · Spells · Gear) unless [byType] is off, then one
 * pile per energy cost, cheapest first, names A–Z in a pile (no cost markers: the order is the cue). The chosen
 * champion's own copy is shown in the header. [extra] is a card being dragged in (count 0, drawn as a "+1" slot).
 */
fun trayGroups(deck: Deck, board: Board, extra: Card? = null, byType: Boolean = true): List<TrayGroup> {
    val entries = DeckRules.entries(deck, board).mapNotNull { (c, n) ->
        val shown = if (board == Board.MAIN && c.slug == deck.champion) n - 1 else n
        if (shown > 0) c to shown else null
    } + listOfNotNull(extra?.takeIf { e -> deck.count(board, e.slug) == 0 }?.let { it to 0 })
    fun piles(list: List<Pair<Card, Int>>) =
        list.groupBy { it.first.energy ?: 0 }.toSortedMap().values.map { pile -> pile.sortedBy { it.first.name } }
    if (!byType) return listOf(TrayGroup(null, entries.sumOf { it.second }, piles(entries))).filter { it.piles.isNotEmpty() }
    val label = { c: Card -> TYPE_GROUPS.firstOrNull { it.first == c.type }?.second ?: "Other" }
    val order = TYPE_GROUPS.map { it.second } + "Other"
    return entries.groupBy { label(it.first) }.toList().sortedBy { order.indexOf(it.first) }
        .map { (l, list) -> TrayGroup(l, list.sumOf { it.second }, piles(list)) }
}

/**
 * The deck tray (owner's pick "A3"): the board being added to, always in view while adding cards.
 * Two views (Grid, the default, and Stacks: piles by cost) and two groupings (by type, the default, or
 * cost only); switching flies each card to its new place. The handle drags it between collapsed,
 * normal and pulled up; a tap on the handle toggles normal / pulled up. Pulled up, piles fan out to
 * fill the height. Tap a card for a − / + stepper; long-press to drag it out (a copy comes out) or onto
 * another board's tab (it moves). Tap the champion to change it. With the phone on its [side] it's a panel down the
 * right, always at full height, so there's no handle.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun DeckTray(
    deck: Deck, board: Board, onBoard: (Board) -> Unit,
    onAdd: (Card) -> Unit, onRemove: (Card) -> Unit, onChampion: (Card) -> Unit, onOpen: (Card) -> Unit,
    drag: TrayDrag?, dropping: Boolean, hoverBoard: Board?, scrollTo: Card?,
    onDragStart: (TrayDrag, Offset) -> Unit, onDragMove: (Offset) -> Unit, onDrop: () -> Unit,
    onBounds: (Rect) -> Unit, onTabBounds: (Board, Rect) -> Unit,
    maxHeight: Dp, modifier: Modifier = Modifier, side: Boolean = false,
    grid: Boolean = true, onGrid: (Boolean) -> Unit = {}, byType: Boolean = true, onByType: (Boolean) -> Unit = {},
    state: TrayState = remember { TrayState() },
) {
    var selected by remember(board) { mutableStateOf<String?>(null) }
    var picking by remember { mutableStateOf(false) }
    val big = (maxHeight * 0.86f).coerceAtLeast(TRAY_NORMAL)
    val height = state.height
    val scope = rememberCoroutineScope()
    fun settle(to: Dp) { selected = null; scope.launch { height.animateTo(to, spring(dampingRatio = 0.85f, stiffness = 500f)) } }
    // Back first puts away what covers the page: the champions, then the pulled-up tray.
    OnBack(enabled = picking || !side && height.targetValue > TRAY_NORMAL) { if (picking) picking = false else settle(TRAY_NORMAL) }
    // Pulled up past the normal height: stack cards grow a little and the piles fan out (owner's pick "A").
    val grow = if (side) 1f else ((height.value - TRAY_NORMAL) / (big - TRAY_NORMAL)).coerceIn(0f, 1f)
    val pilesHeight = ((if (side) maxHeight - SIDE_TOP else height.value - TRAY_TOP) - 8.dp).coerceAtLeast(0.dp)

    val groups = trayGroups(deck, board, drag?.card.takeIf { dropping && drag?.fromTray == false }, byType)
    val rowState = state.list(board, grid = false)
    val gridState = state.list(board, grid = true)
    // A card just added (tap or drop): bring it into view.
    LaunchedEffect(scrollTo, board) {
        selected = null
        val c = scrollTo ?: return@LaunchedEffect
        if (grid) gridItems(groups).indexOfFirst { it.cards.any { (k, _) -> k.slug == c.slug } }.takeIf { it >= 0 }?.let { gridState.animateScrollToItem(it) }
        else stackItems(groups).indexOfFirst { it.pile.any { (k, _) -> k.slug == c.slug } }.takeIf { it >= 0 }?.let { rowState.animateScrollToItem(it) }
    }
    val shape = if (side) RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp) else RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    Column(
        modifier.then(if (side) Modifier.width(SIDE_PANE).height(maxHeight) else Modifier.fillMaxWidth().height(height.value)).shadow(18.dp, shape).clip(shape).background(C.Panel)
            // Lit while a card is dragged over it; otherwise a faint edge so it reads in dark mode too.
            .border(if (dropping) 2.dp else 1.dp, if (dropping) C.Accent else Color.White.copy(alpha = 0.08f), shape)
            .onGloballyPositioned { onBounds(it.boundsInRoot()) }
            .semantics { contentDescription = "Deck tray" }
            .navigationBarsPadding(),
    ) {
        // The handle and header drag the tray up and down; it settles at the nearest height.
        Column(
            if (side) Modifier.padding(top = 10.dp) else Modifier.pointerInput(big) {
                detectVerticalDragGestures(
                    onDragEnd = { settle(listOf(TRAY_COLLAPSED, TRAY_NORMAL, big).minBy { (it - height.value).value.let(Math::abs) }) },
                ) { change, dy -> change.consume(); scope.launch { height.snapTo((height.value - dy.toDp()).coerceIn(TRAY_COLLAPSED, big)) } }
            },
        ) {
            val up = height.value > TRAY_NORMAL + 4.dp
            if (!side) Box(
                Modifier.fillMaxWidth().height(22.dp).clickable { settle(if (up) TRAY_NORMAL else big) }
                    .semantics { contentDescription = if (up) "Shrink tray" else "Expand tray" },
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(40.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.3f))) }
            TrayHeader(
                deck, board, onBoard, hoverBoard, onTabBounds,
                onFace = { picking = !picking; if (!side && height.value < TRAY_NORMAL) settle(TRAY_NORMAL) }, picking = picking, side = side,
                grid = grid, onGrid = { selected = null; onGrid(it) }, byType = byType, onByType = { selected = null; onByType(it) },
            )
        }
        if (picking) ChampionRow(deck, lerp(CARD_NORMAL, CARD_BIG, grow), pilesHeight) { c -> onChampion(c); picking = false }
        else SharedTransitionLayout(Modifier.padding(top = 6.dp).fillMaxWidth().height(pilesHeight)) {
            // Switching view or grouping: each card flies from its old place to its new one.
            AnimatedContent(
                targetState = grid to byType, label = "tray view",
                transitionSpec = { fadeIn(tween(220, delayMillis = 80)) togetherWith fadeOut(tween(160)) },
            ) { (asGrid, _) ->
                val cell: @Composable (Card, Int, Dp, Dp) -> Unit = { card, n, w, h ->
                    val isGhost = dropping && drag?.card?.slug == card.slug && n == 0
                    Box(
                        Modifier.sharedElement(
                            rememberSharedContentState("tray-${card.slug}"), this@AnimatedContent,
                            boundsTransform = { _, _ -> tween(420, easing = FastOutSlowInEasing) },
                        ),
                    ) {
                        if (isGhost) GhostSlot(w, h)
                        else TrayCard(
                            card, n, deck, board, w, selected == card.slug, lifted = drag?.fromTray == true && drag.card.slug == card.slug,
                            onTap = { selected = if (selected == card.slug) null else card.slug },
                            onOpen = { onOpen(card) },
                            onAdd = { onAdd(card) }, onRemove = { onRemove(card); if (n <= 1) selected = null },
                            onLift = { p -> selected = null; onDragStart(TrayDrag(card, fromTray = true), p) }, onMove = onDragMove, onDrop = onDrop,
                        )
                    }
                }
                if (asGrid) TrayGrid(groups, gridState, selected, cell)
                else TrayStacks(groups, rowState, selected, grow, pilesHeight, cell)
            }
        }
    }
}

private class StackItem(val key: String, val label: String?, val count: Int, val gap: Boolean, val pile: List<Pair<Card, Int>>)
private fun stackItems(groups: List<TrayGroup>) = groups.flatMapIndexed { gi, g ->
    g.piles.mapIndexed { pi, pile ->
        StackItem("${g.label}-${pile.first().first.energy ?: 0}", g.label.takeIf { pi == 0 }, g.count, gi > 0 && pi == 0, pile)
    }
}

/** Piles side by side, scrolling sideways; a group's label sits above its first pile. */
@Composable
private fun TrayStacks(
    groups: List<TrayGroup>, state: LazyListState, selected: String?, grow: Float, height: Dp,
    cell: @Composable (Card, Int, Dp, Dp) -> Unit,
) {
    val items = stackItems(groups)
    val cardW = lerp(CARD_NORMAL, CARD_BIG, grow)
    val cardH = cardW * CARD_RATIO
    val peek = cardW * 0.31f
    val room = height - STEPPER_ROOM - cardH - 8.dp
    // Pulled up, the strips widen until the longest pile fills the height (at most whole cards, no overlap).
    val most = items.maxOfOrNull { it.pile.size } ?: 1
    val fan = if (most > 1) minOf(cardH + 8.dp, room / (most - 1)).coerceAtLeast(peek) else peek
    val strip = lerp(peek, fan, grow)
    LazyRow(
        state = state, modifier = Modifier.fillMaxWidth().height(height),
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top,
    ) {
        items(items, key = { it.key }) { item ->
            // Many different cards at one cost: the strips get thinner so the pile still fits.
            val s = if (item.pile.size <= 1) strip else minOf(strip, (room / (item.pile.size - 1)).coerceAtLeast(10.dp))
            Column(Modifier.padding(start = if (item.gap) 14.dp else 0.dp).width(cardW)) {
                Box(Modifier.height(STEPPER_ROOM)) { item.label?.let { GroupLabel(it, item.count) } }
                item.pile.forEachIndexed { i, (card, n) ->
                    val last = i == item.pile.lastIndex
                    Box(Modifier.height(if (last) cardH else s).zIndex(if (selected == card.slug) 2f else 0f)) {
                        cell(card, n, cardW, if (last) cardH else s)
                    }
                }
            }
        }
    }
}

private class GridItem(val key: String, val label: String?, val count: Int, val cards: List<Pair<Card, Int>>)
private fun gridItems(groups: List<TrayGroup>) = groups.flatMap { g ->
    val cards = g.piles.flatten()
    listOfNotNull(g.label?.let { GridItem("label-$it", it, g.count, emptyList()) }) +
        cards.chunked(GRID_COLUMNS).mapIndexed { i, row -> GridItem("${g.label}-row-$i", null, 0, row) }
}
private const val GRID_COLUMNS = 4

/** Every card side by side, four across, scrolling down; a label row per group. */
@Composable
private fun TrayGrid(groups: List<TrayGroup>, state: LazyListState, selected: String?, cell: @Composable (Card, Int, Dp, Dp) -> Unit) {
    val items = gridItems(groups)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val gap = 10.dp
        val w = (maxWidth - 28.dp - gap * (GRID_COLUMNS - 1)) / GRID_COLUMNS
        LazyColumn(state = state, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = STEPPER_ROOM, bottom = 16.dp)) {
            items(items, key = { it.key }) { item ->
                if (item.label != null) Box(Modifier.padding(top = if (item.key == items.first().key) 0.dp else 4.dp).height(STEPPER_ROOM)) { GroupLabel(item.label, item.count) }
                else Row(Modifier.padding(bottom = gap), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    item.cards.forEach { (card, n) -> Box(Modifier.width(w).zIndex(if (selected == card.slug) 2f else 0f)) { cell(card, n, w, w * CARD_RATIO) } }
                }
            }
        }
    }
}

@Composable
private fun GroupLabel(label: String, count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.wrapContentWidth(Alignment.Start, unbounded = true)) {
        Text(label.uppercase(), color = Color.White.copy(alpha = 0.5f), fontWeight = FontWeight.Black, fontSize = 10.sp, letterSpacing = 0.9.sp, maxLines = 1, softWrap = false)
        Text(" $count", color = Color.White.copy(alpha = 0.3f), fontWeight = FontWeight.Black, fontSize = 10.sp, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun TrayHeader(
    deck: Deck, board: Board, onBoard: (Board) -> Unit, hoverBoard: Board?, onTabBounds: (Board, Rect) -> Unit,
    onFace: () -> Unit, picking: Boolean, side: Boolean,
    grid: Boolean, onGrid: (Boolean) -> Unit, byType: Boolean, onByType: (Boolean) -> Unit,
) {
    Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        // The chosen champion (or the legend): tap to pick another champion.
        val face = (deck.champion ?: deck.legend).let(Cards::bySlug)
        if (face != null) CardImage(
            face,
            Modifier.width(30.dp).clip(RoundedCornerShape(5.dp)).border(if (picking) 2.dp else 0.dp, if (picking) C.Accent else Color.Transparent, RoundedCornerShape(5.dp))
                .clickable(onClick = onFace).semantics { contentDescription = "Change champion" },
            corner = 5.dp, showBanned = false, printing = deck.printingOf(face),
        )
        val n = deck.board(board).values.sum()
        val of = when (board) { Board.MAIN -> DeckRules.MAIN_SIZE; Board.SIDE -> DeckRules.SIDEBOARD; Board.MAYBE -> null }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "${board.label} $n" + (of?.let { " of $it" } ?: "") }) {
                RollingNumber(n) { Text("$it", color = Color.White, fontWeight = FontWeight.Black, fontSize = 22.sp, lineHeight = 22.sp) }
                if (of != null) Text(" / $of", color = Color.White.copy(alpha = 0.55f), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, modifier = Modifier.padding(bottom = 2.dp))
            }
        }
        // Stacks or grid, and grouping by type or cost (one tap flips it; the word rolls).
        Row(Modifier.clip(RoundedCornerShape(11.dp)).background(Color.White.copy(alpha = 0.1f)).padding(3.dp)) {
            TrayViewButton(RiftIcons.TrayStacks, "Stacks", !grid) { onGrid(false) }
            TrayViewButton(RiftIcons.TrayGrid, "Grid", grid) { onGrid(true) }
        }
        Box(
            Modifier.size(46.dp, 30.dp).clip(RoundedCornerShape(11.dp)).background(Color.White.copy(alpha = 0.1f)).clickable { onByType(!byType) }
                .semantics { contentDescription = "Group by " + if (byType) "type" else "cost" },
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                byType, label = "grouping",
                transitionSpec = { (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut()) },
            ) { t -> Text(if (t) "Type" else "Cost", color = Color.White.copy(alpha = 0.85f), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, maxLines = 1) }
        }
        if (!side) TrayTabs(board, onBoard, hoverBoard, onTabBounds)
    }
    // A panel is too narrow for one row.
    if (side) TrayTabs(board, onBoard, hoverBoard, onTabBounds, Modifier.padding(start = 14.dp, end = 14.dp, top = 6.dp).fillMaxWidth(), wide = true)
}

/** Main · Side · Maybe: where taps and drops go; a tray card dropped on another board's tab moves there. */
@Composable
private fun TrayTabs(
    board: Board, onBoard: (Board) -> Unit, hoverBoard: Board?, onTabBounds: (Board, Rect) -> Unit, modifier: Modifier = Modifier, wide: Boolean = false,
) {
    Row(modifier.clip(RoundedCornerShape(11.dp)).background(Color.White.copy(alpha = 0.1f)).padding(3.dp)) {
        Board.entries.forEach { b ->
            val on = b == board
            val hover = b == hoverBoard
            Text(
                b.label, textAlign = TextAlign.Center,
                color = if (on) C.OnAccent else Color.White.copy(alpha = 0.7f), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp,
                modifier = (if (wide) Modifier.weight(1f) else Modifier).onGloballyPositioned { onTabBounds(b, it.boundsInRoot()) }
                    .clip(RoundedCornerShape(8.dp)).background(if (on) C.Accent else if (hover) C.Accent.copy(alpha = 0.3f) else Color.Transparent)
                    .border(if (hover) 2.dp else 0.dp, if (hover) C.Accent else Color.Transparent, RoundedCornerShape(8.dp))
                    .clickable { onBoard(b) }.semantics { contentDescription = "Add to ${b.label.lowercase()}" + if (on) ", on" else "" }
                    .padding(horizontal = 7.dp, vertical = 5.dp),
            )
        }
    }
}

@Composable
private fun TrayViewButton(icon: ImageVector, label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(26.dp, 24.dp).clip(RoundedCornerShape(8.dp)).background(if (on) C.Accent else Color.Transparent).clickable(onClick = onClick)
            .semantics { contentDescription = label + if (on) ", on" else "" },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = if (on) C.OnAccent else Color.White.copy(alpha = 0.7f), modifier = Modifier.size(16.dp)) }
}

/** The legend's champions, the chosen one outlined: tap one to make it the deck's champion. */
@Composable
private fun ChampionRow(deck: Deck, cardW: Dp, height: Dp, onPick: (Card) -> Unit) {
    val options = DeckRules.legendOf(deck)?.let(DeckRules::champions).orEmpty()
    LazyRow(
        Modifier.padding(top = 10.dp).fillMaxWidth().height(height),
        contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top,
    ) {
        items(options, key = { it.slug }) { c ->
            val chosen = c.slug == deck.champion
            CardImage(
                c,
                Modifier.width(cardW).clip(RoundedCornerShape(7.dp)).border(if (chosen) 3.dp else 0.dp, if (chosen) C.Accent else Color.Transparent, RoundedCornerShape(7.dp))
                    .clickable { onPick(c) }.semantics { contentDescription = "Champion ${c.name}" + if (chosen) ", chosen" else "" },
                corner = 7.dp,
            )
        }
    }
}

/**
 * One card in a pile. Its ×n count sits in the top-right corner; tapped, the card rises a little and
 * the count slides to the middle of the top edge, growing into the − ×n + stepper. A long press lifts
 * it to drag (see [dragToTray]).
 */
@Composable
private fun TrayCard(
    card: Card, n: Int, deck: Deck, board: Board, width: Dp, open: Boolean, lifted: Boolean,
    onTap: () -> Unit, onOpen: () -> Unit, onAdd: () -> Unit, onRemove: () -> Unit,
    onLift: (Offset) -> Unit, onMove: (Offset) -> Unit, onDrop: () -> Unit,
) {
    val p by animateFloatAsState(if (open) 1f else 0f, tween(240), label = "tray card")
    val canAdd = DeckRules.add(deck, board, card) != deck
    var at by remember { mutableStateOf<LayoutCoordinates?>(null) }
    // Taller than its strip in a pile: pinned to the strip's top, so the strip shows the card's top.
    Box(Modifier.width(width).wrapContentHeight(Alignment.Top, unbounded = true).onGloballyPositioned { at = it }.graphicsLayer { alpha = if (lifted) 0.35f else 1f }) {
        CardImage(
            card,
            Modifier.width(width)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    translationY = -6.dp.toPx() * p
                    scaleX = 1f + 0.14f * p; scaleY = 1f + 0.14f * p
                    shadowElevation = 14.dp.toPx() * p
                    shape = RoundedCornerShape(6.dp); clip = true
                }
                .dragToTray(card.slug, toRoot = { q -> at?.localToRoot(q) ?: q }, onTap = onTap, onOpen = onOpen, onLift = onLift, onMove = onMove, onDrop = onDrop)
                .semantics { contentDescription = "Tray card ${card.name}, $n" },
            corner = 6.dp, printing = deck.printingOf(card),
        )
        // The count, morphing into the stepper: from a small pill in the top-right corner to a wider one
        // centred on the (raised) top edge. − and + have identical slots, so the count stays centred.
        val w = lerp(26.dp, 92.dp, p)
        val h = lerp(17.dp, 28.dp, p)
        val x = lerp(width - 3.dp - 26.dp, (width - 92.dp) / 2, p)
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
                .background(C.Black.copy(alpha = 0.78f + 0.22f * p))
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
private fun GhostSlot(width: Dp, height: Dp) {
    val accent = C.Accent
    Box(
        Modifier.width(width).height(height).clip(RoundedCornerShape(6.dp)).background(accent.copy(alpha = 0.12f))
            .drawBehind {
                drawRoundRect(accent, cornerRadius = CornerRadius(6.dp.toPx()), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))))
            }
            .semantics { contentDescription = "Drop here" },
        contentAlignment = Alignment.Center,
    ) { Text("+1", color = accent, fontWeight = FontWeight.Black, fontSize = if (height < 40.dp) 11.sp else 18.sp, lineHeight = 12.sp) }
}

/** How long a press waits before the card lifts to be dragged (faster than a long press: owner). */
private const val LIFT_MILLIS = 180L

/**
 * Library card gestures while adding to a deck: a tap adds a copy; a long press lifts the card so it
 * can be dragged onto the tray (dropping there adds it) after [LIFT_MILLIS]; let go without moving, a long
 * press opens the card page and a shorter one counts as a tap. Moving before the long press is a scroll, left to the grid. Positions are in root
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
    val haptics = LocalHapticFeedback.current
    semantics { onClick { tap(); true }; onLongClick { open(); true } }.pointerInput(key) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            // "tap", "scroll", or null when the long press came first.
            val first = withTimeoutOrNull(LIFT_MILLIS) {
                var result: String? = null
                while (result == null) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                    result = when {
                        change == null || change.isConsumed -> "scroll"
                        // The tap is this card's: consumed, so the tray behind doesn't also take it.
                        !change.pressed -> { change.consume(); "tap" }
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
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    lift(root(down.position))
                    var travelled = 0f
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            // Let go without moving: a long hold opens the card page; a short one counts as a tap.
                            when {
                                travelled >= viewConfiguration.touchSlop -> drop()
                                change.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis -> { drop(); open() }
                                else -> { drop(); tap() }
                            }
                            break
                        }
                        travelled += change.positionChange().getDistance()
                        change.consume()
                        move(root(change.position))
                    }
                }
            }
        }
    }
}
