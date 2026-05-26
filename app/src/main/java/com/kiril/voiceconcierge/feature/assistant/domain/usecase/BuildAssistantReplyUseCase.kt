package com.kiril.voiceconcierge.feature.assistant.domain.usecase

import com.kiril.voiceconcierge.R
import com.kiril.voiceconcierge.core.resources.StringProvider
import com.kiril.voiceconcierge.domain.model.ActionExecutionResult
import javax.inject.Inject

class BuildAssistantReplyUseCase @Inject constructor(
    private val stringProvider: StringProvider
) {

    operator fun invoke(recognizedText: String, result: ActionExecutionResult): String {
        return result.message.ifBlank {
            stringProvider.get(R.string.reply_command_processed, recognizedText)
        }
    }
}
