package com.kiril.voiceconcierge.feature.history.domain.usecase

import com.kiril.voiceconcierge.domain.repository.CommandRepository
import javax.inject.Inject

class ClearHistoryUseCase @Inject constructor(
    private val commandRepository: CommandRepository
) {
    suspend operator fun invoke() {
        commandRepository.clear()
    }
}
