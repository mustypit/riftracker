package io.github.mustypit.rifttracker.ui

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.togetherWith
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.draw.drawBehind
import android.content.ClipData
import java.util.Locale
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.material.icons.filled.Add
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.Image
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboard
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mustypit.rifttracker.game.Board
import io.github.mustypit.rifttracker.game.Card
import io.github.mustypit.rifttracker.game.DeckCodeFormat
import io.github.mustypit.rifttracker.game.DeckCodes
import io.github.mustypit.rifttracker.game.Cards
import io.github.mustypit.rifttracker.game.Deck
import io.github.mustypit.rifttracker.game.Printing
import io.github.mustypit.rifttracker.game.Prices
import io.github.mustypit.rifttracker.game.DeckRules
import io.github.mustypit.rifttracker.game.Domain
import io.github.mustypit.rifttracker.game.Legends
import kotlin.math.roundToInt
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ripple
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import io.github.mustypit.rifttracker.game.Match
import io.github.mustypit.rifttracker.game.Outcome
import io.github.mustypit.rifttracker.stats.Stats

/** The legend's art (cropped, from assets/legends), by the legend card's champion. */
@Composable
private fun legendArt(deck: Deck) = DeckRules.legendOf(deck)?.let { DeckRules.championTag(it) }?.let { tag ->
    val context = LocalContext.current
    remember(tag, LocalCardData.current) { LegendArt.get(context, Legends.idOf(tag)) }
}

@Composable
private fun DomainIcons(domains: List<Domain>, size: Dp = 16.dp) = Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
    domains.forEach { RuneSymbol(it, size) }
}

// The list of decks

@Composable
fun DecksScreen(vm: MainViewModel, modifier: Modifier = Modifier) {
    val decks by vm.decks.collectAsState()
    val drafts by vm.deckDrafts.collectAsState()
    var pasting by rememberSaveable { mutableStateOf(false) }
    val shown = decks.map { drafts[it.id] ?: it }
    val history by vm.history.collectAsState()
    Box(modifier.fillMaxSize()) {
        // Two decks across with the phone on its side.
        LazyVerticalGrid(GridCells.Fixed(if (isSideways()) 2 else 1), Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            item(span = { GridItemSpan(maxLineSpan) }) { HeaderBlock { Text("Decks", color = C.OnHeader, fontWeight = FontWeight.Bold, fontSize = 30.sp) } }
            items(shown, key = { it.id }) { d ->
                val ms = remember(history, d.id) { Stats.deckMatches(history, d.id) }
                DeckRow(d, ms) { vm.push(Screen.DeckDetail(d.id)) }
            }
            item {
                Text(
                    "+ New deck", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = C.Ink, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(C.Track).clickable { vm.push(Screen.NewDeck) }.padding(18.dp),
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    "Import", fontWeight = FontWeight.Medium, fontSize = 14.sp, color = C.Muted, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clickable { pasting = true }.padding(16.dp),
                )
            }
        }
        if (pasting) PasteOverlay(onClose = { pasting = false }) { deck -> pasting = false; vm.createDeck(deck, replaceTop = false) }
    }
}

@Composable
private fun DeckRow(d: Deck, matches: List<Match>, onClick: () -> Unit) {
    val problem = remember(d, LocalCardData.current) { DeckRules.problems(d).firstOrNull() }
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).semantics(mergeDescendants = true) { contentDescription = "Deck ${d.name}" }.padding(horizontal = 16.dp)) {
        Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendAvatar(DeckRules.legendOf(d)?.let { DeckRules.championTag(it) }.orEmpty(), 72.dp, corner = 14.dp)
            Column(Modifier.weight(1f)) {
                Text(d.name, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = C.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 3.dp)) {
                    DomainIcons(DeckRules.domains(d), 15.dp)
                    Text("${d.mainSize} · ${d.runeCount} · ${d.battlefields.size}", color = C.Muted, fontSize = 14.sp)
                }
            }
            // Record and form when it's been played; an unfinished/illegal deck also shows its label.
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (matches.isNotEmpty()) {
                    val rec = Stats.record(matches)
                    Text(rec.line, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = C.Ink)
                    if (problem == null) {
                        Text(Stats.rateOrHint(rec), fontSize = 12.sp, color = C.Muted)
                        FormDots(Stats.form(matches))
                    }
                }
                if (problem != null) Text(problem, color = C.Bad, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
    }
}

@Composable
private fun FormDots(form: List<Outcome>, modifier: Modifier = Modifier) = Row(modifier, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
    form.reversed().forEach { o -> Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(C.outcome(o))) }
}

/** The deck's results (Stats tab): record, going first/second, by opponent legend. */
@Composable
private fun DeckRecord(matches: List<Match>) {
    if (matches.isEmpty()) return
    val legend = matches.first().myLegend
    val detail = remember(matches) { Stats.legendDetail(matches, legend, latestCount = 3) }
    val rec = detail.record
    Column(Modifier.fillMaxWidth().block(14.dp).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(rec.line, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = C.Ink, modifier = Modifier.semantics { contentDescription = "Deck record ${rec.line}" })
            Text("  " + listOfNotNull(rec.winRate?.takeIf { rec.total >= Stats.MIN_MATCHES_FOR_RATE }?.let { Stats.percent(it) }, "${rec.total} ${if (rec.total == 1) "match" else "matches"}").joinToString(" · "), color = C.Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 5.dp))
        }
        Row(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            if (rec.wins > 0) Box(Modifier.weight(rec.wins.toFloat()).fillMaxHeight().background(C.Green))
            if (rec.draws > 0) Box(Modifier.weight(rec.draws.toFloat()).fillMaxHeight().background(C.DrawGrey))
            if (rec.losses > 0) Box(Modifier.weight(rec.losses.toFloat()).fillMaxHeight().background(C.Red))
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(
            "Going first" to Stats.percent(detail.goingFirst.winRate),
            "Going second" to Stats.percent(detail.goingSecond.winRate),
        ).forEach { (label, v) ->
            Column(Modifier.weight(1f).block(12.dp).padding(horizontal = 10.dp, vertical = 8.dp)) {
                Text(label, color = C.Muted, fontSize = 11.sp)
                Text(v, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = C.Ink)
            }
        }
    }
    if (detail.against.isNotEmpty()) {
        Text("By opponent", style = Label, color = C.Muted, modifier = Modifier.padding(top = 4.dp))
        detail.against.take(4).forEach { a ->
            Row(Modifier.fillMaxWidth().block(12.dp).padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendAvatar(a.legend, 30.dp)
                Text(if (a.legend.isBlank()) "No legend" else a.legend, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = C.Ink, modifier = Modifier.weight(1f).padding(start = 10.dp))
                Text(a.record.line, fontWeight = FontWeight.Bold, color = C.Ink)
            }
        }
    }
}

// New deck: legend, then the chosen champion

