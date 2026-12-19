@file:OptIn(ExperimentalFoundationApi::class)
package io.github.mustypit.rifttracker.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.icons.rounded.Check
import android.content.Context
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import io.github.mustypit.rifttracker.data.CardUpdates
import io.github.mustypit.rifttracker.game.Board
import io.github.mustypit.rifttracker.game.Card
import io.github.mustypit.rifttracker.game.CardQuery
import io.github.mustypit.rifttracker.game.CardSort
import io.github.mustypit.rifttracker.game.CardType
import io.github.mustypit.rifttracker.game.Cards
import io.github.mustypit.rifttracker.game.Compare
import io.github.mustypit.rifttracker.game.DeckRules
import io.github.mustypit.rifttracker.game.Domain
import io.github.mustypit.rifttracker.game.Prices
import io.github.mustypit.rifttracker.game.Printing
import io.github.mustypit.rifttracker.game.RulesText
import io.github.mustypit.rifttracker.game.Stat
import io.github.mustypit.rifttracker.game.StatFilter
import java.net.URLEncoder
import java.util.concurrent.Executors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Whole-card images from assets/cards, decoded on a background thread and kept in a small cache. The
 * result is handed back on the main thread, so the screen only ever updates there.
 */
internal object CardArt {
    // Sized by memory (an eighth of the app's heap, in KB), not by count: a deck page or a scrolled
    // library grid needs far more than a few dozen pictures, and reloading them flickers.
    private val cache = object : LruCache<String, ImageBitmap>((Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()) {
        override fun sizeOf(key: String, value: ImageBitmap) = (value.width * value.height * 4 / 1024).coerceAtLeast(1)
    }
    private val decoder = Executors.newFixedThreadPool(2)
    private val main = Handler(Looper.getMainLooper())
    fun cached(file: String): ImageBitmap? = cache.get(file)
    suspend fun load(context: Context, file: String): ImageBitmap? = cache.get(file)
        ?: kotlinx.coroutines.suspendCancellableCoroutine { cont ->
            decoder.execute {
                // Bundled picture, else one downloaded from OpenRift (newer cards).
                val bmp = runCatching { context.assets.open("cards/$file").use { BitmapFactory.decodeStream(it) }?.asImageBitmap() }.getOrNull()
                    ?: runCatching { CardUpdates.cardImage(context, file)?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }?.asImageBitmap() }.getOrNull()
                main.post {
                    bmp?.let { cache.put(file, it) }
                    if (cont.isActive) cont.resumeWith(Result.success(bmp))
                }
            }
        }
}

/** A card's picture (the whole printed card), with a quiet placeholder while it loads. Banned cards carry a tag. */
@Composable
fun CardImage(card: Card, modifier: Modifier = Modifier, corner: Dp = 7.dp, showBanned: Boolean = true, printing: Printing? = null) {
    val context = LocalContext.current
    // Another printing than the shown one: its picture by OpenRift id (fetched once, then kept).
    val file = printing?.takeIf { it.imageId != card.imageId && it != card.printings.firstOrNull() }?.let { "p/${it.imageId}.webp" } ?: card.image
    // Keyed by file, so switching printings shows the new picture (the old one stays until it's ready).
    val bitmap by produceState(file?.let(CardArt::cached), file) { if (file != null) value = CardArt.cached(file) ?: CardArt.load(context, file) ?: value }
    val ratio = if (card.landscape) 1039f / 744f else 744f / 1039f
    Box(modifier.aspectRatio(ratio).clip(RoundedCornerShape(corner)).background(C.Track)) {
        bitmap?.let { Image(it, card.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        if (showBanned && card.banned) BannedTag(Modifier.align(Alignment.TopCenter).padding(top = 4.dp))
    }
}

/** A small square of a card's artwork (the top of the card, zoomed in), for list rows. */
@Composable
fun CardThumb(card: Card, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(RoundedCornerShape(size * 0.2f))) {
        CardImage(
            card, Modifier.fillMaxWidth().aspectRatio(744f / 1039f).offset(y = -(size * 0.12f))
                .graphicsLayer { scaleX = 2.1f; scaleY = 2.1f; transformOrigin = TransformOrigin(0.5f, 0.12f) },
            corner = 0.dp, showBanned = false,
        )
    }
}

/**
 * A landscape window onto a card's artwork: the middle of the picture, below the cost badges and
 * above the name, so the frame and text are cropped away. For deck list rows.
 */
@Composable
fun CardArtThumb(card: Card, width: Dp = 56.dp, height: Dp = 38.dp, modifier: Modifier = Modifier, printing: Printing? = null) {
    val cardW = width / 0.78f
    val cardH = cardW * (1039f / 744f)
    Box(modifier.size(width, height).clip(RoundedCornerShape(7.dp)).background(C.Track)) {
        CardImage(
            card, Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).requiredSize(cardW, cardH)
                .offset(x = -cardW * 0.11f, y = -cardH * 0.135f),
            corner = 0.dp, showBanned = false, printing = printing,
        )
    }
}

