package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.telephony.TelephonyManager
import android.telephony.euicc.EuiccManager

enum class CarrierReadiness {
    CRICKET_OR_ATT_ACTIVE,
    TMOBILE_SIM_ACTIVE,
    SIM_NETWORK_LOCKED,
    NO_SIM_DETECTED,
    OTHER_SIM_READY,
    SIM_NEEDS_ATTENTION
}

data class DeviceDiagnostics(
    val manufacturer: String,
    val model: String,
    val deviceCodeName: String,
    val androidVersion: String,
    val sdkInt: Int,
    val isTargetS25Fe: Boolean,
    val isFactoryUnlockedModel: Boolean,
    val simStateCode: Int,
    val simStateLabel: String,
    val simOperatorName: String,
    val simOperatorCode: String,
    val simCountryIso: String,
    val networkOperatorName: String,
    val networkOperatorCode: String,
    val isRoaming: Boolean,
    val modemCount: Int,
    val isEsimSupported: Boolean,
    val activeTransport: String,
    val hasValidatedInternet: Boolean,
    val readiness: CarrierReadiness,
    val readinessSummary: String,
    val matchedFamily: SupportedSamsungFamily? = null,
    val matchedProfileTitle: String? = null,
    val isInternationalVariant: Boolean = false
) {
    val isSupportedTargetDevice: Boolean
        get() = matchedFamily != null
}

class DeviceTelemetryRepository(private val context: Context) {

    fun readDiagnostics(): DeviceDiagnostics {
        val manufacturer = Build.MANUFACTURER.orEmpty().ifBlank { "Unknown" }
        val model = Build.MODEL.orEmpty().ifBlank { "Unknown" }
        val deviceCode = Build.DEVICE.orEmpty().ifBlank { "Unknown" }
        val androidVersion = Build.VERSION.RELEASE.orEmpty().ifBlank { "Unknown" }
        val sdkInt = Build.VERSION.SDK_INT

        val normalizedModel = model.uppercase().trim()
        val matchedProfile = CricketS25FeSpecs.resolveProfileForModel(
            model = normalizedModel,
            deviceCodeName = deviceCode
        )
        val matchedFamily = matchedProfile?.family
        val isTargetS25Fe = matchedFamily == SupportedSamsungFamily.GALAXY_S25_FE
        val isFactoryUnlockedModel = normalizedModel.startsWith("SM-") && normalizedModel.endsWith("U1")
        val isInternationalVariant = matchedFamily != null &&
            normalizedModel.startsWith("SM-") &&
            (normalizedModel.endsWith("B") || normalizedModel.endsWith("E") || normalizedModel.endsWith("F"))

        val telephony = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val simStateCode = telephony?.simState ?: TelephonyManager.SIM_STATE_UNKNOWN
        val simStateLabel = mapSimState(simStateCode)
        val simOperatorName = telephony?.simOperatorName?.takeIf { it.isNotBlank() } ?: "Not detected"
        val simOperatorCode = telephony?.simOperator?.takeIf { it.isNotBlank() } ?: "—"
        val simCountryIso = telephony?.simCountryIso?.uppercase()?.takeIf { it.isNotBlank() } ?: "—"
        val networkOperatorName = telephony?.networkOperatorName?.takeIf { it.isNotBlank() } ?: "Not registered"
        val networkOperatorCode = telephony?.networkOperator?.takeIf { it.isNotBlank() } ?: "—"
        val isRoaming = telephony?.isNetworkRoaming ?: false

        val modemCount = if (telephony != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                telephony.activeModemCount
            } else {
                @Suppress("DEPRECATION")
                telephony.phoneCount
            }
        } else {
            0
        }

