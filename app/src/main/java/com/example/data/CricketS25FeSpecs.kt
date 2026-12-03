package com.example.data

enum class SupportedSamsungFamily(
    val shortLabel: String,
    val displayTitle: String,
    val primaryBadge: String
) {
    GALAXY_A54_5G(
        shortLabel = "Galaxy A54 5G",
        displayTitle = "Samsung Galaxy A54 5G",
        primaryBadge = "SM-A546U/U1"
    ),
    GALAXY_S25_FE(
        shortLabel = "Galaxy S25 FE",
        displayTitle = "Samsung Galaxy S25 FE",
        primaryBadge = "SM-S731U/U1"
    ),
    GALAXY_S26_SERIES(
        shortLabel = "Galaxy S26",
        displayTitle = "Samsung Galaxy S26 Series",
        primaryBadge = "SM-S942/946/948"
    )
}

data class SamsungDeviceProfile(
    val family: SupportedSamsungFamily,
    val modelCodes: List<String>,
    val simHardwareNote: String,
    val oneUiUnlockNote: String,
    val supportedLteBands: List<String>,
    val supported5gBands: List<String>
)

data class ChecklistItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val isCompleted: Boolean = false
)

data class ApnField(
    val key: String,
    val label: String,
    val value: String,
    val note: String
)

data class GuideStep(
    val stepNumber: Int,
    val title: String,
    val detail: String,
    val pathHint: String? = null
)

data class ManualApnGuideStep(
    val stepNumber: Int,
    val title: String,
    val oneUiPath: String,
    val instructions: String,
    val highlightFields: List<String> = emptyList(),
    val oneUiBreadcrumbs: List<String> = emptyList(),
    val samsungTip: String? = null
)

object CricketS25FeSpecs {

    const val TARGET_MODEL = "A54 • S25 FE • S26"
    const val TARGET_DEVICE_TITLE = "Samsung Galaxy A54 5G • S25 FE • S26"
    const val CRICKET_BYOD_URL = "https://www.cricketwireless.com/prepaid-phones/bring-your-phone"

    val deviceProfiles: List<SamsungDeviceProfile> = listOf(
        SamsungDeviceProfile(
            family = SupportedSamsungFamily.GALAXY_A54_5G,
            modelCodes = listOf("SM-A546U", "SM-A546U1", "SM-A546V", "SM-A546W", "SM-A546E", "SM-A546B"),
            simHardwareNote = "US SM-A546U / U1 supports 1 physical Nano-SIM + eSIM (Sub-6 5G; international SM-A546B/E models should be checked on Cricket BYOD).",
            oneUiUnlockNote = "Once carrier-unlocked, US A54 5G (SM-A546U) switches carrier CSC automatically on reboot with a Cricket SIM. Supports One UI 5.1 through One UI 7+.",
            supportedLteBands = listOf("B2", "B4", "B5", "B12", "B14 (FirstNet)", "B30", "B66"),
            supported5gBands = listOf("n2", "n5", "n66", "n77 (C-Band)")
        ),
        SamsungDeviceProfile(
            family = SupportedSamsungFamily.GALAXY_S25_FE,
            modelCodes = listOf("SM-S731U", "SM-S731U1", "SM-S731W", "SM-S731B"),
            simHardwareNote = "Supports 1 physical Nano-SIM + eUICC eSIM (Dual SIM standby) with Cricket LTE & Sub-6 / C-Band 5G.",
            oneUiUnlockNote = "Once carrier-unlocked by T-Mobile, US SM-S731U loads Cricket/AT&T multi-CSC configuration automatically after rebooting with a Cricket SIM.",
            supportedLteBands = listOf("B2", "B4", "B5", "B12", "B14 (FirstNet)", "B30", "B66"),
            supported5gBands = listOf("n2", "n5", "n66", "n77 (C-Band)")
        ),
        SamsungDeviceProfile(
            family = SupportedSamsungFamily.GALAXY_S26_SERIES,
            modelCodes = listOf(
                "SM-S942U", "SM-S942U1", "SM-S942B",
                "SM-S946U", "SM-S946U1", "SM-S946B",
                "SM-S948U", "SM-S948U1", "SM-S948B",
                "SM-S941U", "SM-S941U1"
            ),
            simHardwareNote = "Supports Nano-SIM + eSIM and Dual active eSIM with full Cricket/AT&T LTE, Sub-6 5G, C-Band, and US mmWave 5G.",
            oneUiUnlockNote = "Carrier-locked US SM-S94xU models perform a One UI multi-CSC reboot when switching from T-Mobile to Cricket; U1 models are factory unlocked out of the box.",
            supportedLteBands = listOf("B2", "B4", "B5", "B12", "B14 (FirstNet)", "B30", "B66"),
            supported5gBands = listOf("n2", "n5", "n66", "n77 (C-Band)", "n260/n261 (mmWave US)")
        )
    )

