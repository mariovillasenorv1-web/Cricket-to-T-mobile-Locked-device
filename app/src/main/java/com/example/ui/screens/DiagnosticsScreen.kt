package com.example.ui.screens

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CarrierReadiness
import com.example.data.ChecklistItem
import com.example.data.CricketS25FeSpecs
import com.example.data.DeviceDiagnostics
import com.example.data.DiagnosticsReportFormatter
import com.example.data.LiveTelephonySnapshot
import com.example.data.SupportedSamsungFamily
import com.example.data.ZipBundleExporter
import com.example.ui.AppTab
import com.example.ui.SetupUiState
import com.example.ui.SystemNavigationHelper
import com.example.ui.components.ActiveSimDiagnosticsCard
import com.example.ui.components.KernelSuNextCard
import com.example.ui.components.ShizukuStatusIndicatorCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticsScreen(
    uiState: SetupUiState,
    liveSnapshot: LiveTelephonySnapshot?,
    onRefresh: () -> Unit,
    onToggleChecklist: (String) -> Unit,
    onSelectDeviceFamily: (SupportedSamsungFamily) -> Unit,
    onNavigateToTab: (AppTab) -> Unit,
    onOpenWirelessSettings: () -> Unit,
    onOpenSimStatusSettings: () -> Unit,
    onPermissionResult: (Boolean) -> Unit,
    onRefreshAdvancedTools: () -> Unit,
    onGrantShizuku: () -> Unit,
    onVerifyShizuku: () -> Unit,
    onOpenShizuku: () -> Unit,
    onRunKernelSuNext: () -> Unit,
    onOpenKernelSuNext: () -> Unit,
    onCopyValue: (label: String, value: String) -> Unit,
    onCopyReport: (String) -> Unit,
    onReportSaved: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val diagnostics = uiState.diagnostics
    val context = LocalContext.current

    val saveReportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            val saved = SystemNavigationHelper.writeTextToUri(
                context = context,
                uri = uri,
                content = DiagnosticsReportFormatter.format(diagnostics, liveSnapshot)
            )
            onReportSaved(if (saved) DiagnosticsReportFormatter.suggestedFileName(diagnostics) else null)
        }
    }

    val createZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            val fileName = ZipBundleExporter.suggestedZipFileName(diagnostics)
            val saved = ZipBundleExporter.writeBundleToUri(context, uri, diagnostics, liveSnapshot)
            onReportSaved(if (saved) fileName else null)
        }
    }

    fun downloadReport() {
        val fileName = DiagnosticsReportFormatter.suggestedFileName(diagnostics)
        val report = DiagnosticsReportFormatter.format(diagnostics, liveSnapshot)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            SystemNavigationHelper.saveReportToDownloads(context, fileName, report)
        ) {
            onReportSaved(fileName)
        } else {
            saveReportLauncher.launch(fileName)
        }
    }

    fun downloadZipBundle() {
        val fileName = ZipBundleExporter.suggestedZipFileName(diagnostics)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            ZipBundleExporter.saveBundleToDownloads(context, fileName, diagnostics, liveSnapshot)
        ) {
            onReportSaved(fileName)
        } else {
            createZipLauncher.launch(fileName)
        }
    }

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxSize()
            .testTag("diagnostics_pull_to_refresh")
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                ScopeTransparencyBanner()
            }

            item {
                HeroTelemetryCard(
                    diagnostics = diagnostics,
                    isRefreshing = uiState.isRefreshing,
                    lastRefreshedEpochMs = uiState.lastRefreshedEpochMs,
                    onRefresh = onRefresh
                )
            }

            item {
                ActiveSimDiagnosticsCard(
                    diagnostics = diagnostics,
                    snapshot = liveSnapshot,
                    onRefresh = onRefresh,
                    onPermissionResult = onPermissionResult,
                    onCopyValue = onCopyValue,
                    onOpenSimStatusSettings = onOpenSimStatusSettings
                )
            }

            item {
                ReadinessStatusCard(
                    diagnostics = diagnostics,
                    onOpenUnlockGuide = { onNavigateToTab(AppTab.UNLOCK_AND_ESIM) },
                    onOpenApnSetup = { onNavigateToTab(AppTab.CRICKET_APN) },
                    onOpenWirelessSettings = onOpenWirelessSettings
                )
            }

            item {
                ShizukuStatusIndicatorCard(
                    status = uiState.advancedTools,
                    onRefreshStatus = onRefreshAdvancedTools,
                    onGrantPermission = onGrantShizuku,
                    onVerifyAccessibility = onVerifyShizuku,
                    onOpenShizuku = onOpenShizuku
                )
            }

            item {
                KernelSuNextCard(
                    status = uiState.advancedTools,
                    onRefreshStatus = onRefreshAdvancedTools,
                    onRunKernelSuNextCheck = onRunKernelSuNext,
                    onOpenKernelSuNext = onOpenKernelSuNext
                )
            }

            item {
                ExportDiagnosticsCard(
                    onCopyReport = {
                        onCopyReport(DiagnosticsReportFormatter.format(diagnostics, liveSnapshot))
                    },
                    onDownloadReport = ::downloadReport,
                    onDownloadZip = ::downloadZipBundle,
                    onOpenAiCoach = { onNavigateToTab(AppTab.AI_AND_CLOUD) },
                    onShareReport = {
                        SystemNavigationHelper.shareText(
                            context = context,
                            subject = "SIM Diagnostic Report (${diagnostics.model})",
                            text = DiagnosticsReportFormatter.format(diagnostics, liveSnapshot)
                        )
                    }
                )
            }

            item {
                ChecklistHeaderCard(
                    completedCount = uiState.completedStepsCount,
                    totalCount = uiState.totalStepsCount,
                    progress = uiState.progressFraction
                )
            }

            items(uiState.checklist, key = { it.id }) { item ->
                ChecklistRowCard(
                    item = item,
                    onClick = { onToggleChecklist(item.id) }
                )
            }

            item {
                SamsungCompatibilityCard(
                    diagnostics = diagnostics,
                    selectedFamily = uiState.selectedDeviceFamily,
                    onSelectFamily = onSelectDeviceFamily
                )
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ScopeTransparencyBanner() {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = "Setup notice",
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(22.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.notice_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Text(
                    text = stringResource(R.string.notice_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.9f)
                )
            }
        }
    }
}

