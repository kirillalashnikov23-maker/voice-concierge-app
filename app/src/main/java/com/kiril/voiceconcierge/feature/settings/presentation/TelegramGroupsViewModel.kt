package com.kiril.voiceconcierge.feature.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kiril.voiceconcierge.data.repository.AndroidTelegramGroupRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class TelegramGroupsViewModel @Inject constructor(
    private val telegramGroupRepository: AndroidTelegramGroupRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(TelegramGroupsUiState())
    val uiState: StateFlow<TelegramGroupsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            telegramGroupRepository.observeGroups().collect { groups ->
                _uiState.update { it.copy(groups = groups) }
            }
        }
    }

    fun onTitleChanged(value: String) {
        _uiState.update { it.copy(titleInput = value, errorMessage = null, infoMessage = null) }
    }

    fun onLinkChanged(value: String) {
        _uiState.update { it.copy(linkInput = value, errorMessage = null, infoMessage = null) }
    }

    fun saveGroup() {
        val state = _uiState.value
        val saved = telegramGroupRepository.saveGroup(state.titleInput, state.linkInput)
        if (!saved) {
            _uiState.update {
                it.copy(
                    errorMessage = "\u0412\u0432\u0435\u0434\u0438\u0442\u0435 \u043d\u0430\u0437\u0432\u0430\u043d\u0438\u0435 \u0433\u0440\u0443\u043f\u043f\u044b \u0438 \u0441\u0441\u044b\u043b\u043a\u0443 t.me.",
                    infoMessage = null
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                titleInput = "",
                linkInput = "",
                infoMessage = "\u0413\u0440\u0443\u043f\u043f\u0430 \u0441\u043e\u0445\u0440\u0430\u043d\u0435\u043d\u0430.",
                errorMessage = null
            )
        }
    }

    fun removeGroup(id: String) {
        telegramGroupRepository.removeGroup(id)
        _uiState.update {
            it.copy(infoMessage = "\u0413\u0440\u0443\u043f\u043f\u0430 \u0443\u0434\u0430\u043b\u0435\u043d\u0430.", errorMessage = null)
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(infoMessage = null, errorMessage = null) }
    }
}
