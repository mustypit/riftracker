package io.github.mustypit.rifttracker.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mustypit.rifttracker.game.PriceHistory
import io.github.mustypit.rifttracker.game.PricePoint
import io.github.mustypit.rifttracker.game.PriceRange
import io.github.mustypit.rifttracker.game.Prices
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val dayFormat = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private fun day(p: PricePoint) = LocalDate.parse(p.date).format(dayFormat)
private fun euros(cents: Int) = Prices.format(cents / 100.0)

/**
 * A printing's Cardmarket price over time: the change over the range, range chips, and a line you can
 * touch or drag along to read one day's price.
 */
@Composable
fun PriceChart(history: PriceHistory, range: PriceRange, onRange: (PriceRange) -> Unit, modifier: Modifier = Modifier) {
    val points = remember(history, range) { history.within(range) }
    var touched by remember(points) { mutableStateOf<Int?>(null) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // The day under the finger, else the change over the range.
            val t = touched?.let { points.getOrNull(it) }
            val change = PriceHistory.change(points)
            val (text, color) = when {
                t != null -> "${euros(t.cents)} · ${day(t)}" to C.Ink
                change == null -> "–" to C.Muted
                else -> {
                    val (d, pct) = change
                    val arrow = if (d > 0) "▲" else if (d < 0) "▼" else "="
                    "$arrow ${euros(abs(d))}" + (pct?.let { " · ${if (it > 0) "+" else ""}$it%" } ?: "") to
                        (if (d > 0) C.Green else if (d < 0) C.Red else C.Muted)
                }
            }
            Text(text, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = color, modifier = Modifier.weight(1f).semantics { contentDescription = "Price change $text" })
            PriceRange.entries.forEach { r ->
                val on = r == range
                Text(
                    r.label, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = if (on) C.OnSolid else C.Muted,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (on) C.Solid else Color.Transparent)
                        .clickable { onRange(r) }.semantics { contentDescription = "Range ${r.label}"; selected = on }
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(136.dp)) {
            if (points.size >= 2) {
                val lo = points.minOf { it.cents }
                val hi = points.maxOf { it.cents }
                val line = C.Ink
                val muted = C.Muted
                Canvas(
                    Modifier.fillMaxWidth().height(136.dp).semantics { contentDescription = "Price chart" }
                        .pointerInput(points) {
                            fun at(x: Float) = (x / size.width * (points.size - 1)).roundToInt().coerceIn(0, points.size - 1)
                            detectTapGestures(onPress = { o -> touched = at(o.x); tryAwaitRelease(); touched = null })
                        }
                        .pointerInput(points) {
                            fun at(x: Float) = (x / size.width * (points.size - 1)).roundToInt().coerceIn(0, points.size - 1)
                            detectDragGestures(onDragStart = { touched = at(it.x) }, onDragEnd = { touched = null }, onDragCancel = { touched = null }) { c, _ -> touched = at(c.position.x) }
                        },
                ) {
                    // The highest and lowest labels get their own bands above and below the line.
                    val top = 18.dp.toPx()
                    val h = size.height - top * 2
                    fun x(i: Int) = i * size.width / (points.size - 1)
                    fun y(c: Int) = top + if (hi == lo) h / 2 else h * (1f - (c - lo).toFloat() / (hi - lo))
                    val path = Path().apply { points.forEachIndexed { i, p -> if (i == 0) moveTo(x(i), y(p.cents)) else lineTo(x(i), y(p.cents)) } }
                    val area = Path().apply { addPath(path); lineTo(size.width, size.height - top + 4.dp.toPx()); lineTo(0f, size.height - top + 4.dp.toPx()); close() }
                    drawPath(area, Brush.verticalGradient(listOf(line.copy(alpha = 0.12f), line.copy(alpha = 0f))))
                    drawPath(path, line, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    touched?.let { i ->
                        val p = Offset(x(i), y(points[i].cents))
                        drawLine(muted.copy(alpha = 0.5f), Offset(p.x, 0f), Offset(p.x, size.height), 1.dp.toPx())
                        drawCircle(line, 5.dp.toPx(), p)
                        drawCircle(C.Paper, 2.5.dp.toPx(), p)
                    }
                }
                // Highest and lowest of the range, quietly at the left, clear of the line.
                Text(euros(hi), color = C.Muted, fontSize = 11.sp, modifier = Modifier.align(Alignment.TopStart))
                Text(euros(lo), color = C.Muted, fontSize = 11.sp, modifier = Modifier.align(Alignment.BottomStart))
            }
        }
        if (points.size >= 2) Row {
            Text(day(points.first()), color = C.Muted, fontSize = 11.sp)
            Spacer(Modifier.weight(1f))
            Text(day(points.last()), color = C.Muted, fontSize = 11.sp)
        }
    }
}
