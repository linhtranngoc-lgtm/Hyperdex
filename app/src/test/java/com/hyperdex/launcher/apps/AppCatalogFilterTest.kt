package com.hyperdex.launcher.apps

import com.hyperdex.launcher.model.AppCategory
import com.hyperdex.launcher.model.AppEntry
import com.hyperdex.launcher.model.AppTab
import org.junit.Assert.assertEquals
import org.junit.Test

class AppCatalogFilterTest {
    private val sampleApps = listOf(
        AppEntry("com.android.chrome", "Main", "Chrome", AppCategory.OFFICE_AND_WEB),
        AppEntry("com.google.android.apps.docs.editors.docs", "Main", "Tài liệu", AppCategory.OFFICE_AND_WEB),
        AppEntry("com.microsoft.office.excel", "Main", "Excel", AppCategory.OFFICE_AND_WEB),
        AppEntry("com.example.phone", "Main", "Điện thoại", AppCategory.OTHER),
        AppEntry("com.example.game", "Main", "Subway Surfers", AppCategory.OTHER)
    )

    @Test
    fun normalizeVietnameseFoldsDiacriticsAndLetterD() {
        assertEquals("tai lieu", AppCatalogFilter.normalizeVietnamese("Tài liệu"))
        assertEquals("dien thoai", AppCatalogFilter.normalizeVietnamese("Điện thoại"))
        assertEquals("ung dung van phong", AppCatalogFilter.normalizeVietnamese("Ứng dụng Văn phòng"))
    }

    @Test
    fun classifyDetectsKnownBrowsersOfficeSuitesAndKeywords() {
        assertEquals(AppCategory.OFFICE_AND_WEB, AppCatalogFilter.classify("com.android.chrome", "Chrome"))
        assertEquals(AppCategory.OFFICE_AND_WEB, AppCatalogFilter.classify("cn.wps.moffice_eng", "WPS Office"))
        assertEquals(AppCategory.OFFICE_AND_WEB, AppCatalogFilter.classify("com.microsoft.office.word", "Word"))
        assertEquals(AppCategory.OFFICE_AND_WEB, AppCatalogFilter.classify("com.mi.android.globalFileexplorer", "Quản lý tệp"))
        assertEquals(AppCategory.OTHER, AppCatalogFilter.classify("com.supercell.clashofclans", "Clash of Clans"))
    }

    @Test
    fun filterSupportsVietnameseSearchTabsAndRecentsOrdering() {
        assertEquals(
            listOf("Tài liệu"),
            AppCatalogFilter.filter(sampleApps, "tai lieu", AppTab.ALL, emptyList()).map { it.label }
        )
        assertEquals(
            listOf("Điện thoại"),
            AppCatalogFilter.filter(sampleApps, "dien", AppTab.ALL, emptyList()).map { it.label }
        )
        assertEquals(
            3,
            AppCatalogFilter.filter(sampleApps, "   ", AppTab.OFFICE_AND_WEB, emptyList()).size
        )
        assertEquals(
            listOf("Excel", "Chrome"),
            AppCatalogFilter.filter(
                sampleApps,
                "",
                AppTab.RECENT,
                listOf("com.microsoft.office.excel", "com.missing.app", "com.android.chrome")
            ).map { it.label }
        )
    }

    @Test
    fun defaultSplitPairPicksBrowserLeftAndOfficeRight() {
        val (left, right) = AppCatalogFilter.defaultSplitPair(sampleApps)
        assertEquals("com.android.chrome", left)
        assertEquals("com.google.android.apps.docs.editors.docs", right)
    }
}
