package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AdvancedToolsStatus
import com.example.data.ShizukuConnectionState

@Composable
fun ShizukuStatusIndicatorCard(
    status: AdvancedToolsStatus,
    onRefreshStatus: () -> Unit,
    onGrantPermission: () -> Unit,
    onVerifyAccessibility: () -> Unit,
    onOpenShizuku: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state = status.shizukuConnectionState
    val statusBadgeText = when (state) {
        ShizukuConnectionState.CONNECTED_AUTHORIZED -> "Connected & Ready"
        ShizukuConnectionState.CONNECTED_NEEDS_PERMISSION -> "Permission Needed"
        ShizukuConnectionState.INSTALLED_NOT_RUNNING -> "Service Stopped"
        ShizukuConnectionState.NOT_INSTALLED -> "Not Installed"
    }
    val statusDescription = when (state) {
        ShizukuConnectionState.CONNECTED_AUTHORIZED ->
            "Shizuku binder is reachable (API v${status.shizukuApiVersion ?: "?"}, UID ${status.shizukuUid ?: "?"}) and authorized for private installation & read-only CSC diagnostics."
        ShizukuConnectionState.CONNECTED_NEEDS_PERMISSION ->
            "Shizuku service is running, but this app needs Shizuku permission before reading elevated carrier/CSC telemetry."
        ShizukuConnectionState.INSTALLED_NOT_RUNNING ->
            "Shizuku app is installed, but its background binder service is stopped. Start Shizuku via Wireless Debugging or ADB on your device."
        ShizukuConnectionState.NOT_INSTALLED ->
            "Optional for private installations & elevated non-root diagnostics. Install and start Shizuku if you prefer Shizuku-based setup."
    }

    val indicatorColor by animateColorAsState(
        targetValue = when (state) {
            ShizukuConnectionState.CONNECTED_AUTHORIZED -> MaterialTheme.colorScheme.primary
            ShizukuConnectionState.CONNECTED_NEEDS_PERMISSION -> MaterialTheme.colorScheme.tertiary
            ShizukuConnectionState.INSTALLED_NOT_RUNNING,
            ShizukuConnectionState.NOT_INSTALLED -> MaterialTheme.colorScheme.error
        },
        label = "shizuku_indicator_color"
    )
    val badgeBgColor by animateColorAsState(
        targetValue = when (state) {
            ShizukuConnectionState.CONNECTED_AUTHORIZED -> MaterialTheme.colorScheme.primaryContainer
            ShizukuConnectionState.CONNECTED_NEEDS_PERMISSION -> MaterialTheme.colorScheme.tertiaryContainer
            ShizukuConnectionState.INSTALLED_NOT_RUNNING,
            ShizukuConnectionState.NOT_INSTALLED -> MaterialTheme.colorScheme.surfaceVariant
        },
        label = "shizuku_badge_bg"
    )

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("shizuku_status_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AdminPanelSettings,
                        contentDescription = "Shizuku service status",
                        tint = indicatorColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "Shizuku Option (Non-Root)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Optional Wireless ADB / private install mode",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(50.dp),
                        color = badgeBgColor,
                        modifier = Modifier.testTag("shizuku_connection_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(indicatorColor)
                            )
                            Text(
                                text = statusBadgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    IconButton(
                        onClick = onRefreshStatus,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("shizuku_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh Shizuku status",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Text(
                text = statusDescription,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (state) {
                    ShizukuConnectionState.CONNECTED_AUTHORIZED -> {
                        Button(
                            onClick = onVerifyAccessibility,
                            enabled = !status.isRunningShizukuCheck,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("shizuku_verify_service_button")
                        ) {
                            if (status.isRunningShizukuCheck) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Verify & Read CSC", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }

                    ShizukuConnectionState.CONNECTED_NEEDS_PERMISSION -> {
                        Button(
                            onClick = onGrantPermission,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("shizuku_grant_permission_button")
                        ) {
                            Text("Grant Shizuku Permission", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    ShizukuConnectionState.INSTALLED_NOT_RUNNING,
                    ShizukuConnectionState.NOT_INSTALLED -> {
                        OutlinedButton(
                            onClick = onRefreshStatus,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("shizuku_recheck_button")
                        ) {
                            Text("Re-check Service", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                OutlinedButton(
                    onClick = onOpenShizuku,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("open_shizuku_button")
                ) {
                    Text(
                        text = if (status.shizukuInstalled) "Open Shizuku" else "Get Shizuku",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            status.shizukuError?.let { err ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = "Shizuku warning",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            status.shizukuOutput?.let { output ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = output,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}
