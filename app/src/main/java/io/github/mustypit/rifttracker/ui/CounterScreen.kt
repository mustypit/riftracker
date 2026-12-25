package io.github.mustypit.rifttracker.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.WindowInsets
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mustypit.rifttracker.game.Battlefields
import io.github.mustypit.rifttracker.game.D20
import io.github.mustypit.rifttracker.game.Dice
import io.github.mustypit.rifttracker.game.Format
import io.github.mustypit.rifttracker.game.Game
import io.github.mustypit.rifttracker.game.GameRules
import io.github.mustypit.rifttracker.game.Legends
import io.github.mustypit.rifttracker.game.Match
import io.github.mustypit.rifttracker.game.MatchRules
import io.github.mustypit.rifttracker.game.Outcome
import io.github.mustypit.rifttracker.game.PointKind
import io.github.mustypit.rifttracker.game.Side
import io.github.mustypit.rifttracker.game.V3
import io.github.mustypit.rifttracker.game.formatDuration
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun Match.nameOf(side: Side) = if (side == Side.ME) "You" else opponentName

/**
 * The table view: phone flat between the players, the opponent's half upside down.
 * Before each game it asks who goes first; after each game it shows the result.
 * On its side the halves are left (opponent, still facing them) and right (you), each laid out as upright,
 * with the seam between them.
 */
@Composable
fun CounterScreen(vm: MainViewModel, match: Match) {
    val roll by vm.roll.collectAsState()
    val game = match.games.lastOrNull()
    val current = MatchRules.current(match)
    val decided = MatchRules.isDecided(match)

    // The phone lies on the table for a whole game: keep the screen on.
    // Full screen while counting: hide the status and navigation bars (a swipe from the edge shows
    // them for a moment). Everything comes back when the counter closes.
    FullScreen()

    val darkness by vm.settings.darkness.collectAsState()
    var panels by rememberSaveable { mutableStateOf(setOf<Side>()) }
    val sideways = isSideways()
    val camera = if (sideways) cameraRoom() else 0.dp
    Box(Modifier.fillMaxSize().background(C.Black)) {
        Halves(sideways) { side, half ->
            PlayerHalf(
                match, game, side, enabled = current != null, onPoint = { vm.addPoint(side, it) },
                modifier = half,
                darkness = darkness,
                panelOpen = side in panels,
                onPanelChange = { open -> panels = if (open) panels + side else panels - side },
                onXp = { vm.adjustXp(side, it) },
                onRemovePoint = { vm.removePointAt(side, it) },
                sideways = sideways, camera = camera,
            )
        }
        // Dice: each player's die is thrown in from their edge and rolls to a stop; higher goes first
        // (ties are thrown again). A tap after they settle fades back to the board and starts the game.
        // Drawn under the middle bar, which stays lit and usable.
        var lastRoll by remember { mutableStateOf<Dice.Roll?>(null) }
        if (roll != null) lastRoll = roll
        AnimatedVisibility(
            visible = roll != null, enter = fadeIn(tween(180)), exit = fadeOut(tween(380)),
        ) {
            Box(Modifier.drawWithContent {
                drawContent()
                val seam = if (sideways) center.x else center.y
                seamShade(seam, -1, sideways); seamShade(seam, 1, sideways)
            }) {
                lastRoll?.let { DiceOverlay(match, it, sideways, camera, onDone = vm::finishRoll) }
            }
        }
        MiddleSeam(vm, match, game, sideways, Modifier.align(Alignment.Center))
        // Battlefields for the next game, picked on the card before it starts (optional).
        val pending by vm.pendingBattlefields.collectAsState()
        var picking by rememberSaveable { mutableStateOf<Side?>(null) }
        val battlefieldSlots: @Composable () -> Unit = {
            if (Battlefields.all.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                val deckFields = match.deck?.battlefields.orEmpty().filter { Battlefields.byName(it) != null }
                if (deckFields.isNotEmpty()) {
                    // The deck's battlefields, one tap each; "…" picks any other.
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        deckFields.take(3).forEach { name ->
                            val on = pending[Side.ME] == name
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(C.Card)
                                    .border(if (on) 2.5.dp else 1.5.dp, if (on) C.Accent else C.Line, RoundedCornerShape(10.dp))
                                    .clickable { vm.pickPendingBattlefield(Side.ME, if (on) null else name) }
                                    .semantics(mergeDescendants = true) { contentDescription = "Your battlefield $name" + if (on) " on" else "" },
                            ) {
                                BattlefieldThumb(name, Modifier.fillMaxWidth().height(42.dp), corner = 0)
                                Text(name, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp))
                            }
                        }
                        Box(
                            Modifier.width(36.dp).height(66.dp).clip(RoundedCornerShape(10.dp)).border(1.5.dp, C.Line, RoundedCornerShape(10.dp))
                                .clickable { picking = Side.ME }.semantics { contentDescription = "Other battlefield" },
                            contentAlignment = Alignment.Center,
                        ) { Text("…", color = C.Muted, fontWeight = FontWeight.Black) }
                    }
                } else BattlefieldSlot("Your battlefield", pending[Side.ME], onClick = { picking = Side.ME })
                Spacer(Modifier.height(8.dp))
                BattlefieldSlot("Their battlefield", pending[Side.OPP], onClick = { picking = Side.OPP })
            }
        }
        when {
            current != null -> {}
            game != null && game.isOver -> GameOverCard(match, game, decided, onUndo = vm::undo, onNext = { vm.finishMatch() }, onNextGame = { vm.chooseFirst(it) }, battlefieldSlots)
            roll != null -> {}
            else -> FirstChooser(match, onChoose = vm::chooseFirst, onRoll = vm::startRoll, battlefieldSlots)
        }
        picking?.let { side ->
            val history by vm.history.collectAsState()
            Box(Modifier.fillMaxSize().then(if (sideways) Modifier.background(C.Black).windowInsetsPadding(WindowInsets.displayCutout) else Modifier)) {
                BattlefieldPicker(
                    title = if (side == Side.ME) "Your battlefield" else "Their battlefield",
                    recentNames = history.flatMap { m -> m.games.reversed().map { it.battlefieldOf(side) } },
                    selected = pending[side],
                    onPick = { vm.pickPendingBattlefield(side, it); picking = null },
                    onClose = { picking = null },
                )
            }
        }
    }
}

