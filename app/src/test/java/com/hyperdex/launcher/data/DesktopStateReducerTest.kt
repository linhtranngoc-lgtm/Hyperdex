package com.hyperdex.launcher.data

import com.hyperdex.launcher.model.AppCategory
import com.hyperdex.launcher.model.AppEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopStateReducerTest {
    private val apps = listOf(
        AppEntry("com.android.chrome", "Main", "Chrome", AppCategory.OFFICE_AND_WEB),
        AppEntry("com.microsoft.office.word", "Main", "Word", AppCategory.OFFICE_AND_WEB),
        AppEntry("com.microsoft.office.excel", "Main", "Excel", AppCategory.OFFICE_AND_WEB),
        AppEntry("com.example.notes", "Main", "Notes", AppCategory.OTHER)
    )

    @Test
    fun taskbarAndDesktopPinningAreCompletelyIndependent() {
        val base = DesktopPreferences.empty()
        val p1 = DesktopStateReducer.toggleTaskbarPin(base, "com.android.chrome")
        assertEquals(listOf("com.android.chrome"), p1.pinnedTaskbar)
        assertTrue(p1.pinnedDesktop.isEmpty())

        val p2 = DesktopStateReducer.toggleDesktopPin(p1, "com.microsoft.office.word")
        assertEquals(listOf("com.android.chrome"), p2.pinnedTaskbar)
        assertEquals(listOf("com.microsoft.office.word"), p2.pinnedDesktop)

        val p3 = DesktopStateReducer.toggleTaskbarPin(p2, "com.android.chrome")
        assertTrue(p3.pinnedTaskbar.isEmpty())
        assertEquals(listOf("com.microsoft.office.word"), p3.pinnedDesktop)
    }

    @Test
    fun seedDefaultsPopulatesOfficeAndWebAppsOnceWithoutDuplicates() {
        val seeded = DesktopStateReducer.seedDefaultsIfNeeded(DesktopPreferences.empty(), apps)
        assertTrue(seeded.hasSeededDefaults)
        assertEquals(
            listOf("com.android.chrome", "com.microsoft.office.word", "com.microsoft.office.excel"),
            seeded.pinnedTaskbar
        )
        assertEquals(seeded.pinnedTaskbar, seeded.pinnedDesktop)
        assertEquals("com.android.chrome", seeded.splitLeftPackage)
        assertEquals("com.microsoft.office.word", seeded.splitRightPackage)
    }

    @Test
    fun recordAppLaunchDeduplicatesAndCapsAtMaxRecents() {
        var state = DesktopPreferences.empty()
        repeat(15) { i -> state = DesktopStateReducer.recordAppLaunch(state, "pkg.$i", maxRecents = 12) }
        state = DesktopStateReducer.recordAppLaunch(state, "pkg.5", maxRecents = 12)
        assertEquals(12, state.recentSession.size)
        assertEquals("pkg.5", state.recentSession.first())
    }

    @Test
    fun resolveSplitPairFallsBackWhenSavedPackageIsUninstalled() {
        val stale = DesktopPreferences.empty().copy(
            splitLeftPackage = "com.deleted.browser",
            splitRightPackage = "com.microsoft.office.excel"
        )
        val (left, right) = DesktopStateReducer.resolveSplitPair(stale, apps)
        assertEquals("com.android.chrome", left?.packageName)
        assertEquals("com.microsoft.office.excel", right?.packageName)
    }

    @Test
    fun resolveSplitPairNeverReturnsDuplicateAppWhenFallbackCollidesWithSurvivingSide() {
        val collidingLeft = DesktopPreferences.empty().copy(
            splitLeftPackage = "com.deleted.browser",
            splitRightPackage = "com.android.chrome"
        )
        val (left1, right1) = DesktopStateReducer.resolveSplitPair(collidingLeft, apps)
        assertEquals("com.android.chrome", right1?.packageName)
        assertEquals("com.microsoft.office.word", left1?.packageName)

        val collidingRight = DesktopPreferences.empty().copy(
            splitLeftPackage = "com.microsoft.office.word",
            splitRightPackage = "com.deleted.office"
        )
        val (left2, right2) = DesktopStateReducer.resolveSplitPair(collidingRight, apps)
        assertEquals("com.microsoft.office.word", left2?.packageName)
        assertEquals("com.android.chrome", right2?.packageName)
    }
}
