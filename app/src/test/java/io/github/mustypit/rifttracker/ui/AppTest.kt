package io.github.mustypit.rifttracker.ui

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import io.github.mustypit.rifttracker.data.toPicture
import io.github.mustypit.rifttracker.game.Picture
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.click
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.graphics.toArgb
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.github.mustypit.rifttracker.data.AppDb
import io.github.mustypit.rifttracker.data.MatchStore
import androidx.core.view.WindowCompat
import androidx.lifecycle.ViewModelProvider
import org.junit.Assert.assertFalse
import io.github.mustypit.rifttracker.game.Format
import io.github.mustypit.rifttracker.game.Game
import io.github.mustypit.rifttracker.game.Match
import io.github.mustypit.rifttracker.game.MatchRules
import io.github.mustypit.rifttracker.game.Outcome
import io.github.mustypit.rifttracker.stats.Stats
import io.github.mustypit.rifttracker.game.PointEvent
import io.github.mustypit.rifttracker.game.PointKind
import io.github.mustypit.rifttracker.game.Side
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import io.github.mustypit.rifttracker.data.CardUpdates
import io.github.mustypit.rifttracker.data.DeckStore
import io.github.mustypit.rifttracker.game.Owned
import io.github.mustypit.rifttracker.data.CollectionStore
import io.github.mustypit.rifttracker.game.Battlefields
import io.github.mustypit.rifttracker.game.CardPrice
import io.github.mustypit.rifttracker.game.CardQuery
import io.github.mustypit.rifttracker.game.CardType
import io.github.mustypit.rifttracker.game.Cards
import io.github.mustypit.rifttracker.game.Deck
import io.github.mustypit.rifttracker.game.DeckCodes
import io.github.mustypit.rifttracker.game.DeckRules
import io.github.mustypit.rifttracker.game.Domain
import io.github.mustypit.rifttracker.game.Prices
import io.github.mustypit.rifttracker.game.Printing
import io.github.mustypit.rifttracker.game.Stat

private val NOW = LocalDateTime.parse("2026-11-07T21:00").toInstant(ZoneOffset.UTC).toEpochMilli()

/**
 * Drives the real app (database, ViewModel, screens) on the JVM and saves screenshots to
 * app/screenshots/. Run with: scripts/gradle-retry.sh recordRoborazziDebug
 */
@OptIn(ExperimentalTestApi::class, ExperimentalRoborazziApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = RobolectricDeviceQualifiers.Pixel7)
open class AppTest {
    @get:Rule val rule = createEmptyComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val store get() = MatchStore(AppDb.get(context).matches())
    private val clock = AtomicLong(NOW)
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun setUp() {
        AppGraph.clock = { clock.get() }
        AppGraph.random = Random(7)
        AppGraph.camera = PhoneCamera
        Zone.id = ZoneOffset.UTC
        // No real network in tests: OpenRift answers "nothing new".
        CardUpdates.fetch = { _, _ -> CardUpdates.Response(304, null, null) }
        runBlocking(Dispatchers.IO) { AppDb.get(context).clearAllTables() }
        // A few real battlefields (the app adds the full OpenRift list when it has it).
        if (Battlefields.all.isEmpty()) {
            Battlefields.install(
                """[{"name": "Altar of Blood", "set": "Vendetta"}, {"name": "Sunken Temple", "set": "Origins"},
                    {"name": "Ravenbloom Conservatory", "set": "Spiritforged"}, {"name": "Risen Altar", "set": "Vendetta"}]""",
            )
        }
    }

    @After
    fun tearDown() {
        scenario?.close()
        AppDb.resetForTests()
    }

