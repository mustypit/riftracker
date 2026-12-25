package io.github.mustypit.rifttracker.ui

import androidx.compose.ui.unit.toSize
import androidx.compose.ui.layout.layout
import androidx.compose.runtime.DisposableEffect
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.util.lerp

/**
 * A card's page and the picture it was opened from: which one ([from], such as "library/ahri": a card can be on screen
 * several times) and where that is ([bounds], with the app's [window] size: it's no use once the phone is turned).
 */
class CardFlight(private val slug: String, val from: String, val bounds: Rect, val window: IntSize) {
    /** How far the picture is on its way, while the page is there. */
    var way by mutableStateOf<State<Float>?>(null)
    fun isTo(screen: Screen?) = screen is Screen.CardDetail && screen.slug == slug
}

/** A card's picture that its page can grow out of: put [modifier] on it and hand [flight] to [MainViewModel.openCard]. */
class CardSpot(private val slug: String, private val from: String, private val window: IntSize) {
    private var at: LayoutCoordinates? = null
    /** The place is empty while [flight]'s picture is on its way or on the page. */
    fun modifier(flight: CardFlight?) = Modifier.onGloballyPositioned { at = it }
        .graphicsLayer { alpha = if (flight?.from == from && (flight.way?.value ?: 0f) > 0f) 0f else 1f }
    fun flight() = at?.takeIf { it.isAttached }?.let { CardFlight(slug, from, Rect(it.positionInRoot(), it.size.toSize()), window) }
}

@Composable
fun rememberCardSpot(slug: String, from: String): CardSpot {
    val window = LocalWindowInfo.current.containerSize
    return remember(slug, from, window) { CardSpot(slug, from, window) }
}

/** The card page's side of it: the picture's way ([picture], 0 = where it came from, 1 = on the page) and the page around it ([fade]). */
class FlightPage(val flight: CardFlight, val picture: State<Float>, val fade: State<Float>)

@Composable
fun rememberFlightPage(flight: CardFlight, page: Transition<EnterExitState>): FlightPage {
    val picture = page.animateFloat({ tween(if (targetState == EnterExitState.Visible) FLIGHT_MS else 320, easing = MotionEase) }, "card picture") { if (it == EnterExitState.Visible) 1f else 0f }
    val fade = page.animateFloat({ tween(if (targetState == EnterExitState.Visible) 200 else 160, easing = LinearEasing) }, "card page") { if (it == EnterExitState.Visible) 1f else 0f }
    DisposableEffect(flight, picture) { flight.way = picture; onDispose { flight.way = null } }
    return FlightPage(flight, picture, fade)
}

private const val FLIGHT_MS = 360

/** The page does its own fading ([FlightPage]), so its picture can stay solid all the way; the screen behind stays until it's covered. */
fun flightTransition(depth: Int): ContentTransform = (EnterTransition.None togetherWith fadeOut(tween(FLIGHT_MS), targetAlpha = 0.99f)).apply { targetContentZIndex = depth.toFloat() }

/** The card page's picture on its way between its place in the list and its place here. */
fun Modifier.flying(page: FlightPage?): Modifier = if (page == null) this else layout { m, c ->
    val p = m.measure(c)
    layout(p.width, p.height) {
        val here = coordinates?.positionInRoot()
        p.placeWithLayer(0, 0) {
            val t = page.picture.value
            val from = page.flight.bounds
            if (t < 1f && here != null) {
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = lerp(from.width / p.width, 1f, t); scaleY = lerp(from.height / p.height, 1f, t)
                translationX = (from.left - here.x) * (1f - t); translationY = (from.top - here.y) * (1f - t)
            }
        }
    }
}

/** Everything on the card's page but its picture. */
fun Modifier.aroundFlight(page: FlightPage?): Modifier = if (page == null) this else graphicsLayer { alpha = page.fade.value }