/** "2 S" (side) or "1 M" (maybe) on a card in the library while adding to a deck. */
@Composable
private fun BoardBadge(n: Int, letter: String, name: String, color: Color) {
    if (n > 0) Text(
        "$n $letter", color = color, fontWeight = FontWeight.Black, fontSize = 12.sp,
        modifier = Modifier.clip(RoundedCornerShape(9.dp)).background(C.Paper).border(1.5.dp, color, RoundedCornerShape(9.dp))
            .padding(horizontal = 6.dp, vertical = 1.dp).semantics { contentDescription = "$n in $name" },
    )
}

/** "BANNED": on a banned card's picture, in deck lists and on battlefields. */
@Composable
fun BannedTag(modifier: Modifier = Modifier, large: Boolean = false) {
    Text(
        "BANNED", color = Color.White, fontWeight = FontWeight.Black, fontSize = if (large) 12.sp else 9.sp, letterSpacing = 0.6.sp, lineHeight = 12.sp,
        modifier = modifier.shadow(3.dp, RoundedCornerShape(6.dp)).clip(RoundedCornerShape(6.dp)).background(C.Red)
            .padding(horizontal = if (large) 8.dp else 5.dp, vertical = if (large) 3.dp else 1.dp).semantics { contentDescription = "Banned" },
    )
}

/** The energy symbol: a white disc with the number in dark, as printed on the cards. */
@Composable
fun EnergySymbol(n: Int, size: Dp, modifier: Modifier = Modifier) {
    // White disc with a dark rim, as printed, so it reads on light surfaces too.
    Box(modifier.size(size).clip(CircleShape).background(Color(0xFF111111)).padding((size.value * 0.07f).dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
        Text("$n", color = Color(0xFF111111), fontWeight = FontWeight.Black, fontSize = (size.value * if (n > 9) 0.46f else 0.58f).sp, lineHeight = (size.value * 0.6f).sp)
    }
}

@Composable
fun RuneSymbol(domain: Domain?, size: Dp, modifier: Modifier = Modifier) {
    if (domain == null) Icon(RiftSymbols.Rainbow, "any rune", tint = Color.Unspecified, modifier = modifier.size(size))
    else Icon(RiftSymbols.rune(domain), "${domain.name.lowercase()} rune", tint = Color(domain.argb), modifier = modifier.size(size))
}

/** Rules text with the card's symbols drawn inline, keywords in bold and reminder text muted. */
@Composable
fun RulesTextView(text: String, modifier: Modifier = Modifier, fontSize: TextUnit = 15.sp) {
    val parts = remember(text) { RulesText.parse(text) }
    val symbols = LinkedHashMap<String, InlineTextContent>()
    val annotated: AnnotatedString = buildAnnotatedString {
        parts.forEachIndexed { i, p ->
            when (p) {
                is RulesText.Words -> withStyle(
                    when {
                        p.keyword -> SpanStyle(fontWeight = FontWeight.ExtraBold)
                        p.reminder -> SpanStyle(fontStyle = FontStyle.Italic, color = C.Muted)
                        else -> SpanStyle()
                    },
                ) { append(p.text) }
                else -> {
                    val id = "s$i"
                    appendInlineContent(id, "·")
                    symbols[id] = InlineTextContent(Placeholder(1.25.em, 1.15.em, PlaceholderVerticalAlign.TextCenter)) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            when (p) {
                                is RulesText.Energy -> EnergySymbol(p.amount, (fontSize.value * 1.05f).dp)
                                is RulesText.Rune -> RuneSymbol(p.domain, (fontSize.value * 1.1f).dp)
                                RulesText.Might -> Icon(RiftSymbols.Might, "might", tint = C.Ink, modifier = Modifier.size((fontSize.value * 1.1f).dp))
                                RulesText.Exhaust -> Icon(RiftSymbols.Exhaust, "exhaust", tint = C.Ink, modifier = Modifier.size((fontSize.value * 1.1f).dp))
                                is RulesText.Words -> Unit
                            }
                        }
                    }
                }
            }
        }
    }
    Text(annotated, inlineContent = symbols, color = C.Ink, fontSize = fontSize, lineHeight = (fontSize.value * 1.5f).sp, modifier = modifier)
}

