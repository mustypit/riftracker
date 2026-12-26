package io.github.mustypit.rifttracker.ui

import androidx.compose.foundation.lazy.LazyItemScope
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.ColumnScope
import io.github.mustypit.rifttracker.stats.LegendSummary
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import io.github.mustypit.rifttracker.game.Battlefields
import io.github.mustypit.rifttracker.game.Game
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mustypit.rifttracker.game.GameRules
import io.github.mustypit.rifttracker.game.MatchRules
import io.github.mustypit.rifttracker.game.Outcome
import io.github.mustypit.rifttracker.game.PointKind
import io.github.mustypit.rifttracker.game.Side
import io.github.mustypit.rifttracker.game.formatDuration
import io.github.mustypit.rifttracker.stats.Period
import io.github.mustypit.rifttracker.stats.Record
import io.github.mustypit.rifttracker.stats.Stats
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayFmt = DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.ENGLISH)
private val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
private val dateTimeFmt = DateTimeFormatter.ofPattern("EEE, MMM d · HH:mm", Locale.ENGLISH)

/** The time zone screens group and print dates in (tests pin it). */
object Zone { var id: ZoneId = ZoneId.systemDefault() }

@Composable
private fun PeriodChips(vm: MainViewModel) {
    val period by vm.period.collectAsState()
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(Period.entries) { p -> Chip(p.label, p == period) { vm.period.value = p } }
    }
}

