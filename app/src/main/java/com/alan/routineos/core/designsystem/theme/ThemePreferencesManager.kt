package com.alan.routineos.core.designsystem.theme

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(name = "routine_theme_prefs")

@Singleton
class ThemePreferencesManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _accentColor = MutableStateFlow(Color(0xFF5AF0B3))
    val accentColor: StateFlow<Color> = _accentColor.asStateFlow()

    private val _accentHex = MutableStateFlow("#5AF0B3")
    val accentHex: StateFlow<String> = _accentHex.asStateFlow()

    private val _accentName = MutableStateFlow("Verde Esmeralda Neón")
    val accentName: StateFlow<String> = _accentName.asStateFlow()

    private val _highContrast = MutableStateFlow(false)
    val highContrast: StateFlow<Boolean> = _highContrast.asStateFlow()

    init {
        scope.launch {
            val prefs = context.themeDataStore.data.first()
            val savedHex = prefs[KEY_ACCENT_HEX] ?: "#5AF0B3"
            val savedName = prefs[KEY_ACCENT_NAME] ?: "Verde Esmeralda Neón"
            val savedContrast = prefs[KEY_HIGH_CONTRAST] ?: false
            _accentHex.value = savedHex
            _accentName.value = savedName
            _accentColor.value = parseColorOrDefault(savedHex)
            _highContrast.value = savedContrast
        }
    }

    fun setAccentHex(hex: String, name: String = _accentName.value) {
        _accentHex.value = hex
        _accentName.value = name
        _accentColor.value = parseColorOrDefault(hex)
        scope.launch {
            context.themeDataStore.edit { prefs ->
                prefs[KEY_ACCENT_HEX] = hex
                prefs[KEY_ACCENT_NAME] = name
            }
        }
    }

    fun setHighContrast(enabled: Boolean) {
        _highContrast.value = enabled
        scope.launch {
            context.themeDataStore.edit { prefs ->
                prefs[KEY_HIGH_CONTRAST] = enabled
            }
        }
    }

    private fun parseColorOrDefault(hex: String): Color = try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        Color(0xFF5AF0B3)
    }

    companion object {
        private val KEY_ACCENT_HEX = stringPreferencesKey("accent_hex")
        private val KEY_ACCENT_NAME = stringPreferencesKey("accent_name")
        private val KEY_HIGH_CONTRAST = booleanPreferencesKey("high_contrast")
    }
}
