package com.kiril.voiceconcierge.domain.repository

import com.kiril.voiceconcierge.domain.model.AssistantVoicePhase
import com.kiril.voiceconcierge.domain.model.BroVoicePhase
import com.kiril.voiceconcierge.domain.model.VoicePipelineState
import kotlinx.coroutines.flow.StateFlow

interface VoiceRepository {
    fun pipelineState(): StateFlow<VoicePipelineState>
    fun updateAssistantState(
        phase: AssistantVoicePhase,
        transcript: String = "",
        message: String? = null,
        error: String? = null
    )

    fun updateBroState(
        enabled: Boolean,
        phase: BroVoicePhase,
        status: String? = null
    )

    fun setOfflineModeEnabled(enabled: Boolean)
    suspend fun checkMicrophone(): String
    suspend fun speak(text: String)
    fun release()
}
