package io.github.mustypit.rifttracker.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import io.github.mustypit.rifttracker.game.Deck
import io.github.mustypit.rifttracker.game.Match
import io.github.mustypit.rifttracker.game.Owned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

/** Everything a backup file holds: every finished match and every deck, with the ids they had on the phone, and the cards owned. */
data class Backup(val savedAt: Long, val matches: List<Match>, val decks: List<Deck>, val collection: List<Owned> = emptyList())

/** Why a file can't be restored. */
class BackupException(val problem: Problem) : Exception(problem.name) {
    enum class Problem { NOT_A_BACKUP, DAMAGED, NEWER }
}

/**
 * The backup file: one JSON object with `app`, `format`, `savedAt`, the sections `matches`, `decks` and `collection`, and a
 * `checksum` of all the rest, so a section added later is covered too. Sections this version doesn't know are ignored
 * (a new section alone needs no new [FORMAT]). Reading is all or nothing: a file that isn't whole gives a
 * [BackupException], never part of a backup.
 */
object BackupFile {
    /**
     * Raise this whenever [Match], [Deck] or [Owned] store something new: older apps then refuse the file instead of
     * quietly dropping what they don't know. Files with a lower format keep working (new fields get their defaults).
     */
    const val FORMAT = 1
    private const val APP = "rifttracker"
    private const val CHECKSUM = "checksum"
    /** Far more than any real backup (a match is a few KB): keeps a video picked by mistake out of memory. */
    const val MAX_BYTES = 32 * 1024 * 1024

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Serializable
    private data class Envelope(
        val app: String, val format: Int, val savedAt: Long, val matches: List<Match>, val decks: List<Deck>,
        val collection: List<Owned> = emptyList(), // the first files had none
    )

    fun write(b: Backup): String {
        val content = json.encodeToJsonElement(Envelope(APP, FORMAT, b.savedAt, b.matches, b.decks, b.collection)).jsonObject
        return JsonObject(content + (CHECKSUM to JsonPrimitive(checksum(content)))).toString()
    }

    fun read(text: String): Backup {
        val root = try {
            json.parseToJsonElement(text.removePrefix("\uFEFF")) as? JsonObject
        } catch (e: IllegalArgumentException) {
            // Cut off or garbled: say "damaged" when it was clearly one of ours.
            throw BackupException(if ("\"$APP\"" in text.take(200)) BackupException.Problem.DAMAGED else BackupException.Problem.NOT_A_BACKUP)
        }
        if (root == null || runCatching { root["app"]?.jsonPrimitive?.content }.getOrNull() != APP) throw BackupException(BackupException.Problem.NOT_A_BACKUP)
        return try {
            // The format first: a newer file may differ in everything else.
            if (root.getValue("format").jsonPrimitive.int > FORMAT) throw BackupException(BackupException.Problem.NEWER)
            require(root.getValue(CHECKSUM).jsonPrimitive.content == checksum(root)) { "checksum" }
            val e = json.decodeFromJsonElement<Envelope>(root)
            Backup(e.savedAt, e.matches, e.decks, e.collection).also { b ->
                // An unfinished match would show up as the one being played.
                require(b.matches.all { it.isFinished }) { "unfinished match" }
                require(b.collection.all { it.count > 0 }) { "no copies" }
            }
        } catch (e: IllegalArgumentException) { // also SerializationException and NumberFormatException
            throw BackupException(BackupException.Problem.DAMAGED)
        } catch (e: NoSuchElementException) {
            throw BackupException(BackupException.Problem.DAMAGED)
        }
    }

    /** Of the whole object but the checksum itself, in the file's own order (spaces between values don't count). */
    private fun checksum(file: JsonObject): String =
        MessageDigest.getInstance("SHA-256").digest(JsonObject(file - CHECKSUM).toString().toByteArray()).joinToString("") { "%02x".format(it) }
}

/** What restoring a backup adds to the phone ([cards]: copies to add). Nothing already there is changed or removed. */
data class RestorePlan(val matches: List<Match>, val decks: List<Deck>, val cards: List<Owned> = emptyList()) {
    val isEmpty get() = matches.isEmpty() && decks.isEmpty() && cards.isEmpty()
    val copies get() = cards.sumOf { it.count }

