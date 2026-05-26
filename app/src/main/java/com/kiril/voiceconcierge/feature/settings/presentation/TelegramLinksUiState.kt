package com.kiril.voiceconcierge.feature.settings.presentation

import com.kiril.voiceconcierge.domain.model.ContactMatch
import com.kiril.voiceconcierge.domain.model.TelegramContactLink

data class TelegramLinksUiState(
    val contactQuery: String = "",
    val usernameInput: String = "",
    val links: List<TelegramContactLink> = emptyList(),
    val contactCandidates: List<ContactMatch> = emptyList(),
    val infoMessage: String? = null,
    val errorMessage: String? = null
)
