package io.github.mustypit.rifttracker.data

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.mustypit.rifttracker.game.Deck
import io.github.mustypit.rifttracker.game.Format
import io.github.mustypit.rifttracker.game.Game
import io.github.mustypit.rifttracker.game.Match
import io.github.mustypit.rifttracker.game.Outcome
import io.github.mustypit.rifttracker.game.Owned
import io.github.mustypit.rifttracker.game.PointEvent
import io.github.mustypit.rifttracker.game.PointKind
import io.github.mustypit.rifttracker.game.Side
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/** Backing up to a file and restoring it: nothing lost on the way, and never anything lost on the phone. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BackupTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val file get() = File(context.cacheDir, "backup.json")
    private val uri get() = Uri.fromFile(file)
    private val db get() = AppDb.get(context)
    private val matches get() = MatchStore(db.matches())
    private val decks get() = DeckStore(db.decks())
    private val collection get() = CollectionStore(db.collection())
    private val backups get() = BackupStore(context, db)

    @Before fun fresh() = newPhone()
    @After fun close() = AppDb.resetForTests()

    private fun newPhone() {
        AppDb.resetForTests()
        context.deleteDatabase("rifttracker.db")
    }

    private fun deck(name: String, legend: String = "daughter-of-the-void", copies: Int = 3) = Deck(
        name = name, legend = legend, champion = "kaisa", main = mapOf("kaisa" to 1, "falling-star" to copies), runes = mapOf("FURY" to 7, "MIND" to 5),
        battlefields = listOf("Altar of Blood"), updatedAt = 500, side = mapOf("a" to 2), maybe = mapOf("b" to 1), arts = mapOf("a" to "OGN-001a"),
    )

    private fun match(at: Long, deck: Deck? = null) = Match(
        format = Format.BO1, myLegend = "Kai'Sa", oppLegend = "Jinx", startedAt = at, endedAt = at + 900, deck = deck,
        games = listOf(
            Game(
                wentFirst = Side.OPP, startedAt = at, endedAt = at + 800, outcome = Outcome.WIN, xp = mapOf(Side.ME to 2),
                events = listOf(PointEvent(Side.ME, PointKind.CONQUER, 1, 100)), battlefields = mapOf(Side.ME to "Altar of Blood"),
            ),
        ),
    )

    private suspend fun owned() = collection.all.first().rows.associate { it.printing to it.count }
    private suspend fun phone() = matches.finished.first() to decks.all.first()

    private fun problemOf(text: String) = assertThrows(BackupException::class.java) { BackupFile.read(text) }.problem

    @Test
    fun aNewPhoneGetsEverythingBack() = runBlocking {
        val d = decks.save(deck("Void \"rush\" 🔥"))
        matches.save(match(1_000, d)); matches.save(match(2_000)); matches.save(match(3_000).copy(abandoned = true, games = emptyList()))
        // The match on the table isn't part of a backup.
        matches.save(match(4_000).copy(endedAt = null))
        val before = phone()
        val saved = backups.save(uri, 9_000)
        assertEquals(3 to 1, saved.matches.size to saved.decks.size)

        newPhone()
        val plan = backups.restore(backups.read(uri), 10_000)
        assertEquals(3 to 1, plan.matches.size to plan.decks.size)
        val after = phone()
        assertEquals(before.second, after.second)
        assertEquals(before.first.map { it.copy(id = 0) }, after.first.map { it.copy(id = 0) })
        assertEquals("nothing on the table", null, matches.activeNow())
        // Again: nothing new.
        assertTrue(backups.restore(backups.read(uri), 10_000).isEmpty)
        assertEquals(after, phone())
    }

    @Test
    fun restoringKeepsWhatThePhoneHasAndBringsBackWhatWasDeleted() = runBlocking {
        val kept = decks.save(deck("Kept")); val edited = decks.save(deck("Edited")); val deleted = decks.save(deck("Deleted"))
        val old = matches.save(match(1_000, deleted)); matches.save(match(2_000, edited))
        backups.save(uri, 9_000)

        decks.save(edited.copy(main = mapOf("kaisa" to 1), updatedAt = 600)); decks.delete(deleted.id)
        matches.delete(2)
        matches.save(old.copy(games = old.games.map { it.withBattlefield(Side.OPP, "Risen Altar") }))
        matches.save(match(5_000, kept))
        val (matchesBefore, decksBefore) = phone()

        val plan = backups.restore(backups.read(uri), 10_000)
        assertEquals(listOf("Edited (backup)", "Deleted"), plan.decks.map { it.name })
        assertEquals(listOf(2_000L), plan.matches.map { it.startedAt })
        val (matchesAfter, decksAfter) = phone()
        assertTrue("every match is as it was", matchesAfter.containsAll(matchesBefore))
        assertTrue("every deck is as it was", decksAfter.containsAll(decksBefore))
        assertEquals("the deleted deck has its matches again", deleted.id, decksAfter.first { it.name == "Deleted" }.id)
        assertEquals("a match of the edited deck stays with it", edited.id, matchesAfter.first { it.startedAt == 2_000L }.deck?.id)
        assertTrue(backups.restore(backups.read(uri), 10_000).isEmpty)
    }

    @Test
    fun theCollectionComesBackAndIsNeverCountedTwice() = runBlocking {
        fun own(printing: String, n: Int) = Owned(printing, "slug-$printing", "OGN-$printing", n)
        collection.change(listOf(own("a", 3), own("b", 1), own("c", 2)), 1)
        val before = collection.all.first().rows.toSet()
        backups.save(uri, 9_000)
        assertTrue("on the same phone there's nothing to add", backups.plan(backups.read(uri)).isEmpty)

        newPhone()
        assertEquals(6, backups.restore(backups.read(uri), 10_000).copies)
        assertEquals("printings, cards and counts", before, collection.all.first().rows.toSet())
        assertTrue(backups.restore(backups.read(uri), 10_000).isEmpty)

        // Since the backup: two copies of a gone, more of b, c gone, d new. Only what's short is added.
        collection.change(listOf(own("a", -2), own("b", 4), own("c", -2), own("d", 1)), 2)
        assertEquals(mapOf("a" to 2, "c" to 2), backups.restore(backups.read(uri), 10_000).cards.associate { it.printing to it.count })
        assertEquals(mapOf("a" to 3, "b" to 5, "c" to 2, "d" to 1), owned())
        assertEquals(BackupException.Problem.DAMAGED, problemOf(BackupFile.write(Backup(1, emptyList(), emptyList(), listOf(own("a", 0))))))
    }

    @Test
    fun matchesFollowTheirDeckOnAPhoneWithOtherDecks() = runBlocking {
        val mine = decks.save(deck("Mine")); val gone = decks.save(deck("Gone"))
        matches.save(match(1_000, mine)); matches.save(match(2_000, gone)); decks.delete(gone.id)
        backups.save(uri, 9_000)

        newPhone()
        val a = decks.save(deck("Other", legend = "x")); val b = decks.save(deck("Another", legend = "y"))
        assertEquals("the ids clash", listOf(mine.id, gone.id), listOf(a.id, b.id))
        backups.restore(backups.read(uri), 10_000)
        val (ms, ds) = phone()
        assertEquals(setOf("Other", "Another", "Mine"), ds.map { it.name }.toSet())
        assertEquals(ds.first { it.name == "Mine" }.id, ms.first { it.startedAt == 1_000L }.deck?.id)
        assertTrue("a deleted deck's match isn't given to another deck", ms.first { it.startedAt == 2_000L }.deck?.id !in ds.map { it.id })
    }

    @Test
    fun aDamagedFileIsRefusedWhole() = runBlocking {
        val d = decks.save(deck("Void")); matches.save(match(1_000, d))
        val text = BackupFile.write(backups.current(9_000))
        for (n in listOf(text.length - 1, text.length / 2, 60)) assertEquals("cut at $n", BackupException.Problem.DAMAGED, problemOf(text.take(n)))
        // Still valid JSON, but a value changed.
        val changed = text.replace("\"outcome\":\"WIN\"", "\"outcome\":\"LOSS\"")
        assertNotEquals(text, changed)
        assertEquals(BackupException.Problem.DAMAGED, problemOf(changed))
        assertEquals(BackupException.Problem.DAMAGED, problemOf("""{"app":"rifttracker","format":"?"}"""))
        assertEquals(BackupException.Problem.DAMAGED, problemOf("""{"app":"rifttracker"}"""))
        assertEquals("an unfinished match", BackupException.Problem.DAMAGED, problemOf(BackupFile.write(Backup(1, listOf(match(1).copy(endedAt = null)), emptyList()))))
        for (other in listOf("", "hello", "[]", "{}", """{"app":["x"]}""", "\u0000\u0001")) assertEquals(BackupException.Problem.NOT_A_BACKUP, problemOf(other))
        assertEquals(1 to 1, phone().let { it.first.size to it.second.size })
    }

    @Test
    fun aHugeFileIsRefused() = runBlocking {
        file.outputStream().use { out -> repeat(33) { out.write(ByteArray(1024 * 1024) { ' '.code.toByte() }) } }
        val e = runCatching { backups.read(uri) }.exceptionOrNull()
        assertEquals(BackupException.Problem.NOT_A_BACKUP, (e as BackupException).problem)
    }

    @Test
    fun olderFilesGetDefaultsAndNewerOnesAreRefused() {
        // Format 1 as first written, with a match and a deck that lack every field with a default. Keep this file as it is.
        val old = checkNotNull(javaClass.getResource("/backup/format1_minimal.json")).readText()
        val b = BackupFile.read(old)
        assertEquals(Match(id = 7, format = Format.BO1, myLegend = "Jinx", oppLegend = "Garen", startedAt = 1_000, endedAt = 2_000), b.matches.single())
        assertEquals(Deck(id = 3, name = "Old", legend = "daughter-of-the-void"), b.decks.single())
        // A section added by a later version is ignored, but still checked for damage.
        val extra = checkNotNull(javaClass.getResource("/backup/format1_extra_section.json")).readText()
        assertEquals(b, BackupFile.read(extra))
        assertEquals(BackupException.Problem.DAMAGED, problemOf(extra.replace("\"owned\":2", "\"owned\":3")))
        assertEquals(BackupException.Problem.NEWER, problemOf("""{"app":"rifttracker","format":${BackupFile.FORMAT + 1},"things":{}}"""))
    }

    @Test
    fun aRestoreThatFailsHalfwayAddsNothing() = runBlocking {
        decks.save(deck("Mine")); matches.save(match(1_000))
        val before = phone()
        // The decks go in first; then the second match can't be stored.
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER full BEFORE INSERT ON matches WHEN NEW.startedAt = 3000 BEGIN SELECT RAISE(ABORT, 'disk full'); END")
        val b = Backup(9_000, listOf(match(2_000), match(3_000)), listOf(deck("New").copy(id = 40)), listOf(Owned("a", "a", "OGN-001", 1)))
        assertTrue(runCatching { backups.restore(b, 10_000) }.isFailure)
        assertEquals(before, phone())
        assertTrue(owned().isEmpty())
    }
}
