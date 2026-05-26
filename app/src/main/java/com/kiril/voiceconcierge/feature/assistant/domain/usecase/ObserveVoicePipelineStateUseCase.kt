package com.kiril.voiceconcierge.feature.assistant.domain.usecase

import com.kiril.voiceconcierge.domain.repository.VoiceRepository
import javax.inject.Inject

class ObserveVoicePipelineStateUseCase @Inject constructor(
    private val voiceRepository: VoiceRepository
) {
    operator fun invoke() = voiceRepository.pipelineState()
}