private val typeLabel = mapOf("unit" to "Unit", "spell" to "Spell", "gear" to "Gear", "legend" to "Legend", "battlefield" to "Battlefield", "rune" to "Rune")

@Composable
fun CardsScreen(vm: MainViewModel, modifier: Modifier = Modifier, deckId: Long? = null) {
    val q by vm.cardSearch.collectAsState()
    val filtersOpen by vm.cardFiltersOpen.collectAsState()
    // Adding cards to a deck: the same library, limited to cards the deck may hold; tap adds a copy.
    val drafts by vm.deckDrafts.collectAsState()
    val allDecks by vm.decks.collectAsState()
    val deck = deckId?.let { id -> drafts[id] ?: allDecks.firstOrNull { it.id == id } }
    val deckDomains = deck?.let { DeckRules.domains(it) }.orEmpty()
    val all = remember(q, Cards.all) { Cards.search(q) }
    val results = if (deck == null) all else all.filter { DeckRules.allowed(deck, it) }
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
    fun update(f: (CardQuery) -> CardQuery) { vm.cardSearch.value = f(vm.cardSearch.value) }
    BackHandler(enabled = filtersOpen) { vm.cardFiltersOpen.value = false }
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

    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxSize().nestedScroll(scrollWatch).onGloballyPositioned { rootAt = it.positionInRoot() }) {
        val screenHeight = maxHeight
        val trayHeight = with(density) { trayBounds.height.toDp() }
        LazyVerticalGrid(
            columns = GridCells.Fixed(3), state = grid, modifier = Modifier.fillMaxSize().padding(bottom = if (deck != null) (trayHeight - 20.dp).coerceAtLeast(0.dp) else 0.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "header") {
                Column(Modifier.fullBleed(16.dp)) {
                    HeaderBlock(onBack = deck?.let { { vm.back() } }) { RiftTextField("Search cards", q.text, { t -> update { it.copy(text = t) } }) }
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Domain.entries.forEach { d ->
                                val on = d in q.domains
                                val usable = deck == null || d in deckDomains
                                Box(
                                    Modifier.weight(1f).height(38.dp).graphicsLayer { alpha = if (usable) 1f else 0.25f }.clip(RoundedCornerShape(12.dp))
                                        .background(if (on) Color(d.argb) else C.Card)
                                        .border(1.5.dp, if (on) Color(d.argb) else C.Line, RoundedCornerShape(12.dp))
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
                            q.stats.forEachIndexed { i, f ->
                                FilterToken(f.text, statIcon = f.stat) { update { it.copy(stats = it.stats.filterIndexed { j, _ -> j != i }) } }
                            }
                            if (q.rulesText.isNotBlank()) FilterToken("Text: “${q.rulesText.trim()}”") { update { it.copy(rulesText = "") } }
                            if (q.tagText.isNotBlank()) FilterToken("Tag: “${q.tagText.trim()}”") { update { it.copy(tagText = "") } }
                            q.tags.sorted().forEach { k -> FilterToken(k) { update { it.copy(tags = it.tags - k) } } }
                            q.keywords.sorted().forEach { k -> FilterToken(k) { update { it.copy(keywords = it.keywords - k) } } }
                            Text(
                                "+ Filters", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = C.Ink,
                                modifier = Modifier.clip(RoundedCornerShape(10.dp)).border(1.5.dp, C.Line, RoundedCornerShape(10.dp))
                                    .clickable { vm.cardFiltersOpen.value = true }.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${results.size} ${if (results.size == 1) "card" else "cards"}".uppercase(), style = Caps, color = C.Muted, modifier = Modifier.weight(1f))
                            SortMenu(q.sort) { s -> update { it.copy(sort = s) } }
                        }
                    }
                }
            }
            if (results.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }, key = "empty") {
                EmptyState("No cards", "Try fewer filters.", Modifier.fillMaxWidth())
            }
            items(results, key = { it.slug }, span = { GridItemSpan(if (it.landscape) maxLineSpan else 1) }) { c ->
                var at by remember { mutableStateOf<LayoutCoordinates?>(null) }
                Box(Modifier.onGloballyPositioned { at = it }.graphicsLayer { alpha = if (drag?.fromTray == false && drag?.card?.slug == c.slug) 0.4f else 1f }) {
                    CardImage(
                        c,
                        Modifier.shadow(2.dp, RoundedCornerShape(7.dp))
                            .let { m ->
                                if (deck == null) m.combinedClickable(onClick = { vm.push(Screen.CardDetail(c.slug)) }, onLongClick = { vm.push(Screen.CardDetail(c.slug)) })
                                // Adding to a deck: tap adds; long press lifts it to drag onto the tray.
                                else m.dragToTray(
                                    c.slug, toRoot = { p -> at?.localToRoot(p) ?: p },
                                    onTap = { addToDeck(c) }, onOpen = { drag = null; vm.push(Screen.CardDetail(c.slug)) },
                                    onLift = { p -> drag = TrayDrag(c, fromTray = false); dragAt = p }, onMove = { p -> dragAt = p },
                                    onDrop = { drop() },
                                )
                            }
                            .semantics { contentDescription = "Card ${c.name}" },
                    )
                    // Where the card is: n× main (accent), n S side (outlined), n M maybe (dashed grey).
                    Column(Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        CountBadge(deck?.count(c.slug) ?: 0)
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
                onChampion = { c -> vm.editDeck(deck.id) { DeckRules.changeChampion(it, c) } }, onOpen = { vm.push(Screen.CardDetail(it.slug)) },
                drag = drag, dropping = overTray, hoverBoard = overTab?.takeIf { it != board || drag?.fromTray == false },
                scrollTo = if (overTray) drag?.card else lastAdded,
                onDragStart = { d, p -> drag = d; dragAt = p }, onDragMove = { dragAt = it }, onDrop = { drop() },
                onBounds = { trayBounds = it }, onTabBounds = { b, r -> tabBounds[b] = r },
                maxHeight = screenHeight, modifier = Modifier.align(Alignment.BottomCenter),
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
                    "−1", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp,
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-8).dp).clip(RoundedCornerShape(10.dp)).background(C.Red).padding(horizontal = 8.dp, vertical = 2.dp)
                        .semantics { contentDescription = "Drop to take one out" },
                )
            }
        }
        AnimatedVisibility(
            barShown && headerGone, modifier = Modifier.align(Alignment.TopCenter),
            enter = slideInVertically(tween(220)) { -it }, exit = slideOutVertically(tween(180)) { -it },
        ) {
            Box(Modifier.shadow(10.dp)) {
                HeaderBlock(onBack = deck?.let { { vm.back() } }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RiftTextField("Search cards", q.text, { t -> update { it.copy(text = t) } }, Modifier.weight(1f))
                        Box(
                            Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.12f))
                                .clickable { vm.cardFiltersOpen.value = true }.semantics { contentDescription = "Filters" },
                            contentAlignment = Alignment.Center,
                        ) { Icon(RiftIcons.Sort, null, tint = Color.White, modifier = Modifier.size(22.dp)) }
                    }
                }
            }
        }
        if (filtersOpen) FilterSheet(q, results.size, ::update) { vm.cardFiltersOpen.value = false }
    }
}

