package io.github.mustypit.rifttracker.ui

import kotlin.math.roundToInt
import kotlin.math.pow
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.Transition
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.scaleIn
import androidx.compose.animation.AnimatedContent
import android.graphics.Matrix
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.geometry.Rect
import android.graphics.Bitmap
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
 * Before each game it asks who goes first; when a game ends the loser's half dims, and the winning point can be undone.
 * The halves come in from their players' edges over the screen behind, and part again when the match leaves ([table]).
 */
@Composable
fun CounterScreen(vm: MainViewModel, match: Match, table: TableMotion) {
    val roll by vm.roll.collectAsState()
    val game = match.games.lastOrNull()
    val current = MatchRules.current(match)
    val decided = MatchRules.isDecided(match)

    // The phone lies on the table for a whole game: keep the screen on.
    // Full screen while counting: hide the status and navigation bars (a swipe from the edge shows
    // them for a moment). Everything comes back when the counter closes.
    // The bars go once the halves cover the screen, and are back before they part: the screen behind never jumps.
    if (table.settled) FullScreen()
    if (table.open) KeepUpright()

    val darkness by vm.settings.darkness.collectAsState()
    var panels by remember { mutableStateOf(setOf<Side>()) }
    // Back closes what's open on the table first; with nothing open it leaves the app (the match is saved).
    OnBack(enabled = panels.isNotEmpty()) { panels = emptySet() }
    OnBack(enabled = roll != null) { vm.cancelRoll() }
    Box(Modifier.fillMaxSize()) {
        // The screen behind dims while the halves move over it.
        if (!table.settled) Box(Modifier.fillMaxSize().drawBehind { drawRect(Color.Black, alpha = 0.5f * table.dim.value) }.pointerInput(Unit) { })
        Column(Modifier.fillMaxSize()) {
            for (side in listOf(Side.OPP, Side.ME)) {
                PlayerHalf(
                    match, game, side, enabled = current != null, onPoint = { vm.addPoint(side, it) },
                    modifier = Modifier.weight(1f)
                        .graphicsLayer { translationY = (1f - table.halves.value) * size.height * if (side == Side.ME) 1f else -1f }
                        .let { if (side == Side.OPP) it.rotate(180f) else it },
                    darkness = darkness,
                    panelOpen = side in panels,
                    onPanelChange = { open -> panels = if (open) panels + side else panels - side },
                    onXp = { vm.adjustXp(side, it) },
                    onRemovePoint = { vm.removePointAt(side, it) },
                    onSave = if (side == Side.ME && decided) ({ vm.finishMatch() }) else null,
                )
            }
        }
        // Dice: each player's die is thrown in from their edge and rolls to a stop; higher goes first
        // (ties are thrown again). A tap after they settle fades back to the board and starts the game.
        // Drawn under the middle bar, which stays lit and usable.
        var lastRoll by remember { mutableStateOf<Dice.Roll?>(null) }
        if (roll != null) lastRoll = roll
        // Everything over the halves appears once they've met, and goes before they part.
        val centre = Modifier.graphicsLayer { alpha = table.seam.value }
        AnimatedVisibility(
            visible = roll != null, modifier = centre, enter = fadeIn(tween(180)), exit = fadeOut(tween(380)),
        ) {
            Box(Modifier.drawWithContent { drawContent(); seamShade(center.y, -1); seamShade(center.y, 1) }) {
                lastRoll?.let { DiceOverlay(match, it, onDone = vm::finishRoll) }
            }
        }
        MiddleSeam(vm, match, game, centre.align(Alignment.Center))
        // Battlefields for the next game, picked on the card before it starts (optional).
        val pending by vm.pendingBattlefields.collectAsState()
        var picking by remember { mutableStateOf<Side?>(null) }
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
                        ) { Text("…", color = C.Muted, fontWeight = FontWeight.Bold) }
                    }
                } else BattlefieldSlot("Your battlefield", pending[Side.ME], onClick = { picking = Side.ME })
                Spacer(Modifier.height(8.dp))
                BattlefieldSlot("Their battlefield", pending[Side.OPP], onClick = { picking = Side.OPP })
            }
        }
        val card = when {
            current != null || decided -> TableCard.None
            game != null && game.isOver -> TableCard.Between
            roll != null -> TableCard.None
            else -> TableCard.First
        }
        // The cards fade in and out (after a win, once the last point has landed); one that's leaving takes no more taps.
        AnimatedContent(
            card to match, centre.fillMaxSize(), contentKey = { it.first }, label = "table card",
            transitionSpec = {
                val wait = if (targetState.first == TableCard.Between) WIN_PAUSE_MS else 0
                (fadeIn(tween(220, wait)) + scaleIn(tween(260, wait, MotionEase), initialScale = 0.96f)) togetherWith fadeOut(tween(160)) using null
            },
        ) { (kind, m) ->
            val last = m.games.lastOrNull()
            Box(Modifier.fillMaxSize()) {
                when (kind) {
                    TableCard.None -> {}
                    TableCard.First -> FirstChooser(m, onChoose = vm::chooseFirst, onRoll = vm::startRoll, battlefieldSlots)
                    TableCard.Between -> if (last != null) GameOverCard(m, last, onUndo = vm::undo, onNextGame = { vm.chooseFirst(it) }, battlefieldSlots)
                }
                if (kind != card) Box(Modifier.matchParentSize().pointerInput(Unit) { })
            }
        }
        if (!table.settled) Box(Modifier.fillMaxSize().pointerInput(Unit) { })
        Sheet(picking) { side ->
            val history by vm.history.collectAsState()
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

/** What asks something in the middle of the table: who goes first, or that between two games. */
private enum class TableCard { None, First, Between }

/** After the winning point: it lands and the score rolls before the table changes. */
private const val WIN_PAUSE_MS = 520

/**
 * How the table arrives over the screen behind and leaves again: both [halves] slide in from their players' edges and meet
 * (0..1), then the [seam] with its controls snaps in; leaving, the seam goes first. [open] = a match is being counted,
 * [settled] = nothing is moving and the halves cover everything.
 */
class TableMotion(val open: Boolean, val settled: Boolean, val halves: State<Float>, val seam: State<Float>, val dim: State<Float>)

@Composable
fun rememberTableMotion(t: Transition<Boolean>): TableMotion {
    val halves = t.animateFloat({ if (targetState) tween(460, easing = MotionEase) else tween(320, 40, CubicBezierEasing(0.5f, 0f, 0.6f, 1f)) }, "halves") { if (it) 1f else 0f }
    val seam = t.animateFloat({ if (targetState) tween(110, 370, LinearEasing) else tween(90, easing = LinearEasing) }, "seam") { if (it) 1f else 0f }
    val dim = t.animateFloat({ tween(260, easing = LinearEasing) }, "dim") { if (it) 1f else 0f }
    return TableMotion(t.targetState, t.currentState && t.targetState, halves, seam, dim)
}

/** The halves meet in the middle; undo, time and menu sit right on the seam. */
private val MIDDLE_BAR_HEIGHT = 0.dp

// Dice for who goes first: a d20 each, thrown together; after a tie, a pause and the next throw.
private const val DIE_RADIUS = 48f // dp, circumradius
private const val TIE_PAUSE = 800f // ms
private const val WIN_FADE = 450f // ms
private const val SPARKLE_TIME = 8000f // ms of twinkling after the dice settle (then it holds still)

@Composable
private fun DiceOverlay(match: Match, roll: Dice.Roll, onDone: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth.value
        val halfH = (maxHeight.value - MIDDLE_BAR_HEIGHT.value) / 2f
        // One throw per die per round, from the roll's own seed (the numbers were drawn before this).
        val throws = remember(roll, w, halfH) {
            roll.throws.mapIndexed { i, (me, opp) ->
                D20.simulate(kotlin.random.Random(roll.seed + i * 2), w, halfH, DIE_RADIUS, me) to
                    D20.simulate(kotlin.random.Random(roll.seed + i * 2 + 1), w, halfH, DIE_RADIUS, opp)
            }
        }
        val starts = remember(throws) { throws.runningFold(0f) { acc, (a, b) -> acc + maxOf(a.durationMs, b.durationMs) + TIE_PAUSE }.dropLast(1) }
        val end = starts.last() + maxOf(throws.last().first.durationMs, throws.last().second.durationMs)
        val t = remember(roll) { Animatable(0f) }
        LaunchedEffect(roll) { t.animateTo(end + SPARKLE_TIME, tween((end + SPARKLE_TIME).toInt(), easing = LinearEasing)) }
        val ms = t.value
        val settled = ms >= end
        val i = starts.indexOfLast { it <= ms }.coerceAtLeast(0)
        val local = ms - starts[i]
        val emph = if (settled) FastOutSlowInEasing.transform(((ms - end) / WIN_FADE).coerceIn(0f, 1f)) else 0f
        Column(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))
                .clickable(enabled = settled, indication = null, interactionSource = remember { MutableInteractionSource() }, onClick = onDone)
                .semantics { contentDescription = if (settled) "Start game" else "Rolling" },
        ) {
            for (side in listOf(Side.OPP, Side.ME)) {
                val track = if (side == Side.ME) throws[i].first else throws[i].second
                val win = settled && roll.winner == side
                val (c1, c2) = playerColors(if (side == Side.ME) match.myLegend else match.oppLegend, side)
                Box(Modifier.weight(1f).fillMaxWidth().clipToBounds().let { if (side == Side.OPP) it.rotate(180f) else it }) {
                    // Once rolled: the winner's half lights up in their colours, with stars.
                    if (win) {
                        val l1 = lerp(c1, Color.White, 0.35f)
                        val l2 = lerp(c2, Color.White, 0.35f)
                        Box(Modifier.matchParentSize().graphicsLayer { alpha = emph }.background(Brush.linearGradient(listOf(l1, l2))))
                        Box(Modifier.matchParentSize().graphicsLayer { alpha = emph }.background(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.6f), Color.Transparent))))
                        Sparkles(roll, ms - end, listOf(Color.White, l1, l2, Color.White), Modifier.matchParentSize().graphicsLayer { alpha = emph })
                    }
                    Canvas(
                        Modifier.matchParentSize().semantics { contentDescription = if (settled) "${match.nameOf(side)} rolled ${roll.of(side)}" else "die" },
                    ) {
                        drawD20(track.at(local), DIE_RADIUS, c1, c2, alpha = if (settled && !win) 1f - 0.5f * emph else 1f,
                            scale = if (win) 1f + 0.15f * emph else 1f)
                    }
                }
                if (side == Side.OPP) Spacer(Modifier.height(MIDDLE_BAR_HEIGHT))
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
    darkness: Float, panelOpen: Boolean, onPanelChange: (Boolean) -> Unit, onXp: (Int) -> Unit, onRemovePoint: (Int) -> Unit, onSave: (() -> Unit)?,
) {
    val score = game?.score(side) ?: 0
    val legendName = if (side == Side.ME) match.myLegend else match.oppLegend
    val context = LocalContext.current
    val art = remember(legendName, LocalCardData.current) { Legends.byName(legendName)?.let { LegendArt.get(context, it.id) } }
    val (c1, c2) = playerColors(legendName, side)
    var half by remember { mutableStateOf<LayoutCoordinates?>(null) }
    // A finished game puts the point buttons away; undoing the last point brings them back.
    val over = game?.isOver == true
    val lost = over && game?.outcome == (if (side == Side.ME) Outcome.LOSS else Outcome.WIN)
    val shade by animateFloatAsState(if (lost) 0.62f else 0f, tween(320, if (lost) WIN_PAUSE_MS else 0), label = "loser dims")
    val glasses = listOf(RiftIcons.Conquer to PointKind.CONQUER, RiftIcons.Hold to PointKind.HOLD, RiftIcons.Ability to PointKind.ABILITY).mapIndexed { i, (icon, kind) ->
        val source = remember { MutableInteractionSource() }
        PointGlass(
            icon, kind, listOf("Conquer", "Hold", "Ability")[i], source, squish(source),
            gone = animateFloatAsState(if (over) 1f else 0f, if (over) tween(180, WIN_PAUSE_MS + i * 25) else tween(220, i * 30, MotionEase), label = "button away"),
            centre = remember { mutableStateOf<Offset?>(null) },
        )
    }
    val placed = { g: PointGlass -> Modifier.onGloballyPositioned { b -> half?.takeIf { it.isAttached }?.let { g.centre.value = it.localPositionOf(b, Offset(b.size.width / 2f, b.size.width / 2f)) } } }
    Box(modifier.fillMaxWidth().background(C.Stage).clipToBounds().onGloballyPositioned { half = it }) {
        if (art != null) {
            Image(art, null, contentScale = ContentScale.Crop, alignment = BiasAlignment(0f, -0.4f), modifier = Modifier.matchParentSize())
            // The same art, blurred, showing only where the buttons are: nothing busy behind their icons.
            val soft = remember(art) { softened(art) }
            Canvas(Modifier.matchParentSize()) {
                // Laid over the art exactly as the picture above is cropped.
                val zoom = maxOf(size.width / soft.width, size.height / soft.height)
                val w = soft.width * zoom; val h = soft.height * zoom
                val at = IntOffset(((size.width - w) / 2).roundToInt(), ((size.height - h) * 0.3f).roundToInt())
                glasses.forEach { g ->
                    val c = g.centre.value ?: return@forEach
                    val away = g.gone.value
                    if (away >= 1f) return@forEach
                    val r = (POINT_BUTTON_SIZE.toPx() / 2 - 1.dp.toPx()) * g.scale.value
                    clipPath(Path().apply { addOval(Rect(c + Offset(0f, away * BUTTON_DROP.toPx()), r)) }) {
                        drawImage(soft, dstOffset = at, dstSize = IntSize(w.roundToInt(), h.roundToInt()), alpha = 1f - away, filterQuality = FilterQuality.Medium)
                    }
                }
            }
        } else {
            Box(Modifier.matchParentSize().background(Brush.linearGradient(listOf(c1.copy(alpha = 0.6f), c2.copy(alpha = 0.6f)))))
        }
        // The veil: darkest behind the score, lighter towards the edges so the art shows (Settings).
        Box(Modifier.matchParentSize().legendVeil(darkness).drawBehind { seamShade(0f, 1); labelShade() })
        // Top (the inner edge, by the middle bar) leaves room for the panel handle; the bottom (the
        // outer edge) keeps the buttons well clear of the phone's home bar, or the camera on the
        // opponent's side (owner: taps near the camera kept missing).
        Column(Modifier.fillMaxSize().padding(top = 36.dp, bottom = BUTTON_EDGE_MARGIN), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
            Spacer(Modifier.height(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                glasses.forEach { g -> PointButton(g, "${match.nameOf(side)} ${g.label}", c1, enabled, waiting = game == null, placed(g)) { onPoint(g.kind) } }
            }
        }
        // The score, centred SCORE_CENTRE of the way down from the inner edge (owner's layout). On a
        // short screen it moves up and shrinks just enough to end above the point buttons.
        // Tapping it takes one point off (the undo arrow puts it back).
        // It rolls like a wheel: up when scoring, down when a point comes off.
        BoxWithConstraints(Modifier.matchParentSize()) {
            val density = LocalDensity.current
            val fit = scoreFit(maxHeight, with(density) { SCORE_SIZE.toDp() })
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
                        fontSize = fontSize, fontWeight = FontWeight.ExtraBold, color = Color.White, letterSpacing = (-6).sp,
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
            Modifier.align(Alignment.TopEnd).padding(top = 22.dp, bottom = BUTTON_EDGE_MARGIN + 130.dp, end = 17.dp),
            name = match.nameOf(side), enabled = enabled, onRemove = onRemovePoint,
        )
        // XP at a glance when the panel is closed.
        val xp = game?.xpOf(side) ?: 0
        var lastXp by remember { mutableIntStateOf(xp) }
        if (xp > 0) lastXp = xp
        AnimatedVisibility(xp > 0 && !panelOpen, Modifier.align(Alignment.TopStart), enter = fadeIn(tween(160)), exit = fadeOut(tween(120))) {
            Text(
                "XP $lastXp", style = Label, color = Color.White,
                modifier = Modifier.padding(start = 16.dp, top = 38.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.5f))
                    .padding(horizontal = 10.dp, vertical = 5.dp).semantics { contentDescription = "${match.nameOf(side)} XP $lastXp" },
            )
        }
        // The game is lost: the whole half steps back.
        if (shade > 0f) Box(Modifier.matchParentSize().drawBehind { drawRect(Color.Black, alpha = shade) })
        // The match is decided: saving it takes the point buttons' place.
        var save by remember { mutableStateOf(onSave) }
        if (onSave != null) save = onSave
        AnimatedVisibility(
            onSave != null, Modifier.align(Alignment.BottomCenter).padding(bottom = BUTTON_EDGE_MARGIN + 28.dp),
            enter = fadeIn(tween(200, WIN_PAUSE_MS + 160)) + slideInVertically(tween(300, WIN_PAUSE_MS + 160, MotionEase)) { it / 3 },
            exit = fadeOut(tween(140)) + slideOutVertically(tween(140)) { it / 4 },
        ) { BigButton("Save match", Color.White, C.Black, Modifier.padding(horizontal = 48.dp)) { if (onSave != null) save?.invoke() } }
        PullDownPanel(
            open = panelOpen, onOpenChange = onPanelChange, color = c1, name = match.nameOf(side),
            modifier = Modifier.align(Alignment.TopCenter),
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
internal fun scoreFit(halfHeight: Dp, size: Dp): ScoreFit {
    val top = 30.dp                                                        // below the panel handle
    val bottom = halfHeight - (BUTTON_EDGE_MARGIN + POINT_BUTTON_SIZE + 34.dp) // above the buttons and their labels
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

/**
 * The hidden panel of a half, Lotus-style: a handle at the half's inner edge, right by the middle
 * bar. Drag from the centre of the screen towards your edge (or tap the handle) to open it; it
 * slides out from the centre. Drag back towards the centre, or tap the handle, to close.
 * Holds extra counters (XP for now). Directions are in the half's own frame, so the opponent's
 * upside-down half works the same way for them.
 */
@Composable
private fun PullDownPanel(open: Boolean, onOpenChange: (Boolean) -> Unit, color: Color, name: String, modifier: Modifier, content: @Composable () -> Unit) {
    val drag = Modifier.draggable(
        orientation = Orientation.Vertical,
        state = rememberDraggableState { },
        onDragStopped = { velocity -> if (velocity > 50f) onOpenChange(true) else if (velocity < -50f) onOpenChange(false) },
    )
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedVisibility(open, enter = expandVertically(expandFrom = Alignment.Top), exit = shrinkVertically(shrinkTowards = Alignment.Top)) {
            Column(
                Modifier.fillMaxWidth().then(drag).background(Color(0xF2141414))
                    .padding(start = 20.dp, end = 20.dp, top = 40.dp, bottom = 6.dp),
            ) { content() }
        }
        // The handle: a wide strip so it's easy to grab, with a pill showing where to pull.
        Box(
            Modifier.fillMaxWidth().height(34.dp).then(drag)
                .clickable(onClickLabel = if (open) "close" else "open") { onOpenChange(!open) }
                .semantics { contentDescription = if (open) "Hide $name extras" else "Show $name extras" },
            // At the half's left, clear of the time and buttons in the middle.
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                Modifier.padding(start = 16.dp).size(width = 40.dp, height = 6.dp).clip(RoundedCornerShape(3.dp))
                    .background(if (open) color else Color.White.copy(alpha = 0.65f)),
            )
        }
    }
}

/** A labelled counter with − and + buttons. */
@Composable
private fun CounterRow(label: String, value: Int, description: String, enabled: Boolean, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = Label.copy(fontSize = 15.sp), color = Color.White, modifier = Modifier.weight(1f))
        RoundStep("−", "$description minus", enabled && value > 0) { onChange(-1) }
        Text(
            "$value", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 34.sp, textAlign = TextAlign.Center,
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
    ) { Text(text, color = Color.White.copy(alpha = if (enabled) 1f else 0.4f), fontWeight = FontWeight.Bold, fontSize = 24.sp) }
}

/**
 * A round button (owner's pick "C", Dec 2026): dark glass over the art blurred behind it, a ring in the player's colour
 * and the icon in a brighter tint of it, so the icon reads on any picture.
 */
@Composable
private fun PointButton(g: PointGlass, description: String, color: Color, enabled: Boolean, waiting: Boolean, place: Modifier, onClick: () -> Unit) {
    // Before a game starts the buttons wait, dimmed; after it they leave as they are.
    val lit by animateFloatAsState(if (waiting) 0.45f else 1f, tween(160), label = "button lit")
    val away = Modifier.graphicsLayer { alpha = 1f - g.gone.value; translationY = g.gone.value * BUTTON_DROP.toPx() }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            place.size(POINT_BUTTON_SIZE).then(away).graphicsLayer { scaleX = g.scale.value; scaleY = g.scale.value }.clip(CircleShape).background(Color(0x8F0C0C0E))
                .border(3.dp, color.copy(alpha = lit), CircleShape)
                .clickable(interactionSource = g.source, indication = ripple(color = color), enabled = enabled, onClick = onClick)
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) { Icon(g.icon, null, tint = lerp(color, Color.White, 0.45f).copy(alpha = lit), modifier = Modifier.size(43.dp)) }
        // What the button scores, under it.
        Text(
            g.label, color = Color.White.copy(alpha = lit), fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 16.sp,
            modifier = Modifier.padding(top = 7.dp).then(away).clearAndSetSemantics { },
        )
    }
}