/**
 * The two halves, the opponent's turned to face them: one above the other, or [sideways] theirs on the left and
 * yours on the right (where yours ends up when the phone is turned to the left).
 */
@Composable
private fun Halves(sideways: Boolean, modifier: Modifier = Modifier, half: @Composable (Side, Modifier) -> Unit) {
    if (sideways) Row(modifier.fillMaxSize()) {
        half(Side.OPP, Modifier.weight(1f).fillMaxHeight().rotate(180f)); half(Side.ME, Modifier.weight(1f).fillMaxHeight())
    } else Column(modifier.fillMaxSize()) {
        half(Side.OPP, Modifier.weight(1f).fillMaxWidth().rotate(180f)); half(Side.ME, Modifier.weight(1f).fillMaxWidth())
    }
}

/** Sideways: what the camera takes at the screen's left or right; both halves leave it free, so they stay each other's mirror. */
@Composable
private fun cameraRoom(): Dp {
    val cutout = WindowInsets.displayCutout.asPaddingValues()
    return maxOf(cutout.calculateStartPadding(LayoutDirection.Ltr), cutout.calculateEndPadding(LayoutDirection.Ltr))
}

// Dice for who goes first: a d20 each, thrown together; after a tie, a pause and the next throw.
private const val DIE_RADIUS = 48f // dp, circumradius
private const val TIE_PAUSE = 800f // ms
private const val WIN_FADE = 450f // ms
private const val SPARKLE_TIME = 8000f // ms of twinkling after the dice settle (then it holds still)

@Composable
private fun DiceOverlay(match: Match, roll: Dice.Roll, sideways: Boolean, camera: Dp, onDone: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Each die has its player's half; sideways, without the seam and the camera at its sides.
        val w = if (sideways) maxWidth.value / 2f - SEAM_ROOM.value - camera.value else maxWidth.value
        val halfH = if (sideways) maxHeight.value else maxHeight.value / 2f
        // One throw per die per round, from the roll's own seed (the numbers were drawn before this).
        val throws = remember(roll, w, halfH) {
            roll.throws.mapIndexed { i, (me, opp) ->
                D20.simulate(kotlin.random.Random(roll.seed + i * 2), w, halfH, DIE_RADIUS, me) to
                    D20.simulate(kotlin.random.Random(roll.seed + i * 2 + 1), w, halfH, DIE_RADIUS, opp)
            }
        }
        val starts = remember(throws) { throws.runningFold(0f) { acc, (a, b) -> acc + maxOf(a.durationMs, b.durationMs) + TIE_PAUSE }.dropLast(1) }
        val end = starts.last() + maxOf(throws.last().first.durationMs, throws.last().second.durationMs)
        // Dice that lay still when the phone was turned stay so.
        var rolled by rememberSaveable(roll.seed) { mutableStateOf(false) }
        val t = remember(roll) { Animatable(if (rolled) end + WIN_FADE else 0f) }
        LaunchedEffect(roll) { t.animateTo(end + SPARKLE_TIME, tween((end + SPARKLE_TIME - t.value).toInt(), easing = LinearEasing)) }
        val ms = t.value
        val settled = ms >= end
        LaunchedEffect(settled) { if (settled) rolled = true }
        val i = starts.indexOfLast { it <= ms }.coerceAtLeast(0)
        val local = ms - starts[i]
        val emph = if (settled) FastOutSlowInEasing.transform(((ms - end) / WIN_FADE).coerceIn(0f, 1f)) else 0f
        Halves(
            sideways,
            Modifier.background(Color.Black.copy(alpha = 0.55f))
                .clickable(enabled = settled, indication = null, interactionSource = remember { MutableInteractionSource() }, onClick = onDone)
                .semantics { contentDescription = if (settled) "Start game" else "Rolling" },
        ) { side, half ->
            val track = if (side == Side.ME) throws[i].first else throws[i].second
            val win = settled && roll.winner == side
            val (c1, c2) = playerColors(if (side == Side.ME) match.myLegend else match.oppLegend, side)
            Box(half.clipToBounds()) {
                // Once rolled: the winner's half lights up in their colours, with stars.
                if (win) {
                    val l1 = lerp(c1, Color.White, 0.35f)
                    val l2 = lerp(c2, Color.White, 0.35f)
                    Box(Modifier.matchParentSize().graphicsLayer { alpha = emph }.background(Brush.linearGradient(listOf(l1, l2))))
                    Box(Modifier.matchParentSize().graphicsLayer { alpha = emph }.background(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.6f), Color.Transparent))))
                    Sparkles(roll, ms - end, listOf(Color.White, l1, l2, Color.White), Modifier.matchParentSize().graphicsLayer { alpha = emph })
                }
                Canvas(
                    Modifier.matchParentSize().padding(start = if (sideways) SEAM_ROOM else 0.dp, end = camera).semantics { contentDescription = if (settled) "${match.nameOf(side)} rolled ${roll.of(side)}" else "die" },
                ) {
                    drawD20(track.at(local), DIE_RADIUS, c1, c2, alpha = if (settled && !win) 1f - 0.5f * emph else 1f,
                        scale = if (win) 1f + 0.15f * emph else 1f)
                }
            }
        }
    }
}