@Composable
private fun HeroTelemetryCard(
    diagnostics: DeviceDiagnostics,
    isRefreshing: Boolean,
    lastRefreshedEpochMs: Long,
    onRefresh: () -> Unit
) {
    val formattedTime = remember(lastRefreshedEpochMs) {
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(lastRefreshedEpochMs))
    }
    val headerBrush = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.secondary,
            MaterialTheme.colorScheme.secondary.copy(alpha = 0.85f),
            MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)
        )
    )

    Card(
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBrush)
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50.dp),
                            color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = if (diagnostics.isSupportedTargetDevice) {
                                    "MATCHED: ${diagnostics.matchedFamily?.shortLabel} (${diagnostics.model})"
                                } else {
                                    "COMPATIBLE: ${CricketS25FeSpecs.TARGET_MODEL}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }

                        OutlinedButton(
                            onClick = onRefresh,
                            enabled = !isRefreshing,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.onSecondary,
                                disabledContentColor = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.7f)
                            ),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.4f)
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("refresh_telemetry_button")
                        ) {
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isRefreshing) "Refreshing" else "Refresh",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneAndroid,
                            contentDescription = "Detected device",
                            tint = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.size(28.dp)
                        )
                        Column {
                            Text(
                                text = "${diagnostics.manufacturer.replaceFirstChar { it.uppercase() }} ${diagnostics.model}",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSecondary
                            )
                            Text(
                                text = "Android ${diagnostics.androidVersion} (API ${diagnostics.sdkInt}) • Device: ${diagnostics.deviceCodeName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.8f)
                            )
                            Text(
                                text = "Last checked $formattedTime • Pull down or tap Refresh",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.72f)
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TelemetryTile(
                        icon = Icons.Rounded.SimCard,
                        label = "SIM STATE",
                        value = diagnostics.simStateLabel,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryTile(
                        icon = Icons.Rounded.CellTower,
                        label = "SIM CARRIER",
                        value = if (diagnostics.simOperatorCode == "—") {
                            diagnostics.simOperatorName
                        } else {
                            "${diagnostics.simOperatorName} (${diagnostics.simOperatorCode})"
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TelemetryTile(
                        icon = Icons.Rounded.Verified,
                        label = "eSIM (eUICC)",
                        value = if (diagnostics.isEsimSupported) "Enabled (${diagnostics.modemCount} modem)" else "Not active / Unavailable",
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryTile(
                        icon = Icons.Rounded.NetworkCheck,
                        label = "DATA LINK",
                        value = if (diagnostics.hasValidatedInternet) {
                            "${diagnostics.activeTransport} (Online)"
                        } else {
                            diagnostics.activeTransport
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun TelemetryTile(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ExportDiagnosticsCard(
    onCopyReport: () -> Unit,
    onDownloadReport: () -> Unit,
    onDownloadZip: () -> Unit,
    onOpenAiCoach: () -> Unit,
    onShareReport: () -> Unit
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
            Text(
                text = "Export Diagnostic Report & Setup Bundle",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Download a .txt report or complete .zip setup bundle (diagnostics + Cricket APN JSON + unlock guide) to Downloads, or ask Gemini AI for live help.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onDownloadReport,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("export_save_txt_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Download .txt",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                OutlinedButton(
                    onClick = onCopyReport,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("export_copy_diagnostics_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Copy",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                FilledTonalIconButton(
                    onClick = onShareReport,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("export_share_diagnostics_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share diagnostic report"
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onDownloadZip,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("export_download_zip_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderZip,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Download .zip",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                OutlinedButton(
                    onClick = onOpenAiCoach,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("export_open_ai_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "AI & Cloud",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun ReadinessStatusCard(
    diagnostics: DeviceDiagnostics,
    onOpenUnlockGuide: () -> Unit,
    onOpenApnSetup: () -> Unit,
    onOpenWirelessSettings: () -> Unit
) {
    val isLockedOrWarning = diagnostics.readiness == CarrierReadiness.SIM_NETWORK_LOCKED ||
        diagnostics.readiness == CarrierReadiness.SIM_NEEDS_ATTENTION
    val isCricketReady = diagnostics.readiness == CarrierReadiness.CRICKET_OR_ATT_ACTIVE

    val containerColor = when {
        isLockedOrWarning -> MaterialTheme.colorScheme.errorContainer
        isCricketReady -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val contentColor = when {
        isLockedOrWarning -> MaterialTheme.colorScheme.onErrorContainer
        isCricketReady -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val statusIcon = when {
        diagnostics.readiness == CarrierReadiness.SIM_NETWORK_LOCKED -> Icons.Rounded.Lock
        isLockedOrWarning -> Icons.Rounded.WarningAmber
        isCricketReady -> Icons.Rounded.CheckCircle
        else -> Icons.Rounded.SimCard
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = statusIcon,
                    contentDescription = "Carrier readiness",
                    tint = contentColor,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "Live Carrier Readiness",
                    style = MaterialTheme.typography.titleMedium,
                    color = contentColor
                )
            }

            Text(
                text = diagnostics.readinessSummary,
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = if (isCricketReady) onOpenApnSetup else onOpenUnlockGuide,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("readiness_primary_action")
                ) {
                    Text(
                        text = if (isCricketReady) "Configure APN" else "T-Mobile Unlock Steps",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                OutlinedButton(
                    onClick = onOpenWirelessSettings,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("readiness_settings_button")
                ) {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun ChecklistHeaderCard(
    completedCount: Int,
    totalCount: Int,
    progress: Float
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Samsung Migration Checklist",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "$completedCount / $totalCount",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

@Composable
private fun ChecklistRowCard(
    item: ChecklistItem,
    onClick: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (item.isCompleted) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (item.isCompleted) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("checklist_item_${item.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (item.isCompleted) {
                    Icons.Rounded.CheckCircle
                } else {
                    Icons.Rounded.RadioButtonUnchecked
                },
                contentDescription = if (item.isCompleted) "Completed" else "Incomplete",
                tint = if (item.isCompleted) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(22.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SamsungCompatibilityCard(
    diagnostics: DeviceDiagnostics,
    selectedFamily: SupportedSamsungFamily,
    onSelectFamily: (SupportedSamsungFamily) -> Unit
) {
    val activeProfile = CricketS25FeSpecs.profileFor(selectedFamily)

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("samsung_compatibility_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Supported Galaxy Radio Profiles",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SupportedSamsungFamily.entries.forEach { family ->
                    val isMatched = diagnostics.matchedFamily == family
                    FilterChip(
                        selected = selectedFamily == family,
                        onClick = { onSelectFamily(family) },
                        label = {
                            Text(
                                text = if (isMatched) "${family.shortLabel} (Detected)" else family.shortLabel,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("device_chip_${family.name.lowercase()}")
                    )
                }
            }

            Text(
                text = "${activeProfile.family.displayTitle} (${activeProfile.family.primaryBadge})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "${activeProfile.oneUiUnlockNote}\n${activeProfile.simHardwareNote}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (diagnostics.isInternationalVariant) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "International variant (${diagnostics.model}) detected: verify your IMEI on Cricket's BYOD checker to confirm AT&T/Cricket VoLTE whitelist support.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "SUPPORTED MODEL VARIANTS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                activeProfile.modelCodes.forEach { code ->
                    AssistChip(
                        onClick = {},
                        label = { Text(text = code, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            Text(
                text = "SUPPORTED CRICKET / AT&T LTE BANDS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                activeProfile.supportedLteBands.forEach { band ->
                    AssistChip(
                        onClick = {},
                        label = {
                            Text(text = band, style = MaterialTheme.typography.labelMedium)
                        }
                    )
                }
            }

            Text(
                text = "SUPPORTED CRICKET / AT&T 5G NR BANDS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                activeProfile.supported5gBands.forEach { band ->
                    AssistChip(
                        onClick = {},
                        label = {
                            Text(text = band, style = MaterialTheme.typography.labelMedium)
                        }
                    )
                }
            }
        }
    }
}
