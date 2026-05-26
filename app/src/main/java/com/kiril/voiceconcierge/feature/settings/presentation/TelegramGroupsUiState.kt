package com.kiril.voiceconcierge.feature.settings.presentation

import com.kiril.voiceconcierge.domain.model.TelegramGroupLink

data class TelegramGroupsUiState(
    val titleInput: String = "",
    val linkInput: String = "",
    val groups: List<TelegramGroupLink> = emptyList(),
    val infoMessage: String? = null,
    val errorMessage: String? = null
)
