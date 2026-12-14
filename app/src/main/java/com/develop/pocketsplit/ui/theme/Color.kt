package com.develop.pocketsplit.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Colores con significado financiero. No forman parte de [androidx.compose.material3.ColorScheme],
 * por eso se exponen aparte. Nunca deben ser el único indicador: los importes llevan signo.
 */
@Immutable
data class FinanceColors(
    val income: Color,
    val expense: Color
)

internal val LightFinanceColors = FinanceColors(income = Color(0xFF1B5E20), expense = Color(0xFFB3261E))
internal val DarkFinanceColors = FinanceColors(income = Color(0xFF81C784), expense = Color(0xFFF2B8B5))
internal val HighContrastLightFinanceColors = FinanceColors(income = Color(0xFF0B4A12), expense = Color(0xFF8C0009))
internal val HighContrastDarkFinanceColors = FinanceColors(income = Color(0xFFA5E8A9), expense = Color(0xFFFFB4AB))

val LocalFinanceColors = staticCompositionLocalOf { LightFinanceColors }

/** Acceso cómodo: `MaterialTheme.financeColors.income`. */
val MaterialTheme.financeColors: FinanceColors
    @Composable
    @ReadOnlyComposable
    get() = LocalFinanceColors.current