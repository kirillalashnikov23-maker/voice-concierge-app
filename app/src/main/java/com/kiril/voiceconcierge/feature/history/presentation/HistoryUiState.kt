package com.kiril.voiceconcierge.feature.history.presentation

import com.kiril.voiceconcierge.domain.model.VoiceCommand

data class HistoryUiState(
    val items: List<VoiceCommand> = emptyList()
)
