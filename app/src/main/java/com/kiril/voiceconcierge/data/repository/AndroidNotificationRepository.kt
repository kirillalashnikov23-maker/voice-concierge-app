package com.kiril.voiceconcierge.data.repository

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.kiril.voiceconcierge.domain.model.AppNotificationEntry
import com.kiril.voiceconcierge.domain.model.NotificationReplyResult
import com.kiril.voiceconcierge.domain.repository.NotificationRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Singleton
class AndroidNotificationRepository @Inject constructor(
    @param:ApplicationContext private val context: Context
) : NotificationRepository {

    private val notifications = linkedMapOf<String, AppNotificationEntry>()
    private val lock = Any()

    override fun hasListenerAccess(): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ).orEmpty()
        return enabled.contains(context.packageName)
    }

    override fun upsertNotification(entry: AppNotificationEntry) {
        synchronized(lock) {
            notifications[entry.key] = entry
        }
    }

    override fun removeNotification(key: String) {
        synchronized(lock) {
            notifications.remove(key)
        }
    }

    override fun getRecentNotifications(limit: Int): List<AppNotificationEntry> {
        return synchronized(lock) {
            notifications.values
                .sortedByDescending { it.postedAt }
                .take(limit)
        }
    }

    override suspend fun replyToLatest(message: String, appFilter: String?): NotificationReplyResult {
        if (message.isBlank()) {
            return NotificationReplyResult(success = false)
        }

        val candidate = synchronized(lock) {
            notifications.values
                .asSequence()
                .sortedByDescending { it.postedAt }
                .filter { it.replyTarget != null }
                .filter { entry ->
                    if (appFilter.isNullOrBlank()) {
                        true
                    } else {
                        val filter = appFilter.lowercase()
                        entry.appName.lowercase().contains(filter) || entry.packageName.lowercase().contains(filter)
                    }
                }
                .firstOrNull()
        } ?: return NotificationReplyResult(success = false)

        val replyTarget = candidate.replyTarget ?: return NotificationReplyResult(success = false)

        val sent = withContext(Dispatchers.IO) {
            runCatching {
                val fillInIntent = Intent()
                val results = android.os.Bundle()
                replyTarget.remoteInputs.forEach { remoteInput ->
                    results.putCharSequence(remoteInput.resultKey, message)
                }
                RemoteInput.addResultsToIntent(replyTarget.remoteInputs.toTypedArray(), fillInIntent, results)
                replyTarget.actionIntent.send(context, 0, fillInIntent)
            }.isSuccess
        }

        return NotificationReplyResult(
            success = sent,
            appName = candidate.appName,
            previewText = candidate.text
        )
    }

    companion object {
        fun buildEntry(context: Context, sbnKey: String, packageName: String, notification: Notification, postTime: Long): AppNotificationEntry {
            val extras = notification.extras
            val appName = runCatching {
                context.packageManager.getApplicationLabel(
                    context.packageManager.getApplicationInfo(packageName, 0)
                ).toString()
            }.getOrDefault(packageName)

            val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
            val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()

            val replyTarget = notification.actions
                ?.firstOrNull { action -> !action.remoteInputs.isNullOrEmpty() }
                ?.let { action ->
                    val remoteInputs = action.remoteInputs?.toList().orEmpty()
                    if (remoteInputs.isEmpty()) {
                        null
                    } else {
                        com.kiril.voiceconcierge.domain.model.NotificationReplyTarget(
                            actionIntent = action.actionIntent,
                            remoteInputs = remoteInputs
                        )
                    }
                }

            return AppNotificationEntry(
                key = sbnKey,
                packageName = packageName,
                appName = appName,
                title = title,
                text = text,
                postedAt = postTime,
                replyTarget = replyTarget
            )
        }
    }
}