@Composable
private fun StatIcon(stat: Stat, size: Dp) = when (stat) {
    Stat.ENERGY -> EnergySymbol(1, size)
    Stat.POWER -> Icon(RiftSymbols.Rainbow, null, tint = Color.Unspecified, modifier = Modifier.size(size))
    Stat.MIGHT -> Icon(RiftSymbols.Might, null, tint = C.Ink, modifier = Modifier.size(size))
}

/** A yellow, removable token for an active filter. */
@Composable
private fun FilterToken(text: String, statIcon: Stat? = null, onRemove: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(10.dp)).background(C.Accent).clickable(onClick = onRemove)
            .semantics(mergeDescendants = true) { contentDescription = "Remove $text" }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (statIcon != null) {
            when (statIcon) {
                Stat.MIGHT -> Icon(RiftSymbols.Might, null, tint = C.OnAccent, modifier = Modifier.size(16.dp))
                else -> StatIcon(statIcon, 16.dp)
            }
        }
        Text(text, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = C.OnAccent)
        Text("×", fontWeight = FontWeight.Black, fontSize = 14.sp, color = C.OnAccent.copy(alpha = 0.55f))
    }
}

@Composable
private fun SortMenu(sort: CardSort, onSort: (CardSort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Text("Sort: ${sort.label} ▾".uppercase(), style = Caps, color = C.Muted, modifier = Modifier.clickable { open = true }.padding(4.dp))
        DropdownMenu(open, { open = false }) {
            CardSort.entries.forEach { s -> DropdownMenuItem(text = { Text(s.label) }, onClick = { open = false; onSort(s) }) }
        }
    }
}

