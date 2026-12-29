package com.hyperdex.launcher.notifications

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NotificationItem(
    val key: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val postTime: Long,
    val isClearable: Boolean
)

class NotificationStore(
    private val selfPackageName: String = "com.hyperdex.launcher"
) {
    private val _items = MutableStateFlow<List<NotificationItem>>(emptyList())
    val items: StateFlow<List<NotificationItem>> = _items.asStateFlow()

    private val _unreadCount = MutableStateFlow(0)
    val unreadCount: StateFlow<Int> = _unreadCount.asStateFlow()

    private val lock = Any()

    fun replaceAll(raw: List<NotificationItem>) {
        synchronized(lock) {
            val sanitized = raw
                .filter { it.packageName != selfPackageName }
                .map { sanitize(it) }
                .associateBy { it.key }
                .values
                .sortedByDescending { it.postTime }
            publish(sanitized)
        }
    }

    fun upsert(item: NotificationItem) {
        if (item.packageName == selfPackageName) return
        synchronized(lock) {
            val clean = sanitize(item)
            val updated = (_items.value.filterNot { it.key == clean.key } + clean)
                .sortedByDescending { it.postTime }
            publish(updated)
        }
    }

    fun remove(key: String) {
        synchronized(lock) {
            val updated = _items.value.filterNot { it.key == key }
            publish(updated)
        }
    }

    fun clearAllClearable() {
        synchronized(lock) {
            val updated = _items.value.filterNot { it.isClearable }
            publish(updated)
        }
    }

    private fun sanitize(item: NotificationItem): NotificationItem {
        val safeAppLabel = item.appLabel.trim().ifBlank { item.packageName }
        val safeTitle = item.title.trim().ifBlank { safeAppLabel }
        val safeText = item.text.trim().ifBlank { DEFAULT_EMPTY_TEXT }
        return item.copy(
            appLabel = safeAppLabel,
            title = safeTitle,
            text = safeText
        )
    }

    private fun publish(list: List<NotificationItem>) {
        _items.value = list
        _unreadCount.value = list.size
    }

    companion object {
        private const val DEFAULT_EMPTY_TEXT = "Thông báo mới"
    }
}