    val supportedLteBands = listOf("B2", "B4", "B5", "B12", "B14 (FirstNet)", "B30", "B66")
    val supported5gBands = listOf("n2", "n5", "n66", "n77 (C-Band)", "n260/n261 (S26 mmWave)")

    fun profileFor(family: SupportedSamsungFamily): SamsungDeviceProfile =
        deviceProfiles.first { it.family == family }

    fun resolveProfileForModel(model: String, deviceCodeName: String = ""): SamsungDeviceProfile? {
        val normModel = model.uppercase().trim()
        val normCode = deviceCodeName.uppercase().trim()

        return when {
            normModel.contains("SM-A546") ||
                normModel.contains("A546") ||
                normModel.contains("GALAXY A54") ||
                normCode.startsWith("A54X") -> profileFor(SupportedSamsungFamily.GALAXY_A54_5G)

            normModel.contains("SM-S731") ||
                normModel.contains("S731") ||
                normModel.contains("S25 FE") ||
                normCode.startsWith("R12") -> profileFor(SupportedSamsungFamily.GALAXY_S25_FE)

            normModel.contains("SM-S941") ||
                normModel.contains("SM-S942") ||
                normModel.contains("SM-S946") ||
                normModel.contains("SM-S948") ||
                normModel.contains("SM-S94") ||
                normModel.contains("GALAXY S26") -> profileFor(SupportedSamsungFamily.GALAXY_S26_SERIES)

            else -> null
        }
    }

    val defaultChecklist = listOf(
        ChecklistItem(
            id = "eligibility",
            title = "Confirm carrier unlock eligibility (or U1 unlocked)",
            subtitle = "US carrier units (U) must be paid in full and meet carrier unlock tenure (e.g., 40+ days on T-Mobile). Factory U1 models skip this step."
        ),
        ChecklistItem(
            id = "unlock",
            title = "Run One UI Permanent Network Unlock",
            subtitle = "Settings → Connections → More connection settings → Network unlock → Permanent Unlock (skip if U1 factory unlocked)."
        ),
        ChecklistItem(
            id = "byod_sim",
            title = "Check IMEI & insert Cricket SIM / eSIM",
            subtitle = "Verify IMEI on Cricket BYOD (especially for A54/international variants), then insert Cricket Nano-SIM or add eSIM in SIM Manager."
        ),
        ChecklistItem(
            id = "apn_test",
            title = "Verify Cricket APN, VoLTE, & MMS",
            subtitle = "Apply the 'ndo' APN settings if data/MMS doesn't auto-configure, then test a call and picture message."
        )
    )

    val unlockSteps = listOf(
        GuideStep(
            stepNumber = 1,
            title = "Verify Compatibility & Check Your IMEI",
            detail = "Dial *#06# to view your Galaxy A54 5G, S25 FE, or S26 IMEI. Factory-unlocked US models (ending in U1) are already unlocked; carrier models (U) must be paid off and eligible for carrier unlock.",
            pathHint = "Phone Dialer → *#06#"
        ),
        GuideStep(
            stepNumber = 2,
            title = "Connect to Wi-Fi or Active Carrier Data",
            detail = "Samsung's built-in carrier unlock client contacts your current carrier's authorization servers online. Ensure Wi-Fi or mobile data is connected before requesting unlock.",
            pathHint = "Settings → Connections → Wi-Fi"
        ),
        GuideStep(
            stepNumber = 3,
            title = "Trigger Permanent Unlock in One UI",
            detail = "Open Android Settings on your Galaxy A54 5G, S25 FE, or S26 and request Permanent Unlock. Avoid Temporary Unlock when switching permanently to Cricket Wireless.",
            pathHint = "Settings → Connections → More connection settings → Network unlock → Permanent Unlock"
        ),
        GuideStep(
            stepNumber = 4,
            title = "Restart & Allow Multi-CSC Carrier Switch",
            detail = "Once Permanent Unlock succeeds, power off, insert your Cricket SIM (or add a Cricket eSIM), and restart. US Samsung One UI devices may prompt one reboot to load Cricket/AT&T carrier settings.",
            pathHint = "Settings → Connections → SIM manager"
        )
    )

