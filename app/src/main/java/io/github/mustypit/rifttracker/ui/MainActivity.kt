package io.github.mustypit.rifttracker.ui

import androidx.compose.material3.NavigationRailItemDefaults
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
            // The headers are black in both themes, so the clock and battery are always white; the phone's own
            // navigation buttons follow the app's theme (which may differ from the phone's).
            LaunchedEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.dark(TRANSPARENT),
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

    // The counter takes the whole screen; everything else has the tab bar.
    if (counting) {
        // Edge to edge: the art fills the whole display, under where the system bars were.
        Box(Modifier.fillMaxSize().background(C.Black)) { CounterScreen(vm, active!!) }
        return
    }
    // Keeps each screen's saveable state (scroll position, tab, what's picked) while another is on top or another
    // tab is open, so going back finds it as it was. A screen that left the stack is forgotten.
    val states = rememberSaveableStateHolder()
    val stacked = remember { mutableSetOf<String>() }
    LaunchedEffect(tab, stack) {
        val now = stack.map { stateKey(tab, it) }.toSet()
        (stacked - now).forEach(states::removeState)
        stacked.clear(); stacked += now
    }
    // The tab bar (down the left with the phone on its side, like goldfishing's rail) sits underneath the screens,
    // so opening a screen never resizes the one behind it.
    val sideways = isSideways()
    var barSize by remember { mutableStateOf(0) }
    Box(Modifier.fillMaxSize().then(if (sideways) Modifier.sidewaysRoom() else Modifier.background(C.Paper))) {
        if (sideways) TabRail(tab, vm::selectTab, Modifier.align(Alignment.CenterStart).onSizeChanged { barSize = it.width })
        else NavigationBar(containerColor = C.Card, modifier = Modifier.align(Alignment.BottomCenter).onSizeChanged { barSize = it.height }) {
            Tab.entries.forEach { t ->
                NavigationBarItem(
                    selected = t == tab,
                    onClick = { vm.selectTab(t) },
                    icon = { TabIcon(t) },
                    label = { Text(t.label, maxLines = 1, softWrap = false) },
                    colors = NavigationBarItemDefaults.colors(indicatorColor = C.Accent, selectedIconColor = C.OnAccent, selectedTextColor = C.Ink, unselectedIconColor = C.Muted, unselectedTextColor = C.Muted),
                )
            }
        }
        AnimatedContent(
            targetState = Destination(tab, top, stack.size),
            modifier = Modifier.fillMaxSize(),
            transitionSpec = { screenTransition(initialState.depth, targetState.depth) },
            contentKey = { it.tab to it.screen },
            label = "screens",
        ) { d ->
            // A tab's main screen stops at the bar; a screen pushed on top covers it. The bar's size counts as
            // used, so a page making room for the keyboard doesn't leave room for the bar as well.
            val pad = if (d.screen == null) with(LocalDensity.current) { barSize.toDp() } else 0.dp
            val room = if (sideways) PaddingValues(start = pad) else PaddingValues(bottom = pad)
            // A screen sliding away takes no more taps or backs: a second quick tap on its arrow went back twice.
            val onTop = d.tab == tab && d.screen == top
            CompositionLocalProvider(LocalOnTop provides onTop) { states.SaveableStateProvider(stateKey(d.tab, d.screen)) {
            Box(Modifier.fillMaxSize().padding(room).consumeWindowInsets(room).background(C.Paper)) {
                when (val s = d.screen) {
                    is Screen.MatchDetail -> MatchDetailScreen(vm, s.id)
                    is Screen.LegendDetail -> LegendDetailScreen(vm, s.legend)
                    Screen.LogMatch -> LogMatchScreen(vm)
                    Screen.Settings -> SettingsScreen(vm, onBack = { vm.back() })
                    is Screen.CardDetail -> CardDetailScreen(vm, s.slug)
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
}

@Composable
private fun TabIcon(t: Tab) = Icon(
    when (t) { Tab.Play -> RiftIcons.CrossedSwords; Tab.Matches -> Icons.AutoMirrored.Filled.FormatListBulleted; Tab.Cards -> RiftIcons.Cards; Tab.Decks -> RiftIcons.Deck; Tab.Settings -> Icons.Default.Settings },
    null,
)

/** The tab bar with the phone on its side: down the left, where it takes no height. */
@Composable
private fun TabRail(tab: Tab, onTab: (Tab) -> Unit, modifier: Modifier) {
    NavigationRail(modifier.fillMaxHeight(), containerColor = C.Card, windowInsets = WindowInsets(0, 0, 0, 0)) {
        Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.SpaceEvenly) {
            Tab.entries.forEach { t ->
                NavigationRailItem(
                    selected = t == tab, onClick = { onTab(t) }, icon = { TabIcon(t) },
                    label = { Text(t.label, maxLines = 1, softWrap = false) },
                    colors = NavigationRailItemDefaults.colors(indicatorColor = C.Accent, selectedIconColor = C.OnAccent, selectedTextColor = C.Ink, unselectedIconColor = C.Muted, unselectedTextColor = C.Muted),
                )
            }
        }
    }
}

private fun stateKey(tab: Tab, screen: Screen?) = "$tab/$screen"

/** False in a screen that's sliding away. */
private val LocalOnTop = compositionLocalOf { true }

/** Android's back inside a screen (closing something open on it). Use this, not BackHandler: it's off while the screen slides away. */
@Composable
fun OnBack(enabled: Boolean = true, onBack: () -> Unit) = BackHandler(enabled && LocalOnTop.current, onBack)

/** What fills the area beside the tab bar: a tab's main screen, or a screen pushed on top. */
private data class Destination(val tab: Tab, val screen: Screen?, val depth: Int)
