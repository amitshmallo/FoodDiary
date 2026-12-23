package com.shmallo.fooddiary.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.shmallo.fooddiary.stats.DayStatus

private val Green = Color(0xFF2E7D5B)

/** Status colors, reserved for day status. Always shown with a text or icon too, never color alone. */
@Immutable
data class StatusColors(val good: Color, val warning: Color, val bad: Color, val onStatus: Color)

private val LightStatus = StatusColors(good = Color(0xFF2E9D5B), warning = Color(0xFFE0A100), bad = Color(0xFFD6453D), onStatus = Color.White)
private val DarkStatus = StatusColors(good = Color(0xFF4CC38A), warning = Color(0xFFF2C14E), bad = Color(0xFFF2726A), onStatus = Color(0xFF111111))

val LocalStatusColors = staticCompositionLocalOf { LightStatus }

@Composable
fun statusColor(s: DayStatus): Color? {
    val c = LocalStatusColors.current
    return when (s) {
        DayStatus.ON_GOAL -> c.good
        DayStatus.UNDER_MAINTENANCE -> c.warning
        DayStatus.OVER -> c.bad
        DayStatus.NONE -> null
    }
}

@Composable
fun FoodDiaryTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val ctx = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> darkColorScheme(primary = Color(0xFF7FD8A8))
        else -> lightColorScheme(primary = Green)
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalStatusColors provides if (dark) DarkStatus else LightStatus) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
