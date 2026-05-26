package com.kiril.voiceconcierge.feature.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kiril.voiceconcierge.feature.assistant.domain.usecase.ObserveVoicePipelineStateUseCase
import com.kiril.voiceconcierge.feature.settings.domain.usecase.SetOfflineModeEnabledUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    observeVoicePipelineStateUseCase: ObserveVoicePipelineStateUseCase,
    private val setOfflineModeEnabledUseCase: SetOfflineModeEnabledUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            observeVoicePipelineStateUseCase().collect { pipeline ->
                _uiState.update {
                    it.copy(offlineModeEnabled = pipeline.offlineModeEnabled)
                }
            }
        }
    }

    fun toggleOfflineMode() {
        setOfflineModeEnabledUseCase(!_uiState.value.offlineModeEnabled)
    }
}