@Composable
fun MatchesScreen(vm: MainViewModel, modifier: Modifier = Modifier) {
    val all by vm.history.collectAsState()
    val period by vm.period.collectAsState()
    // A match saved at the table joins the list once the halves have parted, so it's seen arriving.
    val arriving by vm.justSaved.collectAsState()
    val matches = remember(all, period, arriving) { Stats.inPeriod(all.filter { it.id != arriving }, period, AppGraph.clock()) }
    val record = Stats.record(matches)
    val months = remember(matches) { Stats.group(matches, Zone.id) }
    var tab by rememberSaveable { mutableStateOf(MatchesTab.History) }
    val list = rememberLazyListState()
    LaunchedEffect(arriving) {
        if (arriving == null) return@LaunchedEffect
        tab = MatchesTab.History
        list.scrollToItem(0)
        delay(260)
        vm.showedSaved()
    }
    val entrance = rememberEntrance()

    val head: @Composable ColumnScope.() -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                RollingLine("${matches.size} ${if (matches.size == 1) "match" else "matches"}") { Text(it, color = C.OnHeader, fontWeight = FontWeight.Bold, fontSize = 30.sp) }
                if (matches.isNotEmpty()) RollingLine("${Stats.percent(record.winRate)} win rate · ${record.line}") { Text(it, style = Label, color = C.Muted) }
            }
            IconButton(onClick = { vm.push(Screen.LogMatch) }, modifier = Modifier.offset(x = 10.dp)) { Icon(Icons.Default.Add, "Log a match", tint = C.OnHeader) }
        }
    }
    val tabs: @Composable () -> Unit = { Segmented(MatchesTab.entries, tab, { it.label }, { tab = it }, Modifier.padding(horizontal = 16.dp)) }
    val body: LazyListScope.() -> Unit = {
        when (tab) {
            MatchesTab.History -> {
                if (matches.isEmpty()) item { EmptyState("No matches yet", "Finished matches show up here.", Modifier.fillMaxWidth()) }
                var row = 0
                months.forEach { month ->
                    val head = row++
                    item(key = "m${month.month}") {
                        Row(Modifier.glide(this).rise(entrance, head).padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(month.month.format(monthFmt), fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                            Text(month.record.line, style = Label, color = C.Muted)
                        }
                    }
                    month.sessions.forEach { s ->
                        val first = row
                        row += s.matches.size + 1
                        item(key = "s${s.matches.last().id}") {
                            Row(Modifier.glide(this).rise(entrance, first).padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(s.day.format(dayFmt), style = Label, color = C.Muted, modifier = Modifier.weight(1f))
                                Text(s.record.line, style = Label, color = C.Muted)
                            }
                        }
                        itemsIndexed(s.matches, key = { _, m -> m.id }) { i, m ->
                            Box(Modifier.glide(this).rise(entrance, first + 1 + i)) { MatchRow(m, onClick = { vm.push(Screen.MatchDetail(m.id)) }, line = i > 0) }
                        }
                    }
                }
            }
            MatchesTab.Legends -> {
                val mine = Stats.byMyLegend(matches)
                if (mine.isEmpty()) item { EmptyState("No legends yet", "Play a match to see stats.", Modifier.fillMaxWidth()) }
                items(mine, key = { "l" + it.legend }) { s -> LegendStatRow(s) { vm.push(Screen.LegendDetail(s.legend)) } }
            }
            MatchesTab.Against -> {
                val opp = Stats.byOppLegend(matches)
                if (opp.isEmpty()) item { EmptyState("Nothing yet", "Play a match to see stats.", Modifier.fillMaxWidth()) }
                items(opp, key = { "o" + it.legend }) { s -> LegendStatRow(s, vs = true) }
            }
            MatchesTab.Fields -> {
                // Counted per game: each game of a best-of-3 can use a different battlefield.
                val mine = Stats.byBattlefield(matches, Side.ME)
                val theirs = Stats.byBattlefield(matches, Side.OPP)
                if (mine.isEmpty() && theirs.isEmpty()) item { EmptyState("No battlefields yet", "Pick them before each game.", Modifier.fillMaxWidth()) }
                if (mine.isNotEmpty()) item { SectionLabel("Yours") }
                items(mine, key = { "bm" + it.legend }) { s -> BattlefieldStatRow(s.legend, s.record) }
                if (theirs.isNotEmpty()) item { SectionLabel("Against") }
                items(theirs, key = { "bo" + it.legend }) { s -> BattlefieldStatRow(s.legend, s.record) }
            }
        }
    }
    // On its side: the record, tabs and period stay on the left, the list scrolls beside them.
    if (isSideways()) Row(modifier.fillMaxSize()) {
        Column(Modifier.width(SIDE_PANE).fillMaxHeight()) {
            HeaderBlock(modifier = Modifier.weight(1f), pane = true, content = head)
            tabs()
            PeriodChips(vm)
        }
        LazyColumn(Modifier.weight(1f).fillMaxHeight(), list, contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp), content = body)
    } else LazyColumn(modifier.fillMaxSize(), list, contentPadding = PaddingValues(bottom = 16.dp)) {
        item { HeaderBlock(content = head) }
        item { tabs() }
        item { PeriodChips(vm) }
        body()
    }
}

