@file:OptIn(ExperimentalFoundationApi::class)
package io.github.mustypit.rifttracker.ui

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import io.github.mustypit.rifttracker.data.CardUpdates
import io.github.mustypit.rifttracker.game.ActiveFilter
import io.github.mustypit.rifttracker.game.Board
import io.github.mustypit.rifttracker.game.Card
import io.github.mustypit.rifttracker.game.CardQuery
import io.github.mustypit.rifttracker.game.CardSort
import io.github.mustypit.rifttracker.game.CardType
import io.github.mustypit.rifttracker.game.Cards
import io.github.mustypit.rifttracker.game.Collection
import io.github.mustypit.rifttracker.game.DeckRules
import io.github.mustypit.rifttracker.game.Domain
import io.github.mustypit.rifttracker.game.FilterSuggestion
import io.github.mustypit.rifttracker.game.Prices
import io.github.mustypit.rifttracker.game.Printing
import io.github.mustypit.rifttracker.game.Stat
import io.github.mustypit.rifttracker.game.TagFilter
import java.net.URLEncoder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** "3×" on a card; pops when the number changes. */
@Composable
private fun CountBadge(n: Int, where: String = "in deck", modifier: Modifier = Modifier) {
    val scale = remember { Animatable(1f) }
    var last by remember { mutableStateOf(n) }
    LaunchedEffect(n) {
        if (n != last) { last = n; scale.snapTo(1.45f); scale.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 600f)) }
    }
    if (n > 0) Text(
        "$n×", color = C.OnAccent, fontWeight = FontWeight.Bold, fontSize = 13.sp,
        modifier = modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value }.clip(RoundedCornerShape(9.dp))
            .background(C.Accent).padding(horizontal = 7.dp, vertical = 2.dp).semantics { contentDescription = "$n $where" },
    )
}

/** "2 S" (side) or "1 M" (maybe) on a card in the library while adding to a deck. */
@Composable
private fun BoardBadge(n: Int, letter: String, name: String, color: Color) {
    if (n > 0) Text(
        "$n $letter", color = color, fontWeight = FontWeight.Bold, fontSize = 12.sp,
        modifier = Modifier.clip(RoundedCornerShape(9.dp)).background(C.Paper).border(1.5.dp, color, RoundedCornerShape(9.dp))
            .padding(horizontal = 6.dp, vertical = 1.dp).semantics { contentDescription = "$n in $name" },
    )
}

private val typeLabel = mapOf("unit" to "Unit", "spell" to "Spell", "gear" to "Gear", "legend" to "Legend", "battlefield" to "Battlefield", "rune" to "Rune")

