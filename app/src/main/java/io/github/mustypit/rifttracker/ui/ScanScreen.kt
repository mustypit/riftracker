package io.github.mustypit.rifttracker.ui

import io.github.mustypit.rifttracker.game.Outcome
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.mustypit.rifttracker.data.CardPrints
import io.github.mustypit.rifttracker.game.CardMatcher
import io.github.mustypit.rifttracker.game.Picture
import io.github.mustypit.rifttracker.game.Printing
import io.github.mustypit.rifttracker.game.ScanList
import io.github.mustypit.rifttracker.game.ScanWatch
import io.github.mustypit.rifttracker.game.key
import kotlinx.coroutines.launch

/** Everything needed to turn a frame into a printing. */
private class Scanner(private val known: CardPrints.Known) {
    private val matcher = CardMatcher(known.prints) { known.cards.getValue(it).slug }
    private val watch = ScanWatch()

    /** The picture id of a card that has just been scanned. Called for one frame at a time. */
    fun see(frame: Picture): String? = watch.see(matcher.match(frame)?.key)
    fun card(id: String) = known.cards.getValue(id)
}

/**
 * Hold cards in the frame one after the other: each is recognised on the phone (no button), ticks, and lands on
 * top of the list below, where its count and printing can be corrected. Nothing joins the collection before ADD.
 */
@Composable
fun ScanScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val scanned by vm.scanned.collectAsState()
    var allowed by remember { mutableStateOf(AppGraph.camera.allowed(context)) }
    // Saveable: opened with the phone on its side, turning upright recreates the screen while Android is asking.
    var asked by rememberSaveable { mutableStateOf(false) }
    var refused by rememberSaveable { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it; refused = !it }
    LaunchedEffect(Unit) { if (!allowed && !asked) { asked = true; ask.launch(Manifest.permission.CAMERA) } }
    // Back from the phone's settings, where it may have been allowed.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { allowed = AppGraph.camera.allowed(context) }
    // Upright and with the screen on: cards are held under the phone, which tilts it every way.
    KeepUpright()
    val window = LocalView.current
    DisposableEffect(window) { window.keepScreenOn = true; onDispose { window.keepScreenOn = false } }

    var torch by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    fun leave() { if (scanned.copies > 0) leaving = true else vm.back() }
    OnBack { leave() }
    StatusIcons.Wish(white = true)

    Column(Modifier.fillMaxSize().background(C.Stage).statusBarsPadding()) {
        Box(Modifier.fillMaxWidth().aspectRatio(3f / 4f)) {
            if (allowed) Finder(vm, torch)
            else if (refused) Column(Modifier.align(Alignment.Center).padding(32.dp)) {
                BigButton("Allow camera", C.Accent, C.OnAccent) {
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
                }
            }
            RoundIcon(Icons.AutoMirrored.Filled.ArrowBack, "Back", Modifier.align(Alignment.TopStart)) { leave() }
            Text(
                "Beta", style = Label, color = C.OnAccent,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 20.dp).clip(RoundedCornerShape(8.dp)).background(C.Accent).padding(horizontal = 9.dp, vertical = 3.dp),
            )
            if (allowed) RoundIcon(if (torch) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff, if (torch) "Light off" else "Light on", Modifier.align(Alignment.TopEnd)) { torch = !torch }
        }
        ScannedCards(vm, scanned, Modifier.weight(1f).fillMaxWidth())
    }
    if (leaving) Prompt("Add ${cards(scanned.copies)}?", onCancel = { leaving = false }) {
        BigButton("Add", C.Accent, C.OnAccent) { leaving = false; vm.addScanned() }
        BigButton("Discard", C.outcomeBadge(Outcome.LOSS), Color.White) { leaving = false; vm.discardScanned() }
    }
}

private fun cards(n: Int) = if (n == 1) "1 card" else "$n cards"

