package io.github.mustypit.rifttracker.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.StrokeCap

/** Original point icons (24×24): flag = conquer, shield = hold, spark = ability. Tinted by Icon(). */
object RiftIcons {
    private fun icon(name: String, build: ImageVector.Builder.() -> Unit) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(build).build()

    private fun ImageVector.Builder.fill(d: String) = addPath(addPathNodes(d), fill = SolidColor(Color.Black))

    /** A pennant planted in the ground: taking a battlefield. */
    val Conquer = icon("conquer") {
        fill("M5.35 2.5a1.15 1.15 0 0 1 1.15 1.15v16.7a1.15 1.15 0 0 1-2.3 0V3.65a1.15 1.15 0 0 1 1.15-1.15z")
        fill("M7.2 3.6c3.2-1.4 5.6 1.3 8.6 0.3 1.1-.4 2.6-.6 3.6-.4l-2.3 4.3 2.3 4.4c-1-.3-2.5 0-3.6.4-3 1-5.4-1.7-8.6-.3z")
        fill("M3.1 19.6h6.8a1.1 1.1 0 0 1 0 2.2H3.1a1.1 1.1 0 0 1 0-2.2z")
    }

    /** A plain solid shield: keeping a battlefield. */
    val Hold = icon("hold") {
        fill("M12 1.8l8.2 3.1v6.3c0 5.2-3.4 9.3-8.2 11-4.8-1.7-8.2-5.8-8.2-11V4.9z")
    }

    /** A four-point spark with a small companion. */
    val Ability = icon("ability") {
        fill("M10.5 2l2.2 7 7 2.2-7 2.2-2.2 7-2.2-7-7-2.2 7-2.2z")
        fill("M19 1.8l.9 2.4 2.4.9-2.4.9-.9 2.4-.9-2.4-2.4-.9 2.4-.9z")
    }

    val Minus = icon("minus") { fill("M6 10.7h12a1.3 1.3 0 0 1 0 2.6H6a1.3 1.3 0 0 1 0-2.6z") }

    /**
     * Two crossed swords (owner's pick "1"): solid blades with points, crossguards, grips and round
     * pommels, steeper than an X and crossing just above the middle; the back sword is cut where the front one passes.
     * Generated as one even-odd shape (see design/icon/play_swords.py).
     */
    val CrossedSwords = icon("crossed_swords") {
        addPath(addPathNodes("M11.55 7.55L7.03 2.26L4.26 1.28L4.79 4.17L9.61 9.81ZM16.97 2.26L6.27 14.78L4.64 13.39L3.87 15.02L6.26 17.06L5.65 16.54L3.13 19.49L4.35 20.53L6.87 17.58L8.65 19.10L10.14 18.08L7.39 15.74L8.51 16.69L19.21 4.17L19.74 1.28ZM15.35 19.10L17.13 17.58L19.65 20.53L20.87 19.49L18.35 16.54L20.13 15.02L19.36 13.39L17.73 14.78L14.39 10.87L12.45 13.13L15.49 16.69L13.86 18.08ZM4.20 20.69L4.16 20.59L4.12 20.50L4.07 20.41L4.02 20.33L3.96 20.24L3.90 20.17L3.83 20.09L3.75 20.02L3.68 19.96L3.60 19.90L3.51 19.85L3.42 19.80L3.33 19.76L3.23 19.72L3.14 19.69L3.04 19.67L2.94 19.66L2.84 19.65L2.74 19.64L2.64 19.65L2.54 19.66L2.44 19.67L2.34 19.69L2.24 19.72L2.15 19.76L2.06 19.80L1.97 19.85L1.88 19.90L1.80 19.96L1.72 20.02L1.65 20.09L1.58 20.17L1.52 20.24L1.46 20.33L1.41 20.41L1.36 20.50L1.32 20.59L1.28 20.69L1.25 20.78L1.23 20.88L1.21 20.98L1.20 21.08L1.20 21.18L1.20 21.28L1.21 21.38L1.23 21.48L1.25 21.58L1.28 21.68L1.32 21.77L1.36 21.86L1.41 21.95L1.46 22.04L1.52 22.12L1.58 22.20L1.65 22.27L1.72 22.34L1.80 22.40L1.88 22.46L1.97 22.52L2.06 22.56L2.15 22.60L2.24 22.64L2.34 22.67L2.44 22.69L2.54 22.71L2.64 22.72L2.74 22.72L2.84 22.72L2.94 22.71L3.04 22.69L3.14 22.67L3.23 22.64L3.33 22.60L3.42 22.56L3.51 22.52L3.60 22.46L3.68 22.40L3.75 22.34L3.83 22.27L3.90 22.20L3.96 22.12L4.02 22.04L4.07 21.95L4.12 21.86L4.16 21.77L4.20 21.68L4.23 21.58L4.25 21.48L4.27 21.38L4.28 21.28L4.28 21.18L4.28 21.08L4.27 20.98L4.25 20.88L4.23 20.78ZM22.68 20.59L22.64 20.50L22.59 20.41L22.54 20.33L22.48 20.24L22.42 20.17L22.35 20.09L22.28 20.02L22.20 19.96L22.12 19.90L22.03 19.85L21.94 19.80L21.85 19.76L21.76 19.72L21.66 19.69L21.56 19.67L21.46 19.66L21.36 19.65L21.26 19.64L21.16 19.65L21.06 19.66L20.96 19.67L20.86 19.69L20.77 19.72L20.67 19.76L20.58 19.80L20.49 19.85L20.40 19.90L20.32 19.96L20.25 20.02L20.17 20.09L20.10 20.17L20.04 20.24L19.98 20.33L19.93 20.41L19.88 20.50L19.84 20.59L19.80 20.69L19.77 20.78L19.75 20.88L19.73 20.98L19.72 21.08L19.72 21.18L19.72 21.28L19.73 21.38L19.75 21.48L19.77 21.58L19.80 21.68L19.84 21.77L19.88 21.86L19.93 21.95L19.98 22.04L20.04 22.12L20.10 22.20L20.17 22.27L20.25 22.34L20.32 22.40L20.40 22.46L20.49 22.52L20.58 22.56L20.67 22.60L20.77 22.64L20.86 22.67L20.96 22.69L21.06 22.71L21.16 22.72L21.26 22.72L21.36 22.72L21.46 22.71L21.56 22.69L21.66 22.67L21.76 22.64L21.85 22.60L21.94 22.56L22.03 22.52L22.12 22.46L22.20 22.40L22.28 22.34L22.35 22.27L22.42 22.20L22.48 22.12L22.54 22.04L22.59 21.95L22.64 21.86L22.68 21.77L22.72 21.68L22.75 21.58L22.77 21.48L22.79 21.38L22.80 21.28L22.80 21.18L22.80 21.08L22.79 20.98L22.77 20.88L22.75 20.78L22.72 20.69Z"), fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd)
    }

