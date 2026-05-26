package com.kiril.voiceconcierge.domain.repository

import com.kiril.voiceconcierge.domain.model.AppNotificationEntry
import com.kiril.voiceconcierge.domain.model.NotificationReplyResult

interface NotificationRepository {
    fun hasListenerAccess(): Boolean
    fun upsertNotification(entry: AppNotificationEntry)
    fun removeNotification(key: String)
    fun getRecentNotifications(limit: Int = 5): List<AppNotificationEntry>
    suspend fun replyToLatest(message: String, appFilter: String? = null): NotificationReplyResult
}