@Composable
fun MatchDetailScreen(vm: MainViewModel, id: Long) {
    val all by vm.history.collectAsState()
    val m = all.firstOrNull { it.id == id } ?: return
    val r = MatchRules.result(m)
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    /** (game index, side) whose battlefield is being picked. */
    var editing by rememberSaveable { mutableStateOf<Pair<Int, Side>?>(null) }

    Box(Modifier.fillMaxSize()) {
    val rematch: @Composable () -> Unit = { BigButton("Rematch", C.Solid, C.OnSolid) { vm.rematch(m) } }
    val head: @Composable ColumnScope.() -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (m.abandoned) "Abandoned" else when (r) { Outcome.WIN -> "Victory"; Outcome.LOSS -> "Defeat"; Outcome.DRAW -> "Draw" }, fontWeight = FontWeight.SemiBold, fontSize = 16.sp,
                color = if (m.abandoned) C.Muted else when (r) { Outcome.WIN -> C.Good; Outcome.LOSS -> C.Bad; Outcome.DRAW -> C.Muted }, modifier = Modifier.weight(1f))
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Match options", tint = C.OnHeader) }
                if (menu) DarkMenu({ menu = false }) {
                    MenuRow(Icons.Default.Delete, "Delete match", C.Red) { menu = false; confirmDelete = true }
                }
            }
        }
        Text(MatchRules.scoreLine(m), fontWeight = FontWeight.Bold, fontSize = 48.sp, color = C.Ink)
        Text("${m.myLabel} vs ${m.opponentLabel}", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = C.Ink)
        m.deck?.let { d ->
            val decks by vm.decks.collectAsState()
            val live = decks.any { it.id == d.id }
            Row(
                Modifier.padding(vertical = 8.dp).clip(RoundedCornerShape(10.dp)).background(C.Track)
                    .clickable(enabled = live) { vm.push(Screen.DeckDetail(d.id)) }.padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp)
                    .semantics(mergeDescendants = true) { contentDescription = "Deck ${d.name}" },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LegendAvatar(m.myLegend, 22.dp)
                Text(d.name + if (live) " ›" else "", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = C.Ink)
            }
        }
        val time = Instant.ofEpochMilli(m.startedAt).atZone(Zone.id).format(dateTimeFmt)
        Text(listOfNotNull(m.format.label, time, if (m.logged) "logged" else "\u23F1 " + formatDuration(m.durationMs(m.startedAt))).joinToString(" · "), style = Label, color = C.Muted)
    }
    val games: LazyListScope.() -> Unit = {
        m.games.forEachIndexed { i, g ->
            item(key = "g$i") {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp).fillMaxWidth().block(14.dp).padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(12.dp).clip(CircleShape).background(g.outcome?.let(C::outcome) ?: C.Line))
                        Text("Game ${i + 1}", style = Label, modifier = Modifier.padding(start = 8.dp).weight(1f))
                        if (!m.logged) Text("${g.score(Side.ME)}–${g.score(Side.OPP)}", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                    val facts = listOfNotNull(
                        when (g.outcome) { Outcome.WIN -> "Won"; Outcome.LOSS -> "Lost"; Outcome.DRAW -> "Draw"; null -> null },
                        g.wentFirst?.let { if (it == Side.ME) "you went first" else "${m.opponentName} went first" },
                        if (m.logged) null else "\u23F1 " + formatDuration(g.durationMs(g.startedAt)),
                    )
                    Text(facts.joinToString(" · "), color = C.Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                    // Battlefields: shown when set; tap to set or change (also after the match).
                    if (Battlefields.all.isNotEmpty() || g.battlefields.isNotEmpty()) {
                        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GameBattlefield("You", g.battlefieldOf(Side.ME), Modifier.weight(1f)) { editing = i to Side.ME }
                            GameBattlefield(m.opponentName, g.battlefieldOf(Side.OPP), Modifier.weight(1f)) { editing = i to Side.OPP }
                        }
                    }
                    if (g.events.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        ScoreChart(g, m.opponentName)
                    }
                }
            }
        }
        // An abandoned match: the games it never got to.
        items(MatchRules.notPlayed(m)) { k ->
            Row(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .border(1.5.dp, C.Line, RoundedCornerShape(18.dp)).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(12.dp).border(1.5.dp, C.Line, CircleShape))
                Text("Game ${m.games.size + k + 1}", style = Label, color = C.Muted, modifier = Modifier.padding(start = 8.dp).weight(1f))
                Text("Not played", color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
    // On its side: the result and REMATCH on the left, the games beside them.
    if (isSideways()) Row(Modifier.fillMaxSize()) {
        HeaderBlock(onBack = { vm.back() }, modifier = Modifier.width(SIDE_PANE).fillMaxHeight(), pane = true) {
            head()
            Spacer(Modifier.weight(1f))
            rematch()
        }
        LazyColumn(Modifier.weight(1f).fillMaxHeight(), contentPadding = PaddingValues(bottom = 24.dp)) { games(); item { NavRoom() } }
    } else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { HeaderBlock(onBack = { vm.back() }, content = head) }
        games()
        item { Box(Modifier.padding(16.dp)) { rematch() } }
        item { NavRoom() }
    }
    editing?.let { (i, side) ->
        BattlefieldPicker(
            title = if (side == Side.ME) "Your battlefield" else "Their battlefield",
            recentNames = all.flatMap { mm -> mm.games.reversed().map { it.battlefieldOf(side) } },
            selected = m.games.getOrNull(i)?.battlefieldOf(side),
            onPick = { vm.setBattlefield(m.id, i, side, it); editing = null },
            onClose = { editing = null },
        )
    }
    }

    if (confirmDelete) {
        Prompt("Delete this match?", onCancel = { confirmDelete = false }) {
            BigButton("Delete", C.outcomeBadge(Outcome.LOSS), Color.White) { confirmDelete = false; vm.deleteMatch(m.id) }
        }
    }
}

