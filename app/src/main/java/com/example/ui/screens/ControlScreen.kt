package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Launch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.OverlayPreferences
import com.example.ui.MainUiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalStatusColors

@Composable
fun ControlScreen(
    state: MainUiState,
    canLaunchTarget: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleLocked: (Boolean) -> Unit,
    onTogglePreview: (Boolean) -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onSelectTargetPackage: (String) -> Unit,
    onLaunchTargetApp: () -> Unit,
    onResetBounds: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalStatusColors.current
    val config = state.config
    var customExpanded by rememberSaveable { mutableStateOf(false) }
    var customPkg by rememberSaveable(config.targetPackage) { mutableStateOf(config.targetPackage) }

    val statusText: String
    val statusColor: Color
    val statusBg: Color
    when {
        !state.permissions.allCoreGranted -> {
            statusText = "Setup needed"
            statusColor = statusColors.warning
            statusBg = statusColors.warningContainer
        }
        !config.isEnabled -> {
            statusText = "Paused"
            statusColor = MaterialTheme.colorScheme.onSurfaceVariant
            statusBg = MaterialTheme.colorScheme.surfaceContainerHigh
        }
        config.isLocked -> {
            statusText = "Locked"
            statusColor = statusColors.success
            statusBg = statusColors.successContainer
        }
        else -> {
            statusText = "Setup"
            statusColor = MaterialTheme.colorScheme.primary
            statusBg = MaterialTheme.colorScheme.primaryContainer
        }
    }

    val heroAccent by animateColorAsState(
        targetValue = when {
            !config.isEnabled -> MaterialTheme.colorScheme.outline
            config.isLocked -> statusColors.success
            else -> MaterialTheme.colorScheme.primary
        },
        animationSpec = spring(),
        label = "hero_accent"
    )
    val heroBg by animateColorAsState(
        targetValue = when {
            !config.isEnabled -> MaterialTheme.colorScheme.surfaceContainerLow
            config.isLocked -> statusColors.successContainer.copy(alpha = 0.65f)
            else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        },
        animationSpec = spring(),
        label = "hero_bg"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Minimal Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = "TapGuard",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = "TapGuard",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Surface(
                        color = statusBg,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(statusColor)
                            )
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelMedium,
                                color = statusColor
                            )
                        }
                    }
                }
            }
            Switch(
                checked = config.isEnabled,
                onCheckedChange = onToggleEnabled,
                modifier = Modifier.testTag("master_enable_switch"),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = statusColors.success
                )
            )
        }

        // Core Setup / Locked Mode Card
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = heroBg),
            border = BorderStroke(1.5.dp, heroAccent.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (config.isLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                        contentDescription = null,
                        tint = heroAccent,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (config.isLocked) "Locked Mode" else "Setup Mode",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (config.isLocked) {
                                "Invisible · no icons · blocks all taps"
                            } else {
                                "Visible red box · drag & resize in target app"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onToggleLocked(!config.isLocked) },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("toggle_lock_mode_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (config.isLocked) {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            contentColor = if (config.isLocked) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                Color.White
                            }
                        )
                    ) {
                        Icon(
                            imageVector = if (config.isLocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (config.isLocked) "Unlock / Reposition" else "Lock Position",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }

                    if (!config.isLocked) {
                        OutlinedButton(
                            onClick = { onTogglePreview(!config.previewInApp) },
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("preview_overlay_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = if (config.previewInApp) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (config.previewInApp) "Hide preview" else "Preview overlay",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (config.previewInApp) "Hide" else "Test")
                        }
                    }
                }
            }
        }

        // Essential Permissions (Compact)
        CompactPermissionRow(
            title = "Appear on top",
            granted = state.permissions.hasOverlayPermission,
            icon = Icons.Outlined.Layers,
            actionLabel = "Grant",
            testTag = "grant_overlay_button",
            onClick = onOpenOverlaySettings
        )

        CompactPermissionRow(
            title = "Accessibility Service",
            granted = state.permissions.isAccessibilityEnabled,
            icon = Icons.Outlined.AccessibilityNew,
            actionLabel = "Enable",
            testTag = "enable_accessibility_button",
            onClick = onOpenAccessibilitySettings
        )

        // Target App Quick Selector
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, statusColors.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Target app",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = config.targetPackage,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (canLaunchTarget) {
                        TextButton(
                            onClick = onLaunchTargetApp,
                            modifier = Modifier.testTag("launch_target_button")
                        ) {
                            Text("Open")
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Launch,
                                contentDescription = "Open target app",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OverlayPreferences.APP_PRESETS.forEach { preset ->
                        val selected = config.targetPackage == preset.packageName
                        FilterChip(
                            selected = selected,
                            onClick = {
                                customExpanded = false
                                onSelectTargetPackage(preset.packageName)
                            },
                            label = { Text(preset.label) },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            modifier = Modifier.testTag("preset_${preset.label.lowercase().replace(" ", "_")}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                    FilterChip(
                        selected = customExpanded || OverlayPreferences.APP_PRESETS.none { it.packageName == config.targetPackage },
                        onClick = { customExpanded = !customExpanded },
                        label = { Text("Custom") },
                        modifier = Modifier.testTag("preset_custom_chip")
                    )
                }

                if (customExpanded) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customPkg,
                            onValueChange = { customPkg = it },
                            label = { Text("Package name") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_package_input"),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        )
                        Button(
                            onClick = {
                                onSelectTargetPackage(customPkg)
                                customExpanded = false
                            },
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("save_custom_package_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Save")
                        }
                    }
                }
            }
        }

        // Compact Footer: Saved Bounds + Battery Shortcut
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${config.x}, ${config.y}  ·  ${config.width}×${config.height} px",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Event-driven · No loops · Ignores SystemUI",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(
                        onClick = onResetBounds,
                        enabled = !config.isLocked,
                        modifier = Modifier.testTag("reset_bounds_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RestartAlt,
                            contentDescription = "Reset box position",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset")
                    }
                    TextButton(
                        onClick = onOpenBatterySettings,
                        modifier = Modifier.testTag("open_app_battery_settings_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BatteryChargingFull,
                            contentDescription = "Battery settings",
                            tint = if (state.permissions.isBatteryUnrestricted) statusColors.success else statusColors.warning,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Battery")
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactPermissionRow(
    title: String,
    granted: Boolean,
    icon: ImageVector,
    actionLabel: String,
    testTag: String,
    onClick: () -> Unit
) {
    val statusColors = LocalStatusColors.current
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (granted) statusColors.success.copy(alpha = 0.35f) else statusColors.warning.copy(alpha = 0.45f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (granted) Icons.Filled.CheckCircle else icon,
                contentDescription = if (granted) "$title ready" else "$title needed",
                tint = if (granted) statusColors.success else statusColors.warning,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (granted) {
                Text(
                    text = "Ready",
                    style = MaterialTheme.typography.labelMedium,
                    color = statusColors.success,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            } else {
                Button(
                    onClick = onClick,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag(testTag),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp)
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}