/** The camera with the frame to hold a card in; the frame lights up when one is scanned. */
@Composable
private fun Finder(vm: MainViewModel, torch: Boolean) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var scanner by remember { mutableStateOf<Scanner?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(LocalCardData.current) { scanner = Scanner(CardPrints.load(context) { progress = it }) }
    val flash = remember { Animatable(0f) }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AppGraph.camera.Show(torch, onFrame = { frame ->
            val s = scanner
            val id = s?.see(frame)
            if (s != null && id != null) scope.launch {
                val card = s.card(id)
                vm.changeScanned { it.add(card, card.printings.first { p -> p.imageId == id }) }
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                flash.snapTo(1f); flash.animateTo(0f, tween(600))
            }
        }, modifier = Modifier.fillMaxSize())
        val line by animateColorAsState(if (scanner != null) Color.White else Color.White.copy(alpha = 0.35f), label = "frame")
        val shape = RoundedCornerShape(14.dp)
        Box(
            Modifier.fillMaxWidth(CardMatcher.GUIDE_WIDTH).aspectRatio(1f / CardMatcher.CARD_RATIO).background(C.Accent.copy(alpha = flash.value * 0.45f), shape)
                .border((2.5f + 3f * flash.value).dp, lerp(line, C.Accent, flash.value), shape)
                .semantics { contentDescription = if (scanner != null) "Hold a card here" else "Getting ready" },
            contentAlignment = Alignment.Center,
        ) {
            if (scanner == null && progress > 0f) LinearProgressIndicator({ progress }, Modifier.fillMaxWidth(0.6f), color = C.Accent, trackColor = Color.White.copy(alpha = 0.25f))
        }
    }
}

@Composable
private fun ScannedCards(vm: MainViewModel, scanned: ScanList, modifier: Modifier) {
    val list = rememberLazyListState()
    // A card just scanned is always in sight.
    LaunchedEffect(scanned.rows.firstOrNull()?.printing?.key) { list.animateScrollToItem(0) }
    var picking by remember { mutableStateOf<String?>(null) }
    Column(modifier.background(C.Panel).navigationBarsPadding()) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, contentPadding = PaddingValues(vertical = 6.dp)) {
            items(scanned.rows, key = { it.printing.key }) { r ->
                Column(Modifier.animateItem()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CardArtThumb(r.card, 60.dp, 42.dp, printing = r.printing)
                        val others = r.card.printings.size > 1
                        Column(
                            Modifier.weight(1f).clickable(enabled = others) { picking = if (picking == r.printing.key) null else r.printing.key }
                                .semantics(mergeDescendants = true) { if (others) contentDescription = "Printings of ${r.card.name}" },
                        ) {
                            Text(r.card.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(r.printing.code + if (others) " ▾" else "", color = Color.White.copy(alpha = 0.6f), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        CountStepper(r.count, r.card.name, Color.White) { by -> vm.changeScanned { it.change(r.printing, by) } }
                    }
                    if (picking == r.printing.key) PrintingCarousel(r.card, r.printing, width = 72.dp) { to: Printing ->
                        picking = null; vm.changeScanned { it.switch(r.printing, to) }
                    }
                }
            }
        }
        if (scanned.copies > 0) BigButton("Add ${cards(scanned.copies)}", C.Accent, C.OnAccent, Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 14.dp)) { vm.addScanned() }
    }
}

/** − n +: how many copies. */
@Composable
internal fun CountStepper(n: Int, name: String, ink: Color, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        @Composable fun key(sign: String, label: String, enabled: Boolean, by: Int) = Box(
            Modifier.size(40.dp).clip(CircleShape).background(ink.copy(alpha = if (enabled) 0.12f else 0.05f)).clickable(enabled = enabled) { onChange(by) }
                .semantics { contentDescription = "$label $name" },
            contentAlignment = Alignment.Center,
        ) { Text(sign, color = ink.copy(alpha = if (enabled) 1f else 0.35f), fontWeight = FontWeight.Bold, fontSize = 20.sp) }
        key("−", "One less", n > 0, -1)
        Box(Modifier.size(width = 38.dp, height = 40.dp), contentAlignment = Alignment.Center) {
            Text("$n", color = ink, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.semantics { contentDescription = "$n of $name" })
        }
        key("+", "One more", true, 1)
    }
}

@Composable
private fun RoundIcon(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.padding(10.dp).size(44.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)).clickable(onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp)) }
}
