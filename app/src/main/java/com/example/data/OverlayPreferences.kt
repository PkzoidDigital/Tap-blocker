package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.WindowManager
import com.example.service.TikTokBlockerAccessibilityService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class TargetAppPreset(
    val label: String,
    val packageName: String,
    val shortNote: String
)

data class ZonePreset(
    val id: String,
    val label: String,
    val subtitle: String,
    val xFraction: Float,
    val yFraction: Float,
    val widthFraction: Float,
    val heightFraction: Float
)

data class OverlayConfig(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val isLocked: Boolean,
    val isEnabled: Boolean,
    val targetPackage: String,
    val lockedAlpha: Float,
    val ignoreSystemUi: Boolean,
    val previewInApp: Boolean
)

class OverlayPreferences(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val screenSize: Pair<Int, Int> = queryScreenSize(appContext)
    val density: Float = appContext.resources.displayMetrics.density

    private val _config = MutableStateFlow(readConfig())
    val config: StateFlow<OverlayConfig> = _config.asStateFlow()

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        _config.value = readConfig()
    }

    init {
        if (!prefs.contains(KEY_WIDTH)) {
            val defaults = defaultBounds(screenSize.first, screenSize.second)
            prefs.edit()
                .putInt(KEY_X, defaults.x)
                .putInt(KEY_Y, defaults.y)
                .putInt(KEY_WIDTH, defaults.width)
                .putInt(KEY_HEIGHT, defaults.height)
                .putBoolean(KEY_IS_LOCKED, false)
                .putBoolean(KEY_IS_ENABLED, true)
                .putString(KEY_TARGET_PACKAGE, DEFAULT_TARGET_PACKAGE)
                .putFloat(KEY_LOCKED_ALPHA, DEFAULT_LOCKED_ALPHA)
                .putBoolean(KEY_IGNORE_SYSTEM_UI, true)
                .putBoolean(KEY_PREVIEW_IN_APP, false)
                .apply()
            _config.value = readConfig()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun close() {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    fun readConfig(): OverlayConfig {
        val defaults = defaultBounds(screenSize.first, screenSize.second)
        val rawAlpha = prefs.getFloat(KEY_LOCKED_ALPHA, DEFAULT_LOCKED_ALPHA)
        return OverlayConfig(
            x = prefs.getInt(KEY_X, defaults.x).coerceAtLeast(0),
            y = prefs.getInt(KEY_Y, defaults.y).coerceAtLeast(0),
            width = prefs.getInt(KEY_WIDTH, defaults.width).coerceAtLeast(minOverlaySizePx()),
            height = prefs.getInt(KEY_HEIGHT, defaults.height).coerceAtLeast(minOverlaySizePx()),
            isLocked = prefs.getBoolean(KEY_IS_LOCKED, false),
            isEnabled = prefs.getBoolean(KEY_IS_ENABLED, true),
            targetPackage = prefs.getString(KEY_TARGET_PACKAGE, DEFAULT_TARGET_PACKAGE)
                ?.trim()
                .orEmpty()
                .ifEmpty { DEFAULT_TARGET_PACKAGE },
            // Keep minimum 0.01f (99% transparent) so Android/One UI still dispatches & blocks touches.
            lockedAlpha = rawAlpha.coerceIn(MIN_LOCKED_ALPHA, MAX_LOCKED_ALPHA),
            ignoreSystemUi = prefs.getBoolean(KEY_IGNORE_SYSTEM_UI, true),
            previewInApp = prefs.getBoolean(KEY_PREVIEW_IN_APP, false)
        )
    }

    fun minOverlaySizePx(): Int = (MIN_OVERLAY_SIZE_DP * density).toInt().coerceAtLeast(48)

    fun saveBounds(x: Int, y: Int, width: Int, height: Int) {
        val (sw, sh) = screenSize
        val minSize = minOverlaySizePx()
        val safeW = width.coerceIn(minSize, sw.coerceAtLeast(minSize))
        val safeH = height.coerceIn(minSize, sh.coerceAtLeast(minSize))
        val safeX = x.coerceIn(0, (sw - safeW).coerceAtLeast(0))
        val safeY = y.coerceIn(0, (sh - safeH).coerceAtLeast(0))
        prefs.edit()
            .putInt(KEY_X, safeX)
            .putInt(KEY_Y, safeY)
            .putInt(KEY_WIDTH, safeW)
            .putInt(KEY_HEIGHT, safeH)
            .apply()
    }

    fun setLocked(locked: Boolean) {
        prefs.edit()
            .putBoolean(KEY_IS_LOCKED, locked)
            .apply {
                if (locked) putBoolean(KEY_PREVIEW_IN_APP, false)
            }
            .apply()
    }

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_IS_ENABLED, enabled).apply()
    }

    fun setTargetPackage(packageName: String) {
        val sanitized = packageName.trim().ifEmpty { DEFAULT_TARGET_PACKAGE }
        prefs.edit().putString(KEY_TARGET_PACKAGE, sanitized).apply()
    }

    fun setLockedAlpha(alpha: Float) {
        prefs.edit()
            .putFloat(KEY_LOCKED_ALPHA, alpha.coerceIn(MIN_LOCKED_ALPHA, MAX_LOCKED_ALPHA))
            .apply()
    }

    fun setIgnoreSystemUi(ignore: Boolean) {
        prefs.edit().putBoolean(KEY_IGNORE_SYSTEM_UI, ignore).apply()
    }

    fun setPreviewInApp(preview: Boolean) {
        prefs.edit().putBoolean(KEY_PREVIEW_IN_APP, preview).apply()
    }

    fun applyZonePreset(preset: ZonePreset) {
        val (sw, sh) = screenSize
        val w = (sw * preset.widthFraction).toInt()
        val h = (sh * preset.heightFraction).toInt()
        val x = (sw * preset.xFraction).toInt()
        val y = (sh * preset.yFraction).toInt()
        saveBounds(x, y, w, h)
    }

    fun resetDefaults() {
        val defaults = defaultBounds(screenSize.first, screenSize.second)
        saveBounds(defaults.x, defaults.y, defaults.width, defaults.height)
        setLockedAlpha(DEFAULT_LOCKED_ALPHA)
    }

    fun registerListener(externalListener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(externalListener)
    }

    fun unregisterListener(externalListener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(externalListener)
    }

    data class Bounds(val x: Int, val y: Int, val width: Int, val height: Int)

    private fun defaultBounds(screenW: Int, screenH: Int): Bounds {
        // Default targets the right-edge Favorites/Bookmark button region in TikTok Lite
        val w = (screenW * 0.21f).toInt().coerceAtLeast(minOverlaySizePx())
        val h = (screenH * 0.11f).toInt().coerceAtLeast(minOverlaySizePx())
        val x = (screenW - w - (screenW * 0.01f).toInt()).coerceAtLeast(0)
        val y = (screenH * 0.62f).toInt().coerceIn(0, (screenH - h).coerceAtLeast(0))
        return Bounds(x, y, w, h)
    }

    companion object {
        const val PREFS_NAME = "tapguard_overlay_prefs"
        const val KEY_X = "overlay_x"
        const val KEY_Y = "overlay_y"
        const val KEY_WIDTH = "overlay_width"
        const val KEY_HEIGHT = "overlay_height"
        const val KEY_IS_LOCKED = "is_locked"
        const val KEY_IS_ENABLED = "is_enabled"
        const val KEY_TARGET_PACKAGE = "target_package"
        const val KEY_LOCKED_ALPHA = "locked_alpha"
        const val KEY_IGNORE_SYSTEM_UI = "ignore_system_ui"
        const val KEY_PREVIEW_IN_APP = "preview_in_app"

        const val DEFAULT_TARGET_PACKAGE = "com.zhiliaoapp.musically.go"
        const val DEFAULT_LOCKED_ALPHA = 0.01f
        const val MIN_LOCKED_ALPHA = 0.01f
        const val MAX_LOCKED_ALPHA = 0.25f
        private const val MIN_OVERLAY_SIZE_DP = 48

        val APP_PRESETS = listOf(
            TargetAppPreset("TikTok Lite", "com.zhiliaoapp.musically.go", "Default"),
            TargetAppPreset("TikTok", "com.zhiliaoapp.musically", "Standard"),
            TargetAppPreset("Instagram", "com.instagram.android", "Reels"),
            TargetAppPreset("YouTube", "com.google.android.youtube", "Shorts")
        )

        val ZONE_PRESETS = listOf(
            ZonePreset("favorites", "Favorites", "Right rail · Bookmark icon", 0.78f, 0.62f, 0.21f, 0.11f),
            ZonePreset("like_comment", "Like", "Right rail · Upper icon", 0.78f, 0.44f, 0.21f, 0.11f),
            ZonePreset("share", "Share", "Right rail · Lower icon", 0.78f, 0.74f, 0.21f, 0.11f),
            ZonePreset("bottom_bar", "Bottom Right", "Nav bar · Profile corner", 0.75f, 0.87f, 0.24f, 0.10f)
        )

        fun queryScreenSize(context: Context): Pair<Int, Int> {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bounds = wm.currentWindowMetrics.bounds
                bounds.width() to bounds.height()
            } else {
                val metrics = DisplayMetrics()
                @Suppress("DEPRECATION")
                wm.defaultDisplay.getRealMetrics(metrics)
                metrics.widthPixels to metrics.heightPixels
            }
        }

        fun hasOverlayPermission(context: Context): Boolean =
            Settings.canDrawOverlays(context)

        fun isAccessibilityServiceEnabled(context: Context): Boolean {
            val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE)
                as? android.view.accessibility.AccessibilityManager ?: return false
            val targetServiceName = TikTokBlockerAccessibilityService::class.java.name
            return am.getEnabledAccessibilityServiceList(
                android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK
            ).any { info ->
                val serviceInfo = info.resolveInfo?.serviceInfo ?: return@any false
                serviceInfo.packageName == context.packageName &&
                    serviceInfo.name == targetServiceName
            }
        }

        fun isIgnoringBatteryOptimizations(context: Context): Boolean {
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            return pm.isIgnoringBatteryOptimizations(context.packageName)
        }
    }
}