private val dieText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    textSize = 104f
}
private val dieOutline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    textSize = 104f
    style = Paint.Style.STROKE
    strokeWidth = 14f
    strokeJoin = Paint.Join.ROUND
}
private val light = V3(-0.35, -0.55, 1.0).unit()

/**
 * A d20 seen straight from above with an orthographic camera (no perspective: the die keeps its size
 * and shape wherever it is): lit faces nearest last, numbers laid onto the faces that look up, and a
 * shadow on the table that drifts and softens as the die rises (the only cue for height).
 */
private fun DrawScope.drawD20(f: D20.Frame, radiusDp: Float, c1: Color, c2: Color, alpha: Float, scale: Float) {
    val r = (radiusDp * density * scale).toDouble()
    fun project(p: V3) = Offset(p.x.toFloat(), p.y.toFloat())
    val lift = f.z * density
    val center = V3(f.x * density.toDouble(), f.y * density.toDouble(), r * D20.inradius + lift)
    val sh = project(V3(center.x + lift * 0.3, center.y + lift * 0.5, 0.0))
    val shR = (r * (1.0 + lift / (220.0 * density))).toFloat()
    drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha = (0.55f * alpha / (1f + f.z / 90f))), Color.Transparent), center = sh, radius = shR), radius = shR, center = sh)
    val verts = D20.vertices.map { f.q.rotate(it) * r + center }
    val visible = D20.faces.indices.mapNotNull { i ->
        val n = f.q.rotate(D20.normals[i])
        val c = D20.faces[i].map { verts[it] }.reduce(V3::plus) * (1.0 / 3)
        if (n.z <= 0) null else Triple(i, n, c)
    }.sortedBy { it.third.z }
    val edge = Color.White.copy(alpha = 0.35f * alpha)
    for ((i, n, c) in visible) {
        // The legend's two domain colours across the die (each face keeps its own tone as it turns).
        val base = lerp(c1, c2, ((D20.normals[i].x + D20.normals[i].y * 0.5 + 1.5) / 3.0).toFloat().coerceIn(0f, 1f))
        val pts = D20.faces[i].map { project(verts[it]) }
        val path = Path().apply { moveTo(pts[0].x, pts[0].y); lineTo(pts[1].x, pts[1].y); lineTo(pts[2].x, pts[2].y); close() }
        val diffuse = (n dot light).coerceAtLeast(0.0)
        val half = (light + V3(0.0, 0.0, 1.0)).unit()
        val spec = Math.pow((n dot half).coerceAtLeast(0.0), 40.0)
        val shade = (0.45 + 0.55 * diffuse).toFloat()
        val fill = lerp(lerp(Color.Black, base, shade), Color.White, (0.55 * spec).toFloat())
        drawPath(path, fill, alpha = alpha)
        drawPath(path, edge, style = Stroke(1.2f * density, join = StrokeJoin.Round))
        // The number, laid on the face (only where it can be read).
        if (n.z > 0.2) {
            val up = (verts[D20.faces[i][0]] - c).unit()
            var right = (n cross up).unit()
            val k = r * 0.25
            val p0 = project(c); var pr = project(c + right * k); val pu = project(c + up * k)
            if ((pr.x - p0.x) * (pu.y - p0.y) - (pr.y - p0.y) * (pu.x - p0.x) > 0) { right = right * -1.0; pr = project(c + right * k) }
            val m = Matrix()
            m.setPolyToPoly(floatArrayOf(0f, 0f, 100f, 0f, 0f, -100f), 0, floatArrayOf(p0.x, p0.y, pr.x, pr.y, pu.x, pu.y), 0, 3)
            val num = D20.numbers[i]
            val label = if (num == 6 || num == 9) "$num." else "$num"
            drawIntoCanvas { canvas ->
                val nc = canvas.nativeCanvas
                nc.save(); nc.concat(m)
                val a = (255 * alpha * (0.75f + 0.25f * ((n.z - 0.2) / 0.8).toFloat().coerceIn(0f, 1f))).toInt()
                // A dark outline under bright white, readable on any domain colour.
                dieOutline.color = android.graphics.Color.argb((a * 0.75f).toInt(), 0, 0, 0)
                nc.drawText(label, 0f, 36f, dieOutline)
                dieText.color = android.graphics.Color.argb(a, 255, 255, 255)
                nc.drawText(label, 0f, 36f, dieText)
                nc.restore()
            }
        }
    }
}

private data class Star(val x: Float, val y: Float, val size: Float, val phase: Float, val speed: Float, val color: Int)

