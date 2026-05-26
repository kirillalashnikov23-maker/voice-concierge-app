package com.kiril.voiceconcierge.feature.assistant.domain.usecase

import com.kiril.voiceconcierge.domain.model.CommandStatus
import com.kiril.voiceconcierge.domain.model.IntentType
import com.kiril.voiceconcierge.domain.model.VoiceCommand
import com.kiril.voiceconcierge.domain.repository.CommandRepository
import javax.inject.Inject

class SaveVoiceCommandUseCase @Inject constructor(
    private val commandRepository: CommandRepository
) {

    suspend operator fun invoke(
        id: Long,
        rawText: String,
        intentType: IntentType,
        status: CommandStatus,
        timestampLabel: String
    ) {
        commandRepository.save(
            VoiceCommand(
                id = id,
                rawText = rawText,
                parsedIntent = intentType,
                status = status,
                timestampLabel = timestampLabel
            )
        )
    }
}
