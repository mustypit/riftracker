package io.github.mustypit.rifttracker.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeIn
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import android.graphics.BitmapFactory
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mustypit.rifttracker.game.Legend
import io.github.mustypit.rifttracker.game.Legends
import io.github.mustypit.rifttracker.data.CardUpdates
import kotlin.math.absoluteValue

private val tilePalette = listOf(
    Color(0xFFFF6B4A) to Color(0xFFFFA24A), Color(0xFF21C4A7) to Color(0xFF3B8BEB), Color(0xFF7C5CFF) to Color(0xFFE85CC8),
    Color(0xFFFFC94A) to Color(0xFFFF6B4A), Color(0xFF3B8BEB) to Color(0xFF21C4A7), Color(0xFF2E2E2E) to Color(0xFF6B6B6B),
    Color(0xFFE85CC8) to Color(0xFFFF6B4A), Color(0xFF8BD450) to Color(0xFF21C4A7),
)

/** Art from an assets folder, loaded once per id and size; null when there's none. */
internal open class AssetArt(private val folder: String) {
    private val cache = HashMap<Pair<String, Int>, ImageBitmap?>()
    private var files: Set<String>? = null
    private var dataVersion = 0

    /**
     * [px]: how large it's drawn (its shorter side), for small tiles. The picture is then decoded at a half, a
     * quarter… of its size, never below [px]: a list of legends takes a fraction of the time and memory.
     */
    fun get(context: Context, id: String, px: Int = Int.MAX_VALUE): ImageBitmap? {
        // New card data may have brought art for legends or battlefields that had none.
        CardUpdates.version.value.let { v -> if (v != dataVersion) { dataVersion = v; cache.values.removeAll { it == null } } }
        val sample = when { px <= SHORT_SIDE / 4 -> 4; px <= SHORT_SIDE / 2 -> 2; else -> 1 }
        return load(context, id, sample)
    }

    private fun load(context: Context, id: String, sample: Int): ImageBitmap? = cache.getOrPut(id to sample) {
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val names = files ?: (context.assets.list(folder)?.toSet() ?: emptySet()).also { files = it }
        val file = listOf("webp", "png", "jpg").map { "$id.$it" }.firstOrNull { it in names }
            // Not bundled: art for a newer legend or battlefield, downloaded from OpenRift.
            ?: return@getOrPut CardUpdates.art(context, folder, id)?.let { f -> BitmapFactory.decodeFile(f.path, options)?.asImageBitmap() }
        context.assets.open("$folder/$file").use { BitmapFactory.decodeStream(it, null, options) }?.asImageBitmap()
    }

    private companion object {
        /** Legend art is 595 × 633 (the importer's crop). */
        const val SHORT_SIDE = 595
    }
}

internal object LegendArt : AssetArt("legends")
internal object BattlefieldArt : AssetArt("battlefields")

/** A legend's picture: real art when the app has it, otherwise a monogram tile. */
@Composable
fun LegendAvatar(name: String, size: Dp, modifier: Modifier = Modifier, corner: Dp = size / 4) {
    val context = LocalContext.current
    val legend = Legends.byName(name)
    val px = with(LocalDensity.current) { size.roundToPx() }
    val art = remember(legend?.id, px, LocalCardData.current) { legend?.let { LegendArt.get(context, it.id, px) } }
    val shape = RoundedCornerShape(corner)
    if (name.isBlank()) {
        // Played without a legend.
        Box(modifier.size(size).clip(shape).background(C.Soft), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Person, "No legend", tint = C.Muted, modifier = Modifier.size(size * 0.5f))
        }
    } else if (art != null) {
        Image(art, name, contentScale = ContentScale.Crop, modifier = modifier.size(size).clip(shape))
    } else {
        val (a, b) = tilePalette[(legend?.id ?: name).hashCode().absoluteValue % tilePalette.size]
        Box(modifier.size(size).clip(shape).background(Brush.linearGradient(listOf(a, b))), contentAlignment = Alignment.Center) {
            Text(Legends.initials(name), color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.38f).sp, letterSpacing = (-1).sp)
        }
    }
}

/**
 * A player's row on the setup screens: the legend's art (or a "+"), the name, a deck's name under it. It opens the picker.
 * Both sides are optional: once picked, × ([onClear]) takes it off again.
 */
