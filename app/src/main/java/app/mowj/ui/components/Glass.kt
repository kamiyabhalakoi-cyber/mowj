package app.mowj.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.mowj.ui.theme.LocalMowj
import kotlin.math.PI
import kotlin.math.sin

/** Glass surface: gradient fill, hairline border, soft accent shadow. */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    radius: Dp = 22.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val p = LocalMowj.current
    Box(
        modifier = modifier
            .shadow(
                elevation = 12.dp,
                shape = RoundedCornerShape(radius),
                ambientColor = p.primary.copy(alpha = 0.16f),
                spotColor = p.primary.copy(alpha = 0.20f)
            )
            .clip(RoundedCornerShape(radius))
            .background(Brush.verticalGradient(listOf(p.glassTop, p.glassBottom)))
            .border(BorderStroke(1.dp, p.glassLine), RoundedCornerShape(radius)),
        content = content
    )
}

/**
 * Button with a living wavy edge. The outline scrolls; on press it flattens and
 * the whole control squashes, then springs back.
 */
@Composable
fun WavyEdge(
    phase: Float,
    selected: Boolean,
    modifier: Modifier = Modifier,
    amplitudeDp: Float = 2.4f
) {
    val p = LocalMowj.current
    Canvas(modifier.fillMaxSize()) {
        val amp = amplitudeDp.dp.toPx()
        val w = size.width
        val h = size.height
        val path = Path()
        val steps = 72

        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val x = w * t
            val y = amp * sin((t * 3f + phase) * 2f * PI).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        for (i in steps downTo 0) {
            val t = i.toFloat() / steps
            val x = w * t
            val y = h + amp * sin((t * 3f - phase + 0.35f) * 2f * PI).toFloat()
            path.lineTo(x, y)
        }
        path.close()

        drawPath(path = path, brush = Brush.verticalGradient(listOf(p.glassTop, p.glassBottom)))
        if (selected) {
            drawPath(
                path = path,
                brush = Brush.horizontalGradient(
                    listOf(p.primaryLow.copy(alpha = 0.34f), p.primaryHigh.copy(alpha = 0.14f))
                )
            )
        }
        drawPath(path = path, color = p.glassLine, style = Stroke(width = 1.2f.dp.toPx()))
    }
}

/** Endless 0..1 driver for wave phases. */
@Composable
fun rememberWavePhase(periodMs: Int = 7_000, label: String = "phase"): Float {
    val t = rememberInfiniteTransition(label = label)
    val v by t.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(periodMs, easing = LinearEasing), RepeatMode.Restart),
        label = label + "v"
    )
    return v
}

/** Small expanding ring drawn on tap. */
@Composable
fun TapRing(progress: Float, color: Color, modifier: Modifier = Modifier) {
    if (progress <= 0f || progress >= 1f) return
    Canvas(modifier.fillMaxSize()) {
        val r = size.minDimension / 2f * (0.70f + 0.90f * progress)
        drawCircle(
            color = color.copy(alpha = 0.55f * (1f - progress)),
            radius = r,
            center = Offset(size.width / 2f, size.height / 2f),
            style = Stroke(width = 1.6f.dp.toPx())
        )
    }
}
