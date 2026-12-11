package com.develop.pocketsplit.model

/** Tema de color elegido por el usuario. */
enum class ThemeMode {
    SYSTEM, LIGHT, DARK;

    fun isDark(systemInDarkTheme: Boolean): Boolean = when (this) {
        SYSTEM -> systemInDarkTheme
        LIGHT -> false
        DARK -> true
    }
}

/** Factor que se multiplica por el tamaño de fuente para aumentar letra del sistema */
enum class TextScale(val factor: Float) {
    NORMAL(1.0f),
    LARGE(1.15f),
    EXTRA_LARGE(1.3f),
    MAXIMUM(1.5f)
}

/** Preferencias de apariencia y accesibilidad de la app. */
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val highContrast: Boolean = false,
    val textScale: TextScale = TextScale.NORMAL,
    val reduceMotion: Boolean = false
)