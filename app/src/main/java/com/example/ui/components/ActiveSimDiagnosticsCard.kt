package com.example.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NetworkCell
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CarrierReadiness
import com.example.data.DeviceDiagnostics
import com.example.data.LiveTelephonySnapshot
import com.example.data.SimIccidFormatter
import com.example.data.SimSlotSummary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActiveSimDiagnosticsCard(
    diagnostics: DeviceDiagnostics,
    snapshot: LiveTelephonySnapshot?,
    onRefresh: () -> Unit,
    onPermissionResult: (Boolean) -> Unit,
    onCopyValue: (label: String, value: String) -> Unit,
    onOpenSimStatusSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var revealIccid by rememberSaveable { mutableStateOf(false) }

    val phoneStateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onPermissionResult(granted)
    }

    val hasPermission = snapshot?.hasReadPhoneState == true
    val carrierName = snapshot?.carrierDisplayName ?: diagnostics.simOperatorName
    val mccMnc = snapshot?.simOperatorMccMnc ?: diagnostics.simOperatorCode
    val signalLevel = snapshot?.signalLevel ?: 0
    val signalLabel = snapshot?.signalLabel ?: "Checking"
    val primaryDbm = snapshot?.primaryDbm
    val primaryAsu = snapshot?.primaryAsu
    val primaryTech = snapshot?.primaryTechnology ?: diagnostics.activeTransport
    val profileLabel = snapshot?.activeProfileLabel ?: if (diagnostics.isEsimSupported) "SIM / eSIM Ready" else diagnostics.simStateLabel
    val isLocked = diagnostics.readiness == CarrierReadiness.SIM_NETWORK_LOCKED
    val isUnlockVerified = snapshot?.isUnlockVerified == true

    val signalColor by animateColorAsState(
        targetValue = when {
            signalLevel >= 3 -> MaterialTheme.colorScheme.primary
            signalLevel >= 1 -> MaterialTheme.colorScheme.tertiary
            else -> MaterialTheme.colorScheme.error
        },
        label = "active_sim_signal_color"
    )

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("active_sim_diagnostics_card")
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SimCard,
                        contentDescription = "Active SIM and eSIM telemetry",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "Active SIM & eSIM Telemetry",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${diagnostics.model} • TelephonyManager (${diagnostics.modemCount} modem${if (diagnostics.modemCount == 1) "" else "s"})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(50.dp),
                        color = if (isLocked) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                    ) {
                        Text(
                            text = profileLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isLocked) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("active_sim_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh TelephonyManager SIM details",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (snapshot != null && !hasPermission) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = "Phone permission",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Grant READ_PHONE_STATE for per-slot SIM/eSIM details & ICCID check.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { phoneStateLauncher.launch(Manifest.permission.READ_PHONE_STATE) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("active_sim_grant_permission_button")
                        ) {
                            Text("Allow", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CellTower,
                                contentDescription = "Carrier name",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "CARRIER NAME",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = carrierName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("active_sim_carrier_name")
                        )
                        Text(
                            text = buildString {
                                append("MCC-MNC: $mccMnc")
                                snapshot?.simCarrierId?.let { append(" • ID #$it") }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NetworkCell,
                                    contentDescription = "Signal strength",
                                    tint = signalColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "SIGNAL",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            MiniSignalBars(
                                level = signalLevel,
                                activeColor = signalColor,
                                inactiveColor = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.size(width = 28.dp, height = 16.dp)
                            )
                        }
                        Text(
                            text = primaryDbm?.let { "$it dBm" } ?: "$signalLabel ($signalLevel/4)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("active_sim_signal_strength")
                        )
                        Text(
                            text = buildString {
                                append(primaryTech)
                                append(" • $signalLabel ($signalLevel/4)")
                                primaryAsu?.let { append(" • ASU $it") }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            IccidDiagnosticRow(
                primaryIccid = snapshot?.primaryIccid,
                isIccidRestricted = snapshot?.isIccidRestricted == true,
                hasReadPhoneState = hasPermission,
                androidVersion = diagnostics.androidVersion,
                revealIccid = revealIccid,
                onToggleReveal = { revealIccid = !revealIccid },
                onCopyIccid = { value -> onCopyValue("SIM ICCID", value) },
                onOpenSimStatusSettings = onOpenSimStatusSettings
            )

            Surface(
                shape = MaterialTheme.shapes.small,
                color = when {
                    isLocked -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                    isUnlockVerified -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                },
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("active_sim_unlock_status")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = if (isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                        contentDescription = "Unlock status",
                        tint = if (isLocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Unlock Status: ${snapshot?.unlockStatusLabel ?: diagnostics.simStateLabel}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = snapshot?.unlockStatusDetail?.takeIf { it.isNotBlank() } ?: diagnostics.readinessSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (snapshot != null && snapshot.simSlots.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = "ACTIVE SIM / eSIM SLOTS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    snapshot.simSlots.forEach { slot ->
                        ActiveSlotItemRow(
                            slot = slot,
                            revealIccid = revealIccid,
                            onCopyIccid = { value -> onCopyValue("Slot ${slot.slotIndex} ICCID", value) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IccidDiagnosticRow(
    primaryIccid: String?,
    isIccidRestricted: Boolean,
    hasReadPhoneState: Boolean,
    androidVersion: String,
    revealIccid: Boolean,
    onToggleReveal: () -> Unit,
    onCopyIccid: (String) -> Unit,
    onOpenSimStatusSettings: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_sim_iccid_row")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "ICCID (SIM SERIAL)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = when {
                            !primaryIccid.isNullOrBlank() -> if (revealIccid) {
                                SimIccidFormatter.group(primaryIccid)
                            } else {
                                SimIccidFormatter.mask(primaryIccid)
                            }
                            !hasReadPhoneState -> "Grant phone permission to inspect"
                            isIccidRestricted -> "Protected on Android $androidVersion (Carrier/System Only)"
                            else -> "No active SIM ICCID reported"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (!primaryIccid.isNullOrBlank()) {
                    Row {
                        IconButton(
                            onClick = onToggleReveal,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("iccid_toggle_visibility_button")
                        ) {
                            Icon(
                                imageVector = if (revealIccid) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (revealIccid) "Hide ICCID" else "Show full ICCID",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { onCopyIccid(primaryIccid) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("iccid_copy_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy ICCID",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (primaryIccid.isNullOrBlank() && isIccidRestricted) {
                OutlinedButton(
                    onClick = onOpenSimStatusSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("iccid_open_device_status_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "View ICCID in About Phone → SIM Status",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveSlotItemRow(
    slot: SimSlotSummary,
    revealIccid: Boolean,
    onCopyIccid: (String) -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_sim_slot_${slot.slotIndex}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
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

            if (slot.isDefaultData || slot.isDefaultVoice || slot.isDefaultSms) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (slot.isDefaultData) RoleBadge("DATA")
                    if (slot.isDefaultVoice) RoleBadge("CALLS")
                    if (slot.isDefaultSms) RoleBadge("SMS / MMS")
                }
            }

            if (!slot.iccid.isNullOrBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ICCID: ${if (revealIccid) SimIccidFormatter.group(slot.iccid) else SimIccidFormatter.mask(slot.iccid)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    IconButton(
                        onClick = { onCopyIccid(slot.iccid) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy slot ${slot.slotIndex} ICCID",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoleBadge(label: String) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun MiniSignalBars(
    level: Int,
    activeColor: Color,
    inactiveColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val bars = 4
        val gap = size.width * 0.1f
        val barWidth = (size.width - gap * (bars - 1)) / bars
        val clamped = level.coerceIn(0, 4)

        for (index in 0 until bars) {
            val fraction = 0.35f + index * 0.21f
            val h = size.height * fraction
            val left = index * (barWidth + gap)
            val top = size.height - h
            drawRoundRect(
                color = if (index < clamped) activeColor else inactiveColor,
                topLeft = Offset(left, top),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 3f, barWidth / 3f)
            )
        }
    }
}