@Composable
fun CardsScreen(vm: MainViewModel, modifier: Modifier = Modifier, deckId: Long? = null) {
    // A deck's add-cards page has filters of its own: one set in the library (a type or domain the deck can't
    // hold) would leave it empty.
    val search = if (deckId == null) vm.cardSearch else remember(deckId) { vm.kept(Screen.DeckAddCards(deckId), "search") { MutableStateFlow(CardQuery()) } }
    val filters = if (deckId == null) vm.cardFiltersOpen else remember(deckId) { vm.kept(Screen.DeckAddCards(deckId), "filters") { MutableStateFlow(false) } }
    val q by search.collectAsState()
    val filtersOpen by filters.collectAsState()
    // Adding cards to a deck: the same library, limited to cards the deck may hold; tap adds a copy.
    val drafts by vm.deckDrafts.collectAsState()
    val allDecks by vm.decks.collectAsState()
    val deck = deckId?.let { id -> drafts[id] ?: allDecks.firstOrNull { it.id == id } }
    val deckDomains = deck?.let { DeckRules.domains(it) }.orEmpty()
    // The Cards tab's other view: the owner's cards (or the missing ones), searched and filtered like the library.
    val view by vm.cardsView.collectAsState()
    val collection by vm.collection.collectAsState()
    val missing by vm.showMissing.collectAsState()
    val owning = deck == null && view == CardsView.Collection
    val pool = remember(deck, Cards.all, owning, if (owning) collection else null, missing) {
        when {
            deck != null -> Cards.all.filter { DeckRules.allowed(deck, it) }
            owning -> Cards.all.filter { (collection.count(it) > 0) != missing }
            else -> Cards.all
        }
    }
    val suggestions = remember(q, pool) { Cards.suggest(q, pool) }
    val results = remember(q, pool) {
        // Text that's no card's name but could be a filter ("4", "draw"): the cards stay while it's picked.
        Cards.search(q, pool).ifEmpty { if (suggestions.isEmpty()) emptyList() else Cards.search(q.copy(text = ""), pool) }
    }
    val board by vm.addBoard.collectAsState()
    // Kept in the view model (per deck when adding to one), so going back from a card page keeps the place.
    val grid = if (deckId == null) vm.cardsGrid else remember(deckId) { vm.kept(Screen.DeckAddCards(deckId), "grid") { LazyGridState() } }
    // The deck tray: a card being dragged onto it (root position), where the tray is, the last card added.
    var drag by remember { mutableStateOf<TrayDrag?>(null) }
    var dragAt by remember { mutableStateOf(Offset.Zero) }
    var trayBounds by remember { mutableStateOf(Rect.Zero) }
    val tabBounds = remember { mutableStateMapOf<Board, Rect>() }
    var rootAt by remember { mutableStateOf(Offset.Zero) }
    var lastAdded by remember { mutableStateOf<Card?>(null) }
    val overTab = drag?.let { tabBounds.entries.firstOrNull { (_, r) -> r.contains(dragAt) }?.key }
    val overTray = drag != null && overTab == null && trayBounds.contains(dragAt)
    fun addToDeck(c: Card, to: Board = board) { deck?.let { d -> vm.editDeck(d.id) { DeckRules.add(it, to, c) }; if (to == board) lastAdded = c } }
    // Letting go of a dragged card: onto a board's tab (a library card is added there, a tray card moves
    // there), onto the tray (a library card is added), or anywhere else (a tray card comes out, one copy).
    fun drop() {
        val d = drag ?: return
        val dk = deck ?: return
        when {
            overTab != null && d.fromTray -> if (overTab != board) vm.editDeck(dk.id) { DeckRules.move(it, d.card, board, overTab) }
            overTab != null -> addToDeck(d.card, overTab)
            overTray -> if (!d.fromTray) addToDeck(d.card)
            d.fromTray -> vm.editDeck(dk.id) { DeckRules.remove(it, board, d.card) }
        }
        drag = null
    }
    fun update(f: (CardQuery) -> CardQuery) { search.value = f(search.value) }
    // Scrolling back up brings the search bar down over the grid; scrolling on down tucks it away.
    var barShown by remember { mutableStateOf(false) }
    val headerGone by remember { derivedStateOf { grid.firstVisibleItemIndex > 0 } }
    val scrollWatch = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 4f) barShown = true else if (available.y < -4f) barShown = false
                return Offset.Zero
            }
        }
    }

    // On its side: the library's search and filters stay on the left; a deck's tray is on the right.
    val sideways = isSideways()
    val pane = sideways && deck == null
    val searchBlock: @Composable () -> Unit = {
        HeaderBlock(onBack = deck?.let { { vm.back() } }) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RiftTextField("Search cards", q.text, { t -> update { it.copy(text = t) } }, Modifier.weight(1f), clearable = true)
                if (deck == null) HeaderButton(RiftIcons.Scan, "Scan cards") { vm.push(Screen.Scan) }
            }
            FilterSuggestions(suggestions) { search.value = it }
        }
        if (deck == null) Segmented(CardsView.entries, view, { it.name }, { vm.cardsView.value = it }, Modifier.padding(horizontal = 16.dp))
        if (owning) CollectionSummary(collection, q.sets, onSet = { s -> update { it.copy(sets = if (s in it.sets) it.sets - s else it.sets + s) } })
    }
    val controls: @Composable () -> Unit = {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Domain.entries.forEach { d ->
                    val on = d in q.domains
                    val usable = deck == null || d in deckDomains
                    Box(
                        Modifier.weight(1f).height(36.dp).graphicsLayer { alpha = if (usable) 1f else 0.25f }.clip(RoundedCornerShape(10.dp))
                            .background(if (on) Color(d.argb) else C.Card)
                            .border(1.dp, if (on) Color(d.argb) else C.Line, RoundedCornerShape(10.dp))
                            .clickable(enabled = usable) { update { it.copy(domains = if (on) it.domains - d else it.domains + d) } }
                            .semantics { contentDescription = "${d.name.lowercase().replaceFirstChar { it.uppercase() }} filter" + if (on) " on" else "" },
                        contentAlignment = Alignment.Center,
                    ) { Icon(RiftSymbols.rune(d), null, tint = if (on) Color.White else Color(d.argb), modifier = Modifier.size(20.dp)) }
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CardType.entries.filter { deck == null || it in setOf(CardType.ALL, CardType.UNITS, CardType.SPELLS, CardType.GEAR) }
                    .forEach { t -> Chip(t.label, t == q.type) { update { it.copy(type = t) } } }
            }
            // Active filters, each removable, then the way in to add more.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                q.active().forEach { f -> FilterToken(f) { search.value = f.without } }
                Chip("+ Filters") { filters.value = true }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                RollingLine("${results.size} ${if (results.size == 1) "card" else "cards"}", Modifier.weight(1f)) { Text(it, style = Label, color = C.Muted) }
                if (owning) Text(
                    (if (missing) "Missing" else "Owned") + " ⇄", style = Label, color = C.Ink,
                    modifier = Modifier.clickable { vm.showMissing.value = !missing }.semantics { contentDescription = if (missing) "Show owned" else "Show missing" }.padding(horizontal = 12.dp, vertical = 4.dp),
                )
                SortMenu(q.sort) { s -> update { it.copy(sort = s) } }
            }
        }
    }
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxSize().nestedScroll(scrollWatch).onGloballyPositioned { rootAt = it.positionInRoot() }) {
        val screenHeight = maxHeight
        val trayHeight = with(density) { trayBounds.height.toDp() }
        if (pane) Column(Modifier.width(SIDE_PANE).fillMaxHeight().verticalScroll(rememberScrollState())) { searchBlock(); controls(); Spacer(Modifier.height(16.dp)) }
        val flight by vm.cardFlight.collectAsState()
        LazyVerticalGrid(
            columns = if (sideways) GridCells.Adaptive(104.dp) else GridCells.Fixed(3), state = grid,
            modifier = Modifier.fillMaxSize().padding(
                start = if (pane) SIDE_PANE else 0.dp, end = if (sideways && deck != null) SIDE_PANE else 0.dp,
                bottom = if (deck != null && !sideways) (trayHeight - 20.dp).coerceAtLeast(0.dp) else 0.dp,
            ),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = if (pane) 12.dp else 0.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!pane) item(span = { GridItemSpan(maxLineSpan) }, key = "header") {
                Column(Modifier.fullBleed(16.dp)) { searchBlock(); controls() }
            }
            if (results.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }, key = "empty") {
                if (owning && pool.isEmpty() && !missing) EmptyState("No cards yet", "Scan them, or add one from its page.", Modifier.fillMaxWidth())
                else NoCards(q, pool) { search.value = it }
            }
            items(results, key = { it.slug }, span = { GridItemSpan(if (!it.landscape) 1 else if (maxLineSpan < 4) maxLineSpan else maxLineSpan / 2) }) { c ->
                var at by remember { mutableStateOf<LayoutCoordinates?>(null) }
                val spot = rememberCardSpot(c.slug, if (deck != null) "add/${c.slug}" else if (owning) "owned/${c.slug}" else "library/${c.slug}")
                val open = { vm.openCard(c.slug, spot.flight()) }
                // Filtering and sorting: cards glide to their new places.
                Box(Modifier.animateItem(tween(180, 60), tween(Motion.GLIDE_MS, easing = MotionEase), tween(120)).onGloballyPositioned { at = it }.graphicsLayer { alpha = if (drag?.fromTray == false && drag?.card?.slug == c.slug) 0.4f else 1f }) {
                    CardImage(
                        c, printing = if (owning) collection.shown(c) else null,
                        modifier = spot.modifier(flight).shadow(2.dp, RoundedCornerShape(7.dp))
                            .let { m ->
                                if (deck == null) m.combinedClickable(onClick = open, onLongClick = open)
                                // Adding to a deck: tap adds; long press lifts it to drag onto the tray.
                                else m.dragToTray(
                                    c.slug, toRoot = { p -> at?.localToRoot(p) ?: p },
                                    onTap = { addToDeck(c) }, onOpen = { drag = null; open() },
                                    onLift = { p -> drag = TrayDrag(c, fromTray = false); dragAt = p }, onMove = { p -> dragAt = p },
                                    onDrop = { drop() },
                                )
                            }
                            .semantics { contentDescription = "Card ${c.name}" },
                    )
                    // Where the card is: n× main (accent), n S side (outlined), n M maybe (dashed grey).
                    Column(Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        if (owning) CountBadge(collection.count(c), "owned") else CountBadge(deck?.count(c.slug) ?: 0)
                        if (deck != null) {
                            BoardBadge(deck.count(Board.SIDE, c.slug), "S", "side", C.Accent)
                            BoardBadge(deck.count(Board.MAYBE, c.slug), "M", "maybe", C.Muted)
                        }
                    }
                }
            }
        }
        if (deck != null) {
            val trayGrid by vm.trayGrid.collectAsState()
            val trayByType by vm.trayByType.collectAsState()
            DeckTray(
                deck, board, onBoard = { vm.addBoard.value = it },
                onAdd = { c -> vm.editDeck(deck.id) { DeckRules.add(it, board, c) } }, onRemove = { c -> vm.editDeck(deck.id) { DeckRules.remove(it, board, c) } },
                onChampion = { c -> vm.editDeck(deck.id) { DeckRules.changeChampion(it, c) } }, onOpen = { vm.openCard(it.slug) },
                drag = drag, dropping = overTray, hoverBoard = overTab?.takeIf { it != board || drag?.fromTray == false },
                scrollTo = if (overTray) drag?.card else lastAdded,
                onDragStart = { d, p -> drag = d; dragAt = p }, onDragMove = { dragAt = it }, onDrop = { drop() },
                onBounds = { trayBounds = it }, onTabBounds = { b, r -> tabBounds[b] = r },
                maxHeight = screenHeight, side = sideways, modifier = Modifier.align(if (sideways) Alignment.CenterEnd else Alignment.BottomCenter),
                grid = trayGrid, onGrid = { vm.trayGrid.value = it }, byType = trayByType, onByType = { vm.trayByType.value = it },
                state = remember(deck.id) { vm.kept(Screen.DeckAddCards(deck.id), "tray") { TrayState() } },
            )
        }
        // The card being dragged, under the finger, tilted and lifted; dragged out of the tray it shows −1.
        drag?.let { d ->
            val w = 104.dp
            val h = w * (1039f / 744f)
            val out = d.fromTray && !trayBounds.contains(dragAt) && overTab == null
            Box(
                Modifier.zIndex(10f).offset {
                    // Above the finger, so what's under it (the tray, a board's tab) stays visible.
                    IntOffset((dragAt.x - rootAt.x - with(density) { w.toPx() } / 2).toInt(), (dragAt.y - rootAt.y - with(density) { h.toPx() + 18.dp.toPx() }).toInt())
                }.width(w).graphicsLayer { rotationZ = -7f; scaleX = 1.04f; scaleY = 1.04f },
            ) {
                CardImage(d.card, Modifier.fillMaxWidth().graphicsLayer { shadowElevation = 22.dp.toPx(); shape = RoundedCornerShape(9.dp); clip = true; alpha = if (out) 0.8f else 1f }, corner = 9.dp)
                if (out) Text(
                    "−1", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-8).dp).clip(RoundedCornerShape(10.dp)).background(C.Red).padding(horizontal = 8.dp, vertical = 2.dp)
                        .semantics { contentDescription = "Drop to take one out" },
                )
            }
        }
        AnimatedVisibility(
            barShown && headerGone && !pane, modifier = Modifier.align(Alignment.TopCenter).padding(end = if (sideways && deck != null) SIDE_PANE else 0.dp),
            enter = slideInVertically(tween(220)) { -it }, exit = slideOutVertically(tween(180)) { -it },
        ) {
            Box(Modifier.shadow(10.dp)) {
                HeaderBlock(onBack = deck?.let { { vm.back() } }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RiftTextField("Search cards", q.text, { t -> update { it.copy(text = t) } }, Modifier.weight(1f), clearable = true)
                        HeaderButton(RiftIcons.Sort, "Filters") { filters.value = true }
                    }
                    FilterSuggestions(suggestions) { search.value = it }
                }
            }
        }
        if (filtersOpen) FilterSheet(q, pool, ::update) { filters.value = false }
    }
}

