package com.kiril.voiceconcierge.domain.repository

import com.kiril.voiceconcierge.domain.model.ContactMatch
import com.kiril.voiceconcierge.domain.model.TelegramContactLink
import kotlinx.coroutines.flow.Flow

interface TelegramLinkRepository {
    fun observeLinks(): Flow<List<TelegramContactLink>>
    fun getLinkForContact(contactId: String): TelegramContactLink?
    fun saveLink(contact: ContactMatch, username: String)
    fun removeLink(contactId: String)
}