/** Little stars that twinkle and drift up over the winner's half. */
@Composable
private fun Sparkles(roll: Dice.Roll, ms: Float, colors: List<Color>, modifier: Modifier) {
    val stars = remember(roll) {
        val r = kotlin.random.Random(roll.seed)
        List(50) { Star(r.nextFloat(), r.nextFloat(), 3f + r.nextFloat() * 8f, r.nextFloat() * 6.28f, 0.02f + r.nextFloat() * 0.05f, r.nextInt(colors.size)) }
    }
    Canvas(modifier) {
        val s = ms.coerceAtLeast(0f) / 1000f
        stars.forEach { st ->
            val yy = ((st.y - s * st.speed) % 1f + 1f) % 1f
            val twinkle = 0.35f + 0.65f * ((kotlin.math.sin(st.phase + s * 4f) + 1f) / 2f)
            val rad = st.size * density * (0.7f + 0.3f * twinkle)
            val cx = st.x * size.width; val cy = yy * size.height
            val path = Path()
            for (i in 0 until 10) {
                val a = -Math.PI / 2 + i * Math.PI / 5
                val rr = if (i % 2 == 0) rad else rad * 0.42f
                val px = cx + (rr * kotlin.math.cos(a)).toFloat(); val py = cy + (rr * kotlin.math.sin(a)).toFloat()
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            drawPath(path, colors[st.color].copy(alpha = twinkle))
        }
    }
}

/** Dark or white text, whichever reads better on [c]. */
private fun inkOn(c: Color) = if (c.luminance() > 0.4f) C.Black else Color.White

/** Two colours for a player: the legend's domains, or the seat colour when they're unknown. */
private fun playerColors(legendName: String, side: Side): Pair<Color, Color> {
    val d = Legends.byName(legendName)?.domains.orEmpty()
    return if (d.size >= 2) Color(d[0].argb) to Color(d[1].argb) else C.side(side) to C.side(side)
}

/**
 * One player's half (design "B"): the legend's art with a dark veil that's strongest behind the
 * number, white digits, and round point buttons filled with the legend's domain colour.
 * Without art: a dark background washed with the domain colours.
 */
@Composable
private fun PlayerHalf(
    match: Match, game: Game?, side: Side, enabled: Boolean, onPoint: (PointKind) -> Unit, modifier: Modifier,
    darkness: Float, panelOpen: Boolean, onPanelChange: (Boolean) -> Unit, onXp: (Int) -> Unit, onRemovePoint: (Int) -> Unit,
    sideways: Boolean, camera: Dp,
) {
    // Sideways, the seam is at a half's own left and the camera may be at its right; the edge under the buttons is a
    // long side of the phone, without a camera, so they can sit closer to it.
    val edge = if (sideways) SIDEWAYS_EDGE_MARGIN else BUTTON_EDGE_MARGIN
    val sides = if (sideways) Modifier.padding(start = SEAM_ROOM, end = camera) else Modifier
    val score = game?.score(side) ?: 0
    val legendName = if (side == Side.ME) match.myLegend else match.oppLegend
    val context = LocalContext.current
    val art = remember(legendName, LocalCardData.current) { Legends.byName(legendName)?.let { LegendArt.get(context, it.id) } }
    val (c1, c2) = playerColors(legendName, side)
    Box(modifier.fillMaxWidth().background(C.Stage).clipToBounds()) {
        if (art != null) {
            Image(art, null, contentScale = ContentScale.Crop, alignment = BiasAlignment(0f, -0.4f), modifier = Modifier.matchParentSize())
        } else {
            Box(Modifier.matchParentSize().background(Brush.linearGradient(listOf(c1.copy(alpha = 0.6f), c2.copy(alpha = 0.6f)))))
        }
        // The veil: darkest behind the score, lighter towards the edges so the art shows (Settings).
        Box(Modifier.matchParentSize().legendVeil(darkness).drawBehind { seamShade(0f, 1, sideways) })
        // Top (the inner edge, by the middle bar) leaves room for the panel handle; the bottom (the
        // outer edge) keeps the buttons well clear of the phone's home bar, or the camera on the
        // opponent's side (owner: taps near the camera kept missing).
        Column(Modifier.fillMaxSize().then(sides).padding(top = 36.dp, bottom = edge), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
            Spacer(Modifier.height(2.dp))
            // 22 dp apart, closer when half a small phone on its side is too narrow for that.
            Row(Modifier.widthIn(max = POINT_BUTTON_SIZE * 3 + 44.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                PointButton(RiftIcons.Conquer, "CONQUER", "${match.nameOf(side)} CONQUER", c1, enabled) { onPoint(PointKind.CONQUER) }
                PointButton(RiftIcons.Hold, "HOLD", "${match.nameOf(side)} HOLD", c1, enabled) { onPoint(PointKind.HOLD) }
                PointButton(RiftIcons.Ability, "ABILITY", "${match.nameOf(side)} ABILITY", c1, enabled) { onPoint(PointKind.ABILITY) }
            }
        }
        // The score, centred SCORE_CENTRE of the way down from the inner edge (owner's layout). On a
        // short screen it moves up and shrinks just enough to end above the point buttons.
        // Tapping it takes one point off (the middle bar then offers to undo it).
        // It rolls like a wheel: up when scoring, down when a point comes off.
        BoxWithConstraints(Modifier.matchParentSize().then(sides)) {
            val density = LocalDensity.current
            val fit = scoreFit(maxHeight, with(density) { SCORE_SIZE.toDp() }, edge)
            val fontSize = with(density) { fit.digitSize.toSp() }
            RollingNumber(
                score,
                Modifier
                    .layout { m, c ->
                        val p = m.measure(c.copy(minWidth = 0, minHeight = 0))
                        layout(c.maxWidth, c.maxHeight) { p.place((c.maxWidth - p.width) / 2, fit.centre.roundToPx() - p.height / 2) }
                    }
                    .clip(RoundedCornerShape(24.dp))
                    .clickable(enabled = enabled && score > 0, onClickLabel = "take one point off") { onPoint(PointKind.CORRECTION) }
                    .padding(horizontal = 18.dp)
                    .semantics(mergeDescendants = true) { contentDescription = "${match.nameOf(side)} score $score" },
            ) { shown ->
                Text(
                    "$shown",
                    style = TextStyle(
                        fontSize = fontSize, fontWeight = FontWeight.Black, color = Color.White, letterSpacing = (-6).sp,
                        shadow = Shadow(Color.Black.copy(alpha = 0.5f), blurRadius = 28f),
                        // Only the digits' own height, so the bigger number keeps clear of the panel handle.
                        lineHeight = fontSize * 0.82f,
                        lineHeightStyle = LineHeightStyle(
                            LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both,
                        ),
                    ),
                )
            }
        }
        SideTrack(
            game?.let { GameRules.scoredKinds(it, side) }.orEmpty(), c1 to c2,
            // Between the panel handle (inner edge) and the buttons, so it never runs into them.
            Modifier.align(Alignment.TopEnd).padding(top = 22.dp, bottom = edge + 130.dp, end = 17.dp + camera),
            name = match.nameOf(side), enabled = enabled, onRemove = onRemovePoint,
        )
        // XP at a glance when the panel is closed.
        val xp = game?.xpOf(side) ?: 0
        if (xp > 0 && !panelOpen) {
            Text(
                "XP $xp", style = Caps, color = Color.White,
                modifier = Modifier.align(Alignment.TopStart).padding(start = 16.dp, top = if (sideways) 50.dp else 38.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.5f))
                    .padding(horizontal = 10.dp, vertical = 5.dp).semantics { contentDescription = "${match.nameOf(side)} XP $xp" },
            )
        }
        PullDownPanel(
            open = panelOpen, onOpenChange = onPanelChange, color = c1, name = match.nameOf(side),
            modifier = Modifier.align(Alignment.TopCenter), sideways = sideways, camera = camera,
        ) {
            CounterRow("XP", xp, "${match.nameOf(side)} XP", enabled = game != null, onChange = onXp)
        }
    }
}

/** The score: size, and where its centre sits (fraction of the half from the inner edge). Owner's layout. */
private val SCORE_SIZE = 189.sp
private const val SCORE_CENTRE = 0.36f

/** Where the score's centre sits and how tall its digits are, in a half [halfHeight] tall. */
internal data class ScoreFit(val centre: Dp, val digitSize: Dp)

/**
 * The owner's layout (centre SCORE_CENTRE down, digits SCORE_SIZE) when it fits; on a shorter half the
 * score moves up, then shrinks, so the digits stay between the panel handle and the point buttons.
 */
internal fun scoreFit(halfHeight: Dp, size: Dp, edge: Dp = BUTTON_EDGE_MARGIN): ScoreFit {
    val top = 30.dp                                                        // below the panel handle
    val bottom = halfHeight - (edge + POINT_BUTTON_SIZE + 34.dp) // above the buttons and their labels
    val digits = size * 0.82f
    val room = bottom - top
    if (room <= 0.dp) return ScoreFit(halfHeight / 2, size / 2)
    val scale = minOf(1f, room / digits)
    val h = digits * scale
    val wanted = halfHeight * SCORE_CENTRE
    val centre = wanted.coerceIn(top + h / 2, bottom - h / 2)
    return ScoreFit(centre, size * scale)
}

/**
 * The point buttons: a bit bigger than they were (78 dp) and further in from the outer edge (was 58 dp; owner's pick "C"),
 * so the opponent's taps don't land on the camera at the top of the phone.
 */
internal val POINT_BUTTON_SIZE = 84.dp
internal val BUTTON_EDGE_MARGIN = 76.dp
/** The same with the phone on its side: clear of the home bar, and the score keeps its size on a phone 360 dp high. */
private val SIDEWAYS_EDGE_MARGIN = 48.dp
/** Sideways: what a half leaves free beside the seam, for undo and the menu. */
private val SEAM_ROOM = 24.dp

/**
 * The hidden panel of a half, Lotus-style: a handle at the half's inner edge, right by the middle
 * bar. Drag from the centre of the screen towards your edge (or tap the handle) to open it; it
 * slides out from the centre. Drag back towards the centre, or tap the handle, to close.
 * Holds extra counters (XP for now). Directions are in the half's own frame, so the opponent's
 * upside-down half works the same way for them.
 */
@Composable
private fun PullDownPanel(open: Boolean, onOpenChange: (Boolean) -> Unit, color: Color, name: String, modifier: Modifier, sideways: Boolean, camera: Dp, content: @Composable () -> Unit) {
    // Sideways the handle is at the edge of the screen: a little further in, or pulling it brings up the system bars.
    val low = if (sideways) 14.dp else 0.dp
    val drag = Modifier.draggable(
        orientation = Orientation.Vertical,
        state = rememberDraggableState { },
        onDragStopped = { velocity -> if (velocity > 50f) onOpenChange(true) else if (velocity < -50f) onOpenChange(false) },
    )
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedVisibility(open, enter = expandVertically(expandFrom = Alignment.Top), exit = shrinkVertically(shrinkTowards = Alignment.Top)) {
            Column(
                Modifier.fillMaxWidth().then(drag).background(Color(0xF2141414))
                    .padding(start = 20.dp, end = 20.dp + camera, top = if (sideways) 20.dp else 40.dp, bottom = 6.dp),
            ) { content() }
        }
        // The handle: a wide strip so it's easy to grab, with a pill showing where to pull.
        Box(
            Modifier.fillMaxWidth().height(34.dp + low).then(drag)
                .clickable(onClickLabel = if (open) "close" else "open") { onOpenChange(!open) }
                .semantics { contentDescription = if (open) "Hide $name extras" else "Show $name extras" },
            // At the half's left, clear of the time and buttons in the middle.
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                Modifier.padding(start = 16.dp, top = low).size(width = 40.dp, height = 6.dp).clip(RoundedCornerShape(3.dp))
                    .background(if (open) color else Color.White.copy(alpha = 0.65f)),
            )
        }
    }
}

