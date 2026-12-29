package com.tapoff.app

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.service.quicksettings.TileService
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.Toast
import java.lang.ref.WeakReference
import java.util.concurrent.CopyOnWriteArraySet
import kotlin.math.roundToInt

class PowerAccessibilityService : AccessibilityService() {

    enum class PowerMenuResult {
        SUCCESS,
        SERVICE_DISABLED,
        ACTION_FAILED
    }

    fun interface StateListener {
        fun onServiceStateChanged(isRunning: Boolean, isOverlayVisible: Boolean, overlayError: String?)
    }

    private var windowManager: WindowManager? = null
    private var floatingButton: ImageButton? = null
    private var overlayParams: WindowManager.LayoutParams? = null
    private lateinit var prefs: TapOffPreferences

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs = TapOffPreferences(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        instanceRef = WeakReference(this)
        lastOverlayError = null

        if (prefs.isFloatingButtonEnabled()) {
            showFloatingButtonInternal()
        }

        requestTileUpdate()
        notifyStateChanged()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // TapOff does not inspect or process any accessibility events.
    }

    override fun onInterrupt() {
        removeFloatingButtonInternal()
        notifyStateChanged()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        repositionFloatingButtonForBounds()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        removeFloatingButtonInternal()
        instanceRef = null
        requestTileUpdate()
        notifyStateChanged()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        removeFloatingButtonInternal()
        instanceRef = null
        requestTileUpdate()
        notifyStateChanged()
        super.onDestroy()
    }

    private fun performPowerDialog(): Boolean {
        return try {
            performGlobalAction(GLOBAL_ACTION_POWER_DIALOG)
        } catch (_: Exception) {
            false
        }
    }

