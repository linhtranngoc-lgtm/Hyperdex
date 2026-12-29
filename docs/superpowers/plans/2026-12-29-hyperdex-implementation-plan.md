# HyperDeX Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build **HyperDeX**, a non-root Samsung DeX-style Android Desktop Launcher APK for Xiaomi 13 Ultra (HyperOS 3.0.4 / Android 16) optimized for office apps, web browsing, external keyboard/mouse, and an external-display Notification Center.

**Architecture:** Hybrid dual-layer architecture: `DesktopOverlayService` (Foreground Service) attaches `TYPE_APPLICATION_OVERLAY` Compose windows (Taskbar, Start Menu, System Tray popups, Notification Center, Context Menus) directly to the external `DisplayContext` so they stay above Freeform apps without stealing keyboard focus, while `DesktopActivity` (`SECONDARY_HOME`) provides the desktop wallpaper and auto-arranged icon grid. `MainActivity` on the phone acts as the Companion Dashboard, HyperOS permission checklist, optional Shizuku/DPI controller, and OLED-safe keep-awake screen.

**Tech Stack:** Kotlin 2.1.0, Android Gradle Plugin 8.13.2, Gradle 8.13, Jetpack Compose (BOM 2024.12.01, Material 3, Material Icons Extended), Coroutines/Flow 1.9.0, Jetpack DataStore Preferences 1.1.1, Shizuku API 13.1.5 (optional runtime), JUnit 4 + `kotlinx-coroutines-test`.

**Spec:** `/Users/khanhmy/.gemini/antigravity/brain/f7f406e8-fc7c-4177-ac80-aac728fead1d/hyperdex-design.md` (copied into `docs/superpowers/specs/2026-12-29-hyperdex-design.md` in Task 1).

## Global Constraints

- Project root: `/Users/khanhmy/.gemini/antigravity/scratch/hyperdex` with package `com.hyperdex.launcher`.
- SDK floors: `minSdk = 33`, `compileSdk = 35`, `targetSdk = 35`, `buildToolsVersion = "35.0.0"`, `ANDROID_SDK = /Users/khanhmy/Library/Android/sdk`, Java 21 / JVM target 17.
- Non-root only; app must function fully without Shizuku, with Shizuku strictly optional for DPI scaling and `am start --windowingMode 5` fallback.
- `MainActivity` must NEVER declare `CATEGORY_HOME`; `DesktopActivity` declares `CATEGORY_SECONDARY_HOME` only (`launchMode="singleTask"`, `resizeableActivity="true"`, `excludeFromRecents="true"`).
- External Taskbar height is `56dp`; Taskbar overlay defaults to `FLAG_NOT_FOCUSABLE` and only becomes focusable while Start Menu search is open.
- Vietnamese UI copy matching the spec (Office/Web focus, external mouse & keyboard, no phone touchpad).
- All unit tests run via `./gradlew testDebugUnitTest` and final build produces `app/build/outputs/apk/debug/app-debug.apk`.

## Review Focus

1. **Degenerate or inset-heavy external display dimensions:** Zero/tiny display width or height, or unexpected bottom system insets on a monitor/simulated display, must never produce negative or inverted `WindowRect` coordinates (`right > left`, `bottom > top` clamped cleanly) — pinned in Task 1.
2. **Vietnamese diacritic search & `đ`/`Đ` folding:** Searching `"tai lieu"` or `"dien thoai"` with an external keyboard must match `"Tài liệu"` and `"Điện thoại"`, while blank queries and uninstalled packages never crash or pollute tabs — pinned in Task 2.
3. **Independent Taskbar vs Desktop pinning & stale packages:** Pinning/unpinning an app on Taskbar must never alter Desktop pins (and vice versa), duplicate pins are ignored, and uninstalled Split Workspace packages fall back gracefully — pinned in Task 3.
4. **Unsafe DPI values & mid-session cable unplug / Shizuku loss:** DPI values outside `120..640` must be clamped/rejected, and `resetDpiIfModified` must run idempotently on disconnect without throwing if Shizuku is unavailable — pinned in Task 4.
5. **Self-notification loops & malformed notifications:** HyperDeX's own Foreground Service notification must never appear in the Notification Center, and notifications with null/blank title or text must degrade safely without blank unclickable cards — pinned in Task 5.

---

## File Structure

```
/Users/khanhmy/.gemini/antigravity/scratch/hyperdex/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── local.properties
├── gradlew / gradle/wrapper/
├── docs/superpowers/specs/2026-12-29-hyperdex-design.md
├── docs/superpowers/plans/2026-12-29-hyperdex-implementation-plan.md
└── app/
    ├── build.gradle.kts
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── res/ (strings.xml, themes.xml, mipmap/drawable launcher icon)
        │   └── java/com/hyperdex/launcher/
        │       ├── HyperDexApp.kt
        │       ├── model/ (DesktopModels.kt)
        │       ├── window/ (WindowBoundsCalculator.kt, WindowLauncher.kt)
        │       ├── apps/ (AppCatalogFilter.kt, AppRepository.kt)
        │       ├── data/ (DesktopStateReducer.kt, PreferencesRepository.kt)
        │       ├── display/ (DisplayMonitor.kt, ShizukuCommandBuilder.kt, ShizukuBridge.kt)
        │       ├── notifications/ (NotificationStore.kt, HyperDexNotificationListener.kt)
        │       ├── system/ (SystemStatusMonitor.kt, HyperOsPermissionChecker.kt)
        │       ├── overlay/ (OverlayFocusPolicy.kt, KeyboardShortcutMapper.kt, OverlayWindowHost.kt, DesktopOverlayService.kt, HyperDexTileService.kt)
        │       ├── ui/theme/ (Theme.kt, Wallpapers.kt)
        │       ├── ui/desktop/ (DesktopActivity.kt, DesktopCanvas.kt, TaskbarBar.kt, StartMenuOverlay.kt, SystemTrayPopups.kt, AppContextMenu.kt)
        │       └── ui/companion/ (MainActivity.kt, CompanionDashboard.kt, OledBlackoutScreen.kt)
        └── test/java/com/hyperdex/launcher/
            ├── window/WindowBoundsCalculatorTest.kt
            ├── apps/AppCatalogFilterTest.kt
            ├── data/DesktopStateReducerTest.kt
            ├── display/ShizukuCommandBuilderTest.kt
            ├── notifications/NotificationStoreTest.kt
            ├── overlay/OverlayFocusAndShortcutTest.kt
            └── system/HyperOsChecklistStateTest.kt
```

---

