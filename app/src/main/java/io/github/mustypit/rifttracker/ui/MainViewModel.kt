package io.github.mustypit.rifttracker.ui

import android.app.Application
import android.net.Uri
import java.security.SecureRandom
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.mustypit.rifttracker.data.AppDb
import io.github.mustypit.rifttracker.data.Backup
import io.github.mustypit.rifttracker.data.BackupException
import io.github.mustypit.rifttracker.data.BackupStore
import io.github.mustypit.rifttracker.data.RestorePlan
import kotlinx.coroutines.CancellationException
import io.github.mustypit.rifttracker.data.MatchStore
import io.github.mustypit.rifttracker.game.PriceRange
import io.github.mustypit.rifttracker.game.AddResult
import io.github.mustypit.rifttracker.game.Format
import io.github.mustypit.rifttracker.game.GameRules
import io.github.mustypit.rifttracker.game.Match
import io.github.mustypit.rifttracker.game.MatchRules
import io.github.mustypit.rifttracker.game.Outcome
import io.github.mustypit.rifttracker.game.PointKind
import io.github.mustypit.rifttracker.game.Side
import io.github.mustypit.rifttracker.stats.Period
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.random.Random
import kotlin.random.asKotlinRandom
import androidx.compose.foundation.lazy.grid.LazyGridState
import io.github.mustypit.rifttracker.data.DeckStore
import io.github.mustypit.rifttracker.game.Board
import io.github.mustypit.rifttracker.game.CardQuery
import io.github.mustypit.rifttracker.game.Deck
import io.github.mustypit.rifttracker.game.Dice
import io.github.mustypit.rifttracker.game.SampleHand as Hand
import io.github.mustypit.rifttracker.game.Goldfish as Fish
import io.github.mustypit.rifttracker.game.DeckCodes
import io.github.mustypit.rifttracker.game.Cards
import io.github.mustypit.rifttracker.data.CollectionStore
import io.github.mustypit.rifttracker.game.Card
import io.github.mustypit.rifttracker.game.Collection
import io.github.mustypit.rifttracker.game.Owned
import io.github.mustypit.rifttracker.game.Printing
import io.github.mustypit.rifttracker.game.ScanList

/** The few things tests swap out. */
object AppGraph {
    var clock: () -> Long = System::currentTimeMillis
    /** The dice: the system's cryptographic random source (tests swap in a seeded one). */
    var random: Random = SecureRandom().asKotlinRandom()
    /** The scanner's camera; tests put pictures in front of it. */
    var camera: CameraView = PhoneCamera
}

enum class CardsView { Library, Collection }

enum class Tab(val label: String) { Play("Play"), Matches("Matches"), Cards("Cards"), Decks("Decks"), Settings("Settings") }

sealed interface Screen {
    data class MatchDetail(val id: Long) : Screen
    data class LegendDetail(val legend: String) : Screen
    data object LogMatch : Screen
    data object Settings : Screen
    data class CardDetail(val slug: String) : Screen
    data object NewDeck : Screen
    data class DeckDetail(val id: Long) : Screen
    data class DeckArts(val id: Long) : Screen
    data class SampleHand(val id: Long) : Screen
    data class Goldfish(val id: Long) : Screen
    data class DeckAddCards(val id: Long) : Screen
    data object Scan : Screen
}

/** What the Backup row in Settings shows. */
sealed interface BackupState {
    data object Idle : BackupState
    data object Working : BackupState
    /** A readable backup, waiting for the go-ahead; [plan] is what it would add. */
    data class Ready(val backup: Backup, val plan: RestorePlan) : BackupState
    data class Done(val message: String) : BackupState
}

