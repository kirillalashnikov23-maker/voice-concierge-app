package com.kiril.voiceconcierge.feature.settings.presentation

data class SettingsUiState(
    val speechLanguage: String = "ru-RU",
    val voiceName: String = "Стандартный голос",
    val offlineModeEnabled: Boolean = false
)
