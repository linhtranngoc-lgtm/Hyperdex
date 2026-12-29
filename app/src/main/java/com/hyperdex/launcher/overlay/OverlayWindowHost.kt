package com.hyperdex.launcher.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlin.math.roundToInt

private class OverlayLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    override val viewModelStore: ViewModelStore = ViewModelStore()

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private var started = false

    fun start() {
        if (started) return
        started = true
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun destroy() {
        if (!started) return
        started = false
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        viewModelStore.clear()
    }
}

class OverlayWindowHost private constructor(
    private val windowContext: Context,
    private val windowManager: WindowManager,
    val taskbarHeightPx: Int,
    val bottomInsetPx: Int,
    private val onOutsidePopupTouch: () -> Unit
) {
    private val lifecycleOwner = OverlayLifecycleOwner()
    private var taskbarView: ComposeView? = null
    private var popupView: ComposeView? = null
    private var popupParams: WindowManager.LayoutParams? = null
    private var popupAttached = false

    fun attach(
        taskbarContent: @Composable () -> Unit,
        popupContent: @Composable () -> Unit
    ): Boolean {
        return runCatching {
            lifecycleOwner.start()

            val tbView = createComposeView(taskbarContent)
            val tbParams = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                taskbarHeightPx,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                buildFlags(focusable = OverlayFocusPolicy.taskbarFocusable(), watchOutside = false),
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.START
                y = bottomInsetPx
            }
            windowManager.addView(tbView, tbParams)
            taskbarView = tbView

            val pView = createComposeView(popupContent).apply {
                setOnTouchListener { _: View, event: MotionEvent ->
                    if (event.action == MotionEvent.ACTION_OUTSIDE) {
                        onOutsidePopupTouch()
                    }
                    false
                }
            }
            val pParams = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                buildFlags(focusable = false, watchOutside = true),
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.START
                y = taskbarHeightPx + bottomInsetPx
            }
            popupView = pView
            popupParams = pParams
            true
        }.getOrElse {
            detach()
            false
        }
    }

    fun updatePopupVisibility(activePopup: ActiveOverlayPopup) {
        val view = popupView ?: return
        val params = popupParams ?: return
        if (activePopup == ActiveOverlayPopup.NONE) {
            if (popupAttached) {
                runCatching { windowManager.removeViewImmediate(view) }
                popupAttached = false
            }
            return
        }
        params.gravity = OverlayFocusPolicy.popupGravity(activePopup)
        params.flags = buildFlags(
            focusable = OverlayFocusPolicy.popupWindowFocusable(activePopup),
            watchOutside = true
        )
        if (!popupAttached) {
            runCatching {
                windowManager.addView(view, params)
                popupAttached = true
            }
        } else {
            runCatching { windowManager.updateViewLayout(view, params) }
        }
    }

    fun detach() {
        if (popupAttached) {
            popupView?.let { runCatching { windowManager.removeViewImmediate(it) } }
            popupAttached = false
        }
        taskbarView?.let { runCatching { windowManager.removeViewImmediate(it) } }
        taskbarView = null
        popupView = null
        popupParams = null
        runCatching { lifecycleOwner.destroy() }
    }

    private fun createComposeView(content: @Composable () -> Unit): ComposeView {
        return ComposeView(windowContext).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent(content)
        }
    }

    private fun buildFlags(focusable: Boolean, watchOutside: Boolean): Int {
        var flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        if (!focusable) {
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        if (watchOutside) {
            flags = flags or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        }
        return flags
    }

    companion object {
        const val TASKBAR_HEIGHT_DP = 56

        fun createOrNull(
            baseContext: Context,
            display: Display,
            onOutsidePopupTouch: () -> Unit
        ): OverlayWindowHost? = runCatching {
            val displayContext = baseContext.createDisplayContext(display)
            val windowContext = displayContext.createWindowContext(
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                null
            )
            val windowManager = windowContext.getSystemService(WindowManager::class.java)
            val taskbarPx = (TASKBAR_HEIGHT_DP * displayContext.resources.displayMetrics.density).roundToInt()
            val bottomInset = runCatching {
                windowManager.currentWindowMetrics.windowInsets
                    .getInsets(WindowInsets.Type.navigationBars()).bottom
            }.getOrDefault(0)
            OverlayWindowHost(
                windowContext = windowContext,
                windowManager = windowManager,
                taskbarHeightPx = taskbarPx,
                bottomInsetPx = bottomInset,
                onOutsidePopupTouch = onOutsidePopupTouch
            )
        }.getOrNull()
    }
}
