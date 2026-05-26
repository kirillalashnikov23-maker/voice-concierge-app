package com.kiril.voiceconcierge.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.kiril.voiceconcierge.MainActivity
import com.kiril.voiceconcierge.R
import com.kiril.voiceconcierge.domain.model.BroVoicePhase
import com.kiril.voiceconcierge.domain.repository.VoiceRepository
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import javax.inject.Inject
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService

@AndroidEntryPoint
class BroWakeWordService : Service(), RecognitionListener {

    @Inject
    lateinit var voiceRepository: VoiceRepository

    private val logTag = "BroWakeWordService"

    private var model: Model? = null
    private var speechService: SpeechService? = null
    private var isServiceActive = false
    private var isModelLoading = false
    private var isCaptureInProgress = false
    private var lastWakeWordAt = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return when (intent?.action) {
            ACTION_STOP -> {
                stopWakeWordMode()
                START_NOT_STICKY
            }
            ACTION_RESUME_LISTENING -> {
                resumeListeningIfNeeded()
                START_STICKY
            }
            ACTION_CAPTURE_STARTED -> {
                cancelWakePromptNotification()
                START_STICKY
            }
            else -> {
                createNotificationChannels()
                isServiceActive = true
                publishBroState(
                    phase = BroVoicePhase.LoadingModel,
                    status = getString(R.string.bro_service_notification_text),
                    enabled = true
                )
                ensureModelAndStart()
                START_STICKY
            }
        }
    }

    override fun onDestroy() {
        stopWakeWordMode()
        super.onDestroy()
    }

    private fun ensureModelAndStart() {
        if (!isServiceActive) return

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            publishBroState(
                phase = BroVoicePhase.Error,
                status = getString(R.string.voice_record_permission_needed)
            )
            return
        }

        if (model != null) {
            startSpeechService()
            return
        }

        if (isModelLoading) return

        if (!assetExists(MODEL_ASSET_DIR)) {
            publishBroState(
                phase = BroVoicePhase.Error,
                status = getString(R.string.bro_service_model_missing, MODEL_ASSET_DIR)
            )
            return
        }

        isModelLoading = true
        publishBroState(
            phase = BroVoicePhase.LoadingModel,
            status = getString(R.string.bro_service_model_loading)
        )

        Thread {
            runCatching {
                val preparedDir = prepareModelDirectory()
                Model(preparedDir.absolutePath)
            }.onSuccess { loadedModel ->
                isModelLoading = false
                model = loadedModel
                Log.d(logTag, "Vosk model loaded successfully from copied assets")
                startSpeechService()
            }.onFailure { error ->
                isModelLoading = false
                Log.e(logTag, "Failed to load Vosk model", error)
                publishBroState(
                    phase = BroVoicePhase.Error,
                    status = getString(
                        R.string.bro_service_model_error,
                        error.localizedMessage ?: "unknown error"
                    )
                )
            }
        }.start()
    }

    private fun startSpeechService() {
        if (!isServiceActive || isCaptureInProgress) return
        if (speechService != null) return

        val currentModel = model ?: run {
            publishBroState(
                phase = BroVoicePhase.Error,
                status = getString(R.string.bro_service_model_missing, MODEL_ASSET_DIR)
            )
            return
        }

        runCatching {
            val recognizer = Recognizer(currentModel, SAMPLE_RATE, WAKE_WORD_GRAMMAR)
            speechService = SpeechService(recognizer, SAMPLE_RATE).also { service ->
                service.startListening(this)
            }
            Log.d(logTag, "SpeechService started")
            publishBroState(
                phase = BroVoicePhase.Armed,
                status = getString(R.string.bro_service_hotword_listening)
            )
        }.onFailure { error ->
            Log.e(logTag, "Failed to start SpeechService", error)
            publishBroState(
                phase = BroVoicePhase.Error,
                status = getString(
                    R.string.bro_service_start_failed,
                    error.localizedMessage ?: "unknown error"
                )
            )
        }
    }

    private fun handleRecognizedText(text: String) {
        val normalized = normalizeWakeText(text)
        if (normalized.isBlank()) return
        Log.d(logTag, "Recognized text: $normalized")

        if (isCaptureInProgress) return

        if (!containsWakeWord(normalized)) {
            publishBroState(
                phase = BroVoicePhase.Armed,
                status = getString(R.string.bro_service_hotword_listening)
            )
            return
        }

        val now = System.currentTimeMillis()
        if (now - lastWakeWordAt < WAKE_WORD_COOLDOWN_MS) {
            Log.d(logTag, "Wake word ignored due to cooldown")
            return
        }
        lastWakeWordAt = now

        publishBroState(
            phase = BroVoicePhase.WaitingCommand,
            status = getString(R.string.bro_service_waiting_command)
        )
        showWakePromptNotification()
        launchMainActivityForCapture()
    }

    private fun launchMainActivityForCapture() {
        isCaptureInProgress = true
        speechService?.stop()
        speechService = null

        val intent = createVoiceCaptureIntent()
        startActivity(intent)
    }

    private fun resumeListeningIfNeeded() {
        if (!isServiceActive) return
        cancelWakePromptNotification()
        isCaptureInProgress = false
        startSpeechService()
    }

    private fun assetExists(name: String): Boolean = runCatching {
        assets.list("")?.contains(name) == true
    }.getOrDefault(false)

    private fun prepareModelDirectory(): File {
        val targetDir = File(filesDir, MODEL_STORAGE_DIR)
        if (targetDir.exists()) {
            targetDir.deleteRecursively()
        }
        copyAssetDirectory(MODEL_ASSET_DIR, targetDir)
        return targetDir
    }

    private fun copyAssetDirectory(assetPath: String, targetDir: File) {
        if (!targetDir.exists()) {
            targetDir.mkdirs()
        }
        val children = assets.list(assetPath).orEmpty()
        if (children.isEmpty()) {
            copyAssetFile(assetPath, targetDir)
            return
        }
        children.forEach { child ->
            val childAssetPath = "$assetPath/$child"
            val childTarget = File(targetDir, child)
            val nested = assets.list(childAssetPath).orEmpty()
            if (nested.isEmpty()) {
                copyAssetFile(childAssetPath, childTarget)
            } else {
                copyAssetDirectory(childAssetPath, childTarget)
            }
        }
    }

    private fun copyAssetFile(assetPath: String, targetFile: File) {
        targetFile.parentFile?.mkdirs()
        assets.open(assetPath).use { input ->
            targetFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }
    }

    private fun stopWakeWordMode() {
        if (!isServiceActive && speechService == null && model == null) return

        isServiceActive = false
        isCaptureInProgress = false
        cancelWakePromptNotification()
        speechService?.stop()
        speechService = null
        model?.close()
        model = null
        voiceRepository.updateBroState(
            enabled = false,
            phase = BroVoicePhase.Disabled,
            status = getString(R.string.bro_mode_disabled_status)
        )
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun publishBroState(
        phase: BroVoicePhase,
        status: String,
        enabled: Boolean = isServiceActive
    ) {
        voiceRepository.updateBroState(
            enabled = enabled,
            phase = phase,
            status = status
        )
        updateNotification(status)
    }

    private fun updateNotification(text: String) {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val notification: Notification = buildNotification(text)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun buildNotification(statusText: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java)
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, BroWakeWordService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(getString(R.string.bro_service_notification_title))
            .setContentText(statusText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(statusText))
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .addAction(
                android.R.drawable.ic_media_pause,
                getString(R.string.bro_service_stop),
                stopPendingIntent
            )
            .build()
    }

    private fun showWakePromptNotification() {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val pendingIntent = PendingIntent.getActivity(
            this,
            2,
            createVoiceCaptureIntent(),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, WAKE_PROMPT_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(getString(R.string.bro_service_wake_prompt_title))
            .setContentText(getString(R.string.bro_service_wake_prompt_text))
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    getString(R.string.bro_service_wake_prompt_text)
                )
            )
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .build()

        manager.notify(WAKE_PROMPT_NOTIFICATION_ID, notification)
    }

    private fun cancelWakePromptNotification() {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(WAKE_PROMPT_NOTIFICATION_ID)
    }

    private fun createVoiceCaptureIntent(): Intent {
        return Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(EXTRA_TRIGGER_VOICE_CAPTURE, true)
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager

        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val serviceChannel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.bro_service_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.bro_service_channel_description)
            }
            manager.createNotificationChannel(serviceChannel)
        }

        if (manager.getNotificationChannel(WAKE_PROMPT_CHANNEL_ID) == null) {
            val promptChannel = NotificationChannel(
                WAKE_PROMPT_CHANNEL_ID,
                getString(R.string.bro_service_wake_prompt_title),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.bro_service_wake_prompt_text)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(promptChannel)
        }
    }

    override fun onPartialResult(hypothesis: String?) {
        val partial = parseHypothesisField(hypothesis, "partial")
        if (partial.isNotBlank()) {
            Log.d(logTag, "Partial result: $partial")
            handleRecognizedText(partial)
        }
    }

    override fun onResult(hypothesis: String?) {
        val text = parseHypothesisField(hypothesis, "text")
        if (text.isNotBlank()) {
            handleRecognizedText(text)
        }
    }

    override fun onFinalResult(hypothesis: String?) {
        val text = parseHypothesisField(hypothesis, "text")
        if (text.isNotBlank()) {
            handleRecognizedText(text)
        }
    }

    override fun onError(exception: Exception?) {
        Log.e(logTag, "SpeechService error", exception)
        publishBroState(
            phase = BroVoicePhase.Error,
            status = getString(
                R.string.bro_service_start_failed,
                exception?.localizedMessage ?: "unknown error"
            )
        )
    }

    override fun onTimeout() {
        publishBroState(
            phase = BroVoicePhase.Armed,
            status = getString(R.string.bro_service_hotword_listening)
        )
    }

    private fun parseHypothesisField(hypothesis: String?, field: String): String {
        if (hypothesis.isNullOrBlank()) return ""
        return runCatching {
            JSONObject(hypothesis).optString(field, "")
        }.getOrDefault("")
    }

    private fun normalizeWakeText(text: String): String {
        return text
            .lowercase()
            .replace('ё', 'е')
            .replace(Regex("[^\\p{L}\\p{Nd}\\s]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun containsWakeWord(normalized: String): Boolean {
        val tokens = normalized.split(' ').filter { it.isNotBlank() }
        return tokens.any { token ->
            token in WAKE_WORD_VARIANTS || token.contains(WAKE_WORD)
        }
    }

    companion object {
        private const val CHANNEL_ID = "bro_wake_word_channel"
        private const val WAKE_PROMPT_CHANNEL_ID = "bro_wake_prompt_channel"
        private const val NOTIFICATION_ID = 101
        private const val WAKE_PROMPT_NOTIFICATION_ID = 102
        private const val FOREGROUND_SERVICE_TYPE_MICROPHONE = 128
        private const val SAMPLE_RATE = 16000.0f
        private const val WAKE_WORD = "бро"
        private const val MODEL_ASSET_DIR = "model-ru"
        private const val MODEL_STORAGE_DIR = "vosk-model-ru"
        private const val WAKE_WORD_COOLDOWN_MS = 4000L
        private const val WAKE_WORD_GRAMMAR = "[\"бро\", \"бра\", \"про\", \"bro\", \"брат\", \"[unk]\"]"
        private val WAKE_WORD_VARIANTS = setOf("бро", "бра", "про", "bro", "брат")

        const val ACTION_START = "com.kiril.voiceconcierge.action.START_BRO_MODE"
        const val ACTION_STOP = "com.kiril.voiceconcierge.action.STOP_BRO_MODE"
        const val ACTION_RESUME_LISTENING = "com.kiril.voiceconcierge.action.RESUME_BRO_MODE"
        const val ACTION_CAPTURE_STARTED = "com.kiril.voiceconcierge.action.CAPTURE_STARTED"
        const val EXTRA_TRIGGER_VOICE_CAPTURE = "extra_trigger_voice_capture"
        const val EXTRA_SUBMIT_RECOGNIZED_COMMAND = "extra_submit_recognized_command"

        fun startIntent(context: Context): Intent {
            return Intent(context, BroWakeWordService::class.java).apply {
                action = ACTION_START
            }
        }

        fun stopIntent(context: Context): Intent {
            return Intent(context, BroWakeWordService::class.java).apply {
                action = ACTION_STOP
            }
        }

        fun resumeIntent(context: Context): Intent {
            return Intent(context, BroWakeWordService::class.java).apply {
                action = ACTION_RESUME_LISTENING
            }
        }

        fun captureStartedIntent(context: Context): Intent {
            return Intent(context, BroWakeWordService::class.java).apply {
                action = ACTION_CAPTURE_STARTED
            }
        }
    }
}
