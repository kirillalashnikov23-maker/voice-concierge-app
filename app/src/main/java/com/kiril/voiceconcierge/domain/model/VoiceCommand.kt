package com.kiril.voiceconcierge.domain.model

data class VoiceCommand(
    val id: Long,
    val rawText: String,
    val parsedIntent: IntentType,
    val status: CommandStatus,
    val timestampLabel: String
)