@Composable
fun PlayerSlot(label: String, legend: String, empty: String, onClick: () -> Unit, onClear: () -> Unit, name: String = legend, detail: String? = null) {
    val low = isSideways()
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 16.dp, end = 12.dp, top = if (low) 8.dp else 16.dp, bottom = if (low) 8.dp else 16.dp)
            .semantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val size = if (low) 64.dp else 96.dp
        // What's picked fades in where it goes; the old one is gone at once.
        val fade: AnimatedContentTransitionScope<Triple<String, String, String?>>.() -> ContentTransform = { fadeIn(tween(260, 60)) togetherWith ExitTransition.None using null }
        val filled = Triple(legend, name, detail)
        AnimatedContent(filled, transitionSpec = fade, label = "slot picture", contentKey = { it.first to it.second.isBlank() }) { (l, n) ->
            if (n.isBlank()) Box(Modifier.size(size).clip(RoundedCornerShape(16.dp)).background(C.Track), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Add, null, tint = C.Muted)
            } else LegendAvatar(l, size, corner = 16.dp)
        }
        AnimatedContent(filled, Modifier.weight(1f).padding(horizontal = 16.dp), transitionSpec = fade, contentAlignment = Alignment.CenterStart, label = "slot name") { (_, n, d) ->
            Column(Modifier.fillMaxWidth()) {
                Text(n.ifBlank { empty }, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = if (n.isBlank()) C.Muted else C.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (d != null) Text(d, color = C.Muted, fontSize = 14.sp, modifier = Modifier.padding(top = 2.dp))
            }
        }
        if (name.isNotBlank()) ClearButton("Clear ${label.lowercase()}", onClear)
        else Icon(Icons.Default.ChevronRight, null, tint = C.Muted, modifier = Modifier.padding(end = 2.dp))
    }
}

/**
 * Full-screen legend grid over the setup screen (an overlay, so the setup form keeps its state).
 * Recently played legends first, then every set, newest first. A search box narrows the grid.
 */
@Composable
fun LegendPicker(title: String, recentNames: List<String>, selected: String, onPick: (String) -> Unit, onClose: () -> Unit) {
    OnBack(onBack = onClose)
    val sideways = isSideways()
    var query by rememberSaveable { mutableStateOf("") }
    val groups = Legends.grouped(query)
    val recent = if (query.isBlank()) Legends.recent(recentNames) else emptyList()

    Column(Modifier.fillMaxSize().background(C.Paper)) {
        Column(Modifier.fillMaxWidth().background(C.Header).statusBarsPadding().padding(start = 8.dp, end = 16.dp, top = 4.dp, bottom = if (sideways) 8.dp else 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = C.OnHeader) }
                Text(title, color = C.OnHeader, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                // On its side, the search box goes beside the title.
                if (sideways) RiftTextField("Search legends", query, { query = it }, Modifier.weight(1f).padding(start = 20.dp))
            }
            if (!sideways) RiftTextField("Search legends", query, { query = it }, Modifier.padding(start = 8.dp, top = 6.dp))
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(96.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (recent.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { Text("Recent", style = Label, color = C.Muted) }
                items(recent, key = { "r" + it.id }) { l -> LegendTile(l, l.name == selected) { onPick(l.name) } }
            }
            groups.forEach { (set, legends) ->
                item(span = { GridItemSpan(maxLineSpan) }, key = "h$set") { Text(set, style = Label, color = C.Muted, modifier = Modifier.padding(top = 6.dp)) }
                items(legends, key = { it.id }) { l -> LegendTile(l, l.name == selected) { onPick(l.name) } }
            }
            if (groups.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { Text("No legend called “$query”.", color = C.Muted) }
            }
            item(span = { GridItemSpan(maxLineSpan) }) { NavRoom() }
        }
    }
}

@Composable
private fun LegendTile(l: Legend, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(16.dp)).background(C.Card)
            .border(2.dp, if (selected) C.Ink else Color.Transparent, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick).padding(6.dp)
            .semantics { contentDescription = "Legend ${l.name}" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1f)) { LegendAvatar(l.name, maxWidth, corner = 12.dp) }
        Text(l.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp, bottom = 2.dp))
    }
}

/** The × on a filled setup slot: back to none. */
@Composable
fun ClearButton(description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(36.dp)) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(C.Soft), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Close, description, tint = C.Muted, modifier = Modifier.size(17.dp))
        }
    }
}
