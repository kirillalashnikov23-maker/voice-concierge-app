package com.kiril.voiceconcierge.feature.assistant.domain.usecase

import com.kiril.voiceconcierge.domain.repository.VoiceRepository
import javax.inject.Inject

class SpeakAssistantReplyUseCase @Inject constructor(
    private val voiceRepository: VoiceRepository
) {

    suspend operator fun invoke(text: String) {
        voiceRepository.speak(text)
    }
}
