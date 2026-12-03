package com.example.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DiagnosticsReportFormatter {

    fun suggestedFileName(diagnostics: DeviceDiagnostics): String {
        val safeModel = diagnostics.model
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifBlank { "android" }
        val dateStamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
        return "sim-diagnostics-$safeModel-$dateStamp.txt"
    }

    fun format(
        diagnostics: DeviceDiagnostics,
        liveSnapshot: LiveTelephonySnapshot? = null
    ): String {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).format(Date())
        return buildString {
            appendLine("=== Cricket SIM Setup - Diagnostic Report ===")
            appendLine("Generated: $timestamp")
            appendLine()
            appendLine("[Device]")
            appendLine("Manufacturer: ${diagnostics.manufacturer}")
            appendLine("Model: ${diagnostics.model}")
            appendLine("Device Codename: ${diagnostics.deviceCodeName}")
            appendLine("Android Version: ${diagnostics.androidVersion} (API ${diagnostics.sdkInt})")
            appendLine(
                "Supported Samsung Profile: ${diagnostics.matchedProfileTitle ?: "Not matched (A54 5G / S25 FE / S26 compatible)"}"
            )
            appendLine("Factory Unlocked (U1): ${if (diagnostics.isFactoryUnlockedModel) "Yes" else "No"}")
            appendLine()
            appendLine("[SIM & Carrier]")
            appendLine("SIM State: ${liveSnapshot?.simStateLabel ?: diagnostics.simStateLabel}")
            appendLine("SIM Operator: ${liveSnapshot?.simOperatorName ?: diagnostics.simOperatorName}")
            appendLine("SIM MCC-MNC: ${liveSnapshot?.simOperatorMccMnc ?: diagnostics.simOperatorCode}")
            appendLine("SIM Country: ${liveSnapshot?.simCountryIso ?: diagnostics.simCountryIso}")
            appendLine("Registered Network: ${liveSnapshot?.networkOperatorName ?: diagnostics.networkOperatorName}")
            appendLine("Network MCC-MNC: ${liveSnapshot?.networkOperatorMccMnc ?: diagnostics.networkOperatorCode}")
            appendLine("Roaming: ${if (liveSnapshot?.isRoaming ?: diagnostics.isRoaming) "Yes" else "No"}")
            appendLine("Active Modems: ${liveSnapshot?.activeModemCount ?: diagnostics.modemCount}")
            appendLine("eSIM (eUICC) Enabled: ${if (liveSnapshot?.isEsimEnabled ?: diagnostics.isEsimSupported) "Yes" else "No"}")
            appendLine()
            appendLine("[Network & Signal]")
            appendLine("Active Transport: ${diagnostics.activeTransport}")
            appendLine("Validated Internet: ${if (diagnostics.hasValidatedInternet) "Yes" else "No"}")
            if (liveSnapshot != null) {
                val dbmText = liveSnapshot.primaryDbm?.let { "$it dBm" } ?: "N/A"
                val asuText = liveSnapshot.primaryAsu?.toString() ?: "N/A"
                appendLine("Signal Strength: ${liveSnapshot.signalLabel} (${liveSnapshot.signalLevel}/4, $dbmText, ASU $asuText)")
                appendLine("Primary Radio Tech: ${liveSnapshot.primaryTechnology}")
                appendLine("Service State: ${liveSnapshot.serviceStateLabel}")
                appendLine("Network Type: ${liveSnapshot.networkTypeLabel}")
                appendLine("Data State: ${liveSnapshot.dataStateLabel}")
                appendLine("Data Activity: ${liveSnapshot.dataActivityLabel}")
                if (liveSnapshot.simSlots.isNotEmpty()) {
                    appendLine()
                    appendLine("[Active SIM / eSIM Slots]")
                    liveSnapshot.simSlots.forEach { slot ->
                        val kind = if (slot.isEmbedded) "eSIM" else "Physical SIM"
                        appendLine("Slot ${slot.slotIndex} ($kind): ${slot.displayName} | ${slot.carrierName} | MCC-MNC ${slot.mccMnc}")
                    }
                }
            }
            appendLine()
            appendLine("[Readiness Assessment]")
            appendLine(diagnostics.readinessSummary)
        }.trimEnd()
    }
}