/** How far the point buttons sink as they fade away after a game. */
private val BUTTON_DROP = 14.dp

/** A point button and what the blurred art under it has to follow: where it is, how pressed ([scale]) and how far [gone]. */
private class PointGlass(
    val icon: ImageVector, val kind: PointKind, val label: String, val source: MutableInteractionSource,
    val scale: State<Float>, val gone: State<Float>, val centre: MutableState<Offset?>,
)

/** Darkens the outer edge behind the buttons' labels, gone a little way up the buttons. */
private fun DrawScope.labelShade() {
    val solid = BUTTON_EDGE_MARGIN.toPx(); val reach = 72.dp.toPx(); val top = size.height - solid - reach
    val stops = Array(17) { i -> val t = i / 16f; t to Color.Black.copy(alpha = 0.78f * t * t * t * (t * (6 * t - 15) + 10)) }
    drawRect(Brush.verticalGradient(*stops, startY = top, endY = top + reach), topLeft = Offset(0f, top), size = Size(size.width, solid + reach))
}

/** The art about 7 dp blurred: made small, then smoothed three times each way (the phone's own blur needs Android 12). */
private fun softened(art: ImageBitmap): ImageBitmap {
    val w = 160; val h = (w * art.height / art.width).coerceAtLeast(1)
    val small = Bitmap.createScaledBitmap(art.asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false), w, h, true)
    var from = IntArray(w * h).also { small.getPixels(it, 0, w, 0, 0, w, h) }
    fun pass(n: Int, lines: Int, step: Int, line: Int) {
        val to = IntArray(from.size)
        for (l in 0 until lines) for (i in 0 until n) {
            var r = 0; var g = 0; var b = 0
            for (k in -2..2) { val p = from[l * line + (i + k).coerceIn(0, n - 1) * step]; r += p shr 16 and 255; g += p shr 8 and 255; b += p and 255 }
            to[l * line + i * step] = (255 shl 24) or (r / 5 shl 16) or (g / 5 shl 8) or b / 5
        }
        from = to
    }
    repeat(3) { pass(w, h, 1, w); pass(h, w, w, 1) }
    return Bitmap.createBitmap(from, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** How long the burst ring around a newly scored point lasts. */
private const val POP_RING_MS = 420

/**
 * The progress track down the outer edge (design "C"): a slim glowing bar that fills smoothly from
 * the bottom in the legend's two domain colours, with each point's icon floating beside it at its
 * place on the bar. Tapping an icon takes that point off (the undo arrow puts it back).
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
                Modifier.align(Alignment.BottomEnd).padding(end = 3.dp).size(width = 16.dp, height = h * fill)
                    .clip(RoundedCornerShape(8.dp)).background(Brush.verticalGradient(listOf(c2, c1))),
            )
        }
        // The points: an icon beside the bar at each point's place, oldest at the bottom. A point
        // scored while the track is on screen pops in (icons already there when it opens don't); one taken off shrinks away.
        val track = remember { TrackPoints(kinds) }
        track.update(kinds)
        track.points.forEach { p ->
            val icon = when (p.kind) { PointKind.CONQUER -> RiftIcons.Conquer; PointKind.HOLD -> RiftIcons.Hold; else -> RiftIcons.Ability }
            key(p) {
                val at by animateFloatAsState(p.at.toFloat(), tween(300, easing = MotionEase), label = "point place")
                val pop = remember { Animatable(if (p.scored) 0f else 1f) }
                val ring = remember { Animatable(if (p.scored) 0f else 1f) }
                LaunchedEffect(p.leaving) {
                    if (p.leaving) {
                        pop.animateTo(0f, tween(160))
                        track.points.remove(p)
                    } else if (pop.value < 1f) {
                        launch { ring.animateTo(1f, tween(POP_RING_MS)) }
                        pop.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 520f))
                    }
                }
                Box(Modifier.offset(y = h * (1f - (at + 0.5f) / n) - 13.dp).align(Alignment.TopStart).padding(start = 2.dp).size(26.dp), contentAlignment = Alignment.Center) {
                    // A ring that bursts outward and fades as the icon lands.
                    if (ring.value < 1f && !p.leaving) {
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
                            .then(
                                if (p.leaving) Modifier
                                else Modifier.clickable(enabled = enabled, onClickLabel = "remove this point") { onRemove(p.at) }.semantics { contentDescription = "$name point ${p.at + 1}" },
                            ),
                        contentAlignment = Alignment.Center,
                    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(14.dp)) }
                }
            }
        }
    }
}

/** One icon on the side track: its place [at] (0 = the oldest point), and whether it was [scored] while the track was on screen. */
private class TrackPoint(val kind: PointKind, at: Int, val scored: Boolean) {
    var at by mutableIntStateOf(at)
    var leaving by mutableStateOf(false)
}

/** The side track's icons as points come and go: the ones that stay keep theirs, also when one below them is taken off. */
private class TrackPoints(kinds: List<PointKind>) {
    val points = mutableStateListOf<TrackPoint>().apply { kinds.forEachIndexed { i, k -> add(TrackPoint(k, i, scored = false)) } }
    private var shown = kinds

    fun update(kinds: List<PointKind>) {
        if (kinds == shown) return
        val same = shown.zip(kinds).takeWhile { (a, b) -> a == b }.size
        val tail = shown.drop(same).reversed().zip(kinds.drop(same).reversed()).takeWhile { (a, b) -> a == b }.size
        val staying = points.filter { !it.leaving }
        staying.forEach { p ->
            if (p.at >= shown.size - tail) p.at += kinds.size - shown.size
            else if (p.at >= same) p.leaving = true
        }
        for (i in same until kinds.size - tail) points += TrackPoint(kinds[i], i, scored = true)
        shown = kinds
    }
}

/**
 * The middle of the table (owner's pick "A"): no box, just a thin line on the seam with each player's
 * time and game dots (best of 3) facing them, undo and the match menu as bare icons beside it.
 */
@Composable
private fun MiddleSeam(vm: MainViewModel, match: Match, game: Game?, modifier: Modifier) {
    var menu by remember { mutableStateOf(false) }
    var confirmAbandon by remember { mutableStateOf(false) }
    // Ticks once a second while a game runs.
    var now by remember { mutableLongStateOf(AppGraph.clock()) }
    val running = game != null && !game.isOver
    LaunchedEffect(running, game?.startedAt) {
        now = AppGraph.clock()
        while (running) { delay(1000); now = AppGraph.clock() }
    }
    val tick = maxOf(now, AppGraph.clock())
    val time = formatDuration(game?.durationMs(tick) ?: 0)
    Box(modifier, contentAlignment = Alignment.Center) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            UndoButton(enabled = game != null, onClick = vm::undo)
            Box(Modifier.width(116.dp), contentAlignment = Alignment.Center) {
                Column {
                    for (side in listOf(Side.OPP, Side.ME)) {
                        SeamSide(match, side, time, Modifier.let { if (side == Side.OPP) it.rotate(180f).clearAndSetSemantics { } else it })
                    }
                }
                Box(Modifier.size(width = 105.dp, height = 1.5.dp).background(Color.White.copy(alpha = 0.4f)))
            }
            Box {
                SeamButton("Match options", enabled = true, onClick = { menu = true }) { Icon(Icons.Default.MoreVert, null, tint = Color.White, modifier = Modifier.size(24.dp)) }
                if (menu) MatchMenu(
                    running = running,
                    onDismiss = { menu = false },
                    onDraw = { menu = false; vm.drawGame() },
                    onAbandon = { menu = false; confirmAbandon = true },
                    onSettings = { menu = false; vm.push(Screen.Settings) },
                )
            }
        }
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
private fun MatchMenu(running: Boolean, onDismiss: () -> Unit, onDraw: () -> Unit, onAbandon: () -> Unit, onSettings: () -> Unit) {
    DarkMenu(onDismiss) {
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
        BigButton("Save match", C.Solid, C.OnSolid, onClick = onSave)
        BigButton("Discard", C.outcomeBadge(Outcome.LOSS), Color.White, onClick = onDiscard)
    }
}

/**
 * Darkens the inner edge of a half, from [seam] in the direction [towards] (1 down, -1 up), so the
 * time and buttons read on any art and on the lit half after a dice roll.
 */
private fun DrawScope.seamShade(seam: Float, towards: Int) {
    fun dark(alpha: Float) = Color.Black.copy(alpha = alpha)
    val reach = 52.dp.toPx()
    drawRect(
        Brush.verticalGradient(
            0f to dark(0.7f), 0.42f to dark(0.7f), 0.6f to dark(0.45f), 0.8f to dark(0.12f), 1f to dark(0f),
            startY = seam, endY = seam + towards * reach,
        ),
        topLeft = Offset(0f, if (towards > 0) seam else seam - reach), size = Size(size.width, reach),
    )
}

/** One player's side of the seam: the time and their game dots (best of 3). */
@Composable
private fun SeamSide(match: Match, side: Side, time: String, modifier: Modifier) {
    val color = playerColors(if (side == Side.ME) match.myLegend else match.oppLegend, side).first
    Row(
        modifier.fillMaxWidth().height(28.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
    ) {
        Text(time, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1,
            modifier = Modifier.semantics { contentDescription = "Game time" })
        if (match.format == Format.BO3) {
            val won = if (side == Side.ME) MatchRules.wins(match) else MatchRules.losses(match)
            Row(
                Modifier.semantics { contentDescription = "${match.nameOf(side)} games $won" },
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                repeat(2) { i ->
                    val fill by animateFloatAsState(if (i < won) 1f else 0f, tween(200), label = "game dot")
                    Box(Modifier.size(10.dp).clip(CircleShape).background(color.copy(alpha = fill)).border(2.dp, color, CircleShape))
                }
            }
        }
    }
}

@Composable
private fun SeamButton(description: String, enabled: Boolean, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { icon() }
}

/**
 * Undo. Tapped, the arrow follows itself (owner): it runs from its tail round the bend, a little past its place, and back.
 */
@Composable
private fun UndoButton(enabled: Boolean, onClick: () -> Unit) {
    val run = remember { Animatable(UNDO_RUN_MS) }
    val scope = rememberCoroutineScope()
    val lit by animateFloatAsState(if (enabled) 1f else 0.4f, tween(160), label = "undo lit")
    SeamButton("Undo", enabled, onClick = { onClick(); scope.launch { run.snapTo(0f); run.animateTo(UNDO_RUN_MS, tween(UNDO_RUN_MS.toInt(), easing = LinearEasing)) } }) {
        Canvas(Modifier.size(24.dp)) { undoArrow(run.value, Color.White.copy(alpha = lit)) }
    }
}

private const val UNDO_AHEAD_MS = 400f
private const val UNDO_RUN_MS = 600f

/** The undo arrow [t] ms after a tap (drawn on a 24-unit grid): there the whole time at [UNDO_RUN_MS]. */
private fun DrawScope.undoArrow(t: Float, color: Color) = scale(size.width / 24f, Offset.Zero) {
    val pen = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    // From the tail to the tip and on past it, the way the arrow points.
    val line = Path().apply { moveTo(11f, 20f); lineTo(14f, 20f); arcTo(Rect(Offset(14.5f, 14.5f), 5.5f), 90f, -180f, false); lineTo(-2f, 9f) }
    val measure = PathMeasure().apply { setPath(line, false) }
    val rest = measure.length - 6f
    val ahead = 3.5f
    fun inOut(x: Float) = if (x < 0.5f) 2 * x * x else 1 - (1 - x) * (1 - x) * 2
    fun arrow(from: Float, tip: Float, head: Float, color: Color) {
        drawPath(Path().also { measure.getSegment(from, maxOf(tip, from + 0.01f), it, true) }, color, style = pen)
        val p = measure.getPosition(tip)
        val back = measure.getPosition(maxOf(0f, tip - 0.6f))
        val angle = Math.toDegrees(kotlin.math.atan2((p.y - back.y).toDouble(), (p.x - back.x).toDouble())).toFloat() + 180f
        withTransform({ translate(p.x, p.y); rotate(angle, Offset.Zero); scale(head, head, Offset.Zero) }) {
            drawPath(Path().apply { moveTo(4f, -4f); lineTo(0f, 0f); lineTo(4f, 4f) }, color, style = pen)
        }
    }
    if (t >= UNDO_RUN_MS) return@scale arrow(0f, rest, 1f, color)
    // The arrow that was there slips away as the new one sets off.
    val old = t / 90f
    if (old < 1f) translate(left = -2f * old) { arrow(0f, rest, 1f, color.copy(alpha = color.alpha * (1f - old))) }
    val out = (t / UNDO_AHEAD_MS).coerceAtMost(1f)
    val home = ((t - UNDO_AHEAD_MS) / (UNDO_RUN_MS - UNDO_AHEAD_MS)).coerceAtLeast(0f)
    val tip = if (home > 0f) rest + ahead * (1f - inOut(home)) else (rest + ahead) * inOut(out.pow(0.85f))
    // Past its place the tail comes along, so the arrow keeps its length.
    arrow(maxOf(0f, tip - rest), tip, 0.4f + 0.6f * (out * 3f).coerceAtMost(1f), color)
}

/** White card over the table, between games. */
@Composable
private fun Overlay(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable(enabled = true, onClick = {}), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(24.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(C.Card).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) { content() }
    }
}

@Composable
private fun FirstChooser(match: Match, onChoose: (Side) -> Unit, onRoll: () -> Unit, battlefieldSlots: @Composable () -> Unit) {
    val suggested = MatchRules.suggestedFirst(match)
    Overlay {
        Text(if (match.games.isEmpty()) "Who goes first?" else "Game ${match.games.size + 1} · Who goes first?", style = Label.copy(fontSize = 14.sp), color = C.Ink)
        battlefieldSlots()
        Spacer(Modifier.height(16.dp))
        BigButton("You" + if (suggested == Side.ME) " ★" else "", playerColors(match.myLegend, Side.ME).first, inkOn(playerColors(match.myLegend, Side.ME).first)) { onChoose(Side.ME) }
        Spacer(Modifier.height(10.dp))
        BigButton(match.nameOf(Side.OPP) + if (suggested == Side.OPP) " ★" else "", playerColors(match.oppLegend, Side.OPP).first, inkOn(playerColors(match.oppLegend, Side.OPP).first)) { onChoose(Side.OPP) }
        Spacer(Modifier.height(10.dp))
        BigButton("Roll", C.Solid, C.OnSolid, onClick = onRoll)
    }
}

/** Between two games of a best of 3: the result so far, and who goes first in the next. */
@Composable
private fun GameOverCard(match: Match, game: Game, onUndo: () -> Unit, onNextGame: (Side) -> Unit, battlefieldSlots: @Composable () -> Unit) {
    val n = match.games.size
    val title = when (game.outcome) {
        Outcome.WIN -> "You win game $n"
        Outcome.LOSS -> "${match.nameOf(Side.OPP)} wins game $n"
        else -> "Draw in game $n"
    }
    val suggested = MatchRules.suggestedFirst(match)
    Overlay {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 24.sp, color = C.Ink, textAlign = TextAlign.Center)
        Text(
            "${game.score(Side.ME)}–${game.score(Side.OPP)} · ${formatDuration(game.durationMs(game.endedAt ?: 0))}",
            color = C.Muted, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp),
        )
        Text("Match ${MatchRules.scoreLine(match)}", fontWeight = FontWeight.SemiBold, color = C.Ink, modifier = Modifier.padding(top = 10.dp))
        Spacer(Modifier.height(18.dp))
        Text("Who goes first?", style = Label, color = C.Muted)
        battlefieldSlots()
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BigButton("You" + if (suggested == Side.ME) " ★" else "", playerColors(match.myLegend, Side.ME).first, inkOn(playerColors(match.myLegend, Side.ME).first), Modifier.weight(1f)) { onNextGame(Side.ME) }
            BigButton(match.nameOf(Side.OPP) + if (suggested == Side.OPP) " ★" else "", playerColors(match.oppLegend, Side.OPP).first, inkOn(playerColors(match.oppLegend, Side.OPP).first), Modifier.weight(1f)) { onNextGame(Side.OPP) }
        }
        TextButton(onClick = onUndo, modifier = Modifier.padding(top = 6.dp)) { Text("Undo", color = C.Muted) }
    }
}