    val esimActivationSteps = listOf(
        GuideStep(
            stepNumber = 1,
            title = "Open Samsung SIM Manager",
            detail = "On an unlocked Galaxy A54 5G (US), S25 FE, or S26, open SIM Manager to activate a physical Nano-SIM in SIM 1 or add a Cricket eSIM profile.",
            pathHint = "Settings → Connections → SIM manager → Add eSIM"
        ),
        GuideStep(
            stepNumber = 2,
            title = "Scan Cricket eSIM QR Code",
            detail = "Choose 'Scan QR code from service provider' and scan the eSIM activation code provided in your Cricket Wireless order or myCricket portal.",
            pathHint = "Add eSIM → Scan QR code"
        ),
        GuideStep(
            stepNumber = 3,
            title = "Enable VoLTE & Wi-Fi Calling",
            detail = "Cricket operates on AT&T's LTE/5G network and requires VoLTE. Ensure Mobile Data, 5G, and VoLTE are enabled under Mobile Networks.",
            pathHint = "Settings → Connections → Mobile networks"
        )
    )

    val manualApnGuideSteps = listOf(
        ManualApnGuideStep(
            stepNumber = 1,
            title = "Confirm Unlocked Status & Active Cricket SIM",
            oneUiPath = "Settings → Connections → SIM manager",
            instructions = "Make sure your Galaxy A54 5G, S25 FE, or S26 is unlocked and your Cricket physical SIM or eSIM is toggled On and selected as the primary Mobile Data SIM.",
            oneUiBreadcrumbs = listOf("Settings", "Connections", "SIM manager"),
            samsungTip = "If you have two SIMs or dual eSIMs active (such as on Galaxy S26), set Primary SIM / Mobile data to Cricket before editing APNs."
        ),
        ManualApnGuideStep(
            stepNumber = 2,
            title = "Open Access Point Names in One UI",
            oneUiPath = "Settings → Connections → Mobile networks → Access Point Names",
            instructions = "Navigate to Mobile networks and tap Access Point Names, or tap 'Open APN Settings' below to jump directly to Samsung's APN screen.",
            oneUiBreadcrumbs = listOf("Settings", "Connections", "Mobile networks", "Access Point Names"),
            samsungTip = "If you have Dual SIM active, make sure the Cricket SIM tab is selected at the top of the Access Point Names screen."
        ),
        ManualApnGuideStep(
            stepNumber = 3,
            title = "Reset Conflicting APNs (Recommended)",
            oneUiPath = "Access Point Names → ⋮ (Top-right) → Reset to default",
            instructions = "If old carrier profiles are listed or data fails to attach, tap the three-dot menu in the top-right corner and select Reset to default before creating a new entry.",
            oneUiBreadcrumbs = listOf("Access Point Names", "⋮ Menu (Top-right)", "Reset to default"),
            samsungTip = "Resetting clears stale carrier routes (such as fast.t-mobile.com) that can block Cricket MMS or data handoff."
        ),
        ManualApnGuideStep(
            stepNumber = 4,
            title = "Add a New Access Point Profile",
            oneUiPath = "Access Point Names → Add",
            instructions = "Tap Add in the upper-right corner of Samsung's APN screen to open a blank Edit access point form.",
            oneUiBreadcrumbs = listOf("Access Point Names", "Add (Top-right)"),
            samsungTip = "If 'Add' is greyed out and an existing Cricket APN is locked, your SIM already loaded Cricket's carrier bundle—check the selector below."
        ),
        ManualApnGuideStep(
            stepNumber = 5,
            title = "Enter Cricket Wireless Parameters",
            oneUiPath = "Edit access point fields (leave Proxy, Port, Username, Password, Server blank)",
            instructions = "Tap Copy beside each field below and paste into Samsung's Edit access point screen. Check off each row as you finish it.",
            highlightFields = listOf(
                "Name: Cricket",
                "APN: ndo",
                "MMSC: http://mmsc.aiowireless.net",
                "MMS Proxy: proxy.aiowireless.net",
                "MMS Port: 80",
                "APN Type: default,mms,fota,hipri,supl",
                "APN Protocol: IPv4/IPv6"
            ),
            oneUiBreadcrumbs = listOf("Edit access point", "Fill Cricket fields", "Leave Proxy/Port/User/Pass blank"),
            samsungTip = "Do not overwrite MNC if your Cricket SIM automatically pre-filled 410 instead of 150—changing MNC can cause the APN to disappear when saved."
        ),
        ManualApnGuideStep(
            stepNumber = 6,
            title = "Save Profile & Select Radio Button",
            oneUiPath = "⋮ (Top-right) → Save → Tap 'Cricket' radio button",
            instructions = "Important: Samsung One UI will discard changes if you press Back without saving. Tap the three-dot menu, press Save, and tap the radio button next to Cricket.",
            oneUiBreadcrumbs = listOf("⋮ Menu (Top-right)", "Save", "Select Cricket radio button"),
            samsungTip = "Always verify the blue dot / radio button beside 'Cricket' is filled after saving."
        ),
        ManualApnGuideStep(
            stepNumber = 7,
            title = "Cycle Airplane Mode & Verify LTE/5G + MMS",
            oneUiPath = "Quick Settings → Airplane mode (10s) → Wi-Fi Off → Test Data & MMS",
            instructions = "Turn Airplane Mode on for 10 seconds then off. Temporarily turn off Wi-Fi to confirm LTE/5G mobile data loads a webpage, and send a picture message to verify MMS.",
            oneUiBreadcrumbs = listOf("Quick Settings", "Airplane mode (10s)", "Wi-Fi Off", "Test Data & MMS"),
            samsungTip = "If mobile data shows 5G/LTE but picture messages fail, double-check MMSC (http://mmsc.aiowireless.net) and MMS Proxy (proxy.aiowireless.net)."
        )
    )

