package io.github.mustypit.rifttracker.ui

import androidx.compose.animation.core.updateTransition
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Animatable
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRail
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import android.graphics.Color.TRANSPARENT
import android.graphics.Color.argb
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.Alignment
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.isSystemInDarkTheme
import io.github.mustypit.rifttracker.data.CardUpdates
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.input.pointer.pointerInput

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Card, legend and battlefield data: bundled, then anything newer downloaded from OpenRift.
        CardUpdates.installStartup(this)
        setContent {
            val mode by vm.settings.theme.collectAsState()
            val dark = when (mode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // The clock and battery, and the phone's own navigation buttons, follow the app's theme (which may differ
            // from the phone's), except over art and dark screens (StatusIcons).
            val white = StatusIcons.white ?: dark
            LaunchedEffect(dark, white) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(TRANSPARENT, TRANSPARENT) { white },
                    // Android's own strips behind its three buttons (as in enableEdgeToEdge's defaults).
                    navigationBarStyle = SystemBarStyle.auto(argb(0xE6, 0xFF, 0xFF, 0xFF), argb(0x80, 0x1B, 0x1B, 0x1B)) { dark },
                )
            }
            val accent by vm.settings.accent.collectAsState()
            // New card data or prices from OpenRift redraw everything, without losing what's on screen.
            val cards by CardUpdates.version.collectAsState()
            RiftTheme(dark, accent) { CompositionLocalProvider(LocalCardData provides cards) { AppShell(vm) } }
        }
    }

    override fun onStart() {
        super.onStart()
        // Checks OpenRift for new cards whenever the app opens (at most once an hour).
        lifecycleScope.launch { CardUpdates.check(applicationContext, AppGraph.clock()) }
    }
}

@Composable
fun AppShell(vm: MainViewModel) {
    val tab by vm.tab.collectAsState()
    val stack by vm.stack.collectAsState()
    val active by vm.active.collectAsState()
    val loaded by vm.loaded.collectAsState()
    val top = stack.lastOrNull()
    val counting = tab == Tab.Play && top == null && active != null

    BackHandler(enabled = top != null || tab != Tab.Play) { vm.back() }

    // The counter takes the whole screen, everything else has the tab bar. Its halves slide in over the screen behind and
    // part again (not when the app opens in the middle of a match: then it's simply there).
    val counted = remember(loaded) { MutableTransitionState(counting) }
    counted.targetState = counting
    val table = rememberTableMotion(rememberTransition(counted, "table"))
    // While it leaves, the table keeps the match it had.
    var match by remember { mutableStateOf(active) }
    if (counting) match = active
    // Keeps each screen's saveable state (scroll position, tab, what's picked) while another is on top or another
    // tab is open, so going back finds it as it was. A screen that left the stack is forgotten.
    val states = rememberSaveableStateHolder()
    val stacked = remember { mutableSetOf<String>() }
    LaunchedEffect(tab, stack) {
        val now = stack.map { stateKey(tab, it) }.toSet()
        (stacked - now).forEach(states::removeState)
        stacked.clear(); stacked += now
    }
    // Play starts afresh after a match (from what was last picked).
    LaunchedEffect(table.settled) { if (table.settled) states.removeState(stateKey(Tab.Play, null)) }
    // The tab bar (down the left with the phone on its side, like goldfishing's rail) sits underneath the screens,
    // so opening a screen never resizes the one behind it.
    val sideways = isSideways()
    var barSize by remember { mutableStateOf(0) }
    Box(Modifier.fillMaxSize()) {
    if (!table.settled) Box(Modifier.fillMaxSize().then(if (sideways) Modifier.sidewaysRoom() else Modifier.background(C.Paper))) {
        if (sideways) TabRail(tab, vm::selectTab, Modifier.align(Alignment.CenterStart).onSizeChanged { barSize = it.width })
        else NavigationBar(containerColor = C.Card, modifier = Modifier.align(Alignment.BottomCenter).onSizeChanged { barSize = it.height }.drawWithContent { drawContent(); drawRect(C.Line, size = size.copy(height = 1.dp.toPx())) }) {
            Tab.entries.forEach { t ->
                NavigationBarItem(
                    selected = t == tab,
                    onClick = { vm.selectTab(t) },
                    icon = { TabIcon(t, t == tab) },
                    label = { TabLabel(t, t == tab) },
                    colors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent, selectedIconColor = C.Solid, selectedTextColor = C.Solid, unselectedIconColor = C.Muted, unselectedTextColor = C.Muted),
                )
            }
        }
        // A card opened from its picture grows out of it, and shrinks back into it (not if the phone was turned since).
        val window = LocalWindowInfo.current.containerSize
        val flight = vm.cardFlight.collectAsState().value?.takeIf { it.window == window }
        val step = with(LocalDensity.current) { 32.dp.roundToPx() }
        val screens = updateTransition(Destination(tab, top, stack.size), "screens")
        screens.AnimatedContent(
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                val opening = targetState.depth > initialState.depth
                if (flight != null && initialState.depth != targetState.depth && flight.isTo((if (opening) targetState else initialState).screen)) flightTransition(targetState.depth)
                else screenTransition(initialState.depth, targetState.depth, targetState.tab.compareTo(initialState.tab), step)
            },
            contentKey = { it.tab to it.screen },
        ) { d ->
            // A tab's main screen stops at the bar; a screen pushed on top covers it. The bar's size counts as
            // used, so a page making room for the keyboard doesn't leave room for the bar as well.
            val pad = if (d.screen == null) with(LocalDensity.current) { barSize.toDp() } else 0.dp
            val room = if (sideways) PaddingValues(start = pad) else PaddingValues(bottom = pad)
            // A screen sliding away takes no more taps or backs: a second quick tap on its arrow went back twice.
            val onTop = d.tab == tab && d.screen == top
            val arriving = remember { screens.segment.initialState.depth <= d.depth }
            CompositionLocalProvider(LocalOnTop provides (onTop && !counting), LocalArriving provides arriving) { states.SaveableStateProvider(stateKey(d.tab, d.screen)) {
            val flown = flight?.takeIf { it.isTo(d.screen) }
            val page = flown?.let { rememberFlightPage(it, transition) }
            Box(Modifier.fillMaxSize().padding(room).consumeWindowInsets(room).then(if (page != null) Modifier.drawBehind { drawRect(C.Paper, alpha = page.fade.value) } else Modifier.background(C.Paper))) {
                when (val s = d.screen) {
                    is Screen.MatchDetail -> MatchDetailScreen(vm, s.id)
                    is Screen.LegendDetail -> LegendDetailScreen(vm, s.legend)
                    Screen.LogMatch -> LogMatchScreen(vm)
                    Screen.Settings -> SettingsScreen(vm, onBack = { vm.back() })
                    is Screen.CardDetail -> CardDetailScreen(vm, s.slug, page)
                    Screen.NewDeck -> NewDeckScreen(vm)
                    is Screen.DeckDetail -> DeckScreen(vm, s.id)
                    is Screen.DeckArts -> DeckArtsScreen(vm, s.id)
                    is Screen.SampleHand -> SampleHandScreen(vm, s.id)
                    is Screen.Goldfish -> GoldfishScreen(vm, s.id)
                    Screen.Scan -> ScanScreen(vm)
                    is Screen.DeckAddCards -> CardsScreen(vm, deckId = s.id)
                    null -> when (d.tab) {
                        Tab.Play -> if (loaded) NewMatchScreen(vm)
                        Tab.Matches -> MatchesScreen(vm)
                        Tab.Cards -> CardsScreen(vm)
                        Tab.Decks -> DecksScreen(vm)
                        Tab.Settings -> SettingsScreen(vm)
                    }
                }
            }
            } }
            if (!onTop) Box(Modifier.fillMaxSize().pointerInput(Unit) { })
        }
    }
    // Edge to edge: the art fills the whole display, under where the system bars were.
    if (counted.currentState || counted.targetState) match?.let { m -> CompositionLocalProvider(LocalOnTop provides counting) { CounterScreen(vm, m, table) } }
    }
}

