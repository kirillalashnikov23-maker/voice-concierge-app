package com.kiril.voiceconcierge.data.repository

import com.kiril.voiceconcierge.R
import com.kiril.voiceconcierge.core.resources.StringProvider
import com.kiril.voiceconcierge.domain.model.CommandStatus
import com.kiril.voiceconcierge.domain.model.IntentType
import com.kiril.voiceconcierge.domain.model.VoiceCommand
import com.kiril.voiceconcierge.domain.repository.CommandRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

@Singleton
class InMemoryCommandRepository @Inject constructor(
    stringProvider: StringProvider
) : CommandRepository {

    private val seedItem = VoiceCommand(
        id = 1,
        rawText = stringProvider.get(R.string.seed_history_command),
        parsedIntent = IntentType.OpenNavigation,
        status = CommandStatus.Success,
        timestampLabel = stringProvider.get(R.string.seed_history_time)
    )

    private val history = MutableStateFlow(listOf(seedItem))

    override fun observeHistory(): Flow<List<VoiceCommand>> = history

    override suspend fun save(command: VoiceCommand) {
        history.update { current -> listOf(command) + current }
    }

    override suspend fun clear() {
        history.value = emptyList()
    }
}