/** A square icon button beside the search box. */
@Composable
private fun HeaderButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(C.Track).clickable(onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = C.Ink, modifier = Modifier.size(22.dp)) }
}

/** What the collection holds: different cards, copies and value, then how far each set is (tap: only that set). */
@Composable
private fun CollectionSummary(collection: Collection, picked: Set<String>, onSet: (String) -> Unit) {
    val sets = remember(collection, LocalCardData.current) { collection.progress() }
    val value = remember(collection, LocalCardData.current) { collection.value() }
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${sets.sumOf { it.owned }}", fontWeight = FontWeight.Bold, fontSize = 34.sp, color = C.Ink)
            Text(" / ${sets.sumOf { it.total }}", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = C.Muted, modifier = Modifier.padding(bottom = 5.dp).weight(1f))
            Text(
                listOfNotNull("${collection.copies} ${if (collection.copies == 1) "copy" else "copies"}", value?.let(Prices::format)).joinToString(" · "),
                fontWeight = FontWeight.Bold, fontSize = 14.sp, color = C.Muted, modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        sets.forEach { s ->
            val on = s.set in picked
            Row(
                Modifier.fillMaxWidth().clickable { onSet(s.set) }.semantics(mergeDescendants = true) { contentDescription = "${s.set}, ${s.owned} of ${s.total}" + if (on) ", on" else "" }.padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(s.set, fontWeight = if (on) FontWeight.Bold else FontWeight.Bold, fontSize = 13.sp, color = C.Ink, maxLines = 1, modifier = Modifier.width(116.dp))
                Box(Modifier.weight(1f).height(7.dp).clip(CircleShape).background(C.Track)) {
                    // At least a dot, so the first card shows.
                    if (s.owned > 0) Box(Modifier.fillMaxHeight().fillMaxWidth((s.owned.toFloat() / s.total).coerceAtLeast(0.035f)).clip(CircleShape).background(if (on) C.Accent else C.Solid))
                }
                Text("${s.owned}/${s.total}", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = C.Muted, textAlign = TextAlign.End, modifier = Modifier.width(56.dp))
            }
        }
    }
}

