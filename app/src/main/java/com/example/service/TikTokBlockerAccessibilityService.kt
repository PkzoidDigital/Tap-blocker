package com.example.service

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import com.example.R
import com.example.data.OverlayConfig
import com.example.data.OverlayPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

/**
 * Strictly event-driven AccessibilityService with zero polling, zero timers, and zero loops.
 *
 * Uses Android's prebuilt window event (TYPE_WINDOW_STATE_CHANGED), preference change listener,
 * and configuration change callback. Caches config & screen bounds in memory for fast touch handling.
 */
class TikTokBlockerAccessibilityService : AccessibilityService() {

    private lateinit var windowManager: WindowManager
    private lateinit var prefs: OverlayPreferences

    private var overlayView: View? = null
    private var overlayRoot: FrameLayout? = null
    private var setupChrome: View? = null
    private var centerInfo: View? = null
    private var txtDimensions: TextView? = null
    private var txtHint: TextView? = null
    private var btnLock: View? = null
    private var txtLockLabel: TextView? = null
    private var handleResize: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var isOverlayAttached = false
    private var currentForegroundPackage: String? = null

    // Cached in memory and updated purely by system/preference callbacks (zero disk reads on touch).
    private var cachedConfig: OverlayConfig? = null
    private var cachedScreenW = 0
    private var cachedScreenH = 0
    private var cachedMinSize = 0
    private var cachedDensity = 1f

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        val config = prefs.readConfig()
        cachedConfig = config
        if (overlayView == null) {
            ensureOverlayAttached()
        }
        applyConfigToView(config, updateLayout = overlayView != null)
        refreshVisibility(config)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        prefs = OverlayPreferences(this)
        updateCachedMetrics()
        cachedConfig = prefs.readConfig()
        prefs.registerListener(prefsListener)
        _isConnected.value = true

        ensureOverlayAttached()
        cachedConfig?.let {
            applyConfigToView(it, updateLayout = true)
            refreshVisibility(it)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateCachedMetrics()
        val config = cachedConfig ?: return
        applyConfigToView(config, updateLayout = isOverlayAttached)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return

        val config = cachedConfig ?: prefs.readConfig().also { cachedConfig = it }
        // Ignore transient Android system overlays (volume bar, notification shade, toasts)
        // so the blocker never flickers off while inside TikTok Lite.
        if (config.ignoreSystemUi && pkg in IGNORED_SYSTEM_PACKAGES) return

        currentForegroundPackage = pkg
        if (!isOverlayAttached && Settings.canDrawOverlays(this)) {
            ensureOverlayAttached()
        }
        refreshVisibility(config)
    }

    override fun onInterrupt() {
        // Event-driven only: no background work to cancel.
    }

    override fun onUnbind(intent: Intent?): Boolean {
        teardown()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        teardown()
        super.onDestroy()
    }

    private fun updateCachedMetrics() {
        val (w, h) = OverlayPreferences.queryScreenSize(this)
        cachedScreenW = w
        cachedScreenH = h
        cachedDensity = resources.displayMetrics.density
        cachedMinSize = prefs.minOverlaySizePx()
    }

    private fun teardown() {
        _isConnected.value = false
        if (::prefs.isInitialized) {
            prefs.unregisterListener(prefsListener)
            prefs.close()
        }
        removeOverlayView()
    }

