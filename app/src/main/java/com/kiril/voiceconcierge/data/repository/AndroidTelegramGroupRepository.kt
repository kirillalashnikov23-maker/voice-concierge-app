package com.kiril.voiceconcierge.data.repository

import android.content.Context
import com.kiril.voiceconcierge.domain.model.TelegramGroupLink
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

@Singleton
class AndroidTelegramGroupRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val groupsFlow = MutableStateFlow(loadGroups())

    fun observeGroups(): Flow<List<TelegramGroupLink>> = groupsFlow.asStateFlow()

    fun saveGroup(title: String, rawLink: String): Boolean {
        val cleanTitle = title.trim()
        val cleanLink = normalizeTelegramLink(rawLink)
        if (cleanTitle.isBlank() || cleanLink.isBlank()) return false

        val id = normalize(cleanTitle)
        val updated = groupsFlow.value
            .filterNot { it.id == id }
            .plus(TelegramGroupLink(id = id, title = cleanTitle, link = cleanLink))
            .sortedBy { normalize(it.title) }
        persist(updated)
        return true
    }

    fun removeGroup(id: String) {
        persist(groupsFlow.value.filterNot { it.id == id })
    }

    fun findGroup(query: String): TelegramGroupLink? {
        val normalizedQuery = normalize(query)
        if (normalizedQuery.isBlank()) return null
        return groupsFlow.value
            .mapNotNull { group ->
                val score = score(normalizedQuery, normalize(group.title))
                if (score <= 0) null else score to group
            }
            .sortedByDescending { it.first }
            .firstOrNull()
            ?.second
    }

    private fun score(query: String, title: String): Int {
        if (query == title) return 100
        if (title.contains(query)) return 80
        val queryWords = query.split(' ').filter { it.isNotBlank() }
        if (queryWords.isEmpty()) return 0
        val matched = queryWords.count { title.contains(it) }
        return matched * 10
    }

    private fun normalizeTelegramLink(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        return when {
            trimmed.startsWith("https://t.me/") -> trimmed
            trimmed.startsWith("http://t.me/") -> trimmed.replaceFirst("http://", "https://")
            trimmed.startsWith("t.me/") -> "https://$trimmed"
            trimmed.startsWith("@") -> "https://t.me/${trimmed.removePrefix("@")}"
            trimmed.startsWith("+") -> "https://t.me/$trimmed"
            trimmed.startsWith("joinchat/") -> "https://t.me/$trimmed"
            else -> ""
        }
    }

    private fun normalize(value: String): String {
        return value
            .lowercase()
            .replace('\u0451', '\u0435')
            .replace(Regex("[^a-z0-9\u0430-\u044f]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun persist(groups: List<TelegramGroupLink>) {
        val json = JSONArray()
        groups.forEach { group ->
            json.put(
                JSONObject()
                    .put("id", group.id)
                    .put("title", group.title)
                    .put("link", group.link)
            )
        }
        preferences.edit().putString(KEY_GROUPS, json.toString()).apply()
        groupsFlow.value = groups
    }

    private fun loadGroups(): List<TelegramGroupLink> {
        val raw = preferences.getString(KEY_GROUPS, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val id = item.optString("id").orEmpty()
                    val title = item.optString("title").orEmpty()
                    val link = item.optString("link").orEmpty()
                    if (id.isNotBlank() && title.isNotBlank() && link.isNotBlank()) {
                        add(TelegramGroupLink(id = id, title = title, link = link))
                    }
                }
            }.sortedBy { normalize(it.title) }
        }.getOrDefault(emptyList())
    }

    private companion object {
        private const val PREFS_NAME = "telegram_group_links_prefs"
        private const val KEY_GROUPS = "telegram_groups_json"
    }
}