@Composable
private fun StatIcon(stat: Stat, size: Dp) = when (stat) {
    Stat.ENERGY -> EnergySymbol(1, size)
    Stat.POWER -> Icon(RiftSymbols.Rainbow, null, tint = Color.Unspecified, modifier = Modifier.size(size))
    Stat.MIGHT -> Icon(RiftSymbols.Might, null, tint = C.Ink, modifier = Modifier.size(size))
}

/** While typing: what the text could mean as a filter, as chips under the search box; a tap turns it on. */
@Composable
private fun FilterSuggestions(shown: List<FilterSuggestion>, onPick: (CardQuery) -> Unit) {
    if (shown.isEmpty()) return
    Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        shown.forEach { s ->
            Row(
                Modifier.clip(RoundedCornerShape(10.dp)).background(C.Track)
                    .clickable { onPick(s.next) }
                    .semantics(mergeDescendants = true) { contentDescription = "Filter ${s.label}" }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("+ ${s.label}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = C.OnHeader)
                Text("${s.count}", fontSize = 12.sp, color = C.Muted)
            }
        }
    }
}

/** Nothing found: the filters that would bring cards back when dropped, best first. */
@Composable
private fun NoCards(q: CardQuery, pool: List<Card>, onPick: (CardQuery) -> Unit) {
    val drops = remember(q, pool) {
        (q.active() + listOfNotNull(
            q.text.trim().takeIf { it.isNotEmpty() }?.let { ActiveFilter("“$it”", q.copy(text = "")) },
            q.type.takeIf { it != CardType.ALL }?.let { ActiveFilter(it.label, q.copy(type = CardType.ALL)) },
            q.domains.takeIf { it.isNotEmpty() }?.let { d -> ActiveFilter(d.sorted().joinToString { it.name.lowercase().replaceFirstChar(Char::uppercase) }, q.copy(domains = emptySet())) },
        )).map { it to pool.count(Cards.matcher(it.without)) }.filter { it.second > 0 }.sortedByDescending { it.second }.take(4)
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("No cards", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = C.Ink)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            drops.forEach { (f, n) -> CountChip("Drop ${f.label}", n) { onPick(f.without) } }
        }
    }
}

