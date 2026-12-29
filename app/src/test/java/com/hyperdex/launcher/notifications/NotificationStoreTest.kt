package com.hyperdex.launcher.notifications

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationStoreTest {
    private val store = NotificationStore(selfPackageName = "com.hyperdex.launcher")

    @Test
    fun filtersOutSelfPackageNotifications() {
        store.upsert(NotificationItem("k1", "com.hyperdex.launcher", "HyperDeX", "Running", "Desktop active", 100L, false))
        store.upsert(NotificationItem("k2", "com.zing.zalo", "Zalo", "Anh Minh", "Gửi file nhé", 200L, true))
        assertEquals(listOf("k2"), store.items.value.map { it.key })
        assertEquals(1, store.unreadCount.value)
    }

    @Test
    fun sanitizesBlankTitleAndTextWithoutCrashing() {
        store.upsert(NotificationItem("k3", "com.google.android.gm", "Gmail", "   ", "", 300L, true))
        val item = store.items.value.single()
        assertEquals("Gmail", item.title)
        assertEquals("Thông báo mới", item.text)
    }

    @Test
    fun sortsNewestFirstDeduplicatesByKeyAndClearsOnlyClearable() {
        store.replaceAll(
            listOf(
                NotificationItem("old", "pkg.a", "A", "Old", "msg", 100L, true),
                NotificationItem("ongoing", "pkg.b", "B", "Music", "Playing", 150L, false),
                NotificationItem("new", "pkg.c", "C", "New", "msg", 300L, true)
            )
        )
        assertEquals(listOf("new", "ongoing", "old"), store.items.value.map { it.key })
        store.upsert(NotificationItem("old", "pkg.a", "A", "Updated", "msg2", 400L, true))
        assertEquals("old", store.items.value.first().key)
        store.clearAllClearable()
        assertEquals(listOf("ongoing"), store.items.value.map { it.key })
    }
}
