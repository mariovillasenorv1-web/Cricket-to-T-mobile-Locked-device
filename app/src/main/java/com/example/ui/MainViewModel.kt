package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.AdvancedToolsBridge
import com.example.data.AdvancedToolsStatus
import com.example.data.ChecklistItem
import com.example.data.CloudDiagnosticSnapshot
import com.example.data.CricketS25FeSpecs
import com.example.data.DeviceDiagnostics
import com.example.data.DeviceTelemetryRepository
import com.example.data.DiagnosticsCloudRepository
import com.example.data.DiagnosticsReportFormatter
import com.example.data.GeminiSetupAssistant
import com.example.data.LiveTelephonyMonitor
import com.example.data.LiveTelephonySnapshot
import com.example.data.SetupCloudDataSource
import com.example.data.SupportedSamsungFamily
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val AI_TAG = "AiAssistantVM"

enum class AppTab {
    DIAGNOSTICS,
    LIVE_TELEPHONY,
    UNLOCK_AND_ESIM,
    CRICKET_APN,
    APN_GUIDE,
    AI_AND_CLOUD
}

sealed interface CloudSnapshotsUiState {
    data object Loading : CloudSnapshotsUiState
    data class Success(val snapshots: List<CloudDiagnosticSnapshot>) : CloudSnapshotsUiState
    data class Error(val message: String) : CloudSnapshotsUiState
}

sealed interface AiAssistantUiState {
    data object Idle : AiAssistantUiState
    data object Loading : AiAssistantUiState
    data class Streaming(val prompt: String, val text: String) : AiAssistantUiState
    data class Success(val prompt: String, val text: String) : AiAssistantUiState
    data class Error(val prompt: String, val message: String) : AiAssistantUiState
}

data class SetupUiState(
    val selectedTab: AppTab = AppTab.DIAGNOSTICS,
    val diagnostics: DeviceDiagnostics,
    val checklist: List<ChecklistItem> = CricketS25FeSpecs.defaultChecklist,
    val completedManualApnSteps: Set<Int> = emptySet(),
    val currentApnGuideStep: Int = 1,
    val enteredApnFieldKeys: Set<String> = emptySet(),
    val isAddApnLockedByCarrier: Boolean = false,
    val completedUnlockSteps: Set<Int> = emptySet(),
    val completedEsimSteps: Set<Int> = emptySet(),
    val isRefreshing: Boolean = false,
    val lastRefreshedEpochMs: Long = System.currentTimeMillis(),
    val isSavingToCloud: Boolean = false,
    val cloudSyncError: String? = null,
    val selectedDeviceFamily: SupportedSamsungFamily = SupportedSamsungFamily.GALAXY_S25_FE,
    val advancedTools: AdvancedToolsStatus = AdvancedToolsStatus()
) {
    val completedStepsCount: Int
        get() = checklist.count { it.isCompleted }
    val totalStepsCount: Int
        get() = checklist.size
    val progressFraction: Float
        get() = if (checklist.isEmpty()) 0f else completedStepsCount.toFloat() / checklist.size
}

