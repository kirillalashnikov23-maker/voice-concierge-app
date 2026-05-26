package com.kiril.voiceconcierge.feature.assistant.presentation

sealed interface AssistantEvent {
    data object OnMicClick : AssistantEvent
    data object OnMicrophoneCheckClick : AssistantEvent
    data object OnBroModeToggleClick : AssistantEvent
    data object OnDismissOnboarding : AssistantEvent
    data class OnQuickActionClick(val utterance: String) : AssistantEvent
    data class OnVoiceCommandRecognized(val text: String) : AssistantEvent
    data class OnCommandInputChanged(val value: String) : AssistantEvent
    data object OnCommandSubmit : AssistantEvent
    data class OnContactSelected(val contactId: String) : AssistantEvent
    data object OnConfirmPendingContactAction : AssistantEvent
    data object OnDismissContactFlow : AssistantEvent
    data object OnContactsPermissionGranted : AssistantEvent
    data object OnContactsPermissionDenied : AssistantEvent
}