/** A compact dropdown field (Scryfall-style): shows [label], opens [items] below it. */
@Composable
private fun <T> DropField(label: @Composable () -> Unit, description: String, items: List<T>, item: @Composable (T) -> Unit, onPick: (T) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(
            Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(10.dp)).background(C.Card)
                .border(if (open) 2.dp else 1.5.dp, if (open) C.Ink else C.Line, RoundedCornerShape(10.dp))
                .clickable { open = true }.semantics { contentDescription = description }.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.weight(1f)) { label() }
            Text("▾", color = C.Muted, fontSize = 12.sp)
        }
        DropdownMenu(open, { open = false }) {
            items.forEach { t -> DropdownMenuItem(text = { item(t) }, onClick = { open = false; onPick(t) }) }
        }
    }
}

/** The filter sheet: stats rows (stat, comparison, value) and a multi-select keyword field. */
@Composable
private fun FilterSheet(q: CardQuery, count: Int, update: ((CardQuery) -> CardQuery) -> Unit, onClose: () -> Unit) {
    BoxWithConstraints(
        // Tapping the dimmed area closes the sheet (a plain tap catcher, so the sheet's own
        // controls keep their separate accessibility nodes).
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).pointerInput(Unit) { detectTapGestures { onClose() } },
    ) {
        // Drag the handle (or the title row) to make the sheet taller or shorter; far down closes it.
        val maxH = maxHeight - 24.dp
        var height by remember { mutableStateOf(minOf(560.dp, maxH)) }
        val density = LocalDensity.current
        val drag = Modifier.pointerInput(maxH) {
            detectVerticalDragGestures(onDragEnd = { if (height < 220.dp) onClose() }) { change, dy ->
                change.consume()
                height = (height - with(density) { dy.toDp() }).coerceIn(140.dp, maxH)
            }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(height)
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(C.Paper)
                // Taps inside the sheet stay in it (they don't close it); doesn't merge its contents.
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp),
        ) {
            Box(
                Modifier.fillMaxWidth().then(drag).semantics { contentDescription = "Resize filters" }.padding(vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(40.dp, 5.dp).clip(RoundedCornerShape(3.dp)).background(C.Line)) }
            Row(Modifier.then(drag).padding(top = 4.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Filters", fontWeight = FontWeight.Black, fontSize = 20.sp, color = C.Ink, modifier = Modifier.weight(1f))
                Text("Clear all", fontWeight = FontWeight.Bold, color = C.Muted, modifier = Modifier.clickable { update { it.copy(stats = emptyList(), keywords = emptySet(), tags = emptySet(), tagText = "", rulesText = "") } }.padding(4.dp))
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Stats", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = C.Ink, modifier = Modifier.padding(top = 6.dp))
                q.stats.forEachIndexed { i, f ->
                    fun set(nf: StatFilter) = update { it.copy(stats = it.stats.toMutableList().also { l -> l[i] = nf }) }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        DropField(
                            { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { StatIcon(f.stat, 18.dp); Text(f.stat.label, fontWeight = FontWeight.ExtraBold, color = C.Ink) } },
                            "Stat ${i + 1}", Stat.entries,
                            { s -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { StatIcon(s, 18.dp); Text(s.label) } },
                            { set(f.copy(stat = it)) }, Modifier.weight(1f),
                        )
                        DropField(
                            { Text(f.compare.symbol, fontWeight = FontWeight.Black, fontSize = 18.sp, color = C.Ink) },
                            "Comparison ${i + 1}", Compare.entries,
                            { c -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Text(c.symbol, fontWeight = FontWeight.Black, modifier = Modifier.width(16.dp)); Text(c.label) } },
                            { set(f.copy(compare = it)) }, Modifier.width(64.dp),
                        )
                        DropField(
                            { Text("${f.value}", fontWeight = FontWeight.Black, fontSize = 16.sp, color = C.Ink) },
                            "Value ${i + 1}", (0..12).toList(), { v -> Text("$v") }, { set(f.copy(value = it)) }, Modifier.width(58.dp),
                        )
                        Text("×", fontWeight = FontWeight.Black, fontSize = 18.sp, color = C.Muted,
                            modifier = Modifier.clickable { update { it.copy(stats = it.stats.filterIndexed { j, _ -> j != i }) } }.semantics { contentDescription = "Remove stat ${i + 1}" }.padding(4.dp))
                    }
                }
                Text("+ Add stat", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = C.Ink,
                    modifier = Modifier.clickable { update { it.copy(stats = it.stats + StatFilter(Stat.ENERGY, Compare.LE, 3)) } }.padding(vertical = 6.dp))
                Text("Text", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = C.Ink, modifier = Modifier.padding(top = 6.dp))
                RiftTextField("Rules text, e.g. draw 2", q.rulesText, { t -> update { it.copy(rulesText = t) } })
                Text("Tags", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = C.Ink, modifier = Modifier.padding(top = 6.dp))
                MultiPicker(
                    "tag", remember(Cards.all) { Cards.tags }, q.tags,
                    typedText = q.tagText, onTyped = { t -> update { it.copy(tagText = t) } },
                ) { k -> update { it.copy(tags = if (k in it.tags) it.tags - k else it.tags + k) } }
                Text("Keywords", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = C.Ink, modifier = Modifier.padding(top = 6.dp))
                MultiPicker("keyword", remember(Cards.all) { Cards.keywords }, q.keywords) { k -> update { it.copy(keywords = if (k in it.keywords) it.keywords - k else it.keywords + k) } }
            }
            Box(Modifier.padding(top = 12.dp)) { BigButton("SHOW $count CARDS", C.Solid, C.OnSolid, onClick = onClose) }
        }
    }
}