    /** Two cards, the front one outlined: the Cards tab. Kept as simple as the other tab icons. */
    val Cards = icon("cards") {
        addPath(
            addPathNodes("M9 3.5h9A2 2 0 0 1 20 5.5v12A2 2 0 0 1 18 19.5H9A2 2 0 0 1 7 17.5v-12A2 2 0 0 1 9 3.5z"), fill = null,
            stroke = SolidColor(Color.Black), strokeLineWidth = 2.2f,
        )
        addPath(
            addPathNodes("M4.5 7v11.5A2.5 2.5 0 0 0 7 21h8"), fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 2.2f,
            strokeLineCap = StrokeCap.Round,
        )
    }

    /** A stack of three cards seen from the side: the Decks tab. */
    val Deck = icon("deck") {
        addPath(addPathNodes("M6 4.5h12A1.5 1.5 0 0 1 19.5 6v7A1.5 1.5 0 0 1 18 14.5H6A1.5 1.5 0 0 1 4.5 13V6A1.5 1.5 0 0 1 6 4.5z"), fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 2.2f)
        addPath(addPathNodes("M5 17.5h14M6.5 20.5h11"), fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 2.2f, strokeLineCap = StrokeCap.Round)
    }

    // Deck view buttons, drawn on the same construction as Piltover Archive's (24 grid, 1.6 stroke,
    // round ends): a list in a rounded square, a #, and three cascading cards for "stacked".
    private fun ImageVector.Builder.line(d: String) = addPath(
        addPathNodes(d), stroke = SolidColor(Color.Black), strokeLineWidth = 1.6f,
        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
    )

    val ViewList = icon("view_list") {
        line("M8.25 2.75h7.5a5.5 5.5 0 0 1 5.5 5.5v7.5a5.5 5.5 0 0 1-5.5 5.5h-7.5a5.5 5.5 0 0 1-5.5-5.5v-7.5a5.5 5.5 0 0 1 5.5-5.5z")
        line("M7.5 8.25h9M7.5 12h9M7.5 15.75h9")
    }

    val ViewGrid = icon("view_grid") { line("M8 3.5v17M16 3.5v17M3.5 8h17M3.5 16h17") }

    val ViewStacked = icon("view_stacked") {
        line("M5.35 11.25h4.8a2.6 2.6 0 0 1 2.6 2.6v4.8a2.6 2.6 0 0 1-2.6 2.6h-4.8a2.6 2.6 0 0 1-2.6-2.6v-4.8a2.6 2.6 0 0 1 2.6-2.6z")
        line("M7 11.25V9.85a2.6 2.6 0 0 1 2.6-2.6h4.55a2.6 2.6 0 0 1 2.6 2.6v4.55a2.6 2.6 0 0 1-2.6 2.6H12.75")
        line("M11.25 7.25V5.85a2.6 2.6 0 0 1 2.6-2.6h4.55a2.6 2.6 0 0 1 2.6 2.6v4.55a2.6 2.6 0 0 1-2.6 2.6H16.75")
    }

