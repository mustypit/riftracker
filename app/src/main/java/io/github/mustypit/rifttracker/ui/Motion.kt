package io.github.mustypit.rifttracker.ui

import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.Box
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.State
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset

/** The app's motion, in one place. Durations are short: the app is used mid-game. */
object Motion {
    const val ROLL_MS = 260
    const val SCREEN_MS = 340
    const val SCREEN_BACK_MS = 300
    const val TAB_MS = 280
    /** Cards and rows gliding to a new place. */
    const val GLIDE_MS = 320
    const val COUNT_UP_MS = 700
    /** Per row of the score chart as it draws in, top to bottom. */
    const val CHART_ROW_MS = 45
}

/** Shrinks a little while pressed and springs back: pass the clickable's [source]. */
fun Modifier.squishWhenPressed(source: MutableInteractionSource, pressedScale: Float = 0.88f) = composed {
    val scale by squish(source, pressedScale)
    graphicsLayer { scaleX = scale; scaleY = scale }
}

/** The size that goes with [squishWhenPressed], for something drawn elsewhere that has to follow it. */
@Composable
fun squish(source: MutableInteractionSource, pressedScale: Float = 0.88f): State<Float> {
    val pressed by source.collectIsPressedAsState()
    return animateFloatAsState(
        if (pressed) pressedScale else 1f,
        spring(dampingRatio = 0.45f, stiffness = if (pressed) 1400f else 600f),
        label = "squish",
    )
}

/**
 * A number on a wheel: going up, the old number rolls down and out while the new one comes in from
 * the top; going down, the reverse. Clipped to its own box, like a window onto the wheel.
 */
@Composable
fun RollingNumber(value: Int, modifier: Modifier = Modifier, content: @Composable (Int) -> Unit) {
    AnimatedContent(
        targetState = value,
        modifier = modifier,
        contentAlignment = Alignment.Center,
        transitionSpec = { rollTransition(up = targetState > initialState) },
        label = "rolling number",
    ) { content(it) }
}

/** A line of text that rolls to its new words, standing on its left edge. */
@Composable
fun RollingLine(text: String, modifier: Modifier = Modifier, content: @Composable (String) -> Unit) {
    AnimatedContent(
        targetState = text, modifier = modifier, contentAlignment = Alignment.CenterStart,
        transitionSpec = { rollTransition(up = true) }, label = "rolling text",
    ) { content(it) }
}

private fun rollTransition(up: Boolean): ContentTransform {
    val spec = tween<IntOffset>(Motion.ROLL_MS, easing = FastOutSlowInEasing)
    val enter = slideInVertically(spec) { h -> if (up) -h else h } + fadeIn(tween(Motion.ROLL_MS / 2))
    val exit = slideOutVertically(spec) { h -> if (up) h else -h } + fadeOut(tween(Motion.ROLL_MS))
    return ContentTransform(enter, exit, sizeTransform = SizeTransform(clip = true))
}

/**
 * Screens: a deeper screen slides in on top from the right while the one behind eases back and dims;
 * going back reverses it. Switching tabs moves a little ([tabStep] px) towards the new tab ([tabs] > 0: to the right).
 */
fun screenTransition(fromDepth: Int, toDepth: Int, tabs: Int, tabStep: Int): ContentTransform {
    val deeper = toDepth > fromDepth
    val ms = if (deeper) Motion.SCREEN_MS else Motion.SCREEN_BACK_MS
    val slide = tween<IntOffset>(ms, easing = MotionEase)
    val dim = tween<Float>(ms)
    return when {
        deeper -> slideInHorizontally(slide) { it } togetherWith (slideOutHorizontally(slide) { -it * 22 / 100 } + fadeOut(dim, targetAlpha = 0.6f))
        toDepth < fromDepth -> (slideInHorizontally(slide) { -it * 22 / 100 } + fadeIn(dim, initialAlpha = 0.6f)) togetherWith slideOutHorizontally(slide) { it }
        tabs == 0 -> fadeIn(tween(200)) togetherWith fadeOut(tween(150))
        else -> {
            val step = if (tabs > 0) tabStep else -tabStep
            (slideInHorizontally(tween(280, easing = MotionEase)) { step } + fadeIn(tween(220, 40))) togetherWith
                (slideOutHorizontally(tween(140)) { -step * 3 / 4 } + fadeOut(tween(140)))
        }
    }.apply { targetContentZIndex = toDepth.toFloat() }
}

