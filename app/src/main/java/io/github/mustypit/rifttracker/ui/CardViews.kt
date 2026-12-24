@file:OptIn(ExperimentalFoundationApi::class)
package io.github.mustypit.rifttracker.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.icons.rounded.Check
import android.content.Context
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.mustypit.rifttracker.data.CardUpdates
import io.github.mustypit.rifttracker.game.Card
import io.github.mustypit.rifttracker.game.Domain
import io.github.mustypit.rifttracker.game.Printing
import io.github.mustypit.rifttracker.game.RulesText
import java.util.concurrent.Executors

/**
 * Goes up when new card data or prices are installed. Static, so a change redraws every screen (the libraries
 * are plain objects Compose can't watch) while remembered state stays. Use it as a key for remembered lookups.
 */
val LocalCardData = staticCompositionLocalOf { 0 }

// Card pictures and printed symbols, shared by the card library, the card page and the deck screens.

/**
 * Whole-card images from assets/cards, decoded on a background thread and kept in a small cache. The
 * result is handed back on the main thread, so the screen only ever updates there.
 */
internal object CardArt {
    // Sized by memory (an eighth of the app's heap, in KB), not by count: a deck page or a scrolled
    // library grid needs far more than a few dozen pictures, and reloading them flickers.
    private val cache = object : LruCache<String, ImageBitmap>((Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()) {
        override fun sizeOf(key: String, value: ImageBitmap) = (value.width * value.height * 4 / 1024).coerceAtLeast(1)
    }
    private val decoder = Executors.newFixedThreadPool(2)
    private val main = Handler(Looper.getMainLooper())
    fun cached(file: String): ImageBitmap? = cache.get(file)
    suspend fun load(context: Context, file: String): ImageBitmap? = cache.get(file)
        ?: kotlinx.coroutines.suspendCancellableCoroutine { cont ->
            decoder.execute {
                // Bundled picture, else one downloaded from OpenRift (newer cards).
                val bmp = runCatching { context.assets.open("cards/$file").use { BitmapFactory.decodeStream(it) }?.asImageBitmap() }.getOrNull()
                    ?: runCatching { CardUpdates.cardImage(context, file)?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }?.asImageBitmap() }.getOrNull()
                main.post {
                    bmp?.let { cache.put(file, it) }
                    if (cont.isActive) cont.resumeWith(Result.success(bmp))
                }
            }
        }
}

/** A card's picture (the whole printed card), with a quiet placeholder while it loads. Banned cards carry a tag. */
@Composable
fun CardImage(card: Card, modifier: Modifier = Modifier, corner: Dp = 7.dp, showBanned: Boolean = true, printing: Printing? = null) {
    val context = LocalContext.current
    // Another printing than the shown one: its picture by OpenRift id (fetched once, then kept).
    val file = printing?.takeIf { it.imageId != card.imageId && it != card.printings.firstOrNull() }?.let { "p/${it.imageId}.webp" } ?: card.image
    // Keyed by file, so switching printings shows the new picture (the old one stays until it's ready).
    val bitmap by produceState(file?.let(CardArt::cached), file) { if (file != null) value = CardArt.cached(file) ?: CardArt.load(context, file) ?: value }
    val ratio = if (card.landscape) 1039f / 744f else 744f / 1039f
    Box(modifier.aspectRatio(ratio).clip(RoundedCornerShape(corner)).background(C.Track)) {
        bitmap?.let { Image(it, card.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        if (showBanned && card.banned) BannedTag(Modifier.align(Alignment.TopCenter).padding(top = 4.dp))
    }
}

/** A small square of a card's artwork (the top of the card, zoomed in), for list rows. */
@Composable
fun CardThumb(card: Card, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(RoundedCornerShape(size * 0.2f))) {
        CardImage(
            card, Modifier.fillMaxWidth().aspectRatio(744f / 1039f).offset(y = -(size * 0.12f))
                .graphicsLayer { scaleX = 2.1f; scaleY = 2.1f; transformOrigin = TransformOrigin(0.5f, 0.12f) },
            corner = 0.dp, showBanned = false,
        )
    }
}

/**
 * A landscape window onto a card's artwork: the middle of the picture, below the cost badges and
 * above the name, so the frame and text are cropped away. For deck list rows.
 */
@Composable
fun CardArtThumb(card: Card, width: Dp = 56.dp, height: Dp = 38.dp, modifier: Modifier = Modifier, printing: Printing? = null) {
    val cardW = width / 0.78f
    val cardH = cardW * (1039f / 744f)
    Box(modifier.size(width, height).clip(RoundedCornerShape(7.dp)).background(C.Track)) {
        CardImage(
            card, Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).requiredSize(cardW, cardH)
                .offset(x = -cardW * 0.11f, y = -cardH * 0.135f),
            corner = 0.dp, showBanned = false, printing = printing,
        )
    }
}