class MainViewModel(
    private val telemetryRepository: DeviceTelemetryRepository,
    private val liveMonitor: LiveTelephonyMonitor,
    private val cloudRepository: SetupCloudDataSource,
    private val geminiAssistant: GeminiSetupAssistant
) : ViewModel() {

    private val initialDiagnostics = telemetryRepository.readDiagnostics()
    private val _uiState = MutableStateFlow(
        SetupUiState(
            diagnostics = initialDiagnostics,
            selectedDeviceFamily = initialDiagnostics.matchedFamily ?: SupportedSamsungFamily.GALAXY_S25_FE
        )
    )
    val uiState: StateFlow<SetupUiState> = _uiState.asStateFlow()

    private val _aiState = MutableStateFlow<AiAssistantUiState>(AiAssistantUiState.Idle)
    val aiState: StateFlow<AiAssistantUiState> = _aiState.asStateFlow()

    private val streamRefreshTrigger = MutableStateFlow(0)
    private var aiJob: Job? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    val liveTelephonyState: StateFlow<LiveTelephonySnapshot?> = streamRefreshTrigger
        .flatMapLatest { key -> liveMonitor.observe(refreshKey = key) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
            initialValue = null
        )

    val cloudSnapshotsState: StateFlow<CloudSnapshotsUiState> = cloudRepository
        .observeSnapshots()
        .map<List<CloudDiagnosticSnapshot>, CloudSnapshotsUiState> { CloudSnapshotsUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(CloudSnapshotsUiState.Error(rootError.localizedMessage ?: "Failed to load saved snapshots"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
            initialValue = CloudSnapshotsUiState.Loading
        )

    init {
        viewModelScope.launch {
            cloudRepository.observeSetupProgress()
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    _uiState.update {
                        it.copy(cloudSyncError = rootError.localizedMessage ?: "Failed to sync checklist")
                    }
                }
                .collect { progress ->
                    if (progress != null) {
                        val completedIds = progress.completedChecklistIds.toSet()
                        val completedApn = progress.completedApnSteps.map { it.toInt() }.toSet()
                        _uiState.update { state ->
                            state.copy(
                                checklist = state.checklist.map { item ->
                                    item.copy(isCompleted = item.id in completedIds)
                                },
                                completedManualApnSteps = completedApn,
                                cloudSyncError = null
                            )
                        }
                    }
                }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun selectDeviceFamily(family: SupportedSamsungFamily) {
        _uiState.update { it.copy(selectedDeviceFamily = family) }
    }

    fun refreshDiagnostics() {
        val fresh = telemetryRepository.readDiagnostics()
        _uiState.update { state ->
            state.copy(
                diagnostics = fresh,
                selectedDeviceFamily = fresh.matchedFamily ?: state.selectedDeviceFamily,
                isRefreshing = true,
                lastRefreshedEpochMs = System.currentTimeMillis()
            )
        }
        streamRefreshTrigger.update { it + 1 }
        viewModelScope.launch {
            delay(350L)
            _uiState.update { it.copy(isRefreshing = false) }
        }
    }

    fun resyncLiveTelephony() {
        refreshDiagnostics()
    }

    fun refreshAdvancedTools(context: Context) {
        val appContext = context.applicationContext
        _uiState.update { state ->
            state.copy(
                advancedTools = AdvancedToolsBridge.readStatus(
                    context = appContext,
                    previous = state.advancedTools
                )
            )
        }
    }

    fun requestShizukuPermission(context: Context, onOutcome: (Boolean) -> Unit) {
        val appContext = context.applicationContext
        val requested = AdvancedToolsBridge.requestShizukuPermission()
        refreshAdvancedTools(appContext)
        onOutcome(requested)
    }

    fun runShizukuCheck(context: Context) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    advancedTools = state.advancedTools.copy(
                        isRunningShizukuCheck = true,
                        shizukuError = null
                    )
                )
            }
            val result = AdvancedToolsBridge.runShizukuDiagnostics(appContext)
            _uiState.update { state ->
                val refreshed = AdvancedToolsBridge.readStatus(appContext, state.advancedTools)
                state.copy(
                    advancedTools = refreshed.copy(
                        isRunningShizukuCheck = false,
                        shizukuOutput = result.getOrNull() ?: refreshed.shizukuOutput,
                        shizukuError = result.exceptionOrNull()?.localizedMessage
                    )
                )
            }
        }
    }

    fun runKernelSuNextCheck(context: Context) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    advancedTools = state.advancedTools.copy(
                        isRunningKernelSuNextCheck = true,
                        kernelSuNextError = null
                    )
                )
            }
            val result = AdvancedToolsBridge.runKernelSuNextReadOnlyDiagnostics()
            _uiState.update { state ->
                val refreshed = AdvancedToolsBridge.readStatus(appContext, state.advancedTools)
                state.copy(
                    advancedTools = refreshed.copy(
                        isRunningKernelSuNextCheck = false,
                        kernelSuNextOutput = result.getOrNull() ?: refreshed.kernelSuNextOutput,
                        kernelSuNextError = result.exceptionOrNull()?.localizedMessage
                    )
                )
            }
        }
    }

    fun toggleChecklistItem(itemId: String) {
        var updatedChecklistIds: Set<String> = emptySet()
        var updatedApnSteps: Set<Int> = emptySet()
        _uiState.update { state ->
            val newChecklist = state.checklist.map { item ->
                if (item.id == itemId) item.copy(isCompleted = !item.isCompleted) else item
            }
            updatedChecklistIds = newChecklist.filter { it.isCompleted }.map { it.id }.toSet()
            updatedApnSteps = state.completedManualApnSteps
            state.copy(checklist = newChecklist, cloudSyncError = null)
        }
        persistProgressToCloud(updatedChecklistIds, updatedApnSteps)
    }

    fun toggleManualApnStep(stepNumber: Int) {
        var updatedChecklistIds: Set<String> = emptySet()
        var updatedApnSteps: Set<Int> = emptySet()
        _uiState.update { state ->
            val updated = if (stepNumber in state.completedManualApnSteps) {
                state.completedManualApnSteps - stepNumber
            } else {
                state.completedManualApnSteps + stepNumber
            }
            updatedChecklistIds = state.checklist.filter { it.isCompleted }.map { it.id }.toSet()
            updatedApnSteps = updated
            state.copy(completedManualApnSteps = updated, cloudSyncError = null)
        }
        persistProgressToCloud(updatedChecklistIds, updatedApnSteps)
    }

    fun selectApnGuideStep(stepNumber: Int) {
        val maxStep = CricketS25FeSpecs.manualApnGuideSteps.size
        val clamped = stepNumber.coerceIn(1, maxStep)
        _uiState.update { it.copy(currentApnGuideStep = clamped) }
    }

    fun completeApnStepAndAdvance(stepNumber: Int) {
        val maxStep = CricketS25FeSpecs.manualApnGuideSteps.size
        var updatedChecklistIds: Set<String> = emptySet()
        var updatedApnSteps: Set<Int> = emptySet()
        _uiState.update { state ->
            val updated = state.completedManualApnSteps + stepNumber
            updatedChecklistIds = state.checklist.filter { it.isCompleted }.map { it.id }.toSet()
            updatedApnSteps = updated
            val nextStep = (stepNumber + 1).coerceAtMost(maxStep)
            state.copy(
                completedManualApnSteps = updated,
                currentApnGuideStep = nextStep,
                cloudSyncError = null
            )
        }
        persistProgressToCloud(updatedChecklistIds, updatedApnSteps)
    }

    fun toggleEnteredApnField(fieldKey: String) {
        _uiState.update { state ->
            val updated = if (fieldKey in state.enteredApnFieldKeys) {
                state.enteredApnFieldKeys - fieldKey
            } else {
                state.enteredApnFieldKeys + fieldKey
            }
            state.copy(enteredApnFieldKeys = updated)
        }
    }

    fun setAddApnLockedByCarrier(locked: Boolean) {
        _uiState.update { it.copy(isAddApnLockedByCarrier = locked) }
    }

    fun resetApnWizard() {
        var updatedChecklistIds: Set<String> = emptySet()
        _uiState.update { state ->
            updatedChecklistIds = state.checklist.filter { it.isCompleted }.map { it.id }.toSet()
            state.copy(
                completedManualApnSteps = emptySet(),
                currentApnGuideStep = 1,
                enteredApnFieldKeys = emptySet(),
                isAddApnLockedByCarrier = false,
                cloudSyncError = null
            )
        }
        persistProgressToCloud(updatedChecklistIds, emptySet())
    }

    fun toggleUnlockStep(stepNumber: Int) {
        _uiState.update { state ->
            val updated = if (stepNumber in state.completedUnlockSteps) {
                state.completedUnlockSteps - stepNumber
            } else {
                state.completedUnlockSteps + stepNumber
            }
            state.copy(completedUnlockSteps = updated)
        }
    }

    fun toggleEsimStep(stepNumber: Int) {
        _uiState.update { state ->
            val updated = if (stepNumber in state.completedEsimSteps) {
                state.completedEsimSteps - stepNumber
            } else {
                state.completedEsimSteps + stepNumber
            }
            state.copy(completedEsimSteps = updated)
        }
    }

    private fun persistProgressToCloud(
        checklistIds: Set<String>,
        apnSteps: Set<Int>
    ) {
        viewModelScope.launch {
            val result = cloudRepository.saveSetupProgress(checklistIds, apnSteps)
            result.onFailure { error ->
                _uiState.update {
                    it.copy(cloudSyncError = error.localizedMessage ?: "Could not sync progress to cloud")
                }
            }
        }
    }

    fun saveCurrentSnapshotToCloud(note: String?, onComplete: (Result<String>) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingToCloud = true, cloudSyncError = null) }
            val result = cloudRepository.saveSnapshot(
                diagnostics = _uiState.value.diagnostics,
                liveSnapshot = liveTelephonyState.value,
                note = note
            )
            _uiState.update { state ->
                state.copy(
                    isSavingToCloud = false,
                    cloudSyncError = result.exceptionOrNull()?.localizedMessage
                )
            }
            onComplete(result)
        }
    }

    fun updateSnapshotNote(snapshotId: String, note: String, onComplete: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val result = cloudRepository.updateSnapshotNote(snapshotId, note)
            result.onFailure { error ->
                _uiState.update {
                    it.copy(cloudSyncError = error.localizedMessage ?: "Failed to update snapshot note")
                }
            }
            onComplete(result)
        }
    }

    fun deleteSnapshot(snapshotId: String, onComplete: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val result = cloudRepository.deleteSnapshot(snapshotId)
            result.onFailure { error ->
                _uiState.update {
                    it.copy(cloudSyncError = error.localizedMessage ?: "Failed to delete snapshot")
                }
            }
            onComplete(result)
        }
    }

    fun askGemini(prompt: String) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) return

        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            _aiState.value = AiAssistantUiState.Loading
            val reportContext = DiagnosticsReportFormatter.format(
                diagnostics = _uiState.value.diagnostics,
                liveSnapshot = liveTelephonyState.value
            )
            val accumulated = StringBuilder()
            try {
                withTimeout(60_000L) {
                    geminiAssistant.streamAdvice(
                        userPrompt = cleanPrompt,
                        diagnosticsReport = reportContext
                    ).collect { chunkText ->
                        accumulated.append(chunkText)
                        _aiState.value = AiAssistantUiState.Streaming(
                            prompt = cleanPrompt,
                            text = accumulated.toString()
                        )
                    }
                }
                if (accumulated.isNotBlank()) {
                    _aiState.value = AiAssistantUiState.Success(
                        prompt = cleanPrompt,
                        text = accumulated.toString()
                    )
                } else {
                    _aiState.value = AiAssistantUiState.Error(
                        prompt = cleanPrompt,
                        message = "Gemini returned an empty response. Please try again."
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(AI_TAG, "Gemini streaming timed out", e)
                _aiState.value = AiAssistantUiState.Error(
                    prompt = cleanPrompt,
                    message = "Request timed out after 60 seconds. Check your connection and try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AI_TAG, "Firebase AI generation failed", e)
                _aiState.value = AiAssistantUiState.Error(
                    prompt = cleanPrompt,
                    message = e.localizedMessage ?: "Gemini request failed."
                )
            }
        }
    }

    fun cancelGemini() {
        aiJob?.cancel()
        aiJob = null
        val current = _aiState.value
        if (current is AiAssistantUiState.Loading) {
            _aiState.value = AiAssistantUiState.Idle
        } else if (current is AiAssistantUiState.Streaming && current.text.isNotBlank()) {
            _aiState.value = AiAssistantUiState.Success(current.prompt, current.text)
        }
    }

    fun clearAiState() {
        aiJob?.cancel()
        aiJob = null
        _aiState.value = AiAssistantUiState.Idle
    }

    companion object {
        fun provideFactory(
            context: Context,
            @Suppress("UNUSED_PARAMETER") userId: String
        ): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            val firestore = FirebaseFirestore.getInstance(
                appContext.getString(R.string.firestore_database_id)
            )
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MainViewModel(
                        telemetryRepository = DeviceTelemetryRepository(appContext),
                        liveMonitor = LiveTelephonyMonitor(appContext),
                        cloudRepository = DiagnosticsCloudRepository(firestore),
                        geminiAssistant = GeminiSetupAssistant()
                    ) as T
                }
            }
        }
    }
}
