package com.kiril.voiceconcierge.domain.model

data class ActionExecutionResult(
    val message: String,
    val action: ExecutableAction? = null
)