/**
 * Multi-select from a list (keywords, tags): picked ones as tokens in the field, a list with checkboxes
 * and counts that typing narrows. [what] names it ("keyword") for the field and accessibility.
 */
@Composable
private fun MultiPicker(
    what: String, all: List<Pair<String, Int>>, selected: Set<String>,
    /** When given, the typed text is part of the search (tags) instead of only narrowing the list. */
    typedText: String? = null, onTyped: (String) -> Unit = {},
    onToggle: (String) -> Unit,
) {
    var localTyped by remember { mutableStateOf("") }
    val typed = typedText ?: localTyped
    fun setTyped(t: String) { if (typedText != null) onTyped(t) else localTyped = t }
    var open by remember { mutableStateOf(false) }
    val title = what.replaceFirstChar { it.uppercase() }
    FlowRow(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.Card)
            .border(if (open) 2.dp else 1.5.dp, if (open) C.Ink else C.Line, RoundedCornerShape(14.dp))
            .clickable { open = !open }.padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        selected.sorted().forEach { k ->
            Text("$k  ×", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = C.OnSolid,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(C.Solid).clickable { onToggle(k) }.padding(horizontal = 8.dp, vertical = 5.dp))
        }
        BasicTextField(
            typed, { setTyped(it); open = true }, singleLine = true,
            textStyle = TextStyle(color = C.Ink, fontSize = 15.sp),
            cursorBrush = SolidColor(C.Ink),
            modifier = Modifier.widthIn(min = 120.dp).padding(vertical = 5.dp, horizontal = 4.dp)
                .onFocusChanged { if (it.isFocused) open = true }.semantics { contentDescription = "Add $what" },
            decorationBox = { inner -> Box { if (typed.isEmpty()) Text("Add $what", color = C.Muted, fontSize = 15.sp); inner() } },
        )
    }
    if (open) {
        val shown = all.filter { typed.isBlank() || it.first.contains(typed.trim(), ignoreCase = true) }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.Card).border(1.5.dp, C.Line, RoundedCornerShape(14.dp)).padding(vertical = 4.dp)) {
            shown.take(40).forEach { (k, n) ->
                val on = k in selected
                Row(
                    Modifier.fillMaxWidth().clickable { onToggle(k); setTyped("") }.semantics(mergeDescendants = true) { contentDescription = "$title $k" + if (on) " on" else "" }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        Modifier.size(18.dp).clip(RoundedCornerShape(5.dp)).background(if (on) C.Solid else Color.Transparent).border(1.5.dp, if (on) C.Solid else C.Line, RoundedCornerShape(5.dp)),
                        contentAlignment = Alignment.Center,
                    ) { if (on) Text("✓", color = C.OnSolid, fontSize = 12.sp, fontWeight = FontWeight.Black) }
                    Text(k, fontWeight = if (on) FontWeight.ExtraBold else FontWeight.Normal, fontSize = 15.sp, color = C.Ink, modifier = Modifier.weight(1f))
                    Text("$n", color = C.Muted, fontSize = 12.sp)
                }
            }
            if (shown.size > 40) Text("${shown.size - 40} more: keep typing", color = C.Muted, fontSize = 13.sp, modifier = Modifier.padding(12.dp))
            if (shown.isEmpty()) Text("No $what like “$typed”", color = C.Muted, modifier = Modifier.padding(12.dp))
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
fun CardDetailScreen(vm: MainViewModel, slug: String) {
    val card = Cards.bySlug(slug) ?: return
    // The printing on show: tapping one in the carousel swaps it in place (same page).
    var shown by remember(slug) { mutableStateOf(card.printings.firstOrNull()) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().background(C.Black).statusBarsPadding().padding(bottom = 20.dp)) {
            IconButton(onClick = { vm.back() }, modifier = Modifier.padding(start = 8.dp, top = 4.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
            }
            CardImage(
                card, showBanned = false, printing = shown, modifier = Modifier.align(Alignment.Center).padding(start = 28.dp, end = 28.dp, top = 52.dp).fillMaxWidth().widthIn(max = if (card.landscape) 520.dp else 420.dp)
                    .shadow(16.dp, RoundedCornerShape(12.dp)),
                corner = 12.dp,
            )
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column {
                if (card.banned) BannedTag(Modifier.padding(bottom = 6.dp), large = true)
                Text(card.name, fontWeight = FontWeight.Black, fontSize = 26.sp, color = C.Ink)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    card.domainList.forEach { Box(Modifier.size(10.dp).clip(CircleShape).background(Color(it.argb))) }
                    val kind = (if (card.isChampion) "Champion " + typeLabel[card.type].orEmpty().lowercase() else typeLabel[card.type].orEmpty())
                    Text(listOf(kind, card.tags.take(2).joinToString(", ")).filter { it.isNotBlank() }.joinToString(" · "), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
            if (card.energy != null || card.might != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                Text("$it", fontWeight = FontWeight.Black, fontSize = 20.sp, color = C.Ink)
                                Icon(RiftSymbols.Might, "might", tint = C.Ink, modifier = Modifier.padding(start = 3.dp).size(20.dp))
                            }
                        } ?: Dash()
                    }
                }
            }
            if (card.text.isNotBlank()) {
                RulesTextView(card.text, Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.Card).padding(14.dp))
            }
            if (card.keywords.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    card.keywords.forEach { k ->
                        Text(k, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = C.Ink, modifier = Modifier.clip(RoundedCornerShape(10.dp)).border(1.5.dp, C.Line, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 5.dp))
                    }
                }
            }
            val p = shown
            CardPriceRow(card, p)
            Text(
                (if (p == null) listOfNotNull(card.set, card.code, card.rarity?.replaceFirstChar { it.uppercase() }, card.artist)
                else listOfNotNull(p.set, p.code, p.rarity?.replaceFirstChar { it.uppercase() }, p.artist)).joinToString(" · "),
                color = C.Muted, fontSize = 13.sp,
            )
        }
        if (card.printings.size > 1) {
            Text("PRINTINGS", style = Caps, color = C.Muted, modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 8.dp))
            PrintingCarousel(card, selected = shown, onPick = { shown = it })
        }
        Spacer(Modifier.height(24.dp))
    }
}