    @SuppressLint("InflateParams")
    private fun ensureOverlayAttached() {
        if (isOverlayAttached || !Settings.canDrawOverlays(this)) return

        val config = cachedConfig ?: prefs.readConfig().also { cachedConfig = it }
        if (cachedScreenW == 0 || cachedScreenH == 0) updateCachedMetrics()

        val safeW = config.width.coerceIn(cachedMinSize, cachedScreenW.coerceAtLeast(cachedMinSize))
        val safeH = config.height.coerceIn(cachedMinSize, cachedScreenH.coerceAtLeast(cachedMinSize))
        val safeX = config.x.coerceIn(0, (cachedScreenW - safeW).coerceAtLeast(0))
        val safeY = config.y.coerceIn(0, (cachedScreenH - safeH).coerceAtLeast(0))

        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        // Omit FLAG_NOT_TOUCHABLE so the box intercepts and blocks all taps inside its bounds.
        val params = WindowManager.LayoutParams(
            safeW,
            safeH,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = safeX
            y = safeY
        }

        val view = LayoutInflater.from(this).inflate(R.layout.overlay_touch_blocker, null)
        overlayView = view
        overlayRoot = view.findViewById(R.id.overlay_root)
        setupChrome = view.findViewById(R.id.setup_chrome)
        centerInfo = view.findViewById(R.id.center_info)
        txtDimensions = view.findViewById(R.id.txt_overlay_dimensions)
        txtHint = view.findViewById(R.id.txt_overlay_hint)
        btnLock = view.findViewById(R.id.btn_lock_position)
        txtLockLabel = view.findViewById(R.id.txt_lock_label)
        handleResize = view.findViewById(R.id.handle_resize)
        layoutParams = params

        view.visibility = View.GONE
        setupTouchHandlers()
        applyConfigToView(config, updateLayout = false)

        try {
            windowManager.addView(view, params)
            isOverlayAttached = true
        } catch (_: WindowManager.BadTokenException) {
            overlayView = null
            isOverlayAttached = false
        } catch (_: SecurityException) {
            overlayView = null
            isOverlayAttached = false
        }
    }

