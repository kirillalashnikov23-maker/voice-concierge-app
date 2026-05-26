package com.kiril.voiceconcierge.feature.assistant.presentation

import com.kiril.voiceconcierge.domain.model.AssistantMode
import com.kiril.voiceconcierge.domain.model.ContactMatch
import com.kiril.voiceconcierge.domain.model.QuickAction

data class AssistantUiState(
    val mode: AssistantMode = AssistantMode.Idle,
    val isBroModeEnabled: Boolean = false,
    val showOnboardingDialog: Boolean = false,
    val commandInput: String = "",
    val recognizedText: String = "",
    val assistantReply: String = "",
    val microphoneCheckStatus: String? = null,
    val broModeStatus: String? = null,
    val quickActions: List<QuickAction> = emptyList(),
    val pendingConfirmationText: String? = null,
    val errorMessage: String? = null,
    val contactCandidates: List<ContactMatch> = emptyList(),
    val selectedContact: ContactMatch? = null,
    val pendingContactAction: PendingContactAction? = null,
    val pendingSmsMessage: String? = null,
    val pendingContactQuery: String? = null
)
