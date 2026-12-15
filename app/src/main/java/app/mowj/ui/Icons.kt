package app.mowj.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import app.mowj.ui.theme.LocalMowj
import kotlin.math.PI
import kotlin.math.sin

/* Hand-drawn vector icons — keeps the APK small and the line weight consistent. */

@Composable
fun WaveGlyph(tint: Color? = null) {
    val p = LocalMowj.current
    val c = tint ?: p.primary
    Canvas(Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        for (row in 0..1) {
            val path = Path()
            val yBase = h * (0.38f + row * 0.30f)
            var x = 0f
            while (x <= w) {
                val y = yBase + sin((x / w * 2f + row * 0.5f) * 2f * PI).toFloat() * h * 0.09f
                if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y)
                x += 1f
            }
            drawPath(
                path, c.copy(alpha = if (row == 0) 1f else 0.55f),
                style = Stroke(width = w * 0.10f, cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
fun SunIcon(tint: Color) {
    Canvas(Modifier.size(19.dp)) {
        val c = size.minDimension / 2f
        val r = c * 0.38f
        drawCircle(tint, r, Offset(c, c), style = Stroke(width = c * 0.16f))
        for (i in 0 until 8) {
            val a = i * PI.toFloat() / 4f
            val inner = r * 1.55f
            val outer = r * 2.05f
            drawLine(
                tint,
                Offset(c + inner * kotlin.math.cos(a), c + inner * sin(a)),
                Offset(c + outer * kotlin.math.cos(a), c + outer * sin(a)),
                strokeWidth = c * 0.14f, cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun MoonIcon(tint: Color) {
    Canvas(Modifier.size(19.dp)) {
        val c = size.minDimension / 2f
        val path = Path().apply {
            addArc(
                androidx.compose.ui.geometry.Rect(c - c * 0.62f, c - c * 0.62f, c + c * 0.62f, c + c * 0.62f),
                40f, 300f
            )
        }
        drawPath(path, tint, style = Stroke(width = c * 0.16f, cap = StrokeCap.Round))
    }
}

@Composable
fun SlidersIcon(tint: Color) {
    val bg = LocalMowj.current.bgA
    Canvas(Modifier.size(19.dp)) {
        val w = size.width
        val h = size.height
        val sw = w * 0.09f
        listOf(0.30f, 0.70f).forEachIndexed { i, y ->
            drawLine(tint, Offset(w * 0.10f, h * y), Offset(w * 0.90f, h * y), sw, StrokeCap.Round)
            val kx = if (i == 0) w * 0.66f else w * 0.34f
            drawCircle(
                if (i == 0) tint else bg,
                w * 0.11f, Offset(kx, h * y),
                style = Stroke(width = sw * 1.1f)
            )
        }
    }
}

@Composable
fun ChevronIcon(tint: Color) {
    Canvas(Modifier.size(13.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.18f, h * 0.36f)
            lineTo(w * 0.5f, h * 0.68f)
            lineTo(w * 0.82f, h * 0.36f)
        }
        drawPath(path, tint, style = Stroke(width = w * 0.16f, cap = StrokeCap.Round))
    }
}

@Composable
fun NavIcon(index: Int, tint: Color) {
    Canvas(Modifier.size(19.dp)) {
        val w = size.width
        val h = size.height
        val sw = w * 0.11f
        when (index) {
            0 -> { // home
                val path = Path().apply {
                    moveTo(w * 0.12f, h * 0.48f)
                    lineTo(w * 0.5f, h * 0.14f)
                    lineTo(w * 0.88f, h * 0.48f)
                    lineTo(w * 0.88f, h * 0.88f)
                    lineTo(w * 0.60f, h * 0.88f)
                    lineTo(w * 0.60f, h * 0.62f)
                    lineTo(w * 0.40f, h * 0.62f)
                    lineTo(w * 0.40f, h * 0.88f)
                    lineTo(w * 0.12f, h * 0.88f)
                    close()
                }
                drawPath(path, tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            }
            1 -> { // globe
                val r = w * 0.38f
                drawCircle(tint, r, Offset(w / 2, h / 2), style = Stroke(width = sw))
                drawLine(tint, Offset(w / 2 - r, h / 2), Offset(w / 2 + r, h / 2), sw)
                drawOval(
                    tint,
                    topLeft = Offset(w / 2 - r * 0.45f, h / 2 - r),
                    size = androidx.compose.ui.geometry.Size(r * 0.9f, r * 2),
                    style = Stroke(width = sw * 0.8f)
                )
            }
            2 -> { // bars
                val hs = listOf(0.34f, 0.62f, 0.44f, 0.72f)
                hs.forEachIndexed { i, hh ->
                    val x = w * (0.18f + i * 0.22f)
                    drawLine(tint, Offset(x, h * 0.80f), Offset(x, h * (0.80f - hh * 0.75f)), sw, StrokeCap.Round)
                }
            }
            else -> { // sliders
                listOf(0.32f, 0.72f).forEachIndexed { i, y ->
                    drawLine(tint, Offset(w * 0.12f, h * y), Offset(w * 0.88f, h * y), sw, StrokeCap.Round)
                    drawCircle(
                        tint, w * 0.09f,
                        Offset(if (i == 0) w * 0.62f else w * 0.38f, h * y),
                        style = Stroke(width = sw)
                    )
                }
            }
        }
    }
}
