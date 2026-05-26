package com.kiril.voiceconcierge.feature.history.domain.usecase

import com.kiril.voiceconcierge.domain.repository.CommandRepository
import javax.inject.Inject

class ObserveHistoryUseCase @Inject constructor(
    private val commandRepository: CommandRepository
) {
    operator fun invoke() = commandRepository.observeHistory()
}
