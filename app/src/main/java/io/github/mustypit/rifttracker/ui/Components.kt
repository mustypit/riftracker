package io.github.mustypit.rifttracker.ui

import androidx.compose.ui.unit.Dp
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.draw.shadow
import androidx.compose.material3.LocalTextStyle
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mustypit.rifttracker.game.Match
import io.github.mustypit.rifttracker.game.MatchRules
import io.github.mustypit.rifttracker.game.Outcome
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.ripple
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** Sideways: the width of a screen's left side (its header and controls), beside its content. */
val SIDE_PANE: Dp = 300.dp

/** A card on the page: in light mode both are white, so a hairline sets it apart. */
fun Modifier.block(corner: Dp = 14.dp): Modifier = RoundedCornerShape(corner).let { clip(it).background(C.Card).border(1.dp, C.Line, it) }

/**
 * The top of a screen: the way back, then the title or a search box, on the paper itself. With the phone on its side it's low,
 * with the way back beside the title; as a [pane] down the left it keeps its upright form.
 */
@Composable
fun HeaderBlock(
    onBack: (() -> Unit)? = null, color: Color = C.Header, ink: Color = C.OnHeader, modifier: Modifier = Modifier, pane: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (isSideways() && !pane) {
        Row(modifier.fillMaxWidth().background(color).statusBarsPadding().padding(start = if (onBack != null) 8.dp else 16.dp, end = 16.dp, top = 6.dp, bottom = 8.dp)) {
            if (onBack != null) IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = ink) }
            Column(Modifier.padding(start = if (onBack != null) 8.dp else 0.dp).weight(1f), content = content)
        }
        return
    }
    Column(modifier.fillMaxWidth().background(color).statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp)) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.offset(x = (-8).dp).size(40.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = ink)
            }
        } else Box(Modifier.height(12.dp))
        content()
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) =
    Text(text, style = Label, color = C.Muted, modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp))

/** A row of equal parts on a soft track; the raised one is selected and glides to the next. */
@Composable
fun <T> Segmented(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val at by animateFloatAsState(options.indexOf(selected).coerceAtLeast(0).toFloat(), tween(220), label = "segment")
    BoxWithConstraints(modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(12.dp)).background(C.Track).padding(4.dp)) {
        val part = maxWidth / options.size
        Box(Modifier.offset { IntOffset((part.toPx() * at).roundToInt(), 0) }.width(part).fillMaxHeight().shadow(if (C.dark) 0.dp else 1.5.dp, RoundedCornerShape(9.dp)).clip(RoundedCornerShape(9.dp)).background(C.Selected))
        Row {
            options.forEach { o ->
                val on = o == selected
                Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(9.dp)).clickable { onSelect(o) }, contentAlignment = Alignment.Center) {
                    Text(label(o), color = if (on) C.Ink else C.Muted, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun Chip(text: String, selected: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.height(36.dp).clip(RoundedCornerShape(10.dp)).background(if (selected) C.Solid else C.Card)
            .border(1.dp, if (selected) C.Solid else C.Line, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick).padding(horizontal = 13.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = if (selected) C.OnSolid else C.Ink) }
}

/** One line of text on a soft fill; [label] stands in it while it's empty (and names it for screen readers). */
@Composable
fun RiftTextField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, clearable: Boolean = false) {
    BasicTextField(
        value, onChange, singleLine = true, cursorBrush = SolidColor(C.Ink),
        textStyle = LocalTextStyle.current.copy(color = C.Ink, fontSize = 16.sp),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
        modifier = modifier.fillMaxWidth(),
    ) { field ->
        Row(Modifier.height(48.dp).clip(RoundedCornerShape(12.dp)).background(C.Track).padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(label, color = if (value.isEmpty()) C.Muted else Color.Transparent, fontSize = 16.sp, maxLines = 1)
                field()
            }
            if (clearable && value.isNotEmpty()) IconButton({ onChange("") }) { Icon(Icons.Filled.Close, "Clear search", tint = C.Muted) }
        }
    }
}

/** W, L or D on its colour. An abandoned match has no winner: a dash. */
@Composable
fun ResultBadge(m: Match, size: Dp = 26.dp) {
    val r = MatchRules.result(m).takeUnless { m.abandoned }
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(C.outcomeBadge(r)).semantics { if (r == null) contentDescription = "Abandoned" },
        contentAlignment = Alignment.Center,
    ) { Text(when (r) { Outcome.WIN -> "W"; Outcome.LOSS -> "L"; Outcome.DRAW -> "D"; null -> "–" }, fontWeight = FontWeight.Bold, fontSize = (size.value / 2).sp, color = Color.White) }
}

/** One match in a list: the opponent's legend, what it was played with, the score and the result. [line]: a hairline above it. */
@Composable
fun MatchRow(m: Match, onClick: () -> Unit, showMyLegend: Boolean = true, line: Boolean = false) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(if (line) C.Line else Color.Transparent))
        Row(Modifier.height(67.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LegendAvatar(m.oppLegend, 48.dp)
            Column(Modifier.weight(1f)) {
                val name = m.oppLegend.ifBlank { "Opponent" }
                Text(name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { contentDescription = "vs $name" })
                val sub = listOfNotNull(m.deck?.name ?: m.myLegend.takeIf { showMyLegend && it.isNotBlank() }, m.oppName.ifBlank { null }, m.format.label).joinToString(" · ")
                Text(sub, color = C.Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(MatchRules.scoreLine(m), fontWeight = FontWeight.Bold, fontSize = 18.sp)
            ResultBadge(m)
        }
    }
}

@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(28.dp, 44.dp).clip(RoundedCornerShape(6.dp)).background(C.Red))
            Box(Modifier.size(28.dp, 44.dp).clip(RoundedCornerShape(6.dp)).background(C.Green))
        }
        Text(title, color = C.Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(top = 14.dp))
        Text(body, color = C.Muted, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp), textAlign = TextAlign.Center)
    }
}

/** A full-width button, as in the setup screens and prompts; squishes when pressed. */
@Composable
fun BigButton(text: String, color: Color, ink: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier.fillMaxWidth().height(56.dp).squishWhenPressed(source, 0.95f).clip(RoundedCornerShape(12.dp)).background(color)
            .clickable(interactionSource = source, indication = ripple(), onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, textAlign = TextAlign.Center) }
}

/** Last in a list: room for the phone's navigation buttons, where the tab bar hasn't already taken it. */
@Composable
fun NavRoom() = Spacer(Modifier.navigationBarsPadding())
