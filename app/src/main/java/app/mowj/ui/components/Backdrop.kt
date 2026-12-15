package app.mowj.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import app.mowj.ui.theme.LocalMowj
import kotlin.math.PI
import kotlin.math.sin

/**
 * Blurred, slowly drifting gooey blobs behind the whole app.
 * Radial gradients instead of blur effects so it stays cheap on API 24.
 */
@Composable
fun LiquidBackdrop(modifier: Modifier = Modifier) {
    val p = LocalMowj.current
    val t = rememberInfiniteTransition(label = "backdrop")

    val d1 by t.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(26_000, easing = LinearEasing), RepeatMode.Restart),
        label = "d1"
    )
    val d2 by t.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(31_000, easing = LinearEasing), RepeatMode.Restart),
        label = "d2"
    )
    val d3 by t.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(36_000, easing = LinearEasing), RepeatMode.Restart),
        label = "d3"
    )

    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val big = maxOf(w, h)

        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                Brush.radialGradient(
                    colors = listOf(p.bgB, Color.Transparent),
                    center = Offset(w * 0.82f, -h * 0.05f),
                    radius = big * 0.95f
                )
            )
            drawRect(
                Brush.radialGradient(
                    colors = listOf(p.bgC, Color.Transparent),
                    center = Offset(w * 0.05f, h * 1.02f),
                    radius = big * 0.9f
                )
            )

            fun blob(cx: Float, cy: Float, r: Float, c: Color, phase: Float) {
                val x = cx + sin(phase * 2 * PI).toFloat() * big * 0.06f
                val y = cy + sin(phase * 2 * PI + 1.2).toFloat() * big * 0.05f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(c.copy(alpha = 0.85f * p.blobAlpha), Color.Transparent),
                        center = Offset(x, y),
                        radius = r
                    ),
                    radius = r,
                    center = Offset(x, y)
                )
            }

            blob(w * 0.08f, h * 0.06f, big * 0.52f, p.primaryHigh, d1)
            blob(w * 0.95f, h * 0.42f, big * 0.44f, p.second, d2 + 0.33f)
            blob(w * 0.35f, h * 0.98f, big * 0.48f, p.third, d3 + 0.66f)
        }
    }
}

/**
 * The hero orb: gradient sphere, specular sheen, sweeping progress ring and a
 * pulsing halo whose intensity tracks the connection state.
 */
@Composable
fun LiquidOrb(
    state: Int, // 0 offline, 1 connecting, 2 online
    modifier: Modifier = Modifier
) {
    val p = LocalMowj.current
    val t = rememberInfiniteTransition(label = "orb")

    val morph by t.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(11_000, easing = LinearEasing), RepeatMode.Restart),
        label = "morph"
    )
    val spin by t.animateFloat(
        0f, 360f,
        infiniteRepeatable(
            tween(
                durationMillis = when (state) {
                    1 -> 1_100
                    2 -> 3_400
                    else -> 9_000
                },
                easing = LinearEasing
            ),
            RepeatMode.Restart
        ),
        label = "spin"
    )
    val haloPulse by t.animateFloat(
        1f, 1.13f,
        infiniteRepeatable(tween(1_500), RepeatMode.Reverse),
        label = "halo"
    )

    val haloAlpha = when (state) {
        2 -> 0.62f
        1 -> 0.45f
        else -> 0.28f
    }

    Canvas(modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension / 2f
        val m = morph

        val hr = r * (if (state == 1) haloPulse else 1.05f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(p.primaryLow.copy(alpha = haloAlpha), Color.Transparent),
                center = Offset(cx, cy),
                radius = hr
            ),
            radius = hr,
            center = Offset(cx, cy)
        )

        val bodyR = r * (0.965f + 0.012f * sin(m * 2f * PI).toFloat())
        drawCircle(
            brush = Brush.radialGradient(
                colors = if (state == 2) {
                    listOf(p.primaryHigh, p.primaryLow, p.primary)
                } else {
                    listOf(p.primaryLow, p.primary, p.primaryHigh)
                },
                center = Offset(cx - r * 0.30f, cy - r * 0.38f),
                radius = bodyR * 1.35f
            ),
            radius = bodyR,
            center = Offset(cx, cy)
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    p.second.copy(alpha = if (state == 2) 0.42f else 0.18f),
                    Color.Transparent
                ),
                center = Offset(cx + r * 0.42f, cy + r * 0.52f),
                radius = bodyR * 0.75f
            ),
            radius = bodyR * 0.75f,
            center = Offset(cx + r * 0.42f, cy + r * 0.52f)
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.55f), Color.Transparent),
                center = Offset(cx - r * 0.32f, cy - r * 0.40f),
                radius = bodyR * 0.58f
            ),
            radius = bodyR * 0.58f,
            center = Offset(cx - r * 0.32f, cy - r * 0.40f)
        )

        val ringR = bodyR - 2.5f.dp.toPx()
        drawArc(
            brush = Brush.sweepGradient(
                listOf(
                    Color.Transparent,
                    if (state == 1) p.second else p.primaryHigh,
                    p.primary,
                    Color.Transparent
                ),
                center = Offset(cx, cy)
            ),
            startAngle = spin,
            sweepAngle = if (state == 0) 120f else 250f,
            useCenter = false,
            topLeft = Offset(cx - ringR, cy - ringR),
            size = Size(ringR * 2, ringR * 2),
            style = Stroke(width = 2.6f.dp.toPx(), cap = StrokeCap.Round),
            alpha = if (state == 0) 0.40f else 0.95f
        )
    }
}
