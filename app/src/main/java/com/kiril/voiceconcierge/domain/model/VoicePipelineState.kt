package com.kiril.voiceconcierge.domain.model

enum class AssistantVoicePhase {
    Idle,
    Listening,
    Recognizing,
    Executing,
    Speaking,
    Error
}

enum class BroVoicePhase {
    Disabled,
    LoadingModel,
    Armed,
    WaitingCommand,
    Processing,
    Error
}

data class VoicePipelineState(
    val offlineModeEnabled: Boolean = false,
    val assistantPhase: AssistantVoicePhase = AssistantVoicePhase.Idle,
    val assistantTranscript: String = "",
    val assistantMessage: String? = null,
    val assistantError: String? = null,
    val broModeEnabled: Boolean = false,
    val broPhase: BroVoicePhase = BroVoicePhase.Disabled,
    val broStatus: String? = null
)
