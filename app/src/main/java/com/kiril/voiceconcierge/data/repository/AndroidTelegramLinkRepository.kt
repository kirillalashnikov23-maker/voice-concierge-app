package com.kiril.voiceconcierge.data.repository

import android.content.Context
import com.kiril.voiceconcierge.domain.model.ContactMatch
import com.kiril.voiceconcierge.domain.model.TelegramContactLink
import com.kiril.voiceconcierge.domain.repository.TelegramLinkRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

@Singleton
class AndroidTelegramLinkRepository @Inject constructor(
    @ApplicationContext private val context: Context
) : TelegramLinkRepository {

    private val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val linksFlow = MutableStateFlow(loadLinks())

    override fun observeLinks(): Flow<List<TelegramContactLink>> = linksFlow.asStateFlow()

    override fun getLinkForContact(contactId: String): TelegramContactLink? {
        return linksFlow.value.firstOrNull { it.contactId == contactId }
    }

    override fun saveLink(contact: ContactMatch, username: String) {
        val normalizedUsername = normalizeUsername(username)
        if (normalizedUsername.isBlank()) return
        val updated = linksFlow.value
            .filterNot { it.contactId == contact.id }
            .plus(
                TelegramContactLink(
                    contactId = contact.id,
                    contactName = contact.displayName,
                    username = normalizedUsername
                )
            )
            .sortedBy { it.contactName.lowercase() }
        persist(updated)
    }

    override fun removeLink(contactId: String) {
        persist(linksFlow.value.filterNot { it.contactId == contactId })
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

    private fun persist(links: List<TelegramContactLink>) {
        val json = JSONArray()
        links.forEach { link ->
            json.put(
                JSONObject()
                    .put("contactId", link.contactId)
                    .put("contactName", link.contactName)
                    .put("username", link.username)
            )
        }
        preferences.edit().putString(KEY_LINKS, json.toString()).apply()
        linksFlow.value = links
    }

    private fun loadLinks(): List<TelegramContactLink> {
        val raw = preferences.getString(KEY_LINKS, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val contactId = item.optString("contactId").orEmpty()
                    val contactName = item.optString("contactName").orEmpty()
                    val username = item.optString("username").orEmpty()
                    if (contactId.isNotBlank() && username.isNotBlank()) {
                        add(
                            TelegramContactLink(
                                contactId = contactId,
                                contactName = contactName,
                                username = username
                            )
                        )
                    }
                }
            }.sortedBy { it.contactName.lowercase() }
        }.getOrDefault(emptyList())
    }

    private companion object {
        private const val PREFS_NAME = "telegram_links_prefs"
        private const val KEY_LINKS = "telegram_links_json"
    }
}
