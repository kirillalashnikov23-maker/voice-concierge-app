package com.kiril.voiceconcierge

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.kiril.voiceconcierge.core.ui.theme.VoiceConciergeTheme
import com.kiril.voiceconcierge.domain.repository.VoiceRepository
import com.kiril.voiceconcierge.navigation.AppNavHost
import com.kiril.voiceconcierge.service.BroWakeWordService
import com.kiril.voiceconcierge.service.SpeechCaptureActivity
import com.kiril.voiceconcierge.voice.VoiceCaptureTriggerBus
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var voiceRepository: VoiceRepository

    private var pendingSpeechCaptureLaunch = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleVoiceCaptureIntent(intent)
        setContent {
            VoiceConciergeTheme {
                AppNavHost()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleVoiceCaptureIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        if (pendingSpeechCaptureLaunch) {
            pendingSpeechCaptureLaunch = false
            startActivity(
                Intent(this, SpeechCaptureActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
            )
        }
    }

    override fun onDestroy() {
        voiceRepository.release()
        super.onDestroy()
    }

    private fun handleVoiceCaptureIntent(intent: Intent?) {
        if (intent == null) return

        if (intent.getBooleanExtra(BroWakeWordService.EXTRA_TRIGGER_VOICE_CAPTURE, false)) {
            startService(BroWakeWordService.captureStartedIntent(this))
            pendingSpeechCaptureLaunch = true
            intent.removeExtra(BroWakeWordService.EXTRA_TRIGGER_VOICE_CAPTURE)
        }

        intent.getStringExtra(BroWakeWordService.EXTRA_SUBMIT_RECOGNIZED_COMMAND)
            ?.takeIf { it.isNotBlank() }
            ?.let { command ->
                VoiceCaptureTriggerBus.submitRecognizedCommand(command)
                intent.removeExtra(BroWakeWordService.EXTRA_SUBMIT_RECOGNIZED_COMMAND)
            }
    }
}
