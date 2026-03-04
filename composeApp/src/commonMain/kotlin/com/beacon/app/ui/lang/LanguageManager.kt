package com.beacon.app.ui.lang

import com.russhwolf.settings.Settings
import com.russhwolf.settings.set
import com.russhwolf.settings.get
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object LanguageManager {
    private val settings = Settings()
    private val _currentLanguage = MutableStateFlow(loadLanguage())
    val currentLanguage = _currentLanguage.asStateFlow()

    private fun loadLanguage(): AppLanguage {
        val code = settings.getString("app_language", AppLanguage.English.code)
        return AppLanguage.values().find { it.code == code } ?: AppLanguage.English
    }

    fun setLanguage(language: AppLanguage) {
        settings.putString("app_language", language.code)
        _currentLanguage.value = language
    }
}
