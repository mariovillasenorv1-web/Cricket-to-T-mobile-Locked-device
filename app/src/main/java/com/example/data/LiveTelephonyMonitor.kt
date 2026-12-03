package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.telephony.CellInfo
import android.telephony.CellSignalStrength
import android.telephony.CellSignalStrengthGsm
import android.telephony.CellSignalStrengthLte
import android.telephony.CellSignalStrengthNr
import android.telephony.CellSignalStrengthWcdma
import android.telephony.PhoneStateListener
import android.telephony.ServiceState
import android.telephony.SignalStrength
import android.telephony.SubscriptionManager
import android.telephony.TelephonyCallback
import android.telephony.TelephonyDisplayInfo
import android.telephony.TelephonyManager
import android.telephony.euicc.EuiccManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CellSignalReading(
    val technology: String,
    val dbm: Int?,
    val asuLevel: Int?,
    val level: Int
)

data class SimSlotSummary(
    val slotIndex: Int,
    val displayName: String,
    val carrierName: String,
    val mccMnc: String,
    val isEmbedded: Boolean,
    val subscriptionId: Int = -1,
    val iccid: String? = null,
    val isIccidRestricted: Boolean = false,
    val isDefaultData: Boolean = false,
    val isDefaultVoice: Boolean = false,
    val isDefaultSms: Boolean = false
)

data class TelephonyLogEvent(
    val timeText: String,
    val source: String,
    val detail: String
)

data class LiveTelephonySnapshot(
    val timestampMs: Long,
    val hasReadPhoneState: Boolean,
    val signalLevel: Int,
    val signalLabel: String,
    val primaryDbm: Int?,
    val primaryAsu: Int?,
    val primaryTechnology: String,
    val cellSignalReadings: List<CellSignalReading>,
    val serviceStateLabel: String,
    val dataStateLabel: String,
    val dataActivityLabel: String,
    val networkTypeLabel: String,
    val isRoaming: Boolean,
    val isCellularTransportActive: Boolean,
    val simStateLabel: String,
    val simOperatorName: String,
    val simOperatorMccMnc: String,
    val simCountryIso: String,
    val networkOperatorName: String,
    val networkOperatorMccMnc: String,
    val networkCountryIso: String,
    val phoneTypeLabel: String,
    val activeModemCount: Int,
    val isEsimEnabled: Boolean,
    val simSlots: List<SimSlotSummary>,
    val recentEvents: List<TelephonyLogEvent>,
    val carrierDisplayName: String = simOperatorName,
    val simCarrierId: Int? = null,
    val primaryIccid: String? = null,
    val isIccidRestricted: Boolean = false,
    val activeProfileLabel: String = "Checking SIM",
    val unlockStatusLabel: String = "Checking Unlock Status",
    val unlockStatusDetail: String = "",
    val isUnlockVerified: Boolean = false,
    val unlockChangeLog: List<TelephonyLogEvent> = emptyList()
)

enum class UnlockVerificationState {
    UNLOCKED_NON_TMOBILE_READY,
    NETWORK_LOCKED_BY_CARRIER,
    TMOBILE_SIM_PENDING_VERIFY,
    NO_SIM_TO_VERIFY,
    ATTENTION_NEEDED
}

object SimUnlockEvaluator {
    private val tmobileMccMncs = setOf(
        "310260", "310240", "310160", "310200", "310210", "310220",
        "310230", "310250", "310270", "310310", "310490", "310660", "310800"
    )

