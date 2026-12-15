package app.mowj.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.mowj.R

val LocalMowj = staticCompositionLocalOf { LightPalette }

/** Vazirmatn, bundled so Persian renders identically on every device. */
val MowjFont = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold)
)

private val MowjType = Typography(
    displaySmall = TextStyle(fontFamily = MowjFont, fontWeight = FontWeight.Bold, fontSize = 23.sp),
    titleLarge = TextStyle(fontFamily = MowjFont, fontWeight = FontWeight.Bold, fontSize = 17.sp),
    titleMedium = TextStyle(fontFamily = MowjFont, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp),
    bodyLarge = TextStyle(fontFamily = MowjFont, fontWeight = FontWeight.Normal, fontSize = 13.sp),
    bodyMedium = TextStyle(fontFamily = MowjFont, fontWeight = FontWeight.Normal, fontSize = 12.sp),
    labelSmall = TextStyle(fontFamily = MowjFont, fontWeight = FontWeight.Normal, fontSize = 10.sp),
    labelMedium = TextStyle(fontFamily = MowjFont, fontWeight = FontWeight.Medium, fontSize = 11.sp)
)

@Composable
fun MowjTheme(
    dark: Boolean,
    accent: Accent,
    content: @Composable () -> Unit
) {
    val p = paletteFor(dark, accent)
    val scheme = if (dark) {
        darkColorScheme(
            primary = p.primary, onPrimary = p.bgA,
            background = p.bgA, onBackground = p.ink,
            surface = p.bgB, onSurface = p.ink
        )
    } else {
        lightColorScheme(
            primary = p.primary, onPrimary = p.glassTop,
            background = p.bgA, onBackground = p.ink,
            surface = p.bgB, onSurface = p.ink
        )
    }
    CompositionLocalProvider(LocalMowj provides p) {
        MaterialTheme(colorScheme = scheme, typography = MowjType, content = content)
    }
}