@Composable
fun NewDeckScreen(vm: MainViewModel) {
    var legendSlug by rememberSaveable { mutableStateOf<String?>(null) }
    var championSlug by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val legend = legendSlug?.let(Cards::bySlug)
    val legends = remember(Cards.all, query) {
        DeckRules.legends.filter { l -> query.isBlank() || l.name.contains(query.trim(), true) || l.tags.any { it.contains(query.trim(), true) } }
    }
    // From the champions, back returns to the legends.
    fun toLegends() { legendSlug = null; championSlug = null }
    OnBack(enabled = legend != null) { toLegends() }
    Column(Modifier.fillMaxSize()) {
    HeaderBlock(onBack = { if (legend != null) toLegends() else vm.back() }) {
        val title = @Composable { Text("New deck", color = C.OnHeader, fontWeight = FontWeight.Bold, fontSize = 30.sp) }
        val search = @Composable { m: Modifier -> if (legend == null) RiftTextField("Search legends", query, { query = it }, m) }
        if (isSideways()) Row(verticalAlignment = Alignment.CenterVertically) { title(); search(Modifier.weight(1f).padding(start = 20.dp)) }
        else { title(); search(Modifier.padding(top = 8.dp)) }
    }
    LazyVerticalGrid(
        columns = if (isSideways()) GridCells.Adaptive(112.dp) else GridCells.Fixed(3), modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (legend == null) {
            item(span = { GridItemSpan(maxLineSpan) }) { Text("Legend", style = Label, color = C.Muted, modifier = Modifier.padding(top = 8.dp)) }
            items(legends, key = { it.slug }) { l ->
                CardImage(l, Modifier.shadow(2.dp, RoundedCornerShape(7.dp)).clickable { legendSlug = l.slug; championSlug = DeckRules.champions(l).singleOrNull()?.slug }
                    .semantics { contentDescription = "Legend ${l.name}" })
            }
        } else {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    Modifier.padding(top = 12.dp).fillMaxWidth().block(14.dp).padding(start = 10.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CardImage(legend, Modifier.width(46.dp), corner = 5.dp, showBanned = false)
                    Column(Modifier.weight(1f)) {
                        Text(legend.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = C.Ink)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            DomainIcons(legend.domainList, 14.dp)
                            Text(DeckRules.championTag(legend).orEmpty(), color = C.Muted, fontSize = 12.sp)
                        }
                    }
                    Text("Change", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = C.Ink,
                        modifier = Modifier.clip(RoundedCornerShape(9.dp)).border(1.5.dp, C.Line, RoundedCornerShape(9.dp)).clickable { toLegends() }.padding(horizontal = 10.dp, vertical = 5.dp))
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) { Text("Chosen champion", style = Label, color = C.Muted, modifier = Modifier.padding(top = 8.dp)) }
            items(DeckRules.champions(legend), key = { it.slug }) { c ->
                val on = c.slug == championSlug
                CardImage(
                    c, Modifier.then(if (on) Modifier.border(3.dp, C.Solid, RoundedCornerShape(10.dp)).padding(5.dp) else Modifier)
                        .clickable { championSlug = c.slug }.semantics { contentDescription = "Champion ${c.name}" + if (on) " on" else "" },
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                val champion = championSlug?.let(Cards::bySlug)
                Box(Modifier.padding(top = 12.dp)) {
                    BigButton("Start building", if (champion != null) C.Solid else C.Track, if (champion != null) C.OnSolid else C.Muted) {
                        if (champion != null) vm.createDeck(DeckRules.newDeck(legend, champion))
                    }
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { NavRoom() }
    }
}
}

// A deck

/** How the main deck is shown: rows or card pictures (Piltover Archive-style buttons). */
enum class DeckView { List, Grid }
enum class DeckGroup(val label: String) { Type("Type"), Cost("Cost"), None("None") }
enum class DeckSort(val label: String) { Energy("Energy"), Name("Name") }
private enum class DeckTab(val label: String) { Deck("Deck"), Stats("Stats"), Matches("Matches") }

/**
 * A deck (owner-approved Piltover Archive-style layout): header with domain and legality chips,
 * tabs Deck · Stats · Matches. The Deck tab: List / Grid (+ Stacked in Grid) and a group-and-sort
 * menu, then Legend · Main deck · Battlefields · Runes · Sideboard · Maybe · Stats. A round + adds cards.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun DeckScreen(vm: MainViewModel, id: Long) {
    val drafts by vm.deckDrafts.collectAsState()
    val decks by vm.decks.collectAsState()
    val deck = drafts[id] ?: decks.firstOrNull { it.id == id } ?: return
    val view by vm.deckView.collectAsState()
    val group by vm.deckGroup.collectAsState()
    val sort by vm.deckSort.collectAsState()
    val stacked by vm.deckStacked.collectAsState()
    val history by vm.history.collectAsState()
    val matches = remember(history, id) { Stats.deckMatches(history, id) }
    // Kept per deck, so coming back from a card page finds the same tab and scroll position.
    var tab by remember(id) { vm.kept(Screen.DeckDetail(id), "tab") { mutableStateOf(DeckTab.Deck) } }
    val scroll = remember(id) { vm.kept(Screen.DeckDetail(id), "scroll") { ScrollState(0) } }
    var renaming by rememberSaveable { mutableStateOf(false) }
    var importing by rememberSaveable { mutableStateOf(false) }
    var pickingField by rememberSaveable { mutableStateOf<Int?>(null) }
    var moving by rememberSaveable { mutableStateOf<Pair<String, Board>?>(null) }
    // The list row that's open for editing (board + section + slug), if any.
    var openRow by rememberSaveable { mutableStateOf<String?>(null) }
    fun edit(f: (Deck) -> Deck) = vm.editDeck(id, f)

    val sideways = isSideways()
    val header: @Composable (Modifier) -> Unit = { m ->
        DeckHeader(deck, m, onBack = { vm.back() }, onRename = { renaming = true }, onDuplicate = { vm.duplicateDeck(id) }, onArts = { vm.push(Screen.DeckArts(id)) }, onImport = { importing = true }, onSample = { vm.openSampleHand(id) }, onDelete = { vm.deleteDeck(id) })
    }
    val toolbar: @Composable () -> Unit = { DeckToolbar(view, stacked, group, sort, vm.deckView::value::set, vm.deckStacked::value::set, vm.deckGroup::value::set, vm.deckSort::value::set) }
    val page: @Composable () -> Unit = {
        AnimatedContent(tab, contentAlignment = Alignment.TopStart, transitionSpec = { tabSlide() }, label = "deck tab") { t ->
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (t) {
                DeckTab.Deck -> {
                    if (!sideways) toolbar()
                    if (deck.main.size <= 1) EmptyState("Add cards", "Tap +.", Modifier.fillMaxWidth())
                    val flight by vm.cardFlight.collectAsState()
                    // Another view, group or order: the cards and sections glide from their old places to their new ones.
                    SharedTransitionLayout {
                        AnimatedContent(
                            DeckLook(view, stacked, group, sort), label = "deck view", contentAlignment = Alignment.TopStart,
                            transitionSpec = { fadeIn(tween(180, 60)) togetherWith fadeOut(tween(140)) using SizeTransform(clip = false) { _, _ -> tween(Motion.GLIDE_MS, easing = MotionEase) } },
                        ) { look ->
                            DeckCards(
                                deck, look, flight, openRow, onOpenRow = { openRow = it }, onOpen = vm::openCard, edit = ::edit,
                                onMove = { slug, board -> moving = slug to board }, onField = { pickingField = it },
                                glide = { key, i ->
                                    Modifier.sharedBounds(
                                        rememberSharedContentState(key), this@AnimatedContent, enter = fadeIn(tween(120)), exit = fadeOut(tween(220)),
                                        boundsTransform = { _, _ -> tween(Motion.GLIDE_MS, (i * 5).coerceAtMost(90), MotionEase) },
                                    )
                                },
                            )
                        }
                    }
                    SectionHead("Stats")
                    DeckStats(deck, ::edit)
                }
                DeckTab.Stats -> {
                    DeckValue(deck)
                    if (matches.isEmpty()) EmptyState("No matches yet", "Pick this deck when you start a match.", Modifier.fillMaxWidth()) else DeckRecord(matches)
                }
                DeckTab.Matches -> if (matches.isEmpty()) EmptyState("No matches yet", "Pick this deck when you start a match.", Modifier.fillMaxWidth()) else {
                    Column(Modifier.fullBleed(16.dp)) {
                        matches.forEachIndexed { i, m -> MatchRow(m, onClick = { vm.push(Screen.MatchDetail(m.id)) }, showMyLegend = false, line = i > 0) }
                    }
                }
            }
        }
        }
    }
    Box(Modifier.fillMaxSize()) {
        // On its side: the deck, its tabs and views stay on the left; the cards scroll beside them.
        if (sideways) Row(Modifier.fillMaxSize()) {
            Column(Modifier.width(SIDE_PANE).fillMaxHeight()) {
                header(Modifier.weight(1f))
                DeckTabs(tab, matchCount = matches.size) { tab = it }
                if (tab == DeckTab.Deck) Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) { toolbar() }
            }
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(scroll).navigationBarsPadding().padding(bottom = 96.dp)) { page() }
        } else Column(Modifier.fillMaxSize().verticalScroll(scroll).navigationBarsPadding().padding(bottom = 96.dp)) {
            header(Modifier.height(216.dp))
            DeckTabs(tab, matchCount = matches.size) { tab = it }
            page()
        }
        // Add cards: a round button in the corner.
        val source = remember { MutableInteractionSource() }
        Box(
            Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp).size(58.dp).squishWhenPressed(source).shadow(8.dp, CircleShape).clip(CircleShape).background(C.Solid)
                .clickable(interactionSource = source, indication = ripple()) { vm.push(Screen.DeckAddCards(id)) }
                .semantics { contentDescription = "Add cards" },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Default.Add, null, tint = C.OnSolid, modifier = Modifier.size(28.dp)) }
        Sheet(pickingField) { i ->
            BattlefieldPicker(
                "Battlefield ${i + 1}", deck.battlefields, deck.battlefields.getOrNull(i),
                onPick = { name ->
                    edit { d ->
                        val list = d.battlefields.toMutableList()
                        if (name == null) { if (i < list.size) list.removeAt(i) } else if (i < list.size) list[i] = name else list += name
                        d.copy(battlefields = list)
                    }
                    pickingField = null
                },
                onClose = { pickingField = null },
            )
        }
        // A newer version from a deck site replaces this one (same deck, name and maybeboard kept).
        if (importing) PasteOverlay(button = "Replace deck", onClose = { importing = false }) { d -> importing = false; edit { DeckRules.replaceWith(it, d) } }
        if (renaming) RenameOverlay(deck.name, onClose = { renaming = false }) { n -> edit { it.copy(name = n) }; renaming = false }
        moving?.let { (slug, from) ->
            val c = Cards.bySlug(slug)
            if (c == null || deck.count(from, slug) == 0) moving = null
            else MoveSheet(deck, c, from, onMove = { to, all -> edit { DeckRules.move(it, c, from, to, all) }; moving = null },
                onOpen = { moving = null; vm.openCard(slug) }, onClose = { moving = null })
        }
    }
}

/** How the deck's cards are shown. */
private data class DeckLook(val view: DeckView, val stacked: Boolean, val group: DeckGroup, val sort: DeckSort)

/**
 * The deck from its legend to the maybeboard, as [look] says. [glide] marks a piece (its key and how many come before it)
 * that goes from its place in one look to its place in the next.
 */
@Composable
private fun DeckCards(
    deck: Deck, look: DeckLook, flight: CardFlight?, openRow: String?, onOpenRow: (String?) -> Unit, onOpen: (String, CardFlight?) -> Unit,
    edit: ((Deck) -> Deck) -> Unit, onMove: (String, Board) -> Unit, onField: (Int) -> Unit, glide: @Composable (String, Int) -> Modifier,
) {
    val grid = look.view == DeckView.Grid
    @Composable fun cards(list: List<Pair<Card, Int>>, board: Board, section: String, before: Int = 0) {
        val chosen = section == CHAMPION
        // Maybe cards are faded, in every view (and so don't glide: that happens over the page, solid).
        val still = board == Board.MAYBE
        val piece: @Composable (Card, Int, Int) -> Modifier = { c, copy, i -> if (still) Modifier else glide("${board.name}/$chosen/${c.slug}/$copy", before + i) }
        if (grid) Column(
            Modifier.graphicsLayer { alpha = if (still) 0.7f else 1f },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) { CardGrid(list, look.stacked, chosen, "deck/${board.name}/$chosen", flight, onOpen, piece, deck::printingOf) }
        else list.forEachIndexed { i, (c, n) ->
            val k = "${board.name}/$section/${c.slug}"
            key(k) {
                CardRow(
                    deck, c, n, board, chosen, expanded = openRow == k, onToggle = { onOpenRow(if (openRow == k) null else k) },
                    onOpen = { onOpen(c.slug, null) }, onAdd = { edit { DeckRules.add(it, board, c) } }, onRemove = { edit { DeckRules.remove(it, board, c) } },
                    onMove = { onMove(c.slug, board) }, art = piece(c, 0, i),
                )
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DeckRules.legendOf(deck)?.let { legend ->
            SectionHead("Legend")
            val piece: @Composable (Card, Int, Int) -> Modifier = { _, _, _ -> glide("legend", 0) }
            if (grid) CardGrid(listOf(legend to 1), stacked = true, chosen = false, from = "deck/legend", flight, onOpen, piece, art = deck::printingOf)
            else LegendRow(legend, deck.printingOf(legend), glide("legend", 0)) { onOpen(legend.slug, null) }
        }
        SectionHead("Main deck", deck.mainSize, DeckRules.MAIN_SIZE, description = "Main ${deck.mainSize} of ${DeckRules.MAIN_SIZE}")
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            var before = 1
            sections(deck, look.group, look.sort).forEach { (name, list) ->
                SubHead(name, list.sumOf { it.second })
                cards(list, Board.MAIN, name, before)
                before += list.size
            }
        }
        Column(glide("fields", 18), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val fields = deck.battlefields.distinctBy { it.lowercase() }.size
            SectionHead("Battlefields", fields, DeckRules.BATTLEFIELDS, description = "Fields $fields of ${DeckRules.BATTLEFIELDS}")
            FieldSlots(deck, onField)
        }
        Column(glide("runes", 18), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHead("Runes", deck.runeCount, DeckRules.RUNES, description = "Runes ${deck.runeCount} of ${DeckRules.RUNES}")
            RuneSplit(deck, edit)
        }
        // The sideboard after battlefields and runes (owner: right under the main deck it read as more main deck).
        val side = DeckRules.entries(deck, Board.SIDE)
        if (side.isNotEmpty()) {
            SectionHead("Sideboard", deck.sideSize, DeckRules.SIDEBOARD, exact = false, description = "Side ${deck.sideSize} of ${DeckRules.SIDEBOARD}")
            cards(side, Board.SIDE, "side", 18)
        }
        val maybe = DeckRules.entries(deck, Board.MAYBE)
        if (maybe.isNotEmpty()) {
            SectionHead("Maybeboard", deck.maybeSize)
            cards(maybe, Board.MAYBE, "maybe")
        }
    }
}

/** Deck · Stats · Matches, with counts. An underline glides to the open tab. */
@Composable
private fun DeckTabs(tab: DeckTab, matchCount: Int, onTab: (DeckTab) -> Unit) {
    val density = LocalDensity.current
    // Each tab's label: left edge and width in px, within the row.
    val spans = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }
    val pos by animateFloatAsState(tab.ordinal.toFloat(), spring(dampingRatio = 0.85f, stiffness = 420f), label = "tab underline")
    fun edge(right: Boolean): Float {
        val lo = pos.toInt().coerceIn(0, DeckTab.entries.size - 1); val hi = (lo + 1).coerceAtMost(DeckTab.entries.size - 1)
        fun at(k: Int) = spans[k]?.let { if (right) it.first + it.second else it.first } ?: 0f
        return at(lo) + (at(hi) - at(lo)) * (pos - lo)
    }
    Column {
        Box(Modifier.padding(horizontal = 16.dp)) {
            if (spans.size == DeckTab.entries.size) {
                val l = edge(false); val r = edge(true)
                Box(
                    Modifier.align(Alignment.BottomStart).offset { IntOffset(l.roundToInt(), 0) }
                        .size(with(density) { (r - l).toDp() }, 2.dp).background(C.Solid),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                DeckTab.entries.forEach { t ->
                    val on = t == tab
                    val ink by animateColorAsState(if (on) C.Ink else C.Muted, tween(200), label = "tab ink")
                    Row(
                        Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onTab(t) }
                            .semantics(mergeDescendants = true) { contentDescription = "${t.label} tab" + if (on) ", on" else "" }
                            .padding(vertical = 12.dp)
                            .onGloballyPositioned { spans[t.ordinal] = it.positionInParent().x to it.size.width.toFloat() },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(t.label, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = ink)
                        val n = if (t == DeckTab.Matches) matchCount else 0
                        if (n > 0) Text(
                            "$n", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = C.Ink,
                            modifier = Modifier.padding(start = 6.dp).clip(RoundedCornerShape(6.dp)).background(C.Track).padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
    }
}

/** List / Grid (one frame), Stacked (Grid only), and the group-and-sort menu. */
@Composable
private fun DeckToolbar(
    view: DeckView, stacked: Boolean, group: DeckGroup, sort: DeckSort,
    onView: (DeckView) -> Unit, onStacked: (Boolean) -> Unit, onGroup: (DeckGroup) -> Unit, onSort: (DeckSort) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.clip(RoundedCornerShape(12.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(12.dp)).padding(3.dp)) {
            ViewButton(RiftIcons.ViewList, "List view", view == DeckView.List) { onView(DeckView.List) }
            ViewButton(RiftIcons.ViewGrid, "Grid view", view == DeckView.Grid) { onView(DeckView.Grid) }
        }
        AnimatedVisibility(view == DeckView.Grid, enter = fadeIn() + scaleIn(initialScale = 0.8f), exit = fadeOut() + scaleOut(targetScale = 0.8f)) {
            Box(Modifier.clip(RoundedCornerShape(12.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(12.dp)).padding(3.dp)) {
                ViewButton(RiftIcons.ViewStacked, "Stacked", stacked) { onStacked(!stacked) }
            }
        }
        Spacer(Modifier.weight(1f))
        GroupSortMenu(group, sort, onGroup, onSort)
    }
}

@Composable
private fun ViewButton(icon: ImageVector, label: String, on: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(if (on) C.Track else C.Track.copy(alpha = 0f), tween(180), label = "view button")
    Box(
        Modifier.size(width = 42.dp, height = 36.dp).clip(RoundedCornerShape(9.dp)).background(bg).clickable(onClick = onClick)
            .semantics { contentDescription = label + if (on) ", on" else "" },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = if (on) C.Ink else C.Muted, modifier = Modifier.size(20.dp)) }
}

/** A button the size of the view buttons ("≡ Type"); it opens group and sort as two rows of chips. */
@Composable
private fun GroupSortMenu(group: DeckGroup, sort: DeckSort, onGroup: (DeckGroup) -> Unit, onSort: (DeckSort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val frame = RoundedCornerShape(12.dp)
    Box {
        Row(
            Modifier.clip(frame).background(C.Card).border(1.dp, if (open) C.Ink else C.Line, frame)
                .clickable { open = true }.semantics(mergeDescendants = true) { contentDescription = "Group and sort" }
                .padding(3.dp).height(36.dp).padding(start = 9.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(RiftIcons.Sort, null, tint = C.Muted, modifier = Modifier.size(20.dp))
            Text(if (group == DeckGroup.None) sort.label else group.label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = C.Ink)
        }
        PickerMenu(open, { open = false }) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Group", style = Label.copy(fontSize = 13.sp), color = C.Muted)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DeckGroup.entries.forEach { g -> MenuChip(g.label, g == group) { open = false; onGroup(g) } }
                }
                Text("Sort", style = Label.copy(fontSize = 13.sp), color = C.Muted, modifier = Modifier.padding(top = 4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DeckSort.entries.forEach { o -> MenuChip(o.label, o == sort) { open = false; onSort(o) } }
                }
            }
        }
    }
}

@Composable
private fun MenuChip(label: String, on: Boolean, onClick: () -> Unit) = Text(
    label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = if (on) C.OnSolid else C.Ink,
    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(if (on) C.Solid else C.Track).clickable(onClick = onClick)
        .semantics { contentDescription = label + if (on) ", on" else "" }.padding(horizontal = 14.dp, vertical = 8.dp),
)

/** "Main deck 40/40": the count green when complete (or within the limit), red when not. */
@Composable
private fun SectionHead(title: String, n: Int? = null, full: Int? = null, exact: Boolean = true, description: String? = null) {
    Row(
        Modifier.padding(top = 12.dp).then(if (description != null) Modifier.semantics(mergeDescendants = true) { contentDescription = description } else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = C.Ink)
        if (n != null) {
            val ok = full == null || (if (exact) n == full else n <= full)
            val color = when { full == null -> C.Muted; !ok -> C.Bad; exact -> C.Good; else -> C.Muted }
            RollingNumber(n, Modifier.padding(start = 8.dp)) { Text("$it", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = color) }
            if (full != null) Text("/$full", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = color)
        }
    }
}

@Composable
private fun SubHead(name: String, n: Int) =
    Text("$name · $n", style = Label, color = C.Muted, modifier = Modifier.padding(top = 4.dp))

private const val CHAMPION = "Champion"
private val typeOrder = listOf(CHAMPION, "Units", "Spells", "Gear", "Other")

/**
 * The main deck cut into sections by [group], each sorted by [sort]. The chosen champion is one copy
 * in its own section first; its other copies are ordinary cards in the deck.
 */
private fun sections(deck: Deck, group: DeckGroup, sort: DeckSort): List<Pair<String, List<Pair<Card, Int>>>> {
    val order = when (sort) {
        DeckSort.Energy -> compareBy<Pair<Card, Int>>({ it.first.energy ?: 99 }, { it.first.name })
        DeckSort.Name -> compareBy { it.first.name }
    }
    val champion = deck.champion?.let(Cards::bySlug)?.takeIf { deck.count(it.slug) > 0 }
    val entries = DeckRules.entries(deck).mapNotNull { (c, n) -> if (c == champion) (if (n > 1) c to n - 1 else null) else c to n }.sortedWith(order)
    val rest = when (group) {
        DeckGroup.None -> listOf("Main deck" to entries)
        DeckGroup.Cost -> entries.groupBy { it.first.energy?.coerceAtMost(7) ?: -1 }.toSortedMap()
            .map { (k, v) -> (if (k < 0) "No cost" else if (k == 7) "7+ energy" else "$k energy") to v }
        DeckGroup.Type -> entries.groupBy {
            when (it.first.type) { "unit" -> "Units"; "spell" -> "Spells"; "gear" -> "Gear"; else -> "Other" }
        }.toList().sortedBy { typeOrder.indexOf(it.first) }
    }
    return (listOfNotNull(champion?.let { CHAMPION to listOf(it to 1) }) + rest).filter { it.second.isNotEmpty() }
}

/** Card pictures, three across (more with the phone on its side). Every copy is its own card unless [stacked] (then one with its count). */
@Composable
private fun CardGrid(
    list: List<Pair<Card, Int>>, stacked: Boolean, chosen: Boolean, from: String, flight: CardFlight?, onOpen: (String, CardFlight?) -> Unit,
    piece: @Composable (Card, Int, Int) -> Modifier, art: (Card) -> Printing? = { null },
) {
    // Each card with its count, or one tile per copy (the copy's number tells them apart).
    val tiles = if (stacked) list.map { (c, n) -> Triple(c, n, 0) } else list.flatMap { (c, n) -> List(n) { Triple(c, 1, it) } }
    val across = if (isSideways()) ((LocalConfiguration.current.screenWidthDp - SIDE_PANE.value) / 112).toInt().coerceAtLeast(3) else 3
    tiles.chunked(across).forEachIndexed { row, rowCards ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            rowCards.forEachIndexed { i, (c, n, copy) ->
                key(c.slug, copy) {
                    val spot = rememberCardSpot(c.slug, "$from/${c.slug}/$copy")
                    Box(Modifier.weight(1f).then(piece(c, copy, row * across + i))) {
                        CardImage(
                            c, Modifier.fillMaxWidth()
                                .then(if (chosen) Modifier.border(2.dp, C.Solid, RoundedCornerShape(10.dp)).padding(4.dp) else Modifier)
                                .then(spot.modifier(flight))
                                .shadow(2.dp, RoundedCornerShape(7.dp)).clickable { onOpen(c.slug, spot.flight()) }.semantics { contentDescription = "Deck card ${c.name}" },
                            printing = art(c),
                        )
                        if (stacked) CopyBadge(n, Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp), large = true)
                    }
                }
            }
            repeat(across - rowCards.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun LegendRow(legend: Card, printing: Printing?, art: Modifier, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(12.dp))
            .clickable(onClick = onOpen).padding(start = 46.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(art) { CardArtThumb(legend, printing = printing) }
        Text(DeckRules.championTag(legend)?.let { "$it, ${legend.name}" } ?: legend.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = C.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * A card row: cost, artwork, name, tag, ×count (nothing for one copy). Tapping it opens −/+, Move
 * and the card page underneath; the row stays clean otherwise.
 */
@Composable
private fun CardRow(
    deck: Deck, c: Card, n: Int, board: Board, chosen: Boolean, expanded: Boolean,
    onToggle: () -> Unit, onOpen: () -> Unit, onAdd: () -> Unit, onRemove: () -> Unit, onMove: () -> Unit, art: Modifier,
) {
    val maybe = board == Board.MAYBE
    val where = if (board == Board.MAIN) "" else " ${board.label.lowercase()}"
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .then(if (maybe) Modifier else Modifier.background(if (expanded) C.Track else C.Card))
            .border(if (chosen) 1.5.dp else 1.dp, if (chosen) C.Solid else C.Line, shape)
            .graphicsLayer { alpha = if (maybe) 0.7f else 1f },
    ) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onToggle).semantics(mergeDescendants = true) { contentDescription = "${c.name}$where $n" }
                .padding(start = 8.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            // Cost on the left: the energy, with the power under it.
            Column(Modifier.width(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                c.energy?.let { EnergySymbol(it, 24.dp) }
                val p = c.power ?: 0
                if (p > 0) Row { val ds = c.domainList.ifEmpty { listOf<Domain?>(null) }; repeat(p) { i -> RuneSymbol(ds[i % ds.size], 11.dp) } }
            }
            Box(art) { CardArtThumb(c, printing = deck.printingOf(c)) }
            Text(c.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = C.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            val tag = when {
                c.banned -> null
                chosen -> "Chosen"
                DeckRules.isSignature(c) -> "Signature"
                !maybe && !DeckRules.allowed(deck, c) -> "Off-domain"
                else -> null
            }
            if (c.banned) BannedTag()
            else if (tag != null) Text(
                tag, fontWeight = FontWeight.SemiBold, fontSize = 11.sp,
                color = when (tag) { "Chosen" -> C.OnSolid; "Off-domain" -> C.Bad; else -> C.Ink },
                modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(when (tag) { "Chosen" -> C.Solid; "Off-domain" -> C.Red.copy(alpha = 0.18f); else -> C.Line })
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
            // The count on the right, as a solid pill; nothing for one copy.
            Box(Modifier.widthIn(min = 30.dp), contentAlignment = Alignment.CenterEnd) {
                if (n > 1) RollingNumber(n, Modifier.clip(RoundedCornerShape(8.dp)).background(if (expanded) C.Card else C.Track).padding(horizontal = 7.dp, vertical = 3.dp)) {
                    Text("×$it", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = C.Ink)
                }
            }
        }
        AnimatedVisibility(expanded) {
            Row(
                Modifier.padding(start = 45.dp, end = 10.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val canAdd = DeckRules.canAdd(deck, board, c)
                Row(Modifier.clip(RoundedCornerShape(10.dp)).background(C.Card), verticalAlignment = Alignment.CenterVertically) {
                    Text("−", color = C.Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.clickable(onClick = onRemove).semantics { contentDescription = "Remove ${c.name}$where" }.padding(horizontal = 12.dp, vertical = 5.dp))
                    RollingNumber(n) { Text("$it", color = C.Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                    Text("+", color = if (canAdd) C.Ink else C.Line, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                        modifier = Modifier.clickable(enabled = canAdd, onClick = onAdd).semantics { contentDescription = "Add ${c.name}$where" }.padding(horizontal = 12.dp, vertical = 5.dp))
                }
                RowChip("⇄ Move", "Move ${c.name}$where", onMove)
                RowChip("Card", "Open ${c.name}", onOpen)
            }
        }
    }
}

@Composable
private fun RowChip(text: String, description: String, onClick: () -> Unit) = Text(
    text, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = C.Ink,
    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(C.Card).clickable(onClick = onClick)
        .semantics { contentDescription = description }.padding(horizontal = 11.dp, vertical = 6.dp),
)

/** ⇄ on a row: one copy or all of them to another board. */
@Composable
private fun MoveSheet(deck: Deck, c: Card, from: Board, onMove: (Board, Boolean) -> Unit, onOpen: () -> Unit, onClose: () -> Unit) {
    OnBack(onBack = onClose)
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).pointerInput(Unit) { detectTapGestures { onClose() } }) {
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)).background(C.Card)
                .pointerInput(Unit) { detectTapGestures { } }.navigationBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(40.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(C.Line))
            Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CardThumb(c, 44.dp)
                Column {
                    Text(c.name, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = C.Ink)
                    Text("${deck.count(from, c.slug)} in ${from.label.lowercase()}", color = C.Muted, fontSize = 13.sp)
                }
            }
            Board.entries.filter { it != from }.forEach { to ->
                // Into main/side from the maybeboard, the copy limit applies.
                val possible = from != Board.MAYBE || to == Board.MAYBE || DeckRules.canAdd(deck, to, c)
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("To ${when (to) { Board.MAIN -> "main deck"; Board.SIDE -> "sideboard"; Board.MAYBE -> "maybeboard" }}", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = if (possible) C.Ink else C.Muted, modifier = Modifier.weight(1f))
                    listOf(false, true).forEach { all ->
                        Text(if (all) "All" else "1", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = if (possible) C.Ink else C.Muted,
                            modifier = Modifier.padding(start = 6.dp).clip(RoundedCornerShape(9.dp)).background(C.Track)
                                .clickable(enabled = possible) { onMove(to, all) }
                                .semantics { contentDescription = "Move ${if (all) "all" else "one"} to ${to.label.lowercase()}" }
                                .padding(horizontal = 14.dp, vertical = 6.dp))
                    }
                }
            }
            Text("Card page", color = C.Muted, fontSize = 15.sp, modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(vertical = 10.dp))
        }
    }
}

@Composable
private fun DeckHeader(deck: Deck, modifier: Modifier, onBack: () -> Unit, onRename: () -> Unit, onDuplicate: () -> Unit, onArts: () -> Unit, onImport: () -> Unit, onSample: () -> Unit, onDelete: () -> Unit) {
    val art = legendArt(deck)
    val legend = DeckRules.legendOf(deck)
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    // The clock sits on the art (on its side it has a strip of its own).
    if (!isSideways()) StatusIcons.Wish(white = true)
    Box(modifier.fillMaxWidth()) {
        art?.let { Image(it, null, contentScale = ContentScale.Crop, alignment = BiasAlignment(0f, -0.5f), modifier = Modifier.matchParentSize()) }
        Box(Modifier.matchParentSize().drawBehind {
            drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.3f), Color.Transparent), endY = 48.dp.toPx()))
            drawRect(fadeTo(C.Paper, size.height * 0.11f, size.height * 0.76f))
        })
        Row(Modifier.statusBarsPadding().fillMaxWidth().padding(horizontal = 12.dp)) {
            RoundOnArt(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack)
            Spacer(Modifier.weight(1f))
            Box {
                RoundOnArt(Icons.Default.MoreVert, "Deck options") { menu = true }
                if (menu) DarkMenu({ menu = false }, below = 44.dp) {
                    MenuRow(Icons.Default.Edit, "Rename") { menu = false; onRename() }
                    MenuRow(Icons.Default.ContentCopy, "Duplicate") { menu = false; onDuplicate() }
                    MenuRow(Icons.Default.Palette, "Card arts") { menu = false; onArts() }
                    MenuRow(Icons.Default.Download, "Import") { menu = false; onImport() }
                    MenuRow(RiftIcons.SampleHand, "Sample hand") { menu = false; onSample() }
                    MenuDivider()
                    MenuRow(Icons.Default.Delete, "Delete deck", C.Red) { menu = false; confirmDelete = true }
                }
            }
        }
        Column(Modifier.align(Alignment.BottomStart).padding(start = 16.dp, end = 16.dp, bottom = 10.dp)) {
            Text(deck.name, color = C.Ink, fontWeight = FontWeight.Bold, fontSize = 26.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            // Domain chips, then "✓ Legal" or what's wrong, like Piltover Archive.
            val problem = remember(deck, LocalCardData.current) { DeckRules.problems(deck).firstOrNull() }
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                legend?.domainList.orEmpty().forEach { d ->
                    HeaderChip(d.name.lowercase().replaceFirstChar { it.uppercase() }, C.Ink) { RuneSymbol(d, 15.dp) }
                }
                if (problem == null) HeaderChip("✓ Legal", C.Good)
                else HeaderChip(problem, C.Bad)
            }
        }
    }
    if (confirmDelete) Prompt("Delete this deck?", onCancel = { confirmDelete = false }) {
        BigButton("Delete", C.outcomeBadge(Outcome.LOSS), Color.White) { confirmDelete = false; onDelete() }
    }
}

/** From nothing at [from] to all of [color] at [to]: one eased curve, so no band shows (owner: a clean transition). */
private fun fadeTo(color: Color, from: Float, to: Float): Brush {
    val steps = 20
    return Brush.verticalGradient(
        *Array(steps + 1) { i -> val t = i / steps.toFloat(); t to color.copy(alpha = t * t * t * (t * (6 * t - 15) + 10)) }, startY = from, endY = to,
    )
}

/** A round button on the art: dark and slightly see-through, so it reads on any picture. */
@Composable
private fun RoundOnArt(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(C.Black.copy(alpha = 0.55f)).clickable(onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(23.dp)) }
}

@Composable
private fun HeaderChip(text: String, ink: Color, icon: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.height(28.dp).clip(RoundedCornerShape(8.dp)).background(C.Paper).border(1.dp, C.Line, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        icon?.invoke()
        Text(text, color = ink, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

@Composable
private fun EnergyCurve(deck: Deck, height: Dp = 64.dp, showAverage: Boolean = false) {
    val curve = DeckRules.energyCurve(deck)
    val max = (curve.maxOrNull() ?: 0).coerceAtLeast(1)
    Column(Modifier.fillMaxWidth().block(14.dp).padding(horizontal = 12.dp, vertical = 10.dp)) {
        if (showAverage) Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Energy", style = Label, color = C.Muted, modifier = Modifier.weight(1f))
            Text("avg ", style = Label, color = C.Muted)
            val avg by animateFloatAsState(DeckRules.averageEnergy(deck).toFloat(), tween(400), label = "avg")
            Text("%.1f".format(Locale.ENGLISH, avg), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = C.Ink)
        }
        Row(Modifier.fillMaxWidth().height(height).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
            curve.forEachIndexed { i, n ->
                // Bars grow and shrink as cards come and go; the count sits on top of each.
                val f by animateFloatAsState(n.toFloat() / max, spring(dampingRatio = 0.7f, stiffness = 300f), label = "bar")
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        if (n > 0) Text("$n", color = C.Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 3.dp))
                        Box(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                            if (f > 0.005f) Box(Modifier.fillMaxWidth().fillMaxHeight(f.coerceIn(0f, 1f)).align(Alignment.BottomCenter).clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)).background(C.Accent))
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
                    Text(if (i == 7) "7+" else "$i", color = C.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

/** "×3" on a card in the deck's grid and stacks: white on translucent black, nothing for a single copy. */
@Composable
private fun CopyBadge(n: Int, modifier: Modifier = Modifier, large: Boolean = false) {
    if (n > 1) Text(
        "×$n", color = Color.White, fontWeight = FontWeight.Bold, fontSize = if (large) 11.sp else 9.sp, lineHeight = if (large) 13.sp else 11.sp,
        modifier = modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.72f))
            .padding(horizontal = if (large) 7.dp else 5.dp, vertical = if (large) 2.dp else 1.dp)
            .semantics { contentDescription = "$n copies" },
    )
}

/** 12 runes as one bar: + on a side takes one from the other; the divider can be dragged. Animated. */
@Composable
private fun RuneSplit(deck: Deck, edit: ((Deck) -> Deck) -> Unit) {
    val ds = DeckRules.domains(deck)
    if (ds.size < 2) return
    val (a, b) = ds
    val na = deck.runesOf(a); val nb = deck.runesOf(b)
    val split by animateFloatAsState(na / DeckRules.RUNES.toFloat(), spring(dampingRatio = 0.6f, stiffness = 400f), label = "rune split")
    Column(Modifier.fillMaxWidth().block(14.dp).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RuneSymbol(a, 24.dp)
            RollingNumber(na, Modifier.padding(start = 6.dp).semantics(mergeDescendants = true) { contentDescription = "${a.name.lowercase()} runes $na" }) {
                Text("$it", fontWeight = FontWeight.Bold, fontSize = 24.sp, color = C.Ink)
            }
            Spacer(Modifier.weight(1f))
            RollingNumber(nb, Modifier.padding(end = 6.dp).semantics(mergeDescendants = true) { contentDescription = "${b.name.lowercase()} runes $nb" }) {
                Text("$it", fontWeight = FontWeight.Bold, fontSize = 24.sp, color = C.Ink)
            }
            RuneSymbol(b, 24.dp)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PlusButton("More ${a.name.lowercase()} runes") { edit { DeckRules.addRune(it, a) } }
            BoxWithConstraints(Modifier.weight(1f).height(30.dp)) {
                val w = constraints.maxWidth.toFloat()
                val density = LocalDensity.current
                fun setAt(x: Float) = edit { DeckRules.setRunes(it, (x / w * DeckRules.RUNES).roundToInt()) }
                Row(
                    Modifier.fillMaxWidth().height(20.dp).align(Alignment.Center).clip(RoundedCornerShape(10.dp))
                        .pointerInput(w) { detectTapGestures { setAt(it.x) } }
                        .pointerInput(w) { detectHorizontalDragGestures { ch, _ -> ch.consume(); setAt(ch.position.x) } },
                ) {
                    if (split > 0.001f) Box(Modifier.weight(split).fillMaxHeight().background(Color(a.argb)))
                    if (split < 0.999f) Box(Modifier.weight(1f - split).fillMaxHeight().background(Color(b.argb)))
                }
                val x = with(density) { (w * split).toDp() }
                Box(Modifier.offset(x = x - 3.dp).size(6.dp, 30.dp).clip(RoundedCornerShape(3.dp)).background(Color.White))
            }
            PlusButton("More ${b.name.lowercase()} runes") { edit { DeckRules.addRune(it, b) } }
        }
    }
}

@Composable
private fun PlusButton(description: String, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Text("+", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = C.Ink, textAlign = TextAlign.Center,
        modifier = Modifier.width(44.dp).squishWhenPressed(source).clip(RoundedCornerShape(10.dp)).background(C.Track)
            .clickable(interactionSource = source, indication = ripple(), onClick = onClick).semantics { contentDescription = description }.padding(vertical = 4.dp))
}

/** Battlefields with their picture and what they do. */
@Composable
private fun FieldSlots(deck: Deck, onPick: (Int) -> Unit) {
    deck.battlefields.forEachIndexed { i, name -> BattlefieldCard(name) { onPick(i) } }
    if (deck.battlefields.size < DeckRules.BATTLEFIELDS) {
        Text("+ Battlefield", fontWeight = FontWeight.SemiBold, color = C.Muted, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(1.5.dp, C.Line, RoundedCornerShape(12.dp)).clickable { onPick(deck.battlefields.size) }.padding(20.dp))
    }
}

@Composable
private fun DeckStats(deck: Deck, edit: ((Deck) -> Deck) -> Unit) {
    EnergyCurve(deck, 140.dp, showAverage = true)
    val ds = DeckRules.domains(deck)
    if (ds.size == 2) {
        val p = DeckRules.powerByDomain(deck)
        val pa = (p[ds[0]] ?: 0.0).roundToInt(); val pb = (p[ds[1]] ?: 0.0).roundToInt()
        val share by animateFloatAsState(if (pa + pb == 0) 0.5f else pa / (pa + pb).toFloat(), tween(400), label = "power")
        Column(Modifier.fillMaxWidth().block(14.dp).padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row {
                Text("Power", style = Label, color = C.Muted, modifier = Modifier.weight(1f))
                Text("${pa + pb}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = C.Ink)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RuneSymbol(ds[0], 20.dp)
                Text("$pa", fontWeight = FontWeight.Bold, color = C.Ink)
                Row(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(C.Track), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (pa + pb > 0 && share > 0.001f) Box(Modifier.weight(share).fillMaxHeight().background(Color(ds[0].argb)))
                    if (pa + pb > 0 && share < 0.999f) Box(Modifier.weight(1f - share).fillMaxHeight().background(Color(ds[1].argb)))
                }
                Text("$pb", fontWeight = FontWeight.Bold, color = C.Ink)
                RuneSymbol(ds[1], 20.dp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Runes ${deck.runesOf(ds[0])} · ${deck.runesOf(ds[1])}", color = C.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text("Match", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = C.Ink,
                    modifier = Modifier.clip(RoundedCornerShape(9.dp)).border(1.5.dp, C.Line, RoundedCornerShape(9.dp)).clickable { edit { DeckRules.matchRunes(it) } }.padding(horizontal = 12.dp, vertical = 5.dp))
            }
        }
    }
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf<String?>(null) }
    val code = remember(deck, LocalCardData.current) { runCatching { DeckCodes.fromDeck(deck) }.getOrNull() }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOfNotNull(("Copy deck code" to code).takeIf { code != null }, "Copy as text" to DeckRules.toText(deck)).forEach { (label, value) ->
            Text(if (copied == label) "Copied" else label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = C.Ink, textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).border(1.5.dp, C.Line, RoundedCornerShape(12.dp))
                    .clickable { val text = value!!; scope.launch { clipboard.setClipEntry(ClipData.newPlainText(label, text).toClipEntry()) }; copied = label }.padding(12.dp))
        }
    }
}

/** Full-screen overlays (not dialogs: Robolectric's text-field quirk). */
@Composable
private fun Overlay(title: String, onClose: () -> Unit, content: @Composable () -> Unit) {
    OnBack(onBack = onClose)
    StatusIcons.Wish(white = C.dark)
    Column(Modifier.fillMaxSize().background(C.Paper).pointerInput(Unit) { detectTapGestures { } }) {
        HeaderBlock(onBack = onClose) { Text(title, color = C.OnHeader, fontWeight = FontWeight.Bold, fontSize = 26.sp) }
        // The button stays above the keyboard, or can be scrolled to.
        Column(Modifier.imePadding().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
    }
}

@Composable
private fun RenameOverlay(current: String, onClose: () -> Unit, onSave: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(current) }
    Overlay("Rename", onClose) {
        RiftTextField("Deck name", name, { name = it })
        BigButton("Save", C.Solid, C.OnSolid) { if (name.isNotBlank()) onSave(name.trim()) }
    }
}

@Composable
private fun PasteOverlay(button: String = "Import", onClose: () -> Unit, onImport: (Deck) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val parsed = remember(text) {
        when {
            text.isBlank() -> null
            // A deck code (Piltover Archive's format, used by most deck sites), else a card list.
            DeckCodeFormat.looksLikeCode(text) -> runCatching { DeckCodes.toDeck(text.trim(), "Imported deck") }.getOrElse { null to listOf(text.trim()) }
            else -> DeckRules.fromText(text, "Imported deck")
        }
    }
    Overlay("Import", onClose) {
        OutlinedTextField(
            text, { text = it }, label = { Text("Deck code or list") }, minLines = 5, maxLines = 5,
            shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(),
        )
        parsed?.second?.takeIf { it.isNotEmpty() }?.let { Text("${it.size} not found", color = C.Muted, fontSize = 13.sp) }
        val deck = parsed?.first
        BigButton(button, if (deck != null) C.Solid else C.Track, if (deck != null) C.OnSolid else C.Muted) { if (deck != null) onImport(deck) }
    }
}

/**
 * Card arts (from the deck's menu, owner's pick): the deck's cards that have other printings, each
 * with its printings side by side; the deck's printing has a ✓, tapping another uses it in the deck.
 */
@Composable
fun DeckArtsScreen(vm: MainViewModel, id: Long) {
    val drafts by vm.deckDrafts.collectAsState()
    val decks by vm.decks.collectAsState()
    val deck = drafts[id] ?: decks.firstOrNull { it.id == id } ?: return
    val cards = remember(deck.legend, deck.main.keys, deck.side.keys, deck.maybe.keys, LocalCardData.current) {
        (listOf(deck.legend) + deck.main.keys + deck.side.keys + deck.maybe.keys).distinct()
            .mapNotNull(Cards::bySlug).filter { it.printings.size > 1 }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
        HeaderBlock(onBack = { vm.back() }) {
            Text("Card arts", color = C.OnHeader, fontWeight = FontWeight.Bold, fontSize = 30.sp)
            Text(deck.name, color = C.Muted, fontWeight = FontWeight.Medium, fontSize = 14.sp)
        }
        if (cards.isEmpty()) EmptyState("One art each", "", Modifier.fillMaxWidth())
        cards.forEach { c ->
            Text(c.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = C.Ink, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp))
            PrintingCarousel(c, selected = deck.printingOf(c), check = true) { p ->
                vm.editDeck(id) { d -> d.copy(arts = if (p == c.printings.first()) d.arts - c.slug else d.arts + (c.slug to p.code)) }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** Deck value on Cardmarket at the chosen arts: the total, the priciest cards, the rest behind "All cards". */
@Composable
private fun DeckValue(deck: Deck) {
    val value = remember(deck, Prices.byPrinting) { Prices.deckValue(deck) } ?: return
    val (total, rows) = value
    var all by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().block(14.dp).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Deck value", style = Label, color = C.Muted, modifier = Modifier.weight(1f))
            Icon(RiftIcons.Cardmarket, "Cardmarket", tint = C.Muted, modifier = Modifier.size(14.dp))
        }
        Text(Prices.format(total), fontWeight = FontWeight.Bold, fontSize = 30.sp, color = C.Ink, modifier = Modifier.padding(top = 2.dp, bottom = 6.dp).semantics { contentDescription = "Deck value ${Prices.format(total)}" })
        (if (all) rows else rows.take(4)).forEach { (c, n, p) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CardArtThumb(c, 44.dp, 30.dp, printing = deck.printingOf(c))
                Text(c.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = C.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (n > 1) Text("×$n", fontSize = 12.sp, color = C.Muted)
                Text(Prices.format(n * p.eur), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = C.Ink)
            }
        }
        if (rows.size > 4) Text(
            if (all) "Fewer" else "All cards", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = C.Ink, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { all = !all }.padding(vertical = 8.dp),
        )
    }
}
