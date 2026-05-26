package com.kiril.voiceconcierge.feature.assistant.domain.usecase

import com.kiril.voiceconcierge.domain.model.ActionExecutionResult
import com.kiril.voiceconcierge.domain.model.ParsedIntent
import com.kiril.voiceconcierge.domain.repository.ActionRepository
import javax.inject.Inject

class ExecuteParsedIntentUseCase @Inject constructor(
    private val actionRepository: ActionRepository
) {
    suspend operator fun invoke(parsedIntent: ParsedIntent): ActionExecutionResult {
        return actionRepository.execute(parsedIntent)
    }
}
