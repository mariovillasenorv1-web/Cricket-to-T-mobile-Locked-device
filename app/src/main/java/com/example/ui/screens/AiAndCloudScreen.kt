package com.example.ui.screens

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CloudDiagnosticSnapshot
import com.example.data.DeviceDiagnostics
import com.example.data.LiveTelephonySnapshot
import com.example.data.ZipBundleExporter
import com.example.ui.AiAssistantUiState
import com.example.ui.CloudSnapshotsUiState
import java.text.SimpleDateFormat
import java.util.Locale

private val quickPrompts = listOf(
    "Analyze my current SIM & signal",
    "Why isn't Cricket MMS working?",
    "Check my Samsung Galaxy unlock steps",
    "Verify Cricket 'ndo' APN fields"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiAndCloudScreen(
    diagnostics: DeviceDiagnostics,
    liveSnapshot: LiveTelephonySnapshot?,
    aiState: AiAssistantUiState,
    cloudSnapshotsState: CloudSnapshotsUiState,
    isSavingToCloud: Boolean,
    cloudSyncError: String?,
    onAskGemini: (String) -> Unit,
    onCancelGemini: () -> Unit,
    onClearAi: () -> Unit,
    onSaveSnapshot: (String?) -> Unit,
    onUpdateNote: (snapshotId: String, note: String) -> Unit,
    onDeleteSnapshot: (snapshotId: String) -> Unit,
    onCopyText: (label: String, text: String) -> Unit,
    onBundleSaved: (String?) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var promptInput by remember { mutableStateOf("") }
    var snapshotNoteInput by remember { mutableStateOf("") }
    var editingSnapshot by remember { mutableStateOf<CloudDiagnosticSnapshot?>(null) }
    var editNoteDraft by remember { mutableStateOf("") }

    val createZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            val fileName = ZipBundleExporter.suggestedZipFileName(diagnostics)
            val saved = ZipBundleExporter.writeBundleToUri(context, uri, diagnostics, liveSnapshot)
            onBundleSaved(if (saved) fileName else null)
        }
    }

    fun downloadZipBundle() {
        val fileName = ZipBundleExporter.suggestedZipFileName(diagnostics)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            ZipBundleExporter.saveBundleToDownloads(context, fileName, diagnostics, liveSnapshot)
        ) {
            onBundleSaved(fileName)
        } else {
            createZipLauncher.launch(fileName)
        }
    }

    editingSnapshot?.let { target ->
        AlertDialog(
            onDismissRequest = { editingSnapshot = null },
            title = { Text("Edit Support Note") },
            text = {
                OutlinedTextField(
                    value = editNoteDraft,
                    onValueChange = { editNoteDraft = it.take(500) },
                    label = { Text("Carrier / Support Ticket Note") },
                    singleLine = false,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateNote(target.id, editNoteDraft)
                        editingSnapshot = null
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingSnapshot = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                GeminiCoachCard(
                    promptInput = promptInput,
                    onPromptChange = { promptInput = it },
                    aiState = aiState,
                    onAsk = {
                        onAskGemini(promptInput)
                    },
                    onQuickPrompt = { prompt ->
                        promptInput = prompt
                        onAskGemini(prompt)
                    },
                    onCancel = onCancelGemini,
                    onClear = onClearAi,
                    onCopyAnswer = { answer -> onCopyText("Gemini advice", answer) }
                )
            }

            item {
                ZipBundleAndDistributionCard(
                    onDownloadZip = ::downloadZipBundle,
                    onShareZip = {
                        val fileName = ZipBundleExporter.suggestedZipFileName(diagnostics)
                        if (!ZipBundleExporter.shareZipBundle(context, fileName, diagnostics, liveSnapshot)) {
                            onShowMessage("No share target available for .zip bundle")
                        }
                    }
                )
            }

            item {
                SaveToCloudCard(
                    noteInput = snapshotNoteInput,
                    onNoteChange = { snapshotNoteInput = it.take(500) },
                    isSaving = isSavingToCloud,
                    cloudSyncError = cloudSyncError,
                    onSaveSnapshot = {
                        onSaveSnapshot(snapshotNoteInput)
                        snapshotNoteInput = ""
                    }
                )
            }

            item {
                Text(
                    text = "Saved Cloud Diagnostic Logs",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            when (cloudSnapshotsState) {
                CloudSnapshotsUiState.Loading -> {
                    item {
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Text(
                                    text = "Syncing saved diagnostics from Firestore...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                is CloudSnapshotsUiState.Error -> {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = cloudSnapshotsState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                is CloudSnapshotsUiState.Success -> {
                    if (cloudSnapshotsState.snapshots.isEmpty()) {
                        item {
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No cloud diagnostic snapshots saved yet. Tap 'Save Snapshot to Cloud' above to back up your current SIM and signal reading.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(cloudSnapshotsState.snapshots, key = { it.id }) { snapshot ->
                            CloudSnapshotCard(
                                snapshot = snapshot,
                                onEditNote = {
                                    editNoteDraft = snapshot.note.orEmpty()
                                    editingSnapshot = snapshot
                                },
                                onCopyReport = {
                                    onCopyText("Cloud snapshot report", snapshot.reportText)
                                },
                                onDelete = {
                                    onDeleteSnapshot(snapshot.id)
                                }
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GeminiCoachCard(
    promptInput: String,
    onPromptChange: (String) -> Unit,
    aiState: AiAssistantUiState,
    onAsk: () -> Unit,
    onQuickPrompt: (String) -> Unit,
    onCancel: () -> Unit,
    onClear: () -> Unit,
    onCopyAnswer: (String) -> Unit
) {
    val isBusy = aiState is AiAssistantUiState.Loading || aiState is AiAssistantUiState.Streaming

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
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
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "Gemini AI",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = "Gemini Carrier & APN Assistant",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Uses live Galaxy A54 5G / S25 FE / S26 telemetry via Firebase AI Logic",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickPrompts.forEach { suggestion ->
                    AssistChip(
                        onClick = { if (!isBusy) onQuickPrompt(suggestion) },
                        label = {
                            Text(text = suggestion, style = MaterialTheme.typography.labelSmall)
                        }
                    )
                }
            }

            OutlinedTextField(
                value = promptInput,
                onValueChange = onPromptChange,
                label = { Text("Ask about Cricket SIM, eSIM, APN, or signal") },
                placeholder = { Text("e.g., Why is MMS failing on my Cricket SIM?") },
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gemini_prompt_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = if (isBusy) onCancel else onAsk,
                    enabled = isBusy || promptInput.isNotBlank(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("gemini_send_button")
                ) {
                    if (isBusy) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Stop", style = MaterialTheme.typography.labelLarge)
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ask Gemini", style = MaterialTheme.typography.labelLarge)
                    }
                }

                if (aiState !is AiAssistantUiState.Idle && !isBusy) {
                    OutlinedButton(
                        onClick = onClear,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Clear")
                    }
                }
            }

            when (aiState) {
                AiAssistantUiState.Idle -> Unit
                AiAssistantUiState.Loading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Analyzing your SIM diagnostics with Gemini...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                is AiAssistantUiState.Streaming -> {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = aiState.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                is AiAssistantUiState.Success -> {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gemini_response_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Gemini Guidance",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                IconButton(
                                    onClick = { onCopyAnswer(aiState.text) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy Gemini response"
                                    )
                                }
                            }
                            Text(
                                text = aiState.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                is AiAssistantUiState.Error -> {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gemini_error_card")
                    ) {
                        Text(
                            text = aiState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ZipBundleAndDistributionCard(
    onDownloadZip: () -> Unit,
    onShareZip: () -> Unit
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
                    imageVector = Icons.Rounded.FolderZip,
                    contentDescription = "ZIP setup bundle",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Setup .zip Bundle & Build Download",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "Export a portable .zip archive containing your live diagnostic report, Cricket APN JSON/text profile, and Galaxy A54 5G / S25 FE / S26 unlock steps. Shizuku and KernelSU-Next are available on the Status & Live SIM tabs for private/custom installations (in-app APK sideloading is omitted for Google Play Creator compliance).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Need the full Android project ZIP or compiled APK/AAB? Open the Settings / Export menu in AI Studio to export the project ZIP, push to GitHub, or use Shizuku / KernelSU-Next tools on Status.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onDownloadZip,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("download_zip_bundle_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderZip,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_download_zip_bundle),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                FilledTonalIconButton(
                    onClick = onShareZip,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("share_zip_bundle_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.action_share_zip_bundle)
                    )
                }
            }
        }
    }
}

@Composable
private fun SaveToCloudCard(
    noteInput: String,
    onNoteChange: (String) -> Unit,
    isSaving: Boolean,
    cloudSyncError: String?,
    onSaveSnapshot: () -> Unit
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
                text = "Save Snapshot to Cloud Firestore",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            OutlinedTextField(
                value = noteInput,
                onValueChange = onNoteChange,
                label = { Text("Optional support note (e.g., After APN save)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cloud_note_input")
            )
            cloudSyncError?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Button(
                onClick = onSaveSnapshot,
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("save_cloud_snapshot_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Saving...")
                } else {
                    Icon(
                        imageVector = Icons.Rounded.CloudUpload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save Snapshot to Cloud", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun CloudSnapshotCard(
    snapshot: CloudDiagnosticSnapshot,
    onEditNote: () -> Unit,
    onCopyReport: () -> Unit,
    onDelete: () -> Unit
) {
    val timeText = remember(snapshot.updatedAt) {
        snapshot.updatedAt?.toDate()?.let {
            SimpleDateFormat("MMM d, HH:mm", Locale.US).format(it)
        } ?: "Syncing..."
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${snapshot.deviceModel} • ${snapshot.simOperator}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$timeText • ${snapshot.signalSummary}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = snapshot.simState,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (!snapshot.note.isNullOrBlank()) {
                Text(
                    text = "Note: ${snapshot.note}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onEditNote,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Note")
                }
                TextButton(
                    onClick = onCopyReport,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy")
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete saved snapshot",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
