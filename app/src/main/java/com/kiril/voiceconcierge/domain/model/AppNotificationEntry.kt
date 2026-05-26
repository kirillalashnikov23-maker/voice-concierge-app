package com.kiril.voiceconcierge.domain.model

import android.app.PendingIntent
import android.app.RemoteInput

data class NotificationReplyTarget(
    val actionIntent: PendingIntent,
    val remoteInputs: List<RemoteInput>
)

data class AppNotificationEntry(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val postedAt: Long,
    val replyTarget: NotificationReplyTarget? = null
)

data class NotificationReplyResult(
    val success: Boolean,
    val appName: String? = null,
    val previewText: String? = null
)
