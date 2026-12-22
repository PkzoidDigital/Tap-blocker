package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.OverlayConfig
import com.example.data.OverlayPreferences
import com.example.service.TikTokBlockerAccessibilityService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class PermissionStatus(
    val hasOverlayPermission: Boolean = false,
    val isAccessibilityEnabled: Boolean = false,
    val isBatteryUnrestricted: Boolean = false
) {
    val allCoreGranted: Boolean
        get() = hasOverlayPermission && isAccessibilityEnabled
}

data class MainUiState(
    val config: OverlayConfig,
    val permissions: PermissionStatus,
    val isServiceConnected: Boolean
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = OverlayPreferences(application)
    private val permissionsFlow = MutableStateFlow(readPermissions())

    val uiState: StateFlow<MainUiState> = combine(
        prefs.config,
        permissionsFlow,
        TikTokBlockerAccessibilityService.isConnected
    ) { config, permissions, connected ->
        MainUiState(
            config = config,
            permissions = permissions,
            isServiceConnected = connected
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState(
            config = prefs.readConfig(),
            permissions = readPermissions(),
            isServiceConnected = TikTokBlockerAccessibilityService.isConnected.value
        )
    )

    override fun onCleared() {
        prefs.close()
        super.onCleared()
    }

    fun refreshStatuses() {
        permissionsFlow.value = readPermissions()
    }

    fun setLocked(locked: Boolean) = prefs.setLocked(locked)

    fun setEnabled(enabled: Boolean) = prefs.setEnabled(enabled)

    fun setTargetPackage(packageName: String) = prefs.setTargetPackage(packageName)

    fun setPreviewInApp(preview: Boolean) = prefs.setPreviewInApp(preview)

    fun resetDefaults() = prefs.resetDefaults()

    fun buildOverlayPermissionIntent(): Intent = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:${getApplication<Application>().packageName}")
    )

    fun buildAccessibilitySettingsIntent(): Intent =
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)

    fun buildAppDetailsIntent(): Intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:${getApplication<Application>().packageName}")
    )

    fun buildLaunchTargetAppIntent(packageName: String): Intent? =
        getApplication<Application>().packageManager.getLaunchIntentForPackage(packageName)

    private fun readPermissions(): PermissionStatus {
        val ctx = getApplication<Application>()
        return PermissionStatus(
            hasOverlayPermission = OverlayPreferences.hasOverlayPermission(ctx),
            isAccessibilityEnabled = OverlayPreferences.isAccessibilityServiceEnabled(ctx),
            isBatteryUnrestricted = OverlayPreferences.isIgnoringBatteryOptimizations(ctx)
        )
    }
}