    /** The deck tray's views: a pile of cards (stacks) and four tiles (grid). */
    val TrayStacks = icon("tray_stacks") { line("M6.5 10.5h11a2 2 0 0 1 2 2v6.5a2 2 0 0 1 -2 2h-11a2 2 0 0 1 -2 -2v-6.5a2 2 0 0 1 2 -2zM4.5 9V8.75a2 2 0 0 1 2-2h11a2 2 0 0 1 2 2V9M6 5.25V5a2 2 0 0 1 2-2h8a2 2 0 0 1 2 2v0.25") }
    val TrayGrid = icon("tray_grid") { line("M5.3 3.5h3.4a1.8 1.8 0 0 1 1.8 1.8v3.4a1.8 1.8 0 0 1 -1.8 1.8h-3.4a1.8 1.8 0 0 1 -1.8 -1.8v-3.4a1.8 1.8 0 0 1 1.8 -1.8z M15.3 3.5h3.4a1.8 1.8 0 0 1 1.8 1.8v3.4a1.8 1.8 0 0 1 -1.8 1.8h-3.4a1.8 1.8 0 0 1 -1.8 -1.8v-3.4a1.8 1.8 0 0 1 1.8 -1.8z M5.3 13.5h3.4a1.8 1.8 0 0 1 1.8 1.8v3.4a1.8 1.8 0 0 1 -1.8 1.8h-3.4a1.8 1.8 0 0 1 -1.8 -1.8v-3.4a1.8 1.8 0 0 1 1.8 -1.8z M15.3 13.5h3.4a1.8 1.8 0 0 1 1.8 1.8v3.4a1.8 1.8 0 0 1 -1.8 1.8h-3.4a1.8 1.8 0 0 1 -1.8 -1.8v-3.4a1.8 1.8 0 0 1 1.8 -1.8z") }

    /** Sample hand: three cards fanned out from a pivot below them (generated by design/icon/sample_hand/fan.py). */
    val SampleHand = icon("sample_hand") { fill("M9.13 5.05 L8.98 5.07 L8.83 5.11 L8.69 5.16 L8.55 5.23 L8.42 5.30 L8.29 5.40 L8.18 5.50 L8.08 5.61 L7.99 5.74 L7.91 5.87 L7.84 6.01 L7.79 6.15 L7.75 6.30 L7.73 6.45 L7.72 6.61 L7.72 16.00 L7.73 16.15 L7.75 16.30 L7.79 16.45 L7.84 16.59 L7.91 16.73 L7.99 16.87 L8.08 16.99 L8.18 17.10 L8.29 17.21 L8.42 17.30 L8.55 17.38 L8.69 17.44 L8.83 17.49 L8.98 17.53 L9.13 17.55 L9.29 17.56 L14.71 17.56 L14.87 17.55 L15.02 17.53 L15.17 17.49 L15.31 17.44 L15.45 17.38 L15.58 17.30 L15.71 17.21 L15.82 17.10 L15.92 16.99 L16.01 16.87 L16.09 16.73 L16.16 16.59 L16.21 16.45 L16.25 16.30 L16.27 16.15 L16.28 16.00 L16.28 6.61 L16.27 6.45 L16.25 6.30 L16.21 6.15 L16.16 6.01 L16.09 5.87 L16.01 5.74 L15.92 5.61 L15.82 5.50 L15.71 5.40 L15.58 5.30 L15.45 5.23 L15.31 5.16 L15.17 5.11 L15.02 5.07 L14.87 5.05 L14.71 5.04 L9.29 5.04Z M2.75 7.23 L2.62 7.32 L2.51 7.42 L2.40 7.53 L2.30 7.65 L2.22 7.77 L2.15 7.91 L2.09 8.05 L2.04 8.20 L2.01 8.35 L2.00 8.50 L2.00 8.66 L2.02 8.81 L2.05 8.96 L2.09 9.11 L5.30 17.93 L5.36 18.07 L5.44 18.21 L5.52 18.33 L5.62 18.45 L5.73 18.56 L5.85 18.66 L5.98 18.74 L6.11 18.81 L6.26 18.87 L6.40 18.92 L6.55 18.94 L6.71 18.96 L6.86 18.96 L7.01 18.94 L7.16 18.91 L7.31 18.87 L8.14 18.57 L8.01 18.51 L7.91 18.45 L7.77 18.37 L7.67 18.30 L7.55 18.21 L7.45 18.13 L7.34 18.03 L7.25 17.94 L7.15 17.83 L7.07 17.73 L6.98 17.61 L6.91 17.51 L6.83 17.38 L6.78 17.27 L6.71 17.13 L6.66 17.02 L6.61 16.87 L6.58 16.75 L6.54 16.61 L6.51 16.48 L6.49 16.33 L6.48 16.21 L6.47 16.06 L6.47 16.00 L6.47 6.61 L6.47 6.54 L6.48 6.39 L6.49 6.27 L6.51 6.12 L6.54 6.00 L6.58 5.85 L6.59 5.81 L3.03 7.10 L2.89 7.16Z M17.42 5.85 L17.46 6.00 L17.49 6.12 L17.51 6.27 L17.52 6.39 L17.53 6.54 L17.53 6.61 L17.53 16.00 L17.53 16.06 L17.52 16.21 L17.51 16.33 L17.49 16.48 L17.46 16.61 L17.42 16.75 L17.39 16.87 L17.34 17.02 L17.29 17.13 L17.22 17.27 L17.17 17.38 L17.09 17.51 L17.02 17.61 L16.93 17.73 L16.85 17.83 L16.75 17.94 L16.66 18.03 L16.55 18.13 L16.45 18.21 L16.33 18.30 L16.23 18.37 L16.09 18.45 L15.99 18.51 L15.86 18.57 L16.69 18.87 L16.84 18.91 L16.99 18.94 L17.14 18.96 L17.29 18.96 L17.45 18.94 L17.60 18.92 L17.74 18.87 L17.89 18.81 L18.02 18.74 L18.15 18.66 L18.27 18.56 L18.38 18.45 L18.48 18.33 L18.56 18.21 L18.64 18.07 L18.70 17.93 L21.91 9.11 L21.95 8.96 L21.98 8.81 L22.00 8.66 L22.00 8.50 L21.99 8.35 L21.96 8.20 L21.91 8.05 L21.85 7.91 L21.78 7.77 L21.70 7.65 L21.60 7.53 L21.49 7.42 L21.38 7.32 L21.25 7.23 L21.11 7.16 L20.97 7.10 L17.41 5.81Z") }

