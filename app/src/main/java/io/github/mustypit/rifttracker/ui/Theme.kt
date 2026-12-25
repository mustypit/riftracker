package io.github.mustypit.rifttracker.ui

import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animate
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.mustypit.rifttracker.game.Outcome
import io.github.mustypit.rifttracker.game.Side

/** One set of role colours for light or dark mode. */
data class Palette(
    /** Screen background. */
    val paper: Color,
    /** Cards, text fields, the tab bar, dialogs. */
    val card: Color,
    /** Main text and icons on paper/card. */
    val ink: Color,
    val muted: Color,
    val line: Color,
    /** Segmented-control background, empty placeholders. */
    val track: Color,
    /** Unselected result buttons and similar soft fills. */
    val soft: Color,
    /** Strong fill for primary buttons and selected segments/chips, and the text on it. */
    val solid: Color,
    val onSolid: Color,
    /** The top of screens (the same as the paper: no header blocks), and its text. */
    val header: Color,
    val onHeader: Color,
    val drawGrey: Color,
    /** Green and red as text: complete counts, wins, problems. */
    val good: Color,
    val bad: Color,
    /** The selected part of a segmented control. */
    val selected: Color,
)

private val LightPalette = Palette(
    paper = Color.White, card = Color.White, ink = Color(0xFF111111), muted = Color(0xFF666666),
    line = Color(0xFFE6E6E6), track = Color(0xFFF0F0F0), soft = Color(0xFFF0F0F0),
    solid = Color(0xFF111111), onSolid = Color.White, header = Color.White, onHeader = Color(0xFF111111),
    drawGrey = Color(0xFFB4B6BA), good = Color(0xFF1F7A40), bad = Color(0xFFC2352A), selected = Color.White,
)

/** Graphite: neutral dark grey, no tint (the owner's pick; the first warm dark felt yellowish). */
private val DarkPalette = Palette(
    paper = Color(0xFF121314), card = Color(0xFF1D1E20), ink = Color(0xFFF2F2F2), muted = Color(0xFFA6A8AC),
    line = Color(0xFF303236), track = Color(0xFF2A2C2F), soft = Color(0xFF2A2C2F),
    // The strong fill is the owner's accent in the dark (see [C.use]).
    solid = Color(0xFFF2F2F2), onSolid = Color(0xFF111111), header = Color(0xFF121314), onHeader = Color(0xFFF2F2F2),
    drawGrey = Color(0xFF6F7277), good = Color(0xFF5CC67E), bad = Color(0xFFFF7F71), selected = Color(0xFF3A3C40),
)

/**
 * The highlight colour across the app (tab pill, middle-bar pill, filter tokens…), set in Settings with
 * a hue slider or a preset. The slider keeps saturation and lightness fixed so every hue stays bright.
 */
object Accents {
    /** Pastel, spread around the wheel; red and green are left out (they mean opponent and you). Each
     *  tested for black text (≥ 9:1) and on the black header (≥ 10:1). */
    val presets = listOf(
        "Butter" to Color(0xFFFCEA92), "Apricot" to Color(0xFFFCC392), "Blush" to Color(0xFFFAA8C3),
        "Orchid" to Color(0xFFEBADEB), "Lavender" to Color(0xFFCAAFF8), "Periwinkle" to Color(0xFFA1B2F7),
        "Sky" to Color(0xFF8ED3F6), "Pearl" to Color(0xFFE6E6E6),
    )
    val DEFAULT = presets.first().second

    /** The custom colour (behind "+"): any hue, at the same pastel saturation and lightness. */
    fun fromHue(hue: Float): Color = Color.hsl(hue.coerceIn(0f, 359.9f), 0.9f, 0.8f)

    /** Hue (0–360) of [c], for placing the slider's knob. */
    fun hueOf(c: Color): Float {
        val r = c.red; val g = c.green; val b = c.blue
        val max = maxOf(r, g, b); val min = minOf(r, g, b); val d = max - min
        if (d == 0f) return 0f
        val h = when (max) { r -> ((g - b) / d) % 6f; g -> (b - r) / d + 2f; else -> (r - g) / d + 4f } * 60f
        return if (h < 0) h + 360f else h
    }

    fun contrast(a: Color, b: Color): Float {
        val la = a.luminance(); val lb = b.luminance()
        return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
    }

    /** Black or white, whichever reads better on [c]. */
    fun inkOn(c: Color): Color = Color(0xFF111111).let { dark -> if (contrast(c, dark) >= contrast(c, Color.White)) dark else Color.White }
}

/** The role colours together with the accent: everything that changes with the theme. */
data class AppLook(val palette: Palette, val accent: Color)

private fun lookOf(dark: Boolean, accent: Color) =
    AppLook(if (dark) DarkPalette.copy(solid = accent, onSolid = Accents.inkOn(accent)) else LightPalette, accent)

