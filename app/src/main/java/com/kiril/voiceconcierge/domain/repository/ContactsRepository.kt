package com.kiril.voiceconcierge.domain.repository

import com.kiril.voiceconcierge.domain.model.ContactLookupResult

interface ContactsRepository {
    suspend fun findContacts(query: String): ContactLookupResult
}
