package com.kiril.voiceconcierge.data.repository

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.speech.tts.TextToSpeech
import androidx.core.content.ContextCompat
import com.kiril.voiceconcierge.R
import com.kiril.voiceconcierge.core.resources.StringProvider
import com.kiril.voiceconcierge.domain.model.AssistantVoicePhase
import com.kiril.voiceconcierge.domain.model.BroVoicePhase
import com.kiril.voiceconcierge.domain.model.VoicePipelineState
import com.kiril.voiceconcierge.domain.repository.VoiceRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

@Singleton
class AndroidVoiceRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val stringProvider: StringProvider
) : VoiceRepository {

    private val pipelineStateFlow = MutableStateFlow(VoicePipelineState())

    private var textToSpeech: TextToSpeech? = null
    private var textToSpeechReady = false
    private var ttsInitialization: CompletableDeferred<Boolean>? = null

    override fun pipelineState(): StateFlow<VoicePipelineState> = pipelineStateFlow.asStateFlow()

    override fun updateAssistantState(
        phase: AssistantVoicePhase,
        transcript: String,
        message: String?,
        error: String?
    ) {
        pipelineStateFlow.value = pipelineStateFlow.value.copy(
            assistantPhase = phase,
            assistantTranscript = transcript,
            assistantMessage = message,
            assistantError = error
        )
    }

    override fun updateBroState(enabled: Boolean, phase: BroVoicePhase, status: String?) {
        pipelineStateFlow.value = pipelineStateFlow.value.copy(
            broModeEnabled = enabled,
            broPhase = phase,
            broStatus = status
        )
    }

    override fun setOfflineModeEnabled(enabled: Boolean) {
        pipelineStateFlow.value = pipelineStateFlow.value.copy(
            offlineModeEnabled = enabled
        )
    }

    override suspend fun speak(text: String) {
        val tts = ensureTextToSpeech() ?: return

        withContext(Dispatchers.Main) {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "assistant_reply")
        }
    }

    override suspend fun checkMicrophone(): String = withContext(Dispatchers.IO) {
        if (!hasRecordAudioPermission()) {
            return@withContext stringProvider.get(R.string.voice_record_permission_needed)
        }

        val sampleRate = 16_000
        val minBufferSize = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )

        if (minBufferSize <= 0) {
            return@withContext stringProvider.get(R.string.mic_check_failed)
        }

        val audioRecord = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBufferSize * 2
            )
        } catch (_: Throwable) {
            return@withContext stringProvider.get(R.string.mic_check_failed)
        }

        try {
            if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
                return@withContext stringProvider.get(R.string.mic_check_failed)
            }

            val buffer = ByteArray(minBufferSize.coerceAtLeast(1024))
            audioRecord.startRecording()

            if (audioRecord.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                return@withContext stringProvider.get(R.string.mic_check_failed)
            }

            val readBytes = audioRecord.read(buffer, 0, buffer.size)
            return@withContext if (readBytes > 0) {
                stringProvider.get(R.string.mic_check_success)
            } else {
                stringProvider.get(R.string.mic_check_no_audio)
            }
        } catch (_: Throwable) {
            return@withContext stringProvider.get(R.string.mic_check_failed)
        } finally {
            runCatching { audioRecord.stop() }
            runCatching { audioRecord.release() }
        }
    }

    override fun release() {
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null
        textToSpeechReady = false
        ttsInitialization = null
    }

    private fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private suspend fun ensureTextToSpeech(): TextToSpeech? {
        if (textToSpeechReady) return textToSpeech

        val existingInit = ttsInitialization
        if (existingInit != null) {
            return if (existingInit.await()) textToSpeech else null
        }

        val deferred = CompletableDeferred<Boolean>()
        ttsInitialization = deferred

        return withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { continuation ->
                var engine: TextToSpeech? = null
                engine = TextToSpeech(context) { status ->
                    val success = status == TextToSpeech.SUCCESS
                    textToSpeechReady = success
                    if (success) {
                        engine?.let { configureTextToSpeechLanguage(it) }
                        textToSpeech = engine
                    } else {
                        ttsInitialization = null
                    }
                    if (!continuation.isCompleted) {
                        continuation.resume(if (success) engine else null)
                    }
                    deferred.complete(success)
                }
            }
        }
    }

    private fun configureTextToSpeechLanguage(engine: TextToSpeech) {
        val candidates = listOf(
            Locale("ru", "RU"),
            Locale("ru"),
            Locale.getDefault(),
            Locale.US
        )
        candidates.forEach { locale ->
            val result = runCatching { engine.setLanguage(locale) }
                .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED) {
                return
            }
        }
    }
}
