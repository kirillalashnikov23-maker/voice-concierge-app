package com.kiril.voiceconcierge.domain.model

data class CallStateSnapshot(
    val isRinging: Boolean,
    val isInCall: Boolean,
    val lastIncomingNumber: String?,
    val isSpeakerphoneOn: Boolean
)
