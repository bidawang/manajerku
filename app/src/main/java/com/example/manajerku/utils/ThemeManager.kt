package com.example.manajerku.utils

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val title: String, val description: String) {
    SYSTEM("Ikuti Sistem", "Menyesuaikan otomatis dengan tema perangkat"),
    LIGHT("Mode Terang", "Tampilan cerah dan bersih"),
    DARK("Mode Gelap", "Tampilan gelap nyaman di mata")
}

object ThemeManager {
    private const val PREF_SETTINGS = "manajerku_user_settings"
    private const val KEY_THEME_MODE = "pref_theme_mode"

    private val _themeMode = MutableStateFlow(ThemeMode.SYSTEM)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    fun init(context: Context) {
        val pref = context.getSharedPreferences(PREF_SETTINGS, Context.MODE_PRIVATE)
        val modeStr = pref.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
        _themeMode.value = try {
            ThemeMode.valueOf(modeStr)
        } catch (_: Exception) {
            ThemeMode.SYSTEM
        }
    }

    fun setThemeMode(context: Context, mode: ThemeMode) {
        val pref = context.getSharedPreferences(PREF_SETTINGS, Context.MODE_PRIVATE)
        pref.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _themeMode.value = mode
    }

    fun isDark(mode: ThemeMode, systemDark: Boolean): Boolean {
        return when (mode) {
            ThemeMode.SYSTEM -> systemDark
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
    }
}
