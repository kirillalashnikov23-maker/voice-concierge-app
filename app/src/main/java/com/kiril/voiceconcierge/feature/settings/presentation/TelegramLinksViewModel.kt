package com.kiril.voiceconcierge.feature.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kiril.voiceconcierge.domain.model.ContactLookupResult
import com.kiril.voiceconcierge.data.repository.AndroidTelegramLinkRepository
import com.kiril.voiceconcierge.feature.assistant.domain.usecase.FindContactMatchesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class TelegramLinksViewModel @Inject constructor(
    private val telegramLinkRepository: AndroidTelegramLinkRepository,
    private val findContactMatchesUseCase: FindContactMatchesUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(TelegramLinksUiState())
    val uiState: StateFlow<TelegramLinksUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            telegramLinkRepository.observeLinks().collect { links ->
                _uiState.update { it.copy(links = links) }
            }
        }
    }

    fun onContactQueryChanged(value: String) {
        _uiState.update { it.copy(contactQuery = value, errorMessage = null, infoMessage = null) }
    }

    fun onUsernameChanged(value: String) {
        _uiState.update { it.copy(usernameInput = value, errorMessage = null, infoMessage = null) }
    }

    fun findContacts() {
        val query = _uiState.value.contactQuery.trim()
        if (query.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "Введите имя контакта для привязки Telegram.", infoMessage = null)
            }
            return
        }

        viewModelScope.launch {
            when (val result = findContactMatchesUseCase(query)) {
                ContactLookupResult.PermissionDenied -> {
                    _uiState.update {
                        it.copy(
                            errorMessage = "Для привязки Telegram нужен доступ к контактам. Разрешите его в настройках приложения.",
                            infoMessage = null,
                            contactCandidates = emptyList()
                        )
                    }
                }

                ContactLookupResult.NoMatches -> {
                    _uiState.update {
                        it.copy(
                            errorMessage = "Не нашел контакт по запросу: $query",
                            infoMessage = null,
                            contactCandidates = emptyList()
                        )
                    }
                }

                is ContactLookupResult.Success -> {
                    _uiState.update {
                        it.copy(
                            contactCandidates = result.contacts,
                            errorMessage = null,
                            infoMessage = "Выберите контакт из списка и сохраните username."
                        )
                    }
                }
            }
        }
    }

    fun saveForContact(contactId: String) {
        val username = normalizeUsername(_uiState.value.usernameInput)
        if (username.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "Введите Telegram username, например @sasha_petrov", infoMessage = null)
            }
            return
        }

        val contact = _uiState.value.contactCandidates.firstOrNull { it.id == contactId } ?: return
        telegramLinkRepository.saveLink(contact, username)
        _uiState.update {
            it.copy(
                contactQuery = "",
                usernameInput = "",
                contactCandidates = emptyList(),
                errorMessage = null,
                infoMessage = "Связка сохранена: ${contact.displayName} -> @$username"
            )
        }
    }

    fun removeLink(contactId: String) {
        telegramLinkRepository.removeLink(contactId)
        _uiState.update {
            it.copy(infoMessage = "Связка удалена.", errorMessage = null)
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(infoMessage = null, errorMessage = null) }
    }

    private fun normalizeUsername(raw: String): String {
        return raw.trim()
            .removePrefix("@")
            .removePrefix("https://t.me/")
            .removePrefix("http://t.me/")
            .removePrefix("t.me/")
            .substringBefore("/")
            .trim()
    }
}
