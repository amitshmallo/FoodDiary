package com.shmallo.fooddiary.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shmallo.fooddiary.R
import com.shmallo.fooddiary.stats.DayStatus

/** The brand: vivid violet + warm coral/amber energy + mint success. */
object Brand {
    val Violet = Color(0xFF6C4CF1)
    val Purple = Color(0xFF9B4CF1)
    val Pink = Color(0xFFFF5FA2)
    val Coral = Color(0xFFFF7A45)
    val Amber = Color(0xFFFFB020)
    val Gold = Color(0xFFFFD24D)
    val Mint = Color(0xFF12B886)
    val Aqua = Color(0xFF38D9C0)
    val Sky = Color(0xFF3BA9FF)
    val Rose = Color(0xFFF0506E)

    val hero = Brush.linearGradient(listOf(Violet, Purple, Pink))
    val fire = Brush.linearGradient(listOf(Amber, Coral, Color(0xFFFF4D6D)))
    val xp = Brush.horizontalGradient(listOf(Gold, Amber, Coral))
    val fresh = Brush.linearGradient(listOf(Mint, Aqua))
    val ocean = Brush.linearGradient(listOf(Sky, Violet))
    val gold = Brush.linearGradient(listOf(Gold, Amber))
}

@OptIn(ExperimentalTextApi::class)
private fun nunito(weight: Int) = Font(
    R.font.nunito,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val Nunito = FontFamily(listOf(400, 500, 600, 700, 800, 900).map { nunito(it) })

private fun TextStyle.n(w: FontWeight) = copy(fontFamily = Nunito, fontWeight = w)

private val base = Typography()
private val AppTypography = Typography(
    displayLarge = base.displayLarge.n(FontWeight.Black),
    displayMedium = base.displayMedium.n(FontWeight.Black),
    displaySmall = base.displaySmall.n(FontWeight.Black),
    headlineLarge = base.headlineLarge.n(FontWeight.ExtraBold),
    headlineMedium = base.headlineMedium.n(FontWeight.ExtraBold),
    headlineSmall = base.headlineSmall.n(FontWeight.ExtraBold),
    titleLarge = base.titleLarge.n(FontWeight.ExtraBold),
    titleMedium = base.titleMedium.n(FontWeight.Bold),
    titleSmall = base.titleSmall.n(FontWeight.Bold),
    bodyLarge = base.bodyLarge.n(FontWeight.Medium),
    bodyMedium = base.bodyMedium.n(FontWeight.Medium),
    bodySmall = base.bodySmall.n(FontWeight.Medium),
    labelLarge = base.labelLarge.n(FontWeight.Bold),
    labelMedium = base.labelMedium.n(FontWeight.Bold),
    labelSmall = base.labelSmall.n(FontWeight.Bold),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

private val Light = lightColorScheme(
    primary = Brand.Violet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE9E3FF),
    onPrimaryContainer = Color(0xFF21005D),
    secondary = Brand.Coral,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE6DA),
    onSecondaryContainer = Color(0xFF3A1200),
    tertiary = Brand.Mint,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCDF6E8),
    onTertiaryContainer = Color(0xFF00382A),
    error = Brand.Rose,
    background = Color(0xFFF5F3FF),
    onBackground = Color(0xFF1B1530),
    surface = Color(0xFFF5F3FF),
    onSurface = Color(0xFF1B1530),
    surfaceVariant = Color(0xFFEAE6FA),
    onSurfaceVariant = Color(0xFF5F5878),
    outline = Color(0xFFB9B2D3),
    outlineVariant = Color(0xFFE1DCF3),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBFAFF),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF1EEFF),
    surfaceContainerHighest = Color(0xFFEAE6FA),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFA996FF),
    onPrimary = Color(0xFF1D0B66),
    primaryContainer = Color(0xFF3B2A8F),
    onPrimaryContainer = Color(0xFFE9E3FF),
    secondary = Color(0xFFFF9466),
    onSecondary = Color(0xFF3A1200),
    secondaryContainer = Color(0xFF5A2A14),
    onSecondaryContainer = Color(0xFFFFE6DA),
    tertiary = Color(0xFF3DDBA4),
    onTertiary = Color(0xFF00382A),
    tertiaryContainer = Color(0xFF0B4D3B),
    onTertiaryContainer = Color(0xFFCDF6E8),
    error = Color(0xFFFF7A90),
    background = Color(0xFF100D1C),
    onBackground = Color(0xFFEDE9FF),
    surface = Color(0xFF100D1C),
    onSurface = Color(0xFFEDE9FF),
    surfaceVariant = Color(0xFF2A2445),
    onSurfaceVariant = Color(0xFFBDB5DA),
    outline = Color(0xFF5F5878),
    outlineVariant = Color(0xFF332C52),
    surfaceContainerLowest = Color(0xFF0B0915),
    surfaceContainerLow = Color(0xFF16122A),
    surfaceContainer = Color(0xFF1C1733),
    surfaceContainerHigh = Color(0xFF241E40),
    surfaceContainerHighest = Color(0xFF2A2445),
)

/** Status colors, reserved for day status. Always shown with a text or icon too, never color alone. */
@Immutable
data class StatusColors(val good: Color, val warning: Color, val bad: Color, val low: Color, val onStatus: Color)

private val LightStatus = StatusColors(good = Brand.Mint, warning = Color(0xFFF59F00), bad = Brand.Rose, low = Brand.Sky, onStatus = Color.White)
private val DarkStatus = StatusColors(good = Color(0xFF3DDBA4), warning = Color(0xFFFFC145), bad = Color(0xFFFF7A90), low = Color(0xFF6BC1FF), onStatus = Color(0xFF111111))

val LocalStatusColors = staticCompositionLocalOf { LightStatus }

@Composable
fun statusColor(s: DayStatus): Color? {
    val c = LocalStatusColors.current
    return when (s) {
        DayStatus.ON_GOAL -> c.good
        DayStatus.UNDER_MAINTENANCE -> c.warning
        DayStatus.OVER -> c.bad
        DayStatus.TOO_LOW -> c.low
        DayStatus.NONE -> null
    }
}

@Composable
fun FoodDiaryTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    CompositionLocalProvider(LocalStatusColors provides if (dark) DarkStatus else LightStatus) {
        MaterialTheme(
            colorScheme = if (dark) Dark else Light,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
