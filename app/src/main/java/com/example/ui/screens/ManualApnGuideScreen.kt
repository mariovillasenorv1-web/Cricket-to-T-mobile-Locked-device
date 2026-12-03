package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CricketS25FeSpecs
import com.example.data.DeviceDiagnostics
import com.example.data.LiveTelephonySnapshot
import com.example.data.ManualApnGuideStep
import com.example.data.SupportedSamsungFamily
import com.example.ui.components.ApnWizardStepInteractiveBody
import com.example.ui.components.OneUiBreadcrumbStrip

private val stepShortLabels = mapOf(
    1 to "SIM Check",
    2 to "APN Menu",
    3 to "Reset APNs",
    4 to "Add Profile",
    5 to "Enter Fields",
    6 to "Save & Select",
    7 to "Test Link"
)

@Composable
fun ManualApnGuideScreen(
    diagnostics: DeviceDiagnostics,
    liveSnapshot: LiveTelephonySnapshot?,
    selectedDeviceFamily: SupportedSamsungFamily,
    completedSteps: Set<Int>,
    currentStepNumber: Int,
    enteredApnFieldKeys: Set<String>,
    isAddApnLockedByCarrier: Boolean,
    isRefreshing: Boolean,
    onSelectStep: (Int) -> Unit,
    onToggleStep: (Int) -> Unit,
    onCompleteStepAndAdvance: (Int) -> Unit,
    onToggleEnteredField: (String) -> Unit,
    onSetAddApnLocked: (Boolean) -> Unit,
    onResetWizard: () -> Unit,
    onRefreshDiagnostics: () -> Unit,
    onOpenWirelessSettings: () -> Unit,
    onOpenMobileNetworkSettings: () -> Unit,
    onOpenApnSettings: () -> Unit,
    onCopyField: (label: String, value: String) -> Unit,
    onCopyAllApn: () -> Unit,
    onNavigateToApnValues: () -> Unit,
    onNavigateToLiveTelephony: () -> Unit,
    modifier: Modifier = Modifier
) {
    val steps = CricketS25FeSpecs.manualApnGuideSteps
    val totalCount = steps.size
    val completedCount = steps.count { it.stepNumber in completedSteps }
    val progress = if (totalCount == 0) 0f else completedCount.toFloat() / totalCount
    var isGuidedMode by rememberSaveable { mutableStateOf(true) }

    val activeStep = steps.firstOrNull { it.stepNumber == currentStepNumber } ?: steps.first()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                InteractiveGuideHeaderCard(
                    selectedDeviceFamily = selectedDeviceFamily,
                    completedCount = completedCount,
                    totalCount = totalCount,
                    progress = progress,
                    isGuidedMode = isGuidedMode,
                    onSetGuidedMode = { isGuidedMode = it },
                    onResetWizard = onResetWizard,
                    onNavigateToApnValues = onNavigateToApnValues
                )
            }

            if (isGuidedMode) {
                item {
                    StepNavigatorRail(
                        steps = steps,
                        currentStepNumber = activeStep.stepNumber,
                        completedSteps = completedSteps,
                        onSelectStep = onSelectStep
                    )
                }

                item {
                    AnimatedContent(
                        targetState = activeStep,
                        label = "apn_wizard_step_transition"
                    ) { step ->
                        val isStepDone = step.stepNumber in completedSteps
                        ActiveWizardStepCard(
                            step = step,
                            totalSteps = totalCount,
                            isCompleted = isStepDone,
                            diagnostics = diagnostics,
                            liveSnapshot = liveSnapshot,
                            enteredApnFieldKeys = enteredApnFieldKeys,
                            isAddApnLockedByCarrier = isAddApnLockedByCarrier,
                            isRefreshing = isRefreshing,
                            onToggleComplete = { onToggleStep(step.stepNumber) },
                            onPrevious = { onSelectStep(step.stepNumber - 1) },
                            onCompleteAndAdvance = { onCompleteStepAndAdvance(step.stepNumber) },
                            onNextOnly = { onSelectStep(step.stepNumber + 1) },
                            onJumpToStep = onSelectStep,
                            onToggleEnteredField = onToggleEnteredField,
                            onSetAddApnLocked = onSetAddApnLocked,
                            onRefreshDiagnostics = onRefreshDiagnostics,
                            onOpenWirelessSettings = onOpenWirelessSettings,
                            onOpenMobileNetworkSettings = onOpenMobileNetworkSettings,
                            onOpenApnSettings = onOpenApnSettings,
                            onCopyField = onCopyField,
                            onCopyAllApn = onCopyAllApn
                        )
                    }
                }
            } else {
                items(steps, key = { it.stepNumber }) { step ->
                    CompactStepListCard(
                        step = step,
                        isCompleted = step.stepNumber in completedSteps,
                        isCurrent = step.stepNumber == activeStep.stepNumber,
                        onToggleComplete = { onToggleStep(step.stepNumber) },
                        onOpenInWizard = {
                            onSelectStep(step.stepNumber)
                            isGuidedMode = true
                        }
                    )
                }
            }

            if (completedCount == totalCount && totalCount > 0) {
                item {
                    GuideCompletionBanner(
                        onOpenLiveTelephony = onNavigateToLiveTelephony,
                        onOpenApnValues = onNavigateToApnValues
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun InteractiveGuideHeaderCard(
    selectedDeviceFamily: SupportedSamsungFamily,
    completedCount: Int,
    totalCount: Int,
    progress: Float,
    isGuidedMode: Boolean,
    onSetGuidedMode: (Boolean) -> Unit,
    onResetWizard: () -> Unit,
    onNavigateToApnValues: () -> Unit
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
                    IconButton(
                        onClick = onNavigateToApnValues,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("guide_back_to_apn_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to APN values"
                        )
                    }
                    Column {
                        Text(
                            text = "Samsung One UI APN Guide",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${selectedDeviceFamily.shortLabel} (${selectedDeviceFamily.primaryBadge}) • Cricket Wireless (ndo)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "$completedCount / $totalCount",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = isGuidedMode,
                        onClick = { onSetGuidedMode(true) },
                        label = { Text("Step-by-Step") },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("wizard_mode_guided")
                    )
                    FilterChip(
                        selected = !isGuidedMode,
                        onClick = { onSetGuidedMode(false) },
                        label = { Text("All Steps") },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("wizard_mode_list")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (completedCount > 0) {
                        IconButton(
                            onClick = onResetWizard,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("wizard_reset_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = "Reset guide progress",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    TextButton(
                        onClick = onNavigateToApnValues,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("guide_view_copyable_apn_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Table", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun StepNavigatorRail(
    steps: List<ManualApnGuideStep>,
    currentStepNumber: Int,
    completedSteps: Set<Int>,
    onSelectStep: (Int) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(steps, key = { it.stepNumber }) { step ->
            val isSelected = step.stepNumber == currentStepNumber
            val isDone = step.stepNumber in completedSteps
            val shortLabel = stepShortLabels[step.stepNumber] ?: "Step ${step.stepNumber}"

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = when {
                    isSelected -> MaterialTheme.colorScheme.primary
                    isDone -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    else -> MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = when {
                        isSelected -> MaterialTheme.colorScheme.primary
                        isDone -> MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectStep(step.stepNumber) }
                    .testTag("wizard_step_pill_${step.stepNumber}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isDone) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Step ${step.stepNumber} completed",
                            tint = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Text(
                            text = "${step.stepNumber}.",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                    Text(
                        text = shortLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = when {
                            isSelected -> MaterialTheme.colorScheme.onPrimary
                            isDone -> MaterialTheme.colorScheme.onPrimaryContainer
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveWizardStepCard(
    step: ManualApnGuideStep,
    totalSteps: Int,
    isCompleted: Boolean,
    diagnostics: DeviceDiagnostics,
    liveSnapshot: LiveTelephonySnapshot?,
    enteredApnFieldKeys: Set<String>,
    isAddApnLockedByCarrier: Boolean,
    isRefreshing: Boolean,
    onToggleComplete: () -> Unit,
    onPrevious: () -> Unit,
    onCompleteAndAdvance: () -> Unit,
    onNextOnly: () -> Unit,
    onJumpToStep: (Int) -> Unit,
    onToggleEnteredField: (String) -> Unit,
    onSetAddApnLocked: (Boolean) -> Unit,
    onRefreshDiagnostics: () -> Unit,
    onOpenWirelessSettings: () -> Unit,
    onOpenMobileNetworkSettings: () -> Unit,
    onOpenApnSettings: () -> Unit,
    onCopyField: (label: String, value: String) -> Unit,
    onCopyAllApn: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isCompleted) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
            .testTag("wizard_active_step_card_${step.stepNumber}")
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
                Surface(
                    shape = RoundedCornerShape(50.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "STEP ${step.stepNumber} OF $totalSteps",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                FilterChip(
                    selected = isCompleted,
                    onClick = onToggleComplete,
                    leadingIcon = {
                        Icon(
                            imageVector = if (isCompleted) {
                                Icons.Rounded.CheckCircle
                            } else {
                                Icons.Rounded.RadioButtonUnchecked
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(if (isCompleted) "Completed" else "Mark Done")
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("wizard_toggle_complete_chip")
                )
            }

            Text(
                text = step.title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            OneUiBreadcrumbStrip(
                segments = step.oneUiBreadcrumbs.ifEmpty { listOf(step.oneUiPath) }
            )

            Text(
                text = step.instructions,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            ApnWizardStepInteractiveBody(
                stepNumber = step.stepNumber,
                diagnostics = diagnostics,
                liveSnapshot = liveSnapshot,
                enteredApnFieldKeys = enteredApnFieldKeys,
                isAddApnLockedByCarrier = isAddApnLockedByCarrier,
                isRefreshing = isRefreshing,
                onRefreshDiagnostics = onRefreshDiagnostics,
                onOpenWirelessSettings = onOpenWirelessSettings,
                onOpenMobileNetworkSettings = onOpenMobileNetworkSettings,
                onOpenApnSettings = onOpenApnSettings,
                onSetAddApnLocked = onSetAddApnLocked,
                onJumpToStep = onJumpToStep,
                onToggleEnteredField = onToggleEnteredField,
                onCopyField = onCopyField,
                onCopyAllApn = onCopyAllApn
            )

            step.samsungTip?.let { tip ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lightbulb,
                            contentDescription = "One UI tip",
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = tip,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onPrevious,
                    enabled = step.stepNumber > 1,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("wizard_prev_step_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Back", style = MaterialTheme.typography.labelLarge)
                }

                if (!isCompleted) {
                    Button(
                        onClick = onCompleteAndAdvance,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("wizard_complete_advance_button")
                    ) {
                        Text(
                            text = if (step.stepNumber < totalSteps) {
                                "Complete & Next"
                            } else {
                                "Complete Setup"
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                        if (step.stepNumber < totalSteps) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                } else if (step.stepNumber < totalSteps) {
                    Button(
                        onClick = onNextOnly,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("wizard_next_step_button")
                    ) {
                        Text("Next Step", style = MaterialTheme.typography.labelLarge)
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompactStepListCard(
    step: ManualApnGuideStep,
    isCompleted: Boolean,
    isCurrent: Boolean,
    onToggleComplete: () -> Unit,
    onOpenInWizard: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (isCompleted) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = 1.dp,
            color = when {
                isCurrent -> MaterialTheme.colorScheme.primary
                isCompleted -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onToggleComplete)
            .testTag("manual_apn_step_${step.stepNumber}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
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
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text(
                        text = step.stepNumber.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = step.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = step.oneUiPath,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = step.instructions,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (step.highlightFields.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        step.highlightFields.forEach { field ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            ) {
                                Text(
                                    text = field,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
                TextButton(
                    onClick = onOpenInWizard,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Open Interactive Step ${step.stepNumber}")
                }
            }
        }
    }
}

@Composable
private fun GuideCompletionBanner(
    onOpenLiveTelephony: () -> Unit,
    onOpenApnValues: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wizard_completion_banner")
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
                    imageVector = Icons.Rounded.Verified,
                    contentDescription = "Setup complete",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "Cricket APN Setup Complete",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Text(
                text = "All 7 Samsung One UI steps are complete. Check Live SIM to monitor your LTE/5G signal and Cricket operator registration.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenLiveTelephony,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sensors,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Live SIM Monitor", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onOpenApnValues,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("APN Table", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
