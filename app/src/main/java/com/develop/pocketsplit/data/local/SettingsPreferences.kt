package com.develop.pocketsplit.data.local

import android.content.Context
import com.develop.pocketsplit.model.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Preferencias de apariencia y accesibilidad.
 *
 * Se usa SharedPreferences (igual que [SessionPreferences]) porque la lectura inicial debe ser
 * síncrona: el tema se aplica en el primer frame y no puede parpadear con el tema equivocado.
 */
class SettingsPreferences(context: Context) {

    private val prefs =
        context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    @Synchronized
    fun update(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_settings.value)
        prefs.edit()
            .putString(KEY_THEME_MODE, updated.themeMode.name)
            .putBoolean(KEY_DYNAMIC_COLOR, updated.dynamicColor)
            .putBoolean(KEY_HIGH_CONTRAST, updated.highContrast)
            .putString(KEY_TEXT_SCALE, updated.textScale.name)
            .putBoolean(KEY_REDUCE_MOTION, updated.reduceMotion)
            .apply()
        _settings.value = updated
    }

    fun reset() = update { AppSettings() }

    private fun read(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            themeMode = readEnum(KEY_THEME_MODE, defaults.themeMode),
            dynamicColor = prefs.getBoolean(KEY_DYNAMIC_COLOR, defaults.dynamicColor),
            highContrast = prefs.getBoolean(KEY_HIGH_CONTRAST, defaults.highContrast),
            textScale = readEnum(KEY_TEXT_SCALE, defaults.textScale),
            reduceMotion = prefs.getBoolean(KEY_REDUCE_MOTION, defaults.reduceMotion)
        )
    }

    private inline fun <reified T : Enum<T>> readEnum(key: String, default: T): T {
        val stored = prefs.getString(key, null)
        return enumValues<T>().firstOrNull { it.name == stored } ?: default
    }

    private companion object {
        const val FILE_NAME = "settings"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_DYNAMIC_COLOR = "dynamic_color"
        const val KEY_HIGH_CONTRAST = "high_contrast"
        const val KEY_TEXT_SCALE = "text_scale"
        const val KEY_REDUCE_MOTION = "reduce_motion"
    }
}