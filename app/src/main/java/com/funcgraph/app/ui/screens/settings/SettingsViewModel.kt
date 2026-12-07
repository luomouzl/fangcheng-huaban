package com.funcgraph.app.ui.screens.settings

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import com.funcgraph.app.math.AngleMode
import com.funcgraph.app.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class UiSettings(
    val alwaysCodes: Boolean = false, val angleMode: AngleMode = AngleMode.RAD,
    val theme: ThemeMode = ThemeMode.SYSTEM, val lowPerformance: Boolean = false
)

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = application.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val mutable = MutableStateFlow(
        UiSettings(
            alwaysCodes = preferences.getBoolean("codes", false),
            angleMode = if (preferences.getBoolean("degrees", false)) AngleMode.DEG else AngleMode.RAD,
            theme = ThemeMode.entries.firstOrNull { it.name == preferences.getString("theme", null) } ?: ThemeMode.SYSTEM,
            lowPerformance = preferences.getBoolean("low_performance", false)
        )
    )
    val state = mutable.asStateFlow()

    fun setCodes(enabled: Boolean) = update(mutable.value.copy(alwaysCodes = enabled))
    fun setDegrees(enabled: Boolean) = update(mutable.value.copy(angleMode = if (enabled) AngleMode.DEG else AngleMode.RAD))
    fun setTheme(theme: ThemeMode) = update(mutable.value.copy(theme = theme))
    fun setPower(enabled: Boolean) = update(mutable.value.copy(lowPerformance = enabled))

    private fun update(settings: UiSettings) {
        mutable.value = settings
        preferences.edit()
            .putBoolean("codes", settings.alwaysCodes)
            .putBoolean("degrees", settings.angleMode == AngleMode.DEG)
            .putString("theme", settings.theme.name)
            .putBoolean("low_performance", settings.lowPerformance)
            .apply()
    }
}
