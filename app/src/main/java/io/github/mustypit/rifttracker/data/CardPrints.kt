package io.github.mustypit.rifttracker.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import io.github.mustypit.rifttracker.game.Card
import io.github.mustypit.rifttracker.game.CardPrint
import io.github.mustypit.rifttracker.game.Cards
import io.github.mustypit.rifttracker.game.Picture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.InputStream
import java.util.concurrent.atomic.AtomicInteger

/**
 * The scanner's prints ([CardPrint]) of every printing. The app ships them (assets/cards/prints.bin, made by
 * scripts/build_card_prints.py), so alternate arts are recognised without their pictures. Cards that came with
 * a later card update get theirs on the phone, once their picture is there, kept in the cache.
 */
object CardPrints {
    /** Raise with FORMAT in build_card_prints.py when [CardPrint] changes. */
    private const val FORMAT = 1

    /** Of printings that look the same, the scanner takes the first of these (after the one the library shows). */
    private val KINDS = listOf("normal", "altart", "overnumbered", "promo", "signed")

    /** The printings the scanner can recognise, by OpenRift picture id: each card's most ordinary ones first. */
    class Known(val prints: Map<String, ByteArray>, val cards: Map<String, Card>)

    /** All prints; [onProgress] gets 0–1 while new ones are made. */
    suspend fun load(context: Context, onProgress: (Float) -> Unit = {}): Known = withContext(Dispatchers.Default) {
        val cards = LinkedHashMap<String, Card>()
        val sources = LinkedHashMap<String, String>()
        val ready = runCatching { read(context.assets.open("cards/prints.bin")) }.getOrDefault(emptyMap())
        val shipped = context.assets.list("cards")?.toSet().orEmpty()
        for (c in Cards.all) for ((i, p) in c.printings.withIndex().sortedBy { (i, p) -> if (i == 0) -1 else KINDS.indexOf(p.kind) }) {
            if (p.imageId in ready) { cards.putIfAbsent(p.imageId, c); continue }
            val file = if (i == 0) c.image ?: "${c.slug}.webp" else "p/${p.imageId}.webp"
            if (file !in shipped && !CardUpdates.hasImage(context, file)) continue
            cards.putIfAbsent(p.imageId, c); sources.putIfAbsent(p.imageId, file)
        }
        val file = File(context.cacheDir, "card-prints.bin")
        val saved = runCatching { read(file.inputStream()) }.getOrDefault(emptyMap())
        val missing = sources.keys.filter { it !in saved }
        val done = AtomicInteger()
        val made = coroutineScope {
            missing.chunked((missing.size + 3) / 4 + 1).map { part ->
                async {
                    part.mapNotNull { id ->
                        val print = picture(context, sources.getValue(id), sources.getValue(id) in shipped)?.let(CardPrint::of)
                        onProgress(done.incrementAndGet().toFloat() / missing.size)
                        print?.let { id to it }
                    }
                }
            }.awaitAll().flatten()
        }
        val own = saved.filterKeys { it in sources } + made
        if (made.isNotEmpty()) runCatching { write(file, own) }
        Known(cards.keys.mapNotNull { id -> (ready[id] ?: own[id])?.let { id to it } }.toMap(), cards)
    }

    private fun picture(context: Context, file: String, shipped: Boolean): Picture? = runCatching {
        val bytes = if (shipped) context.assets.open("cards/$file").use { it.readBytes() } else CardUpdates.cardImage(context, file)!!
        // A quarter of the size is plenty for a 16×22 grid, and much quicker to read.
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = 4 })?.toPicture()
    }.getOrNull()

    private fun read(from: InputStream): Map<String, ByteArray> = DataInputStream(from.buffered()).use { i ->
        if (i.readInt() != FORMAT) return emptyMap()
        List(i.readInt()) { i.readUTF() to ByteArray(CardPrint.SIZE).also(i::readFully) }.toMap()
    }

    /** Written aside and swapped in, so a half-written file is never read. */
    private fun write(file: File, prints: Map<String, ByteArray>) {
        val tmp = File(file.path + ".tmp")
        DataOutputStream(tmp.outputStream().buffered()).use { o ->
            o.writeInt(FORMAT); o.writeInt(prints.size)
            prints.forEach { (id, p) -> o.writeUTF(id); o.write(p) }
        }
        tmp.renameTo(file)
    }
}

fun Bitmap.toPicture() = Picture(width, height, IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) })