        val isEsimSupported = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val euicc = context.getSystemService(Context.EUICC_SERVICE) as? EuiccManager
            euicc?.isEnabled == true
        } else {
            false
        }

        val connectivity = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = connectivity?.activeNetwork
        val capabilities = connectivity?.getNetworkCapabilities(activeNetwork)
        val activeTransport = when {
            capabilities == null -> "Offline"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular Data"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Connected"
        }
        val hasValidatedInternet = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true

        val (readiness, summary) = evaluateReadiness(
            simStateCode = simStateCode,
            simOperatorCode = simOperatorCode,
            simOperatorName = simOperatorName
        )

        return DeviceDiagnostics(
            manufacturer = manufacturer,
            model = model,
            deviceCodeName = deviceCode,
            androidVersion = androidVersion,
            sdkInt = sdkInt,
            isTargetS25Fe = isTargetS25Fe,
            isFactoryUnlockedModel = isFactoryUnlockedModel,
            simStateCode = simStateCode,
            simStateLabel = simStateLabel,
            simOperatorName = simOperatorName,
            simOperatorCode = simOperatorCode,
            simCountryIso = simCountryIso,
            networkOperatorName = networkOperatorName,
            networkOperatorCode = networkOperatorCode,
            isRoaming = isRoaming,
            modemCount = modemCount,
            isEsimSupported = isEsimSupported,
            activeTransport = activeTransport,
            hasValidatedInternet = hasValidatedInternet,
            readiness = readiness,
            readinessSummary = summary,
            matchedFamily = matchedFamily,
            matchedProfileTitle = matchedFamily?.displayTitle,
            isInternationalVariant = isInternationalVariant
        )
    }

    private fun mapSimState(state: Int): String = when (state) {
        TelephonyManager.SIM_STATE_READY -> "Ready"
        TelephonyManager.SIM_STATE_ABSENT -> "No SIM Active"
        TelephonyManager.SIM_STATE_NETWORK_LOCKED -> "Network Locked"
        TelephonyManager.SIM_STATE_PIN_REQUIRED -> "PIN Required"
        TelephonyManager.SIM_STATE_PUK_REQUIRED -> "PUK Required"
        TelephonyManager.SIM_STATE_NOT_READY -> "Initializing"
        TelephonyManager.SIM_STATE_PERM_DISABLED -> "Permanently Disabled"
        TelephonyManager.SIM_STATE_CARD_IO_ERROR -> "Card I/O Error"
        TelephonyManager.SIM_STATE_CARD_RESTRICTED -> "Card Restricted"
        else -> "Unknown"
    }

    private fun evaluateReadiness(
        simStateCode: Int,
        simOperatorCode: String,
        simOperatorName: String
    ): Pair<CarrierReadiness, String> {
        if (simStateCode == TelephonyManager.SIM_STATE_NETWORK_LOCKED) {
            return CarrierReadiness.SIM_NETWORK_LOCKED to
                "The modem rejected the current SIM because a carrier lock is active. Complete T-Mobile's official Network Unlock before using Cricket."
        }
        if (simStateCode == TelephonyManager.SIM_STATE_ABSENT) {
            return CarrierReadiness.NO_SIM_DETECTED to
                "No active physical SIM or eSIM profile is currently registered. Insert a Cricket SIM or add your Cricket eSIM in SIM Manager once unlocked."
        }
        if (simStateCode != TelephonyManager.SIM_STATE_READY) {
            return CarrierReadiness.SIM_NEEDS_ATTENTION to
                "SIM state is '${mapSimState(simStateCode)}'. Resolve SIM readiness in Settings before configuring Cricket APNs."
        }

        val tmobileMccMncs = setOf("310260", "310240", "310160", "310200", "310210", "310220", "310230", "310250", "310270", "310310", "310490", "310660", "310800")
        val cricketAttMccMncs = setOf("310150", "310410", "310170", "310070", "310560", "310680", "311180")
        val lowerName = simOperatorName.lowercase()

        return when {
            simOperatorCode in cricketAttMccMncs || lowerName.contains("cricket") || lowerName.contains("aio") -> {
                CarrierReadiness.CRICKET_OR_ATT_ACTIVE to
                    "Cricket / AT&T SIM is active and ready. Verify the Cricket 'ndo' APN profile on the Cricket APN tab if data or MMS is not working."
            }
            simOperatorCode in tmobileMccMncs || lowerName.contains("t-mobile") -> {
                CarrierReadiness.TMOBILE_SIM_ACTIVE to
                    "T-Mobile SIM is currently active. Use this connection or Wi-Fi to run T-Mobile's Permanent Unlock in Connections → More connection settings → Network unlock."
            }
            else -> {
                CarrierReadiness.OTHER_SIM_READY to
                    "SIM ($simOperatorName / $simOperatorCode) is ready. Check Cricket BYOD compatibility and APN configuration if switching to Cricket."
            }
        }
    }
}