    val cricketApnFields = listOf(
        ApnField(
            key = "name",
            label = "Name",
            value = "Cricket",
            note = "Display label for the Access Point profile"
        ),
        ApnField(
            key = "apn",
            label = "APN",
            value = "ndo",
            note = "Primary Cricket Wireless LTE/5G data gateway"
        ),
        ApnField(
            key = "mmsc",
            label = "MMSC",
            value = "http://mmsc.aiowireless.net",
            note = "Required for sending and receiving picture/group MMS"
        ),
        ApnField(
            key = "mms_proxy",
            label = "MMS Proxy",
            value = "proxy.aiowireless.net",
            note = "Cricket MMS proxy host"
        ),
        ApnField(
            key = "mms_port",
            label = "MMS Port",
            value = "80",
            note = "Standard HTTP port for Cricket MMS proxy"
        ),
        ApnField(
            key = "mcc",
            label = "MCC",
            value = "310",
            note = "Mobile Country Code (United States) — keep SIM default if auto-filled"
        ),
        ApnField(
            key = "mnc",
            label = "MNC",
            value = "150",
            note = "Cricket/AT&T MNC — do not change if your Cricket SIM auto-fills 410"
        ),
        ApnField(
            key = "apn_type",
            label = "APN Type",
            value = "default,mms,fota,hipri,supl",
            note = "Enables mobile data, MMS, carrier updates, and GPS SUPL"
        ),
        ApnField(
            key = "apn_protocol",
            label = "APN Protocol",
            value = "IPv4/IPv6",
            note = "Dual-stack recommended for Galaxy A54 5G, S25 FE & S26"
        ),
        ApnField(
            key = "apn_roaming_protocol",
            label = "APN Roaming Protocol",
            value = "IPv4",
            note = "Compatibility fallback while roaming"
        )
    )

    fun formatAllApnAsText(deviceLabel: String = TARGET_DEVICE_TITLE): String =
        buildString {
            appendLine("Cricket Wireless APN ($deviceLabel)")
            cricketApnFields.forEach { field ->
                appendLine("${field.label}: ${field.value}")
            }
            appendLine("Proxy / Port / Username / Password / Server: Not set")
        }.trimEnd()
}
