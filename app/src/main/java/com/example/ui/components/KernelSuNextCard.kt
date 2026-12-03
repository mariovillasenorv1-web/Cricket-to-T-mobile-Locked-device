package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AdvancedToolsStatus

@Composable
fun KernelSuNextCard(
    status: AdvancedToolsStatus,
    onRefreshStatus: () -> Unit,
    onRunKernelSuNextCheck: () -> Unit,
    onOpenKernelSuNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusText = when {
        status.kernelSuNextInstalled && status.suBinaryPath != null ->
            "Status: KernelSU-Next + su Active (${status.suBinaryPath})"
        status.kernelSuNextInstalled ->
            "Status: KernelSU-Next Manager Installed"
        status.legacyKernelSuInstalled && status.suBinaryPath != null ->
            "Status: KernelSU + su Active (${status.suBinaryPath})"
        status.legacyKernelSuInstalled ->
            "Status: KernelSU Manager Installed"
        status.suBinaryPath != null ->
            "Status: su Binary Detected (${status.suBinaryPath})"
        else -> "Status: Not Detected"
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("kernelsu_next_card")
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
                        imageVector = Icons.Rounded.Terminal,
                        contentDescription = "KernelSU-Next",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "KernelSU-Next Option (Root / Module)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Optional private installation & read-only CSC inspection",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(
                    onClick = onRefreshStatus,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("kernelsu_next_refresh_button")
                ) {
                    Text("Check", style = MaterialTheme.typography.labelMedium)
                }
            }

            Text(
                text = "Optional alternative for private/rooted Samsung Galaxy A54 5G, S25 FE, or S26 installations running KernelSU-Next. Reads carrier/CSC system properties (ro.csc.sales_code, ro.boot.carrierid, gsm.sim.state) without modifying bootloaders or carrier locks.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                shape = RoundedCornerShape(50.dp),
                color = if (status.hasAnyKernelSuManager || status.suBinaryPath != null) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                }
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (status.hasAnyKernelSuManager || status.suBinaryPath != null) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onRunKernelSuNextCheck,
                    enabled = !status.isRunningKernelSuNextCheck,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("run_kernelsu_next_check_button")
                ) {
                    if (status.isRunningKernelSuNextCheck) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Read via KernelSU-Next", style = MaterialTheme.typography.labelLarge)
                    }
                }

                OutlinedButton(
                    onClick = onOpenKernelSuNext,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("open_kernelsu_next_button")
                ) {
                    Text(
                        text = if (status.hasAnyKernelSuManager) "Open" else "KernelSU-Next Info",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            status.kernelSuNextError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            status.kernelSuNextOutput?.let { output ->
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
