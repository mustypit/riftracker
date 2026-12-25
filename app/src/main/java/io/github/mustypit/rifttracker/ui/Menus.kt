package io.github.mustypit.rifttracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties

/**
 * A menu dropping from a ⋮ button (owner: the stock white dropdown looked off): a dark rounded panel
 * of icon rows ([MenuRow]), opening [below] the top end of the box it's placed in, or [beside] it (to its right,
 * level with it) where there's no room under it.
 */
@Composable
fun DarkMenu(onDismiss: () -> Unit, below: Dp = 50.dp, beside: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    val at = with(LocalDensity.current) { below.roundToPx() }
    Popup(alignment = if (beside) Alignment.CenterStart else Alignment.TopEnd, offset = if (beside) IntOffset(at, 0) else IntOffset(0, at), onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        Column(
            Modifier.width(236.dp).shadow(18.dp, shape).clip(shape).background(C.Panel)
                .border(1.dp, Color.White.copy(alpha = 0.12f), shape).verticalScroll(rememberScrollState()).padding(vertical = 6.dp),
            content = content,
        )
    }
}

/** One row of a [DarkMenu]: the icon in a tinted circle, then the label. */
@Composable
fun MenuRow(icon: ImageVector, label: String, tint: Color = Color.White, enabled: Boolean = true, onClick: () -> Unit) {
    val alpha = if (enabled) 1f else 0.35f
    Row(
        Modifier.fillMaxWidth().height(if (isSideways()) 44.dp else 52.dp).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 12.dp)
            .semantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(34.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f * alpha)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint.copy(alpha = alpha), modifier = Modifier.size(19.dp))
        }
        Text(label, color = Color.White.copy(alpha = alpha), fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

/** A thin line between groups of [MenuRow]s. */
@Composable
fun MenuDivider() {
    Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.1f)))
}

/**
 * The app's confirmation dialog: a title, an optional [detail] line, the [actions] (big buttons, the
 * main one first) and Cancel. Used for abandoning a match and deleting a match or a deck.
 */
@Composable
fun Prompt(title: String, onCancel: () -> Unit, detail: String? = null, cancel: String? = "Cancel", actions: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.padding(horizontal = 24.dp).widthIn(max = 420.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(C.Card).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, fontWeight = FontWeight.Black, fontSize = 22.sp, color = C.Ink, textAlign = TextAlign.Center)
            if (detail != null) Text(detail, color = C.Muted, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(18.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally, content = actions)
            if (cancel != null) TextButton(onClick = onCancel, modifier = Modifier.padding(top = 6.dp)) { Text(cancel, color = C.Muted, fontWeight = FontWeight.Bold) }
        }
    }
}

/**
 * A list to pick one value from (sort orders, a filter field's values): a rounded card under the
 * control that opened it. Action menus behind a ⋮ are [DarkMenu]s instead.
 */
@Composable
fun PickerMenu(open: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) =
    DropdownMenu(open, onDismiss, shape = RoundedCornerShape(16.dp), containerColor = C.Card, content = content)

/** One value in a [PickerMenu], with a check on the [selected] one. */
@Composable
fun PickerItem(onClick: () -> Unit, selected: Boolean = false, label: @Composable () -> Unit) = DropdownMenuItem(
    text = label, onClick = onClick, colors = MenuDefaults.itemColors(textColor = C.Ink, trailingIconColor = C.Ink),
    trailingIcon = if (selected) ({ Icon(Icons.Rounded.Check, null, modifier = Modifier.size(18.dp)) }) else null,
)