    private fun removeOverlayView() {
        val view = overlayView ?: return
        if (isOverlayAttached) {
            try {
                windowManager.removeViewImmediate(view)
            } catch (_: IllegalArgumentException) {
                // Already detached by system.
            }
        }
        overlayView = null
        overlayRoot = null
        setupChrome = null
        centerInfo = null
        txtDimensions = null
        txtHint = null
        btnLock = null
        txtLockLabel = null
        handleResize = null
        layoutParams = null
        isOverlayAttached = false
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupTouchHandlers() {
        val root = overlayRoot ?: return
        val resize = handleResize ?: return
        val lockButton = btnLock ?: return

        lockButton.setOnClickListener {
            if (cachedConfig?.isLocked != true) {
                prefs.setLocked(true)
                Toast.makeText(this, getString(R.string.overlay_locked_toast), Toast.LENGTH_SHORT).show()
            }
        }

        var dragStartX = 0
        var dragStartY = 0
        var touchStartRawX = 0f
        var touchStartRawY = 0f

        root.setOnTouchListener { _, event ->
            // LOCKED MODE: completely immovable — consume every touch so taps never reach TikTok Lite.
            if (cachedConfig?.isLocked == true) return@setOnTouchListener true

            val params = layoutParams ?: return@setOnTouchListener true
            val view = overlayView ?: return@setOnTouchListener true

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dragStartX = params.x
                    dragStartY = params.y
                    touchStartRawX = event.rawX
                    touchStartRawY = event.rawY
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchStartRawX).roundToInt()
                    val dy = (event.rawY - touchStartRawY).roundToInt()
                    params.x = (dragStartX + dx).coerceIn(0, (cachedScreenW - params.width).coerceAtLeast(0))
                    params.y = (dragStartY + dy).coerceIn(0, (cachedScreenH - params.height).coerceAtLeast(0))
                    safeUpdateViewLayout(view, params)
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    prefs.saveBounds(params.x, params.y, params.width, params.height)
                    true
                }

                else -> true
            }
        }

        var startWidth = 0
        var startHeight = 0
        var resizeRawX = 0f
        var resizeRawY = 0f

        resize.setOnTouchListener { _, event ->
            if (cachedConfig?.isLocked == true) return@setOnTouchListener true

            val params = layoutParams ?: return@setOnTouchListener true
            val view = overlayView ?: return@setOnTouchListener true

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startWidth = params.width
                    startHeight = params.height
                    resizeRawX = event.rawX
                    resizeRawY = event.rawY
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - resizeRawX).roundToInt()
                    val dy = (event.rawY - resizeRawY).roundToInt()
                    params.width = (startWidth + dx).coerceIn(cachedMinSize, (cachedScreenW - params.x).coerceAtLeast(cachedMinSize))
                    params.height = (startHeight + dy).coerceIn(cachedMinSize, (cachedScreenH - params.y).coerceAtLeast(cachedMinSize))
                    updateSetupLabels(params.width, params.height)
                    safeUpdateViewLayout(view, params)
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    prefs.saveBounds(params.x, params.y, params.width, params.height)
                    true
                }

                else -> true
            }
        }
    }

    private fun applyConfigToView(config: OverlayConfig, updateLayout: Boolean) {
        val root = overlayRoot ?: return
        val chrome = setupChrome ?: return
        val view = overlayView ?: return
        val params = layoutParams ?: return

        val nextW = config.width.coerceIn(cachedMinSize, cachedScreenW.coerceAtLeast(cachedMinSize))
        val nextH = config.height.coerceIn(cachedMinSize, cachedScreenH.coerceAtLeast(cachedMinSize))
        val nextX = config.x.coerceIn(0, (cachedScreenW - nextW).coerceAtLeast(0))
        val nextY = config.y.coerceIn(0, (cachedScreenH - nextH).coerceAtLeast(0))
        val layoutChanged = params.width != nextW || params.height != nextH || params.x != nextX || params.y != nextY

        params.width = nextW
        params.height = nextH
        params.x = nextX
        params.y = nextY

        if (config.isLocked) {
            // Almost zero opacity (0.01f = 99% transparent) with zero icons/borders/handles,
            // while remaining > 0f so Android/One UI still routes and blocks every tap.
            chrome.visibility = View.GONE
            centerInfo?.visibility = View.GONE
            btnLock?.visibility = View.GONE
            handleResize?.visibility = View.GONE
            root.setBackgroundColor(Color.BLACK)
            root.alpha = OverlayPreferences.MIN_LOCKED_ALPHA
            btnLock?.isClickable = false
            handleResize?.isEnabled = false
        } else {
            chrome.visibility = View.VISIBLE
            btnLock?.visibility = View.VISIBLE
            handleResize?.visibility = View.VISIBLE
            root.setBackgroundResource(R.drawable.bg_overlay_setup)
            root.alpha = 1.0f
            btnLock?.isClickable = true
            handleResize?.isEnabled = true
            updateSetupLabels(params.width, params.height)
        }

        if (updateLayout && layoutChanged && isOverlayAttached) {
            safeUpdateViewLayout(view, params)
        }
    }

    private fun updateSetupLabels(widthPx: Int, heightPx: Int) {
        val widthDp = widthPx / cachedDensity
        val heightDp = heightPx / cachedDensity

        txtDimensions?.text = "${widthPx}×${heightPx} px"
        centerInfo?.visibility = if (heightDp >= 104f && widthDp >= 100f) View.VISIBLE else View.GONE
        txtHint?.visibility = if (heightDp >= 132f && widthDp >= 120f) View.VISIBLE else View.GONE
        btnLock?.visibility = if (widthDp >= 78f && heightDp >= 64f) View.VISIBLE else View.GONE
        txtLockLabel?.text = if (widthDp >= 148f) {
            getString(R.string.overlay_lock_position)
        } else {
            getString(R.string.overlay_lock_short)
        }
    }

    private fun refreshVisibility(config: OverlayConfig) {
        val view = overlayView ?: return
        val pkg = currentForegroundPackage

        val shouldShow = when {
            !Settings.canDrawOverlays(this) -> false
            !config.isEnabled -> false
            !config.isLocked && config.previewInApp && (pkg == packageName || pkg == null) -> true
            else -> pkg == config.targetPackage
        }

        val targetVisibility = if (shouldShow) View.VISIBLE else View.GONE
        if (view.visibility != targetVisibility) {
            view.visibility = targetVisibility
        }
    }

    private fun safeUpdateViewLayout(view: View, params: WindowManager.LayoutParams) {
        if (!isOverlayAttached) return
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: IllegalArgumentException) {
            isOverlayAttached = false
        }
    }

    companion object {
        private val IGNORED_SYSTEM_PACKAGES = setOf(
            "com.android.systemui",
            "android"
        )

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()
    }
}