/** One player's battlefield in a game card: art and name, or an "add" placeholder. */
@Composable
private fun GameBattlefield(who: String, name: String?, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clickable(onClick = onClick).semantics { contentDescription = "$who battlefield: ${name ?: "not set"}" }) {
        if (name != null) BattlefieldThumb(name, Modifier.fillMaxWidth().aspectRatio(2.4f))
        else Box(Modifier.fillMaxWidth().aspectRatio(2.4f).clip(RoundedCornerShape(10.dp)).background(C.Line), contentAlignment = Alignment.Center) {
            Text("+ battlefield", color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
        Text(who, style = Label.copy(fontSize = 13.sp), color = C.Muted, modifier = Modifier.padding(top = 4.dp))
        Text(name ?: "Not set", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (name == null) C.Muted else C.Ink)
    }
}

private fun kindIcon(kind: PointKind) = when (kind) {
    PointKind.CONQUER -> RiftIcons.Conquer
    PointKind.HOLD -> RiftIcons.Hold
    PointKind.ABILITY -> RiftIcons.Ability
    PointKind.CORRECTION -> RiftIcons.Minus
}

/**
 * The game, point by point: time on the left, your points in the left lane, the running score in
 * the middle on a line coloured by who's leading, their points in the right lane. A lead that
 * changes hands gets a yellow outline. Then each player's points by kind and a few facts.
 */
@Composable
private fun ScoreChart(g: Game, oppLabel: String) {
    val rows = GameRules.chart(g)
    val reveal = rowReveal(rows.size) // draws in row by row
    Column(Modifier.fillMaxWidth().semantics { contentDescription = "Score chart" }) {
        rows.forEachIndexed { i, r ->
            val lead = r.leader?.let(C::side) ?: C.Line
            val p = (reveal - i).coerceIn(0f, 1f)
            Row(
                Modifier.fillMaxWidth().height(38.dp).graphicsLayer { alpha = p; translationY = (1f - p) * -12f },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(formatDuration(r.event.atMs), color = C.Muted, fontSize = 11.sp, modifier = Modifier.width(40.dp))
                ChartLane(r.event.side == Side.ME, r.event.kind, C.Green, r.leader == Side.ME, Modifier.weight(1f))
                // Centre: the leader's line with the score on it.
                Box(Modifier.width(66.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Box(Modifier.width(4.dp).fillMaxHeight().background(lead))
                    Text(
                        "${r.me}–${r.opp}", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = C.Ink,
                        modifier = Modifier.clip(RoundedCornerShape(9.dp)).background(C.Card)
                            .border(if (r.leadChange) 2.dp else 1.dp, if (r.leadChange) C.Accent else C.Line, RoundedCornerShape(9.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
                ChartLane(r.event.side == Side.OPP, r.event.kind, C.Red, r.leader == Side.OPP, Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(12.dp))
        BreakdownRow("You", GameRules.breakdown(g, Side.ME), C.outcomeBadge(Outcome.WIN))
        BreakdownRow(oppLabel, GameRules.breakdown(g, Side.OPP), C.outcomeBadge(Outcome.LOSS))
        val changes = rows.filter { it.leadChange }
        val run = GameRules.longestRun(g)
        Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Lead changes", color = C.Muted, fontSize = 12.sp)
                Text("${changes.size}", fontWeight = FontWeight.Bold, fontSize = 22.sp, color = C.Ink)
                changes.lastOrNull()?.let { Text("last ${formatDuration(it.event.atMs)} · ${it.me}–${it.opp}", color = C.Muted, fontSize = 12.sp) }
            }
            Column(Modifier.weight(1f)) {
                Text("Longest run", color = C.Muted, fontSize = 12.sp)
                Text(run?.second?.toString() ?: "–", fontWeight = FontWeight.Bold, fontSize = 22.sp, color = run?.first?.let(C::side) ?: C.Ink)
                run?.let { Text(if (it.first == Side.ME) "you, unanswered" else "$oppLabel, unanswered", color = C.Muted, fontSize = 12.sp) }
            }
        }
    }
}

/** One lane of the chart: tinted while that player leads; an icon on the rows where they scored. */
@Composable
private fun ChartLane(scored: Boolean, kind: PointKind, color: Color, leading: Boolean, modifier: Modifier) {
    Box(modifier.fillMaxHeight().background(if (leading) color.copy(alpha = 0.14f) else Color.Transparent), contentAlignment = Alignment.Center) {
        if (scored) {
            Box(Modifier.size(28.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
                Icon(kindIcon(kind), null, tint = Color.White, modifier = Modifier.size(15.dp))
            }
        }
    }
}

@Composable
private fun BreakdownRow(who: String, counts: Map<PointKind, Int>, color: Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(who, style = Label, color = C.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(96.dp))
        listOf(PointKind.CONQUER, PointKind.HOLD, PointKind.ABILITY).forEach { k ->
            val n = counts[k] ?: 0
            Box(Modifier.size(22.dp).clip(CircleShape).background(if (n > 0) color else C.Line), contentAlignment = Alignment.Center) {
                Icon(kindIcon(k), null, tint = Color.White, modifier = Modifier.size(12.dp))
            }
            Text("$n", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = if (n > 0) C.Ink else C.Muted, modifier = Modifier.padding(start = 5.dp, end = 14.dp))
        }
    }
}

// ---------------------------------------------------------------- Stats (in the Matches tab)

/** The Matches tab: the history, then win rates per legend you played, per opponent, per battlefield. */
enum class MatchesTab(val label: String) { History("History"), Legends("Legends"), Against("Against"), Fields("Fields") }

/** A battlefield's art strip with its name, game record and win rate. */
@Composable
private fun BattlefieldStatRow(name: String, r: Record) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().block(14.dp)) {
        BattlefieldThumb(name, Modifier.fillMaxWidth().aspectRatio(4.2f), corner = 0)
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(r.line + if (r.total == 1) " · 1 game" else " · ${r.total} games", color = C.Muted, fontSize = 13.sp)
            }
            val rate = r.winRate
            if (r.total >= Stats.MIN_MATCHES_FOR_RATE && rate != null) {
                Text(
                    countUpPercent(rate), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = if (rate >= 0.5) C.Good else C.Bad,
                )
            } else Text(Stats.rateOrHint(r).replace("match", "game"), color = C.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * A legend's row in the stats: name, record and win rate (or how many more matches until there is one). Matches without a legend ("") read "No legend", faded, and open nothing.
 */
@Composable
private fun LegendStatRow(s: LegendSummary, vs: Boolean = false, onClick: (() -> Unit)? = null) {
    val none = s.legend.isBlank()
    Box(Modifier.alpha(if (none) 0.75f else 1f)) {
        StatRow(if (none) "No legend" else if (vs) "vs ${s.legend}" else s.legend, s.record, avatar = s.legend, onClick = onClick.takeUnless { none })
    }
}

@Composable
private fun StatRow(title: String, r: Record, sub: String? = null, avatar: String? = null, onClick: (() -> Unit)? = null) {
    val rate = r.winRate
    val enough = r.total >= Stats.MIN_MATCHES_FOR_RATE
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().block(14.dp)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (avatar != null) LegendAvatar(avatar, 44.dp, Modifier.padding(end = 12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(r.line, sub).joinToString(" · "), color = C.Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (enough && rate != null) {
            Text(
                countUpPercent(rate), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = if (rate >= 0.5) C.Good else C.Bad,
            )
        } else {
            Text(Stats.rateOrHint(r), color = C.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun LegendDetailScreen(vm: MainViewModel, legend: String) {
    val all by vm.history.collectAsState()
    val period by vm.period.collectAsState()
    val matches = remember(all, period) { Stats.inPeriod(all, period, AppGraph.clock()) }
    val d = remember(matches, legend) { Stats.legendDetail(matches, legend) }

    val head: @Composable ColumnScope.() -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LegendAvatar(d.legend, 56.dp)
            Column(Modifier.padding(start = 14.dp)) {
                Text(period.label, style = Label, color = C.Muted)
                Text(d.legend, color = C.OnHeader, fontWeight = FontWeight.Bold, fontSize = 34.sp)
            }
        }
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 8.dp)) {
            Text(if (d.record.total >= Stats.MIN_MATCHES_FOR_RATE) countUpPercent(d.record.winRate) else "–", color = C.OnHeader, fontWeight = FontWeight.Bold, fontSize = 48.sp, modifier = Modifier.weight(1f))
            Count(d.record.wins, "won", C.Good)
            Count(d.record.losses, "lost", C.Bad)
            Count(d.record.draws, "drawn", C.Muted)
        }
        Text(
            if (d.record.total >= Stats.MIN_MATCHES_FOR_RATE) "win rate" else Stats.rateOrHint(d.record) + " to go",
            color = C.Muted, fontSize = 13.sp,
        )
    }
    val body: LazyListScope.() -> Unit = {
        item {
            Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Fact("${d.record.total}", "matches", Modifier.weight(1f))
                Fact("${d.games}", "games", Modifier.weight(1f))
                Fact("${d.bestRun}", "best run", Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Fact(Stats.percent(d.goingFirst.winRate), "going first · ${d.goingFirst.total} games", Modifier.weight(1f))
                Fact(Stats.percent(d.goingSecond.winRate), "going second · ${d.goingSecond.total} games", Modifier.weight(1f))
            }
        }
        if (d.against.isNotEmpty()) {
            item { SectionLabel("Against") }
            items(d.against, key = { "a" + it.legend }) { s -> LegendStatRow(s, vs = true) }
        }
        if (d.latest.isNotEmpty()) {
            item { SectionLabel("Latest") }
            itemsIndexed(d.latest, key = { _, m -> "m" + m.id }) { i, m -> MatchRow(m, onClick = { vm.push(Screen.MatchDetail(m.id)) }, showMyLegend = false, line = i > 0) }
        }
    }
    if (isSideways()) Row(Modifier.fillMaxSize()) {
        HeaderBlock(onBack = { vm.back() }, modifier = Modifier.width(SIDE_PANE).fillMaxHeight(), pane = true, content = head)
        LazyColumn(Modifier.weight(1f).fillMaxHeight(), contentPadding = PaddingValues(bottom = 24.dp)) { body(); item { NavRoom() } }
    } else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { HeaderBlock(onBack = { vm.back() }, content = head) }
        body()
        item { NavRoom() }
    }
}

@Composable
private fun Count(n: Int, label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(start = 14.dp, bottom = 8.dp)) {
        Text("$n", color = color, fontWeight = FontWeight.Bold, fontSize = 24.sp)
        Text(label, color = C.Muted, fontSize = 12.sp)
    }
}

@Composable
private fun Fact(value: String, label: String, modifier: Modifier) {
    Column(modifier.block(14.dp).padding(14.dp)) {
        Text(value, fontWeight = FontWeight.Bold, fontSize = 24.sp)
        Text(label, color = C.Muted, fontSize = 12.sp, maxLines = 2)
    }
}
