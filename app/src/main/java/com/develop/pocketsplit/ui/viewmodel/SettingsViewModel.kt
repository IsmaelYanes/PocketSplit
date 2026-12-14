package com.develop.pocketsplit.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.develop.pocketsplit.data.local.SettingsPreferences
import com.develop.pocketsplit.model.AppSettings
import com.develop.pocketsplit.model.TextScale
import com.develop.pocketsplit.model.ThemeMode
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Eventos puntuales de Ajustes que la interfaz muestra como aviso temporal. */
sealed interface SettingsEvent {
    /** Se restablecieron las preferencias; se puede deshacer con [SettingsViewModel.undoReset]. */
    data object PreferencesReset : SettingsEvent

    /** No había nada que restablecer: ya tenían los valores por defecto. */
    data object PreferencesAlreadyDefault : SettingsEvent
}

/**
 * Preferencias de apariencia y accesibilidad. Se obtiene con el ámbito de la Activity
 * para que el tema reaccione al instante a los cambios hechos en Ajustes.
 */
class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = SettingsPreferences(application)

    val settings: StateFlow<AppSettings> = preferences.settings

    private val _events = MutableSharedFlow<SettingsEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<SettingsEvent> = _events.asSharedFlow()

    /** Ajustes previos al último restablecimiento; `null` si no hay nada que deshacer. */
    private var settingsBeforeReset: AppSettings? = null

    fun setThemeMode(mode: ThemeMode) = preferences.update { it.copy(themeMode = mode) }

    fun setDynamicColor(enabled: Boolean) = preferences.update { it.copy(dynamicColor = enabled) }

    fun setHighContrast(enabled: Boolean) = preferences.update { it.copy(highContrast = enabled) }

    fun setTextScale(scale: TextScale) = preferences.update { it.copy(textScale = scale) }

    fun setReduceMotion(enabled: Boolean) = preferences.update { it.copy(reduceMotion = enabled) }

    /**
     * Restablece los valores por defecto guardando una copia para poder deshacerlo.
     * Si ya eran los de por defecto no se guarda copia: así un segundo restablecimiento
     * no pisa el estado original que se podría recuperar.
     */
    fun resetToDefaults() {
        val current = settings.value
        if (current == AppSettings()) {
            _events.tryEmit(SettingsEvent.PreferencesAlreadyDefault)
            return
        }
        settingsBeforeReset = current
        preferences.reset()
        _events.tryEmit(SettingsEvent.PreferencesReset)
    }

    /** Recupera los ajustes que había antes del último restablecimiento. */
    fun undoReset() {
        val previous = settingsBeforeReset ?: return
        settingsBeforeReset = null
        preferences.update { previous }
    }
}