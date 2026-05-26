package com.kiril.voiceconcierge.domain.model

data class ParsedIntent(
    val type: IntentType,
    val payload: String,
    val requiresConfirmation: Boolean,
    val slots: Map<String, String> = emptyMap()
)
