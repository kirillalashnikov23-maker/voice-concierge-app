package com.kiril.voiceconcierge.feature.assistant.presentation

import com.kiril.voiceconcierge.domain.model.ExecutableAction

sealed interface AssistantEffect {
    data class ExecuteAction(val action: ExecutableAction) : AssistantEffect
    data object RequestContactsPermission : AssistantEffect
    data object RequestVoiceCapture : AssistantEffect
}
