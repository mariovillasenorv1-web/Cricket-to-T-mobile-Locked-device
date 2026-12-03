package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SimCardDownload
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CarrierReadiness
import com.example.data.CricketS25FeSpecs
import com.example.data.DeviceDiagnostics
import com.example.data.GuideStep
import com.example.data.LiveTelephonySnapshot
import com.example.data.SimIccidFormatter
import com.example.data.SupportedSamsungFamily
import com.example.data.TelephonyLogEvent

@Composable
fun UnlockGuideScreen(
    diagnostics: DeviceDiagnostics,
    liveSnapshot: LiveTelephonySnapshot?,
    selectedDeviceFamily: SupportedSamsungFamily,
    completedUnlockSteps: Set<Int>,
    completedEsimSteps: Set<Int>,
    isRefreshing: Boolean,
    onToggleUnlockStep: (Int) -> Unit,
    onToggleEsimStep: (Int) -> Unit,
    onRefreshUnlockState: () -> Unit,
    onOpenWirelessSettings: () -> Unit,
    onOpenMobileNetworkSettings: () -> Unit,
    onOpenDeviceInfoSettings: () -> Unit,
    onDialImei: () -> Unit,
    onOpenCricketByod: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                LiveUnlockStatusCard(
                    diagnostics = diagnostics,
                    liveSnapshot = liveSnapshot,
                    isRefreshing = isRefreshing,
                    onRefreshUnlockState = onRefreshUnlockState,
                    onOpenWirelessSettings = onOpenWirelessSettings
                )
            }

            item {
                QuickActionsCard(
                    onOpenWirelessSettings = onOpenWirelessSettings,
                    onOpenMobileNetworkSettings = onOpenMobileNetworkSettings,
                    onOpenDeviceInfoSettings = onOpenDeviceInfoSettings,
                    onDialImei = onDialImei,
                    onOpenCricketByod = onOpenCricketByod
                )
            }

            item {
                PostUnlockChangesCard(selectedDeviceFamily = selectedDeviceFamily)
            }

            item {
                SectionHeader(
                    icon = Icons.Rounded.LockOpen,
                    title = "Official Carrier Unlock (${selectedDeviceFamily.shortLabel})",
                    subtitle = "${completedUnlockSteps.size} / ${CricketS25FeSpecs.unlockSteps.size} steps done • ${selectedDeviceFamily.primaryBadge} • Tap any step to mark complete"
                )
            }

            items(CricketS25FeSpecs.unlockSteps, key = { "unlock_${it.stepNumber}" }) { step ->
                GuideStepCard(
                    step = step,
                    isCompleted = step.stepNumber in completedUnlockSteps,
                    testTag = "unlock_step_${step.stepNumber}",
                    onToggle = { onToggleUnlockStep(step.stepNumber) }
                )
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                SectionHeader(
                    icon = Icons.Rounded.SimCardDownload,
                    title = "Cricket SIM & eSIM Activation",
                    subtitle = if (diagnostics.isEsimSupported) {
                        "${completedEsimSteps.size} / ${CricketS25FeSpecs.esimActivationSteps.size} steps done • eUICC (eSIM) enabled on ${selectedDeviceFamily.shortLabel}"
                    } else {
                        "${completedEsimSteps.size} / ${CricketS25FeSpecs.esimActivationSteps.size} steps done • Physical Nano-SIM or check SIM Manager"
                    }
                )
            }

            items(CricketS25FeSpecs.esimActivationSteps, key = { "esim_${it.stepNumber}" }) { step ->
                GuideStepCard(
                    step = step,
                    isCompleted = step.stepNumber in completedEsimSteps,
                    testTag = "esim_step_${step.stepNumber}",
                    onToggle = { onToggleEsimStep(step.stepNumber) }
                )
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun LiveUnlockStatusCard(
    diagnostics: DeviceDiagnostics,
    liveSnapshot: LiveTelephonySnapshot?,
    isRefreshing: Boolean,
    onRefreshUnlockState: () -> Unit,
    onOpenWirelessSettings: () -> Unit
) {
    val isLocked = diagnostics.readiness == CarrierReadiness.SIM_NETWORK_LOCKED
    val isVerifiedUnlocked = liveSnapshot?.isUnlockVerified == true ||
        diagnostics.readiness == CarrierReadiness.CRICKET_OR_ATT_ACTIVE

    val containerColor = when {
        isLocked -> MaterialTheme.colorScheme.errorContainer
        isVerifiedUnlocked -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.surface
    }
    val contentColor = when {
        isLocked -> MaterialTheme.colorScheme.onErrorContainer
        isVerifiedUnlocked -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    val primaryIccid = liveSnapshot?.primaryIccid
    val iccidSummary = when {
        !primaryIccid.isNullOrBlank() -> SimIccidFormatter.mask(primaryIccid)
        liveSnapshot?.isIccidRestricted == true -> "Protected by Android"
        else -> "—"
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("unlock_live_status_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                        contentDescription = "Unlock status",
                        tint = contentColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = liveSnapshot?.unlockStatusLabel ?: diagnostics.simStateLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = contentColor
                        )
                        Text(
                            text = "Carrier: ${liveSnapshot?.carrierDisplayName ?: diagnostics.simOperatorName} • ICCID: $iccidSummary",
                            style = MaterialTheme.typography.labelSmall,
                            color = contentColor.copy(alpha = 0.85f)
                        )
                    }
                }

                OutlinedButton(
                    onClick = onRefreshUnlockState,
                    enabled = !isRefreshing,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("unlock_recheck_button")
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Check", style = MaterialTheme.typography.labelMedium)
                }
            }

            Text(
                text = liveSnapshot?.unlockStatusDetail?.takeIf { it.isNotBlank() } ?: diagnostics.readinessSummary,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor
            )

            val changeLog: List<TelephonyLogEvent> = liveSnapshot?.unlockChangeLog.orEmpty()
            if (changeLog.isNotEmpty()) {
                HorizontalDivider(color = contentColor.copy(alpha = 0.2f))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = "Unlock change log",
                        tint = contentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "RECENT UNLOCK & SIM STATE CHANGES",
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor.copy(alpha = 0.85f)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    changeLog.take(4).forEach { event ->
                        Text(
                            text = "${event.timeText} • ${event.source}: ${event.detail}",
                            style = MaterialTheme.typography.bodySmall,
                            color = contentColor.copy(alpha = 0.9f)
                        )
                    }
                }
            }

            Button(
                onClick = onOpenWirelessSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("unlock_open_network_unlock_button")
            ) {
                Text(
                    text = "Open Connections → More Connection Settings → Network Unlock",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@Composable
private fun PostUnlockChangesCard(
    selectedDeviceFamily: SupportedSamsungFamily
) {
    val profile = CricketS25FeSpecs.profileFor(selectedDeviceFamily)
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("post_unlock_changes_card")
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
                    imageVector = Icons.Rounded.SwapHoriz,
                    contentDescription = "Changes after unlock",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "What Changes on ${selectedDeviceFamily.shortLabel} After Unlock",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            UnlockChangeRow(
                title = "Multi-CSC Carrier Switch (Carrier → Cricket / AT&T)",
                detail = profile.oneUiUnlockNote
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            UnlockChangeRow(
                title = "eSIM & Physical SIM Slot Support",
                detail = profile.simHardwareNote
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            UnlockChangeRow(
                title = "Cricket 'ndo' APN & Band Support",
                detail = "Enables Cricket LTE (${profile.supportedLteBands.joinToString(", ")}) and 5G NR (${profile.supported5gBands.joinToString(", ")}) plus editable Cricket APN & MMS settings."
            )
        }
    }
}

@Composable
private fun UnlockChangeRow(
    title: String,
    detail: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun QuickActionsCard(
    onOpenWirelessSettings: () -> Unit,
    onOpenMobileNetworkSettings: () -> Unit,
    onOpenDeviceInfoSettings: () -> Unit,
    onDialImei: () -> Unit,
    onOpenCricketByod: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Samsung One UI System Shortcuts",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Jump directly to Connections, Mobile Networks, About Phone SIM Status (for ICCID), your *#06# IMEI screen, or Cricket's BYOD check.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onOpenWirelessSettings,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("open_connections_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Connections",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                OutlinedButton(
                    onClick = onOpenMobileNetworkSettings,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("open_mobile_networks_button")
                ) {
                    Text(
                        text = "Mobile Networks",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDialImei,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("dial_imei_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Dialpad,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_dial_imei),
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                OutlinedButton(
                    onClick = onOpenCricketByod,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("open_cricket_byod_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInBrowser,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "BYOD Check",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            OutlinedButton(
                onClick = onOpenDeviceInfoSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("open_device_sim_status_button")
            ) {
                Text(
                    text = "About Phone → SIM Status (ICCID & Lock State)",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(22.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun GuideStepCard(
    step: GuideStep,
    isCompleted: Boolean,
    testTag: String,
    onToggle: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (isCompleted) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (isCompleted) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onToggle)
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(
                        if (isCompleted) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isCompleted) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Step ${step.stepNumber} completed",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Text(
                        text = step.stepNumber.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = step.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = step.detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!step.pathHint.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = step.pathHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}