/** "BANNED": on a banned card's picture, in deck lists and on battlefields. */
@Composable
fun BannedTag(modifier: Modifier = Modifier, large: Boolean = false) {
    Text(
        "BANNED", color = Color.White, fontWeight = FontWeight.Black, fontSize = if (large) 12.sp else 9.sp, letterSpacing = 0.6.sp, lineHeight = 12.sp,
        modifier = modifier.shadow(3.dp, RoundedCornerShape(6.dp)).clip(RoundedCornerShape(6.dp)).background(C.Red)
            .padding(horizontal = if (large) 8.dp else 5.dp, vertical = if (large) 3.dp else 1.dp).semantics { contentDescription = "Banned" },
    )
}

/** The energy symbol: a white disc with the number in dark, as printed on the cards. */
@Composable
fun EnergySymbol(n: Int, size: Dp, modifier: Modifier = Modifier) {
    // White disc with a dark rim, as printed, so it reads on light surfaces too.
    Box(modifier.size(size).clip(CircleShape).background(C.Black).padding((size.value * 0.07f).dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
        Text("$n", color = C.Black, fontWeight = FontWeight.Black, fontSize = (size.value * if (n > 9) 0.46f else 0.58f).sp, lineHeight = (size.value * 0.6f).sp)
    }
}

@Composable
fun RuneSymbol(domain: Domain?, size: Dp, modifier: Modifier = Modifier) {
    if (domain == null) Icon(RiftSymbols.Rainbow, "any rune", tint = Color.Unspecified, modifier = modifier.size(size))
    else Icon(RiftSymbols.rune(domain), "${domain.name.lowercase()} rune", tint = Color(domain.argb), modifier = modifier.size(size))
}

/** Rules text with the card's symbols drawn inline, keywords in bold and reminder text muted. */
@Composable
fun RulesTextView(text: String, modifier: Modifier = Modifier, fontSize: TextUnit = 15.sp) {
    val parts = remember(text) { RulesText.parse(text) }
    val symbols = LinkedHashMap<String, InlineTextContent>()
    val annotated: AnnotatedString = buildAnnotatedString {
        parts.forEachIndexed { i, p ->
            when (p) {
                is RulesText.Words -> withStyle(
                    when {
                        p.keyword -> SpanStyle(fontWeight = FontWeight.ExtraBold)
                        p.reminder -> SpanStyle(fontStyle = FontStyle.Italic, color = C.Muted)
                        else -> SpanStyle()
                    },
                ) { append(p.text) }
                else -> {
                    val id = "s$i"
                    appendInlineContent(id, "·")
                    symbols[id] = InlineTextContent(Placeholder(1.25.em, 1.15.em, PlaceholderVerticalAlign.TextCenter)) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            when (p) {
                                is RulesText.Energy -> EnergySymbol(p.amount, (fontSize.value * 1.05f).dp)
                                is RulesText.Rune -> RuneSymbol(p.domain, (fontSize.value * 1.1f).dp)
                                RulesText.Might -> Icon(RiftSymbols.Might, "might", tint = C.Ink, modifier = Modifier.size((fontSize.value * 1.1f).dp))
                                RulesText.Exhaust -> Icon(RiftSymbols.Exhaust, "exhaust", tint = C.Ink, modifier = Modifier.size((fontSize.value * 1.1f).dp))
                                is RulesText.Words -> Unit
                            }
                        }
                    }
                }
            }
        }
    }
    Text(annotated, inlineContent = symbols, color = C.Ink, fontSize = fontSize, lineHeight = (fontSize.value * 1.5f).sp, modifier = modifier)
}

/** Every printing of [card] side by side; [selected] is outlined in the accent (with a ✓ when [check]). */
@Composable
fun PrintingCarousel(card: Card, selected: Printing?, check: Boolean = false, width: Dp = 96.dp, onPick: (Printing) -> Unit) {
    LazyRow(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = if (check) 14.dp else 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(card.printings, key = { it.imageId }) { p ->
            val on = p.imageId == (selected ?: card.printings.first()).imageId
            // The chosen one stands out: outlined, full size; with [check], the others step back and a check sits
            // on its bottom edge (owner: the old ✓ in a corner looked dated).
            val t by animateFloatAsState(if (on) 1f else 0f, tween(220), label = "printing")
            val pop by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.5f, stiffness = 600f), label = "check")
            val shape = RoundedCornerShape(8.dp)
            Box(
                Modifier.width(width).clickable { onPick(p) }.semantics { contentDescription = "Printing ${p.code}" + if (on) ", on" else "" }
                    .graphicsLayer { if (check) { val k = 0.92f + 0.08f * t; scaleX = k; scaleY = k; alpha = 0.5f + 0.5f * t } },
            ) {
                CardImage(
                    card, Modifier.fillMaxWidth().shadow(2.dp + 6.dp * t, shape).border(2.5.dp, C.Accent.copy(alpha = t), shape),
                    corner = 8.dp, showBanned = false, printing = p,
                )
                if (check && pop > 0.01f) Box(
                    Modifier.align(Alignment.BottomCenter).offset(y = 12.dp).graphicsLayer { scaleX = pop; scaleY = pop }
                        .size(26.dp).clip(CircleShape).background(C.Paper).padding(2.5.dp).clip(CircleShape).background(C.Accent),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Check, null, tint = C.OnAccent, modifier = Modifier.size(15.dp)) }
            }
        }
    }
}