private fun lerp(a: AppLook, b: AppLook, t: Float): AppLook {
    val p = a.palette; val q = b.palette
    return AppLook(
        Palette(
            lerp(p.paper, q.paper, t), lerp(p.card, q.card, t), lerp(p.ink, q.ink, t), lerp(p.muted, q.muted, t), lerp(p.line, q.line, t),
            lerp(p.track, q.track, t), lerp(p.soft, q.soft, t), lerp(p.solid, q.solid, t), lerp(p.onSolid, q.onSolid, t), lerp(p.header, q.header, t),
            lerp(p.onHeader, q.onHeader, t), lerp(p.drawGrey, q.drawGrey, t), lerp(p.good, q.good, t), lerp(p.bad, q.bad, t), lerp(p.selected, q.selected, t),
        ),
        lerp(a.accent, b.accent, t),
    )
}

/**
 * "Light" (owner's pick, Dec 2026): white paper (graphite in the dark), hairlines instead of blocks, medium weights, sentence
 * case; the legends' and cards' art brings the colour. The accent marks filters and counts, and in the dark every strong fill.
 * Role colours follow the current palette (set by [RiftTheme]); the fixed colours never change.
 */
object C {
    // Fixed, same in both modes.
    val Green = Color(0xFF3FAE63)
    val GreenInk = Color(0xFF06210F)
    val Red = Color(0xFFE2483A)
    /** The accent the owner picked (gold by default), and the text colour on it. */
    private var accentColor: Color = Accents.DEFAULT
    val Accent get() = accentColor
    val OnAccent get() = Accents.inkOn(accentColor)
    /** Always black: the counter's bars and dark text on coloured fills. */
    val Black = Color(0xFF111111)
    /** Floating dark panels that look the same in both modes: menus, the deck tray. */
    val Panel = Color(0xFF151618)
    /** Behind the legend art on the counter (and its preview in Settings). */
    val Stage = Color(0xFF0C0C0C)

    // Role colours.
    var palette: Palette = LightPalette
        private set
    val Paper get() = palette.paper
    val Card get() = palette.card
    val Ink get() = palette.ink
    val Muted get() = palette.muted
    val Line get() = palette.line
    val Track get() = palette.track
    val Soft get() = palette.soft
    val Solid get() = palette.solid
    val OnSolid get() = palette.onSolid
    val Header get() = palette.header
    val OnHeader get() = palette.onHeader
    val DrawGrey get() = palette.drawGrey
    val Good get() = palette.good
    val Bad get() = palette.bad
    val Selected get() = palette.selected
    var dark = false
        private set

    fun use(dark: Boolean, look: AppLook) {
        this.dark = dark
        palette = look.palette
        accentColor = look.accent
    }

    fun side(s: Side) = if (s == Side.ME) Green else Red
    fun outcome(o: Outcome) = when (o) { Outcome.WIN -> Green; Outcome.LOSS -> Red; Outcome.DRAW -> DrawGrey }

    /** Behind a white W, L or D, and behind white text on the buttons that delete something. */
    fun outcomeBadge(o: Outcome?) = when (o) { Outcome.WIN -> Color(0xFF2B8A4B); Outcome.LOSS -> Color(0xFFCC3B2F); else -> Color(0xFF73767D) }
}

private fun scheme(p: Palette, dark: Boolean) = (if (dark) darkColorScheme() else lightColorScheme()).copy(
    primary = p.solid, onPrimary = p.onSolid,
    secondary = C.Green, onSecondary = C.GreenInk,
    tertiary = C.Red,
    background = p.paper, onBackground = p.ink,
    surface = p.paper, onSurface = p.ink,
    surfaceVariant = p.track, onSurfaceVariant = p.muted,
    surfaceContainer = p.card, surfaceContainerHigh = p.card, surfaceContainerLow = p.card,
    surfaceContainerHighest = p.track,
    outline = p.muted, outlineVariant = p.line,
    error = Color(0xFFE5534B),
)

private val base = Typography()
private val type = Typography(
    displayLarge = base.displayLarge.copy(fontWeight = FontWeight.Bold),
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Bold),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Bold),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
)

/** The small label over a group of things. */
val Label = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium)

/** Follows the phone's light/dark setting. A new theme or accent fades in over the old colours. */
@Composable
fun RiftTheme(dark: Boolean = isSystemInDarkTheme(), accent: Color = Accents.DEFAULT, content: @Composable () -> Unit) {
    val target = lookOf(dark, accent)
    var look by remember { mutableStateOf(target) }
    LaunchedEffect(target) { val from = look; if (from != target) animate(0f, 1f, animationSpec = tween(280)) { t, _ -> look = lerp(from, target, t) } }
    C.use(dark, look)
    MaterialTheme(colorScheme = scheme(C.palette, dark), typography = type) {
        // Text and icons without their own colour use the theme's ink (no Scaffold/Surface sets it).
        CompositionLocalProvider(LocalContentColor provides C.Ink, content = content)
    }
}
