package com.example

import android.telephony.TelephonyManager
import com.example.data.AdvancedToolsStatus
import com.example.data.CarrierReadiness
import com.example.data.CricketS25FeSpecs
import com.example.data.DeviceDiagnostics
import com.example.data.DiagnosticsReportFormatter
import com.example.data.ShizukuConnectionState
import com.example.data.SimIccidFormatter
import com.example.data.SimUnlockEvaluator
import com.example.data.SupportedSamsungFamily
import com.example.data.UnlockVerificationState
import com.example.data.ZipBundleExporter
import com.example.data.toShizukuConnectionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

class ExampleUnitTest {

    @Test
    fun `supported Samsung A54 5G, S25 FE, and S26 profiles resolve accurately`() {
        assertEquals(3, CricketS25FeSpecs.deviceProfiles.size)

        val a54 = CricketS25FeSpecs.resolveProfileForModel("SM-A546U")
        assertNotNull(a54)
        assertEquals(SupportedSamsungFamily.GALAXY_A54_5G, a54?.family)

        val a54Codename = CricketS25FeSpecs.resolveProfileForModel("Unknown", "a54x")
        assertEquals(SupportedSamsungFamily.GALAXY_A54_5G, a54Codename?.family)

        val s25Fe = CricketS25FeSpecs.resolveProfileForModel("SM-S731U1")
        assertNotNull(s25Fe)
        assertEquals(SupportedSamsungFamily.GALAXY_S25_FE, s25Fe?.family)

        val s26Base = CricketS25FeSpecs.resolveProfileForModel("SM-S942U")
        assertEquals(SupportedSamsungFamily.GALAXY_S26_SERIES, s26Base?.family)

        val s26Ultra = CricketS25FeSpecs.resolveProfileForModel("SM-S948U1")
        assertEquals(SupportedSamsungFamily.GALAXY_S26_SERIES, s26Ultra?.family)
        assertTrue(s26Ultra!!.supported5gBands.any { it.contains("mmWave") })

        assertNull(CricketS25FeSpecs.resolveProfileForModel("Pixel 9 Pro"))
    }

    @Test
    fun `Cricket APN profile and interactive guide steps are configured`() {
        assertEquals(4, CricketS25FeSpecs.defaultChecklist.size)

        val apnSummary = CricketS25FeSpecs.formatAllApnAsText(SupportedSamsungFamily.GALAXY_S26_SERIES.displayTitle)
        assertTrue(apnSummary.contains("Samsung Galaxy S26 Series"))
        assertTrue(apnSummary.contains("APN: ndo"))
        assertTrue(apnSummary.contains("http://mmsc.aiowireless.net"))
        assertTrue(apnSummary.contains("MNC: 150"))

        val manualSteps = CricketS25FeSpecs.manualApnGuideSteps
        assertEquals(7, manualSteps.size)
        assertTrue(manualSteps.all { it.oneUiBreadcrumbs.isNotEmpty() && !it.samsungTip.isNullOrBlank() })
        assertTrue(manualSteps.any { it.highlightFields.contains("APN: ndo") })
        assertTrue(manualSteps.last().oneUiPath.contains("Airplane mode"))
        assertEquals(10, CricketS25FeSpecs.cricketApnFields.size)
        assertTrue(CricketS25FeSpecs.cricketApnFields.any { it.key == "mms_proxy" && it.value == "proxy.aiowireless.net" })
    }

    @Test
    fun `diagnostic report formatter produces readable support summary`() {
        val sample = sampleDiagnostics()

        val fileName = DiagnosticsReportFormatter.suggestedFileName(sample)
        assertTrue(fileName.startsWith("sim-diagnostics-sm-s731u-"))
        assertTrue(fileName.endsWith(".txt"))

        val report = DiagnosticsReportFormatter.format(sample)
        assertTrue(report.contains("Model: SM-S731U"))
        assertTrue(report.contains("Supported Samsung Profile: Samsung Galaxy S25 FE"))
        assertTrue(report.contains("SIM MCC-MNC: 310150"))
        assertTrue(report.contains("eSIM (eUICC) Enabled: Yes"))
    }

