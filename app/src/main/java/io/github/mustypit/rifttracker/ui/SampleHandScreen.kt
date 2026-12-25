package io.github.mustypit.rifttracker.ui

import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mustypit.rifttracker.game.Cards
import io.github.mustypit.rifttracker.game.SampleHand

/** What one place in the hand shows: a copy dealt in a round (a new round is a new card even for the same copy). */
private data class Dealt(val round: Int, val copy: Int)

/**
 * Sample hand (deck's ⋮ menu, owner's flow from the GIF mockup): four cards dealt in; tapping a card
 * picks it for the mulligan (it shrinks a little and darkens); one button reads KEEP HAND, MULLIGAN 1
 * or MULLIGAN 2, then PLAY › (starts goldfishing: keeping only decides the hand, owner); "Deal another
 * hand" beside it. Picked cards drop away and their
 * replacements fly into the same places. No markers on new cards, no first/second switch.
 */
@Composable
fun SampleHandScreen(vm: MainViewModel, id: Long) {
    val h = vm.hand.collectAsState().value ?: return
    val places = h.hand.size
    // Nothing is shown on the first frame, so the first hand is dealt in like every other.
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val scroll = rememberScrollState()
    val sideways = isSideways()
    val place: @Composable (Int, Modifier) -> Unit = { i, m ->
        val target = if (shown) h.hand.getOrNull(i)?.let { Dealt(h.round, it) } else null
        HandPlace(i, target, h, m) { c -> vm.changeHand { it.toggle(c) } }
    }
    Box(Modifier.fillMaxSize().background(C.Stage)) {
        // On its side: the whole hand in one row, as large as fits above the buttons.
        if (sideways) {
            BoxWithConstraints(Modifier.fillMaxSize().padding(start = 56.dp, end = 24.dp, top = 16.dp, bottom = 86.dp), contentAlignment = Alignment.Center) {
                val w = minOf((maxWidth - 14.dp * (places - 1)) / places.coerceAtLeast(1), maxHeight * (744f / 1039f))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) { (0 until places).forEach { place(it, Modifier.width(w)) } }
            }
            IconButton(onClick = { vm.back() }, modifier = Modifier.padding(8.dp).size(40.dp)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White) }
        } else Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            // Only the way back: the cards say what this is (owner: no title or deck name).
            HeaderBlock(onBack = { vm.back() }, color = C.Stage, ink = Color.White) {}
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                (0 until places).chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        row.forEach { place(it, Modifier.weight(1f)) }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            Spacer(Modifier.height(110.dp))
        }
        Row(
            Modifier.align(Alignment.BottomCenter).widthIn(max = 460.dp).fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = if (sideways) 16.dp else 22.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HandButton("Deal another hand", Color(0xFF262626), Color.White, caps = false, modifier = Modifier.width(150.dp)) {
                vm.changeHand { it.again(AppGraph.random) }
            }
            val label = when {
                h.kept -> "PLAY ›"
                h.picked.isEmpty() -> "KEEP HAND"
                else -> "MULLIGAN ${h.picked.size}"
            }
            HandButton(label, C.Accent, C.OnAccent, modifier = Modifier.weight(1f)) {
                if (h.kept) vm.playHand(id) else vm.changeHand { it.mulligan() }
            }
        }
    }
}

@Composable
private fun HandPlace(index: Int, target: Dealt?, h: SampleHand, modifier: Modifier, onTap: (Int) -> Unit) {
    AnimatedContent(
        targetState = target,
        modifier = modifier,
        transitionSpec = {
            // Cards leave downwards, a little apart; a new card flies in once the old one has gone.
            val replacing = initialState != null
            val inDelay = index * 120 + if (replacing) 380 else 80
            val outDelay = (index % SampleHand.HAND) * 50
            val enter = if (targetState == null) EnterTransition.None else
                slideInVertically(tween(480, inDelay, EaseOutCubic)) { it * 3 } + fadeIn(tween(150, inDelay))
            val exit = if (initialState == null) ExitTransition.None else
                slideOutVertically(tween(360, outDelay, EaseIn)) { it * 3 } + fadeOut(tween(160, outDelay + 200))
            enter togetherWith exit
        },
        contentKey = { it },
        label = "hand place",
    ) { d ->
        if (d == null) Box(Modifier.fillMaxWidth().aspectRatio(744f / 1039f))
        else HandCard(h, d.copy, picked = d.round == h.round && (d.copy in h.picked || d.copy !in h.hand), enabled = !h.kept) { onTap(d.copy) }
    }
}

@Composable
private fun HandCard(h: SampleHand, copy: Int, picked: Boolean, enabled: Boolean, onTap: () -> Unit) {
    val card = Cards.bySlug(h.slug(copy)) ?: return
    val p by animateFloatAsState(if (picked) 1f else 0f, tween(220), label = "picked")
    val shape = RoundedCornerShape(9.dp)
    Box(
        Modifier.fillMaxWidth()
            .graphicsLayer { scaleX = 1f - 0.1f * p; scaleY = 1f - 0.1f * p }
            .shadow((8 * (1 - p)).dp, shape)
            .clip(shape)
            .clickable(enabled = enabled, interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onTap)
            .semantics { contentDescription = "Hand ${card.name}"; selected = picked }
            .drawWithContent {
                drawContent()
                if (p > 0f) drawRoundRect(Color.Black.copy(alpha = 0.65f * p), cornerRadius = CornerRadius(9.dp.toPx()))
            },
    ) { CardImage(card, Modifier.fillMaxWidth(), corner = 9.dp) }
}

/** A big button whose label rolls when it changes (like the deck counts). */
@Composable
private fun HandButton(text: String, color: Color, ink: Color, modifier: Modifier = Modifier, caps: Boolean = true, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier.height(52.dp).squishWhenPressed(source, 0.95f).clip(RoundedCornerShape(14.dp)).background(color)
            .clickable(interactionSource = source, indication = ripple(), onClick = onClick)
            .semantics { contentDescription = text },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            text,
            transitionSpec = {
                (slideInVertically(tween(220)) { it } + fadeIn(tween(220))) togetherWith (slideOutVertically(tween(220)) { -it } + fadeOut(tween(160)))
            },
            label = "button",
        ) { t ->
            Text(
                t, color = ink, fontWeight = if (caps) FontWeight.Black else FontWeight.ExtraBold, fontSize = if (caps) 15.sp else 14.sp,
                letterSpacing = if (caps) 0.6.sp else 0.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}
