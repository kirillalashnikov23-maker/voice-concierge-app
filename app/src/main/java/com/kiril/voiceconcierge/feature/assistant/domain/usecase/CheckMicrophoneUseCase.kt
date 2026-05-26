package com.kiril.voiceconcierge.feature.assistant.domain.usecase

import com.kiril.voiceconcierge.domain.repository.VoiceRepository
import javax.inject.Inject

class CheckMicrophoneUseCase @Inject constructor(
    private val voiceRepository: VoiceRepository
) {

    suspend operator fun invoke(): String {
        return voiceRepository.checkMicrophone()
    }
}