/** A labelled counter with − and + buttons. */
@Composable
private fun CounterRow(label: String, value: Int, description: String, enabled: Boolean, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = Caps.copy(fontSize = 15.sp), color = Color.White, modifier = Modifier.weight(1f))
        RoundStep("−", "$description minus", enabled && value > 0) { onChange(-1) }
        Text(
            "$value", color = Color.White, fontWeight = FontWeight.Black, fontSize = 34.sp, textAlign = TextAlign.Center,
            modifier = Modifier.width(72.dp).semantics { contentDescription = "$description $value" },
        )
        RoundStep("+", "$description plus", enabled) { onChange(+1) }
    }
}

@Composable
private fun RoundStep(text: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = if (enabled) 0.16f else 0.06f))
            .clickable(enabled = enabled, onClick = onClick).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Text(text, color = Color.White.copy(alpha = if (enabled) 1f else 0.4f), fontWeight = FontWeight.Black, fontSize = 24.sp) }
}

/** Round icon button tinted with the player's colour. */
@Composable
private fun PointButton(icon: ImageVector, label: String, description: String, color: Color, enabled: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Box(
        Modifier.size(POINT_BUTTON_SIZE).squishWhenPressed(source).clip(CircleShape).background(color.copy(alpha = if (enabled) 0.9f else 0.35f))
            .border(1.5.dp, Color.White.copy(alpha = 0.25f), CircleShape)
            .clickable(interactionSource = source, indication = ripple(), enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(43.dp)) }
    // What the button scores, under it (white with a soft shadow, readable on any art).
    Text(
        label, color = Color.White.copy(alpha = if (enabled) 0.92f else 0.45f),
        style = Caps.copy(fontSize = 11.sp, shadow = Shadow(Color.Black.copy(alpha = 0.8f), blurRadius = 8f)),
        modifier = Modifier.padding(top = 7.dp).clearAndSetSemantics { },
    )
    }
}