@Composable
private fun TabIcon(t: Tab, on: Boolean) {
    // The icon grows into place when its tab opens.
    val grown = remember { Animatable(1f) }
    val was = remember { booleanArrayOf(on) }
    LaunchedEffect(on) { if (on && !was[0]) { grown.snapTo(0.8f); grown.animateTo(1f, tween(240, easing = MotionEase)) }; was[0] = on }
    Icon(
        when (t) { Tab.Play -> RiftIcons.CrossedSwords; Tab.Matches -> Icons.AutoMirrored.Filled.FormatListBulleted; Tab.Cards -> RiftIcons.Cards; Tab.Decks -> RiftIcons.Deck; Tab.Settings -> Icons.Default.Settings },
        null, Modifier.graphicsLayer { scaleX = grown.value; scaleY = grown.value },
    )
}

@Composable
private fun TabLabel(t: Tab, on: Boolean) = Text(t.label, maxLines = 1, softWrap = false, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium)

/** The tab bar with the phone on its side: down the left, where it takes no height. */
@Composable
private fun TabRail(tab: Tab, onTab: (Tab) -> Unit, modifier: Modifier) {
    NavigationRail(modifier.fillMaxHeight(), containerColor = C.Card, windowInsets = WindowInsets(0, 0, 0, 0)) {
        Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.SpaceEvenly) {
            Tab.entries.forEach { t ->
                NavigationRailItem(
                    selected = t == tab, onClick = { onTab(t) }, icon = { TabIcon(t, t == tab) },
                    label = { TabLabel(t, t == tab) },
                    colors = NavigationRailItemDefaults.colors(indicatorColor = Color.Transparent, selectedIconColor = C.Solid, selectedTextColor = C.Solid, unselectedIconColor = C.Muted, unselectedTextColor = C.Muted),
                )
            }
        }
    }
}

private fun stateKey(tab: Tab, screen: Screen?) = "$tab/$screen"

/** False in a screen that's sliding away, or behind the counter. */
internal val LocalOnTop = compositionLocalOf { true }

/** Android's back inside a screen (closing something open on it). Use this, not BackHandler: it's off while the screen slides away. */
@Composable
fun OnBack(enabled: Boolean = true, onBack: () -> Unit) = BackHandler(enabled && LocalOnTop.current, onBack)

/** What fills the area beside the tab bar: a tab's main screen, or a screen pushed on top. */
private data class Destination(val tab: Tab, val screen: Screen?, val depth: Int)
