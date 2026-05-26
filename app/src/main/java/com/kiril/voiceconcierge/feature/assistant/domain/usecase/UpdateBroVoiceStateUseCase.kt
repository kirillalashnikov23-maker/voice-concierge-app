package com.kiril.voiceconcierge.feature.assistant.domain.usecase

import com.kiril.voiceconcierge.domain.model.BroVoicePhase
import com.kiril.voiceconcierge.domain.repository.VoiceRepository
import javax.inject.Inject

class UpdateBroVoiceStateUseCase @Inject constructor(
    private val voiceRepository: VoiceRepository
) {
    operator fun invoke(
        enabled: Boolean,
        phase: BroVoicePhase,
        status: String? = null
    ) {
        voiceRepository.updateBroState(
            enabled = enabled,
            phase = phase,
            status = status
        )
    }
}