/** How long the burst ring around a newly scored point lasts. */
private const val POP_RING_MS = 420

/**
 * The progress track down the outer edge (design "C"): a slim glowing bar that fills smoothly from
 * the bottom in the legend's two domain colours, with each point's icon floating beside it at its
 * place on the bar. Tapping an icon takes that point off (the middle bar offers to undo it).
 * A newly scored point's icon pops in (springs from nothing, overshoots) with a burst ring.
 */
@Composable
private fun SideTrack(kinds: List<PointKind>, colors: Pair<Color, Color>, modifier: Modifier, name: String, enabled: Boolean, onRemove: (Int) -> Unit) {
    val n = GameRules.VICTORY_SCORE
    val fill by animateFloatAsState((kinds.size.toFloat() / n).coerceIn(0f, 1f), animationSpec = tween(450), label = "track fill")
    val (c1, c2) = colors
    BoxWithConstraints(
        modifier.width(50.dp).fillMaxHeight()
            .semantics { contentDescription = "${kinds.size} of $n points" },
    ) {
        val h = maxHeight
        // The bar: a slim grey groove for the part still to score, and the scored part as a wider
        // gradient (legend's domain colours) that spills over the groove's edges. No separate glow.
        Box(Modifier.align(Alignment.BottomEnd).padding(end = 7.dp).size(width = 8.dp, height = h).clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = 0.16f)))
        if (fill > 0f) {
            Box(
                Modifier.align(Alignment.BottomEnd).padding(end = 4.dp).size(width = 14.dp, height = h * fill)
                    .clip(RoundedCornerShape(7.dp)).background(Brush.verticalGradient(listOf(c2, c1))),
            )
        }
        // The points: an icon beside the bar at each point's place, oldest at the bottom. A point
        // scored while the track is on screen pops in (icons already there when it opens don't).
        val shown = remember { mutableIntStateOf(kinds.size) }
        kinds.forEachIndexed { i, kind ->
            val icon = when (kind) { PointKind.CONQUER -> RiftIcons.Conquer; PointKind.HOLD -> RiftIcons.Hold; else -> RiftIcons.Ability }
            val y = h * (1f - (i + 0.5f) / n) - 13.dp
            key(i) {
                val isNew = i >= shown.intValue
                val pop = remember { Animatable(if (isNew) 0f else 1f) }
                val ring = remember { Animatable(if (isNew) 0f else 1f) }
                LaunchedEffect(Unit) {
                    if (pop.value < 1f) {
                        launch { ring.animateTo(1f, tween(POP_RING_MS)) }
                        pop.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 520f))
                    }
                }
                Box(Modifier.offset(y = y).align(Alignment.TopStart).padding(start = 2.dp).size(26.dp), contentAlignment = Alignment.Center) {
                    // A ring that bursts outward and fades as the icon lands.
                    if (ring.value < 1f) {
                        Box(
                            Modifier.size(26.dp).graphicsLayer {
                                val r = ring.value; scaleX = 1f + 0.9f * r; scaleY = scaleX; alpha = (1f - r) * 0.9f
                            }.border(2.dp, c1, CircleShape),
                        )
                    }
                    Box(
                        Modifier.size(26.dp)
                            .graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = pop.value.coerceIn(0f, 1f) }
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.6f)).border(1.dp, c1.copy(alpha = 0.7f), CircleShape)
                            .clickable(enabled = enabled, onClickLabel = "remove this point") { onRemove(i) }
                            .semantics { contentDescription = "$name point ${i + 1}" },
                        contentAlignment = Alignment.Center,
                    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(14.dp)) }
                }
            }
        }
        SideEffect { shown.intValue = kinds.size }
    }
}

/**
 * The middle of the table (owner's pick "A"): no box, just a thin line on the seam with each player's
 * time and game dots (best of 3) facing them, undo and the match menu as bare icons beside it. After
 * a tap on a score took a point off, both sides offer to undo it for a few seconds. [sideways] the seam runs
 * from top to bottom: undo above, each player's time on their side of it, the menu below.
 */