/** A chip with how many cards it leaves; faded when that's none. */
@Composable
private fun CountChip(text: String, count: Int, selected: Boolean = false, description: String = text, onClick: () -> Unit) {
    Row(
        Modifier.graphicsLayer { alpha = if (count > 0 || selected) 1f else 0.3f }.clip(RoundedCornerShape(10.dp)).background(if (selected) C.Solid else C.Card)
            .border(1.5.dp, if (selected) C.Solid else C.Line, RoundedCornerShape(10.dp)).clickable(onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description + if (selected) " on" else "" }.padding(horizontal = 11.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(text, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (selected) C.OnSolid else C.Ink)
        Text("$count", fontSize = 12.sp, color = if (selected) C.OnSolid.copy(alpha = 0.65f) else C.Muted)
    }
}

/** An accent-coloured, removable token for an active filter. */
@Composable
private fun FilterToken(f: ActiveFilter, onRemove: () -> Unit) {
    Row(
        Modifier.height(36.dp).clip(RoundedCornerShape(10.dp)).background(C.Accent).clickable(onClick = onRemove)
            .semantics(mergeDescendants = true) { contentDescription = "Remove ${f.label}" }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        when (f.stat) {
            null -> {}
            Stat.MIGHT -> Icon(RiftSymbols.Might, null, tint = C.OnAccent, modifier = Modifier.size(16.dp))
            else -> StatIcon(f.stat, 16.dp)
        }
        Text(f.label, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = C.OnAccent)
        Text("×", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = C.OnAccent.copy(alpha = 0.55f))
    }
}

@Composable
private fun SortMenu(sort: CardSort, onSort: (CardSort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Text("${sort.label} ▾", style = Label, color = C.Muted, modifier = Modifier.clickable { open = true }.padding(4.dp))
        PickerMenu(open, { open = false }) {
            CardSort.entries.forEach { s -> PickerItem({ open = false; onSort(s) }, selected = s == sort) { Text(s.label) } }
        }
    }
}

/**
 * The filter sheet: a row of numbers per stat, one searchable field for tags and keywords, sets, rarities
 * and rules text. Whatever would leave no cards of [pool] is faded or not offered.
 */
@Composable
private fun FilterSheet(q: CardQuery, pool: List<Card>, update: ((CardQuery) -> CardQuery) -> Unit, onClose: () -> Unit) {
    val count = remember(q, pool) { pool.count(Cards.matcher(q)) }
    val focus = LocalFocusManager.current
    OnBack(onBack = onClose)
    BoxWithConstraints(
        // Tapping the dimmed area closes the sheet (a plain tap catcher, so the sheet's own
        // controls keep their separate accessibility nodes).
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).pointerInput(Unit) { detectTapGestures { onClose() } }.imePadding(),
    ) {
        // Drag the handle (or the title row) to make the sheet taller or shorter; far down closes it.
        val maxH = maxHeight - maxOf(24.dp, WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 8.dp)
        val currentMax by rememberUpdatedState(maxH)
        var height by remember { mutableStateOf(600.dp) }
        val density = LocalDensity.current
        val drag = Modifier.pointerInput(Unit) {
            detectVerticalDragGestures(onDragEnd = { if (height < 220.dp) onClose() }) { change, dy ->
                change.consume()
                height = (minOf(height, currentMax) - with(density) { dy.toDp() }).coerceIn(140.dp, maxOf(140.dp, currentMax))
            }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(minOf(height, maxH))
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(C.Paper)
                // Taps inside the sheet stay in it (they don't close it), and put the keyboard away.
                .pointerInput(Unit) { detectTapGestures { focus.clearFocus() } }
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp),
        ) {
            Box(
                Modifier.fillMaxWidth().then(drag).semantics { contentDescription = "Resize filters" }.padding(vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(40.dp, 5.dp).clip(RoundedCornerShape(3.dp)).background(C.Line)) }
            Row(Modifier.then(drag).padding(top = 4.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Filters", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = C.Ink, modifier = Modifier.weight(1f))
                Text("Clear all", fontWeight = FontWeight.Bold, color = C.Muted, modifier = Modifier.clickable {
                    update { CardQuery(text = it.text, domains = it.domains, type = it.type, sort = it.sort) }
                })
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Stat.ENERGY, Stat.MIGHT, Stat.POWER).forEach { s ->
                    SheetTitle(s.label, s)
                    NumberRow(s, q.numbers[s], remember(q, pool) { Cards.numbersLeft(q, s, pool) }, onDone = { focus.clearFocus() }) { range ->
                        update { it.copy(numbers = if (range == null) it.numbers - s else it.numbers + (s to range)) }
                    }
                }
                SheetTitle("Tags & keywords")
                TagField(q, pool, update)
                SheetTitle("Set")
                val sets = remember(q, pool) { Cards.setCounts(q, pool) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Cards.sets.forEach { k ->
                        CountChip(k, sets[k] ?: 0, k in q.sets, "Set $k") { focus.clearFocus(); update { it.copy(sets = if (k in it.sets) it.sets - k else it.sets + k) } }
                    }
                }
                SheetTitle("Rarity")
                val rarities = remember(q, pool) { Cards.rarityCounts(q, pool) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Cards.rarities.forEach { k ->
                        val name = k.replaceFirstChar { it.uppercase() }
                        CountChip(name, rarities[k] ?: 0, k in q.rarities, "Rarity $name") { focus.clearFocus(); update { it.copy(rarities = if (k in it.rarities) it.rarities - k else it.rarities + k) } }
                    }
                }
                SheetTitle("Text")
                RiftTextField("Rules text, e.g. draw 2", q.rulesText, { t -> update { it.copy(rulesText = t) } })
            }
            Box(Modifier.padding(top = 12.dp)) { BigButton("Show $count ${if (count == 1) "card" else "cards"}", C.Solid, C.OnSolid, onClick = onClose) }
        }
    }
}