    fun evaluate(
        simStateCode: Int,
        simOperatorCode: String,
        simOperatorName: String
    ): Triple<UnlockVerificationState, String, String> {
        if (simStateCode == TelephonyManager.SIM_STATE_NETWORK_LOCKED) {
            return Triple(
                UnlockVerificationState.NETWORK_LOCKED_BY_CARRIER,
                "Carrier Locked (Modem Rejected SIM)",
                "TelephonyManager reports SIM_STATE_NETWORK_LOCKED. Run T-Mobile Permanent Unlock in Connections → More connection settings → Network unlock."
            )
        }
        if (simStateCode == TelephonyManager.SIM_STATE_ABSENT) {
            return Triple(
                UnlockVerificationState.NO_SIM_TO_VERIFY,
                "No SIM Active",
                "Insert your Cricket SIM or enable a Cricket eSIM to verify that your Samsung modem accepts non-T-Mobile profiles."
            )
        }
        if (simStateCode != TelephonyManager.SIM_STATE_READY) {
            return Triple(
                UnlockVerificationState.ATTENTION_NEEDED,
                "SIM Not Ready",
                "Resolve SIM PIN/PUK or initialization state before confirming unlock status."
            )
        }
        val isTmobile = simOperatorCode in tmobileMccMncs ||
            simOperatorName.contains("t-mobile", ignoreCase = true)
        return if (isTmobile) {
            Triple(
                UnlockVerificationState.TMOBILE_SIM_PENDING_VERIFY,
                "T-Mobile SIM Active",
                "T-Mobile SIM is active. Complete Permanent Unlock now, then insert your Cricket SIM to confirm the modem accepts it without Network Locked."
            )
        } else {
            Triple(
                UnlockVerificationState.UNLOCKED_NON_TMOBILE_READY,
                "Unlocked & Accepted ($simOperatorName)",
                "TelephonyManager reports READY on non-T-Mobile MCC-MNC ($simOperatorCode). Your Samsung modem accepted this SIM profile."
            )
        }
    }
}

object SimIccidFormatter {
    fun mask(iccid: String): String {
        val clean = iccid.trim()
        if (clean.length <= 4) return clean
        return "•••• •••• •••• ${clean.takeLast(4)}"
    }

    fun group(iccid: String): String =
        iccid.trim().chunked(4).joinToString(" ")
}

class LiveTelephonyMonitor(private val context: Context) {