    companion object {
        /** Added to a restored deck's name when the phone has a (different) deck with that name. */
        const val SUFFIX = " (backup)"

        /**
         * The matches and decks of [b] that the phone lacks. Matches are the same when they started at the same
         * moment with the same legends; decks when they hold the same cards under the same name. A deck edited since
         * the backup is added beside the phone's. Ids are kept where they're free, so matches keep pointing at their
         * deck; otherwise the deck gets a new id and its matches follow.
         * Of each printing owned, the copies the phone is short of: it ends up with whichever count is higher, so
         * restoring twice adds nothing.
         */
        fun of(b: Backup, phoneMatches: List<Match>, phoneDecks: List<Deck>, phoneCards: List<Owned> = emptyList()): RestorePlan {
            val have = phoneMatches.mapTo(HashSet(), ::key)
            val newMatches = b.matches.filter { key(it) !in have }

            val phoneById = phoneDecks.associateBy { it.id }
            /** Decks no longer on the phone that its matches were played with: id to legend. */
            val played = phoneMatches.mapNotNull { it.deck }.associate { it.id to it.legend }
            var next = (phoneById.keys + played.keys + b.decks.map { it.id } + b.matches.mapNotNull { it.deck?.id }).maxOrNull() ?: 0L
            /** [id] when it can only mean this deck on the phone too, else a new one. */
            fun placeFor(id: Long, legend: String): Long =
                if (id > 0 && id !in phoneById && (played[id] ?: legend) == legend) id else ++next

            val newDecks = mutableListOf<Deck>()
            val names = phoneDecks.mapTo(HashSet()) { it.name }
            /** The backup's deck ids to the ids its matches get. */
            val ids = HashMap<Long, Long>()
            for (d in b.decks) {
                val same = phoneById[d.id]?.takeIf { sameDeck(it, d) } ?: phoneDecks.firstOrNull { sameDeck(it, d) }
                if (same != null) { ids[d.id] = same.id; continue }
                val added = d.copy(id = placeFor(d.id, d.legend), name = if (d.name in names) d.name + SUFFIX else d.name)
                newDecks += added
                // Edited since the backup: its matches belong to the phone's deck.
                val edited = phoneById[d.id]?.takeIf { it.legend == d.legend && it.name == d.name }
                ids[d.id] = edited?.id ?: added.id
            }
            val matches = newMatches.map { m ->
                val deck = m.deck ?: return@map m.copy(id = 0)
                m.copy(id = 0, deck = deck.copy(id = ids.getOrPut(deck.id) { placeFor(deck.id, deck.legend) }))
            }
            val owned = phoneCards.associate { it.printing to it.count }
            val cards = b.collection.map { it.copy(count = it.count - (owned[it.printing] ?: 0)) }.filter { it.count > 0 }
            return RestorePlan(matches, newDecks, cards)
        }

        private fun key(m: Match) = listOf(m.startedAt, m.format, m.logged, m.myLegend, m.oppLegend)

        private fun sameDeck(phone: Deck, saved: Deck) =
            (phone.name == saved.name || phone.name == saved.name + SUFFIX) &&
                phone.copy(id = 0, updatedAt = 0, name = "") == saved.copy(id = 0, updatedAt = 0, name = "")
    }
}

/** Saves the database's matches, decks and collection to a file the user picked, and adds them back from one. */
class BackupStore(private val context: Context, private val db: AppDb) {
    private val matches = MatchStore(db.matches())
    private val decks = DeckStore(db.decks())
    private val collection = CollectionStore(db.collection())

    suspend fun current(now: Long): Backup = db.withTransaction { Backup(now, matches.finished.first(), decks.all.first(), collection.all.first().rows) }

    /** Writes a backup to [uri] and reads it back; throws when the file didn't end up whole. */
    suspend fun save(uri: Uri, now: Long): Backup {
        val b = current(now)
        withContext(Dispatchers.IO) {
            val out = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Can't open the file")
            out.use { it.write(BackupFile.write(b).toByteArray()) }
            if (read(uri) != b) throw IOException("The file isn't what was written")
        }
        return b
    }

    suspend fun read(uri: Uri): Backup = withContext(Dispatchers.IO) {
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Can't open the file")
        BackupFile.read(input.use(::readText))
    }

    suspend fun plan(b: Backup): RestorePlan = RestorePlan.of(b, matches.finished.first(), decks.all.first(), collection.all.first().rows)

    /** Adds what the phone lacks, in one transaction: either all of it or, on any error, nothing. */
    suspend fun restore(b: Backup, now: Long): RestorePlan = db.withTransaction {
        plan(b).also { p ->
            p.decks.forEach { decks.insert(it) }
            p.matches.forEach { matches.save(it) }
            collection.change(p.cards, now)
        }
    }

    private fun readText(input: InputStream): String {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) return out.toString("UTF-8")
            out.write(buffer, 0, n)
            if (out.size() > BackupFile.MAX_BYTES) throw BackupException(BackupException.Problem.NOT_A_BACKUP)
        }
    }
}
