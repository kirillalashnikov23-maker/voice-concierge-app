package com.kiril.voiceconcierge.feature.settings.domain.usecase

import com.kiril.voiceconcierge.domain.repository.VoiceRepository
import javax.inject.Inject

class SetOfflineModeEnabledUseCase @Inject constructor(
    private val voiceRepository: VoiceRepository
) {
    operator fun invoke(enabled: Boolean) {
        voiceRepository.setOfflineModeEnabled(enabled)
    }
}
