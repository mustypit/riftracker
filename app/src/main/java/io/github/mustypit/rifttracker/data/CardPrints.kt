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
import java.util.concurrent.atomic.AtomicInteger

/**
 * The scanner's prints ([CardPrint]) of every card picture on the phone: the ones the app ships and any
 * downloaded since, other printings included. Made on the phone the first time the scanner opens (a few
 * seconds) and kept in the cache, so later only new pictures need one. Nothing is downloaded for this.
 */
object CardPrints {
    /** Raise when [CardPrint] changes, so old prints are made again. */
    private const val FORMAT = 1

    /** A printing the scanner can recognise, by OpenRift picture id. */
    class Known(val prints: Map<String, ByteArray>, val cards: Map<String, Card>)

    /** All prints; [onProgress] gets 0–1 while new ones are made. */
    suspend fun load(context: Context, onProgress: (Float) -> Unit = {}): Known = withContext(Dispatchers.Default) {
        val cards = LinkedHashMap<String, Card>()
        val sources = LinkedHashMap<String, String>()
        val shipped = context.assets.list("cards")?.toSet().orEmpty()
        for (c in Cards.all) for ((i, p) in c.printings.withIndex()) {
            val file = if (i == 0) c.image ?: "${c.slug}.webp" else "p/${p.imageId}.webp"
            if (file !in shipped && !CardUpdates.hasImage(context, file)) continue
            cards.putIfAbsent(p.imageId, c); sources.putIfAbsent(p.imageId, file)
        }
        val file = File(context.cacheDir, "card-prints.bin")
        val saved = runCatching { read(file) }.getOrDefault(emptyMap())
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
        val all = saved.filterKeys { it in sources } + made
        if (made.isNotEmpty()) runCatching { write(file, all) }
        Known(all, cards)
    }

    private fun picture(context: Context, file: String, shipped: Boolean): Picture? = runCatching {
        val bytes = if (shipped) context.assets.open("cards/$file").use { it.readBytes() } else CardUpdates.cardImage(context, file)!!
        // A quarter of the size is plenty for a 16×22 grid, and much quicker to read.
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = 4 })?.toPicture()
    }.getOrNull()

    private fun read(file: File): Map<String, ByteArray> = DataInputStream(file.inputStream().buffered()).use { i ->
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
