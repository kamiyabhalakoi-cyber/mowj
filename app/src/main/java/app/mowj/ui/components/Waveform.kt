package app.mowj.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import app.mowj.ui.theme.LocalMowj
import kotlin.math.PI
import kotlin.math.sin

/**
 * Three stacked sine layers = the live-traffic waveform.
 * Amplitude/speed follow the connection state so the line visibly "wakes up".
 */
@Composable
fun Waveform(
    state: Int, // 0 offline, 1 connecting, 2 online
    modifier: Modifier = Modifier
) {
    val p = LocalMowj.current
    val t = rememberInfiniteTransition(label = "wave")
    val phase by t.animateFloat(
        0f, 1f,
        infiniteRepeatable(
            tween(
                when (state) {
                    2 -> 4_200
                    1 -> 6_000
                    else -> 14_000
                }, easing = LinearEasing
            )
        ),
        label = "wavePhase"
    )

    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val amp = when (state) {
                2 -> size.height * 0.30f
                1 -> size.height * 0.19f
                else -> size.height * 0.07f
            }
            val mid = size.height * 0.58f
            val w = size.width

            data class Layer(val k: Float, val off: Float, val lw: Float, val a: Float, val dir: Float)

            val layers = listOf(
                Layer(1.0f, 0f, 2.4f, 0.95f, 1f),
                Layer(0.72f, 0.9f, 1.5f, 0.44f, -1.35f),
                Layer(1.35f, 1.9f, 1.0f, 0.22f, 1.9f)
            )

            layers.forEach { L ->
                val path = Path()
                var x = 0f
                while (x <= w) {
                    val nx = x / w
                    // taper at the edges so the wave fades into the card
                    val env = sin(PI * nx).toFloat().let { it * it }.let { it * it * 0.35f + it * 0.65f }
                    val y = mid +
                        (sin(nx * 7.2f + phase * 2 * PI * L.dir + L.off) * amp * L.k * env).toFloat() +
                        (sin(nx * 15.5f - phase * 2 * PI * 1.7 * L.dir) * amp * 0.28f * L.k * env).toFloat() +
                        (sin(nx * 3.1f + phase * 2 * PI * 0.6 * L.dir) * amp * 0.34f * env).toFloat()
                    val yf = mid + (y - mid)
                    if (x == 0f) path.moveTo(x, yf) else path.lineTo(x, yf)
                    x += 2f
                }
                drawPath(
                    path = path,
                    brush = Brush.horizontalGradient(
                        listOf(p.third, p.primary, p.primaryHigh, p.primary)
                    ),
                    alpha = L.a * if (state == 2) 1f else 0.62f,
                    style = Stroke(width = L.lw, cap = StrokeCap.Round)
                )
            }

            // baseline
            drawLine(
                color = p.ink3.copy(alpha = 0.18f),
                start = Offset(0f, size.height - 1f),
                end = Offset(w, size.height - 1f),
                strokeWidth = 1f
            )
        }
    }
}
