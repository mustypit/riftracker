package io.github.mustypit.rifttracker.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import io.github.mustypit.rifttracker.game.Match
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import io.github.mustypit.rifttracker.game.Collection
import io.github.mustypit.rifttracker.game.Deck
import io.github.mustypit.rifttracker.game.Owned

/**
 * One row per match. The match itself (games, point log) is JSON: new fields get defaults when old
 * rows are read, so most model changes need no migration. [finished] and [startedAt] are columns
 * for querying.
 */
@Entity(tableName = "matches", indices = [Index("finished"), Index("startedAt")])
data class MatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val finished: Boolean,
    val json: String,
)

@Dao
interface MatchDao {
    @Query("SELECT * FROM matches WHERE finished = 1 ORDER BY startedAt DESC")
    fun observeFinished(): Flow<List<MatchEntity>>

    @Query("SELECT * FROM matches WHERE finished = 0 ORDER BY startedAt DESC LIMIT 1")
    suspend fun active(): MatchEntity?

    @Insert
    suspend fun insert(m: MatchEntity): Long

    @Update
    suspend fun update(m: MatchEntity)

    @Query("DELETE FROM matches WHERE id = :id")
    suspend fun delete(id: Long)
}

/** One row per deck, the deck as JSON (like matches). */
@Entity(tableName = "decks")
data class DeckEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val updatedAt: Long,
    val json: String,
)

@Dao
interface DeckDao {
    @Query("SELECT * FROM decks ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<DeckEntity>>

    @Insert
    suspend fun insert(d: DeckEntity): Long

    @Update
    suspend fun update(d: DeckEntity)

    @Query("DELETE FROM decks WHERE id = :id")
    suspend fun delete(id: Long)
}

/** One row per card printing owned: how many copies. [slug] and [code] find the card if OpenRift ever changes its ids. */
@Entity(tableName = "collection")
data class OwnedEntity(
    @PrimaryKey val printing: String,
    val slug: String,
    val code: String,
    val count: Int,
    val updatedAt: Long,
)

@Dao
interface CollectionDao {
    @Query("SELECT * FROM collection")
    fun observeAll(): Flow<List<OwnedEntity>>

    @Query("SELECT * FROM collection WHERE printing = :printing")
    suspend fun get(printing: String): OwnedEntity?

    @Upsert
    suspend fun put(o: OwnedEntity)

    @Query("DELETE FROM collection WHERE printing = :printing")
    suspend fun delete(printing: String)

    /** Adds copies (or takes them out, below zero); all of [changes] or none. A printing at 0 has no row. */
    @Transaction
    suspend fun change(changes: List<OwnedEntity>) = changes.forEach { c ->
        val count = (get(c.printing)?.count ?: 0) + c.count
        if (count > 0) put(c.copy(count = count)) else delete(c.printing)
    }
}

/** Version 2 adds the decks table; matches are untouched. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `decks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `updatedAt` INTEGER NOT NULL, `json` TEXT NOT NULL)")
    }
}

/** Version 3 adds the collection table; matches and decks are untouched. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `collection` (`printing` TEXT NOT NULL, `slug` TEXT NOT NULL, `code` TEXT NOT NULL, `count` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`printing`))")
    }
}

@Database(entities = [MatchEntity::class, DeckEntity::class, OwnedEntity::class], version = 3, exportSchema = true)
abstract class AppDb : RoomDatabase() {
    abstract fun matches(): MatchDao
    abstract fun decks(): DeckDao
    abstract fun collection(): CollectionDao

    companion object {
        @Volatile private var instance: AppDb? = null

        fun get(context: Context): AppDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDb::class.java, "rifttracker.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build().also { instance = it }
        }

        fun resetForTests() = synchronized(this) {
            instance?.close()
            instance = null
        }
    }
}

/** Rows hold models as JSON: fields added later read back as their defaults, so old rows keep working. */
private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

/** Matches in and out of the database. The running match is read once at start and then kept in memory. */
class MatchStore(private val dao: MatchDao) {

    private fun decode(e: MatchEntity) = json.decodeFromString<Match>(e.json).copy(id = e.id)
    private fun encode(m: Match) = MatchEntity(id = m.id, startedAt = m.startedAt, finished = m.isFinished, json = json.encodeToString(m.copy(id = 0)))

    val finished: Flow<List<Match>> = dao.observeFinished().map { list -> list.map(::decode) }
    suspend fun activeNow(): Match? = dao.active()?.let(::decode)

    /** Inserts a new match (id 0) or updates it; returns it with its id. */
    suspend fun save(m: Match): Match =
        if (m.id == 0L) m.copy(id = dao.insert(encode(m))) else m.also { dao.update(encode(it)) }

    suspend fun delete(id: Long) = dao.delete(id)
}

/** Decks in and out of the database. */
class DeckStore(private val dao: DeckDao) {

    private fun decode(e: DeckEntity) = json.decodeFromString<Deck>(e.json).copy(id = e.id, updatedAt = e.updatedAt)
    private fun encode(d: Deck) = DeckEntity(id = d.id, updatedAt = d.updatedAt, json = json.encodeToString(d.copy(id = 0)))

    val all: Flow<List<Deck>> = dao.observeAll().map { list -> list.map(::decode) }

    suspend fun save(d: Deck): Deck =
        if (d.id == 0L) d.copy(id = dao.insert(encode(d))) else d.also { dao.update(encode(it)) }

    /** Adds a deck under its own id (a restored one); fails if that id is taken. */
    suspend fun insert(d: Deck) { dao.insert(encode(d)) }

    suspend fun delete(id: Long) = dao.delete(id)
}

/** The cards the owner has, in and out of the database. */
class CollectionStore(private val dao: CollectionDao) {
    val all: Flow<Collection> = dao.observeAll().map { rows -> Collection(rows.map { Owned(it.printing, it.slug, it.code, it.count) }) }

    /** Adds [changes]' copies to what's owned (negative counts take copies out), all or none. */
    suspend fun change(changes: List<Owned>, now: Long) =
        dao.change(changes.map { OwnedEntity(it.printing, it.slug, it.code, it.count, now) })
}
