package com.kiril.voiceconcierge.voice

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface VoiceLaunchAction {
    data object RequestCapture : VoiceLaunchAction
    data class SubmitRecognizedCommand(val text: String) : VoiceLaunchAction
}

object VoiceCaptureTriggerBus {
    private val _action = MutableStateFlow<VoiceLaunchAction?>(null)
    val action: StateFlow<VoiceLaunchAction?> = _action.asStateFlow()

    fun requestCapture() {
        _action.value = VoiceLaunchAction.RequestCapture
    }

    fun submitRecognizedCommand(text: String) {
        if (text.isBlank()) return
        _action.value = VoiceLaunchAction.SubmitRecognizedCommand(text)
    }

    fun consume(action: VoiceLaunchAction) {
        if (_action.value == action) {
            _action.value = null
        }
    }
}
