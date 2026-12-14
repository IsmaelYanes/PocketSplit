package com.develop.pocketsplit.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.develop.pocketsplit.model.AppSettings

/** `true` si el usuario pidió reducir las animaciones. Las pantallas deben respetarlo. */
val LocalReduceMotion = staticCompositionLocalOf { false }

@Composable
fun PocketSplitTheme(
    settings: AppSettings = AppSettings(),
    darkTheme: Boolean = settings.themeMode.isDark(isSystemInDarkTheme()),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current

    val colorScheme = when {
        // El alto contraste tiene prioridad: los colores dinámicos no garantizan contraste.
        settings.highContrast ->
            if (darkTheme) HighContrastDarkColorScheme else HighContrastLightColorScheme

        settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val financeColors = when {
        settings.highContrast ->
            if (darkTheme) HighContrastDarkFinanceColors else HighContrastLightFinanceColors

        darkTheme -> DarkFinanceColors
        else -> LightFinanceColors
    }

    // La escala se multiplica por la fuente del sistema: respeta lo que ya eligió el usuario
    // en Android y le permite ampliarlo todavía más desde la app (WCAG 1.4.4).
    val systemDensity = LocalDensity.current
    val density = remember(systemDensity, settings.textScale) {
        Density(
            density = systemDensity.density,
            fontScale = systemDensity.fontScale * settings.textScale.factor
        )
    }

    CompositionLocalProvider(
        LocalDensity provides density,
        LocalFinanceColors provides financeColors,
        LocalReduceMotion provides settings.reduceMotion
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}