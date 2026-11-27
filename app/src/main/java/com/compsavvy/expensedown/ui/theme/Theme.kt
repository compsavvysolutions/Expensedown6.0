package com.compsavvy.expensedown.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val Blue = Color(0xFF054AFD)
val Navy = Color(0xFF060F30)
val DeepBlue = Color(0xFF0B2A8F)
val ExpenseRed = Color(0xFFE5484D)
val IncomeGreen = Color(0xFF1FA971)
val Amber = Color(0xFFF5A524)

val HeaderBrush = Brush.linearGradient(listOf(Navy, DeepBlue, Blue))

private val LightColors = lightColorScheme(
    primary = Blue, onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6FF), onPrimaryContainer = Navy,
    secondary = Color(0xFF0B7A75), onSecondary = Color.White,
    background = Color(0xFFF4F6FC), onBackground = Navy,
    surface = Color.White, onSurface = Navy,
    surfaceVariant = Color(0xFFE8ECF8), onSurfaceVariant = Color(0xFF4A5478),
    outline = Color(0xFFB8C0DA), error = ExpenseRed
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7AA2FF), onPrimary = Navy,
    primaryContainer = Color(0xFF12265E), onPrimaryContainer = Color(0xFFDCE6FF),
    secondary = Color(0xFF55D6CE), onSecondary = Navy,
    background = Color(0xFF070B1C), onBackground = Color(0xFFE8ECFA),
    surface = Color(0xFF101733), onSurface = Color(0xFFE8ECFA),
    surfaceVariant = Color(0xFF1B2447), onSurfaceVariant = Color(0xFFA7B1D6),
    outline = Color(0xFF39446F), error = Color(0xFFFF6B70)
)

private val AppShapes = Shapes(
    small = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(26.dp)
)

@Composable
fun ExpenseTheme(mode: Int = 0, content: @Composable () -> Unit) {
    val dark = when (mode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, shapes = AppShapes, content = content)
}