@Composable
private fun SheetTitle(text: String, stat: Stat? = null) {
    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (stat != null) StatIcon(stat, 18.dp)
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = C.Ink)
    }
}

/**
 * 0 to [stat]'s last number: tap one, tap a second for a range, or drag across. Numbers no card has are faded.
 * [onDone] comes after the tap or the whole drag: it may close the keyboard, which moves the row.
 */
@Composable
private fun NumberRow(stat: Stat, range: IntRange?, left: Set<Int>, onDone: () -> Unit, onRange: (IntRange?) -> Unit) {
    val pick by rememberUpdatedState(onRange)
    val done by rememberUpdatedState(onDone)
    Row(
        Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(12.dp)).background(C.Card).border(1.5.dp, C.Line, RoundedCornerShape(12.dp))
            .pointerInput(stat) {
                fun at(x: Float) = (x / size.width * (stat.max + 1)).toInt().coerceIn(0, stat.max)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val from = at(down.position.x)
                    var to = -1
                    fun reach(x: Float) { if (at(x) != to) { to = at(x); pick(minOf(from, to)..maxOf(from, to)) } }
                    // Up and down still scrolls the sheet; a press without moving is the number's own tap.
                    val slop = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume(); reach(change.position.x) }
                    if (slop != null) {
                        // Until the finger lifts, counting where it lifted: a quick flick may have no move there.
                        do {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == slop.id } ?: break
                            reach(change.position.x)
                            change.consume()
                        } while (change.pressed)
                        done()
                    }
                }
            },
    ) {
        (0..stat.max).forEach { v ->
            val on = range != null && v in range
            Box(
                Modifier.weight(1f).fillMaxHeight().background(if (on) C.Solid else Color.Transparent).clickable { pick(stat.tapped(range, v)); onDone() }
                    .semantics(mergeDescendants = true) { contentDescription = "${stat.label} $v" + if (on) " on" else "" },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "$v" + if (v == stat.max) "+" else "", fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                    color = if (on) C.OnSolid else C.Ink.copy(alpha = if (v in left) 1f else 0.3f),
                )
            }
        }
    }
}

/**
 * One field for tags (regions, champions, species) and keywords: the picked ones as tokens inside it and,
 * only while it's in use, up to eight that match what's typed.
 */
