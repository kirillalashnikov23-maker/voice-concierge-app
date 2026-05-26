package com.kiril.voiceconcierge.service

import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.kiril.voiceconcierge.MainActivity

class SpeechCaptureActivity : ComponentActivity() {

    private val speechRecognizerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val text = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
            ?.trim()

        if (!text.isNullOrBlank()) {
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    putExtra(BroWakeWordService.EXTRA_SUBMIT_RECOGNIZED_COMMAND, text)
                }
            )
        }

        startService(BroWakeWordService.resumeIntent(this))
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        speechRecognizerLauncher.launch(buildSpeechRecognizerIntent())
    }

    override fun onDestroy() {
        startService(BroWakeWordService.resumeIntent(this))
        super.onDestroy()
    }

    private fun buildSpeechRecognizerIntent(): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Скажите команду")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
    }
}
