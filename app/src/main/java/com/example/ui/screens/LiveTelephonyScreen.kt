package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.NetworkCell
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AdvancedToolsBridge
import com.example.data.AdvancedToolsStatus
import com.example.data.DeviceDiagnostics
import com.example.data.DiagnosticsReportFormatter
import com.example.data.LiveTelephonySnapshot
import com.example.data.SimSlotSummary
import com.example.data.TelephonyLogEvent
import com.example.ui.SystemNavigationHelper
import com.example.ui.components.ActiveSimDiagnosticsCard
import com.example.ui.components.KernelSuNextCard
import com.example.ui.components.ShizukuStatusIndicatorCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveTelephonyScreen(
    diagnostics: DeviceDiagnostics,
    snapshot: LiveTelephonySnapshot?,
    advancedTools: AdvancedToolsStatus,
    isRefreshing: Boolean,
    onResyncStream: () -> Unit,
    onPermissionResult: (Boolean) -> Unit,
    onRefreshAdvancedTools: () -> Unit,
    onGrantShizuku: () -> Unit,
    onRunShizukuCheck: () -> Unit,
    onRunKernelSuNextCheck: () -> Unit,
    onCopyValue: (label: String, value: String) -> Unit,
    onOpenSimStatusSettings: () -> Unit,
    onCopyReport: (String) -> Unit,
    onReportSaved: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var permissionDeniedOnce by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val phoneStateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionDeniedOnce = !granted
        onPermissionResult(granted)
    }

    val saveReportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            val saved = SystemNavigationHelper.writeTextToUri(
                context = context,
                uri = uri,
                content = DiagnosticsReportFormatter.format(diagnostics, snapshot)
            )
            onReportSaved(if (saved) DiagnosticsReportFormatter.suggestedFileName(diagnostics) else null)
        }
    }

    fun downloadReport() {
        val fileName = DiagnosticsReportFormatter.suggestedFileName(diagnostics)
        val report = DiagnosticsReportFormatter.format(diagnostics, snapshot)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            SystemNavigationHelper.saveReportToDownloads(context, fileName, report)
        ) {
            onReportSaved(fileName)
        } else {
            saveReportLauncher.launch(fileName)
        }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onResyncStream,
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxSize()
            .testTag("live_telephony_pull_to_refresh")
    ) {
        if (snapshot == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Connecting to TelephonyManager stream…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@PullToRefreshBox
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                LiveStreamHeaderCard(
                    hasFullPermission = snapshot.hasReadPhoneState,
                    onResyncStream = onResyncStream,
                    onCopyReport = {
                        onCopyReport(DiagnosticsReportFormatter.format(diagnostics, snapshot))
                    },
                    onDownloadReport = ::downloadReport,
                    onShareReport = {
                        SystemNavigationHelper.shareText(
                            context = context,
                            subject = "SIM Diagnostic Report (${diagnostics.model})",
                            text = DiagnosticsReportFormatter.format(diagnostics, snapshot)
                        )
                    }
                )
            }

            item {
                ActiveSimDiagnosticsCard(
                    diagnostics = diagnostics,
                    snapshot = snapshot,
                    onRefresh = onResyncStream,
                    onPermissionResult = onPermissionResult,
                    onCopyValue = onCopyValue,
                    onOpenSimStatusSettings = onOpenSimStatusSettings
                )
            }

            if (!snapshot.hasReadPhoneState) {
                item {
                    PhoneStatePermissionCard(
                        wasDenied = permissionDeniedOnce,
                        onRequestPermission = {
                            phoneStateLauncher.launch(Manifest.permission.READ_PHONE_STATE)
                        }
                    )
                }
            }

            item {
                SignalStrengthGaugeCard(snapshot = snapshot)
            }

            item {
                NetworkStateCard(snapshot = snapshot)
            }

            item {
                OperatorAndSimInfoCard(snapshot = snapshot)
            }

            if (snapshot.simSlots.isNotEmpty()) {
                item {
                    ActiveSubscriptionsCard(slots = snapshot.simSlots)
                }
            }

            item {
                LiveCallbackFeedCard(events = snapshot.recentEvents)
            }

            item {
                ShizukuStatusIndicatorCard(
                    status = advancedTools,
                    onRefreshStatus = onRefreshAdvancedTools,
                    onGrantPermission = onGrantShizuku,
                    onVerifyAccessibility = onRunShizukuCheck,
                    onOpenShizuku = {
                        AdvancedToolsBridge.openPackageOrUrl(
                            context = context,
                            packageName = AdvancedToolsBridge.SHIZUKU_PACKAGE,
                            fallbackUrl = AdvancedToolsBridge.SHIZUKU_INFO_URL
                        )
                    }
                )
            }

            item {
                KernelSuNextCard(
                    status = advancedTools,
                    onRefreshStatus = onRefreshAdvancedTools,
                    onRunKernelSuNextCheck = onRunKernelSuNextCheck,
                    onOpenKernelSuNext = {
                        AdvancedToolsBridge.openPackageOrUrl(
                            context = context,
                            packageName = AdvancedToolsBridge.KERNELSU_NEXT_PACKAGE,
                            fallbackUrl = AdvancedToolsBridge.KERNELSU_NEXT_INFO_URL
                        )
                    }
                )
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun LiveStreamHeaderCard(
    hasFullPermission: Boolean,
    onResyncStream: () -> Unit,
    onCopyReport: () -> Unit,
    onDownloadReport: () -> Unit,
    onShareReport: () -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "live_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .alpha(pulseAlpha)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Column {
                        Text(
                            text = "LIVE TELEPHONY STREAM",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (hasFullPermission) {
                                "Full radio, ServiceState & Dual-SIM active"
                            } else {
                                "Signal & operator callbacks active"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OutlinedButton(
                    onClick = onResyncStream,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("resync_telephony_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Re-sync",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onDownloadReport,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("live_save_report_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Download .txt",
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                OutlinedButton(
                    onClick = onCopyReport,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("live_copy_report_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Copy",
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                FilledTonalIconButton(
                    onClick = onShareReport,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("live_share_report_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share diagnostic report"
                    )
                }
            }
        }
    }
}

@Composable
private fun PhoneStatePermissionCard(
    wasDenied: Boolean,
    onRequestPermission: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Security,
                    contentDescription = "Phone state permission",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Optional: Enable Full Radio & Dual-SIM Slots",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }

            Text(
                text = if (wasDenied) {
                    "Phone state permission was declined. Signal strength and basic SIM info remain live; grant READ_PHONE_STATE in Settings or retry below to inspect ServiceState, 5G/LTE display info, and eSIM/pSIM slots."
                } else {
                    "Grant READ_PHONE_STATE to also stream live ServiceState, exact 5G/LTE network type, and SubscriptionManager physical SIM / eSIM slot details."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )

            Button(
                onClick = onRequestPermission,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("grant_phone_state_button")
            ) {
                Text(
                    text = "Enable Full Radio Info",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SignalStrengthGaugeCard(snapshot: LiveTelephonySnapshot) {
    val activeColor by animateColorAsState(
        targetValue = when {
            snapshot.signalLevel >= 3 -> MaterialTheme.colorScheme.primary
            snapshot.signalLevel >= 1 -> MaterialTheme.colorScheme.tertiary
            else -> MaterialTheme.colorScheme.error
        },
        label = "signal_bar_color"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.NetworkCell,
                    contentDescription = "Signal strength",
                    tint = activeColor,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Real-Time Signal Strength",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = snapshot.primaryDbm?.let { "$it dBm" } ?: snapshot.signalLabel,
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = buildString {
                            append("${snapshot.signalLabel} (${snapshot.signalLevel}/4)")
                            snapshot.primaryAsu?.let { append(" • ASU $it") }
                            append(" • ${snapshot.primaryTechnology}")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                SignalBarsCanvas(
                    level = snapshot.signalLevel,
                    activeColor = activeColor,
                    inactiveColor = trackColor,
                    modifier = Modifier.size(width = 76.dp, height = 52.dp)
                )
            }

            if (snapshot.cellSignalReadings.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = "DETECTED RADIO LAYERS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    snapshot.cellSignalReadings.forEach { reading ->
                        val dbmText = reading.dbm?.let { "$it dBm" } ?: "Lvl ${reading.level}/4"
                        AssistChip(
                            onClick = {},
                            label = {
                                Text(
                                    text = "${reading.technology}: $dbmText",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SignalBarsCanvas(
    level: Int,
    activeColor: Color,
    inactiveColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val barCount = 5
        val spacing = size.width * 0.08f
        val barWidth = (size.width - spacing * (barCount - 1)) / barCount
        val activeBars = when (level.coerceIn(0, 4)) {
            4 -> 5
            3 -> 4
            2 -> 3
            1 -> 2
            else -> 0
        }

        for (index in 0 until barCount) {
            val heightFraction = 0.28f + (index * 0.18f)
            val barHeight = size.height * heightFraction
            val left = index * (barWidth + spacing)
            val top = size.height - barHeight
            val color = if (index < activeBars) activeColor else inactiveColor

            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 3f, barWidth / 3f)
            )
        }
    }
}

@Composable
private fun NetworkStateCard(snapshot: LiveTelephonySnapshot) {
    DiagnosticSectionCard(
        icon = Icons.Rounded.Sensors,
        title = "Live Network State",
        rows = listOf(
            "Service State" to snapshot.serviceStateLabel,
            "Network Type" to snapshot.networkTypeLabel,
            "Data State" to snapshot.dataStateLabel,
            "Data Activity" to snapshot.dataActivityLabel,
            "Roaming" to if (snapshot.isRoaming) "Yes (Roaming)" else "No (Home)",
            "Active Cellular Data" to if (snapshot.isCellularTransportActive) "Yes" else "No (Wi-Fi / Offline)"
        )
    )
}

@Composable
private fun OperatorAndSimInfoCard(snapshot: LiveTelephonySnapshot) {
    DiagnosticSectionCard(
        icon = Icons.Rounded.SimCard,
        title = "SIM & Operator Info",
        rows = listOf(
            "SIM State" to snapshot.simStateLabel,
            "SIM Operator" to snapshot.simOperatorName,
            "SIM MCC-MNC" to snapshot.simOperatorMccMnc,
            "SIM Country" to snapshot.simCountryIso,
            "Registered Network" to snapshot.networkOperatorName,
            "Network MCC-MNC" to snapshot.networkOperatorMccMnc,
            "Network Country" to snapshot.networkCountryIso,
            "Phone Radio Type" to snapshot.phoneTypeLabel,
            "Active Modems" to snapshot.activeModemCount.toString(),
            "eUICC (eSIM)" to if (snapshot.isEsimEnabled) "Supported & Enabled" else "Unavailable / Off"
        )
    )
}

@Composable
private fun ActiveSubscriptionsCard(slots: List<SimSlotSummary>) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CellTower,
                    contentDescription = "Active SIM slots",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Active SIM / eSIM Slots",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            slots.forEach { slot ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Slot ${slot.slotIndex} • ${slot.displayName}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${slot.carrierName} (MCC-MNC: ${slot.mccMnc})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = if (slot.isEmbedded) "eSIM" else "pSIM",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveCallbackFeedCard(events: List<TelephonyLogEvent>) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Recent Telephony Callbacks",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (events.isEmpty()) {
                Text(
                    text = "Listening for TelephonyCallback events…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                events.forEachIndexed { index, event ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = event.timeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = event.source,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = event.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (index < events.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticSectionCard(
    icon: ImageVector,
    title: String,
    rows: List<Pair<String, String>>
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            rows.forEachIndexed { index, (label, value) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = value,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (index < rows.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        }
    }
}
