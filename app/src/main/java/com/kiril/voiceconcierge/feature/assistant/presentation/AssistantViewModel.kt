package com.kiril.voiceconcierge.feature.assistant.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kiril.voiceconcierge.R
import com.kiril.voiceconcierge.core.resources.StringProvider
import com.kiril.voiceconcierge.domain.model.AssistantMode
import com.kiril.voiceconcierge.domain.model.AssistantVoicePhase
import com.kiril.voiceconcierge.domain.model.BroVoicePhase
import com.kiril.voiceconcierge.domain.model.CommandStatus
import com.kiril.voiceconcierge.domain.model.ContactLookupResult
import com.kiril.voiceconcierge.domain.model.ContactMatch
import com.kiril.voiceconcierge.domain.model.ExecutableAction
import com.kiril.voiceconcierge.domain.model.IntentType
import com.kiril.voiceconcierge.domain.model.ParsedIntent
import com.kiril.voiceconcierge.domain.repository.NotificationRepository
import com.kiril.voiceconcierge.data.repository.AndroidTelegramLinkRepository
import com.kiril.voiceconcierge.data.repository.AndroidTelegramGroupRepository
import com.kiril.voiceconcierge.feature.assistant.domain.usecase.BuildAssistantReplyUseCase
import com.kiril.voiceconcierge.feature.assistant.domain.usecase.CheckMicrophoneUseCase
import com.kiril.voiceconcierge.feature.assistant.domain.usecase.ExecuteParsedIntentUseCase
import com.kiril.voiceconcierge.feature.assistant.domain.usecase.FindContactMatchesUseCase
import com.kiril.voiceconcierge.feature.assistant.domain.usecase.GetQuickActionsUseCase
import com.kiril.voiceconcierge.feature.assistant.domain.usecase.MarkAssistantOnboardingSeenUseCase
import com.kiril.voiceconcierge.feature.assistant.domain.usecase.ObserveVoicePipelineStateUseCase
import com.kiril.voiceconcierge.feature.assistant.domain.usecase.ParseCommandUseCase
import com.kiril.voiceconcierge.feature.assistant.domain.usecase.SaveVoiceCommandUseCase
import com.kiril.voiceconcierge.feature.assistant.domain.usecase.ShouldShowAssistantOnboardingUseCase
import com.kiril.voiceconcierge.feature.assistant.domain.usecase.SpeakAssistantReplyUseCase
import com.kiril.voiceconcierge.feature.assistant.domain.usecase.UpdateAssistantVoiceStateUseCase
import com.kiril.voiceconcierge.feature.assistant.domain.usecase.UpdateBroVoiceStateUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class AssistantViewModel @Inject constructor(
    private val checkMicrophoneUseCase: CheckMicrophoneUseCase,
    observeVoicePipelineStateUseCase: ObserveVoicePipelineStateUseCase,
    private val updateAssistantVoiceStateUseCase: UpdateAssistantVoiceStateUseCase,
    private val updateBroVoiceStateUseCase: UpdateBroVoiceStateUseCase,
    private val parseCommandUseCase: ParseCommandUseCase,
    private val executeParsedIntentUseCase: ExecuteParsedIntentUseCase,
    private val findContactMatchesUseCase: FindContactMatchesUseCase,
    private val notificationRepository: NotificationRepository,
    private val telegramLinkRepository: AndroidTelegramLinkRepository,
    private val telegramGroupRepository: AndroidTelegramGroupRepository,
    private val buildAssistantReplyUseCase: BuildAssistantReplyUseCase,
    private val speakAssistantReplyUseCase: SpeakAssistantReplyUseCase,
    private val saveVoiceCommandUseCase: SaveVoiceCommandUseCase,
    private val shouldShowAssistantOnboardingUseCase: ShouldShowAssistantOnboardingUseCase,
    private val markAssistantOnboardingSeenUseCase: MarkAssistantOnboardingSeenUseCase,
    private val stringProvider: StringProvider,
    getQuickActionsUseCase: GetQuickActionsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AssistantUiState(
            assistantReply = stringProvider.get(R.string.assistant_idle_prompt),
            quickActions = getQuickActionsUseCase(),
            showOnboardingDialog = shouldShowAssistantOnboardingUseCase()
        )
    )
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<AssistantEffect>()
    val effects: SharedFlow<AssistantEffect> = _effects.asSharedFlow()

    private var lastContactContext: ContactMatch? = null
    private var lastOpenedAppContext: String? = null
    private var lastNotificationAppContext: String? = null
    private var lastNavigationDestinationContext: String? = null
    private var pendingTelegramMessageCapture = false

    init {
        viewModelScope.launch {
            observeVoicePipelineStateUseCase().collect { pipeline ->
                _uiState.update { current ->
                    current.copy(
                        mode = mapAssistantPhase(pipeline.assistantPhase),
                        isBroModeEnabled = pipeline.broModeEnabled,
                        recognizedText = if (pipeline.assistantTranscript.isNotBlank()) {
                            pipeline.assistantTranscript
                        } else {
                            current.recognizedText
                        },
                        assistantReply = pipeline.assistantMessage ?: current.assistantReply,
                        errorMessage = pipeline.assistantError,
                        broModeStatus = pipeline.broStatus
                    )
                }
            }
        }
    }

    fun onEvent(event: AssistantEvent) {
        when (event) {
            AssistantEvent.OnMicClick -> prepareForVoiceInput()
            AssistantEvent.OnMicrophoneCheckClick -> checkMicrophone()
            AssistantEvent.OnBroModeToggleClick -> toggleBroMode()
            AssistantEvent.OnDismissOnboarding -> dismissOnboarding()
            is AssistantEvent.OnQuickActionClick -> submitCommand(event.utterance)
            is AssistantEvent.OnVoiceCommandRecognized -> submitCommand(event.text)
            is AssistantEvent.OnCommandInputChanged -> {
                _uiState.update { it.copy(commandInput = event.value) }
            }
            AssistantEvent.OnCommandSubmit -> submitTypedCommand()
            is AssistantEvent.OnContactSelected -> selectContact(event.contactId)
            AssistantEvent.OnConfirmPendingContactAction -> confirmPendingContactAction()
            AssistantEvent.OnDismissContactFlow -> clearContactFlow()
            AssistantEvent.OnContactsPermissionGranted -> retryPendingContactLookup()
            AssistantEvent.OnContactsPermissionDenied -> onContactsPermissionDenied()
        }
    }

    private fun dismissOnboarding() {
        _uiState.update { it.copy(showOnboardingDialog = false) }
        markAssistantOnboardingSeenUseCase()
    }

    private fun prepareForVoiceInput() {
        val reply = stringProvider.get(R.string.assistant_listening)
        _uiState.update {
            it.copy(
                recognizedText = "",
                assistantReply = reply,
                errorMessage = null,
                pendingConfirmationText = null,
                contactCandidates = emptyList(),
                selectedContact = null,
                pendingContactAction = null,
                pendingSmsMessage = null,
                pendingContactQuery = null
            )
        }
        updateAssistantVoiceStateUseCase(
            phase = AssistantVoicePhase.Listening,
            transcript = "",
            message = reply,
            error = null
        )
    }

    private fun toggleBroMode() {
        val nextEnabled = !_uiState.value.isBroModeEnabled
        updateBroVoiceStateUseCase(
            enabled = nextEnabled,
            phase = if (nextEnabled) BroVoicePhase.LoadingModel else BroVoicePhase.Disabled,
            status = if (nextEnabled) {
                stringProvider.get(R.string.bro_service_model_loading)
            } else {
                stringProvider.get(R.string.bro_mode_disabled_status)
            }
        )
    }

    private fun checkMicrophone() {
        viewModelScope.launch {
            val runningMessage = stringProvider.get(R.string.mic_check_running)
            _uiState.update {
                it.copy(
                    mode = AssistantMode.Processing,
                    assistantReply = runningMessage,
                    errorMessage = null,
                    microphoneCheckStatus = null
                )
            }
            updateAssistantVoiceStateUseCase(
                phase = AssistantVoicePhase.Recognizing,
                transcript = _uiState.value.recognizedText,
                message = runningMessage,
                error = null
            )

            val result = checkMicrophoneUseCase()
            val isSuccess = result == stringProvider.get(R.string.mic_check_success)

            _uiState.update {
                it.copy(
                    mode = if (isSuccess) AssistantMode.Idle else AssistantMode.Error,
                    assistantReply = result,
                    errorMessage = if (isSuccess) null else result,
                    microphoneCheckStatus = result
                )
            }
            updateAssistantVoiceStateUseCase(
                phase = if (isSuccess) AssistantVoicePhase.Idle else AssistantVoicePhase.Error,
                transcript = _uiState.value.recognizedText,
                message = result,
                error = if (isSuccess) null else result
            )
        }
    }

    private fun submitTypedCommand() {
        val command = _uiState.value.commandInput.trim()
        if (command.isBlank()) return

        submitCommand(command)
    }

    private fun submitCommand(command: String) {
        viewModelScope.launch {
            processRecognizedCommand(command.trim())
        }
    }

    private fun resetTransientUi(recognized: String) {
        _uiState.update {
            it.copy(
                mode = AssistantMode.Processing,
                commandInput = "",
                recognizedText = recognized,
                pendingConfirmationText = null,
                errorMessage = null,
                contactCandidates = emptyList(),
                selectedContact = null,
                pendingContactAction = null,
                pendingSmsMessage = null,
                pendingContactQuery = null
            )
        }
        updateAssistantVoiceStateUseCase(
            phase = AssistantVoicePhase.Recognizing,
            transcript = recognized,
            message = null,
            error = null
        )
    }

    private suspend fun processRecognizedCommand(recognized: String) {
        resetTransientUi(recognized)
        if (pendingTelegramMessageCapture) {
            pendingTelegramMessageCapture = false
            executeTelegramMessageCompose(
                recognized = recognized,
                message = recognized
            )
            return
        }
        parseTelegramWriteFollowUp(recognized)?.let { followUp ->
            if (followUp.needsDictation) {
                beginTelegramMessageDictation(recognized)
            } else {
                executeTelegramMessageCompose(
                    recognized = recognized,
                    message = followUp.message.orEmpty()
                )
            }
            return
        }
        parseContextFollowUp(recognized)?.let { contextFollowUp ->
            executeLastContactAction(
                recognized = recognized,
                action = contextFollowUp.action,
                message = contextFollowUp.message
            )
            return
        }
        parseTelegramGroupCommand(recognized)?.let { groupCommand ->
            executeTelegramGroupCommand(recognized, groupCommand)
            return
        }
        parseTelegramChatCommand(recognized)?.let { contactQuery ->
            handleContactFlow(
                recognized = recognized,
                contactQuery = contactQuery,
                action = PendingContactAction.TelegramChat,
                message = null
            )
            return
        }
        if (isNotificationFollowUpPhrase(recognized) && lastNotificationAppContext == null) {
            val reply = "\u041a\u043e\u043c\u0430\u043d\u0434\u044b \u00ab\u043e\u0442\u0432\u0435\u0442\u044c \u0442\u0430\u043c\u00bb \u0438 \u00ab\u043f\u0440\u043e\u0447\u0438\u0442\u0430\u0439 \u043f\u043e\u0441\u043b\u0435\u0434\u043d\u0435\u0435 \u0441\u043e\u043e\u0431\u0449\u0435\u043d\u0438\u0435\u00bb \u0440\u0430\u0431\u043e\u0442\u0430\u044e\u0442 \u043f\u043e \u043a\u043e\u043d\u0442\u0435\u043a\u0441\u0442\u0443 \u0443\u0432\u0435\u0434\u043e\u043c\u043b\u0435\u043d\u0438\u0439. \u0421\u043d\u0430\u0447\u0430\u043b\u0430 \u0441\u043a\u0430\u0436\u0438\u0442\u0435 \u00ab\u041f\u0440\u043e\u0447\u0438\u0442\u0430\u0439 \u0443\u0432\u0435\u0434\u043e\u043c\u043b\u0435\u043d\u0438\u044f\u00bb."
            _uiState.update {
                it.copy(mode = AssistantMode.Error, assistantReply = reply, errorMessage = reply)
            }
            updateAssistantVoiceStateUseCase(
                phase = AssistantVoicePhase.Error,
                transcript = recognized,
                message = reply,
                error = reply
            )
            return
        }
        parseAppNotificationFollowUp(recognized)?.let { followUpIntent ->
            executeDirectIntent(recognized, followUpIntent)
            return
        }
        parseMapFollowUp(recognized)?.let { followUpIntent ->
            executeDirectIntent(recognized, followUpIntent)
            return
        }
        val parsedIntent = parseCommandUseCase(recognized)

        when (parsedIntent.type) {
            IntentType.CallContact -> {
                val usesContext = parsedIntent.slots["use_context"] == "last_contact"
                if (usesContext) {
                    executeLastContactAction(
                        recognized = recognized,
                        action = PendingContactAction.Call,
                        message = null
                    )
                } else if (isDirectPhoneNumber(parsedIntent.payload)) {
                    executeDirectIntent(recognized, parsedIntent)
                } else {
                    handleContactFlow(
                        recognized = recognized,
                        contactQuery = parsedIntent.payload,
                        action = PendingContactAction.Call,
                        message = null
                    )
                }
            }

            IntentType.SendSms -> {
                val usesContext = parsedIntent.slots["use_context"] == "last_contact"
                val contactQuery = parsedIntent.slots["contact"].orEmpty()
                val message = parsedIntent.slots["message"].orEmpty()
                if (usesContext) {
                    executeLastContactAction(
                        recognized = recognized,
                        action = PendingContactAction.Sms,
                        message = message
                    )
                } else if (isDirectPhoneNumber(parsedIntent.payload)) {
                    executeDirectIntent(recognized, parsedIntent)
                } else {
                    handleContactFlow(
                        recognized = recognized,
                        contactQuery = contactQuery,
                        action = PendingContactAction.Sms,
                        message = message
                    )
                }
            }

            else -> executeDirectIntent(recognized, parsedIntent)
        }
    }

    private suspend fun executeDirectIntent(recognized: String, parsedIntent: ParsedIntent) {
        val executionResult = executeParsedIntentUseCase(parsedIntent)
        if (parsedIntent.type == IntentType.OpenApp && parsedIntent.payload.isNotBlank()) {
            lastOpenedAppContext = parsedIntent.payload
        }
        if (parsedIntent.type == IntentType.OpenNavigation) {
            lastOpenedAppContext = "\u041a\u0430\u0440\u0442\u044b"
            lastNavigationDestinationContext = parsedIntent.payload.takeIf { it.isNotBlank() }
                ?: lastNavigationDestinationContext
        }
        if (parsedIntent.type == IntentType.ReadNotifications) {
            lastNotificationAppContext = parsedIntent.slots["app"]
                ?.takeIf { it.isNotBlank() }
                ?: notificationRepository.getRecentNotifications(limit = 1).firstOrNull()?.packageName
                ?: notificationRepository.getRecentNotifications(limit = 1).firstOrNull()?.appName
        }
        if (parsedIntent.type == IntentType.ReplyToNotification) {
            lastNotificationAppContext = parsedIntent.slots["app"]
                ?.takeIf { it.isNotBlank() }
                ?: lastNotificationAppContext
                ?: notificationRepository.getRecentNotifications(limit = 1).firstOrNull()?.packageName
                ?: notificationRepository.getRecentNotifications(limit = 1).firstOrNull()?.appName
        }
        val reply = buildAssistantReplyUseCase(recognized, executionResult)

        _uiState.update {
            it.copy(
                mode = AssistantMode.Executing,
                assistantReply = reply,
                pendingConfirmationText = null
            )
        }
        updateAssistantVoiceStateUseCase(
            phase = AssistantVoicePhase.Executing,
            transcript = recognized,
            message = reply,
            error = null
        )

        executionResult.action?.let { action ->
            _effects.emit(AssistantEffect.ExecuteAction(action))
        }

        speakAssistantReplyUseCase(reply)
        saveVoiceCommand(recognized, parsedIntent.type, CommandStatus.Success)

        updateAssistantVoiceStateUseCase(
            phase = AssistantVoicePhase.Speaking,
            transcript = recognized,
            message = reply,
            error = null
        )
        updateAssistantVoiceStateUseCase(
            phase = AssistantVoicePhase.Idle,
            transcript = recognized,
            message = reply,
            error = null
        )
    }

    private suspend fun handleContactFlow(
        recognized: String,
        contactQuery: String,
        action: PendingContactAction,
        message: String?
    ) {
        when (val lookup = findContactMatchesUseCase(contactQuery)) {
            ContactLookupResult.PermissionDenied -> {
                val reply = stringProvider.get(R.string.contact_permission_needed_continue)
                _uiState.update {
                    it.copy(
                        mode = AssistantMode.Executing,
                        assistantReply = reply,
                        pendingContactAction = action,
                        pendingSmsMessage = message,
                        pendingContactQuery = contactQuery,
                        errorMessage = null
                    )
                }
                updateAssistantVoiceStateUseCase(
                    phase = AssistantVoicePhase.Executing,
                    transcript = recognized,
                    message = reply,
                    error = null
                )
                _effects.emit(AssistantEffect.RequestContactsPermission)
            }

            ContactLookupResult.NoMatches -> {
                val error = stringProvider.get(R.string.contact_not_found, contactQuery)
                _uiState.update {
                    it.copy(
                        mode = AssistantMode.Error,
                        assistantReply = error,
                        errorMessage = error
                    )
                }
                updateAssistantVoiceStateUseCase(
                    phase = AssistantVoicePhase.Error,
                    transcript = recognized,
                    message = error,
                    error = error
                )
                saveVoiceCommand(recognized, mapActionToIntent(action), CommandStatus.Failed)
            }

            is ContactLookupResult.Success -> {
                val directTelegramContact = if (action == PendingContactAction.TelegramChat) {
                    pickBestTelegramContactMatch(contactQuery, lookup.contacts)
                } else {
                    null
                }

                if (lookup.contacts.size == 1 || directTelegramContact != null) {
                    executeContactAction(
                        recognized = recognized,
                        contact = directTelegramContact ?: lookup.contacts.first(),
                        action = action,
                        message = message,
                        pendingQuery = contactQuery
                    )
                } else {
                    val reply = stringProvider.get(R.string.contact_choose_variant)
                    _uiState.update {
                        it.copy(
                            mode = AssistantMode.Executing,
                            assistantReply = reply,
                            contactCandidates = lookup.contacts,
                            selectedContact = null,
                            pendingContactAction = action,
                            pendingSmsMessage = message,
                            pendingContactQuery = contactQuery,
                            pendingConfirmationText = null
                        )
                    }
                    updateAssistantVoiceStateUseCase(
                        phase = AssistantVoicePhase.Executing,
                        transcript = recognized,
                        message = reply,
                        error = null
                    )
                }
            }
        }
    }

    private fun pickBestTelegramContactMatch(
        query: String,
        contacts: List<ContactMatch>
    ): ContactMatch? {
        val normalizedQuery = normalizeFollowUpText(query)
        if (normalizedQuery.isBlank()) return contacts.firstOrNull()

        return contacts
            .map { contact -> scoreTelegramContactMatch(normalizedQuery, contact) to contact }
            .filter { it.first > 0 }
            .maxByOrNull { it.first }
            ?.second
            ?: contacts.firstOrNull()
    }

    private fun scoreTelegramContactMatch(
        normalizedQuery: String,
        contact: ContactMatch
    ): Int {
        val normalizedName = normalizeFollowUpText(contact.displayName)
        if (normalizedName == normalizedQuery) return 1000
        if (normalizedName.contains(normalizedQuery)) return 700 + normalizedQuery.length

        val queryTokens = normalizedQuery.split(" ").filter { it.isNotBlank() }
        val nameTokens = normalizedName.split(" ").filter { it.isNotBlank() }
        var score = 0
        queryTokens.forEach { queryToken ->
            nameTokens.forEach { nameToken ->
                if (nameToken == queryToken) {
                    score += 200 + queryToken.length
                } else if (nameToken.contains(queryToken) || queryToken.contains(nameToken)) {
                    score += 120 + minOf(queryToken.length, nameToken.length)
                } else {
                    val sharedPrefix = queryToken.commonPrefixWith(nameToken).length
                    if (sharedPrefix >= 3) {
                        score += 80 + sharedPrefix
                    }
                }
            }
        }
        return score
    }

    private fun selectContact(contactId: String) {
        val contact = _uiState.value.contactCandidates.firstOrNull { it.id == contactId } ?: return
        val action = _uiState.value.pendingContactAction ?: return
        val message = _uiState.value.pendingSmsMessage
        val recognized = _uiState.value.recognizedText
        val pendingQuery = _uiState.value.pendingContactQuery

        viewModelScope.launch {
            executeContactAction(
                recognized = recognized,
                contact = contact,
                action = action,
                message = message,
                pendingQuery = pendingQuery
            )
        }
    }

    private fun confirmPendingContactAction() {
        val contact = _uiState.value.selectedContact ?: return
        val action = _uiState.value.pendingContactAction ?: return

        viewModelScope.launch {
            val telegramUsername = if (action == PendingContactAction.TelegramChat) {
                telegramLinkRepository.getLinkForContact(contact.id)?.username
            } else null

            if (action == PendingContactAction.TelegramChat && telegramUsername.isNullOrBlank()) {
                val reply = "\u0414\u043b\u044f \u043a\u043e\u043d\u0442\u0430\u043a\u0442\u0430 ${contact.displayName} \u043d\u0435 \u043d\u0430\u0441\u0442\u0440\u043e\u0435\u043d Telegram username. \u041e\u0442\u043a\u0440\u043e\u0439\u0442\u0435 \u041d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0438 -> Telegram-\u0441\u0432\u044f\u0437\u043a\u0438 \u0438 \u0434\u043e\u0431\u0430\u0432\u044c\u0442\u0435 username."
                _uiState.update { it.copy(mode = AssistantMode.Error, assistantReply = reply, errorMessage = reply) }
                updateAssistantVoiceStateUseCase(
                    phase = AssistantVoicePhase.Error,
                    transcript = _uiState.value.recognizedText,
                    message = reply,
                    error = reply
                )
                saveVoiceCommand(_uiState.value.recognizedText, IntentType.OpenApp, CommandStatus.Failed)
                return@launch
            }

            val executableAction = when (action) {
                PendingContactAction.Call -> ExecutableAction.OpenDialer(contact.phoneNumber)
                PendingContactAction.Sms -> ExecutableAction.OpenSms(
                    phoneNumber = contact.phoneNumber,
                    message = _uiState.value.pendingSmsMessage.orEmpty()
                )
                PendingContactAction.TelegramChat -> ExecutableAction.OpenExternalUri("https://t.me/${telegramUsername.orEmpty()}")
            }

            val reply = when (action) {
                PendingContactAction.Call -> stringProvider.get(R.string.contact_open_call, contact.displayName)
                PendingContactAction.Sms -> stringProvider.get(R.string.contact_open_sms, contact.displayName)
                PendingContactAction.TelegramChat -> "\u041e\u0442\u043a\u0440\u044b\u0432\u0430\u044e \u0447\u0430\u0442 \u0432 Telegram \u0441 ${contact.displayName}"
            }

            _uiState.update {
                it.copy(
                    mode = AssistantMode.Executing,
                    assistantReply = reply,
                    pendingConfirmationText = null,
                    contactCandidates = emptyList()
                )
            }
            updateAssistantVoiceStateUseCase(
                phase = AssistantVoicePhase.Executing,
                transcript = _uiState.value.recognizedText,
                message = reply,
                error = null
            )

            _effects.emit(AssistantEffect.ExecuteAction(executableAction))
            speakAssistantReplyUseCase(reply)
            saveVoiceCommand(_uiState.value.recognizedText, mapActionToIntent(action), CommandStatus.Success)
            updateAssistantVoiceStateUseCase(
                phase = AssistantVoicePhase.Idle,
                transcript = _uiState.value.recognizedText,
                message = reply,
                error = null
            )
            _uiState.update {
                it.copy(
                    mode = AssistantMode.Idle,
                    selectedContact = null,
                    pendingContactAction = null,
                    pendingSmsMessage = null,
                    pendingContactQuery = null
                )
            }
        }
    }

    private fun clearContactFlow() {
        val reply = stringProvider.get(R.string.contact_flow_cancelled)
        _uiState.update {
            it.copy(
                pendingConfirmationText = null,
                contactCandidates = emptyList(),
                selectedContact = null,
                pendingContactAction = null,
                pendingSmsMessage = null,
                pendingContactQuery = null,
                assistantReply = reply,
                mode = AssistantMode.Idle
            )
        }
        updateAssistantVoiceStateUseCase(
            phase = AssistantVoicePhase.Idle,
            transcript = _uiState.value.recognizedText,
            message = reply,
            error = null
        )
    }

    private fun retryPendingContactLookup() {
        val query = _uiState.value.pendingContactQuery ?: return
        val action = _uiState.value.pendingContactAction ?: return
        val message = _uiState.value.pendingSmsMessage
        val recognized = _uiState.value.recognizedText

        viewModelScope.launch {
            handleContactFlow(
                recognized = recognized,
                contactQuery = query,
                action = action,
                message = message
            )
        }
    }

    private fun onContactsPermissionDenied() {
        val reply = stringProvider.get(R.string.contact_permission_denied_flow)
        val error = stringProvider.get(R.string.contact_permission_denied_error)
        _uiState.update {
            it.copy(
                mode = AssistantMode.Error,
                assistantReply = reply,
                errorMessage = error
            )
        }
        updateAssistantVoiceStateUseCase(
            phase = AssistantVoicePhase.Error,
            transcript = _uiState.value.recognizedText,
            message = reply,
            error = error
        )
    }

    private suspend fun executeLastContactAction(
        recognized: String,
        action: PendingContactAction,
        message: String?
    ) {
        val contact = lastContactContext
        if (contact == null) {
            val reply = "\u041d\u0435\u0442 \u0441\u043e\u0445\u0440\u0430\u043d\u0435\u043d\u043d\u043e\u0433\u043e \u0441\u043e\u0431\u0435\u0441\u0435\u0434\u043d\u0438\u043a\u0430. \u0421\u043d\u0430\u0447\u0430\u043b\u0430 \u043d\u0430\u0437\u043e\u0432\u0438\u0442\u0435 \u043a\u043e\u043d\u0442\u0430\u043a\u0442."
            _uiState.update {
                it.copy(
                    mode = AssistantMode.Error,
                    assistantReply = reply,
                    errorMessage = reply
                )
            }
            updateAssistantVoiceStateUseCase(
                phase = AssistantVoicePhase.Error,
                transcript = recognized,
                message = reply,
                error = reply
            )
            return
        }

        executeContactAction(
            recognized = recognized,
            contact = contact,
            action = action,
            message = message,
            pendingQuery = contact.displayName
        )
    }

    private data class ContextFollowUp(
        val action: PendingContactAction,
        val message: String?
    )


    private data class TelegramGroupCommand(
        val groupQuery: String,
        val message: String?
    )

    private suspend fun executeTelegramGroupCommand(
        recognized: String,
        command: TelegramGroupCommand
    ) {
        val group = telegramGroupRepository.findGroup(command.groupQuery)
        if (group == null) {
            val reply = "\u041d\u0435 \u043d\u0430\u0448\u0435\u043b Telegram-\u0433\u0440\u0443\u043f\u043f\u0443 \u043f\u043e \u0437\u0430\u043f\u0440\u043e\u0441\u0443: ${command.groupQuery}. \u0414\u043e\u0431\u0430\u0432\u044c\u0442\u0435 \u0435\u0435 \u0432 \u041d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0438 -> Telegram-\u0433\u0440\u0443\u043f\u043f\u044b."
            _uiState.update { it.copy(mode = AssistantMode.Error, assistantReply = reply, errorMessage = reply) }
            updateAssistantVoiceStateUseCase(
                phase = AssistantVoicePhase.Error,
                transcript = recognized,
                message = reply,
                error = reply
            )
            saveVoiceCommand(recognized, IntentType.OpenApp, CommandStatus.Failed)
            return
        }

        val hasMessage = !command.message.isNullOrBlank()
        val reply = if (hasMessage) {
            "\u041e\u0442\u043a\u0440\u044b\u0432\u0430\u044e Telegram-\u0433\u0440\u0443\u043f\u043f\u0443 ${group.title}. \u041f\u0440\u043e\u0431\u0443\u044e \u0432\u0441\u0442\u0430\u0432\u0438\u0442\u044c \u0438 \u043e\u0442\u043f\u0440\u0430\u0432\u0438\u0442\u044c \u0442\u0435\u043a\u0441\u0442."
        } else {
            "\u041e\u0442\u043a\u0440\u044b\u0432\u0430\u044e Telegram-\u0433\u0440\u0443\u043f\u043f\u0443 ${group.title}."
        }

        _uiState.update { it.copy(mode = AssistantMode.Executing, assistantReply = reply, errorMessage = null) }
        updateAssistantVoiceStateUseCase(
            phase = AssistantVoicePhase.Executing,
            transcript = recognized,
            message = reply,
            error = null
        )
        _effects.emit(
            AssistantEffect.ExecuteAction(
                ExecutableAction.OpenTelegramLink(
                    link = group.link,
                    draftText = command.message?.trim()?.ifBlank { null }
                )
            )
        )
        speakAssistantReplyUseCase(reply)
        saveVoiceCommand(recognized, IntentType.OpenApp, CommandStatus.Success)
        updateAssistantVoiceStateUseCase(
            phase = AssistantVoicePhase.Idle,
            transcript = recognized,
            message = reply,
            error = null
        )
    }


    private fun parseTelegramGroupMessagePayload(payload: String): Pair<String, String>? {
        val cleanPayload = payload.trim()
        if (cleanPayload.isBlank()) return null

        if (cleanPayload.contains(':')) {
            val groupQuery = cleanPayload.substringBefore(':').trim()
            val message = cleanPayload.substringAfter(':').trim()
            return if (groupQuery.isBlank() || message.isBlank()) null else groupQuery to message
        }

        val normalizedPayload = normalizeFollowUpText(cleanPayload)
        val group = telegramGroupRepository.findGroup(normalizedPayload) ?: return null
        val normalizedGroupTitle = normalizeFollowUpText(group.title)
        val normalizedMessage = normalizedPayload
            .removePrefix(normalizedGroupTitle)
            .trim()
        val originalMessage = removeGroupTitlePrefix(cleanPayload, group.title).ifBlank { normalizedMessage }
        return if (originalMessage.isBlank()) null else group.title to originalMessage
    }

    private fun removeGroupTitlePrefix(payload: String, groupTitle: String): String {
        val payloadWords = payload.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val titleWords = groupTitle.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (payloadWords.size <= titleWords.size) return ""
        val payloadPrefix = normalizeFollowUpText(payloadWords.take(titleWords.size).joinToString(" "))
        val titlePrefix = normalizeFollowUpText(groupTitle)
        return if (payloadPrefix == titlePrefix) {
            payloadWords.drop(titleWords.size).joinToString(" ").trim()
        } else {
            ""
        }
    }

    private fun parseTelegramGroupCommand(text: String): TelegramGroupCommand? {
        val normalized = normalizeFollowUpText(text)
        val sendPrefixes = listOf(
            "\u043d\u0430\u043f\u0438\u0448\u0438 \u0432 \u0433\u0440\u0443\u043f\u043f\u0443",
            "\u043e\u0442\u043f\u0440\u0430\u0432\u044c \u0432 \u0433\u0440\u0443\u043f\u043f\u0443",
            "\u043e\u0442\u0432\u0435\u0442\u044c \u0432 \u0433\u0440\u0443\u043f\u043f\u0443",
            "\u043d\u0430\u043f\u0438\u0448\u0438 \u0432 \u0447\u0430\u0442 \u0433\u0440\u0443\u043f\u043f\u044b"
        )
        val sendPrefix = sendPrefixes.firstOrNull { normalized.startsWith("$it ") || normalized == it }
        if (sendPrefix != null) {
            val payload = extractFollowUpSuffix(text, listOf(sendPrefix))
            val parsed = parseTelegramGroupMessagePayload(payload) ?: return null
            return TelegramGroupCommand(groupQuery = parsed.first, message = parsed.second)
        }

        val openPrefixes = listOf(
            "\u043e\u0442\u043a\u0440\u043e\u0439 \u0433\u0440\u0443\u043f\u043f\u0443",
            "\u043e\u0442\u043a\u0440\u043e\u0439 \u0447\u0430\u0442 \u0433\u0440\u0443\u043f\u043f\u044b",
            "\u043e\u0442\u043a\u0440\u043e\u0439 telegram \u0433\u0440\u0443\u043f\u043f\u0443",
            "\u043e\u0442\u043a\u0440\u043e\u0439 \u0442\u0435\u043b\u0435\u0433\u0440\u0430\u043c \u0433\u0440\u0443\u043f\u043f\u0443"
        )
        val openPrefix = openPrefixes.firstOrNull { normalized.startsWith("$it ") || normalized == it } ?: return null
        val groupQuery = extractFollowUpSuffix(text, listOf(openPrefix)).trim()
        if (groupQuery.isBlank()) return null
        return TelegramGroupCommand(groupQuery = groupQuery, message = null)
    }

    private data class TelegramWriteFollowUp(
        val message: String?,
        val needsDictation: Boolean
    )

    private fun parseTelegramWriteFollowUp(text: String): TelegramWriteFollowUp? {
        if (!isTelegramChatContextActive()) return null
        val normalized = normalizeFollowUpText(text)
        val prefixes = listOf(
            "\u043d\u0430\u043f\u0438\u0448\u0438 \u0435\u043c\u0443",
            "\u043d\u0430\u043f\u0438\u0448\u0438 \u0435\u0439",
            "\u043e\u0442\u043f\u0440\u0430\u0432\u044c \u0435\u043c\u0443",
            "\u043e\u0442\u043f\u0440\u0430\u0432\u044c \u0435\u0439",
            "\u043e\u0442\u0432\u0435\u0442\u044c \u0435\u043c\u0443",
            "\u043e\u0442\u0432\u0435\u0442\u044c \u0435\u0439",
            "\u043d\u0430\u043f\u0438\u0448\u0438 \u0442\u0430\u043c",
            "\u043e\u0442\u0432\u0435\u0442\u044c \u0442\u0430\u043c",
            "\u043d\u0430\u043f\u0438\u0448\u0438 \u0442\u0443\u0434\u0430",
            "\u043e\u0442\u0432\u0435\u0442\u044c \u0442\u0443\u0434\u0430"
        )
        val matched = prefixes.firstOrNull { normalized.startsWith(it) } ?: return null
        val message = extractFollowUpSuffix(text, listOf(matched)).trim().let {
            if (it.startsWith(":")) it.substring(1).trim() else it
        }
        return if (message.isBlank()) {
            TelegramWriteFollowUp(message = null, needsDictation = true)
        } else {
            TelegramWriteFollowUp(message = message, needsDictation = false)
        }
    }

    private fun isTelegramChatContextActive(): Boolean {
        val context = lastOpenedAppContext?.takeIf { it.isNotBlank() } ?: return false
        return normalizeFollowUpText(context).contains("telegram") && lastContactContext != null
    }

    private suspend fun beginTelegramMessageDictation(recognized: String) {
        pendingTelegramMessageCapture = true
        val reply = "\u0414\u0438\u043a\u0442\u0443\u0439\u0442\u0435 \u0442\u0435\u043a\u0441\u0442 \u0441\u043e\u043e\u0431\u0449\u0435\u043d\u0438\u044f \u0434\u043b\u044f Telegram."
        _uiState.update {
            it.copy(mode = AssistantMode.Listening, assistantReply = reply, errorMessage = null)
        }
        updateAssistantVoiceStateUseCase(
            phase = AssistantVoicePhase.Listening,
            transcript = recognized,
            message = reply,
            error = null
        )
        _effects.emit(AssistantEffect.RequestVoiceCapture)
    }

    private suspend fun executeTelegramMessageCompose(
        recognized: String,
        message: String
    ) {
        val contact = lastContactContext
        if (contact == null) {
            val reply = "\u041d\u0435\u0442 \u0430\u043a\u0442\u0438\u0432\u043d\u043e\u0433\u043e Telegram-\u0447\u0430\u0442\u0430. \u0421\u043d\u0430\u0447\u0430\u043b\u0430 \u043e\u0442\u043a\u0440\u043e\u0439\u0442\u0435 \u0447\u0430\u0442 \u0441 \u043d\u0443\u0436\u043d\u044b\u043c \u043a\u043e\u043d\u0442\u0430\u043a\u0442\u043e\u043c."
            _uiState.update { it.copy(mode = AssistantMode.Error, assistantReply = reply, errorMessage = reply) }
            updateAssistantVoiceStateUseCase(
                phase = AssistantVoicePhase.Error,
                transcript = recognized,
                message = reply,
                error = reply
            )
            return
        }

        val username = telegramLinkRepository.getLinkForContact(contact.id)?.username.orEmpty()
        if (username.isBlank()) {
            val reply = "\u0414\u043b\u044f \u043a\u043e\u043d\u0442\u0430\u043a\u0442\u0430 ${contact.displayName} \u043d\u0435 \u043d\u0430\u0441\u0442\u0440\u043e\u0435\u043d Telegram username."
            _uiState.update { it.copy(mode = AssistantMode.Error, assistantReply = reply, errorMessage = reply) }
            updateAssistantVoiceStateUseCase(
                phase = AssistantVoicePhase.Error,
                transcript = recognized,
                message = reply,
                error = reply
            )
            saveVoiceCommand(recognized, IntentType.OpenApp, CommandStatus.Failed)
            return
        }

        val trimmedMessage = message.trim()
        if (trimmedMessage.isBlank()) {
            val reply = "\u0422\u0435\u043a\u0441\u0442 \u0441\u043e\u043e\u0431\u0449\u0435\u043d\u0438\u044f \u043f\u0443\u0441\u0442\u043e\u0439."
            _uiState.update { it.copy(mode = AssistantMode.Error, assistantReply = reply, errorMessage = reply) }
            updateAssistantVoiceStateUseCase(
                phase = AssistantVoicePhase.Error,
                transcript = recognized,
                message = reply,
                error = reply
            )
            return
        }

        val reply = "\u041e\u0442\u043a\u0440\u044b\u0432\u0430\u044e \u0447\u0430\u0442 \u0441 ${contact.displayName}. \u041f\u0440\u043e\u0431\u0443\u044e \u0432\u0441\u0442\u0430\u0432\u0438\u0442\u044c \u0438 \u043e\u0442\u043f\u0440\u0430\u0432\u0438\u0442\u044c \u0442\u0435\u043a\u0441\u0442 \u0447\u0435\u0440\u0435\u0437 Telegram."
        _uiState.update {
            it.copy(mode = AssistantMode.Executing, assistantReply = reply, errorMessage = null)
        }
        updateAssistantVoiceStateUseCase(
            phase = AssistantVoicePhase.Executing,
            transcript = recognized,
            message = reply,
            error = null
        )
        _effects.emit(
            AssistantEffect.ExecuteAction(
                ExecutableAction.OpenTelegramChat(
                    username = username,
                    draftText = trimmedMessage
                )
            )
        )
        speakAssistantReplyUseCase(reply)
        saveVoiceCommand(recognized, IntentType.OpenApp, CommandStatus.Success)
        updateAssistantVoiceStateUseCase(
            phase = AssistantVoicePhase.Idle,
            transcript = recognized,
            message = reply,
            error = null
        )
    }

    private fun parseTelegramChatCommand(text: String): String? {
        val normalized = normalizeFollowUpText(text)
        val prefixes = listOf(
            "\u043e\u0442\u043a\u0440\u043e\u0439 \u0447\u0430\u0442 \u0441",
            "\u043e\u0442\u043a\u0440\u043e\u0439 \u0442\u0435\u043b\u0435\u0433\u0440\u0430\u043c \u0447\u0430\u0442 \u0441",
            "\u043e\u0442\u043a\u0440\u043e\u0439 \u0447\u0430\u0442 \u0432 \u0442\u0435\u043b\u0435\u0433\u0440\u0430\u043c \u0441",
            "\u043e\u0442\u043a\u0440\u043e\u0439 \u0447\u0430\u0442 \u0432 telegram \u0441",
            "\u043e\u0442\u043a\u0440\u043e\u0439 \u0447\u0430\u0442 telegram \u0441"
        )
        val matchedPrefix = prefixes.firstOrNull { normalized.startsWith("$it ") || normalized == it } ?: return null
        return extractFollowUpSuffix(text, listOf(matchedPrefix)).trim().ifBlank { null }
    }

    private fun parseMapFollowUp(text: String): ParsedIntent? {
        if (!isMapsContextActive()) return null
        val normalized = normalizeFollowUpText(text)
        val destination = when {
            normalized.startsWith("\u043f\u043e\u0441\u0442\u0440\u043e\u0439 \u043c\u0430\u0440\u0448\u0440\u0443\u0442 \u0434\u043e ") ->
                extractFollowUpSuffix(text, listOf("\u043f\u043e\u0441\u0442\u0440\u043e\u0439 \u043c\u0430\u0440\u0448\u0440\u0443\u0442 \u0434\u043e"))
            normalized.startsWith("\u043f\u0440\u043e\u043b\u043e\u0436\u0438 \u043c\u0430\u0440\u0448\u0440\u0443\u0442 \u0434\u043e ") ->
                extractFollowUpSuffix(text, listOf("\u043f\u0440\u043e\u043b\u043e\u0436\u0438 \u043c\u0430\u0440\u0448\u0440\u0443\u0442 \u0434\u043e"))
            normalized.startsWith("\u043c\u0430\u0440\u0448\u0440\u0443\u0442 \u0434\u043e ") ->
                extractFollowUpSuffix(text, listOf("\u043c\u0430\u0440\u0448\u0440\u0443\u0442 \u0434\u043e"))
            normalized.startsWith("\u0434\u043e ") ->
                extractFollowUpSuffix(text, listOf("\u0434\u043e"))
            normalized == "\u043f\u043e\u0441\u0442\u0440\u043e\u0439 \u0442\u0443\u0434\u0430 \u043c\u0430\u0440\u0448\u0440\u0443\u0442" ||
                normalized == "\u043c\u0430\u0440\u0448\u0440\u0443\u0442 \u0442\u0443\u0434\u0430" ||
                normalized == "\u043f\u043e\u0435\u0445\u0430\u043b\u0438 \u0442\u0443\u0434\u0430" ->
                lastNavigationDestinationContext.orEmpty()
            normalized == "\u0434\u043e\u043c\u043e\u0439" ->
                "\u0434\u043e\u043c"
            normalized == "\u043d\u0430 \u0440\u0430\u0431\u043e\u0442\u0443" ->
                "\u0440\u0430\u0431\u043e\u0442\u0430"
            normalized.startsWith("\u0432 ") ->
                extractFollowUpSuffix(text, listOf("\u0432"))
            normalized.startsWith("\u043a ") ->
                extractFollowUpSuffix(text, listOf("\u043a"))
            else -> ""
        }.trim()

        if (destination.isBlank()) return null
        return ParsedIntent(
            type = IntentType.OpenNavigation,
            payload = destination,
            requiresConfirmation = false
        )
    }

    private fun isMapsContextActive(): Boolean {
        val context = lastOpenedAppContext?.takeIf { it.isNotBlank() } ?: return false
        val normalized = normalizeFollowUpText(context)
        return normalized.contains("\u043a\u0430\u0440\u0442") ||
            normalized.contains("maps") ||
            normalized == "map"
    }

    private fun normalizeFollowUpText(text: String): String {
        return text
            .lowercase()
            .replace('\u0451', '\u0435')
            .replace(Regex("[!?,.;:]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun extractFollowUpSuffix(text: String, prefixes: List<String>): String {
        val lowered = normalizeFollowUpText(text)
        val payload = prefixes.firstNotNullOfOrNull { prefix ->
            val index = lowered.indexOf(prefix)
            if (index >= 0) text.substring((index + prefix.length).coerceAtMost(text.length)).trim() else null
        }.orEmpty()
        return if (payload.startsWith(":")) payload.substring(1).trim() else payload.trim()
    }

    private fun parseAppNotificationFollowUp(text: String): ParsedIntent? {
        val appFilter = lastNotificationAppContext?.takeIf { it.isNotBlank() } ?: return null
        val normalized = text
            .lowercase()
            .replace('\u0451', '\u0435')
            .replace(Regex("[!?,.;:]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        return when {
            normalized.startsWith("\u043e\u0442\u0432\u0435\u0442\u044c \u0442\u0430\u043c") ||
                normalized.startsWith("\u043e\u0442\u0432\u0435\u0442\u044c \u0442\u0443\u0434\u0430") -> {
                val message = extractAppFollowUpMessage(text, listOf("\u043e\u0442\u0432\u0435\u0442\u044c \u0442\u0430\u043c", "\u043e\u0442\u0432\u0435\u0442\u044c \u0442\u0443\u0434\u0430"))
                if (message.isBlank()) null else ParsedIntent(
                    type = IntentType.ReplyToNotification,
                    payload = message,
                    requiresConfirmation = false,
                    slots = mapOf("app" to appFilter, "message" to message)
                )
            }

            normalized.contains("\u043f\u0440\u043e\u0447\u0438\u0442\u0430\u0439 \u043f\u043e\u0441\u043b\u0435\u0434\u043d\u0435\u0435 \u0441\u043e\u043e\u0431\u0449\u0435\u043d\u0438\u0435") ||
                normalized.contains("\u043f\u0440\u043e\u0447\u0438\u0442\u0430\u0439 \u0442\u0430\u043c") ||
                normalized.contains("\u0447\u0442\u043e \u0442\u0430\u043c \u043f\u0440\u0438\u0448\u043b\u043e") -> {
                ParsedIntent(
                    type = IntentType.ReadNotifications,
                    payload = text.trim(),
                    requiresConfirmation = false,
                    slots = mapOf("app" to appFilter, "latest_only" to "true")
                )
            }

            else -> null
        }
    }

    private fun extractAppFollowUpMessage(text: String, prefixes: List<String>): String {
        val lowered = text.lowercase()
        val payload = prefixes.firstNotNullOfOrNull { prefix ->
            val index = lowered.indexOf(prefix)
            if (index >= 0) text.substring((index + prefix.length).coerceAtMost(text.length)).trim() else null
        }.orEmpty()
        return if (payload.contains(':')) payload.substringAfter(':').trim() else payload.trim()
    }

    private fun isNotificationFollowUpPhrase(text: String): Boolean {
        val normalized = text
            .lowercase()
            .replace('\u0451', '\u0435')
            .replace(Regex("[!?,.;:]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        return normalized.startsWith("\u043e\u0442\u0432\u0435\u0442\u044c \u0442\u0430\u043c") ||
            normalized.startsWith("\u043e\u0442\u0432\u0435\u0442\u044c \u0442\u0443\u0434\u0430") ||
            normalized.contains("\u043f\u0440\u043e\u0447\u0438\u0442\u0430\u0439 \u043f\u043e\u0441\u043b\u0435\u0434\u043d\u0435\u0435 \u0441\u043e\u043e\u0431\u0449\u0435\u043d\u0438\u0435") ||
            normalized.contains("\u043f\u0440\u043e\u0447\u0438\u0442\u0430\u0439 \u0442\u0430\u043c") ||
            normalized.contains("\u0447\u0442\u043e \u0442\u0430\u043c \u043f\u0440\u0438\u0448\u043b\u043e")
    }

    private fun parseContextFollowUp(text: String): ContextFollowUp? {
        val normalized = text
            .lowercase()
            .replace('\u0451', '\u0435')
            .replace(Regex("[!?,.;:]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        return when {
            normalized.startsWith("\u043f\u043e\u0437\u0432\u043e\u043d\u0438 \u0435\u043c\u0443") ||
                normalized.startsWith("\u043f\u043e\u0437\u0432\u043e\u043d\u0438 \u0435\u0439") ||
                normalized.startsWith("\u043d\u0430\u0431\u0435\u0440\u0438 \u0435\u043c\u0443") ||
                normalized.startsWith("\u043d\u0430\u0431\u0435\u0440\u0438 \u0435\u0439") -> {
                ContextFollowUp(PendingContactAction.Call, null)
            }

            normalized.startsWith("\u043d\u0430\u043f\u0438\u0448\u0438 \u0435\u043c\u0443") ||
                normalized.startsWith("\u043d\u0430\u043f\u0438\u0448\u0438 \u0435\u0439") ||
                normalized.startsWith("\u043e\u0442\u043f\u0440\u0430\u0432\u044c \u0435\u043c\u0443") ||
                normalized.startsWith("\u043e\u0442\u043f\u0440\u0430\u0432\u044c \u0435\u0439") ||
                normalized.startsWith("\u043e\u0442\u0432\u0435\u0442\u044c \u0435\u043c\u0443") ||
                normalized.startsWith("\u043e\u0442\u0432\u0435\u0442\u044c \u0435\u0439") -> {
                val message = extractContextMessage(text)
                ContextFollowUp(PendingContactAction.Sms, message)
            }

            else -> null
        }
    }

    private fun extractContextMessage(text: String): String {
        val variants = listOf(
            "\u043d\u0430\u043f\u0438\u0448\u0438 \u0435\u043c\u0443",
            "\u043d\u0430\u043f\u0438\u0448\u0438 \u0435\u0439",
            "\u043e\u0442\u043f\u0440\u0430\u0432\u044c \u0435\u043c\u0443",
            "\u043e\u0442\u043f\u0440\u0430\u0432\u044c \u0435\u0439",
            "\u043e\u0442\u0432\u0435\u0442\u044c \u0435\u043c\u0443",
            "\u043e\u0442\u0432\u0435\u0442\u044c \u0435\u0439"
        )
        val lowered = text.lowercase()
        val payload = variants.firstNotNullOfOrNull { prefix ->
            val index = lowered.indexOf(prefix)
            if (index >= 0) {
                text.substring((index + prefix.length).coerceAtMost(text.length)).trim()
            } else {
                null
            }
        }.orEmpty()

        return if (payload.contains(':')) {
            payload.substringAfter(':').trim()
        } else {
            payload.removePrefix("\u0441\u043c\u0441").removePrefix("sms").trim()
        }
    }

    private suspend fun executeContactAction(
        recognized: String,
        contact: ContactMatch,
        action: PendingContactAction,
        message: String?,
        pendingQuery: String?
    ) {
        val telegramUsername = if (action == PendingContactAction.TelegramChat) {
            telegramLinkRepository.getLinkForContact(contact.id)?.username
        } else null

        if (action == PendingContactAction.TelegramChat && telegramUsername.isNullOrBlank()) {
            val reply = "\u0414\u043b\u044f \u043a\u043e\u043d\u0442\u0430\u043a\u0442\u0430 ${contact.displayName} \u043d\u0435 \u043d\u0430\u0441\u0442\u0440\u043e\u0435\u043d Telegram username. \u041e\u0442\u043a\u0440\u043e\u0439\u0442\u0435 \u041d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0438 -> Telegram-\u0441\u0432\u044f\u0437\u043a\u0438 \u0438 \u0434\u043e\u0431\u0430\u0432\u044c\u0442\u0435 username."
            _uiState.update {
                it.copy(mode = AssistantMode.Error, assistantReply = reply, errorMessage = reply)
            }
            updateAssistantVoiceStateUseCase(
                phase = AssistantVoicePhase.Error,
                transcript = recognized,
                message = reply,
                error = reply
            )
            saveVoiceCommand(recognized, IntentType.OpenApp, CommandStatus.Failed)
            return
        }

        val executableAction = when (action) {
            PendingContactAction.Call -> ExecutableAction.OpenDialer(contact.phoneNumber)
            PendingContactAction.Sms -> ExecutableAction.OpenSms(
                phoneNumber = contact.phoneNumber,
                message = message.orEmpty()
            )
            PendingContactAction.TelegramChat -> ExecutableAction.OpenExternalUri("https://t.me/${telegramUsername.orEmpty()}")
        }

        val reply = when (action) {
            PendingContactAction.Call -> stringProvider.get(R.string.contact_open_call, contact.displayName)
            PendingContactAction.Sms -> stringProvider.get(R.string.contact_open_sms, contact.displayName)
            PendingContactAction.TelegramChat -> "\u041e\u0442\u043a\u0440\u044b\u0432\u0430\u044e \u0447\u0430\u0442 \u0432 Telegram \u0441 ${contact.displayName}"
        }

        lastContactContext = contact
        if (action == PendingContactAction.TelegramChat) {
            lastOpenedAppContext = "Telegram"
        }
        _uiState.update {
            it.copy(
                mode = AssistantMode.Executing,
                assistantReply = reply,
                selectedContact = contact,
                contactCandidates = emptyList(),
                pendingContactAction = action,
                pendingSmsMessage = message,
                pendingContactQuery = pendingQuery,
                pendingConfirmationText = null
            )
        }
        updateAssistantVoiceStateUseCase(
            phase = AssistantVoicePhase.Executing,
            transcript = recognized,
            message = reply,
            error = null
        )

        _effects.emit(AssistantEffect.ExecuteAction(executableAction))
        speakAssistantReplyUseCase(reply)
        saveVoiceCommand(recognized, mapActionToIntent(action), CommandStatus.Success)
        updateAssistantVoiceStateUseCase(
            phase = AssistantVoicePhase.Idle,
            transcript = recognized,
            message = reply,
            error = null
        )
        _uiState.update {
            it.copy(
                mode = AssistantMode.Idle,
                selectedContact = null,
                pendingContactAction = null,
                pendingSmsMessage = null,
                pendingContactQuery = null
            )
        }
    }

    private fun isDirectPhoneNumber(payload: String): Boolean {
        return payload.isNotBlank() && payload.all { it.isDigit() || it == '+' }
    }

    private fun mapActionToIntent(action: PendingContactAction): IntentType {
        return when (action) {
            PendingContactAction.Call -> IntentType.CallContact
            PendingContactAction.Sms -> IntentType.SendSms
            PendingContactAction.TelegramChat -> IntentType.OpenApp
        }
    }

    private suspend fun saveVoiceCommand(
        recognized: String,
        intentType: IntentType,
        status: CommandStatus
    ) {
        saveVoiceCommandUseCase(
            id = System.currentTimeMillis(),
            rawText = recognized,
            intentType = intentType,
            status = status,
            timestampLabel = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
                .format(Date())
        )
    }

    private fun mapAssistantPhase(phase: AssistantVoicePhase): AssistantMode {
        return when (phase) {
            AssistantVoicePhase.Idle -> AssistantMode.Idle
            AssistantVoicePhase.Listening -> AssistantMode.Listening
            AssistantVoicePhase.Recognizing -> AssistantMode.Processing
            AssistantVoicePhase.Executing -> AssistantMode.Executing
            AssistantVoicePhase.Speaking -> AssistantMode.Speaking
            AssistantVoicePhase.Error -> AssistantMode.Error
        }
    }
}
