package com.kiril.voiceconcierge.feature.assistant.presentation

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.speech.RecognizerIntent
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.ContextCompat.startForegroundService
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kiril.voiceconcierge.R
import com.kiril.voiceconcierge.core.ui.components.ConciergeBackdrop
import com.kiril.voiceconcierge.core.ui.components.ConciergeBottomPanel
import com.kiril.voiceconcierge.core.ui.components.ConciergeDecisionCard
import com.kiril.voiceconcierge.core.ui.components.ConciergeMessageBubble
import com.kiril.voiceconcierge.core.ui.components.ConciergeStatusPill
import com.kiril.voiceconcierge.core.ui.theme.BrandBlue
import com.kiril.voiceconcierge.core.ui.theme.BrandMint
import com.kiril.voiceconcierge.core.ui.theme.SurfaceRaised
import com.kiril.voiceconcierge.core.ui.theme.SurfaceSoft
import com.kiril.voiceconcierge.core.ui.theme.TextMuted
import com.kiril.voiceconcierge.domain.model.AssistantMode
import com.kiril.voiceconcierge.domain.model.ExecutableAction
import com.kiril.voiceconcierge.domain.model.MediaCommand
import com.kiril.voiceconcierge.domain.model.SystemPanel
import com.kiril.voiceconcierge.domain.model.VolumeCommand
import com.kiril.voiceconcierge.service.BroWakeWordService
import com.kiril.voiceconcierge.service.TelegramComposeAccessibilityService
import com.kiril.voiceconcierge.voice.VoiceCaptureTriggerBus
import com.kiril.voiceconcierge.voice.VoiceLaunchAction

@Composable
fun AssistantRoute(
    viewModel: AssistantViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingRecordAction by remember { mutableStateOf<RecordAudioAction?>(null) }

    val speechRecognizerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val text = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
            ?.trim()

        if (!text.isNullOrBlank()) {
            viewModel.onEvent(AssistantEvent.OnVoiceCommandRecognized(text))
        }
    }

    val recordPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            when (pendingRecordAction) {
                RecordAudioAction.StartListening -> {
                    viewModel.onEvent(AssistantEvent.OnMicClick)
                    speechRecognizerLauncher.launch(buildSpeechRecognizerIntent(context))
                }
                RecordAudioAction.CheckMicrophone -> viewModel.onEvent(AssistantEvent.OnMicrophoneCheckClick)
                RecordAudioAction.ToggleBroMode -> viewModel.onEvent(AssistantEvent.OnBroModeToggleClick)
                null -> Unit
            }
        }
        pendingRecordAction = null
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.onEvent(AssistantEvent.OnContactsPermissionGranted)
        } else {
            viewModel.onEvent(AssistantEvent.OnContactsPermissionDenied)
        }
    }

    LaunchedEffect(viewModel, context) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is AssistantEffect.ExecuteAction -> {
                    effect.action.executeOnDevice(context)
                }

                AssistantEffect.RequestContactsPermission -> {
                    val hasContactsPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_CONTACTS
                    ) == PackageManager.PERMISSION_GRANTED

                    if (hasContactsPermission) {
                        viewModel.onEvent(AssistantEvent.OnContactsPermissionGranted)
                    } else {
                        contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                    }
                }

                AssistantEffect.RequestVoiceCapture -> {
                    speechRecognizerLauncher.launch(buildSpeechRecognizerIntent(context))
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        VoiceCaptureTriggerBus.action.collect { action ->
            when (action) {
                VoiceLaunchAction.RequestCapture -> {
                    viewModel.onEvent(AssistantEvent.OnMicClick)
                    speechRecognizerLauncher.launch(buildSpeechRecognizerIntent(context))
                    VoiceCaptureTriggerBus.consume(action)
                }

                is VoiceLaunchAction.SubmitRecognizedCommand -> {
                    viewModel.onEvent(AssistantEvent.OnVoiceCommandRecognized(action.text))
                    VoiceCaptureTriggerBus.consume(action)
                }

                null -> Unit
            }
        }
    }

    LaunchedEffect(state.isBroModeEnabled, context) {
        if (state.isBroModeEnabled) {
            startForegroundService(context, BroWakeWordService.startIntent(context))
        } else {
            context.startService(BroWakeWordService.stopIntent(context))
        }
    }

    AssistantScreen(
        state = state,
        onEvent = { event ->
            when (event) {
                AssistantEvent.OnMicClick -> {
                    val hasRecordPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED

                    if (hasRecordPermission) {
                        viewModel.onEvent(event)
                        speechRecognizerLauncher.launch(buildSpeechRecognizerIntent(context))
                    } else {
                        pendingRecordAction = RecordAudioAction.StartListening
                        recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }

                AssistantEvent.OnMicrophoneCheckClick -> {
                    val hasRecordPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED

                    if (hasRecordPermission) {
                        viewModel.onEvent(event)
                    } else {
                        pendingRecordAction = RecordAudioAction.CheckMicrophone
                        recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }

                AssistantEvent.OnBroModeToggleClick -> {
                    val hasRecordPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED

                    if (hasRecordPermission) {
                        viewModel.onEvent(event)
                    } else {
                        pendingRecordAction = RecordAudioAction.ToggleBroMode
                        recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }

                AssistantEvent.OnDismissOnboarding,
                is AssistantEvent.OnQuickActionClick,
                is AssistantEvent.OnVoiceCommandRecognized,
                is AssistantEvent.OnCommandInputChanged,
                is AssistantEvent.OnContactSelected,
                AssistantEvent.OnCommandSubmit,
                AssistantEvent.OnConfirmPendingContactAction,
                AssistantEvent.OnDismissContactFlow,
                AssistantEvent.OnContactsPermissionGranted,
                AssistantEvent.OnContactsPermissionDenied -> viewModel.onEvent(event)
            }
        }
    )
}

private fun buildSpeechRecognizerIntent(context: Context): Intent {
    return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_PROMPT, "\u0421\u043A\u0430\u0436\u0438\u0442\u0435 \u043A\u043E\u043C\u0430\u043D\u0434\u0443")
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
    }
}

