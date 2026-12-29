package com.hyperdex.launcher.apps

import com.hyperdex.launcher.model.AppCategory
import com.hyperdex.launcher.model.AppEntry
import com.hyperdex.launcher.model.AppTab
import java.text.Normalizer

object AppCatalogFilter {
    private val combiningMarksRegex = Regex("\\p{InCombiningDiacriticalMarks}+")

    private val browserPackages = setOf(
        "com.android.chrome",
        "com.chrome.beta",
        "com.chrome.dev",
        "com.microsoft.emmx",
        "org.mozilla.firefox",
        "org.mozilla.fenix",
        "com.brave.browser",
        "com.opera.browser",
        "com.vivaldi.browser",
        "com.kiwibrowser.browser",
        "com.sec.android.app.sbrowser",
        "com.mi.globalbrowser",
        "com.android.browser"
    )

    private val officeAndWebPackagePrefixes = listOf(
        "com.microsoft.office.",
        "com.microsoft.skydrive",
        "com.microsoft.teams",
        "com.google.android.apps.docs",
        "com.google.android.gm",
        "com.google.android.keep",
        "com.google.android.calendar",
        "cn.wps.moffice",
        "com.onlyoffice.",
        "notion.id",
        "com.adobe.reader",
        "com.mi.android.globalFileexplorer",
        "com.android.documentsui",
        "com.google.android.apps.nbu.files",
        "com.dropbox.android",
        "md.obsidian",
        "com.evernote",
        "com.slack",
        "com.zing.zalo"
    )

    private val officeAndWebKeywords = listOf(
        "word", "excel", "powerpoint", "office", "docs", "sheets", "slides",
        "pdf", "browser", "trinh duyet", "tai lieu", "trang tinh", "trinh bay",
        "tep", "files", "file manager", "quan ly tep", "drive", "gmail", "outlook",
        "notion", "onenote", "note", "ghi chu", "chrome", "edge", "firefox", "brave"
    )

    fun normalizeVietnamese(input: String): String {
        val foldedD = input.replace('đ', 'd').replace('Đ', 'D')
        val decomposed = Normalizer.normalize(foldedD, Normalizer.Form.NFD)
        return combiningMarksRegex.replace(decomposed, "").lowercase().trim()
    }

    fun isBrowser(packageName: String, label: String = ""): Boolean {
        if (packageName in browserPackages) return true
        val normLabel = normalizeVietnamese(label)
        return normLabel.contains("browser") || normLabel.contains("trinh duyet") || normLabel == "chrome"
    }

    fun classify(packageName: String, label: String): AppCategory {
        if (packageName in browserPackages) return AppCategory.OFFICE_AND_WEB
        if (officeAndWebPackagePrefixes.any { packageName.startsWith(it, ignoreCase = true) }) {
            return AppCategory.OFFICE_AND_WEB
        }
        val normLabel = normalizeVietnamese(label)
        if (officeAndWebKeywords.any { normLabel.contains(it) }) {
            return AppCategory.OFFICE_AND_WEB
        }
        return AppCategory.OTHER
    }

    fun filter(
        apps: List<AppEntry>,
        query: String,
        tab: AppTab,
        recentPackages: List<String>
    ): List<AppEntry> {
        val normalizedQuery = normalizeVietnamese(query)
        if (normalizedQuery.isNotEmpty()) {
            return apps
                .filter { app ->
                    normalizeVietnamese(app.label).contains(normalizedQuery) ||
                        app.packageName.lowercase().contains(normalizedQuery)
                }
                .sortedBy { normalizeVietnamese(it.label) }
        }

        return when (tab) {
            AppTab.OFFICE_AND_WEB -> apps
                .filter { it.category == AppCategory.OFFICE_AND_WEB }
                .sortedBy { normalizeVietnamese(it.label) }
            AppTab.ALL -> apps.sortedBy { normalizeVietnamese(it.label) }
            AppTab.RECENT -> {
                val byPkg = apps.associateBy { it.packageName }
                recentPackages.mapNotNull { byPkg[it] }
            }
        }
    }

    fun defaultSplitPair(apps: List<AppEntry>): Pair<String?, String?> {
        val browser = apps.firstOrNull { isBrowser(it.packageName, it.label) }
        val office = apps.firstOrNull {
            it.category == AppCategory.OFFICE_AND_WEB && it.packageName != browser?.packageName
        } ?: apps.firstOrNull { it.packageName != browser?.packageName }
        return Pair(browser?.packageName, office?.packageName)
    }
}
