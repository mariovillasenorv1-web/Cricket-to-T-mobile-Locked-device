package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SettingsApplications
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CarrierReadiness
import com.example.data.CricketS25FeSpecs
import com.example.data.DeviceDiagnostics
import com.example.data.LiveTelephonySnapshot

@Composable
fun ApnWizardStepInteractiveBody(
    stepNumber: Int,
    diagnostics: DeviceDiagnostics,
    liveSnapshot: LiveTelephonySnapshot?,
    enteredApnFieldKeys: Set<String>,
    isAddApnLockedByCarrier: Boolean,
    isRefreshing: Boolean,
    onRefreshDiagnostics: () -> Unit,
    onOpenWirelessSettings: () -> Unit,
    onOpenMobileNetworkSettings: () -> Unit,
    onOpenApnSettings: () -> Unit,
    onSetAddApnLocked: (Boolean) -> Unit,
    onJumpToStep: (Int) -> Unit,
    onToggleEnteredField: (String) -> Unit,
    onCopyField: (label: String, value: String) -> Unit,
    onCopyAllApn: () -> Unit
) {
    when (stepNumber) {
        1 -> Step1SimCheckPanel(
            diagnostics = diagnostics,
            isRefreshing = isRefreshing,
            onRefreshDiagnostics = onRefreshDiagnostics,
            onOpenWirelessSettings = onOpenWirelessSettings
        )

        2, 3 -> StepSettingsShortcutPanel(
            primaryLabel = stringResource(R.string.action_open_apn_settings),
            secondaryLabel = stringResource(R.string.action_open_network_settings),
            helperText = if (stepNumber == 2) {
                "Tap below to open Samsung's Access Point Names menu directly, then use Recents to return here."
            } else {
                "In Samsung's Access Point Names screen, tap the 3-dot (⋮) menu in the top-right and choose Reset to default."
            },
            onPrimaryClick = onOpenApnSettings,
            onSecondaryClick = onOpenMobileNetworkSettings
        )

        4 -> Step4AddAvailabilityPanel(
            isAddApnLockedByCarrier = isAddApnLockedByCarrier,
            onSetAddApnLocked = onSetAddApnLocked,
            onOpenApnSettings = onOpenApnSettings,
            onJumpToVerify = { onJumpToStep(7) }
        )

        5 -> Step5FieldChecklistPanel(
            enteredApnFieldKeys = enteredApnFieldKeys,
            onToggleEnteredField = onToggleEnteredField,
            onCopyField = onCopyField,
            onCopyAllApn = onCopyAllApn,
            onOpenApnSettings = onOpenApnSettings
        )

        6 -> Step6SaveWarningPanel(
            onOpenApnSettings = onOpenApnSettings
        )

        7 -> Step7LiveVerifyPanel(
            diagnostics = diagnostics,
            liveSnapshot = liveSnapshot,
            isRefreshing = isRefreshing,
            onRefreshDiagnostics = onRefreshDiagnostics,
            onOpenMobileNetworkSettings = onOpenMobileNetworkSettings
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OneUiBreadcrumbStrip(segments: List<String>) {
    if (segments.isEmpty()) return
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = Modifier.fillMaxWidth()
    ) {
        FlowRow(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            segments.forEachIndexed { index, segment ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (index == segments.lastIndex) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ) {
                        Text(
                            text = segment,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (index == segments.lastIndex) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (index == segments.lastIndex) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (index < segments.lastIndex) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Step1SimCheckPanel(
    diagnostics: DeviceDiagnostics,
    isRefreshing: Boolean,
    onRefreshDiagnostics: () -> Unit,
    onOpenWirelessSettings: () -> Unit
) {
    val simReady = diagnostics.readiness == CarrierReadiness.CRICKET_OR_ATT_ACTIVE
    val simLocked = diagnostics.readiness == CarrierReadiness.SIM_NETWORK_LOCKED

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = when {
            simReady -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            simLocked -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = when {
                        simReady -> Icons.Rounded.CheckCircle
                        simLocked -> Icons.Rounded.Lock
                        else -> Icons.Rounded.SimCard
                    },
                    contentDescription = "Detected SIM status",
                    tint = if (simLocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Live SIM Check: ${diagnostics.simOperatorName} (${diagnostics.simOperatorCode}) • ${diagnostics.simStateLabel}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = diagnostics.readinessSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onRefreshDiagnostics,
                    enabled = !isRefreshing,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("wizard_refresh_sim_button")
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
                    Text("Re-check SIM", style = MaterialTheme.typography.labelMedium)
                }

                Button(
                    onClick = onOpenWirelessSettings,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("wizard_open_connections_button")
                ) {
                    Text("SIM & Connections", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun StepSettingsShortcutPanel(
    primaryLabel: String,
    secondaryLabel: String,
    helperText: String,
    onPrimaryClick: () -> Unit,
    onSecondaryClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = helperText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onPrimaryClick,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("wizard_open_apn_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SettingsApplications,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(primaryLabel, style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onSecondaryClick,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("wizard_open_mobile_networks_button")
            ) {
                Text(secondaryLabel, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun Step4AddAvailabilityPanel(
    isAddApnLockedByCarrier: Boolean,
    onSetAddApnLocked: (Boolean) -> Unit,
    onOpenApnSettings: () -> Unit,
    onJumpToVerify: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Check the 'Add' button in Samsung's Access Point Names screen:",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = !isAddApnLockedByCarrier,
                onClick = { onSetAddApnLocked(false) },
                label = { Text("'Add' is clickable") },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("wizard_add_available_chip")
            )
            FilterChip(
                selected = isAddApnLockedByCarrier,
                onClick = { onSetAddApnLocked(true) },
                label = { Text("'Add' is greyed out") },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("wizard_add_locked_chip")
            )
        }

        if (isAddApnLockedByCarrier) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Auto-Provisioned Carrier Bundle Detected",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "If 'Add' is disabled and an active Cricket/AT&T APN (like ndo or nxtgenphone) is already selected, One UI locked it intentionally. Skip manual entry and verify LTE/5G + MMS directly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    OutlinedButton(
                        onClick = onJumpToVerify,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("wizard_skip_to_verify_button")
                    ) {
                        Text("Skip to Step 7 (Verify Data & MMS)")
                    }
                }
            }
        } else {
            Button(
                onClick = onOpenApnSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("wizard_open_apn_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SettingsApplications,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Open APN Settings & Tap Add", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun Step5FieldChecklistPanel(
    enteredApnFieldKeys: Set<String>,
    onToggleEnteredField: (String) -> Unit,
    onCopyField: (label: String, value: String) -> Unit,
    onCopyAllApn: () -> Unit,
    onOpenApnSettings: () -> Unit
) {
    val fields = CricketS25FeSpecs.cricketApnFields
    val enteredCount = fields.count { it.key in enteredApnFieldKeys }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Tap Copy beside each row, paste into Samsung Settings, and check it off:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(50.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = "$enteredCount / ${fields.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Leave Blank (Not set): Proxy, Port, Username, Password, Server.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                fields.forEachIndexed { index, field ->
                    val checked = field.key in enteredApnFieldKeys
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { onToggleEnteredField(field.key) }
                            .padding(start = 4.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                            .testTag("wizard_apn_field_${field.key}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { onToggleEnteredField(field.key) }
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = field.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = field.value,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (checked) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            Text(
                                text = field.note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = {
                                onCopyField(field.label, field.value)
                                if (!checked) onToggleEnteredField(field.key)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("wizard_copy_apn_${field.key}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy ${field.label}",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (index < fields.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onOpenApnSettings,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("wizard_open_apn_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SettingsApplications,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Open APN Form", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onCopyAllApn,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("wizard_copy_all_apn_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy All", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun Step6SaveWarningPanel(
    onOpenApnSettings: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = "Save warning",
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Do NOT press the Back button before saving! Samsung One UI discards every APN field unless you tap ⋮ (top-right) → Save, then select the Cricket radio button.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
        Button(
            onClick = onOpenApnSettings,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("wizard_open_apn_settings_button")
        ) {
            Text("Verify Saved & Selected in APN Settings", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun Step7LiveVerifyPanel(
    diagnostics: DeviceDiagnostics,
    liveSnapshot: LiveTelephonySnapshot?,
    isRefreshing: Boolean,
    onRefreshDiagnostics: () -> Unit,
    onOpenMobileNetworkSettings: () -> Unit
) {
    val isCellularActive = diagnostics.activeTransport.contains("Cellular", ignoreCase = true)
    val networkLabel = liveSnapshot?.networkTypeLabel ?: diagnostics.activeTransport

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (isCellularActive && diagnostics.hasValidatedInternet) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.NetworkCheck,
                    contentDescription = "Live data link check",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Live Link: ${diagnostics.activeTransport} (${if (diagnostics.hasValidatedInternet) "Online" else "Checking"})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "Network Type: $networkLabel • SIM: ${diagnostics.simOperatorName} (${diagnostics.simOperatorCode})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!isCellularActive) {
                Text(
                    text = "Tip: Turn off Wi-Fi temporarily so you can verify LTE/5G data and send a test MMS picture message over Cricket's APN.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onRefreshDiagnostics,
                    enabled = !isRefreshing,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("wizard_recheck_connection_button")
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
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
                    Text("Re-check Link", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onOpenMobileNetworkSettings,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("wizard_mobile_networks_verify_button")
                ) {
                    Text("Mobile Networks", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
