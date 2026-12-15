package app.mowj.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class MowjPalette(
    val primary: Color,
    val primaryLow: Color,
    val primaryHigh: Color,
    val second: Color,
    val third: Color,
    val ink: Color,
    val ink2: Color,
    val ink3: Color,
    val bgA: Color,
    val bgB: Color,
    val bgC: Color,
    val glassTop: Color,
    val glassBottom: Color,
    val glassLine: Color,
    val glassSoft: Color,
    val blobAlpha: Float,
    val isDark: Boolean
)

val LightPalette = MowjPalette(
    primary = Color(0xFF0B8F76),
    primaryLow = Color(0xFF0DB396),
    primaryHigh = Color(0xFF35D9B4),
    second = Color(0xFFF79E1B),
    third = Color(0xFFF2569B),
    ink = Color(0xFF14202A),
    ink2 = Color(0xFF566A76),
    ink3 = Color(0xFF8698A3),
    bgA = Color(0xFFEDF9F6),
    bgB = Color(0xFFDFF4EA),
    bgC = Color(0xFFFDF7EC),
    glassTop = Color(0xCCFFFFFF),
    glassBottom = Color(0x66FFFFFF),
    glassLine = Color(0xD9FFFFFF),
    glassSoft = Color(0x7AFFFFFF),
    blobAlpha = 0.55f,
    isDark = false
)

val DarkPalette = MowjPalette(
    primary = Color(0xFF3BE0BE),
    primaryLow = Color(0xFF16BFA0),
    primaryHigh = Color(0xFF7BF0D8),
    second = Color(0xFFFBB03B),
    third = Color(0xFFF873AA),
    ink = Color(0xFFEAF4F2),
    ink2 = Color(0xFFAEC0C6),
    ink3 = Color(0xFF7D9099),
    bgA = Color(0xFF08161A),
    bgB = Color(0xFF0C2027),
    bgC = Color(0xFF060D14),
    glassTop = Color(0x24FFFFFF),
    glassBottom = Color(0x08FFFFFF),
    glassLine = Color(0x24FFFFFF),
    glassSoft = Color(0x12FFFFFF),
    blobAlpha = 0.42f,
    isDark = true
)

/** Accent presets shown in the tweaks row. */
enum class Accent(val label: String, val hue: Float) {
    TEAL("فیروزه‌ای", 168f),
    LIME("لیمویی", 96f),
    MANGO("انبه", 28f),
    MAGENTA("سرخابی", 342f),
    BLUE("آبی", 212f)
}

fun paletteFor(dark: Boolean, accent: Accent): MowjPalette {
    val base = if (dark) DarkPalette else LightPalette
    if (accent == Accent.TEAL) return base
    val shift = accent.hue - 168f
    return base.copy(
        primary = rotateHue(base.primary, shift),
        primaryLow = rotateHue(base.primaryLow, shift),
        primaryHigh = rotateHue(base.primaryHigh, shift)
    )
}

private fun rotateHue(c: Color, deg: Float): Color {
    // pure-Kotlin HSV rotation: no android.graphics dependency, so this is
    // unit-testable on the JVM and works identically on every platform
    val r = c.red
    val g = c.green
    val b = c.blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    var hue = when {
        delta == 0f -> 0f
        max == r -> 60f * (((g - b) / delta) % 6f)
        max == g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }
    hue = (hue + deg + 360f) % 360f
    val sat = if (max == 0f) 0f else delta / max
    return hsvToColor(hue, sat, max, c.alpha)
}

/** HSV→RGB without android.graphics, alpha preserved. */
private fun hsvToColor(h: Float, s: Float, v: Float, alpha: Float): Color {
    val c = v * s
    val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
    val m = v - c
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(r1 + m, g1 + m, b1 + m, alpha)
}