    fun observe(refreshKey: Int = 0): Flow<LiveTelephonySnapshot> = callbackFlow {
        val telephony = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val connectivity = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val hasReadPhoneState = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED

        val events = ArrayDeque<TelephonyLogEvent>()
        val unlockEvents = ArrayDeque<TelephonyLogEvent>()
        val timeFormatter = SimpleDateFormat("HH:mm:ss", Locale.US)

        var lastObservedSimState = telephony?.simState ?: TelephonyManager.SIM_STATE_UNKNOWN
        var lastObservedOperator = telephony?.simOperator?.takeIf { it.isNotBlank() } ?: "—"

        var latestSignalStrength: SignalStrength? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                telephony?.signalStrength
            } catch (_: SecurityException) {
                null
            }
        } else {
            null
        }
        var latestServiceState: ServiceState? = null
        var latestDataState: Int = telephony?.dataState ?: TelephonyManager.DATA_UNKNOWN
        var latestDataActivity: Int = telephony?.dataActivity ?: TelephonyManager.DATA_ACTIVITY_NONE
        var latestDataNetworkType: Int? = if (hasReadPhoneState) {
            readDataNetworkTypeSafe(telephony)
        } else {
            null
        }
        var latestDisplayOverride: Int = TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NONE

        fun appendEvent(source: String, detail: String) {
            val stamp = timeFormatter.format(Date())
            events.addFirst(TelephonyLogEvent(stamp, source, detail))
            while (events.size > 6) {
                events.removeLast()
            }
        }

        fun appendUnlockEvent(source: String, detail: String) {
            val stamp = timeFormatter.format(Date())
            unlockEvents.addFirst(TelephonyLogEvent(stamp, source, detail))
            while (unlockEvents.size > 6) {
                unlockEvents.removeLast()
            }
        }

        val initialUnlockEval = SimUnlockEvaluator.evaluate(
            simStateCode = lastObservedSimState,
            simOperatorCode = lastObservedOperator,
            simOperatorName = telephony?.simOperatorName?.takeIf { it.isNotBlank() } ?: "Not detected"
        )
        appendUnlockEvent("Initial Check", initialUnlockEval.second)

        fun emitCurrentSnapshot() {
            val currentSimState = telephony?.simState ?: TelephonyManager.SIM_STATE_UNKNOWN
            val currentOp = telephony?.simOperator?.takeIf { it.isNotBlank() } ?: "—"
            if (currentSimState != lastObservedSimState || currentOp != lastObservedOperator) {
                val transition = SimUnlockEvaluator.evaluate(
                    simStateCode = currentSimState,
                    simOperatorCode = currentOp,
                    simOperatorName = telephony?.simOperatorName?.takeIf { it.isNotBlank() } ?: "Not detected"
                )
                appendUnlockEvent(
                    "State Change",
                    "${mapSimState(lastObservedSimState)} ($lastObservedOperator) → ${transition.second} ($currentOp)"
                )
                lastObservedSimState = currentSimState
                lastObservedOperator = currentOp
            }

            trySend(
                buildSnapshot(
                    telephony = telephony,
                    connectivity = connectivity,
                    hasReadPhoneState = hasReadPhoneState,
                    signalStrength = latestSignalStrength,
                    serviceState = latestServiceState,
                    dataState = latestDataState,
                    dataActivity = latestDataActivity,
                    dataNetworkType = latestDataNetworkType,
                    displayOverrideType = latestDisplayOverride,
                    events = events.toList(),
                    unlockEvents = unlockEvents.toList()
                )
            )
        }

        appendEvent(
            "Stream",
            if (hasReadPhoneState) "Started (Full Radio + SIM)" else "Started (Signal & Basic SIM)"
        )
        emitCurrentSnapshot()

        val simStateReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val stateExtra = intent?.getStringExtra("ss") ?: "Changed"
                appendEvent("SIM State", "SIM broadcast: $stateExtra")
                appendUnlockEvent("SIM Broadcast", "ACTION_SIM_STATE_CHANGED: $stateExtra")
                emitCurrentSnapshot()
            }
        }
        val simFilter = IntentFilter("android.intent.action.SIM_STATE_CHANGED")
        ContextCompat.registerReceiver(
            context,
            simStateReceiver,
            simFilter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        val networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                appendEvent("Connectivity", "Network available")
                emitCurrentSnapshot()
            }

            override fun onLost(network: Network) {
                appendEvent("Connectivity", "Network lost")
                emitCurrentSnapshot()
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                emitCurrentSnapshot()
            }
        }
        try {
            connectivity?.registerDefaultNetworkCallback(networkCallback)
        } catch (_: SecurityException) {
            // Normal ACCESS_NETWORK_STATE covers this, guard defensively anyway
        } catch (_: RuntimeException) {
            // Guard against OEM callback registration limits
        }

        var registeredCallback: TelephonyCallback? = null
        @Suppress("DEPRECATION")
        var legacyListener: PhoneStateListener? = null

        if (telephony != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val executor = ContextCompat.getMainExecutor(context)
                val callback = if (hasReadPhoneState) {
                    object : TelephonyCallback(),
                        TelephonyCallback.SignalStrengthsListener,
                        TelephonyCallback.DataActivityListener,
                        TelephonyCallback.ServiceStateListener,
                        TelephonyCallback.DataConnectionStateListener,
                        TelephonyCallback.DisplayInfoListener {

                        override fun onSignalStrengthsChanged(signalStrength: SignalStrength) {
                            latestSignalStrength = signalStrength
                            appendEvent("Signal", "Level ${signalStrength.level}/4")
                            emitCurrentSnapshot()
                        }

                        override fun onDataActivity(direction: Int) {
                            latestDataActivity = direction
                            emitCurrentSnapshot()
                        }

                        override fun onServiceStateChanged(serviceState: ServiceState) {
                            latestServiceState = serviceState
                            appendEvent("Service", mapServiceState(serviceState.state))
                            emitCurrentSnapshot()
                        }

                        override fun onDataConnectionStateChanged(state: Int, networkType: Int) {
                            latestDataState = state
                            latestDataNetworkType = networkType
                            appendEvent("Data", "${mapDataState(state)} (${mapNetworkType(networkType)})")
                            emitCurrentSnapshot()
                        }

                        override fun onDisplayInfoChanged(telephonyDisplayInfo: TelephonyDisplayInfo) {
                            latestDataNetworkType = telephonyDisplayInfo.networkType
                            latestDisplayOverride = telephonyDisplayInfo.overrideNetworkType
                            emitCurrentSnapshot()
                        }
                    }
                } else {
                    object : TelephonyCallback(),
                        TelephonyCallback.SignalStrengthsListener,
                        TelephonyCallback.DataActivityListener {

                        override fun onSignalStrengthsChanged(signalStrength: SignalStrength) {
                            latestSignalStrength = signalStrength
                            appendEvent("Signal", "Level ${signalStrength.level}/4")
                            emitCurrentSnapshot()
                        }

                        override fun onDataActivity(direction: Int) {
                            latestDataActivity = direction
                            emitCurrentSnapshot()
                        }
                    }
                }

                try {
                    telephony.registerTelephonyCallback(executor, callback)
                    registeredCallback = callback
                } catch (_: SecurityException) {
                    // Fallback to permission-free SignalStrengthsListener only
                    val fallbackCallback = object : TelephonyCallback(),
                        TelephonyCallback.SignalStrengthsListener {
                        override fun onSignalStrengthsChanged(signalStrength: SignalStrength) {
                            latestSignalStrength = signalStrength
                            appendEvent("Signal", "Level ${signalStrength.level}/4")
                            emitCurrentSnapshot()
                        }
                    }
                    try {
                        telephony.registerTelephonyCallback(executor, fallbackCallback)
                        registeredCallback = fallbackCallback
                    } catch (_: SecurityException) {
                        appendEvent("Stream", "Telephony callback restricted on device")
                        emitCurrentSnapshot()
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                val listener = object : PhoneStateListener() {
                    @Deprecated("Deprecated in Java")
                    override fun onSignalStrengthsChanged(signalStrength: SignalStrength?) {
                        if (signalStrength != null) {
                            latestSignalStrength = signalStrength
                            appendEvent("Signal", "Level ${signalStrength.level}/4")
                            emitCurrentSnapshot()
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onServiceStateChanged(serviceState: ServiceState?) {
                        if (serviceState != null) {
                            latestServiceState = serviceState
                            appendEvent("Service", mapServiceState(serviceState.state))
                            emitCurrentSnapshot()
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onDataConnectionStateChanged(state: Int, networkType: Int) {
                        latestDataState = state
                        latestDataNetworkType = networkType
                        emitCurrentSnapshot()
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onDataActivity(direction: Int) {
                        latestDataActivity = direction
                        emitCurrentSnapshot()
                    }
                }
                @Suppress("DEPRECATION")
                val eventsMask = if (hasReadPhoneState) {
                    PhoneStateListener.LISTEN_SIGNAL_STRENGTHS or
                        PhoneStateListener.LISTEN_SERVICE_STATE or
                        PhoneStateListener.LISTEN_DATA_CONNECTION_STATE or
                        PhoneStateListener.LISTEN_DATA_ACTIVITY
                } else {
                    PhoneStateListener.LISTEN_SIGNAL_STRENGTHS or
                        PhoneStateListener.LISTEN_DATA_ACTIVITY
                }
                try {
                    @Suppress("DEPRECATION")
                    telephony.listen(listener, eventsMask)
                    legacyListener = listener
                } catch (_: SecurityException) {
                    appendEvent("Stream", "PhoneStateListener restricted")
                    emitCurrentSnapshot()
                }
            }
        }

        awaitClose {
            try {
                context.unregisterReceiver(simStateReceiver)
            } catch (_: IllegalArgumentException) {
                // Already unregistered
            }
            try {
                connectivity?.unregisterNetworkCallback(networkCallback)
            } catch (_: IllegalArgumentException) {
                // Already unregistered
            }
            if (telephony != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && registeredCallback != null) {
                    telephony.unregisterTelephonyCallback(registeredCallback)
                } else if (legacyListener != null) {
                    @Suppress("DEPRECATION")
                    telephony.listen(legacyListener, PhoneStateListener.LISTEN_NONE)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun readDataNetworkTypeSafe(telephony: TelephonyManager?): Int? =
        try {
            telephony?.dataNetworkType
        } catch (_: SecurityException) {
            null
        }

    private data class IccidProbeResult(
        val iccid: String?,
        val restricted: Boolean
    )

    @SuppressLint("MissingPermission", "HardwareIds")
    private fun readPrimaryIccidSafe(
        telephony: TelephonyManager?,
        hasReadPhoneState: Boolean,
        slots: List<SimSlotSummary>
    ): IccidProbeResult {
        val slotIccid = slots.firstOrNull { !it.iccid.isNullOrBlank() }?.iccid
        if (!slotIccid.isNullOrBlank()) {
            return IccidProbeResult(slotIccid, restricted = false)
        }
        val simPresent = telephony?.simState != null &&
            telephony.simState != TelephonyManager.SIM_STATE_ABSENT &&
            telephony.simState != TelephonyManager.SIM_STATE_UNKNOWN
        if (!hasReadPhoneState || telephony == null) {
            return IccidProbeResult(iccid = null, restricted = false)
        }
        return try {
            @Suppress("DEPRECATION")
            val serial = telephony.simSerialNumber?.takeIf { it.isNotBlank() }
            if (serial != null) {
                IccidProbeResult(serial, restricted = false)
            } else {
                val anyRestricted = slots.any { it.isIccidRestricted } || simPresent
                IccidProbeResult(iccid = null, restricted = anyRestricted)
            }
        } catch (_: SecurityException) {
            IccidProbeResult(iccid = null, restricted = simPresent)
        }
    }

    @SuppressLint("MissingPermission", "HardwareIds")
    private fun readSubscriptionsSafe(
        telephony: TelephonyManager?,
        hasReadPhoneState: Boolean
    ): List<SimSlotSummary> {
        if (!hasReadPhoneState) return emptyList()
        val subManager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
            ?: return emptyList()

        val defaultDataSubId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            SubscriptionManager.getDefaultDataSubscriptionId()
        } else {
            SubscriptionManager.INVALID_SUBSCRIPTION_ID
        }
        val defaultVoiceSubId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            SubscriptionManager.getDefaultVoiceSubscriptionId()
        } else {
            SubscriptionManager.INVALID_SUBSCRIPTION_ID
        }
        val defaultSmsSubId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            SubscriptionManager.getDefaultSmsSubscriptionId()
        } else {
            SubscriptionManager.INVALID_SUBSCRIPTION_ID
        }

        return try {
            subManager.activeSubscriptionInfoList.orEmpty().map { info ->
                val mccMnc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    listOfNotNull(info.mccString, info.mncString)
                        .joinToString("")
                        .ifBlank { "—" }
                } else {
                    @Suppress("DEPRECATION")
                    "${info.mcc}${info.mnc}".ifBlank { "—" }
                }

                var slotIccidRestricted = false
                val slotIccid = try {
                    @Suppress("DEPRECATION")
                    val fromInfo = info.iccId?.takeIf { it.isNotBlank() }
                    if (fromInfo != null) {
                        fromInfo
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && telephony != null) {
                        @Suppress("DEPRECATION")
                        telephony.createForSubscriptionId(info.subscriptionId)
                            .simSerialNumber
                            ?.takeIf { it.isNotBlank() }
                            .also { if (it == null) slotIccidRestricted = true }
                    } else {
                        slotIccidRestricted = true
                        null
                    }
                } catch (_: SecurityException) {
                    slotIccidRestricted = true
                    null
                }

                SimSlotSummary(
                    slotIndex = info.simSlotIndex + 1,
                    displayName = info.displayName?.toString()?.takeIf { it.isNotBlank() } ?: "SIM ${info.simSlotIndex + 1}",
                    carrierName = info.carrierName?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown",
                    mccMnc = mccMnc,
                    isEmbedded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.isEmbedded else false,
                    subscriptionId = info.subscriptionId,
                    iccid = slotIccid,
                    isIccidRestricted = slotIccid == null && slotIccidRestricted,
                    isDefaultData = info.subscriptionId == defaultDataSubId,
                    isDefaultVoice = info.subscriptionId == defaultVoiceSubId,
                    isDefaultSms = info.subscriptionId == defaultSmsSubId
                )
            }
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    private fun buildSnapshot(
        telephony: TelephonyManager?,
        connectivity: ConnectivityManager?,
        hasReadPhoneState: Boolean,
        signalStrength: SignalStrength?,
        serviceState: ServiceState?,
        dataState: Int,
        dataActivity: Int,
        dataNetworkType: Int?,
        displayOverrideType: Int,
        events: List<TelephonyLogEvent>,
        unlockEvents: List<TelephonyLogEvent>
    ): LiveTelephonySnapshot {
        val readings = extractCellSignalReadings(signalStrength)
        val primaryReading = readings.firstOrNull()
        val level = (signalStrength?.level ?: primaryReading?.level ?: 0).coerceIn(0, 4)
        val signalLabel = when {
            telephony?.simState == TelephonyManager.SIM_STATE_ABSENT && readings.isEmpty() -> "No Signal"
            level == 4 -> "Great"
            level == 3 -> "Good"
            level == 2 -> "Moderate"
            level == 1 -> "Poor"
            else -> if (primaryReading?.dbm != null) "Very Weak" else "No Signal"
        }

        val activeNetwork = connectivity?.activeNetwork
        val caps = connectivity?.getNetworkCapabilities(activeNetwork)
        val isCellularActive = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true

        val serviceLabel = if (serviceState != null) {
            mapServiceState(serviceState.state)
        } else if (!hasReadPhoneState) {
            "Grant permission for ServiceState"
        } else {
            "Awaiting update"
        }

        val networkTypeLabel = when {
            displayOverrideType == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED -> "5G+ / NR Advanced"
            displayOverrideType == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA -> "5G NSA"
            displayOverrideType == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_LTE_CA -> "4G LTE+"
            displayOverrideType == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_LTE_ADVANCED_PRO -> "4G LTE Adv Pro"
            dataNetworkType != null && dataNetworkType != TelephonyManager.NETWORK_TYPE_UNKNOWN ->
                mapNetworkType(dataNetworkType)
            primaryReading != null -> primaryReading.technology
            else -> if (hasReadPhoneState) "Unknown" else "Unavailable"
        }

        val modemCount = if (telephony != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) telephony.activeModemCount
            else @Suppress("DEPRECATION") telephony.phoneCount
        } else {
            0
        }

        val isEsimEnabled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val euicc = context.getSystemService(Context.EUICC_SERVICE) as? EuiccManager
            euicc?.isEnabled == true
        } else {
            false
        }

        val serviceOperatorName = if (serviceState != null) {
            serviceState.operatorAlphaLong?.takeIf { it.isNotBlank() }
        } else {
            null
        }
        val serviceOperatorNumeric = if (serviceState != null) {
            serviceState.operatorNumeric?.takeIf { it.isNotBlank() }
        } else {
            null
        }

        val simOperatorName = telephony?.simOperatorName?.takeIf { it.isNotBlank() } ?: "Not detected"
        val carrierId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && telephony != null) {
            telephony.simCarrierId.takeIf { it != TelephonyManager.UNKNOWN_CARRIER_ID }
        } else {
            null
        }
        val carrierIdName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && telephony != null) {
            telephony.simCarrierIdName?.toString()?.takeIf { it.isNotBlank() }
        } else {
            null
        }
        val simSlots = readSubscriptionsSafe(telephony = telephony, hasReadPhoneState = hasReadPhoneState)
        val primaryIccidResult = readPrimaryIccidSafe(
            telephony = telephony,
            hasReadPhoneState = hasReadPhoneState,
            slots = simSlots
        )
        val dataSlotCarrier = simSlots.firstOrNull { it.isDefaultData }?.carrierName
            ?: simSlots.firstOrNull()?.carrierName
        val resolvedCarrierName = carrierIdName
            ?: dataSlotCarrier?.takeIf { it != "Unknown" }
            ?: simOperatorName.takeIf { it != "Not detected" }
            ?: serviceOperatorName
            ?: telephony?.networkOperatorName?.takeIf { it.isNotBlank() }
            ?: "Not detected"

        val activeProfileLabel = when {
            simSlots.any { it.isEmbedded } && simSlots.any { !it.isEmbedded } -> "Dual SIM (pSIM + eSIM)"
            simSlots.any { it.isEmbedded } -> "eSIM Active"
            simSlots.isNotEmpty() -> "Physical SIM"
            telephony?.simState == TelephonyManager.SIM_STATE_READY -> "SIM Active"
            telephony?.simState == TelephonyManager.SIM_STATE_NETWORK_LOCKED -> "Carrier Locked"
            telephony?.simState == TelephonyManager.SIM_STATE_ABSENT -> "No SIM Active"
            else -> mapSimState(telephony?.simState ?: TelephonyManager.SIM_STATE_UNKNOWN)
        }

        val simStateCode = telephony?.simState ?: TelephonyManager.SIM_STATE_UNKNOWN
        val simMccMnc = telephony?.simOperator?.takeIf { it.isNotBlank() } ?: "—"
        val unlockEval = SimUnlockEvaluator.evaluate(
            simStateCode = simStateCode,
            simOperatorCode = simMccMnc,
            simOperatorName = resolvedCarrierName
        )

        return LiveTelephonySnapshot(
            timestampMs = System.currentTimeMillis(),
            hasReadPhoneState = hasReadPhoneState,
            signalLevel = level,
            signalLabel = signalLabel,
            primaryDbm = primaryReading?.dbm,
            primaryAsu = primaryReading?.asuLevel,
            primaryTechnology = primaryReading?.technology ?: networkTypeLabel,
            cellSignalReadings = readings,
            serviceStateLabel = serviceLabel,
            dataStateLabel = mapDataState(dataState),
            dataActivityLabel = mapDataActivity(dataActivity),
            networkTypeLabel = networkTypeLabel,
            isRoaming = serviceState?.roaming ?: (telephony?.isNetworkRoaming == true),
            isCellularTransportActive = isCellularActive,
            simStateLabel = mapSimState(simStateCode),
            simOperatorName = simOperatorName,
            simOperatorMccMnc = simMccMnc,
            simCountryIso = telephony?.simCountryIso?.uppercase()?.takeIf { it.isNotBlank() } ?: "—",
            networkOperatorName = serviceOperatorName
                ?: telephony?.networkOperatorName?.takeIf { it.isNotBlank() }
                ?: "Not registered",
            networkOperatorMccMnc = serviceOperatorNumeric
                ?: telephony?.networkOperator?.takeIf { it.isNotBlank() }
                ?: "—",
            networkCountryIso = telephony?.networkCountryIso?.uppercase()?.takeIf { it.isNotBlank() } ?: "—",
            phoneTypeLabel = mapPhoneType(telephony?.phoneType ?: TelephonyManager.PHONE_TYPE_NONE),
            activeModemCount = modemCount,
            isEsimEnabled = isEsimEnabled,
            simSlots = simSlots,
            recentEvents = events,
            carrierDisplayName = resolvedCarrierName,
            simCarrierId = carrierId,
            primaryIccid = primaryIccidResult.iccid,
            isIccidRestricted = primaryIccidResult.restricted,
            activeProfileLabel = activeProfileLabel,
            unlockStatusLabel = unlockEval.second,
            unlockStatusDetail = unlockEval.third,
            isUnlockVerified = unlockEval.first == UnlockVerificationState.UNLOCKED_NON_TMOBILE_READY,
            unlockChangeLog = unlockEvents
        )
    }

    private fun extractCellSignalReadings(signalStrength: SignalStrength?): List<CellSignalReading> {
        if (signalStrength == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return emptyList()
        }
        return signalStrength.cellSignalStrengths.map { cell ->
            val tech = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && cell is CellSignalStrengthNr -> "5G NR"
                cell is CellSignalStrengthLte -> "4G LTE"
                cell is CellSignalStrengthWcdma -> "3G WCDMA"
                cell is CellSignalStrengthGsm -> "2G GSM"
                else -> cell.javaClass.simpleName.removePrefix("CellSignalStrength")
            }
            val dbm = cell.dbm.takeIf { it != CellInfo.UNAVAILABLE && it in -150..-20 }
            val asu = cell.asuLevel.takeIf { it != CellInfo.UNAVAILABLE && it in 0..99 }
            CellSignalReading(
                technology = tech,
                dbm = dbm,
                asuLevel = asu,
                level = cell.level.coerceIn(0, 4)
            )
        }
    }

    private fun mapSimState(state: Int): String = when (state) {
        TelephonyManager.SIM_STATE_READY -> "Ready"
        TelephonyManager.SIM_STATE_ABSENT -> "Absent"
        TelephonyManager.SIM_STATE_NETWORK_LOCKED -> "Network Locked"
        TelephonyManager.SIM_STATE_PIN_REQUIRED -> "PIN Required"
        TelephonyManager.SIM_STATE_PUK_REQUIRED -> "PUK Required"
        TelephonyManager.SIM_STATE_NOT_READY -> "Not Ready"
        TelephonyManager.SIM_STATE_PERM_DISABLED -> "Permanently Disabled"
        TelephonyManager.SIM_STATE_CARD_IO_ERROR -> "Card I/O Error"
        TelephonyManager.SIM_STATE_CARD_RESTRICTED -> "Card Restricted"
        else -> "Unknown"
    }

    private fun mapServiceState(state: Int): String = when (state) {
        ServiceState.STATE_IN_SERVICE -> "In Service"
        ServiceState.STATE_OUT_OF_SERVICE -> "Out of Service"
        ServiceState.STATE_EMERGENCY_ONLY -> "Emergency Only"
        ServiceState.STATE_POWER_OFF -> "Radio Off"
        else -> "Unknown"
    }

    private fun mapDataState(state: Int): String = when (state) {
        TelephonyManager.DATA_CONNECTED -> "Connected"
        TelephonyManager.DATA_CONNECTING -> "Connecting"
        TelephonyManager.DATA_DISCONNECTED -> "Disconnected"
        TelephonyManager.DATA_SUSPENDED -> "Suspended"
        TelephonyManager.DATA_DISCONNECTING -> "Disconnecting"
        else -> "Unknown"
    }

    private fun mapDataActivity(activity: Int): String = when (activity) {
        TelephonyManager.DATA_ACTIVITY_IN -> "Receiving (DL)"
        TelephonyManager.DATA_ACTIVITY_OUT -> "Sending (UL)"
        TelephonyManager.DATA_ACTIVITY_INOUT -> "Active (DL + UL)"
        TelephonyManager.DATA_ACTIVITY_DORMANT -> "Dormant"
        TelephonyManager.DATA_ACTIVITY_NONE -> "Idle"
        else -> "Idle"
    }

    private fun mapPhoneType(type: Int): String = when (type) {
        TelephonyManager.PHONE_TYPE_GSM -> "GSM"
        TelephonyManager.PHONE_TYPE_CDMA -> "CDMA"
        TelephonyManager.PHONE_TYPE_SIP -> "SIP"
        TelephonyManager.PHONE_TYPE_NONE -> "None"
        else -> "Unknown"
    }

    private fun mapNetworkType(type: Int): String = when (type) {
        TelephonyManager.NETWORK_TYPE_NR -> "5G NR"
        TelephonyManager.NETWORK_TYPE_LTE -> "4G LTE"
        TelephonyManager.NETWORK_TYPE_HSPAP -> "3G HSPA+"
        TelephonyManager.NETWORK_TYPE_HSPA -> "3G HSPA"
        TelephonyManager.NETWORK_TYPE_HSDPA -> "3G HSDPA"
        TelephonyManager.NETWORK_TYPE_HSUPA -> "3G HSUPA"
        TelephonyManager.NETWORK_TYPE_UMTS -> "3G UMTS"
        TelephonyManager.NETWORK_TYPE_EDGE -> "2G EDGE"
        TelephonyManager.NETWORK_TYPE_GPRS -> "2G GPRS"
        TelephonyManager.NETWORK_TYPE_IWLAN -> "Wi-Fi Calling (IWLAN)"
        else -> "Cellular ($type)"
    }
}