### Task 1: Project Scaffolding, Manifest & `WindowBoundsCalculator`

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `local.properties`, `gradle/wrapper/gradle-wrapper.properties`, `gradlew`
- Create: `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/values/strings.xml`, `app/src/main/res/values/themes.xml`
- Create: `app/src/main/java/com/hyperdex/launcher/HyperDexApp.kt`
- Create: `app/src/main/java/com/hyperdex/launcher/model/DesktopModels.kt`
- Create: `app/src/main/java/com/hyperdex/launcher/window/WindowBoundsCalculator.kt`
- Test: `app/src/test/java/com/hyperdex/launcher/window/WindowBoundsCalculatorTest.kt`

**Interfaces:**
- Consumes: none (foundation task)
- Produces:
  - `enum class WindowPreset { CENTER, LEFT_HALF, RIGHT_HALF, MAXIMIZED }`
  - `data class DisplayBounds(val widthPx: Int, val heightPx: Int, val taskbarHeightPx: Int, val bottomInsetPx: Int = 0)`
  - `data class WindowRect(val left: Int, val top: Int, val right: Int, val bottom: Int)`
  - `object WindowBoundsCalculator { fun calculate(bounds: DisplayBounds, preset: WindowPreset): WindowRect }`
  - `enum class AppCategory { OFFICE_AND_WEB, OTHER }`
  - `enum class AppTab { OFFICE_AND_WEB, ALL, RECENT }`
  - `data class AppEntry(val packageName: String, val activityName: String, val label: String, val category: AppCategory)`