@Composable
private fun TagField(q: CardQuery, pool: List<Card>, update: ((CardQuery) -> CardQuery) -> Unit) {
    var typed by remember { mutableStateOf("") }
    var focused by remember { mutableStateOf(false) }
    val field = remember { FocusRequester() }
    val view = remember { BringIntoViewRequester() }
    val offered = if (focused) remember(typed, q, pool) { Cards.tagFilters(typed, q, pool).take(8) } else emptyList()
    fun toggle(f: TagFilter) { typed = ""; update { it.toggled(f) } }
    // The keyboard takes half the screen: keep the field and its matches above it.
    val keyboard = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(focused, offered, keyboard) { if (focused) view.bringIntoView() }
    Column(Modifier.bringIntoViewRequester(view), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.Card)
                .border(if (focused) 2.dp else 1.5.dp, if (focused) C.Ink else C.Line, RoundedCornerShape(14.dp))
                .pointerInput(Unit) { detectTapGestures { field.requestFocus() } }.padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            q.tagFilters.forEach { f ->
                Text("${f.name}  ×", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = C.OnSolid,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(C.Solid).clickable { toggle(f) }.semantics { contentDescription = "Take out ${f.name}" }.padding(horizontal = 9.dp, vertical = 6.dp))
            }
            BasicTextField(
                typed, { typed = it }, singleLine = true,
                textStyle = TextStyle(color = C.Ink, fontSize = 15.sp),
                cursorBrush = SolidColor(C.Ink),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                // Done picks the first match; with nothing typed it puts the keyboard away.
                keyboardActions = KeyboardActions(onDone = { if (typed.isBlank()) defaultKeyboardAction(ImeAction.Done) else offered.firstOrNull()?.let(::toggle) }),
                modifier = Modifier.weight(1f).widthIn(min = 110.dp).padding(vertical = 5.dp, horizontal = 4.dp).focusRequester(field)
                    .onFocusChanged { focused = it.isFocused; if (!it.isFocused) typed = "" }.semantics { contentDescription = "Add tag or keyword" },
                decorationBox = { inner -> Box { if (typed.isEmpty()) Text(if (q.tagFilters.isEmpty()) "Add tag or keyword" else "Add", color = C.Muted, fontSize = 15.sp); inner() } },
            )
        }
        if (focused) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            offered.forEach { f -> CountChip(f.name, f.count, description = "Add ${f.name}") { toggle(f) } }
            if (offered.isEmpty()) Text("No match", color = C.Muted, fontSize = 14.sp)
        }
    }
}

/** Lets a grid item reach past the grid's side padding (the header runs edge to edge). */
internal fun Modifier.fullBleed(side: Dp): Modifier = layout { m, c ->
    val extra = (side * 2).roundToPx()
    val p = m.measure(c.copy(minWidth = c.maxWidth + extra, maxWidth = c.maxWidth + extra))
    layout(c.maxWidth, p.height) { p.place(-side.roundToPx(), 0) }
}

