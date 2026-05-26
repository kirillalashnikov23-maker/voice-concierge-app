package com.kiril.voiceconcierge.feature.assistant.domain.usecase

import com.kiril.voiceconcierge.domain.repository.ContactsRepository
import javax.inject.Inject

class FindContactMatchesUseCase @Inject constructor(
    private val contactsRepository: ContactsRepository
) {
    suspend operator fun invoke(query: String) = contactsRepository.findContacts(query)
}
