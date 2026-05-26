package com.kiril.voiceconcierge.feature.assistant.domain.usecase

import com.kiril.voiceconcierge.domain.model.AssistantVoicePhase
import com.kiril.voiceconcierge.domain.repository.VoiceRepository
import javax.inject.Inject

class UpdateAssistantVoiceStateUseCase @Inject constructor(
    private val voiceRepository: VoiceRepository
) {
    operator fun invoke(
        phase: AssistantVoicePhase,
        transcript: String = "",
        message: String? = null,
        error: String? = null
    ) {
        voiceRepository.updateAssistantState(
            phase = phase,
            transcript = transcript,
            message = message,
            error = error
        )
    }
}