@Composable
fun CardDetailScreen(vm: MainViewModel, slug: String, flight: FlightPage? = null) {
    val card = Cards.bySlug(slug) ?: return
    // The printing on show: tapping one in the carousel swaps it in place (same page).
    var picked by rememberSaveable(slug) { mutableStateOf<String?>(null) }
    val shown = card.printings.firstOrNull { it.imageId == picked } ?: card.printings.firstOrNull()
    // Grown out of a picture, the page's parts rise in one after the other around it.
    val entrance = rememberEntrance()
    fun part(i: Int) = if (flight == null) Modifier else Modifier.rise(entrance, i + 2, 35)
    val details: @Composable () -> Unit = {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(part(0)) {
                if (card.banned) BannedTag(Modifier.padding(bottom = 6.dp), large = true)
                Text(card.name, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = C.Ink)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    card.domainList.forEach { Box(Modifier.size(10.dp).clip(CircleShape).background(Color(it.argb))) }
                    val kind = (if (card.isChampion) "Champion " + typeLabel[card.type].orEmpty().lowercase() else typeLabel[card.type].orEmpty())
                    Text(listOf(kind, card.tags.take(2).joinToString(", ")).filter { it.isNotBlank() }.joinToString(" · "), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
            shown?.let { p ->
                val collection by vm.collection.collectAsState()
                Row(part(1), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Owned", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = C.Ink)
                        // Copies of its other printings, so 0 here isn't read as "don't have it".
                        val others = collection.count(card) - collection.count(p)
                        if (others > 0) Text("+ $others in other printings", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = C.Muted)
                    }
                    CountStepper(collection.count(p), card.name, C.Ink) { by -> vm.changeOwned(card, p, by) }
                }
            }
            if (card.energy != null || card.might != null) {
                Row(part(2), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Cost as printed: energy, then one power symbol per point of power.
                    if (card.energy != null) Stat("Cost", Modifier.weight(1.6f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            EnergySymbol(card.energy, 28.dp)
                            val ds = card.domainList.ifEmpty { listOf<Domain?>(null) }
                            repeat(card.power ?: 0) { i -> RuneSymbol(ds[i % ds.size], 24.dp) }
                        }
                    }
                    Stat("Might", Modifier.weight(1f)) {
                        card.might?.let {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("$it", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = C.Ink)
                                Icon(RiftSymbols.Might, "might", tint = C.Ink, modifier = Modifier.padding(start = 3.dp).size(20.dp))
                            }
                        } ?: Dash()
                    }
                }
            }
            if (card.text.isNotBlank()) {
                RulesTextView(card.text, part(3).fillMaxWidth().block(14.dp).padding(14.dp))
            }
            if (card.keywords.isNotEmpty()) {
                FlowRow(part(4), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    card.keywords.forEach { k ->
                        Text(k, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = C.Ink, modifier = Modifier.clip(RoundedCornerShape(10.dp)).border(1.5.dp, C.Line, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 5.dp))
                    }
                }
            }
            val p = shown
            CardPriceRow(vm, card, p)
            Text(
                (if (p == null) listOfNotNull(card.set, card.code, card.rarity?.replaceFirstChar { it.uppercase() }, card.artist)
                else listOfNotNull(p.set, p.code, p.rarity?.replaceFirstChar { it.uppercase() }, p.artist)).joinToString(" · "),
                color = C.Muted, fontSize = 13.sp,
            )
        }
        if (card.printings.size > 1) {
            Text("Printings", style = Label, color = C.Muted, modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 8.dp))
            PrintingCarousel(card, selected = shown, onPick = { picked = it.imageId })
        }
        Spacer(Modifier.height(24.dp))
    }
    // On its side: the whole card on the left, what it says beside it.
    if (isSideways()) Row(Modifier.fillMaxSize()) {
        Box(Modifier.zIndex(1f).weight(if (card.landscape) 1f else 0.7f).fillMaxHeight()) {
            IconButton(onClick = { vm.back() }, modifier = Modifier.aroundFlight(flight).padding(start = 8.dp, top = 4.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = C.Ink)
            }
            Box(Modifier.fillMaxSize().padding(start = 56.dp, end = 20.dp, top = 16.dp, bottom = 16.dp), contentAlignment = Alignment.Center) {
                CardImage(card, showBanned = false, printing = shown, modifier = Modifier.flying(flight).shadow(16.dp, RoundedCornerShape(12.dp)), corner = 12.dp)
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight().aroundFlight(flight).verticalScroll(rememberScrollState()).navigationBarsPadding()) { details() }
    } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
        Box(Modifier.zIndex(1f).fillMaxWidth().statusBarsPadding().padding(bottom = 20.dp)) {
            IconButton(onClick = { vm.back() }, modifier = Modifier.aroundFlight(flight).padding(start = 8.dp, top = 4.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = C.Ink)
            }
            CardImage(
                card, showBanned = false, printing = shown, modifier = Modifier.align(Alignment.Center).padding(start = 28.dp, end = 28.dp, top = 52.dp).fillMaxWidth().widthIn(max = if (card.landscape) 520.dp else 420.dp)
                    .flying(flight).shadow(16.dp, RoundedCornerShape(12.dp)),
                corner = 12.dp,
            )
        }
        Column(Modifier.aroundFlight(flight)) { details() }
    }
}

/**
 * The printing's Cardmarket price, quiet (no box, smaller than the rules text), with Cardmarket's mark
 * as the way to its product page (or a search for the card when there's no exact page), then its price
 * history once loaded (one request when the page opens).
 */
@Composable
private fun CardPriceRow(vm: MainViewModel, card: Card, printing: Printing?) {
    val price = Prices.of(card, printing) ?: return
    val uri = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val id = (printing ?: card.printings.firstOrNull())?.id
    val histories by CardUpdates.histories.collectAsState()
    val range by vm.priceRange.collectAsState()
    LaunchedEffect(id) { id?.let { CardUpdates.priceHistory(it, AppGraph.clock()) } }
    // The printing's exact product page (from its price history), else a Cardmarket search for the card.
    fun open() = scope.launch {
        val link = id?.let { CardUpdates.priceHistory(it, AppGraph.clock())?.url }
            ?: ("https://www.cardmarket.com/en/Riftbound/Products/Search?searchString=" + URLEncoder.encode(card.name, "UTF-8"))
        runCatching { uri.openUri(link) }
    }
    Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(Prices.format(price.eur), fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = C.Ink, modifier = Modifier.semantics { contentDescription = "Price ${Prices.format(price.eur)}" })
        Spacer(Modifier.weight(1f))
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(Color.White).border(1.dp, C.Line, CircleShape)
                .clickable { open() }.semantics { contentDescription = "Cardmarket" },
            contentAlignment = Alignment.Center,
        ) { Icon(RiftIcons.Cardmarket, null, tint = RiftIcons.CardmarketBlue, modifier = Modifier.size(20.dp)) }
    }
    id?.let { histories[it] }?.takeIf { it.points.size >= 2 }?.let { h -> PriceChart(h, range, { vm.priceRange.value = it }) }
}

@Composable
private fun Stat(label: String, modifier: Modifier, value: @Composable () -> Unit) {
    Column(modifier.block(14.dp).padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = C.Muted, fontSize = 12.sp)
        Box(Modifier.height(28.dp), contentAlignment = Alignment.CenterStart) { value() }
    }
}

@Composable
private fun Dash() = Text("–", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = C.Muted)
