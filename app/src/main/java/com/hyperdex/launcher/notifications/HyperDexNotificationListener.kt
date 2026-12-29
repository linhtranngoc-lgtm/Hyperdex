package com.hyperdex.launcher.notifications

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.hyperdex.launcher.HyperDexApp

class HyperDexNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        activeInstance = this
        syncActiveNotifications()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        if (activeInstance === this) {
            activeInstance = null
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (shouldIgnoreSummary(sbn)) return
        HyperDexApp.instance.notificationStore.upsert(mapSbn(sbn))
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return
        HyperDexApp.instance.notificationStore.remove(sbn.key)
    }

    private fun syncActiveNotifications() {
        val active = runCatching { activeNotifications?.toList().orEmpty() }.getOrDefault(emptyList())
        val mapped = active
            .filterNot { shouldIgnoreSummary(it) }
            .map { mapSbn(it) }
        HyperDexApp.instance.notificationStore.replaceAll(mapped)
    }

    private fun shouldIgnoreSummary(sbn: StatusBarNotification): Boolean {
        val flags = sbn.notification?.flags ?: 0
        return (flags and Notification.FLAG_GROUP_SUMMARY) != 0
    }

    private fun mapSbn(sbn: StatusBarNotification): NotificationItem {
        val extras = sbn.notification?.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val normalText = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val body = bigText.ifBlank { normalText }
        val appLabel = runCatching {
            val appInfo = packageManager.getApplicationInfo(sbn.packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        }.getOrDefault(sbn.packageName)

        return NotificationItem(
            key = sbn.key,
            packageName = sbn.packageName,
            appLabel = appLabel,
            title = title,
            text = body,
            postTime = sbn.postTime,
            isClearable = sbn.isClearable
        )
    }

    companion object {
        @Volatile
        private var activeInstance: HyperDexNotificationListener? = null

        fun dismiss(key: String) {
            runCatching { activeInstance?.cancelNotification(key) }
            HyperDexApp.instance.notificationStore.remove(key)
        }

        fun dismissAll() {
            runCatching { activeInstance?.cancelAllNotifications() }
            HyperDexApp.instance.notificationStore.clearAllClearable()
        }
    }
}