/** Values to start a match with (rematch fills them in). */
data class MatchSetup(val format: Format = Format.BO3, val myLegend: String = "", val oppLegend: String = "", val deckId: Long? = null)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val store = MatchStore(AppDb.get(app).matches())
    private val deckStore = DeckStore(AppDb.get(app).decks())
    private val collectionStore = CollectionStore(AppDb.get(app).collection())
    private val now get() = AppGraph.clock()
    val settings = SettingsStore(app)

    private val _tab = MutableStateFlow(Tab.Play)
    val tab: StateFlow<Tab> = _tab.asStateFlow()
    private val _stack = MutableStateFlow<List<Screen>>(emptyList())
    val stack: StateFlow<List<Screen>> = _stack.asStateFlow()

    val history: StateFlow<List<Match>> = store.finished.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val period = MutableStateFlow(Period.ALL)

    /** The match being counted. Kept in memory for instant taps and saved after every change. */
    private val _active = MutableStateFlow<Match?>(null)
    val active: StateFlow<Match?> = _active.asStateFlow()
    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    val setup = MutableStateFlow(MatchSetup())

    // Card library: filters and scroll position survive opening a card and coming back.
    val cardSearch = MutableStateFlow(CardQuery())
    val cardFiltersOpen = MutableStateFlow(false)
    val cardsGrid = LazyGridState()
    private val kept = mutableMapOf<Pair<Screen, String>, Any>()
    /**
     * A screen's UI state (scroll positions, tabs) kept while it's on the stack, so coming back from a page opened
     * on top finds it where it was left. Leaving the screen forgets it: opened again, it starts fresh.
     */
    @Suppress("UNCHECKED_CAST")
    fun <T : Any> kept(screen: Screen, name: String, make: () -> T): T = kept.getOrPut(screen to name, make) as T

    private val saving = Mutex()

    init {
        viewModelScope.launch {
            saving.withLock { _active.value = store.activeNow() }
            _loaded.value = true
        }
        // A screen's kept state goes when the screen leaves the stack.
        viewModelScope.launch { _stack.collect { st -> kept.keys.removeAll { it.first !in st } } }
    }

    // Navigation

    fun selectTab(t: Tab) { _tab.value = t; _stack.value = emptyList() }
    fun push(s: Screen) { _stack.value = _stack.value + s }

    /** The picture the open card page came from ([CardFlight]): it grows out of that one and shrinks back into it. */
    private val _cardFlight = MutableStateFlow<CardFlight?>(null)
    val cardFlight: StateFlow<CardFlight?> = _cardFlight.asStateFlow()

    /** Opens a card's page; [from] is the picture tapped (null: the page slides in like any other). */
    fun openCard(slug: String, from: CardFlight? = null) {
        _cardFlight.value = from
        push(Screen.CardDetail(slug))
    }
    fun back(): Boolean {
        if (_stack.value.isNotEmpty()) { _stack.value = _stack.value.dropLast(1); return true }
        if (_tab.value != Tab.Play) { _tab.value = Tab.Play; return true }
        return false
    }

    /** Takes [s] off the stack wherever it is: it's gone (deleted, saved), so back must not end up on it. */
    private fun close(s: Screen) { _stack.update { st -> st.filter { it != s } } }

    // Counting

    private fun persist() = viewModelScope.launch {
        saving.withLock {
            val m = _active.value ?: return@withLock
            val saved = store.save(m)
            if (m.id == 0L) _active.update { it?.copy(id = saved.id) }
        }
    }

    fun startMatch(s: MatchSetup) {
        setup.value = s
        clearPending()
        _active.value = Match(format = s.format, myLegend = s.myLegend.trim(), oppLegend = s.oppLegend.trim(), startedAt = now, deck = s.deckId?.let(::deck))
        persist()
    }

    /** Forgets what belongs to the game on the table (a point to put back, battlefields picked for the next game). */
    private fun clearPending() { _lastRemoved.value = null; _pendingBattlefields.value = emptyMap() }

    /** Battlefields picked on the "who goes first" card, for the game about to start. */
    private val _pendingBattlefields = MutableStateFlow<Map<Side, String>>(emptyMap())
    val pendingBattlefields: StateFlow<Map<Side, String>> = _pendingBattlefields.asStateFlow()

    fun pickPendingBattlefield(side: Side, name: String?) {
        _pendingBattlefields.update { if (name == null) it - side else it + (side to name) }
    }

    /** Dice on screen for who goes first; tapping after they settle starts the game with the winner first. */
    private val _roll = MutableStateFlow<Dice.Roll?>(null)
    val roll: StateFlow<Dice.Roll?> = _roll.asStateFlow()

    fun startRoll() { if (_active.value != null) _roll.value = Dice.roll(AppGraph.random) }

    /** Back while the dice are out: who goes first is asked again. */
    fun cancelRoll() { _roll.value = null }

    fun finishRoll() {
        val r = _roll.value ?: return
        _roll.value = null
        chooseFirst(r.winner)
    }

    /** Starts the next game with [first] going first (picked on the card, or the dice's winner). */
    fun chooseFirst(first: Side) {
        val m = _active.value ?: return
        // A second tap (both players at once) finds the game already started.
        if (MatchRules.current(m) != null || MatchRules.isDecided(m)) return
        val started = MatchRules.startGame(m, first, now)
        val bfs = _pendingBattlefields.value
        _active.value = MatchRules.replaceCurrent(started, started.games.last().copy(battlefields = bfs))
        clearPending()
        persist()
    }

    /** Sets or clears a battlefield on a saved match's game (from the match review). */
    fun setBattlefield(matchId: Long, gameIndex: Int, side: Side, name: String?) = viewModelScope.launch {
        val m = history.value.firstOrNull { it.id == matchId } ?: return@launch
        val g = m.games.getOrNull(gameIndex) ?: return@launch
        store.save(m.copy(games = m.games.toMutableList().also { it[gameIndex] = g.withBattlefield(side, name) }))
    }

    fun addPoint(side: Side, kind: PointKind) {
        val m = _active.value ?: return
        val g = MatchRules.current(m) ?: return
        val r = GameRules.add(g, side, kind, now)
        if (r is AddResult.Added) {
            _lastRemoved.value = null // undo now means "take back this point"
            _active.value = MatchRules.replaceCurrent(m, r.game)
            persist()
        }
    }

    fun undo() {
        val m = _active.value ?: return
        val last = m.games.lastOrNull() ?: return
        // If the last thing done was taking a point off the side track, put it back.
        _lastRemoved.value?.let { (_, removed) ->
            _lastRemoved.value = null
            _active.value = MatchRules.replaceCurrent(m, GameRules.restorePoint(last, removed))
            persist()
            return
        }
        _active.value = MatchRules.undo(m)
        persist()
    }

    /** The last point taken off a side track, until something else happens (for undo). */
    private val _lastRemoved = MutableStateFlow<Pair<Side, GameRules.Removed>?>(null)

    /** Tapping a point on the side track: removes [side]'s [n]-th point (0 = oldest). */
    fun removePointAt(side: Side, n: Int) {
        val m = _active.value ?: return
        val g = m.games.lastOrNull() ?: return
        val (game, removed) = GameRules.removePoint(g, side, n, now) ?: return
        _active.value = MatchRules.replaceCurrent(m, game)
        _lastRemoved.value = side to removed
        persist()
    }

    /** XP from the pull-up panel, on the game in progress (or the one that just ended). */
    fun adjustXp(side: Side, delta: Int) {
        val m = _active.value ?: return
        val g = m.games.lastOrNull() ?: return
        _active.value = MatchRules.replaceCurrent(m, GameRules.adjustXp(g, side, delta))
        persist()
    }

    fun drawGame() {
        val m = _active.value ?: return
        val g = MatchRules.current(m) ?: return
        _lastRemoved.value = null // undo now means "take back the draw"
        _active.value = MatchRules.replaceCurrent(m, GameRules.endAsDraw(g, now))
        persist()
    }

    /**
     * Ends the running match early. [save] keeps it in history with the games played so far (the rest
     * marked "not played", no winner) and shows it in Matches like a finished match; otherwise it's deleted.
     */
    fun abandonMatch(save: Boolean = false) = viewModelScope.launch {
        saving.withLock {
            val m = _active.value
            if (m != null && save) _justSaved.value = store.save(MatchRules.abandon(m, now)).id
            else m?.takeIf { it.id != 0L }?.let { store.delete(it.id) }
            _active.value = null
            _roll.value = null
            clearPending()
        }
        if (save) selectTab(Tab.Matches)
    }

    /**
     * Saves the decided match and shows it arriving in Matches. Play stays filled in with the same players for a rematch.
     */
    fun finishMatch() = viewModelScope.launch {
        saving.withLock {
            val m = _active.value ?: return@withLock
            _justSaved.value = store.save(m.copy(endedAt = now)).id
            _active.value = null
            clearPending()
        }
        selectTab(Tab.Matches)
    }

    /** The match just saved at the table: Matches lets it in a moment after opening, so it's seen arriving. */
    private val _justSaved = MutableStateFlow<Long?>(null)
    val justSaved: StateFlow<Long?> = _justSaved.asStateFlow()
    fun showedSaved() { _justSaved.value = null }

    fun rematch(m: Match) {
        selectTab(Tab.Play)
        if (_active.value == null) startMatch(MatchSetup(m.format, m.myLegend, m.oppLegend, m.deck?.id?.takeIf { id -> deck(id) != null }))
    }

    // Decks

    val decks: StateFlow<List<Deck>> = deckStore.all.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Latest edits of open decks, shown at once and saved in the background (like the match). */
    private val _deckDrafts = MutableStateFlow<Map<Long, Deck>>(emptyMap())
    val deckDrafts: StateFlow<Map<Long, Deck>> = _deckDrafts.asStateFlow()
    private val deckSaving = Mutex()

    /** The deck screen's View · Group · Sort, kept while the app runs. */
    val deckView = MutableStateFlow(DeckView.Grid)
    val deckGroup = MutableStateFlow(DeckGroup.Type)
    val deckSort = MutableStateFlow(DeckSort.Energy)
    /** Grid: one card per name with its count (Piltover's "stack duplicates"), else every copy. */
    val deckStacked = MutableStateFlow(true)
    /** The deck tray's view (grid by default, owner) and grouping (by type by default, owner). */
    val trayGrid = MutableStateFlow(true)
    val trayByType = MutableStateFlow(true)
    /** The card page's price chart range (kept as the user left it). */
    val priceRange = MutableStateFlow(PriceRange.MONTH)
    /** Where taps go when adding cards: main deck, sideboard or maybeboard. */
    val addBoard = MutableStateFlow(Board.MAIN)

    /** The sample hand on show (deck's ⋮ → Sample hand), dealt with [AppGraph.random]. */
    private val _hand = MutableStateFlow<Hand?>(null)
    val hand: StateFlow<Hand?> = _hand.asStateFlow()
    fun openSampleHand(id: Long) {
        val d = deck(id) ?: return
        _hand.value = Hand.deal(d, AppGraph.random)
        push(Screen.SampleHand(id))
    }
    fun changeHand(f: (Hand) -> Hand) = _hand.update { it?.let(f) }

    /** The goldfish game on show (sample hand → PLAY), and the states before each change, for ↶. */
    private val _fish = MutableStateFlow<Fish?>(null)
    val fish: StateFlow<Fish?> = _fish.asStateFlow()
    private val fishHistory = ArrayDeque<Fish>()
    private val _canUndoFish = MutableStateFlow(false)
    val canUndoFish: StateFlow<Boolean> = _canUndoFish.asStateFlow()
    /** Starts goldfishing the kept sample hand of deck [id]. */
    fun playHand(id: Long) {
        val d = deck(id) ?: return
        val h = _hand.value?.takeIf { it.kept } ?: return
        _fish.value = Fish.start(d, h, Fish.runeSlugs(d) { DeckCodes.runeCard(it)?.slug }, AppGraph.random) { Cards.bySlug(it)?.type == "unit" }
        fishHistory.clear(); _canUndoFish.value = false
        push(Screen.Goldfish(id))
    }
    fun changeFish(f: (Fish) -> Fish) {
        val old = _fish.value ?: return
        val new = f(old)
        if (new == old) return
        fishHistory.addLast(old); if (fishHistory.size > 200) fishHistory.removeFirst()
        _fish.value = new; _canUndoFish.value = true
    }
    /** Rearranges a zone: nothing for ↶ to undo. */
    fun arrangeFish(f: (Fish) -> Fish) = _fish.update { it?.let(f) }
    fun undoFish() {
        val prev = fishHistory.removeLastOrNull() ?: return
        _fish.value = prev; _canUndoFish.value = fishHistory.isNotEmpty()
    }
    /** Ends the game and goes back to the sample hand; [newHand] deals a fresh one there. */
    fun endGoldfish(newHand: Boolean) {
        if (newHand) changeHand { it.again(AppGraph.random) }
        if (_stack.value.lastOrNull() is Screen.Goldfish) back()
        _fish.value = null; fishHistory.clear(); _canUndoFish.value = false
    }

    fun deck(id: Long): Deck? = _deckDrafts.value[id] ?: decks.value.firstOrNull { it.id == id }

    /** Creates a deck, saves it and opens it. */
    fun createDeck(d: Deck, replaceTop: Boolean = true) = viewModelScope.launch {
        val saved = deckSaving.withLock { deckStore.save(d.copy(id = 0, updatedAt = now)) }
        _deckDrafts.update { it + (saved.id to saved) }
        _stack.value = (if (replaceTop) _stack.value.dropLast(1) else _stack.value) + Screen.DeckDetail(saved.id)
    }

    fun editDeck(id: Long, f: (Deck) -> Deck) {
        val cur = deck(id) ?: return
        val edited = f(cur)
        if (edited == cur) return
        val next = edited.copy(id = id, updatedAt = now)
        _deckDrafts.update { it + (id to next) }
        viewModelScope.launch { deckSaving.withLock { deckStore.save(_deckDrafts.value[id] ?: next) } }
    }

    fun duplicateDeck(id: Long) {
        val d = deck(id) ?: return
        createDeck(d.copy(name = d.name + " (copy)"))
    }

    fun deleteDeck(id: Long) = viewModelScope.launch {
        deckSaving.withLock { deckStore.delete(id) }
        _deckDrafts.update { it - id }
        close(Screen.DeckDetail(id))
    }

    // Backup

    private val backups = BackupStore(app, AppDb.get(app))
    private val _backup = MutableStateFlow<BackupState>(BackupState.Idle)
    val backup: StateFlow<BackupState> = _backup.asStateFlow()

    fun saveBackup(uri: Uri) = backupStep("Couldn't back up") { backups.save(uri, now); BackupState.Done("Backed up") }

    /** Reads the picked file; nothing is added before [restoreBackup]. */
    fun openBackup(uri: Uri) = backupStep("Couldn't open the file") {
        val b = backups.read(uri)
        val plan = backups.plan(b)
        if (plan.isEmpty) BackupState.Done("Nothing to add") else BackupState.Ready(b, plan)
    }

    fun restoreBackup() {
        val ready = _backup.value as? BackupState.Ready ?: return
        backupStep("Couldn't restore") { backups.restore(ready.backup, now); BackupState.Done("Restored") }
    }

    fun cancelRestore() { if (_backup.value is BackupState.Ready) _backup.value = BackupState.Idle }

    /** One at a time, and never while a deck edit is being saved. Any failure ends in a short message. */
    private fun backupStep(failed: String, step: suspend () -> BackupState) {
        if (_backup.value == BackupState.Working) return
        _backup.value = BackupState.Working
        viewModelScope.launch {
            _backup.value = try {
                deckSaving.withLock { step() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: BackupException) {
                BackupState.Done(
                    when (e.problem) {
                        BackupException.Problem.NOT_A_BACKUP -> "Not a RiftTracker backup"
                        BackupException.Problem.DAMAGED -> "This file is damaged"
                        BackupException.Problem.NEWER -> "Made by a newer RiftTracker"
                    },
                )
            } catch (e: Exception) {
                BackupState.Done(failed)
            }
        }
    }

    // Collection

    val collection: StateFlow<Collection> = collectionStore.all.stateIn(viewModelScope, SharingStarted.Eagerly, Collection())
    /** The Cards tab's view: the whole library, or the owner's cards. */
    val cardsView = MutableStateFlow(CardsView.Library)
    /** In the collection: the cards still missing instead of the owned ones. */
    val showMissing = MutableStateFlow(false)

    /** One copy of a printing in or out of the collection. */
    fun changeOwned(card: Card, printing: Printing, by: Int) = viewModelScope.launch { collectionStore.change(listOf(Owned(card, printing, by)), now) }

    /** Cards scanned and not yet added; kept while the app runs, also when the scanner closes for a card page. */
    private val _scanned = MutableStateFlow(ScanList())
    val scanned: StateFlow<ScanList> = _scanned.asStateFlow()
    fun changeScanned(f: (ScanList) -> ScanList) = _scanned.update(f)

    /** The scanned cards join the collection, and the Cards tab shows it. */
    fun addScanned() {
        val list = _scanned.value
        _scanned.value = ScanList()
        viewModelScope.launch { collectionStore.change(list.toOwned(), now) }
        cardsView.value = CardsView.Collection
        showMissing.value = false
        close(Screen.Scan)
    }

    fun discardScanned() { _scanned.value = ScanList(); close(Screen.Scan) }

    // History

    fun logMatch(s: MatchSetup, results: List<Outcome>, firsts: List<Side?>) = viewModelScope.launch {
        store.save(MatchRules.logged(s.format, s.myLegend.trim(), s.oppLegend.trim(), results, firsts, now).copy(deck = s.deckId?.let(::deck)))
        close(Screen.LogMatch)
    }

    fun deleteMatch(id: Long) = viewModelScope.launch {
        store.delete(id)
        close(Screen.MatchDetail(id))
    }
}