    @Test
    fun `zip bundle exporter creates valid archive with diagnostics and APN files`() {
        val sample = sampleDiagnostics(model = "SM-A546U", family = SupportedSamsungFamily.GALAXY_A54_5G)
        val zipName = ZipBundleExporter.suggestedZipFileName(sample)
        assertTrue(zipName.startsWith("cricket-samsung-bundle-sm-a546u-"))
        assertTrue(zipName.endsWith(".zip"))

        val bytes = ZipBundleExporter.createZipBytes(sample, null)
        assertTrue(bytes.isNotEmpty())

        val entryNames = mutableListOf<String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entryNames.add(entry.name)
                entry = zis.nextEntry
            }
        }
        assertTrue(entryNames.contains("diagnostics-report.txt"))
        assertTrue(entryNames.contains("cricket-apn-values.txt"))
        assertTrue(entryNames.contains("cricket-apn-profile.json"))
        assertTrue(entryNames.contains("samsung-unlock-and-apn-guide.txt"))
    }

    @Test
    fun `shizuku connection state and KernelSU-Next status helpers map states accurately`() {
        assertEquals(
            ShizukuConnectionState.CONNECTED_AUTHORIZED,
            toShizukuConnectionState(installed = true, binderAlive = true, permissionGranted = true)
        )
        assertEquals(
            ShizukuConnectionState.CONNECTED_NEEDS_PERMISSION,
            toShizukuConnectionState(installed = true, binderAlive = true, permissionGranted = false)
        )
        assertEquals(
            ShizukuConnectionState.INSTALLED_NOT_RUNNING,
            toShizukuConnectionState(installed = true, binderAlive = false, permissionGranted = false)
        )
        assertEquals(
            ShizukuConnectionState.NOT_INSTALLED,
            toShizukuConnectionState(installed = false, binderAlive = false, permissionGranted = false)
        )

        val ksuNextOnly = AdvancedToolsStatus(kernelSuNextInstalled = true)
        assertTrue(ksuNextOnly.hasAnyKernelSuManager)

        val noManager = AdvancedToolsStatus()
        assertFalse(noManager.hasAnyKernelSuManager)
    }

    @Test
    fun `sim iccid formatter and unlock evaluator handle lock and transition states`() {
        assertEquals("•••• •••• •••• 7890", SimIccidFormatter.mask("8901150234567890"))
        assertEquals("8901 1502 3456 7890", SimIccidFormatter.group("8901150234567890"))

        val locked = SimUnlockEvaluator.evaluate(
            simStateCode = TelephonyManager.SIM_STATE_NETWORK_LOCKED,
            simOperatorCode = "310150",
            simOperatorName = "Cricket"
        )
        assertEquals(UnlockVerificationState.NETWORK_LOCKED_BY_CARRIER, locked.first)

        val tmobile = SimUnlockEvaluator.evaluate(
            simStateCode = TelephonyManager.SIM_STATE_READY,
            simOperatorCode = "310260",
            simOperatorName = "T-Mobile"
        )
        assertEquals(UnlockVerificationState.TMOBILE_SIM_PENDING_VERIFY, tmobile.first)

        val cricketUnlocked = SimUnlockEvaluator.evaluate(
            simStateCode = TelephonyManager.SIM_STATE_READY,
            simOperatorCode = "310150",
            simOperatorName = "Cricket"
        )
        assertEquals(UnlockVerificationState.UNLOCKED_NON_TMOBILE_READY, cricketUnlocked.first)
    }

    private fun sampleDiagnostics(
        model: String = "SM-S731U",
        family: SupportedSamsungFamily = SupportedSamsungFamily.GALAXY_S25_FE
    ) = DeviceDiagnostics(
        manufacturer = "samsung",
        model = model,
        deviceCodeName = "r12q",
        androidVersion = "16",
        sdkInt = 36,
        isTargetS25Fe = family == SupportedSamsungFamily.GALAXY_S25_FE,
        isFactoryUnlockedModel = model.endsWith("U1"),
        simStateCode = 5,
        simStateLabel = "Ready",
        simOperatorName = "Cricket",
        simOperatorCode = "310150",
        simCountryIso = "US",
        networkOperatorName = "Cricket",
        networkOperatorCode = "310150",
        isRoaming = false,
        modemCount = 2,
        isEsimSupported = true,
        activeTransport = "Cellular Data",
        hasValidatedInternet = true,
        readiness = CarrierReadiness.CRICKET_OR_ATT_ACTIVE,
        readinessSummary = "Cricket / AT&T SIM is active and ready.",
        matchedFamily = family,
        matchedProfileTitle = family.displayTitle
    )
}
