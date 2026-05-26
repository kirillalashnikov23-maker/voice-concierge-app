package com.kiril.voiceconcierge.domain.repository

import com.kiril.voiceconcierge.domain.model.CallStateSnapshot

interface CallStateRepository {
    fun getSnapshot(): CallStateSnapshot
    fun answerRingingCall(): Boolean
    fun endCurrentCall(): Boolean
    fun setSpeakerphone(enabled: Boolean): Boolean
}
