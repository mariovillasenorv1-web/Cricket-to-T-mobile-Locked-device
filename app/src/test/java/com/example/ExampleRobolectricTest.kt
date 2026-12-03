package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.CloudDiagnosticSnapshot
import com.example.data.CloudSetupProgress
import com.example.data.CricketS25FeSpecs
import com.example.data.DeviceDiagnostics
import com.example.data.DeviceTelemetryRepository
import com.example.data.GeminiSetupAssistant
import com.example.data.LiveTelephonyMonitor
import com.example.data.LiveTelephonySnapshot
import com.example.data.SetupCloudDataSource
import com.example.ui.AppTab
import com.example.ui.MainViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class FakeCloudDataSource : SetupCloudDataSource {
    override fun observeSnapshots(): Flow<List<CloudDiagnosticSnapshot>> = flowOf(emptyList())
    override fun observeSetupProgress(): Flow<CloudSetupProgress?> = flowOf(null)
    override suspend fun saveSnapshot(
        diagnostics: DeviceDiagnostics,
        liveSnapshot: LiveTelephonySnapshot?,
        note: String?
    ): Result<String> = Result.success("fake_id")
    override suspend fun updateSnapshotNote(snapshotId: String, note: String): Result<Unit> = Result.success(Unit)
    override suspend fun deleteSnapshot(snapshotId: String): Result<Unit> = Result.success(Unit)
    override suspend fun saveSetupProgress(
        completedChecklistIds: Set<String>,
        completedApnSteps: Set<Int>
    ): Result<Unit> = Result.success(Unit)
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private fun createViewModel(app: Application): MainViewModel = MainViewModel(
        telemetryRepository = DeviceTelemetryRepository(app),
        liveMonitor = LiveTelephonyMonitor(app),
        cloudRepository = FakeCloudDataSource(),
        geminiAssistant = GeminiSetupAssistant()
    )

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Cricket SIM Setup", appName)
    }

    @Test
    fun `viewModel toggles checklist items and updates progress`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = createViewModel(app)

        assertEquals(0, viewModel.uiState.value.completedStepsCount)
        assertEquals(4, viewModel.uiState.value.totalStepsCount)

        viewModel.toggleChecklistItem("eligibility")
        viewModel.toggleChecklistItem("unlock")

        assertEquals(2, viewModel.uiState.value.completedStepsCount)
        assertEquals(0.5f, viewModel.uiState.value.progressFraction, 0.001f)
    }

    @Test
    fun `viewModel switches navigation tabs and formats Cricket APN summary`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = createViewModel(app)

        viewModel.selectTab(AppTab.CRICKET_APN)
        assertEquals(AppTab.CRICKET_APN, viewModel.uiState.value.selectedTab)

        val apnSummary = CricketS25FeSpecs.formatAllApnAsText()
        assertTrue(apnSummary.contains("APN: ndo"))
        assertTrue(apnSummary.contains("http://mmsc.aiowireless.net"))
        assertTrue(apnSummary.contains("Galaxy A54 5G"))
    }
}