@Composable
private fun MiddleSeam(vm: MainViewModel, match: Match, game: Game?, sideways: Boolean, modifier: Modifier) {
    var menu by remember { mutableStateOf(false) }
    var confirmAbandon by rememberSaveable { mutableStateOf(false) }
    // Ticks once a second while a game runs.
    var now by remember { mutableLongStateOf(AppGraph.clock()) }
    val running = game != null && !game.isOver
    LaunchedEffect(running, game?.startedAt) {
        now = AppGraph.clock()
        while (running) { delay(1000); now = AppGraph.clock() }
    }
    val tick = maxOf(now, AppGraph.clock())
    val removed by vm.lastRemoved.collectAsState()
    val removedSide = removed?.takeIf { tick - it.second.at < 4000 }?.first
    val correction = GameRules.recentCorrection(game, tick)?.side ?: removedSide
    val time = formatDuration(game?.durationMs(tick) ?: 0)
    val undo: @Composable () -> Unit = { SeamButton(Icons.AutoMirrored.Filled.Undo, "Undo", enabled = game != null, onClick = vm::undo) }
    val more: @Composable () -> Unit = {
        Box {
            SeamButton(Icons.Default.MoreVert, "Match options", enabled = true) { menu = true }
            if (menu) MatchMenu(
                running = running, beside = sideways,
                onDismiss = { menu = false },
                onDraw = { menu = false; vm.drawGame() },
                onAbandon = { menu = false; confirmAbandon = true },
                onSettings = { menu = false; vm.push(Screen.Settings) },
            )
        }
    }
    val sideOf: @Composable (Side, Modifier) -> Unit = { side, m ->
        SeamSide(match, side, time, correction != null, m.let { if (side == Side.OPP) it.rotate(180f).clearAndSetSemantics { } else it })
    }
    val tapToUndo = Modifier.clip(RoundedCornerShape(12.dp))
        .clickable(enabled = correction != null, onClickLabel = correction?.let { "Undo −1 ${match.nameOf(it)}" }) { vm.undo() }
    val line = Color.White.copy(alpha = 0.4f)
    if (sideways) Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        undo()
        Box(tapToUndo, contentAlignment = Alignment.Center) {
            Row { for (side in listOf(Side.OPP, Side.ME)) sideOf(side, Modifier.width(88.dp)) }
            Box(Modifier.size(width = 1.5.dp, height = 28.dp).background(line))
        }
        more()
    } else Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        undo()
        Box(Modifier.width(116.dp).then(tapToUndo), contentAlignment = Alignment.Center) {
            Column { for (side in listOf(Side.OPP, Side.ME)) sideOf(side, Modifier.fillMaxWidth()) }
            Box(Modifier.size(width = 105.dp, height = 1.5.dp).background(line))
        }
        more()
    }
    if (confirmAbandon) AbandonPrompt(
        played = match.games.count { it.isOver },
        onSave = { confirmAbandon = false; vm.abandonMatch(save = true) },
        onDiscard = { confirmAbandon = false; vm.abandonMatch(save = false) },
        onCancel = { confirmAbandon = false },
    )
}

/**
 * The match menu: a dark panel that drops into the phone owner's half
 * (the stock white dropdown looked out of place on the table).
 */
@Composable
private fun MatchMenu(running: Boolean, beside: Boolean, onDismiss: () -> Unit, onDraw: () -> Unit, onAbandon: () -> Unit, onSettings: () -> Unit) {
    DarkMenu(onDismiss, beside = beside) {
        MenuRow(Icons.Default.Handshake, "Draw game", enabled = running, onClick = onDraw)
        MenuRow(Icons.Default.Flag, "Abandon match", C.Red, onClick = onAbandon)
        MenuDivider()
        MenuRow(Icons.Default.Settings, "Settings", onClick = onSettings)
    }
}

/** Ending a match early: keep it (games played so far, the rest "not played") or throw it away. */
@Composable
private fun AbandonPrompt(played: Int, onSave: () -> Unit, onDiscard: () -> Unit, onCancel: () -> Unit) {
    Prompt("Abandon match?", onCancel, detail = if (played == 0) "No games finished" else "$played game${if (played == 1) "" else "s"} finished") {
        BigButton("SAVE MATCH", C.Solid, C.OnSolid, onClick = onSave)
        BigButton("DISCARD", C.Red, C.Black, onClick = onDiscard)
    }
}

/**
 * Darkens the inner edge of a half, from [seam] in the direction [towards] (1 down, -1 up; [sideways] 1 right,
 * -1 left), so the time and buttons read on any art and on the lit half after a dice roll.
 */
private fun DrawScope.seamShade(seam: Float, towards: Int, sideways: Boolean) {
    fun dark(alpha: Float) = Color.Black.copy(alpha = alpha)
    val reach = 52.dp.toPx()
    val stops = arrayOf(0f to dark(0.7f), 0.42f to dark(0.7f), 0.6f to dark(0.45f), 0.8f to dark(0.12f), 1f to dark(0f))
    val near = if (towards > 0) seam else seam - reach
    if (sideways) drawRect(Brush.horizontalGradient(*stops, startX = seam, endX = seam + towards * reach), Offset(near, 0f), Size(reach, size.height))
    else drawRect(Brush.verticalGradient(*stops, startY = seam, endY = seam + towards * reach), Offset(0f, near), Size(size.width, reach))
}

/** One player's side of the seam: the time and their game dots (best of 3), or the undo offer. */
@Composable
private fun SeamSide(match: Match, side: Side, time: String, undo: Boolean, modifier: Modifier) {
    val color = playerColors(if (side == Side.ME) match.myLegend else match.oppLegend, side).first
    Row(
        modifier.height(28.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
    ) {
        if (undo) {
            Text("−1 · UNDO", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
        } else {
            Text(time, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1,
                modifier = Modifier.semantics { contentDescription = "Game time" })
            if (match.format == Format.BO3) {
                val won = if (side == Side.ME) MatchRules.wins(match) else MatchRules.losses(match)
                Row(
                    Modifier.semantics { contentDescription = "${match.nameOf(side)} games $won" },
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    repeat(2) { i ->
                        Box(Modifier.size(10.dp).clip(CircleShape).background(if (i < won) color else Color.Transparent).border(2.dp, color, CircleShape))
                    }
                }
            }
        }
    }
}

@Composable
private fun SeamButton(icon: ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = Color.White.copy(alpha = if (enabled) 1f else 0.4f), modifier = Modifier.size(24.dp)) }
}