    /** Scan cards: a viewfinder's corners around a card. */
    val Scan = icon("scan") { line("M3.5 8V5.5a2 2 0 0 1 2-2H8M16 3.5h2.5a2 2 0 0 1 2 2V8M20.5 16v2.5a2 2 0 0 1-2 2H16M8 20.5H5.5a2 2 0 0 1-2-2V16M9.6 7.5h4.8a1.1 1.1 0 0 1 1.1 1.1v6.8a1.1 1.1 0 0 1-1.1 1.1H9.6a1.1 1.1 0 0 1-1.1-1.1V8.6a1.1 1.1 0 0 1 1.1-1.1z") }

    /** Three lines, shortest last: group and sort. */
    val Sort = icon("sort") { line("M4 7h16M4 12h11M4 17h6") }

    /** Cardmarket's mark (from Simple Icons, CC0; the brand is Cardmarket's), for links to their shop. */
    val Cardmarket = icon("cardmarket") { fill("M14.837.772c-.45 0-.6.255-.645.366-.044.11-.113.4.213.711l1.54 1.478a.124.124 0 0 1 .002.18L10.021 9.47a.934.934 0 0 0-.274.673.936.936 0 0 0 .289.669l3.977 3.82a.955.955 0 0 0 .664.267v.001c.259 0 .5-.1.68-.281l5.815-5.853a.142.142 0 0 1 .103-.042c.023 0 .065.005.1.04l1.54 1.478c.198.19.383.23.504.23.277 0 .577-.217.577-.691L24 1.726a.951.951 0 0 0-.95-.95zm-8.06.793-2.351.461s-.365.064-.606.428c-.192.286-.124.616-.124.616l3.082 14.66V1.566ZM2.843 4.907v.001L.52 5.752s-.308.106-.445.452c-.15.385-.03.634-.03.634L6.04 23.224h.86C6.559 21.8 2.843 4.907 2.843 4.907ZM23.31 12.63a.59.59 0 0 0-.417.175l-6.716 6.787a.976.976 0 0 0-.287.706c.004.267.11.515.303.7l1.084 1.046-7.668-.006.005-7.574 2.473 2.494a.592.592 0 0 0 .835.004.59.59 0 0 0 .004-.835l-3.2-3.227c-.246-.25-.562-.33-.843-.214-.282.116-.45.396-.45.747l-.006 8.794c0 .266.103.515.291.703a.986.986 0 0 0 .702.291l8.92.007v-.002c.354 0 .633-.168.747-.45.114-.283.03-.599-.224-.845l-1.708-1.647 6.578-6.648a.591.591 0 0 0-.005-.835.589.589 0 0 0-.418-.17z") }
    /** Cardmarket's brand blue. */
    val CardmarketBlue = Color(0xFF012169)
}