- [ ] **Step 1: Initialize repository, copy spec/plan, and scaffold Gradle 8.13 Android project**
  Create `/Users/khanhmy/.gemini/antigravity/scratch/hyperdex`, run `git init`, copy spec and plan into `docs/superpowers/`, copy `gradlew` + `gradle-wrapper.jar` from `/Users/khanhmy/.gemini/antigravity/scratch/gpx-studio-mobile`, configure `local.properties` (`sdk.dir=/Users/khanhmy/Library/Android/sdk`), `build.gradle.kts`, `app/build.gradle.kts` (AGP `8.13.2`, Kotlin `2.1.0`, Compose BOM `2024.12.01`, DataStore `1.1.1`, Shizuku `13.1.5`, JUnit `4.13.2`, Coroutines Test `1.9.0`), `AndroidManifest.xml` (permissions `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `POST_NOTIFICATIONS`, `QUERY_ALL_PACKAGES`, `ACCESS_NETWORK_STATE`, `BLUETOOTH`, `ShizukuProvider`; `MainActivity` with `LAUNCHER` only — no `CATEGORY_HOME`; `DesktopActivity` with `CATEGORY_SECONDARY_HOME`), and `HyperDexApp.kt`.

- [ ] **Step 2: Write failing unit tests in `WindowBoundsCalculatorTest.kt`**

```kotlin
class WindowBoundsCalculatorTest {
    private val fhd = DisplayBounds(widthPx = 1920, heightPx = 1080, taskbarHeightPx = 84, bottomInsetPx = 0)

    @Test fun centerPresetUses72PercentWidthAnd82PercentWorkHeight() {
        val r = WindowBoundsCalculator.calculate(fhd, WindowPreset.CENTER)
        assertEquals(WindowRect(left = 269, top = 90, right = 1651, bottom = 906), r)
    }

    @Test fun leftAndRightHalvesTileFullWorkAreaWithoutOverlap() {
        val left = WindowBoundsCalculator.calculate(fhd, WindowPreset.LEFT_HALF)
        val right = WindowBoundsCalculator.calculate(fhd, WindowPreset.RIGHT_HALF)
        assertEquals(WindowRect(0, 0, 960, 996), left)
        assertEquals(WindowRect(960, 0, 1920, 996), right)
    }

    @Test fun maximizedRespectsTaskbarAndBottomInset() {
        val withInset = fhd.copy(bottomInsetPx = 48)
        assertEquals(WindowRect(0, 0, 1920, 948), WindowBoundsCalculator.calculate(withInset, WindowPreset.MAXIMIZED))
    }

    @Test fun degenerateOrOversizedInsetNeverProducesInvertedRect() {
        val tiny = DisplayBounds(widthPx = 0, heightPx = 40, taskbarHeightPx = 84, bottomInsetPx = 20)
        for (preset in WindowPreset.entries) {
            val r = WindowBoundsCalculator.calculate(tiny, preset)
            assertTrue("Preset $preset produced inverted width: $r", r.right > r.left)
            assertTrue("Preset $preset produced inverted height: $r", r.bottom > r.top)
        }
    }
}
```

- [ ] **Step 3: Run test to verify it fails**
  Run: `cd /Users/khanhmy/.gemini/antigravity/scratch/hyperdex && ./gradlew testDebugUnitTest --tests "com.hyperdex.launcher.window.WindowBoundsCalculatorTest"`
  Expected: FAIL (compilation error: `WindowBoundsCalculator` not defined).

- [ ] **Step 4: Implement `DesktopModels.kt` and `WindowBoundsCalculator.kt`**
  Define shared model types in `DesktopModels.kt`. In `WindowBoundsCalculator.calculate(bounds, preset)`, clamp `safeWidth = maxOf(bounds.widthPx, 200)` and `workHeight = maxOf(bounds.heightPx - bounds.taskbarHeightPx - bounds.bottomInsetPx, 200)`; compute `CENTER` with `roundToInt()` at `0.72f` width and `0.82f` work height centered horizontally/vertically, `LEFT_HALF` `[0, 0, safeWidth/2, workHeight]`, `RIGHT_HALF` `[safeWidth/2, 0, safeWidth, workHeight]`, `MAXIMIZED` `[0, 0, safeWidth, workHeight]`.

- [ ] **Step 5: Run test to verify it passes**
  Run: `cd /Users/khanhmy/.gemini/antigravity/scratch/hyperdex && ./gradlew testDebugUnitTest --tests "com.hyperdex.launcher.window.WindowBoundsCalculatorTest"`
  Expected: PASS (4 tests passed).

- [ ] **Step 6: Commit**
  `git add . && git commit -m "feat: scaffold HyperDeX project and WindowBoundsCalculator"`

---

### Task 2: App Catalog, Vietnamese Accent-Insensitive Search & Office/Web Categorizer

**Files:**
- Create: `app/src/main/java/com/hyperdex/launcher/apps/AppCatalogFilter.kt`
- Create: `app/src/main/java/com/hyperdex/launcher/apps/AppRepository.kt`
- Test: `app/src/test/java/com/hyperdex/launcher/apps/AppCatalogFilterTest.kt`

**Interfaces:**
- Consumes: `AppEntry`, `AppCategory`, `AppTab` from Task 1 (`DesktopModels.kt`)
- Produces:
  - `object AppCatalogFilter`:
    - `fun normalizeVietnamese(input: String): String`
    - `fun classify(packageName: String, label: String): AppCategory`
    - `fun filter(apps: List<AppEntry>, query: String, tab: AppTab, recentPackages: List<String>): List<AppEntry>`
    - `fun defaultSplitPair(apps: List<AppEntry>): Pair<String?, String?>`
  - `class AppRepository(private val context: Context)`:
    - `val apps: StateFlow<List<AppEntry>>`
    - `suspend fun refresh()`
    - `fun getIcon(packageName: String): ImageBitmap?`

- [ ] **Step 1: Write failing unit tests in `AppCatalogFilterTest.kt`**

```kotlin
class AppCatalogFilterTest {
    private val sampleApps = listOf(
        AppEntry("com.android.chrome", "Main", "Chrome", AppCategory.OFFICE_AND_WEB),
        AppEntry("com.google.android.apps.docs.editors.docs", "Main", "Tài liệu", AppCategory.OFFICE_AND_WEB),
        AppEntry("com.microsoft.office.excel", "Main", "Excel", AppCategory.OFFICE_AND_WEB),
        AppEntry("com.example.phone", "Main", "Điện thoại", AppCategory.OTHER),
        AppEntry("com.example.game", "Main", "Subway Surfers", AppCategory.OTHER)
    )

    @Test fun normalizeVietnameseFoldsDiacriticsAndLetterD() {
        assertEquals("tai lieu", AppCatalogFilter.normalizeVietnamese("Tài liệu"))
        assertEquals("dien thoai", AppCatalogFilter.normalizeVietnamese("Điện thoại"))
        assertEquals("ung dung van phong", AppCatalogFilter.normalizeVietnamese("Ứng dụng Văn phòng"))
    }

    @Test fun classifyDetectsKnownBrowsersOfficeSuitesAndKeywords() {
        assertEquals(AppCategory.OFFICE_AND_WEB, AppCatalogFilter.classify("com.android.chrome", "Chrome"))
        assertEquals(AppCategory.OFFICE_AND_WEB, AppCatalogFilter.classify("cn.wps.moffice_eng", "WPS Office"))
        assertEquals(AppCategory.OFFICE_AND_WEB, AppCatalogFilter.classify("com.microsoft.office.word", "Word"))
        assertEquals(AppCategory.OFFICE_AND_WEB, AppCatalogFilter.classify("com.mi.android.globalFileexplorer", "Quản lý tệp"))
        assertEquals(AppCategory.OTHER, AppCatalogFilter.classify("com.supercell.clashofclans", "Clash of Clans"))
    }

    @Test fun filterSupportsVietnameseSearchTabsAndRecentsOrdering() {
        assertEquals(listOf("Tài liệu"), AppCatalogFilter.filter(sampleApps, "tai lieu", AppTab.ALL, emptyList()).map { it.label })
        assertEquals(listOf("Điện thoại"), AppCatalogFilter.filter(sampleApps, "dien", AppTab.ALL, emptyList()).map { it.label })
        assertEquals(3, AppCatalogFilter.filter(sampleApps, "   ", AppTab.OFFICE_AND_WEB, emptyList()).size)
        assertEquals(
            listOf("Excel", "Chrome"),
            AppCatalogFilter.filter(sampleApps, "", AppTab.RECENT, listOf("com.microsoft.office.excel", "com.missing.app", "com.android.chrome")).map { it.label }
        )
    }

    @Test fun defaultSplitPairPicksBrowserLeftAndOfficeRight() {
        val (left, right) = AppCatalogFilter.defaultSplitPair(sampleApps)
        assertEquals("com.android.chrome", left)
        assertEquals("com.google.android.apps.docs.editors.docs", right)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**
  Run: `cd /Users/khanhmy/.gemini/antigravity/scratch/hyperdex && ./gradlew testDebugUnitTest --tests "com.hyperdex.launcher.apps.AppCatalogFilterTest"`
  Expected: FAIL (`AppCatalogFilter` unresolved).

- [ ] **Step 3: Implement `AppCatalogFilter.kt` and `AppRepository.kt`**
  - In `AppCatalogFilter.normalizeVietnamese`: map `đ`/`Đ` to `d`, apply `Normalizer.normalize(s, Normalizer.Form.NFD)`, strip `\p{InCombiningDiacriticalMarks}+`, lowercase and trim.
  - In `classify`: match explicit package sets/prefixes (`chrome`, `emmx`, `firefox`, `brave`, `opera`, `vivaldi`, `kiwibrowser`, `microsoft.office`, `google.android.apps.docs`, `cn.wps`, `onlyoffice`, `notion`, `onenote`, `mi.android.globalFileexplorer`, `android.documentsui`, `adobe.reader`) and normalized label keywords (`word`, `excel`, `powerpoint`, `office`, `docs`, `sheets`, `slides`, `pdf`, `browser`, `trinh duyet`, `tai lieu`, `tep`, `files`).
  - In `filter`: when `query.isNotBlank()`, search across ALL apps (so searching from any tab finds apps immediately) matching normalized label or package name; when blank, filter by `tab` (`RECENT` preserves `recentPackages` order and drops uninstalled packages).
  - In `defaultSplitPair`: pick first installed browser package for Left and first installed non-browser `OFFICE_AND_WEB` package for Right.
  - In `AppRepository`: query `PackageManager.queryIntentActivities(Intent(ACTION_MAIN).addCategory(CATEGORY_LAUNCHER))`, exclude `context.packageName`, deduplicate by `packageName`, sort alphabetically, cache scaled `ImageBitmap` icons (`96x96`) in an `LruCache`.

- [ ] **Step 4: Run test to verify it passes**
  Run: `cd /Users/khanhmy/.gemini/antigravity/scratch/hyperdex && ./gradlew testDebugUnitTest --tests "com.hyperdex.launcher.apps.AppCatalogFilterTest"`
  Expected: PASS.

- [ ] **Step 5: Commit**
  `git add app/src/main/java/com/hyperdex/launcher/apps app/src/test/java/com/hyperdex/launcher/apps && git commit -m "feat: add AppCatalogFilter with Vietnamese search and AppRepository"`

---

### Task 3: Preferences DataStore & Desktop State Reducer

**Files:**
- Create: `app/src/main/java/com/hyperdex/launcher/data/DesktopStateReducer.kt`
- Create: `app/src/main/java/com/hyperdex/launcher/data/PreferencesRepository.kt`
- Test: `app/src/test/java/com/hyperdex/launcher/data/DesktopStateReducerTest.kt`

**Interfaces:**
- Consumes: `AppEntry`, `AppCatalogFilter.defaultSplitPair` from Tasks 1–2
- Produces:
  - `enum class ThemeMode { DARK, LIGHT, SYSTEM }`
  - `enum class BuiltinWallpaper(val id: String, val label: String) { AURORA(...), MIDNIGHT(...), CARBON(...), DAYLIGHT(...) }`
  - `data class DesktopPreferences(val pinnedTaskbar: List<String>, val pinnedDesktop: List<String>, val recentSession: List<String>, val splitLeftPackage: String?, val splitRightPackage: String?, val themeMode: ThemeMode, val wallpaperId: String, val customWallpaperUri: String?, val autoStartOnConnect: Boolean, val autoResetDpiOnDisconnect: Boolean, val customDpi: Int?, val hasSeededDefaults: Boolean)`
  - `object DesktopStateReducer`:
    - `fun seedDefaultsIfNeeded(prefs: DesktopPreferences, installedApps: List<AppEntry>): DesktopPreferences`
    - `fun toggleTaskbarPin(prefs: DesktopPreferences, packageName: String): DesktopPreferences`
    - `fun toggleDesktopPin(prefs: DesktopPreferences, packageName: String): DesktopPreferences`
    - `fun recordAppLaunch(prefs: DesktopPreferences, packageName: String, maxRecents: Int = 12): DesktopPreferences`
    - `fun resolveSplitPair(prefs: DesktopPreferences, installedApps: List<AppEntry>): Pair<AppEntry?, AppEntry?>`
  - `class PreferencesRepository(private val context: Context)` exposing `val preferences: Flow<DesktopPreferences>` and suspend mutators matching the reducer operations plus wallpaper/theme/DPI/split-pair setters.

- [ ] **Step 1: Write failing unit tests in `DesktopStateReducerTest.kt`**

```kotlin
class DesktopStateReducerTest {
    private val apps = listOf(
        AppEntry("com.android.chrome", "Main", "Chrome", AppCategory.OFFICE_AND_WEB),
        AppEntry("com.microsoft.office.word", "Main", "Word", AppCategory.OFFICE_AND_WEB),
        AppEntry("com.microsoft.office.excel", "Main", "Excel", AppCategory.OFFICE_AND_WEB),
        AppEntry("com.example.notes", "Main", "Notes", AppCategory.OTHER)
    )

    @Test fun taskbarAndDesktopPinningAreCompletelyIndependent() {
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

    @Test fun seedDefaultsPopulatesOfficeAndWebAppsOnceWithoutDuplicates() {
        val seeded = DesktopStateReducer.seedDefaultsIfNeeded(DesktopPreferences.empty(), apps)
        assertTrue(seeded.hasSeededDefaults)
        assertEquals(listOf("com.android.chrome", "com.microsoft.office.word", "com.microsoft.office.excel"), seeded.pinnedTaskbar)
        assertEquals(seeded.pinnedTaskbar, seeded.pinnedDesktop)
        assertEquals("com.android.chrome", seeded.splitLeftPackage)
        assertEquals("com.microsoft.office.word", seeded.splitRightPackage)
    }

    @Test fun recordAppLaunchDeduplicatesAndCapsAtMaxRecents() {
        var state = DesktopPreferences.empty()
        repeat(15) { i -> state = DesktopStateReducer.recordAppLaunch(state, "pkg.$i", maxRecents = 12) }
        state = DesktopStateReducer.recordAppLaunch(state, "pkg.5", maxRecents = 12)
        assertEquals(12, state.recentSession.size)
        assertEquals("pkg.5", state.recentSession.first())
    }

    @Test fun resolveSplitPairFallsBackWhenSavedPackageIsUninstalled() {
        val stale = DesktopPreferences.empty().copy(splitLeftPackage = "com.deleted.browser", splitRightPackage = "com.microsoft.office.excel")
        val (left, right) = DesktopStateReducer.resolveSplitPair(stale, apps)
        assertEquals("com.android.chrome", left?.packageName)
        assertEquals("com.microsoft.office.excel", right?.packageName)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**
  Run: `cd /Users/khanhmy/.gemini/antigravity/scratch/hyperdex && ./gradlew testDebugUnitTest --tests "com.hyperdex.launcher.data.DesktopStateReducerTest"`
  Expected: FAIL.

- [ ] **Step 3: Implement `DesktopStateReducer.kt` and `PreferencesRepository.kt`**
  Implement pure state transitions in `DesktopStateReducer` (seeding up to 6 `OFFICE_AND_WEB` apps into both taskbar and desktop only when `!hasSeededDefaults`), and back `PreferencesRepository` with `preferencesDataStore(name = "hyperdex_prefs")` storing ordered lists as newline-delimited strings (preserving order, filtering blank entries).

- [ ] **Step 4: Run test to verify it passes**
  Run: `cd /Users/khanhmy/.gemini/antigravity/scratch/hyperdex && ./gradlew testDebugUnitTest --tests "com.hyperdex.launcher.data.DesktopStateReducerTest"`
  Expected: PASS.

- [ ] **Step 5: Commit**
  `git add app/src/main/java/com/hyperdex/launcher/data app/src/test/java/com/hyperdex/launcher/data && git commit -m "feat: add DesktopStateReducer and DataStore PreferencesRepository"`

---

### Task 4: External Display Monitor, Shizuku DPI/Shell Bridge & Freeform `WindowLauncher`

**Files:**
- Create: `app/src/main/java/com/hyperdex/launcher/display/ShizukuCommandBuilder.kt`
- Create: `app/src/main/java/com/hyperdex/launcher/display/ShizukuBridge.kt`
- Create: `app/src/main/java/com/hyperdex/launcher/display/DisplayMonitor.kt`
- Create: `app/src/main/java/com/hyperdex/launcher/window/WindowLauncher.kt`
- Test: `app/src/test/java/com/hyperdex/launcher/display/ShizukuCommandBuilderTest.kt`

**Interfaces:**
- Consumes: `WindowBoundsCalculator`, `WindowPreset`, `DisplayBounds`, `WindowRect`, `AppEntry` from Task 1
- Produces:
  - `data class ExternalDisplayInfo(val displayId: Int, val widthPx: Int, val heightPx: Int, val refreshRate: Float, val densityDpi: Int, val name: String)`
  - `enum class ShizukuStatus { NOT_INSTALLED, NOT_RUNNING, PERMISSION_REQUIRED, READY }`
  - `object ShizukuCommandBuilder`:
    - `const val MIN_SAFE_DPI = 120`, `const val MAX_SAFE_DPI = 640`, `const val SPLIT_STAGGER_MS = 250L`
    - `fun clampDpi(dpi: Int): Int`
    - `fun setDensityCommand(displayId: Int, dpi: Int): Array<String>`
    - `fun resetDensityCommand(displayId: Int): Array<String>`
    - `fun launchFreeformCommand(displayId: Int, packageName: String, activityName: String): Array<String>`
    - `fun launchFullscreenCommand(displayId: Int, packageName: String, activityName: String): Array<String>`
  - `class ShizukuBridge(private val context: Context)`:
    - `val status: StateFlow<ShizukuStatus>`
    - `fun refreshStatus()`, `fun requestPermission()`
    - `suspend fun applyDisplayDpi(displayId: Int, dpi: Int): Boolean`
    - `suspend fun resetDisplayDpi(displayId: Int): Boolean`
    - `suspend fun resetDpiIfModified(displayId: Int): Boolean`
    - `suspend fun startActivityViaShell(displayId: Int, packageName: String, activityName: String, fullscreen: Boolean = false): Boolean`
  - `class DisplayMonitor(private val context: Context)`:
    - `val externalDisplay: StateFlow<ExternalDisplayInfo?>`
    - `fun getDisplayById(displayId: Int): Display?`
    - `fun start()`, `fun stop()`
  - `class WindowLauncher(private val context: Context, private val shizukuBridge: ShizukuBridge)`:
    - `suspend fun launchApp(app: AppEntry, display: ExternalDisplayInfo, preset: WindowPreset, taskbarHeightPx: Int, bottomInsetPx: Int = 0): Boolean`
    - `suspend fun launchSplitWorkspace(leftApp: AppEntry?, rightApp: AppEntry?, display: ExternalDisplayInfo, taskbarHeightPx: Int, bottomInsetPx: Int = 0)`
    - `fun launchSystemSettingsOnExternal(action: String, display: ExternalDisplayInfo, taskbarHeightPx: Int)`

- [ ] **Step 1: Write failing unit tests in `ShizukuCommandBuilderTest.kt`**

```kotlin
class ShizukuCommandBuilderTest {
    @Test fun clampDpiEnforcesSafeRange120To640() {
        assertEquals(120, ShizukuCommandBuilder.clampDpi(50))
        assertEquals(240, ShizukuCommandBuilder.clampDpi(240))
        assertEquals(640, ShizukuCommandBuilder.clampDpi(1200))
    }

    @Test fun densityCommandsTargetExplicitDisplayId() {
        assertArrayEquals(arrayOf("wm", "density", "200", "-d", "2"), ShizukuCommandBuilder.setDensityCommand(2, 200))
        assertArrayEquals(arrayOf("wm", "density", "reset", "-d", "2"), ShizukuCommandBuilder.resetDensityCommand(2))
    }

    @Test fun launchCommandsUseFreeformMode5AndFullscreenMode1() {
        assertArrayEquals(
            arrayOf("am", "start", "--display", "2", "--windowingMode", "5", "-n", "com.android.chrome/Main"),
            ShizukuCommandBuilder.launchFreeformCommand(2, "com.android.chrome", "Main")
        )
        assertArrayEquals(
            arrayOf("am", "start", "--display", "2", "--windowingMode", "1", "-n", "com.hyperdex.launcher/.ui.desktop.DesktopActivity"),
            ShizukuCommandBuilder.launchFullscreenCommand(2, "com.hyperdex.launcher", ".ui.desktop.DesktopActivity")
        )
    }

    @Test fun resetDpiGuardIsIdempotentWhenUnmodified() {
        val tracker = DpiModificationTracker()
        assertFalse(tracker.consumeIfModified(2))
        tracker.markModified(2)
        assertTrue(tracker.consumeIfModified(2))
        assertFalse(tracker.consumeIfModified(2))
    }
}
```

- [ ] **Step 2: Run test to verify it fails**
  Run: `cd /Users/khanhmy/.gemini/antigravity/scratch/hyperdex && ./gradlew testDebugUnitTest --tests "com.hyperdex.launcher.display.ShizukuCommandBuilderTest"`
  Expected: FAIL.

- [ ] **Step 3: Implement `ShizukuCommandBuilder.kt`, `ShizukuBridge.kt`, `DisplayMonitor.kt`, and `WindowLauncher.kt`**
  - `ShizukuCommandBuilder` + `DpiModificationTracker` (thread-safe set of displayIds whose DPI was modified).
  - `ShizukuBridge`: safely wraps `rikka.shizuku.Shizuku` binder checks (`pingBinder`, `checkSelfPermission`) inside `runCatching` so absence of Shizuku never throws; executes commands via `Shizuku.newProcess` (accessed safely via reflection/API fallback) on `Dispatchers.IO`; `resetDpiIfModified` checks `DpiModificationTracker` and catches all exceptions cleanly.
  - `DisplayMonitor`: registers `DisplayManager.DisplayListener` and selects the first non-default display (`displayId != Display.DEFAULT_DISPLAY` and `state != Display.STATE_OFF`) including simulated displays (`FLAG_PRESENTATION` / virtual overlay displays).
  - `WindowLauncher`: computes bounds via `WindowBoundsCalculator`, constructs `ActivityOptions.makeBasic().setLaunchDisplayId(display.displayId).setLaunchBounds(Rect(...))` + `runCatching` reflection call to `setLaunchWindowingMode(5)`, starts activity with `FLAG_ACTIVITY_NEW_TASK or FLAG_ACTIVITY_MULTIPLE_TASK`; if launch fails and Shizuku is `READY`, falls back to `ShizukuBridge.startActivityViaShell`; `launchSplitWorkspace` launches `leftApp` (`LEFT_HALF`), delays `SPLIT_STAGGER_MS` (250ms), then launches `rightApp` (`RIGHT_HALF`).

- [ ] **Step 4: Run test to verify it passes**
  Run: `cd /Users/khanhmy/.gemini/antigravity/scratch/hyperdex && ./gradlew testDebugUnitTest --tests "com.hyperdex.launcher.display.ShizukuCommandBuilderTest"`
  Expected: PASS.

- [ ] **Step 5: Commit**
  `git add app/src/main/java/com/hyperdex/launcher/display app/src/main/java/com/hyperdex/launcher/window app/src/test/java/com/hyperdex/launcher/display && git commit -m "feat: add DisplayMonitor, ShizukuBridge, and Freeform WindowLauncher"`

---

### Task 5: Notification Center Pipeline & System Status Monitor

**Files:**
- Create: `app/src/main/java/com/hyperdex/launcher/notifications/NotificationStore.kt`
- Create: `app/src/main/java/com/hyperdex/launcher/notifications/HyperDexNotificationListener.kt`
- Create: `app/src/main/java/com/hyperdex/launcher/system/SystemStatusMonitor.kt`
- Modify: `app/src/main/AndroidManifest.xml` (register `HyperDexNotificationListener` with `BIND_NOTIFICATION_LISTENER_SERVICE`)
- Test: `app/src/test/java/com/hyperdex/launcher/notifications/NotificationStoreTest.kt`

**Interfaces:**
- Consumes: none
- Produces:
  - `data class NotificationItem(val key: String, val packageName: String, val appLabel: String, val title: String, val text: String, val postTime: Long, val isClearable: Boolean)`
  - `class NotificationStore(private val selfPackageName: String = "com.hyperdex.launcher")`:
    - `val items: StateFlow<List<NotificationItem>>`
    - `val unreadCount: StateFlow<Int>`
    - `fun replaceAll(raw: List<NotificationItem>)`
    - `fun upsert(item: NotificationItem)`
    - `fun remove(key: String)`
    - `fun clearAllClearable()`
  - `class HyperDexNotificationListener : NotificationListenerService` (with companion bridge `dismiss(key: String)` and `dismissAll()`).
  - `data class SystemStatus(val batteryPercent: Int, val isCharging: Boolean, val wifiConnected: Boolean, val bluetoothEnabled: Boolean, val mediaVolume: Int, val mediaMaxVolume: Int, val isMuted: Boolean, val timeText: String, val dateText: String)`
  - `class SystemStatusMonitor(private val context: Context)` exposing `val status: StateFlow<SystemStatus>`, `fun setMediaVolume(value: Int)`, `fun toggleMute()`, `fun start()`, `fun stop()`.

- [ ] **Step 1: Write failing unit tests in `NotificationStoreTest.kt`**

```kotlin
class NotificationStoreTest {
    private val store = NotificationStore(selfPackageName = "com.hyperdex.launcher")

    @Test fun filtersOutSelfPackageNotifications() {
        store.upsert(NotificationItem("k1", "com.hyperdex.launcher", "HyperDeX", "Running", "Desktop active", 100L, false))
        store.upsert(NotificationItem("k2", "com.zing.zalo", "Zalo", "Anh Minh", "Gửi file nhé", 200L, true))
        assertEquals(listOf("k2"), store.items.value.map { it.key })
        assertEquals(1, store.unreadCount.value)
    }

    @Test fun sanitizesBlankTitleAndTextWithoutCrashing() {
        store.upsert(NotificationItem("k3", "com.google.android.gm", "Gmail", "   ", "", 300L, true))
        val item = store.items.value.single()
        assertEquals("Gmail", item.title)
        assertEquals("Thông báo mới", item.text)
    }

    @Test fun sortsNewestFirstDeduplicatesByKeyAndClearsOnlyClearable() {
        store.replaceAll(listOf(
            NotificationItem("old", "pkg.a", "A", "Old", "msg", 100L, true),
            NotificationItem("ongoing", "pkg.b", "B", "Music", "Playing", 150L, false),
            NotificationItem("new", "pkg.c", "C", "New", "msg", 300L, true)
        ))
        assertEquals(listOf("new", "ongoing", "old"), store.items.value.map { it.key })
        store.upsert(NotificationItem("old", "pkg.a", "A", "Updated", "msg2", 400L, true))
        assertEquals("old", store.items.value.first().key)
        store.clearAllClearable()
        assertEquals(listOf("ongoing"), store.items.value.map { it.key })
    }
}
```

- [ ] **Step 2: Run test to verify it fails**
  Run: `cd /Users/khanhmy/.gemini/antigravity/scratch/hyperdex && ./gradlew testDebugUnitTest --tests "com.hyperdex.launcher.notifications.NotificationStoreTest"`
  Expected: FAIL.

- [ ] **Step 3: Implement `NotificationStore.kt`, `HyperDexNotificationListener.kt`, and `SystemStatusMonitor.kt`**
  - `NotificationStore`: drop entries where `packageName == selfPackageName`; sanitize blank `title` to `appLabel.ifBlank { packageName }` and blank `text` to `"Thông báo mới"`; sort descending by `postTime`.
  - `HyperDexNotificationListener`: on `onListenerConnected` / `onNotificationPosted` / `onNotificationRemoved`, map `StatusBarNotification` safely into `NotificationItem` (skipping `FLAG_GROUP_SUMMARY` duplicates when child items exist) and update the singleton `NotificationStore` in `HyperDexApp`.
  - `SystemStatusMonitor`: observes `ACTION_BATTERY_CHANGED`, `ConnectivityManager` default network Wi-Fi transport, `BluetoothAdapter` state (catching `SecurityException` gracefully), `AudioManager` `STREAM_MUSIC`, and ticks every 15s for formatted Vietnamese local time/date (`HH:mm` and `dd/MM`).

- [ ] **Step 4: Run test to verify it passes**
  Run: `cd /Users/khanhmy/.gemini/antigravity/scratch/hyperdex && ./gradlew testDebugUnitTest --tests "com.hyperdex.launcher.notifications.NotificationStoreTest"`
  Expected: PASS.

- [ ] **Step 5: Commit**
  `git add app/src/main/java/com/hyperdex/launcher/notifications app/src/main/java/com/hyperdex/launcher/system app/src/main/AndroidManifest.xml app/src/test/java/com/hyperdex/launcher/notifications && git commit -m "feat: add NotificationStore, NotificationListenerService, and SystemStatusMonitor"`

---

### Task 6: Hybrid External Display Overlay Engine, Desktop UI & Quick Settings Tile

**Files:**
- Create: `app/src/main/java/com/hyperdex/launcher/overlay/OverlayFocusPolicy.kt`
- Create: `app/src/main/java/com/hyperdex/launcher/overlay/KeyboardShortcutMapper.kt`
- Create: `app/src/main/java/com/hyperdex/launcher/overlay/OverlayWindowHost.kt`
- Create: `app/src/main/java/com/hyperdex/launcher/overlay/DesktopOverlayService.kt`
- Create: `app/src/main/java/com/hyperdex/launcher/overlay/HyperDexTileService.kt`
- Create: `app/src/main/java/com/hyperdex/launcher/ui/theme/Theme.kt`
- Create: `app/src/main/java/com/hyperdex/launcher/ui/theme/Wallpapers.kt`
- Create: `app/src/main/java/com/hyperdex/launcher/ui/desktop/AppContextMenu.kt`
- Create: `app/src/main/java/com/hyperdex/launcher/ui/desktop/TaskbarBar.kt`
- Create: `app/src/main/java/com/hyperdex/launcher/ui/desktop/StartMenuOverlay.kt`
- Create: `app/src/main/java/com/hyperdex/launcher/ui/desktop/SystemTrayPopups.kt`
- Create: `app/src/main/java/com/hyperdex/launcher/ui/desktop/DesktopCanvas.kt`
- Create: `app/src/main/java/com/hyperdex/launcher/ui/desktop/DesktopActivity.kt`
- Modify: `app/src/main/AndroidManifest.xml` (register `DesktopOverlayService` with `foregroundServiceType="specialUse"` and `HyperDexTileService`)
- Test: `app/src/test/java/com/hyperdex/launcher/overlay/OverlayFocusAndShortcutTest.kt`

**Interfaces:**
- Consumes: `DisplayMonitor`, `WindowLauncher`, `ShizukuBridge`, `AppRepository`, `PreferencesRepository`, `NotificationStore`, `SystemStatusMonitor` from Tasks 1–5
- Produces:
  - `enum class ActiveOverlayPopup { NONE, START_MENU, VOLUME, NOTIFICATIONS, CALENDAR }`
  - `object OverlayFocusPolicy { fun popupWindowFocusable(popup: ActiveOverlayPopup): Boolean; fun taskbarFocusable(): Boolean }`
  - `sealed interface DesktopShortcutAction { data object ToggleStartMenu; data object ClosePopups; data class LaunchPinnedSlot(val zeroBasedIndex: Int); data object LaunchSplitWorkspace }`
  - `object KeyboardShortcutMapper { fun mapKeyEvent(keyCode: Int, isCtrlPressed: Boolean, isAltPressed: Boolean, isMetaPressed: Boolean): DesktopShortcutAction? }`
  - `DesktopOverlayService` (companion `isRunning: StateFlow<Boolean>`, `start(context)`, `stop(context)`, `toggle(context)`)
  - `DesktopActivity` (`SECONDARY_HOME` backdrop + auto-arranged grid + desktop right-click menu)
  - `HyperDexTileService` (Quick Settings Tile)

- [ ] **Step 1: Write failing unit tests in `OverlayFocusAndShortcutTest.kt`**

```kotlin
class OverlayFocusAndShortcutTest {
    @Test fun taskbarNeverStealsKeyboardFocusAndOnlyStartMenuIsFocusable() {
        assertFalse(OverlayFocusPolicy.taskbarFocusable())
        assertFalse(OverlayFocusPolicy.popupWindowFocusable(ActiveOverlayPopup.NONE))
        assertTrue(OverlayFocusPolicy.popupWindowFocusable(ActiveOverlayPopup.START_MENU))
        assertFalse(OverlayFocusPolicy.popupWindowFocusable(ActiveOverlayPopup.VOLUME))
        assertFalse(OverlayFocusPolicy.popupWindowFocusable(ActiveOverlayPopup.NOTIFICATIONS))
        assertFalse(OverlayFocusPolicy.popupWindowFocusable(ActiveOverlayPopup.CALENDAR))
    }

    @Test fun keyboardShortcutMapperHandlesCtrlDigitsEscAndStartToggle() {
        assertEquals(DesktopShortcutAction.ClosePopups, KeyboardShortcutMapper.mapKeyEvent(KeyEvent.KEYCODE_ESCAPE, false, false, false))
        assertEquals(DesktopShortcutAction.ToggleStartMenu, KeyboardShortcutMapper.mapKeyEvent(KeyEvent.KEYCODE_SPACE, false, true, false))
        assertEquals(DesktopShortcutAction.LaunchPinnedSlot(0), KeyboardShortcutMapper.mapKeyEvent(KeyEvent.KEYCODE_1, true, false, false))
        assertEquals(DesktopShortcutAction.LaunchPinnedSlot(8), KeyboardShortcutMapper.mapKeyEvent(KeyEvent.KEYCODE_9, true, false, false))
        assertNull(KeyboardShortcutMapper.mapKeyEvent(KeyEvent.KEYCODE_A, false, false, false))
    }
}
```

- [ ] **Step 2: Run test to verify it fails**
  Run: `cd /Users/khanhmy/.gemini/antigravity/scratch/hyperdex && ./gradlew testDebugUnitTest --tests "com.hyperdex.launcher.overlay.OverlayFocusAndShortcutTest"`
  Expected: FAIL.

- [ ] **Step 3: Implement `OverlayFocusPolicy.kt`, `KeyboardShortcutMapper.kt`, `OverlayWindowHost.kt`, `DesktopOverlayService.kt`, and `HyperDexTileService.kt`**
  - `OverlayWindowHost`: creates `displayContext = context.createDisplayContext(display).createWindowContext(TYPE_APPLICATION_OVERLAY, null)`, builds a custom `LifecycleOwner` + `SavedStateRegistryOwner` + `ViewModelStoreOwner` attached to `ComposeView`, mounts the 56dp bottom Taskbar window (`FLAG_NOT_FOCUSABLE`) and a separate conditional Popup window whose `FLAG_NOT_FOCUSABLE` flag updates dynamically via `OverlayFocusPolicy.popupWindowFocusable(activePopup)` + `FLAG_WATCH_OUTSIDE_TOUCH` so clicking outside dismisses popups cleanly.
  - `DesktopOverlayService`: starts Foreground Notification with a *"Dừng Desktop"* PendingIntent action; observes `DisplayMonitor.externalDisplay`: attaches `OverlayWindowHost` and launches `DesktopActivity` onto `externalDisplay.displayId` when connected; on disconnect or `onDestroy()`, detaches overlays cleanly and calls `shizukuBridge.resetDpiIfModified(lastDisplayId)` when `autoResetDpiOnDisconnect` is true.
  - `HyperDexTileService`: toggles `DesktopOverlayService` from Android Quick Settings.

- [ ] **Step 4: Implement Theme, Wallpapers, Overlay Desktop UI components, and `DesktopActivity.kt`**
  - `Theme.kt` & `Wallpapers.kt`: Dark/Light Material 3 color schemes (translucent DeX-style slate glass taskbar) + 4 built-in gradient wallpapers (`AURORA`, `MIDNIGHT`, `CARBON`, `DAYLIGHT`) + custom gallery URI support.
  - `AppContextMenu.kt`: Reusable right-click (`PointerEventType.Press` with `buttons.isSecondaryPressed`) menu with exact items from spec: *Mở cửa sổ chuẩn*, *Mở nửa trái*, *Mở nửa phải*, *Phóng to*, *Ghim/Bỏ ghim Taskbar*, *Đưa ra/Xóa khỏi Desktop*, *Thông tin ứng dụng*.
  - `TaskbarBar.kt`: Start button (`⊞`), 1-click Split Workspace button (`⚡`), Pinned + Recent app icons with hover states and right-click menu, System Tray (`🔊`, `📶`, `🔋`, `🔔` with unread badge, clock/date).
  - `StartMenuOverlay.kt`: Auto-focused search field, 3 tabs (*Văn phòng & Web*, *Tất cả*, *Gần đây*), keyboard Arrow/Enter/Esc navigation, right-click menu on icons.
  - `SystemTrayPopups.kt`: Volume slider + mute toggle popup; Notification Center drawer (app icon/title/text/time, click to open app in Freeform on external display, dismiss individual, *Xóa tất cả*, or prompt card if Notification Access is not granted); Mini Month Calendar popup.
  - `DesktopCanvas.kt` & `DesktopActivity.kt`: Wallpaper backdrop, auto-arranged Desktop shortcut grid + Split shortcut tile, desktop right-click menu (*Mở Góc làm việc nhanh*, *Đổi hình nền*, *Cài đặt hiển thị / DPI*, *Làm mới danh sách ứng dụng*), and `Ctrl+1..9` / `Alt+Space` / `Esc` key handling.

- [ ] **Step 5: Run unit tests and compile debug sources**
  Run: `cd /Users/khanhmy/.gemini/antigravity/scratch/hyperdex && ./gradlew testDebugUnitTest --tests "com.hyperdex.launcher.overlay.OverlayFocusAndShortcutTest" compileDebugKotlin`
  Expected: PASS and clean Kotlin compilation.

- [ ] **Step 6: Commit**
  `git add app/src/main app/src/test && git commit -m "feat: add Hybrid Overlay Desktop UI, DesktopOverlayService, and DesktopActivity"`

---

### Task 7: Phone Companion Dashboard, OLED Keep-Awake Mode & Full APK Verification

**Files:**
- Create: `app/src/main/java/com/hyperdex/launcher/system/HyperOsPermissionChecker.kt`
- Create: `app/src/main/java/com/hyperdex/launcher/ui/companion/OledBlackoutScreen.kt`
- Create: `app/src/main/java/com/hyperdex/launcher/ui/companion/CompanionDashboard.kt`
- Create: `app/src/main/java/com/hyperdex/launcher/ui/companion/MainActivity.kt`
- Test: `app/src/test/java/com/hyperdex/launcher/system/HyperOsChecklistStateTest.kt`

**Interfaces:**
- Consumes: `DisplayMonitor`, `DesktopOverlayService`, `PreferencesRepository`, `AppRepository`, `ShizukuBridge`, `BuiltinWallpaper`, `ThemeMode` from Tasks 1–6
- Produces:
  - `data class HyperOsChecklistState(val overlayGranted: Boolean, val notificationAccessGranted: Boolean, val externalDisplayConnected: Boolean, val shizukuStatus: ShizukuStatus)` with `val canStartDesktop: Boolean` (true when `overlayGranted && externalDisplayConnected`) and `val dpiPresets: List<Int?>` (`listOf(null, 160, 200, 240, 320)`)
  - `HyperOsPermissionChecker` (checks `Settings.canDrawOverlays`, `NotificationManagerCompat.getEnabledListenerPackages`, opens Overlay Settings, MIUI App Permissions / `miui.intent.action.APP_PERM_EDITOR`, Notification Listener Settings, and Developer Options)
  - `OledBlackoutScreen` (pure `#000000` full-screen keep-awake mode with `FLAG_KEEP_SCREEN_ON`, `screenBrightness = 0.01f`, subtle dimmed clock moving slowly to prevent OLED burn-in, double-tap to exit)
  - `MainActivity` (Phone Companion Dashboard)

- [ ] **Step 1: Write failing unit tests in `HyperOsChecklistStateTest.kt`**

```kotlin
class HyperOsChecklistStateTest {
    @Test fun canStartDesktopRequiresOverlayAndExternalDisplayButNotShizukuOrNotifications() {
        assertFalse(HyperOsChecklistState(false, true, true, ShizukuStatus.READY).canStartDesktop)
        assertFalse(HyperOsChecklistState(true, true, false, ShizukuStatus.READY).canStartDesktop)
        assertTrue(HyperOsChecklistState(true, false, true, ShizukuStatus.NOT_INSTALLED).canStartDesktop)
    }

    @Test fun dpiPresetsIncludeDefaultAndSpecValues() {
        assertEquals(listOf(null, 160, 200, 240, 320), HyperOsChecklistState.DPI_PRESETS)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**
  Run: `cd /Users/khanhmy/.gemini/antigravity/scratch/hyperdex && ./gradlew testDebugUnitTest --tests "com.hyperdex.launcher.system.HyperOsChecklistStateTest"`
  Expected: FAIL.

- [ ] **Step 3: Implement `HyperOsPermissionChecker.kt`, `OledBlackoutScreen.kt`, `CompanionDashboard.kt`, and `MainActivity.kt`**
  - `HyperOsPermissionChecker`: provides intent launchers with safe fallbacks for Overlay Settings (`ACTION_MANAGE_OVERLAY_PERMISSION`), HyperOS/MIUI background pop-up permissions (`miui.intent.action.APP_PERM_EDITOR` falling back to `ACTION_APPLICATION_DETAILS_SETTINGS`), Notification Listener Settings (`ACTION_NOTIFICATION_LISTENER_SETTINGS`), and Developer Options (`ACTION_APPLICATION_DEVELOPMENT_SETTINGS`).
  - `OledBlackoutScreen`: fullscreen pure black surface, sets `window.addFlags(FLAG_KEEP_SCREEN_ON)` and `screenBrightness = 0.01f` via `DisposableEffect`, restores brightness & clears flag on exit, exits on double-tap.
  - `CompanionDashboard` & `MainActivity`: External Display status card (resolution, Hz, displayId) + Start/Stop Desktop button + *"Chế độ màn hình đen OLED"* button; HyperOS 3.0.4 permission checklist; Split Workspace Left/Right app selector dialogs; Wallpaper & Dark/Light theme picker; Optional Shizuku card (status, Connect/Grant button, DPI preset chips `Mặc định / 160 / 200 / 240 / 320`, 1-tap *Đặt lại DPI mặc định*, auto-reset DPI toggle).

- [ ] **Step 4: Run full unit test suite and assemble debug APK**
  Run: `cd /Users/khanhmy/.gemini/antigravity/scratch/hyperdex && ./gradlew testDebugUnitTest assembleDebug`
  Expected: All unit tests PASS across all 7 test classes and `app/build/outputs/apk/debug/app-debug.apk` is created cleanly (verify with `ls -lh app/build/outputs/apk/debug/app-debug.apk`).

- [ ] **Step 5: Commit**
  `git add app/src/main app/src/test && git commit -m "feat: add Phone Companion Dashboard, OLED Keep-Awake mode, and verify APK build"`
