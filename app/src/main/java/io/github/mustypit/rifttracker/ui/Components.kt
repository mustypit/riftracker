package io.github.mustypit.rifttracker.ui

import androidx.compose.ui.unit.Dp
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.material3.ripple
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** Sideways: the width of a screen's left side (its header and controls), beside its content. */
val SIDE_PANE: Dp = 300.dp

/**
 * Black header block with a big number, used at the top of the list screens. With the phone on its side it's low,
 * with the way back beside the title; as a [pane] down the left it keeps its upright form.
 */
@Composable
fun HeaderBlock(
    onBack: (() -> Unit)? = null, color: Color = C.Header, ink: Color = C.OnHeader, modifier: Modifier = Modifier, pane: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (isSideways() && !pane) {
        Row(modifier.fillMaxWidth().background(color).statusBarsPadding().padding(start = if (onBack != null) 8.dp else 20.dp, end = 20.dp, top = 6.dp, bottom = 8.dp)) {
            if (onBack != null) IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = ink) }
            Column(Modifier.padding(start = if (onBack != null) 8.dp else 0.dp).weight(1f), content = content)
        }
        return
    }
    Column(modifier.fillMaxWidth().background(color).statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 18.dp)) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.padding(start = 0.dp).size(40.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = ink)
            }
        } else Box(Modifier.height(12.dp))
        content()
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) =
    Text(text.uppercase(), style = Caps, color = C.Muted, modifier = modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp))

/** A row of equal pill buttons; one selected. */
@Composable
fun <T> Segmented(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.Track).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEach { o ->
            val on = o == selected
            Box(
                Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(11.dp)).background(if (on) C.Solid else Color.Transparent).clickable { onSelect(o) },
                contentAlignment = Alignment.Center,
            ) { Text(label(o), color = if (on) C.OnSolid else C.Ink, fontWeight = FontWeight.ExtraBold, fontSize = if (options.size > 3) 12.sp else 13.sp, maxLines = 1) }
        }
    }
}

@Composable
fun Chip(text: String, selected: Boolean = false, onClick: () -> Unit) {
    Text(
        text,
        fontWeight = FontWeight.Bold, fontSize = 13.sp,
        color = if (selected) C.OnSolid else C.Ink,
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(if (selected) C.Solid else C.Card)
            .border(1.5.dp, if (selected) C.Solid else C.Line, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp),
    )
}

@Composable
fun RiftTextField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, onHeader: Boolean = false, clearable: Boolean = false) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        trailingIcon = if (clearable && value.isNotEmpty()) ({ IconButton({ onChange("") }) { Icon(Icons.Filled.Close, "Clear search", tint = C.Muted) } }) else null,
        shape = RoundedCornerShape(14.dp),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = C.Card, unfocusedContainerColor = C.Card, focusedTextColor = C.Ink, unfocusedTextColor = C.Ink, cursorColor = C.Ink, unfocusedLabelColor = C.Muted,
            // On the black header the focused label floats over the header itself, so it takes the header's ink.
            focusedBorderColor = C.Ink, unfocusedBorderColor = C.Line, focusedLabelColor = if (onHeader) C.OnHeader else C.Ink,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

/** One match in a list: result block, opponent, legends, score. */
@Composable
fun MatchRow(m: Match, onClick: () -> Unit, showMyLegend: Boolean = true) {
    val r = MatchRules.result(m)
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.Card).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.width(54.dp).height(64.dp).background(if (m.abandoned) C.DrawGrey else C.outcome(r)).semantics { if (m.abandoned) contentDescription = "Abandoned" },
            contentAlignment = Alignment.Center,
        ) {
            // An abandoned match has no winner: a neutral block with a dash.
            Text(if (m.abandoned) "–" else when (r) { Outcome.WIN -> "W"; Outcome.LOSS -> "L"; Outcome.DRAW -> "D" }, fontWeight = FontWeight.Black, fontSize = 22.sp, color = C.Black)
        }
        LegendAvatar(m.oppLegend, 40.dp, Modifier.padding(start = 12.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text("vs ${m.oppLegend.ifBlank { "Opponent" }}", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = listOfNotNull(m.deck?.name ?: m.myLegend.takeIf { showMyLegend && it.isNotBlank() }, m.oppName.ifBlank { null }, m.format.label).joinToString(" · ")
            Text(sub, color = C.Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 14.dp)) {
            Text(MatchRules.scoreLine(m), fontWeight = FontWeight.Black, fontSize = 18.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(top = 4.dp)) {
                m.games.forEach { g -> Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(g.outcome?.let(C::outcome) ?: C.Line)) }
                // Games an abandoned match never got to: hollow squares.
                repeat(MatchRules.notPlayed(m)) { Box(Modifier.size(8.dp).border(1.5.dp, C.Line, RoundedCornerShape(2.dp))) }
            }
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
        Text(title, color = C.Ink, fontWeight = FontWeight.Black, fontSize = 18.sp, modifier = Modifier.padding(top = 14.dp))
        Text(body, color = C.Muted, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp), textAlign = TextAlign.Center)
    }
}

/** A full-width button with a bold caps label, as in the setup screens and prompts; squishes when pressed. */
@Composable
fun BigButton(text: String, color: Color, ink: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier.fillMaxWidth().height(52.dp).squishWhenPressed(source, 0.95f).clip(RoundedCornerShape(16.dp)).background(color)
            .clickable(interactionSource = source, indication = ripple(), onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = ink, fontWeight = FontWeight.Black, fontSize = 15.sp, letterSpacing = 0.6.sp, textAlign = TextAlign.Center) }
}