    private fun setFloatingVisible(visible: Boolean) {
        prefs.setFloatingButtonEnabled(visible)
        if (visible) {
            showFloatingButtonInternal()
        } else {
            lastOverlayError = null
            removeFloatingButtonInternal()
        }
        notifyStateChanged()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showFloatingButtonInternal() {
        if (floatingButton != null) {
            return
        }
        val wm = windowManager ?: (getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
        if (wm == null) {
            lastOverlayError = "WindowManager unavailable"
            return
        }
        windowManager = wm

        val density = resources.displayMetrics.density
        val buttonSizePx = (BUTTON_SIZE_DP * density).roundToInt()
        val marginPx = (INITIAL_MARGIN_DP * density).roundToInt()
        val iconPaddingPx = (ICON_PADDING_DP * density).roundToInt()
        val elevationPx = 6f * density

        val (screenWidth, screenHeight, topInset) = getScreenBounds()
        val initialPos = if (prefs.hasSavedPosition()) {
            val fraction = prefs.getPositionFraction()
            OverlayPositionHelper.fromFraction(
                fraction.xFraction,
                fraction.yFraction,
                screenWidth,
                screenHeight,
                buttonSizePx
            )
        } else {
            OverlayPositionHelper.defaultTopRightPosition(
                screenWidth = screenWidth,
                screenHeight = screenHeight,
                buttonSize = buttonSizePx,
                margin = marginPx,
                topInset = topInset
            )
        }

        val params = WindowManager.LayoutParams(
            buttonSizePx,
            buttonSizePx,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = initialPos.x
            y = initialPos.y
        }

        val button = ImageButton(this).apply {
            setImageResource(R.drawable.ic_power_white)
            setBackgroundResource(R.drawable.bg_floating_power_button)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(iconPaddingPx, iconPaddingPx, iconPaddingPx, iconPaddingPx)
            elevation = elevationPx
            contentDescription = getString(R.string.floating_button_content_desc)
        }

        val dragDetector = DragTouchDetector(ViewConfiguration.get(this).scaledTouchSlop.toFloat())
        button.setOnTouchListener { view, event ->
            val currentParams = overlayParams ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dragDetector.onDown(event.rawX, event.rawY, currentParams.x, currentParams.y)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val moved = dragDetector.onMove(event.rawX, event.rawY)
                    if (moved != null) {
                        val (w, h, _) = getScreenBounds()
                        val clamped = OverlayPositionHelper.clamp(moved.x, moved.y, w, h, buttonSizePx)
                        currentParams.x = clamped.x
                        currentParams.y = clamped.y
                        try {
                            wm.updateViewLayout(view, currentParams)
                        } catch (_: Exception) {
                            // Ignore transient layout update errors during rotation/teardown
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (dragDetector.onUp()) {
                        view.performClick()
                        if (!performPowerDialog()) {
                            Toast.makeText(
                                this@PowerAccessibilityService,
                                R.string.power_menu_failed_msg,
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    } else {
                        val (w, h, _) = getScreenBounds()
                        val fraction = OverlayPositionHelper.toFraction(
                            currentParams.x,
                            currentParams.y,
                            w,
                            h,
                            buttonSizePx
                        )
                        prefs.savePositionFraction(fraction)
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    dragDetector.onCancel()
                    true
                }
                else -> false
            }
        }

        try {
            wm.addView(button, params)
            floatingButton = button
            overlayParams = params
            lastOverlayError = null
        } catch (e: Exception) {
            floatingButton = null
            overlayParams = null
            lastOverlayError = e.localizedMessage ?: e.javaClass.simpleName
        }
    }

    private fun repositionFloatingButtonForBounds() {
        val button = floatingButton ?: return
        val params = overlayParams ?: return
        val wm = windowManager ?: return

        val buttonSizePx = params.width
        val (screenWidth, screenHeight, topInset) = getScreenBounds()
        val updatedPos = if (prefs.hasSavedPosition()) {
            val fraction = prefs.getPositionFraction()
            OverlayPositionHelper.fromFraction(
                fraction.xFraction,
                fraction.yFraction,
                screenWidth,
                screenHeight,
                buttonSizePx
            )
        } else {
            val marginPx = (INITIAL_MARGIN_DP * resources.displayMetrics.density).roundToInt()
            OverlayPositionHelper.defaultTopRightPosition(
                screenWidth = screenWidth,
                screenHeight = screenHeight,
                buttonSize = buttonSizePx,
                margin = marginPx,
                topInset = topInset
            )
        }

        params.x = updatedPos.x
        params.y = updatedPos.y
        try {
            wm.updateViewLayout(button, params)
        } catch (_: Exception) {
            // If update fails (e.g., token invalidated), recreate cleanly
            removeFloatingButtonInternal()
            if (prefs.isFloatingButtonEnabled()) {
                showFloatingButtonInternal()
            }
        }
    }

    private fun removeFloatingButtonInternal() {
        val button = floatingButton ?: return
        floatingButton = null
        overlayParams = null
        try {
            windowManager?.removeViewImmediate(button)
        } catch (_: Exception) {
            try {
                windowManager?.removeView(button)
            } catch (_: Exception) {
                // View already detached
            }
        }
    }

    private fun getScreenBounds(): Triple<Int, Int, Int> {
        val wm = windowManager ?: (getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
        if (wm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = wm.currentWindowMetrics
            val bounds = metrics.bounds
            val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
                WindowInsets.Type.statusBars() or WindowInsets.Type.displayCutout()
            )
            return Triple(bounds.width(), bounds.height(), insets.top)
        }

        @Suppress("DEPRECATION")
        val displayMetrics = DisplayMetrics().also { dm ->
            wm?.defaultDisplay?.getRealMetrics(dm)
        }
        val statusBarResId = resources.getIdentifier("status_bar_height", "dimen", "android")
        val topInset = if (statusBarResId > 0) {
            resources.getDimensionPixelSize(statusBarResId)
        } else {
            (24 * resources.displayMetrics.density).roundToInt()
        }
        val width = if (displayMetrics.widthPixels > 0) displayMetrics.widthPixels else resources.displayMetrics.widthPixels
        val height = if (displayMetrics.heightPixels > 0) displayMetrics.heightPixels else resources.displayMetrics.heightPixels
        return Triple(width, height, topInset)
    }

    private fun requestTileUpdate() {
        try {
            TileService.requestListeningState(
                this,
                ComponentName(this, PowerTileService::class.java)
            )
        } catch (_: Exception) {
            // Ignore on devices where tile listening state cannot be requested
        }
    }

    companion object {
        private const val BUTTON_SIZE_DP = 52
        private const val INITIAL_MARGIN_DP = 16
        private const val ICON_PADDING_DP = 13

        @Volatile
        private var instanceRef: WeakReference<PowerAccessibilityService>? = null

        @Volatile
        var lastOverlayError: String? = null
            private set

        private val listeners = CopyOnWriteArraySet<StateListener>()

        val isRunning: Boolean
            get() = instanceRef?.get() != null

        val isOverlayVisible: Boolean
            get() = instanceRef?.get()?.floatingButton != null

        fun triggerPowerMenu(context: Context): PowerMenuResult {
            val service = instanceRef?.get()
            if (service == null) {
                return PowerMenuResult.SERVICE_DISABLED
            }
            return if (service.performPowerDialog()) {
                PowerMenuResult.SUCCESS
            } else {
                PowerMenuResult.ACTION_FAILED
            }
        }

        fun setFloatingButtonVisible(visible: Boolean): Boolean {
            val service = instanceRef?.get() ?: return false
            service.setFloatingVisible(visible)
            return true
        }

        fun addStateListener(listener: StateListener) {
            listeners.add(listener)
        }

        fun removeStateListener(listener: StateListener) {
            listeners.remove(listener)
        }

        private fun notifyStateChanged() {
            val running = isRunning
            val overlay = isOverlayVisible
            val error = lastOverlayError
            for (listener in listeners) {
                listener.onServiceStateChanged(running, overlay, error)
            }
        }
    }
}