private enum class RecordAudioAction {
    StartListening,
    CheckMicrophone,
    ToggleBroMode
}

private fun ExecutableAction.executeOnDevice(context: Context) {
    when (this) {
        is ExecutableAction.OpenDialer -> {
            val uri = if (phoneNumber.isNullOrBlank()) Uri.parse("tel:") else Uri.parse("tel:$phoneNumber")
            context.startActivity(
                Intent(Intent.ACTION_DIAL, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }

        is ExecutableAction.OpenSms -> {
            context.startActivity(
                Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(phoneNumber)}")).apply {
                    putExtra("sms_body", message)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }

        is ExecutableAction.OpenApp -> {
            context.packageManager.getLaunchIntentForPackage(packageName)?.let { launchIntent ->
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
            }
        }

        is ExecutableAction.OpenExternalUri -> {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(uri)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
        }

        is ExecutableAction.OpenTelegramChat -> {
            runCatching {
                val cleanUsername = username.trim().removePrefix("@")
                if (!draftText.isNullOrBlank()) {
                    TelegramComposeAccessibilityService.queueCompose(
                        context = context,
                        username = cleanUsername,
                        message = draftText
                    )
                }
                val telegramUri = Uri.parse("https://t.me/$cleanUsername")
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, telegramUri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        `package` = "org.telegram.messenger"
                    }
                )
            }
        }

        is ExecutableAction.OpenTelegramLink -> {
            runCatching {
                if (!draftText.isNullOrBlank()) {
                    TelegramComposeAccessibilityService.queueCompose(
                        context = context,
                        username = "group",
                        message = draftText
                    )
                }
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(link)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        `package` = "org.telegram.messenger"
                    }
                )
            }
        }

        is ExecutableAction.OpenContentUri -> {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(Uri.parse(uri), mimeType ?: "*/*")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                )
            }
        }

        is ExecutableAction.OpenDocumentPicker -> {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                        putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes.toTypedArray())
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                )
            }
        }

        is ExecutableAction.OpenNavigation -> {
            val query = destination.ifBlank { "maps" }
            val encoded = Uri.encode(query)
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }

        is ExecutableAction.ToggleFlashlight -> {
            runCatching {
                val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                    val characteristics = cameraManager.getCameraCharacteristics(id)
                    characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                }
                if (cameraId != null) {
                    cameraManager.setTorchMode(cameraId, enabled)
                }
            }
        }

        is ExecutableAction.AdjustVolume -> {
            runCatching {
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                when (command) {
                    VolumeCommand.Up -> audioManager.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        AudioManager.ADJUST_RAISE,
                        AudioManager.FLAG_SHOW_UI
                    )
                    VolumeCommand.Down -> audioManager.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        AudioManager.ADJUST_LOWER,
                        AudioManager.FLAG_SHOW_UI
                    )
                    VolumeCommand.Mute -> audioManager.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        AudioManager.ADJUST_MUTE,
                        AudioManager.FLAG_SHOW_UI
                    )
                    VolumeCommand.Max -> {
                        val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                        audioManager.setStreamVolume(
                            AudioManager.STREAM_MUSIC,
                            maxVolume,
                            AudioManager.FLAG_SHOW_UI
                        )
                    }
                }
            }
        }

        is ExecutableAction.OpenSystemPanel -> {
            val intent = when (panel) {
                SystemPanel.Wifi -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
                    } else {
                        Intent(Settings.ACTION_WIFI_SETTINGS)
                    }
                }
                SystemPanel.Bluetooth -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
                SystemPanel.NotificationAccess -> Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            }.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }

        is ExecutableAction.ControlMedia -> {
            runCatching {
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                val keyCode = when (command) {
                    MediaCommand.Play -> KeyEvent.KEYCODE_MEDIA_PLAY
                    MediaCommand.Pause -> KeyEvent.KEYCODE_MEDIA_PAUSE
                    MediaCommand.Next -> KeyEvent.KEYCODE_MEDIA_NEXT
                    MediaCommand.Previous -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
                    MediaCommand.PlayPause -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                }
                audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
                audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
            }
        }
    }
}

