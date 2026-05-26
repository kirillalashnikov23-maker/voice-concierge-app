package com.kiril.voiceconcierge.domain.repository

import com.kiril.voiceconcierge.domain.model.ActionExecutionResult
import com.kiril.voiceconcierge.domain.model.ParsedIntent

interface ActionRepository {
    suspend fun execute(parsedIntent: ParsedIntent): ActionExecutionResult
}