/**
 * The printing's Cardmarket price, quiet (no box, smaller than the rules text), with Cardmarket's mark
 * as the way to its product page (or a search for the card when there's no exact page).
 */
@Composable
private fun CardPriceRow(card: Card, printing: Printing?) {
    val price = Prices.of(card, printing) ?: return
    val uri = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val id = (printing ?: card.printings.firstOrNull())?.id
    // The printing's exact product page (looked up when tapped), else a Cardmarket search for the card.
    fun open() = scope.launch {
        val link = id?.let { withContext(Dispatchers.IO) { CardUpdates.cardmarketLink(it) } }
            ?: ("https://www.cardmarket.com/en/Riftbound/Products/Search?searchString=" + URLEncoder.encode(card.name, "UTF-8"))
        runCatching { uri.openUri(link) }
    }
    Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(Prices.format(price.eur), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = C.Ink, modifier = Modifier.semantics { contentDescription = "Price ${Prices.format(price.eur)}" })
        Spacer(Modifier.weight(1f))
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(Color.White).border(1.dp, C.Line, CircleShape)
                .clickable { open() }.semantics { contentDescription = "Cardmarket" },
            contentAlignment = Alignment.Center,
        ) { Icon(RiftIcons.Cardmarket, null, tint = RiftIcons.CardmarketBlue, modifier = Modifier.size(20.dp)) }
    }
}