/** Quick off the mark, soft landing: everything that travels. */
val MotionEase = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** True in a screen that's newly opened, false in one that was gone back to (its rows are simply there). */
val LocalArriving = compositionLocalOf { true }

/** Milliseconds since this screen opened, for [rise]; at its end straight away in a screen that was gone back to. */
@Composable
fun rememberEntrance(): State<Float> {
    val arriving = LocalArriving.current
    val t = remember { Animatable(if (arriving) 0f else ENTRANCE_MS) }
    LaunchedEffect(Unit) { t.animateTo(ENTRANCE_MS, tween(((ENTRANCE_MS - t.value).toInt()).coerceAtLeast(1), easing = LinearEasing)) }
    return t.asState()
}

private const val ENTRANCE_MS = 700f

/** Row [i] of a screen rises into place, each a moment after the one above. */
fun Modifier.rise(entrance: State<Float>, i: Int, stagger: Int = 22) = graphicsLayer {
    val p = MotionEase.transform(((entrance.value - i.coerceAtMost(14) * stagger) / 300f).coerceIn(0f, 1f))
    alpha = p
    translationY = (1f - p) * 10.dp.toPx()
}

/** A row of a list that glides to its new place when others come and go around it. */
fun Modifier.glide(row: LazyItemScope): Modifier = with(row) {
    animateItem(fadeInSpec = tween(240, 160), placementSpec = tween(420, easing = MotionEase), fadeOutSpec = tween(140))
}

/**
 * A page over the screen, up from the bottom and back down (pickers). [value] says what it's for, null = closed;
 * the page keeps showing the last one while it leaves, and takes no taps then.
 */
@Composable
fun <T : Any> Sheet(value: T?, content: @Composable (T) -> Unit) {
    var last by remember { mutableStateOf(value) }
    if (value != null) last = value
    AnimatedVisibility(
        value != null,
        enter = slideInVertically(tween(340, easing = MotionEase)) { it },
        exit = slideOutVertically(tween(260, easing = CubicBezierEasing(0.4f, 0f, 0.8f, 0.4f))) { it },
    ) {
        Box {
            CompositionLocalProvider(LocalOnTop provides (LocalOnTop.current && value != null)) { last?.let { content(it) } }
            if (value == null) Box(Modifier.matchParentSize().pointerInput(Unit) { })
        }
    }
}

/** Tabs within a screen: the whole view slides across, the next one right behind, from the tab's side. */
fun <T : Comparable<T>> AnimatedContentTransitionScope<T>.tabSlide(): ContentTransform {
    val d = if (targetState > initialState) 1 else -1
    val slide = tween<IntOffset>(Motion.TAB_MS, easing = MotionEase)
    return (slideInHorizontally(slide) { d * it } togetherWith slideOutHorizontally(slide) { -d * it }) using SizeTransform(clip = false)
}

/** A win rate that counts up from 0 when it first appears. */
@Composable
fun countUpPercent(rate: Double?): String {
    if (rate == null) return "–"
    val shown = remember { Animatable(0f) }
    LaunchedEffect(rate) { shown.animateTo(rate.toFloat(), tween(Motion.COUNT_UP_MS, easing = FastOutSlowInEasing)) }
    return "${Math.round(shown.value * 100)}%"
}

/** 0 → [rows] over time, for drawing a list in row by row. Row i shows `(value - i).coerceIn(0, 1)`. */
@Composable
fun rowReveal(rows: Int): Float {
    val p = remember { Animatable(0f) }
    LaunchedEffect(rows) { p.animateTo(rows.toFloat(), tween(rows * Motion.CHART_ROW_MS + 250, easing = LinearEasing)) }
    return p.value
}