/** White card over the table, between games; sideways at most [wide], and scrolling if it's ever too tall. */
@Composable
private fun Overlay(wide: Dp = 640.dp, content: @Composable () -> Unit) {
    val sideways = isSideways()
    val around = if (sideways) Modifier.windowInsetsPadding(WindowInsets.displayCutout).padding(horizontal = 24.dp, vertical = 12.dp).widthIn(max = wide) else Modifier.padding(24.dp)
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable(enabled = true, onClick = {}), contentAlignment = Alignment.Center) {
        Column(
            around.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(C.Card)
                .then(if (sideways) Modifier.verticalScroll(rememberScrollState()) else Modifier).padding(if (sideways) 18.dp else 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) { content() }
    }
}

/** The parts of a card between games: under each other, or beside each other with the phone on its side. */
@Composable
private fun CardHalves(first: @Composable ColumnScope.() -> Unit, second: @Composable ColumnScope.() -> Unit) {
    if (isSideways()) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, content = first)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, content = second)
    } else Column(horizontalAlignment = Alignment.CenterHorizontally) { first(); second() }
}

@Composable
private fun FirstChooser(match: Match, onChoose: (Side) -> Unit, onRoll: () -> Unit, battlefieldSlots: @Composable () -> Unit) {
    val suggested = MatchRules.suggestedFirst(match)
    val choices: @Composable ColumnScope.() -> Unit = {
        Spacer(Modifier.height(if (isSideways()) 14.dp else 16.dp))
        BigButton("YOU" + if (suggested == Side.ME) " ★" else "", playerColors(match.myLegend, Side.ME).first, inkOn(playerColors(match.myLegend, Side.ME).first)) { onChoose(Side.ME) }
        Spacer(Modifier.height(10.dp))
        BigButton(match.nameOf(Side.OPP).uppercase() + if (suggested == Side.OPP) " ★" else "", playerColors(match.oppLegend, Side.OPP).first, inkOn(playerColors(match.oppLegend, Side.OPP).first)) { onChoose(Side.OPP) }
        Spacer(Modifier.height(10.dp))
        BigButton("ROLL", C.Solid, C.OnSolid, onClick = onRoll)
    }
    val fields = Battlefields.all.isNotEmpty()
    Overlay(if (fields) 640.dp else 380.dp) {
        Text(if (match.games.isEmpty()) "WHO GOES FIRST?" else "GAME ${match.games.size + 1} · WHO GOES FIRST?", style = Caps.copy(fontSize = 14.sp), color = C.Ink)
        if (fields) CardHalves({ battlefieldSlots() }, choices) else Column(content = choices)
    }
}

@Composable
private fun GameOverCard(match: Match, game: Game, decided: Boolean, onUndo: () -> Unit, onNext: () -> Unit, onNextGame: (Side) -> Unit, battlefieldSlots: @Composable () -> Unit) {
    val n = match.games.size
    val title = when (game.outcome) {
        Outcome.WIN -> "YOU WIN" + if (match.format == Format.BO3) " GAME $n" else ""
        Outcome.LOSS -> "${match.nameOf(Side.OPP).uppercase()} WINS" + if (match.format == Format.BO3) " GAME $n" else ""
        else -> "DRAW" + if (match.format == Format.BO3) " IN GAME $n" else ""
    }
    val score: @Composable ColumnScope.() -> Unit = {
        Text(title, fontWeight = FontWeight.Black, fontSize = 24.sp, color = C.Ink, textAlign = TextAlign.Center)
        Text(
            "${game.score(Side.ME)}–${game.score(Side.OPP)} · ${formatDuration(game.durationMs(game.endedAt ?: 0))}",
            color = C.Muted, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp),
        )
        if (match.format == Format.BO3) {
            val r = MatchRules.result(match)
            val line = if (decided) "Match ${if (r == Outcome.WIN) "won" else if (r == Outcome.LOSS) "lost" else "drawn"} ${MatchRules.scoreLine(match)}" else "Match ${MatchRules.scoreLine(match)}"
            Text(line, fontWeight = FontWeight.ExtraBold, color = C.Ink, modifier = Modifier.padding(top = 10.dp))
        }
    }
    val undo: @Composable () -> Unit = {
        TextButton(onClick = onUndo, modifier = Modifier.padding(top = 6.dp)) { Text("Undo", color = C.Muted) }
    }
    if (decided) Overlay(380.dp) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, content = score)
        Spacer(Modifier.height(18.dp))
        BigButton("SAVE MATCH", C.Solid, C.OnSolid, onClick = onNext)
        undo()
    } else Overlay {
        val sideways = isSideways()
        CardHalves({ score(); if (sideways) undo() }) {
            if (!sideways) Spacer(Modifier.height(18.dp))
            Text("Who goes first?", style = Caps, color = C.Muted)
            val suggested = MatchRules.suggestedFirst(match)
            battlefieldSlots()
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BigButton("YOU" + if (suggested == Side.ME) " ★" else "", playerColors(match.myLegend, Side.ME).first, inkOn(playerColors(match.myLegend, Side.ME).first), Modifier.weight(1f)) { onNextGame(Side.ME) }
                BigButton(match.nameOf(Side.OPP).uppercase() + if (suggested == Side.OPP) " ★" else "", playerColors(match.oppLegend, Side.OPP).first, inkOn(playerColors(match.oppLegend, Side.OPP).first), Modifier.weight(1f)) { onNextGame(Side.OPP) }
            }
        }
        if (!sideways) undo()
    }
}
