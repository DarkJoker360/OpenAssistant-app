/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.notifications

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NotificationInfo(
    val appName: String,
    val packageName: String,
    val title: String?,
    val text: String?,
    val time: Long
)

class NotificationReader : NotificationListenerService() {

    companion object {
        private const val TAG = "NotificationReader"
        private const val NOTIFICATION_TTL_MS = 5 * 60 * 1000L // 5 minutes

        private val _notifications = MutableStateFlow<List<NotificationInfo>>(emptyList())
        val notifications: StateFlow<List<NotificationInfo>> = _notifications.asStateFlow()

        private val _excludedPackages = MutableStateFlow<Set<String>>(emptySet())

        private val refreshLock = Any()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshNotifications()
    }

    override fun onListenerConnected() {
        refreshNotifications()
    }

    private fun refreshNotifications() {
        synchronized(refreshLock) {
            try {
                val active = activeNotifications ?: return
                val now = System.currentTimeMillis()
                val excluded = _excludedPackages.value
                _notifications.value = active.mapNotNull { sbn ->
                    if (sbn.packageName in excluded) return@mapNotNull null
                    if (now - sbn.postTime > NOTIFICATION_TTL_MS) return@mapNotNull null
                    val extras = sbn.notification.extras
                    val appName = packageManager.getApplicationLabel(
                        packageManager.getApplicationInfo(sbn.packageName, 0)
                    ).toString()
                    val title = extras.getCharSequence("android.title")?.toString()
                    val text = extras.getCharSequence("android.text")?.toString()
                    if (title.isNullOrBlank() && text.isNullOrBlank()) null
                    else NotificationInfo(
                        appName = appName,
                        packageName = sbn.packageName,
                        title = title,
                        text = text,
                        time = sbn.postTime
                    )
                }.sortedByDescending { it.time }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to refresh notifications", e)
            }
        }
    }
}
