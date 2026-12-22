package com.example.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.screens.ControlScreen
import kotlinx.coroutines.launch

@Composable
fun TapGuardApp(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun showMessage(msg: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    fun safeStartActivity(intent: Intent, fallbackMessage: String) {
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            showMessage(fallbackMessage)
        }
    }

    fun handleTogglePreview(enable: Boolean) {
        if (!enable) {
            viewModel.setPreviewInApp(false)
            return
        }
        when {
            !state.permissions.hasOverlayPermission ->
                showMessage(context.getString(R.string.overlay_permission_missing))
            !state.permissions.isAccessibilityEnabled ->
                showMessage(context.getString(R.string.accessibility_service_missing))
            else -> {
                viewModel.setLocked(false)
                viewModel.setPreviewInApp(true)
            }
        }
    }

    val targetLaunchIntent = remember(state.config.targetPackage) {
        viewModel.buildLaunchTargetAppIntent(state.config.targetPackage)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            ControlScreen(
                state = state,
                canLaunchTarget = targetLaunchIntent != null,
                onToggleEnabled = viewModel::setEnabled,
                onToggleLocked = viewModel::setLocked,
                onTogglePreview = ::handleTogglePreview,
                onOpenOverlaySettings = {
                    safeStartActivity(
                        viewModel.buildOverlayPermissionIntent(),
                        "Could not open Appear on top settings"
                    )
                },
                onOpenAccessibilitySettings = {
                    safeStartActivity(
                        viewModel.buildAccessibilitySettingsIntent(),
                        "Could not open Accessibility settings"
                    )
                },
                onOpenBatterySettings = {
                    safeStartActivity(
                        viewModel.buildAppDetailsIntent(),
                        "Could not open app battery settings"
                    )
                },
                onSelectTargetPackage = { pkg ->
                    viewModel.setTargetPackage(pkg)
                    showMessage("Target: ${pkg.trim()}")
                },
                onLaunchTargetApp = {
                    targetLaunchIntent?.let {
                        safeStartActivity(it, "Target app could not be opened")
                    }
                },
                onResetBounds = {
                    viewModel.resetDefaults()
                    showMessage("Box position reset")
                },
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
            )
        }
    }
}