@Composable
fun AssistantScreen(
    state: AssistantUiState,
    onEvent: (AssistantEvent) -> Unit
) {
    val isMicActive = state.mode == AssistantMode.Listening || state.mode == AssistantMode.Processing
    val showConversation = state.recognizedText.isNotBlank() ||
        state.contactCandidates.isNotEmpty() ||
        (state.assistantReply.isNotBlank() && state.mode != AssistantMode.Idle) ||
        state.errorMessage != null

    ConciergeBackdrop {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 20.dp)
            ) {
                if (state.isBroModeEnabled) {
                    ConciergeStatusPill(
                        text = state.broModeStatus ?: "\u0420\u0435\u0436\u0438\u043C \u0411\u0440\u043E \u0430\u043A\u0442\u0438\u0432\u0435\u043D",
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(top = if (state.isBroModeEnabled) 18.dp else 32.dp)
                ) {
                    when {
                        state.pendingConfirmationText != null -> {
                            ConciergeDecisionCard(
                                text = state.pendingConfirmationText,
                                helperText = "\u041F\u043E\u0434\u0442\u0432\u0435\u0440\u0434\u0438\u0442\u0435 \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u0435 \u0433\u043E\u043B\u043E\u0441\u043E\u043C \u0438\u043B\u0438 \u043A\u043D\u043E\u043F\u043A\u0430\u043C\u0438 \u043D\u0438\u0436\u0435",
                                primaryText = "\u0414\u0430",
                                secondaryText = "\u041D\u0435\u0442",
                                onPrimaryClick = { onEvent(AssistantEvent.OnConfirmPendingContactAction) },
                                onSecondaryClick = { onEvent(AssistantEvent.OnDismissContactFlow) },
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .fillMaxWidth()
                                    .padding(horizontal = 28.dp)
                            )
                        }

                        showConversation -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                if (state.recognizedText.isNotBlank()) {
                                    item {
                                        ConciergeMessageBubble(text = state.recognizedText)
                                    }
                                }

                                if (state.assistantReply.isNotBlank()) {
                                    item {
                                        ConciergeMessageBubble(
                                            text = state.assistantReply,
                                            assistant = true,
                                            subtle = state.mode == AssistantMode.Error
                                        )
                                    }
                                }

                                state.errorMessage?.let { error ->
                                    item {
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(18.dp),
                                            colors = CardDefaults.cardColors(containerColor = Color(0xFF362022))
                                        ) {
                                            Text(
                                                text = error,
                                                modifier = Modifier.padding(16.dp),
                                                color = Color(0xFFFFC7C7),
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                    }
                                }

                                if (state.microphoneCheckStatus != null) {
                                    item {
                                        Text(
                                            text = state.microphoneCheckStatus,
                                            color = TextMuted,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }

                                items(state.contactCandidates, key = { it.id }) { contact ->
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(20.dp),
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFFD9D9D9))
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = contact.displayName,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = Color(0xFF252525)
                                            )
                                            Text(
                                                text = contact.phoneNumber,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color(0xFF494949)
                                            )
                                            TextButton(
                                                onClick = { onEvent(AssistantEvent.OnContactSelected(contact.id)) },
                                                colors = ButtonDefaults.textButtonColors(contentColor = BrandBlue)
                                            ) {
                                                Text("\u0412\u044B\u0431\u0440\u0430\u0442\u044C")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = state.assistantReply,
                                    color = Color.White.copy(alpha = 0.92f),
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.padding(horizontal = 34.dp)
                                )
                            }
                        }
                    }
                }

                TextButton(
                    onClick = { onEvent(AssistantEvent.OnBroModeToggleClick) },
                    colors = ButtonDefaults.textButtonColors(contentColor = if (state.isBroModeEnabled) BrandMint else BrandBlue),
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 6.dp)
                ) {
                    Text(if (state.isBroModeEnabled) "\u0412\u044B\u043A\u043B\u044E\u0447\u0438\u0442\u044C \u0440\u0435\u0436\u0438\u043C \u0411\u0440\u043E" else "\u0412\u043A\u043B\u044E\u0447\u0438\u0442\u044C \u0440\u0435\u0436\u0438\u043C \u0411\u0440\u043E")
                }

                ConciergeBottomPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    inputArea = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = state.commandInput,
                                onValueChange = { onEvent(AssistantEvent.OnCommandInputChanged(it)) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(24.dp),
                                placeholder = {
                                    Text(
                                        text = "\u0412\u0432\u0435\u0434\u0438\u0442\u0435 \u043A\u043E\u043C\u0430\u043D\u0434\u0443 \u0432\u0440\u0443\u0447\u043D\u0443\u044E",
                                        color = TextMuted
                                    )
                                },
                                trailingIcon = {
                                    IconButton(onClick = { onEvent(AssistantEvent.OnCommandSubmit) }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Mic,
                                            contentDescription = "\u041E\u0442\u043F\u0440\u0430\u0432\u0438\u0442\u044C \u043A\u043E\u043C\u0430\u043D\u0434\u0443",
                                            tint = if (state.commandInput.isBlank()) TextMuted else BrandBlue
                                        )
                                    }
                                },
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = SurfaceSoft.copy(alpha = 0.94f),
                                    unfocusedContainerColor = SurfaceSoft.copy(alpha = 0.94f),
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    cursorColor = BrandMint,
                                    focusedPlaceholderColor = TextMuted,
                                    unfocusedPlaceholderColor = TextMuted
                                ),
                                singleLine = true
                            )
                            if (state.quickActions.isNotEmpty()) {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color.Transparent),
                                    userScrollEnabled = false,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    item {
                                        androidx.compose.foundation.lazy.LazyRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            items(state.quickActions.size) { index ->
                                                val action = state.quickActions[index]
                                                Card(
                                                    shape = RoundedCornerShape(999.dp),
                                                    colors = CardDefaults.cardColors(containerColor = SurfaceRaised)
                                                ) {
                                                    TextButton(
                                                        onClick = { onEvent(AssistantEvent.OnQuickActionClick(action.utterance)) }
                                                    ) {
                                                        Text(action.title, color = Color.White)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    },
                    active = isMicActive,
                    onMicClick = { onEvent(AssistantEvent.OnMicClick) },
                    micIcon = Icons.Outlined.Mic,
                    micContentDescription = stringResource(R.string.assistant_mic_cd),
                    dotActive = state.mode != AssistantMode.Error,
                    waveformAccent = state.mode == AssistantMode.Speaking
                )
            }

            if (state.showOnboardingDialog) {
                AlertDialog(
                    onDismissRequest = { onEvent(AssistantEvent.OnDismissOnboarding) },
                    title = {
                        Text(
                            text = stringResource(R.string.onboarding_title),
                            color = Color.White
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.onboarding_description),
                            color = Color.White.copy(alpha = 0.88f),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = { onEvent(AssistantEvent.OnDismissOnboarding) }) {
                            Text(
                                text = stringResource(R.string.onboarding_confirm),
                                color = BrandBlue
                            )
                        }
                    },
                    containerColor = Color(0xFF1D1D1F),
                    tonalElevation = 8.dp,
                    titleContentColor = Color.White,
                    textContentColor = Color.White.copy(alpha = 0.88f)
                )
            }
        }
    }
}



