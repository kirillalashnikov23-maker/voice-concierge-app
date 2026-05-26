package com.kiril.voiceconcierge.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.kiril.voiceconcierge.data.repository.AndroidNotificationRepository
import com.kiril.voiceconcierge.domain.repository.NotificationRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class ConciergeNotificationListenerService : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        activeNotifications
            ?.forEach { sbn ->
                val entry = AndroidNotificationRepository.buildEntry(
                    context = this,
                    sbnKey = sbn.key,
                    packageName = sbn.packageName,
                    notification = sbn.notification,
                    postTime = sbn.postTime
                )
                notificationRepository.upsertNotification(entry)
            }
    }

    @Inject
    lateinit var notificationRepository: NotificationRepository

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val entry = AndroidNotificationRepository.buildEntry(
            context = this,
            sbnKey = sbn.key,
            packageName = sbn.packageName,
            notification = sbn.notification,
            postTime = sbn.postTime
        )
        notificationRepository.upsertNotification(entry)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val key = sbn?.key ?: return
        notificationRepository.removeNotification(key)
    }
}