/** Every printing of [card] side by side; [selected] is outlined in the accent (with a ✓ when [check]). */
@Composable
fun PrintingCarousel(card: Card, selected: Printing?, check: Boolean = false, width: Dp = 96.dp, onPick: (Printing) -> Unit) {
    LazyRow(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = if (check) 14.dp else 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(card.printings, key = { it.imageId }) { p ->
            val on = p.imageId == (selected ?: card.printings.first()).imageId
            // The chosen one stands out: outlined, full size; with [check], the others step back and a check sits
            // on its bottom edge (owner: the old ✓ in a corner looked dated).
            val t by animateFloatAsState(if (on) 1f else 0f, tween(220), label = "printing")
            val pop by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.5f, stiffness = 600f), label = "check")
            val shape = RoundedCornerShape(8.dp)
            Box(
                Modifier.width(width).clickable { onPick(p) }.semantics { contentDescription = "Printing ${p.code}" + if (on) ", on" else "" }
                    .graphicsLayer { if (check) { val k = 0.92f + 0.08f * t; scaleX = k; scaleY = k; alpha = 0.5f + 0.5f * t } },
            ) {
                CardImage(
                    card, Modifier.fillMaxWidth().shadow(2.dp + 6.dp * t, shape).border(2.5.dp, C.Accent.copy(alpha = t), shape),
                    corner = 8.dp, showBanned = false, printing = p,
                )
                if (check && pop > 0.01f) Box(
                    Modifier.align(Alignment.BottomCenter).offset(y = 12.dp).graphicsLayer { scaleX = pop; scaleY = pop }
                        .size(26.dp).clip(CircleShape).background(C.Paper).padding(2.5.dp).clip(CircleShape).background(C.Accent),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Check, null, tint = C.OnAccent, modifier = Modifier.size(15.dp)) }
            }
        }
    }
}

@Composable
private fun Stat(label: String, modifier: Modifier, value: @Composable () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(C.Card).padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = C.Muted, fontSize = 12.sp)
        Box(Modifier.height(28.dp), contentAlignment = Alignment.CenterStart) { value() }
    }
}

@Composable
private fun Dash() = Text("–", fontWeight = FontWeight.Black, fontSize = 20.sp, color = C.Muted)