    private fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        rule.waitForIdle()
    }

    /** Screenshots from the dark-mode run (AppDarkTest) get a "dark_" prefix. */
    private val prefix get() =
        if (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES) "dark_" else ""
    private fun shot(name: String) = rule.onRoot().captureRoboImage("screenshots/$prefix$name.png")
    private fun screenShot(name: String) = captureScreenRoboImage("screenshots/$prefix$name.png")

    private fun ComposeTestRule.waitFor(text: String, substring: Boolean = false) {
        waitUntilAtLeastOneExists(hasText(text, substring = substring), timeoutMillis = 10_000)
        waitForIdle()
    }

    /** Scrolls to the node first when it's inside a scrolling list. */
    private fun SemanticsNodeInteraction.scrollIfNeeded(): SemanticsNodeInteraction = apply { runCatching { performScrollTo() } }

    /** Leave the add-cards screen (the tray has no Done button: back returns to the deck). */
    private fun doneAdding() { rule.onAllNodes(hasContentDescription("Back")).onFirst().performClick(); rule.waitForIdle() }
    private fun click(text: String) { rule.onNode(hasText(text)).scrollIfNeeded().performClick(); rule.waitForIdle() }

    /** The button of a page or prompt opened by a button of the same name, which is still behind it. */
    private fun confirm(text: String) { rule.onAllNodes(hasText(text) and hasClickAction()).onLast().performClick(); rule.waitForIdle() }

    /** Taps by semantics, for things a floating button may cover on screen. */
    private fun tap(text: String) {
        rule.onNode(hasText(text)).scrollIfNeeded().performSemanticsAction(SemanticsActions.OnClick); rule.waitForIdle()
    }

    /** A counter button press, 40 seconds after the previous one. */
    private fun press(who: String, what: String, times: Int = 1) = repeat(times) {
        clock.addAndGet(40_000)
        rule.onNode(hasContentDescription("$who $what")).performClick()
        rule.waitForIdle()
    }

    private fun type(label: String, text: String) {
        rule.onNode(hasSetTextAction() and hasText(label)).scrollIfNeeded().performTextInput(text)
        rule.waitForIdle()
    }

    /** Opens a legend slot, searches the library and taps the legend. */
    private fun pickLegend(slot: String, legend: String) {
        rule.onNode(hasContentDescription(slot)).scrollIfNeeded().performClick(); rule.waitForIdle()
        type("Search legends", legend)
        rule.onNode(hasContentDescription("Legend $legend")).performClick(); rule.waitForIdle()
    }

    private fun saved(): List<Match> = runBlocking(Dispatchers.IO) { store.finished.first() }

    @Test
    fun playABestOfThreeFromSetupToSavedMatch() {
        launch()
        rule.waitFor("Log a past match")
        shot("01_new_match")
        rule.onNode(hasContentDescription("Your legend")).performClick(); rule.waitForIdle()
        rule.waitFor("Radiance")
        shot("01b_legend_picker")
        type("Search legends", "Riven")
        rule.onNode(hasContentDescription("Legend Riven")).performClick(); rule.waitForIdle()
        pickLegend("Their legend", "Mordekaiser")
        shot("02_new_match_filled")
        click("Start")

        rule.waitFor("Who goes first?")
        // Battlefields for game 1, picked from the library (optional).
        rule.onNode(hasContentDescription("Your battlefield")).performClick(); rule.waitForIdle()
        rule.waitFor("Search battlefields")
        shot("03a_battlefield_picker")
        type("Search battlefields", "Altar of")
        rule.onNode(hasContentDescription("Battlefield Altar of Blood")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Their battlefield")).performClick(); rule.waitForIdle()
        type("Search battlefields", "Sunken")
        rule.onNode(hasContentDescription("Battlefield Sunken Temple")).performClick(); rule.waitForIdle()
        shot("03_who_goes_first")
        click("You")
        shot("04_counter_start")

        // Game 1: a back-and-forth, then the winning point by conquering (asks first).
        press("You", "Hold"); press("Mordekaiser", "Conquer"); press("Mordekaiser", "Hold")
        press("You", "Conquer", 2); press("Mordekaiser", "Ability"); press("You", "Hold", 2)
        // Tapping a score takes a point off.
        clock.addAndGet(40_000)
        rule.onNode(hasContentDescription("Mordekaiser score 3")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Mordekaiser score 2")).assertExists()
        shot("05_counter_game")
        // The hidden panel: open it from the handle, add 2 XP, close it; the XP shows as a badge.
        // Drag from the handle (at your left, by the middle) towards your edge to open it.
        rule.onNode(hasContentDescription("Show You extras")).performTouchInput { swipe(Offset(80f, top), Offset(80f, top + 400f)) }; rule.waitForIdle()
        rule.onNode(hasContentDescription("You XP plus")).performClick()
        rule.onNode(hasContentDescription("You XP plus")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("You XP 2")).assertExists()
        shot("05b_xp_panel")
        rule.onNode(hasContentDescription("Hide You extras")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("You XP 2")).assertExists() // the badge
        press("You", "Hold", 2)
        press("You", "Conquer") // the winning point, no questions asked
        rule.waitFor("You win game 1")
        shot("07_game_won")

        // Game 2: Morgan lost, so they're suggested to go first; they win by holding.
        click("Mordekaiser ★")
        press("Mordekaiser", "Hold", 8)
        rule.waitFor("Mordekaiser wins game 2")

        // Game 3: you go first and win; the match is decided.
        click("You ★")
        press("Mordekaiser", "Hold", 3)
        press("You", "Ability", 8)
        rule.waitFor("Save match")
        shot("08_match_won")
        // The winning point can still be taken back, also now the match is decided; the game goes on from 7.
        rule.onNode(hasContentDescription("Undo")).performClick(); rule.waitForIdle()
        rule.onNode(hasText("Save match")).assertDoesNotExist()
        rule.onNode(hasContentDescription("You score 7")).assertExists()
        rule.onNode(hasContentDescription("You games 1")).assertExists()
        shot("08b_win_undone")
        press("You", "Ability")
        click("Save match")

        // The saved match arrives in Matches; Play is still filled in for a rematch.
        rule.waitUntilAtLeastOneExists(hasContentDescription("vs Mordekaiser"), 10_000); rule.waitForIdle()
        shot("08c_saved_in_matches")
        click("Play")
        rule.waitFor("Log a past match")
        rule.onNode(hasText("Riven")).assertExists()
        rule.onNode(hasText("Mordekaiser")).assertExists()
        shot("09_back_to_new_match")
        rule.waitUntil(10_000) { saved().isNotEmpty() }
        val m = saved().single()
        assertEquals(Outcome.WIN, MatchRules.result(m))
        assertEquals("2–1", MatchRules.scoreLine(m))
        assertEquals(listOf(Side.ME, Side.OPP, Side.ME), m.games.map { it.wentFirst })
        assertEquals(8, m.games[0].score(Side.ME))
        assertEquals(2, m.games[0].score(Side.OPP)) // 3 points minus the correction
        assertTrue(m.games[0].events.any { it.kind == PointKind.CORRECTION })
        assertEquals("XP is saved with the game", 2, m.games[0].xpOf(Side.ME))
        assertEquals("", m.oppName)
        assertNull(runBlocking(Dispatchers.IO) { store.activeNow() })

        // The review is still there, from Matches.
        click("Matches")
        rule.onNode(hasContentDescription("vs Mordekaiser")).performClick(); rule.waitForIdle()
        rule.waitFor("Victory")
        shot("09b_match_detail")
        assertEquals("Altar of Blood", m.games[0].battlefieldOf(Side.ME))
        assertEquals("Sunken Temple", m.games[0].battlefieldOf(Side.OPP))
        assertNull("game 2 had none picked", m.games[1].battlefieldOf(Side.ME))
        // Its menu and the delete prompt (the app's shared menu and prompt); Cancel keeps the match.
        rule.onNode(hasContentDescription("Match options")).performClick(); rule.waitForIdle()
        screenShot("09c_match_menu")
        click("Delete match")
        rule.waitFor("Delete this match?")
        screenShot("09d_delete_match")
        click("Cancel")
        assertEquals(1, saved().size)

        // Forgot one? Add it from the review afterwards.
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasContentDescription("You battlefield: not set"))
        rule.onAllNodes(hasContentDescription("You battlefield: not set"))[0].performClick(); rule.waitForIdle()
        type("Search battlefields", "Risen")
        rule.onNode(hasContentDescription("Battlefield Risen Altar")).performClick(); rule.waitForIdle()
        rule.waitUntil(10_000) { saved().single().games[1].battlefieldOf(Side.ME) == "Risen Altar" }
    }

    @Test
    fun undoAndCorrections() {
        launch()
        pickLegend("Your legend", "Ahri"); pickLegend("Their legend", "Jinx")
        click("Start"); click("You")
        press("You", "Hold", 7)
        rule.onNode(hasContentDescription("You score 7")).assertExists()
        press("Jinx", "Hold")
        rule.onNode(hasContentDescription("Undo")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Jinx score 0")).assertExists()
        // A stray tap on a score takes a point off; undo puts it back. Nothing is written about it in the middle.
        rule.onNode(hasContentDescription("You score 7")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("You score 6")).assertExists()
        rule.onNode(hasText("−1", substring = true)).assertDoesNotExist()
        rule.onNode(hasContentDescription("Undo")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("You score 7")).assertExists()
        rule.onNode(hasContentDescription("7 of 8 points")).assertExists()
        // Tapping a point on the side track removes that point; undo puts it back.
        clock.addAndGet(40_000)
        rule.onNode(hasContentDescription("You point 3")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("You score 6")).assertExists()
        rule.onNode(hasContentDescription("6 of 8 points")).assertExists()
        rule.onNode(hasText("−1", substring = true)).assertDoesNotExist()
        rule.onNode(hasContentDescription("Undo")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("You score 7")).assertExists()
        rule.onNode(hasContentDescription("You point 3")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Undo")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("You score 7")).assertExists()
        // A score of 0 can't be tapped below zero.
        rule.onNode(hasContentDescription("Jinx score 0")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Jinx score 0")).assertExists()
        // Win, then take the winning point back: the game reopens.
        press("You", "Hold")
        rule.waitFor("You win game 1")
        click("Undo")
        rule.onNode(hasContentDescription("You score 7")).assertExists()
    }

    @Test
    fun aMatchInProgressSurvivesTheAppRestarting() {
        launch()
        pickLegend("Your legend", "Garen"); pickLegend("Their legend", "Zed")
        click("Best of 1")
        click("Start"); click("Roll")
        rule.onNode(hasContentDescription("rolled", substring = true)).assertExists()
        screenShot("10_high_roll")
        // Tap your half (the time and menu sit in the very middle).
        rule.onNode(hasContentDescription("Start game")).performTouchInput { click(Offset(centerX, height * 0.75f)) }; rule.waitForIdle()
        rule.waitUntilAtLeastOneExists(hasContentDescription("You score 0"), 5_000)
        press("You", "Hold", 3)
        press("Zed", "Conquer", 2)
        Thread.sleep(300) // let the save land
        rule.waitForIdle()

        // A new activity and ViewModel, reading the match back from the database.
        scenario?.close()
        launch()
        rule.waitUntilAtLeastOneExists(hasContentDescription("You score 3"), 10_000)
        rule.onNode(hasContentDescription("Zed score 2")).assertExists()
        rule.onAllNodes(hasContentDescription("Game time")).assertCountEquals(1)

        // Abandon it without saving: nothing kept.
        rule.onNode(hasContentDescription("Match options")).performClick(); rule.waitForIdle()
        click("Abandon match")
        click("Discard")
        rule.waitFor("Log a past match")
        assertTrue(saved().isEmpty())
        assertNull(runBlocking(Dispatchers.IO) { store.activeNow() })
    }

    /**
     * Legends and decks are optional: START with nothing picked, play it out as "You" and "Opponent"
     * in the seat colours, and it shows up as "vs Opponent" with a "No legend" row in the stats.
     * A picked legend can be cleared again with its ×.
     */
    @Test
    fun aMatchWithoutLegends() {
        launch()
        pickLegend("Their legend", "Jinx")
        rule.onNode(hasContentDescription("Clear their legend")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Their legend")).assertExists()
        rule.onNode(hasText("Jinx")).assertDoesNotExist()
        shot("60_new_match_no_legends")
        click("Best of 1")
        click("Start")
        rule.waitFor("Who goes first?")
        rule.onNode(hasText("Opponent")).assertExists()
        screenShot("61_first_no_legends")
        click("Opponent")
        press("You", "Hold", 5); press("Opponent", "Conquer", 3)
        shot("62_counter_no_legends")
        press("You", "Hold", 3)
        rule.waitFor("Save match")
        click("Save match")
        rule.waitUntil(10_000) { saved().isNotEmpty() }
        val m = saved().single()
        assertEquals("" to "", m.myLegend to m.oppLegend)
        assertEquals(Outcome.WIN, MatchRules.result(m))

        click("Matches")
        rule.waitUntilAtLeastOneExists(hasContentDescription("vs Opponent"), 10_000); rule.waitForIdle()
        shot("63_history_no_legends")
        rule.onNode(hasContentDescription("vs Opponent")).performClick(); rule.waitForIdle()
        rule.waitFor("You vs Opponent")
        shot("64_match_no_legends")
        rule.onNode(hasContentDescription("Back")).performClick(); rule.waitForIdle()
        click("Legends")
        rule.waitFor("No legend")
        shot("65_legends_no_legend")
        click("Against")
        rule.waitFor("No legend")
    }

    @Test
    fun aDrawnGameInABestOfOne() {
        launch()
        pickLegend("Your legend", "Ahri"); pickLegend("Their legend", "Jinx")
        click("Best of 1")
        click("Start"); click("You")
        press("You", "Hold", 2)
        rule.onNode(hasContentDescription("Match options")).performClick(); rule.waitForIdle()
        click("Draw game")
        rule.waitFor("Save match")
        click("Save match")
        rule.waitUntil(10_000) { saved().isNotEmpty() }
        assertEquals(Outcome.DRAW, MatchRules.result(saved().single()))
    }

    private fun vm(f: (MainViewModel) -> Unit) { scenario!!.onActivity { f(ViewModelProvider(it)[MainViewModel::class.java]) }; rule.waitForIdle() }

    /** The clock and the navigation buttons follow the app's theme; over art and dark screens the clock is white. */
    @Test
    fun systemBarIconsAreReadable() {
        launch()
        fun bars() = scenario!!.let { s -> lateinit var r: Pair<Boolean, Boolean>
            s.onActivity { a -> WindowCompat.getInsetsController(a.window, a.window.decorView).let { r = it.isAppearanceLightStatusBars to it.isAppearanceLightNavigationBars } }; r }
        try {
            vm { it.settings.setTheme(ThemeMode.LIGHT) }
            assertEquals("dark clock, dark buttons", true to true, bars())
            // White over a deck's art, and the theme's again on what opens over it.
            click("Decks"); click("Import"); type("Deck code or list", "CIAAAAAAAAAQCAAAA4AACAIAABMQAAILAAAAICIMDMOVOX3AM5UHIAIDAAACO6XYAEAQKAAABX3QDGACUABKIAQAAEBQAAAWDBOQCAQAABMHE"); confirm("Import"); rule.waitFor("Imported deck")
            assertEquals("white clock on art", false to true, bars())
            rule.onNode(hasContentDescription("Deck options")).performClick(); rule.waitForIdle()
            click("Import")
            assertEquals("dark clock on the page over it", true to true, bars())
            vm { it.selectTab(Tab.Play) }
            vm { it.settings.setTheme(ThemeMode.DARK) }
            assertEquals("white clock, white buttons", false to false, bars())
        } finally { vm { it.settings.setTheme(ThemeMode.SYSTEM) } }
    }

    /** What's waiting for an undo, or picked for the next game, never reaches another game or match. */
    @Test
    fun nothingCarriesOverToAnotherGame() {
        launch()
        rule.waitFor("Log a past match")
        val setup = MatchSetup(Format.BO3, "Ahri", "Jinx", null)
        fun MainViewModel.points() = active.value!!.games.last().events.size
        // A point taken off, then a draw: undo takes back the draw, not the point.
        vm { it.startMatch(setup); it.chooseFirst(Side.ME); it.addPoint(Side.ME, PointKind.HOLD); it.removePointAt(Side.ME, 0) }
        vm {
            val before = it.points()
            it.drawGame(); it.undo()
            assertFalse("the draw is undone", it.active.value!!.games.last().isOver)
            assertEquals("the point stays off", before, it.points())
        }
        // Taken off in game 1, undo in game 2: back to who goes first, no point from game 1.
        vm {
            it.addPoint(Side.ME, PointKind.HOLD); it.removePointAt(Side.ME, 0)
            it.drawGame(); it.chooseFirst(Side.OPP); it.undo()
            assertEquals(1, it.active.value!!.games.size)
        }
        // Both players tapping at once starts one game.
        vm { it.chooseFirst(Side.ME); it.chooseFirst(Side.OPP); assertEquals(2, it.active.value!!.games.size) }
        // A battlefield picked for a game that was never started isn't brought to the next match.
        vm { it.pickPendingBattlefield(Side.ME, "Altar of Blood"); it.abandonMatch() }
        rule.waitFor("Log a past match")
        vm {
            it.startMatch(setup); it.chooseFirst(Side.ME)
            assertTrue(it.active.value!!.games.last().battlefields.isEmpty())
        }
    }

    /** New cards or prices arriving while the app is open show up without losing what was being filled in. */
    @Test
    fun newCardDataKeepsWhatWasOnScreen() {
        launch()
        rule.waitFor("Log a past match")
        pickLegend("Your legend", "Garen")
        rule.runOnUiThread { CardUpdates.version.value++ }; rule.waitForIdle()
        rule.onNode(hasText("Garen")).assertExists()
        // The library shows the new data.
        click("Cards")
        rule.waitFor("cards", substring = true)
        val name = Cards.search(CardQuery()).first().name
        val json = context.assets.open("cards/cards.json").bufferedReader().use { it.readText() }
        try {
            rule.runOnUiThread { Cards.install(json.replace("\"$name\"", "\"Aaa New Name\"")); CardUpdates.version.value++ }
            rule.waitForIdle()
            rule.waitUntilAtLeastOneExists(hasContentDescription("Card Aaa New Name"), 5_000)
        } finally { Cards.install(json) }
    }

    /** Android's own back (gesture or button). */
    private fun systemBack() { scenario!!.onActivity { it.onBackPressedDispatcher.onBackPressed() }; rule.waitForIdle() }

    /** Back takes one step: from the champions to the legends, and from what's open in the deck tray to the page. */
    @Test
    fun backInTheDeckBuilder() {
        launch()
        rule.waitFor("Log a past match")
        click("Decks"); click("+ New deck")
        type("Search legends", "Kai'Sa")
        rule.onAllNodes(hasContentDescription("Legend", substring = true)).onFirst().performClick(); rule.waitForIdle()
        rule.waitFor("Chosen champion")
        systemBack()
        rule.waitFor("Legend")
        rule.onNode(hasText("Chosen champion")).assertDoesNotExist()
        systemBack()
        rule.waitFor("+ New deck")

        val deck = DeckRules.newDeck(Cards.bySlug("iron-revenant")!!, Cards.bySlug("mordekaiser-twice-slain")!!, "My deck")
        val id = runBlocking(Dispatchers.IO) { DeckStore(AppDb.get(context).decks()).save(deck) }.id
        rule.waitFor("My deck")
        vm { it.push(Screen.DeckDetail(id)); it.push(Screen.DeckAddCards(id)) }
        rule.onNode(hasContentDescription("Expand tray")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Change champion")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Champion Mordekaiser", substring = true) and hasContentDescription("chosen", substring = true)).assertExists()
        systemBack()
        rule.onNode(hasContentDescription("chosen", substring = true)).assertDoesNotExist()
        rule.onNode(hasContentDescription("Shrink tray")).assertExists()
        systemBack()
        rule.onNode(hasContentDescription("Expand tray")).assertExists()
        // The filters lie over the tray, also over a pulled-up one.
        rule.onNode(hasContentDescription("Expand tray")).performClick(); rule.waitForIdle()
        vm { it.kept(Screen.DeckAddCards(id), "filters") { MutableStateFlow(false) }.value = true }
        rule.onNode(hasContentDescription("Resize filters")).assertExists()
        systemBack()
        rule.onNode(hasContentDescription("Resize filters")).assertDoesNotExist()
        rule.onNode(hasContentDescription("Shrink tray")).assertExists()
        systemBack(); systemBack()
        vm { assertEquals(listOf<Screen>(Screen.DeckDetail(id)), it.stack.value) }
    }

    /** At the table, back closes the dice and the extras; the match goes on. */
    @Test
    fun backAtTheTable() {
        launch()
        click("Start")
        rule.waitFor("Who goes first?")
        click("Roll")
        rule.onNode(hasContentDescription("Start game")).assertExists()
        systemBack()
        rule.onNode(hasContentDescription("Start game")).assertDoesNotExist()
        rule.waitFor("Who goes first?")
        click("You")
        rule.onNode(hasContentDescription("Show You extras")).performTouchInput { click(Offset(80f, centerY)) }; rule.waitForIdle()
        rule.onNode(hasContentDescription("Hide You extras")).assertExists()
        systemBack()
        rule.onNode(hasContentDescription("Show You extras")).assertExists()
        scenario!!.onActivity { assertFalse(it.isFinishing) }
        vm { assertEquals(1, it.active.value!!.games.size) }
    }

    /** Going back finds a page as it was left: its tab, what was picked, how far it was scrolled. */
    @Test
    fun backFindsThePageAsItWas() {
        seedHistory()
        launch()
        pickLegend("Their legend", "Jinx")
        click("Log a past match")
        systemBack()
        rule.onNode(hasText("Jinx")).assertExists()
        click("Matches")
        click("Legends")
        val legend = Stats.byMyLegend(saved()).first().legend
        rule.onAllNodes(hasText(legend)).onLast().performClick(); rule.waitForIdle()
        vm { assertEquals(listOf<Screen>(Screen.LegendDetail(legend)), it.stack.value) }
        systemBack()
        rule.onNode(hasText("November 2026")).assertDoesNotExist()
        rule.onAllNodes(hasText(legend)).onLast().assertExists()
        // A page that was left starts fresh: nothing of an earlier visit to "Log a match".
        systemBack()
        rule.onNode(hasText("Jinx")).assertExists()
        click("Log a past match")
        click("Won")
        rule.waitFor("Game 2")
        systemBack()
        click("Log a past match")
        rule.onNode(hasText("Game 2")).assertDoesNotExist()
    }

    /** Two quick taps on the arrow go back once, and a deleted deck or match is never what back leads to. */
    @Test
    fun backNeverSkipsOrLandsOnNothing() {
        seedHistory()
        val deck = DeckRules.newDeck(Cards.bySlug("iron-revenant")!!, Cards.bySlug("mordekaiser-twice-slain")!!, "My deck")
        val id = runBlocking(Dispatchers.IO) { DeckStore(AppDb.get(context).decks()).save(deck) }.id
        val match = saved().first().id
        launch()
        rule.waitFor("Log a past match")
        click("Decks")
        rule.waitFor("My deck")
        vm { it.push(Screen.DeckDetail(id)); it.push(Screen.CardDetail("iron-revenant")) }
        rule.mainClock.autoAdvance = false
        repeat(2) { rule.onAllNodes(hasContentDescription("Back")).onLast().performTouchInput { click() }; rule.mainClock.advanceTimeBy(60) }
        rule.mainClock.autoAdvance = true; rule.waitForIdle()
        vm { assertEquals(listOf<Screen>(Screen.DeckDetail(id)), it.stack.value) }

        // Deck › match › the same deck, deleted there.
        vm { it.push(Screen.MatchDetail(match)); it.push(Screen.DeckDetail(id)); it.deleteDeck(id) }
        rule.waitUntil(10_000) { var left = 0; scenario!!.onActivity { a -> left = ViewModelProvider(a)[MainViewModel::class.java].stack.value.size }; left == 1 }
        vm { assertEquals(listOf<Screen>(Screen.MatchDetail(match)), it.stack.value) }
        systemBack()
        rule.waitFor("+ New deck")
    }

    /** Filters set in the library don't hide everything on a deck's add-cards page. */
    @Test
    fun libraryFiltersStayOutOfTheDeck() {
        launch()
        rule.waitFor("Log a past match")
        val deck = DeckRules.newDeck(Cards.bySlug("iron-revenant")!!, Cards.bySlug("mordekaiser-twice-slain")!!, "My deck")
        val id = runBlocking(Dispatchers.IO) { DeckStore(AppDb.get(context).decks()).save(deck) }.id
        click("Cards")
        click("Legends")
        rule.waitFor("cards", substring = true)
        vm { it.selectTab(Tab.Decks); it.push(Screen.DeckDetail(id)); it.push(Screen.DeckAddCards(id)) }
        rule.onNode(hasText("No cards")).assertDoesNotExist()
        // Its own search stays while a card page is open on top, and the library keeps its filter.
        type("Search cards", "a")
        vm { it.push(Screen.CardDetail("iron-revenant")) }
        vm { it.back() }
        rule.onNode(hasSetTextAction() and hasText("a")).assertExists()
        vm { it.selectTab(Tab.Cards); assertEquals(CardType.LEGENDS, it.cardSearch.value.type); assertEquals("", it.cardSearch.value.text) }
    }

    /** An edit that changes nothing doesn't count as one (decks are listed by their last edit). */
    @Test
    fun anEditThatChangesNothingIsNotAnEdit() {
        launch()
        rule.waitFor("Log a past match")
        val store = DeckStore(AppDb.get(context).decks())
        val id = runBlocking(Dispatchers.IO) { store.save(DeckRules.newDeck(Cards.bySlug("iron-revenant")!!, Cards.bySlug("mordekaiser-twice-slain")!!).copy(updatedAt = 5)) }.id
        click("Decks")
        // The saved deck reaches the screen a moment later (the empty list says "deck" too).
        rule.waitUntil(10_000) { var there = false; vm { there = it.deck(id) != null }; there }
        vm { m -> m.editDeck(id) { it }; assertEquals(5L, m.deck(id)!!.updatedAt) }
    }

    /**
     * The match menu (dark panel) and abandoning a best of 3 after game 1, keeping it: the finished game
     * stays, the game in progress and the one after are "not played", and it has no winner.
     */
    @Test
    fun abandonAndSaveABestOfThree() {
        launch()
        pickLegend("Your legend", "Ahri"); pickLegend("Their legend", "Jinx")
        click("Start"); click("You")
        press("You", "Hold", 8)
        rule.waitFor("You win game 1")
        rule.onNode(hasText("Jinx", substring = true)).performClick(); rule.waitForIdle()
        press("Jinx", "Conquer", 2)
        rule.onNode(hasContentDescription("Match options")).performClick(); rule.waitForIdle()
        screenShot("match_menu")
        click("Abandon match")
        rule.waitFor("1 game finished")
        screenShot("abandon_prompt")
        click("Save match")
        rule.waitUntil(10_000) { saved().isNotEmpty() }
        val m = saved().single()
        assertTrue(m.abandoned)
        assertEquals(1, m.games.size)
        assertEquals(2, MatchRules.notPlayed(m))
        assertEquals(0, Stats.record(listOf(m)).total)
        rule.waitUntilAtLeastOneExists(hasContentDescription("Abandoned"), 10_000); rule.waitForIdle()
        rule.onNode(hasContentDescription("Abandoned")).assertExists()
        shot("history_abandoned")
        rule.onNode(hasContentDescription("Abandoned")).performClick(); rule.waitForIdle()
        rule.waitFor("Abandoned")
        shot("match_abandoned")
        rule.onNode(hasScrollAction()).performScrollToNode(hasText("Game 3"))
        rule.onAllNodes(hasText("Not played")).assertCountEquals(2)
        shot("match_abandoned_games")
    }

    @Test
    fun historyAndStats() {
        seedHistory()
        launch()
        click("Matches")
        rule.waitFor("November 2026")
        shot("11_matches")

        // The legend stats live in the Matches tab now.
        click("Legends")
        rule.waitFor("Ahri")
        shot("12_legends")
        click("Against")
        rule.waitFor("vs Jinx")
        shot("13_against")
        click("Fields")
        rule.waitFor("Yours")
        shot("14b_battlefields")

        click("Legends")
        click("Ahri")
        rule.waitFor("best run")
        shot("15_legend_detail")
    }

    @Test
    fun logAPastMatch() {
        launch()
        click("Log a past match")
        rule.waitFor("Log a match")
        pickLegend("Your legend", "Diana")
        pickLegend("Their legend", "Irelia")
        click("Won")
        rule.waitFor("Game 2")
        rule.onAllNodes(hasText("Lost"))[1].scrollIfNeeded().performClick(); rule.waitForIdle()
        rule.waitFor("Game 3")
        rule.onAllNodes(hasText("Won"))[2].scrollIfNeeded().performClick(); rule.waitForIdle()
        shot("16_log_match")
        click("Save")
        rule.waitFor("Log a past match")
        val m = saved().single()
        assertTrue(m.logged)
        assertEquals(listOf(Outcome.WIN, Outcome.LOSS, Outcome.WIN), m.games.map { it.outcome })
        assertEquals("Diana", m.myLegend)
    }

    @Test
    fun backgroundDarknessSetting() {
        launch()
        click("Settings")
        rule.waitFor("Score background")
        shot("19_settings")
        rule.onNode(hasContentDescription("Background darkness"))
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.9f) }
        rule.waitForIdle()
        rule.waitFor("90%")
        shot("19b_settings_darker")
        // Kept after the app restarts.
        scenario?.close()
        launch()
        click("Settings")
        rule.waitFor("90%")
        // Lightest allowed is the veil that passed the readability check.
        assertEquals(0.66f to 0.24f, Veil.alphas(0f))
        assertEquals(Veil.alphas(0f), Veil.alphas(-1f))
    }

    /** Back up from Settings, lose everything, restore; then a damaged file. The phone's file picker is faked. */
    @Test
    fun backUpAndRestore() {
        val file = File(context.cacheDir, "RiftTracker.json")
        fun state(label: String) = rule.waitUntil(10_000) {
            rule.onAllNodes(hasContentDescription("Backup $label"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        /** Taps [button] and answers the file picker it opens with [file]. */
        fun pick(button: String, action: String) {
            click(button)
            scenario!!.onActivity { a ->
                val asked = shadowOf(a).nextStartedActivityForResult
                assertEquals(action, asked.intent.action)
                shadowOf(a).receiveResult(asked.intent, Activity.RESULT_OK, Intent().setData(Uri.fromFile(file)))
            }
            rule.waitForIdle()
        }
        val decks = DeckStore(AppDb.get(context).decks())
        runBlocking(Dispatchers.IO) {
            val d = decks.save(Deck(name = "Void", legend = "daughter-of-the-void", updatedAt = NOW))
            CollectionStore(AppDb.get(context).collection()).change(listOf(Owned("p1", "iron-revenant", "RAD-170", 3)), NOW)
            repeat(2) { store.save(MatchRules.logged(Format.BO1, "Kai'Sa", "Jinx", listOf(Outcome.WIN), listOf(null), NOW - it).copy(deck = d)) }
        }
        launch()
        click("Settings")
        rule.waitFor("Backup")
        state("2 matches · 1 deck · 3 cards")
        pick("Back up", Intent.ACTION_CREATE_DOCUMENT)
        state("Backed up")
        shot("19i_settings_backed_up")
        pick("Restore", Intent.ACTION_OPEN_DOCUMENT)
        state("Nothing to add")

        val before = saved()
        runBlocking(Dispatchers.IO) { AppDb.get(context).clearAllTables() }
        rule.waitForIdle()
        pick("Restore", Intent.ACTION_OPEN_DOCUMENT)
        rule.waitFor("Restore this backup?")
        rule.onNode(hasText("Adds 2 matches · 1 deck · 3 cards")).assertExists()
        screenShot("19j_restore_prompt")
        click("Cancel")
        assertEquals(0, saved().size)
        pick("Restore", Intent.ACTION_OPEN_DOCUMENT)
        rule.waitFor("Restore this backup?")
        confirm("Restore")
        state("Restored")
        assertEquals(before.map { it.copy(id = 0) }, saved().map { it.copy(id = 0) })
        assertEquals("Void", runBlocking(Dispatchers.IO) { decks.all.first() }.single().name)
        assertEquals(3, runBlocking(Dispatchers.IO) { CollectionStore(AppDb.get(context).collection()).all.first() }.copies)

        file.writeText(file.readText().dropLast(20))
        pick("Restore", Intent.ACTION_OPEN_DOCUMENT)
        state("This file is damaged")
        shot("19k_settings_backup_damaged")
        assertEquals(2, saved().size)
    }

    @Test
    fun themeSetting() {
        launch()
        click("Settings")
        rule.waitFor("Theme")
        // Card data: built in until OpenRift sends something newer; "Check now" asks right away.
        // The check the app starts when it opens may still be running ("Checking…"): wait for it.
        fun waitForBuiltIn() = rule.waitUntil(10_000) {
            rule.onAllNodes(hasContentDescription("Cards Built in"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        waitForBuiltIn()
        rule.onNode(hasContentDescription("Cards Built in"), useUnmergedTree = true).performScrollTo()
        shot("19h_settings_cards")
        click("Check now")
        waitForBuiltIn()
        val other = if (this is AppDarkTest) "Light" else "Dark"
        click(other)
        rule.waitForIdle()
        shot("19c_settings_theme_switched")
        // Kept after the app restarts, and the whole app uses it.
        scenario?.close()
        launch()
        rule.waitForIdle()
        shot("19d_new_match_theme_switched")
        // The app now draws with the other palette (dark text on light, or the reverse).
        val inkIsLight = C.Ink.red + C.Ink.green + C.Ink.blue > 1.5f
        assertEquals(other == "Dark", inkIsLight)
    }

    /** Records the side track's pop frame by frame (screenshots/anim/), for checking the animation. */
    @Test
    fun pointPopAnimationFrames() {
        if (prefix.isNotEmpty()) return // once is enough
        launch()
        rule.waitFor("Log a past match")
        pickLegend("Your legend", "Riven")
        pickLegend("Their legend", "Mordekaiser")
        click("Start")
        rule.waitFor("Who goes first?")
        click("You")
        press("You", "Hold"); press("You", "Conquer")
        rule.mainClock.autoAdvance = false
        var frame = 0
        fun frames(count: Int) = repeat(count) {
            rule.onRoot().captureRoboImage("screenshots/anim/pop_%03d.png".format(frame++))
            rule.mainClock.advanceTimeBy(20)
        }
        frames(4)
        // Scoring: the button squishes, the number rolls up, the point pops onto the track.
        clock.addAndGet(40_000)
        val ability = rule.onNode(hasContentDescription("You Ability"))
        ability.performTouchInput { down(center) }
        frames(6)
        ability.performTouchInput { up() }
        frames(26)
        clock.addAndGet(40_000)
        rule.onNode(hasContentDescription("You Hold")).performClick()
        frames(30)
        // Taking a point off (tap the score): the number rolls down.
        clock.addAndGet(40_000)
        rule.onNode(hasContentDescription("You score 4")).performClick()
        frames(30)
        rule.mainClock.autoAdvance = true
        rule.onNode(hasContentDescription("You score 3")).assertExists()
    }

    /** Records screen changes, the score chart drawing in and win rates counting up (screenshots/anim/). */
    @Test
    fun screenAnimationFrames() {
        if (prefix.isNotEmpty()) return
        seedHistory()
        launch()
        rule.waitFor("Log a past match")
        rule.mainClock.autoAdvance = false
        var frame = 0
        fun frames(count: Int) = repeat(count) {
            rule.onRoot().captureRoboImage("screenshots/anim/screens_%03d.png".format(frame++))
            rule.mainClock.advanceTimeBy(20)
        }
        fun tap(node: SemanticsNodeInteraction, count: Int) { node.performClick(); frames(count) }
        frames(3)
        tap(rule.onNode(hasText("Matches")), 14)          // tab: crossfade
        tap(rule.onAllNodes(hasContentDescription("vs Garen"))[0], 40)   // open a match: slide in, chart draws in
        tap(rule.onNode(hasContentDescription("Back")), 20) // back: slide out
        tap(rule.onNode(hasText("Legends")), 40)           // tab: crossfade, win rates count up
        tap(rule.onNode(hasText("Ahri")), 42)              // legend: slide in, big win rate counts up
        rule.mainClock.autoAdvance = true
        rule.waitFor("best run")
    }

    /**
     * Records the table's motion (screenshots/anim/): a match starting (the halves meet, the seam snaps in), a win and its
     * undo (nothing may pop), the undo arrow, saving (the halves part over Matches, where the match arrives).
     */
    @Test
    fun tableAnimationFrames() {
        if (prefix.isNotEmpty()) return
        seedHistory()
        launch()
        pickLegend("Your legend", "Riven"); pickLegend("Their legend", "Mordekaiser")
        click("Best of 1")
        settleImages()
        fun frames(name: String, count: Int, action: () -> Unit) {
            rule.mainClock.autoAdvance = false
            action()
            repeat(count) { i -> rule.onRoot().captureRoboImage("screenshots/anim/${name}_%03d.png".format(i)); rule.mainClock.advanceTimeBy(32) }
            rule.mainClock.autoAdvance = true
            rule.waitForIdle()
        }
        frames("table_start", 20) { rule.onNode(hasText("Start")).performClick() }
        click("You")
        press("Mordekaiser", "Hold", 3); press("You", "Conquer", 7)
        clock.addAndGet(40_000)
        frames("table_win", 36) { rule.onNode(hasContentDescription("You Hold")).performClick() }
        frames("table_undo", 24) { rule.onNode(hasContentDescription("Undo")).performClick() }
        rule.onNode(hasContentDescription("You score 7")).assertExists()
        press("You", "Hold")
        frames("table_save", 36) { rule.onNode(hasText("Save match")).performClick() }
        rule.waitUntilAtLeastOneExists(hasContentDescription("vs Mordekaiser"), 10_000)
    }

    /** Records the library's and a deck's motion (screenshots/anim/): a card's page growing out of its picture and back, filtering, a deck's views. */
    @Test
    fun cardAnimationFrames() {
        if (prefix.isNotEmpty()) return
        launch()
        fun frames(name: String, count: Int, action: () -> Unit) {
            rule.mainClock.autoAdvance = false
            action()
            repeat(count) { i -> rule.onRoot().captureRoboImage("screenshots/anim/${name}_%03d.png".format(i)); rule.mainClock.advanceTimeBy(32) }
            rule.mainClock.autoAdvance = true
            rule.waitForIdle()
        }
        frames("tabs", 10) { rule.onNode(hasText("Cards")).performClick() }
        settleImages()
        frames("card_open", 16) { rule.onAllNodes(hasContentDescription("Card ", substring = true))[4].performClick() }
        settleImages()
        frames("card_back", 16) { rule.onNode(hasContentDescription("Back")).performClick() }
        frames("card_filter", 16) { rule.onNode(hasText("Spells")).performClick() }
        click("Decks"); click("Import"); type("Deck code or list", "CIAAAAAAAAAQCAAAA4AACAIAABMQAAILAAAAICIMDMOVOX3AM5UHIAIDAAACO6XYAEAQKAAABX3QDGACUABKIAQAAEBQAAAWDBOQCAQAABMHE"); confirm("Import"); rule.waitFor("Imported deck")
        settleImages()
        frames("deck_list", 18) { rule.onNode(hasContentDescription("List view", substring = true)).performClick() }
        frames("deck_grid", 18) { rule.onNode(hasContentDescription("Grid view", substring = true)).performClick() }
        frames("deck_unstacked", 18) { rule.onNode(hasContentDescription("Stacked", substring = true)).performClick() }
    }

    /** Records the dice for who goes first (screenshots/anim/roll_*): thrown, rolling, settled, tap back to the board. */
    @Test
    fun highRollFrames() {
        if (prefix.isNotEmpty()) return
        launch()
        pickLegend("Your legend", "Kai'Sa"); pickLegend("Their legend", "Mordekaiser")
        click("Best of 1")
        click("Start")
        rule.waitFor("Who goes first?")
        rule.mainClock.autoAdvance = false
        var frame = 0
        fun frames(count: Int, step: Long = 40) = repeat(count) {
            captureScreenRoboImage("screenshots/anim/roll_%03d.png".format(frame++))
            rule.mainClock.advanceTimeBy(step)
        }
        frames(3)
        rule.onNode(hasText("Roll")).performClick()
        frames(110)                    // 4.4 s: thrown in, bouncing, tumbling, settling, the winner lights up
        frames(12, 100)                // stars keep twinkling
        rule.onNode(hasContentDescription("Start game")).performTouchInput { click(Offset(centerX, height * 0.75f)) }
        frames(14)                     // fade back to the board
        rule.mainClock.autoAdvance = true
        rule.waitUntilAtLeastOneExists(hasContentDescription("You score 0"), 5_000)
    }

    /** The round + on the deck page. */
    private fun addCards() { rule.onNode(hasContentDescription("Add cards")).performSemanticsAction(SemanticsActions.OnClick); rule.waitForIdle() }

    /** The deck page's List / Grid / Stacked buttons ("List view", "Grid view", "Stacked"). */
    private fun deckView(button: String) { rule.onNode(hasContentDescription(button, substring = true)).performClick(); rule.waitForIdle() }

    /** Picks a group or sort option from the deck page's menu. */
    private fun groupSort(option: String) {
        rule.onNode(hasContentDescription("Group and sort")).performClick(); rule.waitForIdle()
        rule.onAllNodes(hasText(option, substring = true)).onLast().performClick(); rule.waitForIdle()
    }

    /** Card images load off the main thread; give them a moment before a screenshot. */
    private fun settleImages() { repeat(3) { Thread.sleep(250); rule.mainClock.advanceTimeBy(50); rule.waitForIdle() } }

    @Test
    fun cardLibrary() {
        launch()
        click("Cards")
        rule.waitFor("Search cards")
        settleImages()
        shot("20_cards")
        // Typing offers matching tags and keywords; a tap makes one a filter and clears the box.
        type("Search cards", "ion")
        rule.onNode(hasContentDescription("Filter Ionia")).assertExists()
        settleImages()
        shot("20a_card_suggestions")
        rule.onNode(hasContentDescription("Filter Ionia")).performClick(); rule.waitForIdle()
        rule.waitFor("${Cards.search(CardQuery(tags = setOf("Ionia"))).size} cards")
        rule.onNode(hasContentDescription("Remove Ionia")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Fury filter")).performClick()
        rule.onNode(hasContentDescription("Mind filter")).performClick()
        click("Units")
        // Might between 4 and 6 by dragging across the numbers, and Shield from the tag field.
        click("+ Filters")
        rule.onNode(hasContentDescription("Might 4")).performTouchInput {
            // One move past the slop, then the finger lifts two numbers further along.
            down(center); moveBy(Offset(width * 0.9f, 0f)); updatePointerBy(0, Offset(width * 1.1f, 0f)); up()
        }
        rule.waitForIdle()
        rule.onNode(hasContentDescription("Might 6 on")).assertExists()
        rule.onNode(hasContentDescription("Might 7")).assertExists()
        val tagField = hasSetTextAction() and hasContentDescription("Add tag or keyword")
        rule.onNode(hasContentDescription("Add Tank")).assertDoesNotExist() // nothing offered until it's used
        rule.onNode(tagField).performScrollTo().performTextInput("shi"); rule.waitForIdle()
        screenShot("20c_card_tag_field")
        rule.onNode(hasContentDescription("Add Shield")).performClick(); rule.waitForIdle()
        val q = CardQuery(
            domains = setOf(Domain.FURY, Domain.MIND), type = CardType.UNITS,
            numbers = mapOf(Stat.MIGHT to 4..6), keywords = setOf("Shield"),
        )
        val expected = Cards.search(q)
        assertTrue("some Fury/Mind units with might 4-6 and Shield", expected.isNotEmpty())
        assertTrue(expected.all { it.might in 4..6 && "Shield" in it.keywords })
        rule.waitFor("Show ${expected.size} cards")
        rule.onNode(hasContentDescription("Take out Shield")).assertExists()
        screenShot("20c_card_filters")
        click("Show ${expected.size} cards")
        rule.onNode(hasContentDescription("Remove Might 4–6")).assertExists()
        rule.onNode(hasContentDescription("Remove Shield")).assertExists()
        rule.waitFor("${expected.size} cards")
        rule.onNode(hasContentDescription("Card ${expected.first().name}")).assertExists()
        settleImages()
        shot("20b_cards_filtered")
        // Removing a token widens the search again.
        rule.onNode(hasContentDescription("Remove Shield")).performClick(); rule.waitForIdle()
        rule.waitFor("${Cards.search(q.copy(keywords = emptySet())).size} cards")
        rule.onNode(hasContentDescription("Card ${expected.first().name}")).performClick(); rule.waitForIdle()
        rule.waitFor("Cost")
        settleImages()
        shot("21_card")
        rule.onNode(hasContentDescription("Back")).performClick(); rule.waitForIdle()
        // Filters are kept after looking at a card.
        rule.onNode(hasContentDescription("Fury filter on")).assertExists()
        rule.onNode(hasContentDescription("Remove Might 4–6")).assertExists()
        // Tapping numbers: one, a second for a range, one of them again for just that one, and off.
        click("+ Filters")
        click("Clear all")
        fun number(v: Int) { rule.onNode(hasContentDescription("Energy $v") or hasContentDescription("Energy $v on")).performScrollTo().performClick(); rule.waitForIdle() }
        fun energy(expected: IntRange?) = vm { assertEquals(expected, it.cardSearch.value.numbers[Stat.ENERGY]) }
        number(2); energy(2..2); number(4); energy(2..4); number(3); energy(3..3); number(3); energy(null)
        // Two regions are alternatives; sets and rules text narrow it.
        rule.onNode(tagField).performScrollTo().performTextInput("frel"); rule.waitForIdle()
        rule.onNode(hasContentDescription("Add Freljord")).performClick(); rule.waitForIdle()
        rule.onNode(tagField).performTextInput("ion"); rule.waitForIdle()
        rule.onNode(tagField).performImeAction(); rule.waitForIdle() // Done picks the first match
        vm { assertEquals(setOf("Freljord", "Ionia"), it.cardSearch.value.tags) }
        rule.onNode(hasContentDescription("Set Unleashed")).performScrollTo().performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Add Tank")).assertDoesNotExist() // put away again
        type("Rules text, e.g. draw 2", "draw")
        // The sheet resizes by dragging its handle.
        val topBefore = rule.onNode(hasText("Clear all")).fetchSemanticsNode().boundsInWindow.top
        rule.onNode(hasText("Filters")).performTouchInput { swipeUp(startY = centerY, endY = centerY - 300f) }; rule.waitForIdle()
        val topAfter = rule.onNode(hasText("Clear all")).fetchSemanticsNode().boundsInWindow.top
        assertTrue("dragging up makes the sheet taller ($topBefore -> $topAfter)", topAfter < topBefore - 100)
        screenShot("20d_card_text_tags")
        val n = Cards.search(CardQuery(domains = q.domains, type = q.type, rulesText = "draw", tags = setOf("Freljord", "Ionia"), sets = setOf("Unleashed"))).size
        assertTrue("some cards left", n > 1)
        click("Show $n cards")
        rule.onNode(hasContentDescription("Remove Text: “draw”")).assertExists()
        rule.onNode(hasContentDescription("Remove Freljord")).assertExists()
        rule.onNode(hasContentDescription("Remove Unleashed")).assertExists()
    }

    /** Typing a number or a rules word offers filters while the cards stay; a search without cards says what to drop. */
    @Test
    fun cardSearchUnderstandsWhatYouType() {
        launch()
        click("Cards")
        rule.waitFor("${Cards.all.size} cards")
        type("Search cards", "4")
        rule.waitFor("${Cards.all.size} cards")
        settleImages(); shot("20e_card_number_typed")
        rule.onNode(hasContentDescription("Filter Might 4")).performClick(); rule.waitForIdle()
        rule.waitFor("${Cards.all.count { it.might == 4 }} cards")
        type("Search cards", "tank")
        rule.onNode(hasContentDescription("Filter Tank")).performClick(); rule.waitForIdle()
        vm { assertEquals(CardQuery(numbers = mapOf(Stat.MIGHT to 4..4), keywords = setOf("Tank")), it.cardSearch.value) }
        // Tank is on units only: as a spell there's nothing, and either filter can be dropped.
        click("Spells")
        rule.waitFor("No cards")
        shot("20f_no_cards")
        rule.onNode(hasContentDescription("Drop Spells")).performClick(); rule.waitForIdle()
        rule.waitFor("${Cards.all.count { it.might == 4 && "Tank" in it.keywords }} cards")
        type("Search cards", "zzzz")
        rule.waitFor("No cards")
        rule.onNode(hasContentDescription("Clear search")).performClick(); rule.waitForIdle()
        rule.waitFor("${Cards.all.count { it.might == 4 && "Tank" in it.keywords }} cards")
    }

    /** Records browsing the card library (screenshots/anim/cards_*). */
    @Test
    fun cardLibraryFrames() {
        if (prefix.isNotEmpty()) return
        launch()
        click("Cards")
        rule.waitFor("Search cards")
        settleImages()
        rule.mainClock.autoAdvance = false
        var frame = 0
        fun frames(count: Int, settle: Boolean = false) = repeat(count) {
            if (settle && it % 4 == 0) Thread.sleep(120)
            rule.onRoot().captureRoboImage("screenshots/anim/cards_%03d.png".format(frame++))
            rule.mainClock.advanceTimeBy(20)
        }
        frames(10)
        rule.onNode(hasContentDescription("Calm filter")).performClick(); frames(8, true)
        rule.onNode(hasText("Units")).performClick(); frames(14, true)
        rule.onNode(hasContentDescription("Card Entrenched Boar")).performClick(); frames(34, true)
        rule.onNode(hasContentDescription("Back")).performClick(); frames(24, true)
        rule.mainClock.autoAdvance = true
    }

    @Test
    fun accentColour() {
        launch()
        click("Settings")
        rule.waitFor("Accent")
        // A preset, then a custom hue behind "+".
        rule.onNode(hasContentDescription("Accent Lavender")).performScrollTo().performClick(); rule.waitForIdle()
        assertEquals(Accents.presets.first { it.first == "Lavender" }.second, C.Accent)
        rule.onNode(hasContentDescription("Accent Lavender on")).assertExists()
        shot("19e_settings_accent")
        rule.onAllNodes(hasContentDescription("Accent hue")).assertCountEquals(0)
        rule.onNode(hasContentDescription("Custom accent")).performScrollTo().performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Accent hue")).performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(200f / 360f) }
        rule.waitForIdle()
        assertEquals(Accents.fromHue(200f), C.Accent)
        shot("19g_settings_accent_custom")
        // Kept after a restart, and used across the app (the tab bar's pill).
        scenario?.close()
        launch()
        rule.waitFor("Log a past match")
        assertEquals(Accents.fromHue(200f).toArgb(), C.Accent.toArgb())
        shot("19f_new_match_accent")
    }

    @Test
    fun deckBuilder() {
        launch()
        click("Decks")
        rule.waitFor("+ New deck")
        shot("22_decks_empty")
        click("+ New deck")
        type("Search legends", "Kai")
        rule.onNode(hasContentDescription("Legend Daughter of the Void")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Champion Kai'Sa, Survivor")).performClick(); rule.waitForIdle()
        settleImages()
        shot("23_new_deck")
        click("Start building")
        rule.waitFor("Kai'Sa deck")
        rule.onNode(hasContentDescription("Main 1 of 40")).assertExists()
        // Add cards from the library: only Fury/Mind cards are offered; tapping adds a copy.
        addCards()
        rule.waitFor("Search cards")
        val legend = Cards.all.first { it.name == "Daughter of the Void" }
        val champion = Cards.all.first { it.name == "Kai'Sa, Survivor" }
        val probe = DeckRules.newDeck(legend, champion)
        val picks = Cards.all
            .filter { DeckRules.allowed(probe, it) && !it.isChampion && !DeckRules.isSignature(it) && (it.energy ?: 9) <= 3 }
            .distinctBy { it.name }.let { all -> listOf(all.first { (it.power ?: 0) > 0 && it.energy == 2 }) + all.filter { (it.energy ?: 0) == 2 && (it.power ?: 0) == 0 }.take(1) + all.filter { it.energy == 3 }.take(1) }
        picks.forEach { c ->
            rule.onNode(hasSetTextAction() and hasText("Search cards", substring = true)).performTextClearance()
            type("Search cards", c.name)
            repeat(4) { rule.onNode(hasContentDescription("Card ${c.name}")).performClick(); rule.waitForIdle() }
            rule.onNode(hasContentDescription("3 in deck")).assertExists()
        }
        // The tray shows the deck while adding. Tapping a card there turns its count into − / +:
        // − takes a copy back out, + puts it back (greyed at the copy limit).
        rule.onNode(hasContentDescription("Tray card ${picks.last().name}, 3")).performClick(); rule.waitForIdle()
        settleImages()
        shot("24b_tray_stepper")
        // Frames of the count turning into the stepper (anim/tray_*, for a GIF): close it, then tap again.
        rule.onNode(hasContentDescription("Tray card ${picks.last().name}, 3")).performClick(); rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.onNode(hasContentDescription("Tray card ${picks.last().name}, 3")).performClick()
        repeat(18) { i -> rule.onRoot().captureRoboImage("screenshots/anim/tray_%03d.png".format(i)); rule.mainClock.advanceTimeBy(20) }
        rule.mainClock.autoAdvance = true; rule.waitForIdle()
        rule.onNode(hasContentDescription("Add one ${picks.last().name}")).assertDoesNotExist() // at the limit
        rule.onNode(hasContentDescription("Remove one ${picks.last().name}")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("2 in deck")).assertExists()
        rule.onNode(hasContentDescription("Add one ${picks.last().name}")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Tray card ${picks.last().name}, 3")).assertExists()
        // Long press a library card and drag it onto the tray: it's added, and sorts into its pile.
        val dragMe = Cards.all.first { DeckRules.allowed(probe, it) && !it.isChampion && it.energy == 1 && it !in picks }
        rule.onNode(hasSetTextAction() and hasText("Search cards", substring = true)).performTextClearance()
        type("Search cards", dragMe.name)
        val from = rule.onNode(hasContentDescription("Card ${dragMe.name}")).fetchSemanticsNode().boundsInRoot.center
        val to = rule.onNode(hasContentDescription("Deck tray")).fetchSemanticsNode().boundsInRoot.center
        rule.onNode(hasContentDescription("Card ${dragMe.name}")).performTouchInput {
            down(center); advanceEventTime(800)
            repeat(10) { k -> moveTo(center + (to - from) * ((k + 1) / 10f)) }
        }
        rule.waitForIdle(); rule.onNode(hasContentDescription("Drop here")).assertExists()
        settleImages()
        shot("24c_tray_drag")
        rule.onNode(hasContentDescription("Card ${dragMe.name}")).performTouchInput { up() }; rule.waitForIdle()
        rule.onNode(hasContentDescription("Tray card ${dragMe.name}, 1")).assertExists()
        rule.onNode(hasContentDescription("Remove one ${dragMe.name}")).assertDoesNotExist()
        rule.onNode(hasContentDescription("Tray card ${dragMe.name}, 1")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Remove one ${dragMe.name}")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Tray card ${dragMe.name}", substring = true)).assertDoesNotExist()
        rule.onNode(hasSetTextAction() and hasText("Search cards", substring = true)).performTextClearance(); rule.waitForIdle()
        type("Search cards", picks.last().name)
        rule.onNode(hasContentDescription("Card ${picks.last().name}")).performClick(); rule.waitForIdle()
        // Dragging a tray card out of the tray takes a copy out; onto the Side tab moves it there.
        fun dragTray(name: String, n: Int, to: Offset) {
            // Press the card's visible strip (its top): lower down, the next card in the pile covers it.
            val box = rule.onNode(hasContentDescription("Tray card $name, $n")).fetchSemanticsNode().boundsInRoot
            val from = Offset(box.center.x, box.top + 12f)
            rule.onNode(hasContentDescription("Tray card $name, $n")).performTouchInput {
                val start = Offset(centerX, 12f)
                down(start); advanceEventTime(800)
                repeat(10) { k -> moveTo(start + (to - from) * ((k + 1) / 10f)) }
            }
            rule.waitForIdle()
        }
        val second = picks[1].name
        val outside = rule.onNode(hasContentDescription("Deck tray")).fetchSemanticsNode().boundsInRoot.let { Offset(it.center.x, it.top - 300f) }
        dragTray(second, 3, outside)
        rule.onNode(hasContentDescription("Drop to take one out")).assertExists()
        settleImages(); shot("24d_tray_drag_out")
        rule.onNode(hasContentDescription("Tray card $second, 3")).performTouchInput { up() }; rule.waitForIdle()
        rule.onNode(hasContentDescription("Tray card $second, 2")).assertExists()
        val sideTab = rule.onNode(hasContentDescription("Add to side")).fetchSemanticsNode().boundsInRoot.center
        dragTray(second, 2, sideTab)
        settleImages(); shot("24e_tray_drag_to_side")
        rule.onNode(hasContentDescription("Tray card $second, 2")).performTouchInput { up() }; rule.waitForIdle()
        rule.onNode(hasContentDescription("Tray card $second, 1")).assertExists()
        // Put the deck back as it was (10 main, nothing on the side): add one back, then the side copy out.
        // (Tap a tray card on its visible strip, as a finger would: lower down, the next card covers it.)
        fun tapTray(name: String, n: Int) { rule.onNode(hasContentDescription("Tray card $name, $n")).performTouchInput { click(Offset(centerX, 12f)) }; rule.waitForIdle() }
        rule.onNode(hasContentDescription("Add to side")).performClick(); rule.waitForIdle()
        tapTray(second, 1)
        rule.onNode(hasContentDescription("Remove one $second")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Add to main", substring = true)).performClick(); rule.waitForIdle()
        tapTray(second, 1)
        repeat(2) { rule.onNode(hasContentDescription("Add one $second")).performClick(); rule.waitForIdle() }
        rule.onNode(hasContentDescription("Tray card $second, 3")).assertExists()
        // The tray opens as a grid grouped by type; Stacks lays it out as piles by cost (cards fly over:
        // frames anim/tray_view_*), and pulled up by the handle the piles fan out (anim/tray_fan_*).
        rule.onNode(hasContentDescription("Grid, on")).assertExists()
        rule.onNode(hasContentDescription("Group by type")).assertExists()
        fun frames(name: String, n: Int, action: () -> Unit) {
            rule.mainClock.autoAdvance = false
            action()
            repeat(n) { i -> rule.onRoot().captureRoboImage("screenshots/anim/${name}_%03d.png".format(i)); rule.mainClock.advanceTimeBy(20) }
            rule.mainClock.autoAdvance = true; rule.waitForIdle()
        }
        frames("tray_view", 28) { rule.onNode(hasContentDescription("Stacks")).performClick() }
        rule.onNode(hasContentDescription("Stacks, on")).assertExists()
        frames("tray_fan", 30) { rule.onNode(hasContentDescription("Expand tray")).performClick() }
        settleImages(); shot("24f_tray_expanded")
        // One tap groups by cost only (and back).
        frames("tray_group", 28) { rule.onNode(hasContentDescription("Group by type")).performClick() }
        rule.onNode(hasContentDescription("Group by cost")).assertExists()
        rule.onNode(hasContentDescription("Tray card $second, 3")).assertExists()
        settleImages(); shot("24h_tray_by_cost")
        rule.onNode(hasContentDescription("Group by cost")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Grid")).performClick(); rule.waitForIdle()
        settleImages(); shot("24i_tray_grid_up")
        rule.onNode(hasContentDescription("Shrink tray")).performClick(); rule.waitForIdle()
        // Tap the champion to pick another one, and back.
        rule.onNode(hasContentDescription("Change champion")).performClick(); rule.waitForIdle()
        settleImages(); shot("24g_tray_champion")
        rule.onNode(hasContentDescription("Champion Kai'Sa, Survivor, chosen")).assertExists()
        rule.onNode(hasContentDescription("Champion Kai'Sa, Rebel")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Change champion")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Champion Kai'Sa, Rebel, chosen")).assertExists()
        rule.onNode(hasContentDescription("Champion Kai'Sa, Survivor")).performClick(); rule.waitForIdle()
        rule.onNode(hasSetTextAction() and hasText("Search cards", substring = true)).performTextClearance(); rule.waitForIdle()
        val offDomain = Cards.all.first { it.type == "unit" && it.domainList == listOf(Domain.CALM) }
        type("Search cards", offDomain.name)
        rule.onAllNodes(hasContentDescription("Card ${offDomain.name}")).assertCountEquals(0)
        rule.onNode(hasSetTextAction() and hasText("Search cards", substring = true)).performTextClearance(); rule.waitForIdle()
        settleImages()
        shot("24_deck_add_cards")
        doneAdding()
        rule.onNode(hasContentDescription("Main 10 of 40")).assertExists()
        settleImages()
        shot("25_deck_main")
        // Views of the main deck: it opens as a stacked grid (owner); Stacked off shows every copy.
        rule.onNode(hasContentDescription("Grid view, on")).assertExists()
        rule.onNode(hasContentDescription("Stacked, on")).assertExists()
        deckView("Stacked"); settleImages(); shot("25b_deck_grid")
        deckView("Stacked"); settleImages(); shot("25d_deck_grid_stacked")
        groupSort("Cost"); settleImages(); shot("25e_deck_stacked_by_cost")
        rule.onAllNodes(hasContentDescription("3 copies")).onFirst().performScrollTo(); settleImages(); shot("25f_deck_stacked_counts")
        rule.onNode(hasContentDescription("Group and sort")).performScrollTo().performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Cost, on")).assertExists()
        shot("25g_group_sort_menu")
        rule.onNode(hasContentDescription("Cost, on")).performClick(); rule.waitForIdle()
        deckView("Stacked"); deckView("List view"); groupSort("Type")
        // Runes (on the same page): + on Fury takes one from Mind; always 12.
        rule.onNode(hasContentDescription("More fury runes")).performScrollTo().performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("fury runes 7")).assertExists()
        rule.onNode(hasContentDescription("mind runes 5")).assertExists()
        shot("26_deck_runes")
        // Battlefields, further down the page, with their text.
        tap("+ Battlefield")
        type("Search battlefields", "Cosmic")
        rule.onNode(hasContentDescription("Battlefield Cosmic Vista")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Fields 1 of 3")).assertExists()
        settleImages()
        shot("27_deck_fields")
        // Stats at the bottom, match runes, copy as text
        rule.onNode(hasText("Power")).performScrollTo()
        rule.waitFor("Power")
        settleImages()
        shot("28_deck_stats")
        tap("Match")
        tap("Copy as text")
        val clip = (context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).primaryClip!!.getItemAt(0).text.toString()
        assertTrue(clip, clip.startsWith("Legend: Daughter of the Void"))
        assertTrue(clip.contains("3 ${picks.first().name}"))
        // Back on the list, the unfinished deck is labelled.
        rule.onNode(hasContentDescription("Back")).performSemanticsAction(SemanticsActions.OnClick); rule.waitForIdle()
        rule.waitFor("10/40")
        // Paste it back as a new deck.
        click("Import")
        rule.onNode(hasSetTextAction() and hasText("Deck code or list", substring = true)).performTextInput(clip); rule.waitForIdle()
        confirm("Import")
        rule.waitFor("Imported deck")
        rule.onNode(hasContentDescription("Main 10 of 40")).assertExists()
        rule.onNode(hasContentDescription("Back")).performClick(); rule.waitForIdle()
        settleImages()
        shot("29_decks")
        // Kept after a restart.
        scenario?.close()
        launch()
        click("Decks")
        rule.waitFor("Kai'Sa deck")
        rule.waitFor("Imported deck")
    }

    /** Records the deck builder's motion (screenshots/anim/deck_*): runes, adding cards, switching views. */
    @Test
    fun deckAnimationFrames() {
        if (prefix.isNotEmpty()) return
        launch()
        click("Decks"); click("+ New deck")
        type("Search legends", "Kai")
        rule.onNode(hasContentDescription("Legend Daughter of the Void")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Champion Kai'Sa, Survivor")).performClick(); rule.waitForIdle()
        click("Start building"); rule.waitFor("Kai'Sa deck")
        val legend = Cards.all.first { it.name == "Daughter of the Void" }
        val champion = Cards.all.first { it.name == "Kai'Sa, Survivor" }
        val probe = DeckRules.newDeck(legend, champion)
        val pool = Cards.all.filter { DeckRules.allowed(probe, it) && !it.isChampion && !DeckRules.isSignature(it) && (it.energy ?: 9) <= 5 }.distinctBy { it.name }
        var frame = 0
        fun frames(name: String, count: Int, settle: Boolean = false) = repeat(count) {
            if (settle && it % 3 == 0) Thread.sleep(100)
            rule.onRoot().captureRoboImage("screenshots/anim/${name}_%03d.png".format(frame++))
            rule.mainClock.advanceTimeBy(20)
        }
        // 1. Adding cards: badge pops, counts roll.
        addCards(); rule.waitFor("Search cards"); settleImages()
        rule.mainClock.autoAdvance = false
        frame = 0; frames("deckadd", 4, true)
        // The first cards of the grid, as shown (no scrolling while recording).
        val shown = rule.onAllNodes(hasContentDescription("Card ", substring = true)).fetchSemanticsNodes()
            .mapNotNull { it.config.getOrElseNullable(SemanticsProperties.ContentDescription) { null }?.firstOrNull() }.take(3)
        shown.forEach { desc ->
            repeat(2) { rule.onNode(hasContentDescription(desc)).performClick(); frames("deckadd", 12, true) }
        }
        rule.mainClock.autoAdvance = true
        // Fill a bit more so the deck has a curve, then back.
        pool.drop(3).take(6).forEach { c ->
            rule.onNode(hasSetTextAction() and hasText("Search cards", substring = true)).performTextClearance()
            type("Search cards", c.name)
            repeat(2) { rule.onNode(hasContentDescription("Card ${c.name}")).performClick(); rule.waitForIdle() }
        }
        doneAdding(); settleImages()
        // 2. Runes: + on each side, then the divider, bar slides and numbers roll.
        rule.onNode(hasContentDescription("More fury runes")).performScrollTo(); rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        frame = 0; frames("deckrunes", 4)
        repeat(3) { rule.onNode(hasContentDescription("More fury runes")).performClick(); frames("deckrunes", 12) }
        rule.onNode(hasContentDescription("More mind runes")).performClick(); frames("deckrunes", 14)
        repeat(2) { rule.onNode(hasContentDescription("More mind runes")).performClick(); frames("deckrunes", 12) }
        // 3. Views crossfade (scroll up to the buttons first, with the clock running).
        rule.mainClock.autoAdvance = true
        rule.onNode(hasContentDescription("List view", substring = true)).performScrollTo().performClick(); rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        frame = 0; frames("deckviews", 3, true)
        listOf("Grid view", "Stacked", "Stacked", "List view").forEach { v ->
            rule.onNode(hasContentDescription(v, substring = true)).performClick(); frames("deckviews", 16, true)
        }
        rule.mainClock.autoAdvance = true
    }

    /**
     * The point buttons on a small phone: big, well in from both outer edges (owner: the opponent's taps
     * kept landing on the camera at the top), and still clear of the score on both sides.
     */
    @Test
    @Config(qualifiers = "w360dp-h720dp")
    fun pointButtonsOnASmallPhone() {
        launch()
        pickLegend("Your legend", "Ahri"); pickLegend("Their legend", "Jinx")
        click("Best of 1")
        click("Start"); click("You")
        press("You", "Hold", 7); press("Jinx", "Conquer", 7)
        shot("05c_counter_small_phone")
        // Every tap scored: the buttons aren't covered by the score (a tap on it would take a point off).
        rule.onNode(hasContentDescription("You score 7")).assertExists()
        rule.onNode(hasContentDescription("Jinx score 7")).assertExists()
        val screen = rule.onRoot().getBoundsInRoot()
        for (who in listOf("You", "Jinx")) {
            val hold = rule.onNode(hasContentDescription("$who Hold")).getBoundsInRoot()
            assertTrue("$who button size", hold.right - hold.left >= 84.dp)
            if (who == "You") assertTrue("your buttons in from the bottom edge", screen.bottom - hold.bottom >= 80.dp)
            else assertTrue("their buttons in from the top edge (camera)", hold.top - screen.top >= 80.dp)
        }
    }

    /** The middle seam with different legends (screenshots seam_*): colours, dots, both sides. */
    @Test
    fun seamWithLegends() {
        launch()
        rule.waitFor("Log a past match")
        val pairs = listOf("Ahri" to "Jinx", "Kai'Sa" to "Garen", "Lux" to "Darius", "Ezreal" to "Leona")
        pairs.forEachIndexed { i, (mine, theirs) ->
            pickLegend("Your legend", mine)
            pickLegend("Their legend", theirs)
            click("Start")
            rule.waitFor("Who goes first?")
            click("You")
            if (i % 2 == 1) {
                // Win game 1 so the dots show 1–0.
                press("You", "Hold", 8)
                rule.waitFor("You win game 1")
                rule.onNode(hasText(theirs, substring = true)).performClick(); rule.waitForIdle()
            }
            press("You", "Conquer", 2); press(theirs, "Hold", 3); press("You", "Ability")
            if (i % 2 == 1) rule.onNode(hasContentDescription("You games 1")).assertExists()
            shot("seam_${i + 1}")
            rule.onNode(hasContentDescription("Match options")).performClick(); rule.waitForIdle()
            click("Abandon match"); click("Discard")
            rule.waitFor("Log a past match")
        }
    }

    /**
     * Printings (owner's flow): the card page's carousel swaps the picture in place; a deck's
     * "Card arts" (from its menu) picks the art per card, and the grid and list show it.
     */
    @Test
    fun printings() {
        launch()
        rule.waitFor("Log a past match")
        // A few real Mordekaiser printings; their pictures come from the (fake) network, as in the app.
        val pictures = mapOf("t-iron-170" to "iron-revenant-170", "t-iron-170s" to "iron-revenant-170s", "t-ts-020a" to "twice-slain-020a", "t-dom-137a" to "dominating-137a")
        CardUpdates.fetch = { url, _ ->
            val id = pictures.keys.firstOrNull { url.contains("/$it-") }
            // The signed printing's price history (OpenRift's format, a sample series).
            if (url == CardUpdates.HISTORY_URL + "pid-RAD-170s" + CardUpdates.HISTORY_RANGE)
                CardUpdates.Response(200, javaClass.getResource("/openrift/price_history_sample.json")!!.readBytes(), null)
            else if (id == null) CardUpdates.Response(304, null, null)
            else CardUpdates.Response(200, javaClass.getResource("/printings/${pictures[id]}.webp")!!.readBytes(), null)
        }
        fun p(code: String, id: String, kind: String = "normal") = Printing(code, "Radiance", id, kind = kind, id = "pid-$code")
        val extra = mapOf(
            "iron-revenant" to listOf(p("RAD-143", "t-iron-143"), p("RAD-170", "t-iron-170", "overnumbered"), p("RAD-170s", "t-iron-170s", "signed")),
            "mordekaiser-twice-slain" to listOf(p("RAD-020", "t-ts-020"), p("RAD-020a", "t-ts-020a", "altart")),
            "mordekaiser-dominating" to listOf(p("RAD-137", "t-dom-137"), p("RAD-137a", "t-dom-137a", "altart")),
            "amateur-demolitionist" to listOf(p("RAD-001", "t-ad-001")),
        )
        rule.runOnUiThread {
            val cards = Cards.all.map { c -> extra[c.slug]?.let { c.copy(printings = it) } ?: c }
            Cards.install(kotlinx.serialization.json.Json.encodeToString(cards))
        }
        // Sample Cardmarket prices (the real ones come from OpenRift's price data).
        Prices.byPrinting = mapOf(
            "RAD-143" to 120, "RAD-170" to 950, "RAD-170s" to 8400, "RAD-020" to 310, "RAD-020a" to 2250,
            "RAD-137" to 490, "RAD-137a" to 1800, "RAD-001" to 30,
        ).entries.associate { "pid-${it.key}" to CardPrice(it.value) }
        // Cards tab: the card page ends with the printings; tapping one swaps the picture, same page.
        click("Cards")
        type("Search cards", "Iron Revenant")
        rule.onNode(hasContentDescription("Card Iron Revenant")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Printing RAD-143, on")).performScrollTo().assertExists()
        rule.onNode(hasContentDescription("Printing RAD-170s")).performScrollTo().performSemanticsAction(SemanticsActions.OnClick); rule.waitForIdle()
        rule.onNode(hasContentDescription("Printing RAD-170s, on")).assertExists()
        settleImages(); shot("52_card_printings")
        rule.onNode(hasContentDescription("Printing RAD-170s, on")).performScrollTo(); settleImages(); shot("52b_card_printings_carousel")
        rule.onNode(hasText("RAD-170s", substring = true)).assertExists() // the set line follows
        rule.onNode(hasContentDescription("Price €84.00")).performScrollTo()
        // Its price history: 30 days to start with (+€4.70 · +6%), other ranges a tap away, a day under the finger.
        rule.waitUntil(5_000) { rule.onAllNodes(hasContentDescription("Price chart")).fetchSemanticsNodes().isNotEmpty() }
        rule.onNode(hasContentDescription("Price change ▲ €4.70 · +6%")).assertExists()
        rule.onNode(hasContentDescription("Price chart")).performScrollTo(); settleImages(); shot("57_card_price")
        rule.onNode(hasContentDescription("Range All")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Range All")).assertIsSelected()
        rule.onNode(hasContentDescription("Price chart")).performTouchInput { down(Offset(width * 0.5f, centerY)) }; rule.waitForIdle()
        rule.onNode(hasContentDescription("Price change €", substring = true)).assertExists() // that day's price and date
        shot("57b_card_price_day")
        rule.onNode(hasContentDescription("Price chart")).performTouchInput { up() }; rule.waitForIdle()
        rule.onNode(hasContentDescription("Range 30D")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Back")).performScrollTo().performClick(); rule.waitForIdle()
        // A deck with the regular arts; Card arts (deck menu) picks others.
        val legend = Cards.bySlug("iron-revenant")!!
        val champion = Cards.bySlug("mordekaiser-twice-slain")!!
        val deck = DeckRules.newDeck(legend, champion, "Morde control").let { d ->
            d.copy(main = d.main + ("mordekaiser-dominating" to 2) + ("amateur-demolitionist" to 3), updatedAt = clock.get())
        }
        runBlocking(Dispatchers.IO) { DeckStore(AppDb.get(context).decks()).save(deck) }
        click("Decks")
        rule.waitFor("Morde control")
        click("Morde control")
        rule.waitFor("Main deck", substring = true)
        rule.onNode(hasContentDescription("Grid view", substring = true)).performClick(); rule.waitForIdle()
        settleImages(); shot("53_deck_regular_arts")
        rule.onNode(hasContentDescription("Deck options")).performClick(); rule.waitForIdle()
        screenShot("53b_deck_menu")
        click("Card arts")
        rule.waitFor("Card arts")
        rule.onNode(hasContentDescription("Printing RAD-170s")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Printing RAD-020a")).performScrollTo().performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Printing RAD-020a, on")).assertExists()
        settleImages(); shot("54_card_arts")
        rule.onNode(hasContentDescription("Back")).performClick(); rule.waitForIdle()
        settleImages(); shot("55_deck_chosen_arts_grid")
        rule.onNode(hasContentDescription("List view", substring = true)).performClick(); rule.waitForIdle()
        settleImages(); shot("56_deck_chosen_arts_list")
        // Saved with the deck, and deck codes carry the choice.
        val saved = runBlocking(Dispatchers.IO) { DeckStore(AppDb.get(context).decks()).all.first() }.single()
        assertEquals(mapOf("iron-revenant" to "RAD-170s", "mordekaiser-twice-slain" to "RAD-020a"), saved.arts)
        // Deck value at the chosen arts: 84 + 22.50 + 2 × 4.90 + 3 × 0.30.
        rule.onNode(hasContentDescription("Stats tab", substring = true)).performScrollTo().performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Deck value €117.20")).assertExists()
        settleImages(); shot("58_deck_value")
        Prices.byPrinting = emptyMap()
    }

    /** The search bar comes back when scrolling up the library (frames: screenshots/anim/searchbar_*). */
    @Test
    fun cardSearchBarFrames() {
        launch()
        click("Cards")
        rule.waitFor("Search cards")
        settleImages()
        rule.mainClock.autoAdvance = false
        var frame = 0
        fun frames(count: Int) = repeat(count) {
            if (it % 5 == 0) Thread.sleep(60)
            if (prefix.isEmpty()) rule.onRoot().captureRoboImage("screenshots/anim/searchbar_%03d.png".format(frame++))
            rule.mainClock.advanceTimeBy(20)
        }
        val list = rule.onNode(hasScrollToIndexAction())
        frames(6)
        // A long way down: the bar stays out of the way.
        list.performTouchInput { swipeUp(startY = height * 0.85f, endY = height * 0.15f, durationMillis = 300) }; frames(20)
        list.performTouchInput { swipeUp(startY = height * 0.85f, endY = height * 0.15f, durationMillis = 300) }; frames(24)
        rule.onAllNodes(hasText("Search cards", substring = true)).assertCountEquals(0)
        // A little way back up: the search bar slides in.
        list.performTouchInput { swipeDown(startY = height * 0.45f, endY = height * 0.6f, durationMillis = 200) }; frames(24)
        rule.onNode(hasSetTextAction() and hasText("Search cards", substring = true)).assertExists()
        rule.onNode(hasSetTextAction() and hasText("Search cards", substring = true)).performTextInput("Morde"); frames(20)
        // Scrolling on down tucks it away again.
        rule.mainClock.autoAdvance = true
        rule.onNode(hasSetTextAction() and hasText("Search cards", substring = true)).performTextClearance()
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        list.performTouchInput { swipeUp(startY = height * 0.7f, endY = height * 0.3f, durationMillis = 250) }; frames(24)
        rule.mainClock.autoAdvance = true
    }

    @Test
    fun bannedCards() {
        // A saved deck holding a banned card and a banned battlefield.
        if (Cards.all.isEmpty()) Cards.install(java.io.File("src/main/assets/cards/cards.json").readText())
        val cards = Cards.all
        val rules = DeckRules
        val legend = cards.first { it.name == "Daughter of the Void" }
        val champion = cards.first { it.name == "Kai'Sa, Survivor" }
        var deck = rules.newDeck(legend, champion, "Kai'Sa Banned")
        val banned = cards.first { it.banned && rules.allowed(deck, it) }
        cards.filter { rules.allowed(deck, it) && !it.banned && !it.isChampion && !rules.isSignature(it) }.take(5).forEach { c -> repeat(2) { deck = rules.add(deck, c) } }
        deck = rules.add(deck, banned)
        val field = cards.first { it.banned && it.type == "battlefield" }
        deck = deck.copy(battlefields = listOf(field.name), updatedAt = clock.get())
        runBlocking(Dispatchers.IO) { DeckStore(AppDb.get(context).decks()).save(deck) }
        launch()
        click("Decks")
        rule.waitFor("Kai'Sa Banned")
        rule.onNode(hasText("Banned")).assertExists()
        settleImages()
        shot("40_deck_banned_row")
        rule.onNode(hasContentDescription("Deck Kai'Sa Banned")).performClick(); rule.waitForIdle()
        rule.onAllNodes(hasContentDescription("Banned")).fetchSemanticsNodes().let { assert(it.isNotEmpty()) }
        deckView("List view"); settleImages()
        shot("41_deck_banned_list")
        deckView("Grid view"); settleImages(); shot("42_deck_banned_grid")
        deckView("List view")
        // The library and the card page label it too.
        rule.onNode(hasContentDescription("Back")).performClick(); rule.waitForIdle()
        click("Cards")
        type("Search cards", banned.name)
        settleImages()
        shot("43_cards_banned")
        rule.onNode(hasContentDescription("Card ${banned.name}")).performClick(); rule.waitForIdle()
        settleImages()
        shot("44_card_banned")
    }

    @Test
    fun decksInMatches() {
        // A saved deck with three battlefields.
        if (Cards.all.isEmpty()) Cards.install(java.io.File("src/main/assets/cards/cards.json").readText())
        val legend = Cards.all.first { it.name == "Daughter of the Void" }
        val champion = Cards.all.first { it.name == "Kai'Sa, Survivor" }
        val fields = Battlefields.all.take(3).map { it.name }
        runBlocking(Dispatchers.IO) {
            DeckStore(AppDb.get(context).decks())
                .save(DeckRules.newDeck(legend, champion, "Kai'Sa Tempo").copy(battlefields = fields, updatedAt = clock.get()))
        }
        launch()
        rule.waitFor("Log a past match")
        click("Best of 1")
        rule.onNode(hasContentDescription("Your deck")).performClick(); rule.waitForIdle()
        rule.waitFor("Just a legend")
        shot("30_pick_deck")
        rule.onNode(hasContentDescription("Pick deck Kai'Sa Tempo")).performClick(); rule.waitForIdle()
        pickLegend("Their legend", "Mordekaiser")
        settleImages()
        shot("31_new_match_deck")
        click("Start")
        rule.waitFor("Who goes first?")
        rule.onNode(hasContentDescription("Your battlefield ${fields[1]}")).performClick(); rule.waitForIdle()
        screenShot("32_first_deck_fields")
        click("You")
        press("You", "Conquer", 8)
        click("Save match")
        rule.waitUntilAtLeastOneExists(hasContentDescription("vs Mordekaiser"), 10_000); rule.waitForIdle()
        val m = saved().single()
        assertEquals("Kai'Sa Tempo", m.deck?.name)
        assertEquals(fields[1], m.games.single().battlefieldOf(Side.ME))
        assertEquals("Kai'Sa", m.myLegend)
        // The deck shows its record on the Decks tab and on its page.
        click("Decks")
        rule.waitFor("1–0")
        settleImages()
        shot("33_decks_record")
        rule.onNode(hasContentDescription("Deck Kai'Sa Tempo")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Stats tab")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Deck record 1–0")).assertExists()
        settleImages()
        shot("34_deck_record")
        // The match review links back to the deck.
        rule.onNode(hasContentDescription("Back")).performSemanticsAction(SemanticsActions.OnClick); rule.waitForIdle()
        click("Matches")
        rule.onNode(hasContentDescription("vs Mordekaiser")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Deck Kai'Sa Tempo")).assertExists()
        shot("35_match_deck_chip")
        rule.onNode(hasContentDescription("Deck Kai'Sa Tempo")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Stats tab")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Deck record 1–0")).assertExists()
        rule.onNode(hasContentDescription("Matches tab", substring = true)).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("vs Mordekaiser")).assertExists()
        shot("36_deck_matches_tab")
    }

    /**
     * The deck tray with a full deck: grid by type (the default), stacks, pulled up (piles fan out), by cost.
     * Frames anim/trayfull_* (for GIFs) and screenshots 49*.
     */
    /** Deck ⋮ → Import: a newer version from a deck site replaces the deck; its name and maybeboard stay. */
    @Test
    fun reimportADeck() {
        val code = "CIAAAAAAAAAQCAAAA4AACAIAABMQAAILAAAAICIMDMOVOX3AM5UHIAIDAAACO6XYAEAQKAAABX3QDGACUABKIAQAAEBQAAAWDBOQCAQAABMHE"
        launch()
        rule.waitFor("Log a past match")
        val store = DeckStore(AppDb.get(context).decks())
        val old = DeckRules.newDeck(Cards.bySlug("iron-revenant")!!, Cards.bySlug("mordekaiser-twice-slain")!!, "My deck")
            .copy(maybe = mapOf("amateur-demolitionist" to 1), updatedAt = clock.get())
        val id = runBlocking(Dispatchers.IO) { store.save(old) }.id
        click("Decks")
        click("My deck")
        rule.waitFor("Main deck", substring = true)
        rule.onNode(hasContentDescription("Deck options")).performClick(); rule.waitForIdle()
        screenShot("48_deck_menu_import")
        click("Import")
        rule.onNode(hasSetTextAction() and hasText("Deck code or list", substring = true)).performTextInput(code); rule.waitForIdle()
        shot("48b_deck_reimport")
        click("Replace deck")
        rule.waitFor("My deck")
        val expected = DeckCodes.toDeck(code, "x").first!!
        rule.waitUntil(5_000) { runBlocking(Dispatchers.IO) { store.all.first() }.first { it.id == id }.main == expected.main }
        val now = runBlocking(Dispatchers.IO) { store.all.first() }.single { it.id == id }
        assertEquals("My deck", now.name)
        assertEquals(expected.legend, now.legend)
        assertEquals(old.maybe, now.maybe)
        settleImages(); shot("48c_deck_reimported")
    }

    @Test
    fun sampleHand() {
        val code = "CIAAAAAAAAAQCAAAA4AACAIAABMQAAILAAAAICIMDMOVOX3AM5UHIAIDAAACO6XYAEAQKAAABX3QDGACUABKIAQAAEBQAAAWDBOQCAQAABMHE"
        launch()
        click("Decks"); click("Import")
        rule.onNode(hasSetTextAction() and hasText("Deck code or list", substring = true)).performTextInput(code); rule.waitForIdle()
        confirm("Import"); rule.waitFor("Imported deck")
        rule.onNode(hasContentDescription("Deck options")).performClick(); rule.waitForIdle()
        screenShot("66_deck_menu_sample")
        var frame = 0
        fun frames(n: Int, action: () -> Unit) {
            rule.mainClock.autoAdvance = false
            action()
            // Frames once, from the light run (the dark run would write over them).
            repeat(n) { if (prefix.isEmpty()) { if (it % 4 == 0) Thread.sleep(60); rule.onRoot().captureRoboImage("screenshots/anim/hand_%03d.png".format(frame++)) }; rule.mainClock.advanceTimeBy(20) }
            rule.mainClock.autoAdvance = true; rule.waitForIdle()
        }
        frames(45) { click("Sample hand") }
        rule.waitFor("Keep hand")
        val cards = { rule.onAllNodes(hasContentDescription("Hand ", substring = true)).fetchSemanticsNodes() }
        assertEquals(4, cards().size)
        settleImages(); shot("66b_sample_hand")
        frames(20) { rule.onAllNodes(hasContentDescription("Hand ", substring = true))[1].performClick() }
        rule.waitFor("Mulligan 1")
        frames(20) { rule.onAllNodes(hasContentDescription("Hand ", substring = true))[3].performClick() }
        rule.waitFor("Mulligan 2")
        settleImages(); shot("66c_sample_hand_picked")
        // A third card can't be picked.
        rule.onAllNodes(hasContentDescription("Hand ", substring = true))[0].performClick(); rule.waitForIdle()
        rule.onNode(hasText("Mulligan 2")).assertExists()
        frames(60) { click("Mulligan 2") }
        // Keeping only decides the hand: the button now reads PLAY (no drawing here).
        rule.waitFor("Play ›")
        assertEquals(4, cards().size)
        settleImages(); shot("66d_sample_hand_mulliganed")
        frames(75) { click("Deal another hand") }
        rule.waitFor("Keep hand")
        assertEquals(4, cards().size)
        rule.onNode(hasContentDescription("Back")).performClick(); rule.waitFor("Imported deck")
    }

    @Test
    fun goldfish() {
        val code = "CIAAAAAAAAAQCAAAA4AACAIAABMQAAILAAAAICIMDMOVOX3AM5UHIAIDAAACO6XYAEAQKAAABX3QDGACUABKIAQAAEBQAAAWDBOQCAQAABMHE"
        launch()
        click("Decks"); click("Import")
        rule.onNode(hasSetTextAction() and hasText("Deck code or list", substring = true)).performTextInput(code); rule.waitForIdle()
        confirm("Import"); rule.waitFor("Imported deck")
        rule.onNode(hasContentDescription("Deck options")).performClick(); rule.waitForIdle()
        click("Sample hand"); rule.waitFor("Keep hand")
        click("Keep hand"); rule.waitFor("Play ›")
        var frame = 0
        fun frames(n: Int, action: () -> Unit) {
            rule.mainClock.autoAdvance = false
            action()
            repeat(n) { if (prefix.isEmpty()) { if (it % 4 == 0) Thread.sleep(60); rule.onRoot().captureRoboImage("screenshots/anim/fish_%03d.png".format(frame++)) }; rule.mainClock.advanceTimeBy(20) }
            rule.mainClock.autoAdvance = true; rule.waitForIdle()
        }
        frames(30) { click("Play ›") }
        rule.waitFor("Next turn")
        val all = { d: String -> rule.onAllNodes(hasContentDescription(d, substring = true)).fetchSemanticsNodes() }
        // A card in a zone (not the zone itself).
        fun cardsIn(prefix: String) = all(prefix).filter { !it.config[SemanticsProperties.ContentDescription].first().endsWith(" zone") }
        // Turn 1: the kept hand, the legend and champion in their own zones, 2 runes channeled, no battlefields yet.
        rule.onNode(hasText("Turn 1")).assertExists()
        assertEquals(4, all("In hand ").size)
        assertEquals(1, cardsIn("Legend ").size)
        assertEquals(1, cardsIn("Champion ").size)
        assertEquals(0, all("Base ").size)
        assertEquals(2, all("Rune ").count { !it.config[SemanticsProperties.ContentDescription].first().startsWith("Rune deck") })
        rule.onNode(hasContentDescription("Rune deck 10")).assertExists()
        rule.onNode(hasContentDescription("Deck 35")).assertExists()
        rule.onNode(hasContentDescription("Pick your battlefield")).assertExists()
        settleImages(); shot("67_goldfish_start")

        // Drag the top hand card onto your battlefield: it lifts and tilts under the finger, and lands there.
        fun center(d: String) = rule.onNode(hasContentDescription(d)).fetchSemanticsNode().boundsInRoot.center
        fun dragTo(node: SemanticsNodeInteraction, to: Offset, shotName: String? = null, frameCount: Int = 0) {
            val from = node.fetchSemanticsNode().boundsInRoot.center
            node.performTouchInput { val start = center; down(start); repeat(12) { k -> moveTo(start + (to - from) * ((k + 1) / 12f)) } }
            rule.waitForIdle()
            if (shotName != null) { settleImages(); shot(shotName) }
            // Let go: the card glides from under the finger to its place.
            if (frameCount > 0) frames(frameCount) { node.performTouchInput { up() } } else { node.performTouchInput { up() }; rule.waitForIdle() }
        }
        val inHand = { all("In hand ").map { it.config[SemanticsProperties.ContentDescription].first().removePrefix("In hand ") } }
        val name = inHand().last()
        dragTo(rule.onAllNodes(hasContentDescription("In hand ", substring = true)).onLast(), center("Your battlefield"), "67b_goldfish_drag", frameCount = 20)
        // A unit comes in exhausted; anything else ready.
        val unit = Cards.all.first { it.name == name }.type == "unit"
        val ex = if (unit) ", exhausted" else ""
        val tapped = if (unit) "" else ", exhausted"
        rule.onNode(hasContentDescription("Your battlefield $name$ex")).assertExists()
        assertEquals(3, inHand().size)

        // Tap exhausts and readies; hold opens Buff · Recycle · Exile · Inspect.
        frames(14) { rule.onNode(hasContentDescription("Your battlefield $name$ex")).performClick() }
        rule.onNode(hasContentDescription("Your battlefield $name$tapped")).assertExists()
        rule.onNode(hasContentDescription("Your battlefield $name$tapped")).performSemanticsAction(SemanticsActions.OnLongClick); rule.waitForIdle()
        rule.onNode(hasContentDescription("Inspect")).assertExists()
        settleImages(); shot("67c_goldfish_menu")
        rule.onNode(hasContentDescription("Buff")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Your battlefield $name$tapped, buffed")).assertExists()
        // The champion goes from its zone onto the base, exhausted (a unit).
        val champion = cardsIn("Champion ").single().config[SemanticsProperties.ContentDescription].first().removePrefix("Champion ")
        dragTo(rule.onNode(hasContentDescription("Champion $champion")), center("Base"))
        rule.onNode(hasContentDescription("Base $champion, exhausted")).assertExists()
        assertEquals(0, cardsIn("Champion ").size)
        // Its zone is gone while it's out, and opens again under it when it's lifted.
        rule.onNode(hasContentDescription("Champion zone")).assertDoesNotExist()
        rule.onNode(hasContentDescription("Base $champion, exhausted")).let { n ->
            val from = n.fetchSemanticsNode().boundsInRoot.center
            n.performTouchInput { down(center); repeat(4) { moveBy(Offset(0f, 12f)) } }; rule.waitForIdle()
            settleImages(); shot("67v_goldfish_champion_lifted")
            val to = center("Champion zone")
            n.performTouchInput { moveTo(center + to - from); up() }; rule.waitForIdle()
        }
        assertEquals(1, cardsIn("Champion ").size)
        dragTo(rule.onNode(hasContentDescription("Champion $champion")), center("Base"))
        // The legend stays in its zone; a tap exhausts it.
        val legend = cardsIn("Legend ").single().config[SemanticsProperties.ContentDescription].first().removePrefix("Legend ")
        dragTo(rule.onNode(hasContentDescription("Legend $legend")), center("Base"))
        rule.onNode(hasContentDescription("Legend $legend")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Legend $legend, exhausted")).assertExists()

        // Runes: tap exhausts one; dropped on the rune deck, one is recycled.
        rule.onAllNodes(hasContentDescription("Rune ", substring = true) and !hasContentDescription("Rune deck", substring = true))[0].performClick(); rule.waitForIdle()
        assertEquals(1, all(", exhausted").count { it.config[SemanticsProperties.ContentDescription].first().startsWith("Rune ") })
        dragTo(rule.onAllNodes(hasContentDescription("Rune ", substring = true) and !hasContentDescription("Rune deck", substring = true))[1], center("Rune deck 10"), "67d_goldfish_recycle_rune")
        rule.onNode(hasContentDescription("Rune deck 11")).assertExists()
        // And the rune deck's top one dragged onto the runes is channeled.
        val pool = { all("Rune ").count { !it.config[SemanticsProperties.ContentDescription].first().startsWith("Rune deck") } }
        dragTo(rule.onNode(hasContentDescription("Rune deck 11")), rule.onAllNodes(hasContentDescription("Rune ", substring = true) and !hasContentDescription("Rune deck", substring = true))[0].fetchSemanticsNode().boundsInRoot.center, frameCount = 20)
        rule.onNode(hasContentDescription("Rune deck 10")).assertExists()
        assertEquals(2, pool())

        // A hand card onto the trash, then exile one from the menu: the exile pile appears.
        dragTo(rule.onAllNodes(hasContentDescription("In hand ", substring = true)).onLast(), center("Trash 0"))
        rule.onNode(hasContentDescription("Trash 1")).assertExists()
        rule.onNode(hasContentDescription("Exile", substring = true)).assertDoesNotExist()
        rule.onNode(hasContentDescription("Base $champion, exhausted")).performSemanticsAction(SemanticsActions.OnLongClick); rule.waitForIdle()
        rule.onNode(hasContentDescription("Exile")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Exile 1")).assertExists()

        // Recycled from the hand's menu, a card goes under the deck; undo brings it back.
        val before = inHand().size
        val under = all("Deck ").single().config[SemanticsProperties.ContentDescription].first().removePrefix("Deck ").toInt()
        rule.onAllNodes(hasContentDescription("In hand ", substring = true)).onLast().performSemanticsAction(SemanticsActions.OnLongClick); rule.waitForIdle()
        settleImages(); shot("67r_goldfish_hand_menu")
        frames(16) { rule.onNode(hasContentDescription("Recycle")).performClick() }
        rule.onNode(hasContentDescription("Deck ${under + 1}")).assertExists()
        assertEquals(before - 1, inHand().size)
        rule.onNode(hasContentDescription("Undo")).performClick(); rule.waitForIdle()
        assertEquals(before, inHand().size)

        // Holding the deck only offers to predict (the card stays face down); Predict turns up its top card, "1 more" the next.
        fun deckMenu() { rule.onNode(hasContentDescription("Deck $under")).performTouchInput { down(center); advanceEventTime(350); up() }; rule.waitForIdle() }
        val predicted = { all("Predicted ").map { it.config[SemanticsProperties.ContentDescription].first().removePrefix("Predicted ") } }
        fun choose(k: Int, what: String, n: Int = 16) {
            rule.onAllNodes(hasContentDescription("Predicted ", substring = true))[k].performTouchInput { down(center); advanceEventTime(350); up() }; rule.waitForIdle()
            if (n > 16) { settleImages(); shot("67u_goldfish_predict_menu") }
            frames(16) { rule.onNode(hasContentDescription(what)).performClick() }
        }
        deckMenu()
        assertEquals(0, predicted().size)
        settleImages(); shot("67s_goldfish_deck_menu")
        rule.onNode(hasContentDescription("Predict")).assertExists()
        frames(16) { rule.onNode(hasContentDescription("Predict")).performClick() }
        assertEquals(1, predicted().size)
        repeat(2) { frames(16) { rule.onNode(hasContentDescription("1 more")).performClick() } }
        val seen = predicted()
        assertEquals(3, seen.size)
        settleImages(); shot("67t_goldfish_predict")
        choose(2, "Top of deck", 17)
        assertEquals(listOf(seen[2], seen[0], seen[1]), predicted())
        choose(0, "To hand")
        assertEquals(seen[2], inHand().last())
        choose(0, "Recycle")
        assertEquals(listOf(seen[1]), predicted())
        rule.onNode(hasContentDescription("Deck ${under - 1}")).assertExists()
        // What's left stays on top; with nothing left, it closes.
        frames(16) { rule.onNode(hasContentDescription("Close predict")).performSemanticsAction(SemanticsActions.OnClick) }
        assertEquals(0, predicted().size)
        rule.onNode(hasContentDescription("Draw")).performClick(); rule.waitForIdle()
        assertEquals(seen[1], inHand().last())
        repeat(4) { rule.onNode(hasContentDescription("Undo")).performClick(); rule.waitForIdle() }
        assertEquals(before, inHand().size)
        deckMenu(); rule.onNode(hasContentDescription("Predict")).performClick(); rule.waitForIdle()
        assertEquals(listOf(seen[0]), predicted())
        choose(0, "Exile")
        rule.onNode(hasContentDescription("Close predict")).assertDoesNotExist()
        rule.onNode(hasContentDescription("Exile 2")).assertExists()
        rule.onNode(hasContentDescription("Undo")).performClick(); rule.waitForIdle()

        // DRAW takes one; NEXT TURN readies everything, channels 2 and draws 1.
        rule.onNode(hasContentDescription("Draw")).performClick(); rule.waitForIdle()
        assertEquals(3, inHand().size)
        rule.onNode(hasContentDescription("More points")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Points 1")).assertExists()
        // NEXT TURN: cards and runes ready, two runes fly out of the rune deck, a card from the deck.
        frames(24) { rule.onNode(hasContentDescription("Next turn")).performClick() }
        rule.mainClock.autoAdvance = false
        settleImages(); shot("67e_goldfish_next_turn")
        rule.mainClock.advanceTimeBy(2000); rule.mainClock.autoAdvance = true; rule.waitForIdle()
        rule.onAllNodes(hasText("Turn 2")).onFirst().assertExists()
        assertEquals(4, inHand().size)
        assertEquals(0, all(", exhausted").size)
        rule.onNode(hasContentDescription("Rune deck 8")).assertExists()
        rule.onNode(hasContentDescription("Your battlefield $name, buffed")).assertExists()
        // ↶ undoes any change.
        rule.onNode(hasContentDescription("Undo")).performClick(); rule.waitForIdle()
        rule.onAllNodes(hasText("Turn 1")).onFirst().assertExists()
        rule.onNode(hasContentDescription("Next turn")).performClick(); rule.waitForIdle()
        rule.mainClock.advanceTimeBy(2000); rule.waitForIdle()
        rule.onAllNodes(hasText("Turn 2")).assertCountEquals(1)

        // A big hand: a tap raises a card above the fan to read it; another tap lowers it.
        repeat(4) { rule.onNode(hasContentDescription("Draw")).performClick(); rule.waitForIdle() }
        assertEquals(8, inHand().size)
        settleImages(); shot("67i_goldfish_big_hand")
        val middle = inHand()[3]
        frames(18) { rule.onAllNodes(hasContentDescription("In hand ", substring = true))[3].performSemanticsAction(SemanticsActions.OnClick) }
        rule.onNode(hasContentDescription("In hand $middle, raised")).assertExists()
        settleImages(); shot("67j_goldfish_raised")
        rule.onNode(hasContentDescription("In hand $middle, raised")).performClick(); rule.waitForIdle()
        assertEquals(0, all(", raised").size)

        // A card held over the hand opens a place there; let go between two others, it stays between them.
        val names = inHand()
        dragTo(rule.onAllNodes(hasContentDescription("In hand ", substring = true)).onLast(), rule.onAllNodes(hasContentDescription("In hand ", substring = true))[2].fetchSemanticsNode().boundsInRoot.center, "67k_goldfish_making_room")
        assertEquals(names.sorted(), inHand().sorted())
        assertEquals(names.last(), inHand()[2])

        // The trash: a tap opens it over the board and hand, newest first.
        val trashed = mutableListOf<String>()
        repeat(4) { k ->
            trashed += inHand().last()
            dragTo(rule.onAllNodes(hasContentDescription("In hand ", substring = true)).onLast(), center("Trash ${k + 1}"))
        }
        val inTrash = { all("In trash ").map { it.config[SemanticsProperties.ContentDescription].first().removePrefix("In trash ") } }
        frames(20) { rule.onNode(hasContentDescription("Trash 5")).performTouchInput { down(center); up() } }
        assertEquals(trashed.reversed(), inTrash().take(4))
        settleImages(); shot("67l_goldfish_trash")
        // A tap shows a card large, another puts it back.
        frames(14) { rule.onAllNodes(hasContentDescription("In trash ", substring = true))[1].performTouchInput { down(center); up() } }
        settleImages(); shot("67m_goldfish_trash_card")
        frames(14) { rule.onNode(hasContentDescription("Put ${inTrash()[1]} back")).performClick() }
        // Hold: Recycle (under the deck), Exile, To hand; the trash stays open.
        fun hold(where: String, k: Int) {
            rule.onAllNodes(hasContentDescription(where, substring = true))[k].performTouchInput { down(center); advanceEventTime(350); up() }; rule.waitForIdle()
        }
        fun pick(what: String) = frames(16) { rule.onNode(hasContentDescription(what)).performClick() }
        val decked = all("Deck ").first { it.config[SemanticsProperties.ContentDescription].first().matches(Regex("Deck \\d+")) }.config[SemanticsProperties.ContentDescription].first().removePrefix("Deck ").toInt()
        hold("In trash ", 1)
        rule.onNode(hasContentDescription("Inspect")).assertDoesNotExist()
        settleImages(); shot("67n_goldfish_trash_menu")
        pick("Recycle")
        rule.onNode(hasContentDescription("Deck ${decked + 1}")).assertExists()
        assertEquals(4, inTrash().size)
        hold("In trash ", 0); pick("To hand")
        assertEquals(trashed.last(), inHand().last())
        hold("In trash ", 0); pick("Exile")
        rule.onNode(hasContentDescription("Exile 2")).assertExists()
        assertEquals(2, inTrash().size)
        frames(20) { rule.onNode(hasContentDescription("Close trash")).performSemanticsAction(SemanticsActions.OnClick) }
        assertEquals(0, inTrash().size)
        rule.onNode(hasContentDescription("Trash 2")).assertExists()
        // Exile opens the same way, with Recycle and To hand; emptied, it closes by itself.
        rule.onNode(hasContentDescription("Exile 2")).performTouchInput { down(center); up() }; rule.waitForIdle()
        assertEquals(2, all("In exile ").size)
        hold("In exile ", 0)
        rule.onNode(hasContentDescription("Exile")).assertDoesNotExist()
        settleImages(); shot("67o_goldfish_exile_menu")
        pick("To hand")
        hold("In exile ", 0); pick("Recycle")
        assertEquals(0, all("In exile ").size)
        rule.onNode(hasContentDescription("Close exile")).assertDoesNotExist()
        rule.onNode(hasContentDescription("Exile", substring = true)).assertDoesNotExist()

        // A full trash scrolls; a card further down opens from, and goes back to, where it shows.
        repeat(16) {
            rule.onNode(hasContentDescription("Draw")).performClick(); rule.waitForIdle()
            dragTo(rule.onAllNodes(hasContentDescription("In hand ", substring = true)).onLast(), rule.onNode(hasContentDescription("Trash ", substring = true)).fetchSemanticsNode().boundsInRoot.center)
        }
        rule.onNode(hasContentDescription("Trash 18")).performTouchInput { down(center); up() }; rule.waitForIdle()
        val cardAt = { k: Int -> rule.onAllNodes(hasContentDescription("In trash ", substring = true))[k].fetchSemanticsNode().positionInRoot }
        val placed = cardAt(9)
        rule.onAllNodes(hasContentDescription("In trash ", substring = true))[7].performTouchInput { down(center); repeat(10) { moveBy(Offset(0f, -40f)); advanceEventTime(16) }; advanceEventTime(200); up() }; rule.waitForIdle()
        assertTrue("The trash scrolled: $placed ${cardAt(9)}", placed.y - cardAt(9).y > 200f)
        settleImages(); shot("67p_goldfish_full_trash")
        val scrolled = cardAt(9)
        hold("In trash ", 9)
        settleImages(); shot("67q_goldfish_full_trash_menu")
        pick("Exile")
        // The next card took its place, without the pile jumping.
        assertEquals(scrolled.y, cardAt(9).y, 2f)
        rule.onNode(hasContentDescription("Trash 17")).assertExists()
        rule.onNode(hasContentDescription("Close trash")).performSemanticsAction(SemanticsActions.OnClick); rule.waitForIdle()

        // Battlefields: yours lists the deck's first, then a line, then every other one; the opponent's is
        // every battlefield. "None" clears a pick.
        rule.onNode(hasContentDescription("Pick your battlefield")).performClick(); rule.waitForIdle()
        settleImages(); shot("67f_goldfish_pick_battlefield")
        val firstField = all("Battlefield ").first().config[SemanticsProperties.ContentDescription].first().removePrefix("Battlefield ")
        rule.onAllNodes(hasContentDescription("Battlefield ", substring = true))[0].performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Battlefield $firstField, change your battlefield")).assertExists()
        rule.onNode(hasContentDescription("Pick their battlefield")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("No battlefield")).assertDoesNotExist()
        rule.onAllNodes(hasContentDescription("Battlefield ", substring = true))[2].performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Pick their battlefield")).assertDoesNotExist()
        rule.onNode(hasContentDescription("Battlefield $firstField, change your battlefield")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("No battlefield")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Pick your battlefield")).assertExists()
        settleImages(); shot("67g_goldfish_board")

        // Leaving asks first: keep playing, or end the game and go back to the sample hand.
        rule.onNode(hasContentDescription("Back")).performClick(); rule.waitForIdle()
        rule.onNode(hasText("End this game?")).assertExists()
        screenShot("67h_goldfish_end")
        click("Keep playing")
        rule.onNode(hasText("Next turn")).assertExists()
        rule.onNode(hasContentDescription("Back")).performClick(); rule.waitForIdle()
        click("End game")
        rule.waitFor("Play ›")
        // ⋮ → New hand ends the game too, and deals a fresh hand.
        click("Play ›"); rule.waitFor("Next turn")
        rule.onNode(hasContentDescription("Game options")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("New hand")).performClick(); rule.waitForIdle()
        click("End game")
        rule.waitFor("Keep hand")
    }

    /**
     * Goldfish motion, measured frame by frame (16 ms): drops (also one that changes nothing), draws, channels,
     * a raised hand card and undo glide steadily to their place (never frozen, then jumping); cards that only ready stay put.
     */
    @Test
    fun goldfishMotion() {
        val code = "CIAAAAAAAAAQCAAAA4AACAIAABMQAAILAAAAICIMDMOVOX3AM5UHIAIDAAACO6XYAEAQKAAABX3QDGACUABKIAQAAEBQAAAWDBOQCAQAABMHE"
        launch()
        click("Decks"); click("Import")
        rule.onNode(hasSetTextAction() and hasText("Deck code or list", substring = true)).performTextInput(code); rule.waitForIdle()
        confirm("Import"); rule.waitFor("Imported deck")
        rule.onNode(hasContentDescription("Deck options")).performClick(); rule.waitForIdle()
        click("Sample hand"); rule.waitFor("Keep hand")
        click("Keep hand"); rule.waitFor("Play ›")
        click("Play ›"); rule.waitFor("Next turn")
        val hand = { rule.onAllNodes(hasContentDescription("In hand ", substring = true)) }
        val pool = { rule.onAllNodes(hasContentDescription("Rune ", substring = true) and !hasContentDescription("Rune deck", substring = true)) }
        val legend = { rule.onNode(hasContentDescription("Legend ", substring = true) and !hasContentDescription("zone", substring = true)) }
        fun desc(n: SemanticsNodeInteraction) = n.fetchSemanticsNode().config[SemanticsProperties.ContentDescription].first()
        // The node's centre on screen (with its glide) each frame after the action.
        fun track(frames: Int, node: () -> SemanticsNodeInteraction, action: () -> Unit): List<Offset> {
            rule.mainClock.autoAdvance = false
            action()
            val path = List(frames) { rule.mainClock.advanceTimeBy(16); node().fetchSemanticsNode().boundsInRoot.center }
            rule.mainClock.autoAdvance = true; rule.waitForIdle()
            return path
        }
        fun assertGlides(label: String, path: List<Offset>) {
            val end = path.last()
            val d = path.map { (it - end).getDistance() }
            assertTrue("$label starts away from its place: $d", d.first() > 30f)
            for (i in 1 until d.size) assertTrue("$label moves steadily to its place (frame $i): $d", d[i] <= d[i - 1] + 1.5f)
            assertTrue("$label isn't frozen: $d", d[d.size / 3] < d.first() * 0.75f)
            assertTrue("$label settles: $d", d[d.size - 2] < 1f)
        }
        fun assertStill(label: String, path: List<Offset>) {
            val spread = path.maxOf { (it - path.first()).getDistance() }
            assertTrue("$label stays put: $path", spread < 3f)
        }
        fun dragTo(node: SemanticsNodeInteraction, to: Offset) {
            val from = node.fetchSemanticsNode().boundsInRoot.center
            node.performTouchInput { val start = center; down(start); repeat(12) { k -> moveTo(start + (to - from) * ((k + 1) / 12f)) } }
            rule.waitForIdle()
        }
        fun center(d: String) = rule.onNode(hasContentDescription(d)).fetchSemanticsNode().boundsInRoot.center

        // A card dropped on a battlefield glides there from under the finger.
        val name = desc(hand().onLast()).removePrefix("In hand ")
        dragTo(hand().onLast(), center("Your battlefield"))
        val dropped = { rule.onNode(hasContentDescription("Your battlefield $name", substring = true)) }
        assertGlides("A dropped card", track(40, dropped) { hand().onLast().performTouchInput { up() } })
        // Predicting: cards fly out of the deck; the ones there make room.
        val predicted = { rule.onAllNodes(hasContentDescription("Predicted ", substring = true)) }
        rule.onNode(hasContentDescription("Deck 35")).performTouchInput { down(center); advanceEventTime(350); up() }; rule.waitForIdle()
        assertGlides("A predicted card", track(40, { predicted()[0] }) {
            rule.onNode(hasContentDescription("Predict")).performClick()
            repeat(5) { if (predicted().fetchSemanticsNodes().isEmpty()) rule.mainClock.advanceTimeByFrame() }
        })
        assertGlides("One more", track(40, { predicted()[1] }) {
            rule.onNode(hasContentDescription("1 more")).performClick()
            repeat(5) { if (predicted().fetchSemanticsNodes().size < 2) rule.mainClock.advanceTimeByFrame() }
        })
        rule.onNode(hasContentDescription("Close predict")).performSemanticsAction(SemanticsActions.OnClick); rule.waitForIdle()
        // The legend can't leave: dropped elsewhere, it glides back to its zone.
        dragTo(legend(), center("Your battlefield"))
        assertGlides("The legend dropped back", track(40, legend) { legend().performTouchInput { up() } })
        // DRAW: the card glides from the deck into the hand.
        assertGlides("A drawn card", track(40, { hand().onLast() }) { rule.onNode(hasContentDescription("Draw")).performClick() })
        // Quick draws: the hand reflows under cards still gliding; none stalls and pushes off again.
        rule.mainClock.autoAdvance = false
        val xs = mutableListOf<Float>()
        val drawn = hand().fetchSemanticsNodes().size // the first card drawn: out of the deck while its slot moves on
        fun sample(n: Int) = repeat(n) { rule.mainClock.advanceTimeBy(16); xs += hand()[drawn].fetchSemanticsNode().boundsInRoot.center.x }
        repeat(2) { rule.onNode(hasContentDescription("Draw")).performClick(); sample(4) }
        rule.onNode(hasContentDescription("Draw")).performClick(); sample(40)
        rule.mainClock.autoAdvance = true; rule.waitForIdle()
        assertTrue("The hand moves as cards come in: $xs", abs(xs.last() - xs.first()) > 20f)
        // After the last draw its slot stays where it is (each draw before it moved the slot).
        val settling = xs.takeLast(40)
        val past = if (settling.last() > settling.first()) settling.max() - settling.last() else settling.last() - settling.min()
        assertTrue("It doesn't wobble past its slot and back: $xs", past < 3f)
        val steps = xs.zipWithNext { a, b -> abs(b - a) }
        // Stop-and-go (the old jitter): a sudden slowdown, then speeding up again.
        for (k in 1 until steps.size - 1) if (steps[k] < 0.35f * steps[k - 1])
            assertTrue("The hand keeps gliding while cards come in (frame $k): $xs", steps[k + 1] <= steps[k] + 1f)
        repeat(3) { rule.onNode(hasContentDescription("Undo")).performClick(); rule.waitForIdle() }
        // NEXT TURN: a channeled rune glides out of the rune deck, the legend and a ready card stay where they are.
        legend().performClick(); rule.waitForIdle()
        assertTrue(desc(legend()).endsWith(", exhausted"))
        assertStill("The legend readying", track(40, legend) { rule.onNode(hasContentDescription("Next turn")).performClick() })
        rule.mainClock.advanceTimeBy(2000); rule.waitForIdle()
        assertGlides("A channeled rune", track(40, { pool().onLast() }) { rule.onNode(hasContentDescription("Next turn")).performClick() })
        rule.mainClock.advanceTimeBy(2000); rule.waitForIdle()
        assertStill("A card on the board", track(40, dropped) { rule.onNode(hasContentDescription("Next turn")).performClick() })
        rule.mainClock.advanceTimeBy(2000); rule.waitForIdle()
        // A tapped hand card rises above the fan.
        val names = hand().fetchSemanticsNodes().map { it.config[SemanticsProperties.ContentDescription].first() }
        val second = names.first { n -> names.count { it == n } == 1 }.removePrefix("In hand ")
        val raisedCard = { rule.onNode(hasContentDescription("In hand $second", substring = true)) }
        assertGlides("A raised card", track(40, raisedCard) { raisedCard().performSemanticsAction(SemanticsActions.OnClick) })
        assertTrue(desc(raisedCard()).endsWith(", raised"))
        // The open trash: its cards fly out of the pile, and one taken to the hand flies on from there.
        raisedCard().performSemanticsAction(SemanticsActions.OnClick); rule.waitForIdle()
        repeat(2) { k ->
            dragTo(hand().onLast(), center("Trash $k"))
            hand().onLast().performTouchInput { up() }; rule.waitForIdle()
        }
        val inTrash = { rule.onAllNodes(hasContentDescription("In trash ", substring = true)) }
        assertGlides("A card of the opened trash", track(40, { inTrash()[1] }) {
            rule.onNode(hasContentDescription("Trash 2")).performTouchInput { down(center); up() }
            repeat(5) { if (inTrash().fetchSemanticsNodes().size < 2) rule.mainClock.advanceTimeByFrame() }
        })
        inTrash()[0].performSemanticsAction(SemanticsActions.OnLongClick); rule.waitForIdle()
        assertGlides("A card taken from the trash", track(40, { hand().onLast() }) { rule.onNode(hasContentDescription("To hand")).performClick() })
        rule.onNode(hasContentDescription("Close trash")).performSemanticsAction(SemanticsActions.OnClick); rule.waitForIdle()
        repeat(3) { rule.onNode(hasContentDescription("Undo")).performClick(); rule.waitForIdle() }
        // Undo puts the dropped card back in the hand, gliding.
        repeat(5) { rule.onNode(hasContentDescription("Undo")).performClick(); rule.waitForIdle() } // the 3 turns, the legend, the draw
        assertGlides("An undone drop", track(40, { rule.onNode(hasContentDescription("In hand $name", substring = true)) }) {
            rule.onNode(hasContentDescription("Undo")).performClick()
        })
    }

    /** Goldfishing with the phone on its side: turned mid-game (nothing lost), every place on screen, drags, a raised card, predicting. */
    @Test
    fun goldfishSideways() {
        val code = "CIAAAAAAAAAQCAAAA4AACAIAABMQAAILAAAAICIMDMOVOX3AM5UHIAIDAAACO6XYAEAQKAAABX3QDGACUABKIAQAAEBQAAAWDBOQCAQAABMHE"
        launch()
        click("Decks"); click("Import")
        rule.onNode(hasSetTextAction() and hasText("Deck code or list", substring = true)).performTextInput(code); rule.waitForIdle()
        confirm("Import"); rule.waitFor("Imported deck")
        rule.onNode(hasContentDescription("Deck options")).performClick(); rule.waitForIdle()
        click("Sample hand"); rule.waitFor("Keep hand")
        click("Keep hand"); rule.waitFor("Play ›")
        click("Play ›"); rule.waitFor("Next turn")
        fun node(d: String) = rule.onNode(hasContentDescription(d))
        fun some(d: String) = rule.onAllNodes(hasContentDescription(d, substring = true))
        fun names(d: String) = some(d).fetchSemanticsNodes().map { it.config[SemanticsProperties.ContentDescription].first().removePrefix(d) }
        fun hold(n: SemanticsNodeInteraction) { n.performTouchInput { down(center); advanceEventTime(350); up() }; rule.waitForIdle() }
        val kept = names("In hand ")
        // Turned while predicting: the same cards are still turned up.
        hold(node("Deck 35")); node("Predict").performClick(); rule.waitForIdle()
        node("1 more").performClick(); rule.waitForIdle()
        val seen = names("Predicted ")
        RuntimeEnvironment.setQualifiers("+land"); scenario!!.recreate(); rule.waitForIdle()
        val root = rule.onRoot().fetchSemanticsNode().boundsInRoot
        assertTrue("On its side: $root", root.width > root.height)
        assertEquals(seen, names("Predicted "))
        repeat(2) { node("1 more").performClick(); rule.waitForIdle() }
        settleImages(); shot("68_sideways_predict")
        hold(some("Predicted ")[1])
        settleImages(); shot("68b_sideways_predict_menu")
        node("Top of deck").performClick(); rule.waitForIdle()
        assertEquals(seen[1], names("Predicted ")[0])
        // Many cards: it scrolls along, and the next tile stays in sight.
        repeat(9) { node("1 more").performClick(); rule.waitForIdle() }
        assertEquals(13, names("Predicted ").size)
        node("1 more").assertIsDisplayed()
        settleImages(); shot("68c_sideways_predict_many")
        some("Predicted ")[12].performTouchInput { down(center); up() }; rule.waitForIdle()
        settleImages(); shot("68d_sideways_card")
        some("Put ").onFirst().performClick(); rule.waitForIdle()
        node("Close predict").performSemanticsAction(SemanticsActions.OnClick); rule.waitForIdle()

        // Everything is on screen, and nothing overlaps.
        assertEquals(kept, names("In hand "))
        val places = listOf("Your battlefield", "Their battlefield", "Base", "Legend zone", "Champion zone", "Rune deck 10", "Deck 35", "Trash 0", "Draw", "Next turn", "Back", "Undo", "Game options", "More points", "Fewer points")
            .associateWith { node(it).fetchSemanticsNode().boundsInRoot }
        for ((n, b) in places) assertTrue("$n is on screen: $b in $root", b.left >= root.left && b.top >= root.top && b.right <= root.right && b.bottom <= root.bottom)
        val list = places.entries.toList()
        for (i in list.indices) for (j in i + 1 until list.size) assertFalse("${list[i]} and ${list[j]} overlap", list[i].value.deflate(1f).overlaps(list[j].value.deflate(1f)))
        settleImages(); shot("68e_sideways_start")
        // Drags land; the champion's zone closes once it's gone and the runes take its room.
        fun drag(n: SemanticsNodeInteraction, to: String) {
            val from = n.fetchSemanticsNode().boundsInRoot.center; val at = node(to).fetchSemanticsNode().boundsInRoot.center
            n.performTouchInput { val s = center; down(s); repeat(12) { k -> moveTo(s + (at - from) * ((k + 1) / 12f)) }; up() }; rule.waitForIdle()
        }
        drag(some("In hand ").onLast(), "Their battlefield")
        assertEquals(kept.size - 1, names("In hand ").size)
        drag(rule.onNode(hasContentDescription("Champion ", substring = true) and !hasContentDescription("Champion zone")), "Base")
        node("Champion zone").assertDoesNotExist()
        repeat(3) { node("Next turn").performClick(); rule.waitForIdle(); rule.mainClock.advanceTimeBy(2000); rule.waitForIdle() }
        drag(some("In hand ").onFirst(), "Trash 0")
        hold(some("Base ").onFirst()); node("Exile").performClick(); rule.waitForIdle()
        drag(some("In hand ").onFirst(), "Base")
        drag(some("In hand ").onFirst(), "Your battlefield")
        settleImages(); shot("68f_sideways_board")
        some("In hand ")[0].performTouchInput { down(center); up() }; rule.waitForIdle()
        rule.onNode(hasContentDescription(", raised", substring = true)).fetchSemanticsNode().boundsInRoot.let { assertTrue("Raised, all of it shows: $it", it.bottom <= root.bottom && it.height > root.height * 0.4f) }
        settleImages(); shot("68g_sideways_raised")
        node("Pick your battlefield").performClick(); rule.waitForIdle()
        settleImages(); shot("68h_sideways_battlefields")
        some("Battlefield ").onFirst().performClick(); rule.waitForIdle()
        node("Game options").performClick(); rule.waitForIdle()
        screenShot("68i_sideways_options")
        node("New hand").performClick(); rule.waitForIdle()
        screenShot("68j_sideways_end")
        // And back upright, the game goes on.
        click("Keep playing")
        RuntimeEnvironment.setQualifiers("+port"); scenario!!.recreate(); rule.waitForIdle()
        rule.onNode(hasText("Turn 4")).assertExists()
        settleImages(); shot("68k_upright_again")
    }

    /** Turns the phone (the activity is recreated, as on a real one). */
    private fun turn(sideways: Boolean) { RuntimeEnvironment.setQualifiers(if (sideways) "+land" else "+port"); scenario!!.recreate(); rule.waitForIdle() }

    /** Scoring is always upright, also when the match starts with the phone on its side; other screens turn. */
    @Test
    fun counterStaysUpright() {
        fun orientation(): Int { var o = 0; scenario!!.onActivity { o = it.requestedOrientation }; return o }
        launch()
        turn(true)
        click("Start"); rule.waitFor("Who goes first?")
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, orientation())
        turn(false) // what Android does then
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, orientation())
        click("You")
        press("You", "Hold", 2)
        rule.onNode(hasContentDescription("Match options")).performClick(); rule.waitForIdle()
        click("Settings")
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, orientation())
        rule.onNode(hasContentDescription("Back")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("You score 2")).assertExists()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, orientation())
        rule.onNode(hasContentDescription("Match options")).performClick(); rule.waitForIdle()
        click("Abandon match"); click("Discard"); rule.waitFor("Log a past match")
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, orientation())
    }

    /** Every screen but the counter with the phone on its side: what's needed is on screen, and what was open stays open. */
    @Test
    fun screensSideways() = allScreensSideways("70")

    @Test
    @Config(qualifiers = "w360dp-h740dp")
    fun screensSidewaysOnASmallPhone() = allScreensSideways("70s")

    private fun allScreensSideways(name: String) {
        val code = "CIAAAAAAAAAQCAAAA4AACAIAABMQAAILAAAAICIMDMOVOX3AM5UHIAIDAAACO6XYAEAQKAAABX3QDGACUABKIAQAAEBQAAAWDBOQCAQAABMHE"
        fun back() { rule.onAllNodes(hasContentDescription("Back")).onFirst().performClick(); rule.waitForIdle() }
        var n = 0
        fun page(what: String) { settleImages(); shot("${name}_%02d_sideways_$what".format(n++)) }
        launch(); rule.waitFor("Log a past match")
        turn(true)
        // Tabs down the left, all of them in reach.
        val root = rule.onRoot().fetchSemanticsNode().boundsInRoot
        val tabs = listOf("Play", "Matches", "Cards", "Decks", "Settings").map { t ->
            rule.onAllNodes(hasText(t)).fetchSemanticsNodes().map { it.boundsInRoot }.minBy { it.left }
        }
        tabs.forEach { assertTrue("$it in $root", it.left < root.width * 0.12f && it.top >= 0 && it.bottom <= root.bottom) }
        for (i in 1 until tabs.size) assertTrue(tabs[i].top >= tabs[i - 1].bottom - 1f)
        pickLegend("Your legend", "Ahri")
        rule.onNode(hasText("Start")).assertIsDisplayed(); rule.onNode(hasText("Log a past match")).assertIsDisplayed()
        page("play")
        rule.onNode(hasContentDescription("Their legend")).performClick(); rule.waitForIdle()
        page("legends")
        turn(false); rule.onNode(hasText("Their legend")).assertExists(); turn(true)
        back()
        click("Log a past match"); click("Won"); page("log"); back()

        seedHistory(); rule.waitForIdle()
        click("Matches"); rule.onAllNodes(hasContentDescription("vs Jinx")).onFirst().assertIsDisplayed(); page("matches")
        click("Legends"); page("stats")
        rule.onNode(hasText("Ahri") and hasClickAction()).performClick(); rule.waitForIdle(); page("legend"); back()
        click("Fields"); page("fields")
        click("History")
        rule.onAllNodes(hasContentDescription("vs Jinx")).onFirst().performClick(); rule.waitForIdle()
        rule.onNode(hasText("Rematch")).assertIsDisplayed()
        page("match"); back()

        click("Cards"); page("cards")
        rule.onNode(hasSetTextAction()).performTextInput("ahri"); rule.waitForIdle(); page("search")
        rule.onAllNodes(hasContentDescription("Card ", substring = true)).onFirst().performClick(); rule.waitForIdle()
        page("card"); back()
        rule.onNode(hasSetTextAction()).performTextClearance(); rule.waitForIdle()
        click("+ Filters"); page("filters"); vm { it.cardFiltersOpen.value = false }
        rule.onNode(hasText("Fields")).performScrollTo().performClick(); rule.waitForIdle(); page("battlefield_cards")
        rule.onAllNodes(hasContentDescription("Card ", substring = true)).onFirst().performClick(); rule.waitForIdle()
        page("battlefield"); back()
        rule.onNode(hasText("Collection")).performScrollTo().performClick(); rule.waitForIdle(); page("collection")
        rule.onNode(hasText("Library")).performScrollTo().performClick(); rule.waitForIdle()

        click("Decks"); click("Import")
        type("Deck code or list", code)
        turn(false); turn(true) // what was pasted is still there
        page("import")
        confirm("Import"); rule.waitFor("Imported deck")
        page("deck")
        rule.onNode(hasContentDescription("Add cards")).assertIsDisplayed()
        rule.onNode(hasContentDescription("List view")).performClick(); rule.waitForIdle(); page("deck_list")
        rule.onNode(hasContentDescription("Grid view")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Stats tab")).performClick(); rule.waitForIdle(); page("deck_stats")
        rule.onNode(hasContentDescription("Deck tab")).performClick(); rule.waitForIdle()

        // Adding cards: the tray down the right; a tap adds, a drag onto it too, and out of it takes one out.
        addCards()
        rule.onNode(hasContentDescription("Main 40 of 40")).assertIsDisplayed()
        val tray = rule.onNode(hasContentDescription("Deck tray")).fetchSemanticsNode().boundsInRoot
        assertEquals(root.right, tray.right, 3f); assertEquals(root.height, tray.height, 6f)
        page("add_cards")
        fun drag(node: SemanticsNodeInteraction, to: Offset) {
            val from = node.fetchSemanticsNode().boundsInRoot
            node.performTouchInput { val s = Offset(width / 2f, 12f); down(s); advanceEventTime(250); repeat(8) { k -> moveTo(s + (to - from.topLeft - s) * ((k + 1) / 8f)) } }; rule.waitForIdle()
            node.performTouchInput { up() }; rule.waitForIdle()
        }
        drag(rule.onAllNodes(hasContentDescription("Tray card", substring = true)).onFirst(), Offset(root.width * 0.25f, root.height * 0.8f))
        rule.onNode(hasContentDescription("Main 39 of 40")).assertExists()
        rule.onNode(hasContentDescription("Stacks")).performClick(); rule.waitForIdle(); page("add_cards_stacks")
        rule.onNode(hasContentDescription("Add to maybe")).performClick(); rule.waitForIdle()
        val library = rule.onNode(hasScrollToIndexAction() and hasAnyDescendant(hasContentDescription("Card ", substring = true)))
        library.performScrollToIndex(1); rule.waitForIdle()
        val card = rule.onAllNodes(hasContentDescription("Card ", substring = true)).onFirst()
        drag(card, tray.center)
        rule.onNode(hasContentDescription("Maybe 1")).assertExists()
        rule.onNode(hasContentDescription("Grid")).performClick(); rule.waitForIdle()
        // Pulled up before the phone was turned: sideways there's no such tray, so back leaves the page at once.
        turn(false); rule.onNode(hasContentDescription("Expand tray")).performClick(); rule.waitForIdle(); turn(true)
        systemBack(); rule.onNode(hasContentDescription("Deck tray")).assertDoesNotExist()

        rule.onNode(hasContentDescription("Deck options")).performClick(); rule.waitForIdle()
        screenShot("${name}_%02d_sideways_deck_menu".format(n++))
        click("Card arts"); page("arts"); back()
        rule.onNode(hasContentDescription("Deck options")).performClick(); rule.waitForIdle()
        click("Sample hand"); rule.waitFor("Keep hand")
        rule.onAllNodes(hasContentDescription("Hand ", substring = true)).onFirst().performClick(); rule.waitForIdle()
        page("hand")
        val hand = rule.onAllNodes(hasContentDescription("Hand ", substring = true)).fetchSemanticsNodes().map { it.boundsInRoot }
        assertEquals(4, hand.size)
        val button = rule.onNode(hasContentDescription("Mulligan 1")).fetchSemanticsNode().boundsInRoot
        hand.forEach { assertTrue("$it above $button", it.top >= 0 && it.bottom <= button.top) }
        back(); back()
        page("decks")
        click("+ New deck"); page("new_deck"); back()
        click("Settings"); page("settings")
        turn(false)
        rule.onNode(hasText("Theme")).assertExists()
    }

    @Test
    fun trayWithAFullDeck() {
        val code = "CIAAAAAAAAAQCAAAA4AACAIAABMQAAILAAAAICIMDMOVOX3AM5UHIAIDAAACO6XYAEAQKAAABX3QDGACUABKIAQAAEBQAAAWDBOQCAQAABMHE"
        launch()
        click("Decks"); click("Import")
        rule.onNode(hasSetTextAction() and hasText("Deck code or list", substring = true)).performTextInput(code); rule.waitForIdle()
        confirm("Import"); rule.waitFor("Imported deck")
        addCards(); rule.waitFor("Search cards")
        rule.onNode(hasContentDescription("Main 40 of 40")).assertExists()
        settleImages(); shot("49_tray_full_grid")
        var frame = 0
        fun frames(n: Int, action: () -> Unit) {
            rule.mainClock.autoAdvance = false
            action()
            // Frames once, from the light run (the dark run would write over them).
            repeat(n) { if (prefix.isEmpty()) { if (it % 4 == 0) Thread.sleep(60); rule.onRoot().captureRoboImage("screenshots/anim/trayfull_%03d.png".format(frame++)) }; rule.mainClock.advanceTimeBy(20) }
            rule.mainClock.autoAdvance = true; rule.waitForIdle()
        }
        frames(10) {}
        frames(36) { rule.onNode(hasContentDescription("Stacks")).performClick() }
        settleImages(); shot("49b_tray_full_stacks")
        frames(40) { rule.onNode(hasContentDescription("Expand tray")).performClick() }
        settleImages(); shot("49c_tray_full_fanned")
        frames(36) { rule.onNode(hasContentDescription("Group by type")).performClick() }
        settleImages(); shot("49d_tray_full_by_cost")
        frames(36) { rule.onNode(hasContentDescription("Group by cost")).performClick() }
        frames(36) { rule.onNode(hasContentDescription("Shrink tray")).performClick() }
        frames(36) { rule.onNode(hasContentDescription("Grid")).performClick() }
        frames(10) {}
        // The deck page opens as a stacked grid; Battlefields and Runes come before the sideboard. Coming back
        // from a card page finds it scrolled where it was left.
        doneAdding()
        rule.onNode(hasContentDescription("Stacked, on")).assertExists()
        val y = { t: String -> rule.onNode(hasText(t), useUnmergedTree = true).fetchSemanticsNode().positionInRoot.y }
        listOf("Battlefields", "Runes", "Sideboard").map(y).let { assertTrue("$it", it[0] < it[1] && it[1] < it[2]) }
        rule.onNode(hasText("Runes")).performScrollTo(); rule.waitForIdle()
        val before = y("Runes")
        val cards = rule.onAllNodes(hasContentDescription("Deck card", substring = true))
        val i = cards.fetchSemanticsNodes().indexOfFirst { it.boundsInRoot.top > 200f && it.boundsInRoot.bottom < before }
        cards[i].performClick(); rule.waitForIdle()
        rule.onAllNodes(hasContentDescription("Back")).onFirst().performClick(); rule.waitForIdle()
        assertEquals(before, y("Runes"), 1f)
        settleImages(); shot("49e_deck_page_order")
    }

    /** Importing a deck code from a deck site, its sideboard and maybeboard. */
    @Test
    fun sideboardsAndDeckCodes() {
        val code = "CIAAAAAAAAAQCAAAA4AACAIAABMQAAILAAAAICIMDMOVOX3AM5UHIAIDAAACO6XYAEAQKAAABX3QDGACUABKIAQAAEBQAAAWDBOQCAQAABMHE"
        launch()
        click("Decks")
        click("Import")
        rule.onNode(hasSetTextAction() and hasText("Deck code or list", substring = true)).performTextInput(code); rule.waitForIdle()
        confirm("Import")
        rule.waitFor("Imported deck")
        rule.onNode(hasContentDescription("Main 40 of 40")).assertExists()
        rule.onNode(hasContentDescription("Side 8 of 10")).assertExists()
        deckView("List view")
        // The sideboard sits under the main deck; ⇄ moves cards between boards.
        rule.onNode(hasText("Sideboard")).performScrollTo(); rule.waitForIdle()
        settleImages()
        shot("45_deck_sideboard")
        // Tap a row to open its controls, then ⇄ Move.
        rule.onNode(hasContentDescription("Thermo Beam side 2")).performScrollTo().performClick(); rule.waitForIdle()
        settleImages()
        shot("45b_deck_row_open")
        rule.onNode(hasContentDescription("Move Thermo Beam side")).performScrollTo().performClick(); rule.waitForIdle()
        settleImages()
        shot("46_move_sheet")
        rule.onNode(hasContentDescription("Move one to maybe")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Thermo Beam maybe 1")).assertExists()
        rule.onNode(hasContentDescription("Side 7 of 10")).assertExists()
        rule.onNode(hasText("Maybeboard")).performScrollTo(); rule.waitForIdle()
        shot("47_deck_maybe")
        // The maybeboard follows the view like every other section.
        rule.onNode(hasContentDescription("Grid view", substring = true)).performScrollTo().performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Thermo Beam maybe 1")).assertDoesNotExist()
        rule.onAllNodes(hasContentDescription("Deck card Thermo Beam")).onLast().performScrollTo(); settleImages()
        shot("47b_deck_maybe_grid")
        rule.onNode(hasContentDescription("List view", substring = true)).performScrollTo().performClick(); rule.waitForIdle()
        // Adding cards: the dock picks the board.
        addCards()
        rule.onNode(hasContentDescription("Add to side", substring = true)).performClick(); rule.waitForIdle()
        type("Search cards", "Mega-Mech")
        rule.onNode(hasContentDescription("Card Mega-Mech")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("2 in side")).assertExists()
        rule.onNode(hasContentDescription("Add to maybe", substring = true)).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Card Mega-Mech")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("1 in maybe")).assertExists()
        settleImages()
        shot("48_add_cards_boards")
        doneAdding()
        rule.onNode(hasContentDescription("Side 8 of 10")).assertExists()
        // The deck code copies out and reads back the same.
        tap("Copy deck code")
        val clip = (context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).primaryClip!!.getItemAt(0).text.toString()
        val back = DeckCodes.toDeck(clip, "x").first!!
        assertEquals(8, back.sideSize)
        assertEquals(40, back.mainSize)
        // No sideboarding during a match: the phone stays on the table, nothing to reveal.
        rule.onNode(hasContentDescription("Back")).performSemanticsAction(SemanticsActions.OnClick); rule.waitForIdle()
        click("Play")
        rule.waitFor("Log a past match")
        rule.onNode(hasContentDescription("Your deck")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Pick deck Imported deck")).performClick(); rule.waitForIdle()
        pickLegend("Their legend", "Mordekaiser")
        click("Start")
        rule.waitFor("Who goes first?")
        click("You")
        press("You", "Conquer", 8)
        rule.onAllNodes(hasContentDescription("Sideboard")).assertCountEquals(0)
    }

    @Test
    fun emptyHistory() {
        launch()
        click("Matches")
        rule.waitFor("No matches yet")
        shot("17_matches_empty")
        click("Legends")
        rule.waitFor("No legends yet")
        shot("18_legends_empty")
    }

    /** Two weeks of evenings with a few legends and named opponents. */
    private fun seedHistory() = runBlocking(Dispatchers.IO) {
        val day = 24 * 60 * 60 * 1000L
        data class S(val daysAgo: Int, val hour: Int, val mine: String, val opp: String, val name: String, val results: List<Outcome>)
        val W = Outcome.WIN; val L = Outcome.LOSS; val D = Outcome.DRAW
        listOf(
            S(0, 19, "Ahri", "Jinx", "Morgan", listOf(W, L, W)),
            S(0, 20, "Ahri", "Garen", "Tyler", listOf(L, L)),
            S(0, 20, "Ahri", "Irelia", "", listOf(W, W)),
            S(3, 18, "Ahri", "Jinx", "Morgan", listOf(W, W)),
            S(3, 19, "Diana", "Zed", "Riley", listOf(D, W, L)),
            S(6, 20, "Ahri", "Garen", "Tyler", listOf(W, L, W)),
            S(6, 21, "Diana", "Jinx", "Morgan", listOf(L, W, L)),
            S(10, 19, "Akali", "Rek'Sai", "Sam", listOf(W, W)),
            S(13, 20, "Ahri", "Jinx", "Morgan", listOf(L, W, W)),
            S(40, 20, "Ahri", "Lux", "", listOf(W, W)),
        ).forEach { s ->
            val start = NOW - s.daysAgo * day - (21 - s.hour) * 3_600_000L
            var t = start
            val games = s.results.mapIndexed { i, o ->
                val g = Game(
                    wentFirst = if (i % 2 == 0) Side.ME else Side.OPP, startedAt = t, endedAt = t + 15 * 60_000, outcome = o,
                    events = listOf(PointEvent(if (o == Outcome.WIN) Side.ME else Side.OPP, PointKind.HOLD, 8, 14 * 60_000)),
                    battlefields = mapOf(
                        Side.ME to listOf("Altar of Blood", "Risen Altar", "Ravenbloom Conservatory")[(i + s.daysAgo) % 3],
                        Side.OPP to listOf("Sunken Temple", "Ravenbloom Conservatory")[(i + s.hour) % 2],
                    ),
                )
                t += 17 * 60_000
                g
            }
            store.save(Match(format = Format.BO3, myLegend = s.mine, oppName = s.name, oppLegend = s.opp, startedAt = start, endedAt = t, games = games))
        }
    }

    /** The scanner's camera in tests: shows the last picture put in front of it. */
    private class FakeCamera : CameraView {
        val shown = mutableStateOf<Bitmap?>(null)
        @Volatile var onFrame: ((Picture) -> Unit)? = null
        override fun allowed(context: Context) = true

        @Composable
        override fun Show(torch: Boolean, onFrame: (Picture) -> Unit, modifier: Modifier) {
            this.onFrame = onFrame
            Box(modifier.background(Color(0xFF6B4F3A))) { shown.value?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) } }
        }
    }

    /** A card lying on the table, a little off the guide. */
    private fun cardOnTable(slug: String): Bitmap {
        val card = context.assets.open("cards/$slug.webp").use { BitmapFactory.decodeStream(it) }
        val out = Bitmap.createBitmap(480, 640, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out).apply { drawColor(0xFF6B4F3A.toInt()); rotate(3f, 240f, 320f) }
        canvas.drawBitmap(card, null, RectF(96f, 118f, 388f, 526f), Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    @Test
    fun scanningCardsIntoTheCollection() {
        val camera = FakeCamera()
        AppGraph.camera = camera
        launch()
        click("Cards")
        click("Collection")
        rule.waitFor("No cards yet")
        shot("80_collection_empty")
        rule.onNode(hasContentDescription("Scan cards")).performClick()
        rule.waitUntilAtLeastOneExists(hasContentDescription("Hold a card here"), timeoutMillis = 120_000)
        fun hold(slug: String?) {
            val bmp = slug?.let(::cardOnTable)
            camera.shown.value = bmp
            val frame = bmp?.let { Bitmap.createScaledBitmap(it, 240, 320, true).toPicture() } ?: Picture(240, 320, IntArray(240 * 320) { 0x6B4F3A })
            repeat(4) { camera.onFrame!!(frame) }
            rule.waitForIdle()
        }
        val cards = listOf("flame-chompers", "ahri-alluring", "abandon")
        hold(cards[0]); hold(null); hold(cards[0]); hold(cards[1]); hold(cards[2])
        rule.onNode(hasContentDescription("2 of Flame Chompers")).assertExists()
        rule.onNode(hasContentDescription("1 of ${Cards.bySlug(cards[1])!!.name}")).assertExists()
        rule.waitFor("Add 4 cards")
        rule.onNode(hasText("Beta")).assertIsDisplayed()
        shot("81_scanner")
        // Another printing of the same card, picked from its row.
        val ahri = Cards.bySlug(cards[1])!!
        if (ahri.printings.size > 1) {
            rule.onNode(hasContentDescription("Printings of ${ahri.name}")).performClick(); rule.waitForIdle()
            shot("82_scanner_printings")
            rule.onNode(hasContentDescription("Printing ${ahri.printings[1].code}")).performClick(); rule.waitForIdle()
        }
        rule.onNode(hasContentDescription("One more Flame Chompers")).performClick(); rule.waitForIdle()
        // Leaving asks first.
        rule.onNode(hasContentDescription("Back")).performClick(); rule.waitForIdle()
        rule.waitFor("Add 5 cards?")
        screenShot("83_scanner_leave")
        click("Cancel")
        click("Add 5 cards")
        rule.waitUntilAtLeastOneExists(hasContentDescription("3 owned"), timeoutMillis = 10_000)
        rule.waitFor("5 copies", substring = true)
        shot("84_collection")
        // The card's page: take one out.
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasContentDescription("Card Flame Chompers"))
        rule.onNode(hasContentDescription("Card Flame Chompers")).performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("One less Flame Chompers")).scrollIfNeeded().performClick()
        rule.waitUntilAtLeastOneExists(hasContentDescription("2 of Flame Chompers"), timeoutMillis = 10_000)
        shot("85_card_owned")
        rule.onAllNodes(hasContentDescription("Back")).onFirst().performClick(); rule.waitForIdle()
        // What's missing: everything else.
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasContentDescription("Show missing"))
        rule.onNode(hasContentDescription("Show missing")).performClick(); rule.waitForIdle()
        rule.waitFor("${Cards.all.size - 3} cards")
        shot("86_collection_missing")
        // Kept over a restart.
        scenario!!.close(); launch(); click("Cards"); click("Collection")
        rule.waitFor("4 copies", substring = true)
    }
}
