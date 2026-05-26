package com.kiril.voiceconcierge.domain.repository

import com.kiril.voiceconcierge.domain.model.VoiceCommand
import kotlinx.coroutines.flow.Flow

interface CommandRepository {
    fun observeHistory(): Flow<List<VoiceCommand>>
    suspend fun save(command: VoiceCommand)
    suspend fun clear()
}
