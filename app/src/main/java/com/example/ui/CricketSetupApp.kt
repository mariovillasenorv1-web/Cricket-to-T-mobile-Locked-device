package com.example.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.SettingsEthernet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.SettingsEthernet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.AdvancedToolsBridge
import com.example.data.CricketS25FeSpecs
import com.example.firebase.AuthHelper
import com.example.ui.screens.AiAndCloudScreen
import com.example.ui.screens.ApnSetupScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.LiveTelephonyScreen
import com.example.ui.screens.ManualApnGuideScreen
import com.example.ui.screens.UnlockGuideScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

private data class NavTabItem(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val navItems = listOf(
    NavTabItem(
        tab = AppTab.DIAGNOSTICS,
        labelRes = R.string.nav_diagnostics,
        selectedIcon = Icons.Rounded.NetworkCheck,
        unselectedIcon = Icons.Outlined.NetworkCheck,
        testTag = "nav_tab_diagnostics"
    ),
    NavTabItem(
        tab = AppTab.LIVE_TELEPHONY,
        labelRes = R.string.nav_live_telephony,
        selectedIcon = Icons.Rounded.Sensors,
        unselectedIcon = Icons.Outlined.Sensors,
        testTag = "nav_tab_live_telephony"
    ),
    NavTabItem(
        tab = AppTab.UNLOCK_AND_ESIM,
        labelRes = R.string.nav_unlock_guide,
        selectedIcon = Icons.Rounded.LockOpen,
        unselectedIcon = Icons.Outlined.LockOpen,
        testTag = "nav_tab_unlock"
    ),
    NavTabItem(
        tab = AppTab.CRICKET_APN,
        labelRes = R.string.nav_apn_setup,
        selectedIcon = Icons.Rounded.SettingsEthernet,
        unselectedIcon = Icons.Outlined.SettingsEthernet,
        testTag = "nav_tab_apn"
    ),
    NavTabItem(
        tab = AppTab.AI_AND_CLOUD,
        labelRes = R.string.nav_ai_cloud,
        selectedIcon = Icons.Rounded.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_tab_ai_cloud"
    )
)

@Composable
fun CricketSetupRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val scope = rememberCoroutineScope()

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = user.uid
        key(uid) {
            val vm: MainViewModel = viewModel(
                key = uid,
                factory = MainViewModel.provideFactory(context.applicationContext, uid)
            )
            CricketSetupApp(
                viewModel = vm,
                onSignOut = {
                    AuthHelper.signOut(
                        credentialManager = credentialManager,
                        scope = scope,
                        onBeforeSignOut = { vm.cancelGemini() },
                        onSignOutComplete = { currentUser = Firebase.auth.currentUser }
                    )
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CricketSetupApp(
    viewModel: MainViewModel,
    onSignOut: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val liveSnapshot by viewModel.liveTelephonyState.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val cloudSnapshotsState by viewModel.cloudSnapshotsState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDiagnostics()
                viewModel.refreshAdvancedTools(context)
            }
        }
        val binderReceivedListener = Shizuku.OnBinderReceivedListener {
            viewModel.refreshAdvancedTools(context)
        }
        val binderDeadListener = Shizuku.OnBinderDeadListener {
            viewModel.refreshAdvancedTools(context)
        }
        val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == AdvancedToolsBridge.SHIZUKU_REQUEST_CODE) {
                viewModel.refreshAdvancedTools(context)
                if (grantResult == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    viewModel.runShizukuCheck(context)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        try {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionListener)
        } catch (_: Throwable) {
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            try {
                Shizuku.removeBinderReceivedListener(binderReceivedListener)
                Shizuku.removeBinderDeadListener(binderDeadListener)
                Shizuku.removeRequestPermissionResultListener(permissionListener)
            } catch (_: Throwable) {
            }
        }
    }

    BackHandler(enabled = uiState.selectedTab != AppTab.DIAGNOSTICS) {
        val nextTab = if (uiState.selectedTab == AppTab.APN_GUIDE) {
            AppTab.CRICKET_APN
        } else {
            AppTab.DIAGNOSTICS
        }
        viewModel.selectTab(nextTab)
    }

    fun showMessage(message: String) {
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    fun handleSettingsOutcome(outcome: SettingsLaunchOutcome) {
        when (outcome) {
            SettingsLaunchOutcome.OpenedExact -> Unit
            SettingsLaunchOutcome.OpenedFallback ->
                showMessage(context.getString(R.string.settings_fallback_notice))
            SettingsLaunchOutcome.Unavailable ->
                showMessage(context.getString(R.string.settings_unavailable_notice))
        }
    }

    fun copyAndNotify(ctx: Context, label: String, value: String) {
        SystemNavigationHelper.copyToClipboard(ctx, label, value)
        showMessage(ctx.getString(R.string.copied_feedback, label))
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge
                            )
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = uiState.selectedDeviceFamily.shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                viewModel.refreshDiagnostics()
                                showMessage("Diagnostics refreshed")
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("topbar_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.action_refresh)
                            )
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("topbar_signout_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = stringResource(R.string.action_sign_out)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        navItems.forEach { item ->
                            val selected = uiState.selectedTab == item.tab ||
                                (item.tab == AppTab.CRICKET_APN && uiState.selectedTab == AppTab.APN_GUIDE)
                            val label = stringResource(item.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        navItems.forEach { item ->
                            val selected = uiState.selectedTab == item.tab ||
                                (item.tab == AppTab.CRICKET_APN && uiState.selectedTab == AppTab.APN_GUIDE)
                            val label = stringResource(item.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (uiState.selectedTab) {
                        AppTab.DIAGNOSTICS -> DiagnosticsScreen(
                            uiState = uiState,
                            liveSnapshot = liveSnapshot,
                            onRefresh = {
                                viewModel.refreshDiagnostics()
                                viewModel.refreshAdvancedTools(context)
                                showMessage("Diagnostics refreshed")
                            },
                            onToggleChecklist = viewModel::toggleChecklistItem,
                            onSelectDeviceFamily = viewModel::selectDeviceFamily,
                            onNavigateToTab = viewModel::selectTab,
                            onOpenWirelessSettings = {
                                handleSettingsOutcome(SystemNavigationHelper.openWirelessSettings(context))
                            },
                            onOpenSimStatusSettings = {
                                handleSettingsOutcome(SystemNavigationHelper.openDeviceInfoSettings(context))
                            },
                            onPermissionResult = { granted ->
                                viewModel.resyncLiveTelephony()
                                if (granted) {
                                    showMessage("Full radio & SIM slot telemetry enabled")
                                }
                            },
                            onRefreshAdvancedTools = {
                                viewModel.refreshAdvancedTools(context)
                            },
                            onGrantShizuku = {
                                viewModel.requestShizukuPermission(context) { requested ->
                                    if (!requested) {
                                        showMessage("Start Shizuku service first before requesting permission")
                                    }
                                }
                            },
                            onVerifyShizuku = {
                                viewModel.runShizukuCheck(context)
                            },
                            onOpenShizuku = {
                                AdvancedToolsBridge.openPackageOrUrl(
                                    context = context,
                                    packageName = AdvancedToolsBridge.SHIZUKU_PACKAGE,
                                    fallbackUrl = AdvancedToolsBridge.SHIZUKU_INFO_URL
                                )
                            },
                            onRunKernelSuNext = {
                                viewModel.runKernelSuNextCheck(context)
                            },
                            onOpenKernelSuNext = {
                                AdvancedToolsBridge.openPackageOrUrl(
                                    context = context,
                                    packageName = AdvancedToolsBridge.KERNELSU_NEXT_PACKAGE,
                                    fallbackUrl = AdvancedToolsBridge.KERNELSU_NEXT_INFO_URL
                                )
                            },
                            onCopyValue = { label, value ->
                                copyAndNotify(context, label, value)
                            },
                            onCopyReport = { report ->
                                copyAndNotify(context, "Diagnostic report", report)
                            },
                            onReportSaved = { savedFileName ->
                                showMessage(
                                    if (savedFileName != null) "Downloaded to Downloads: $savedFileName"
                                    else "Could not save diagnostic report"
                                )
                            }
                        )

                        AppTab.LIVE_TELEPHONY -> LiveTelephonyScreen(
                            diagnostics = uiState.diagnostics,
                            snapshot = liveSnapshot,
                            advancedTools = uiState.advancedTools,
                            isRefreshing = uiState.isRefreshing,
                            onResyncStream = {
                                viewModel.resyncLiveTelephony()
                                viewModel.refreshAdvancedTools(context)
                                showMessage("Telephony stream re-synced")
                            },
                            onPermissionResult = { granted ->
                                viewModel.resyncLiveTelephony()
                                if (granted) {
                                    showMessage("Full radio & SIM slot telemetry enabled")
                                }
                            },
                            onRefreshAdvancedTools = {
                                viewModel.refreshAdvancedTools(context)
                            },
                            onGrantShizuku = {
                                viewModel.requestShizukuPermission(context) { requested ->
                                    if (!requested) {
                                        showMessage("Start Shizuku service first before requesting permission")
                                    }
                                }
                            },
                            onRunShizukuCheck = {
                                viewModel.runShizukuCheck(context)
                            },
                            onRunKernelSuNextCheck = {
                                viewModel.runKernelSuNextCheck(context)
                            },
                            onCopyValue = { label, value ->
                                copyAndNotify(context, label, value)
                            },
                            onOpenSimStatusSettings = {
                                handleSettingsOutcome(SystemNavigationHelper.openDeviceInfoSettings(context))
                            },
                            onCopyReport = { report ->
                                copyAndNotify(context, "Diagnostic report", report)
                            },
                            onReportSaved = { savedFileName ->
                                showMessage(
                                    if (savedFileName != null) "Downloaded to Downloads: $savedFileName"
                                    else "Could not save diagnostic report"
                                )
                            }
                        )

                        AppTab.UNLOCK_AND_ESIM -> UnlockGuideScreen(
                            diagnostics = uiState.diagnostics,
                            liveSnapshot = liveSnapshot,
                            selectedDeviceFamily = uiState.selectedDeviceFamily,
                            completedUnlockSteps = uiState.completedUnlockSteps,
                            completedEsimSteps = uiState.completedEsimSteps,
                            isRefreshing = uiState.isRefreshing,
                            onToggleUnlockStep = viewModel::toggleUnlockStep,
                            onToggleEsimStep = viewModel::toggleEsimStep,
                            onRefreshUnlockState = {
                                viewModel.refreshDiagnostics()
                                showMessage("Unlock & SIM status refreshed")
                            },
                            onOpenWirelessSettings = {
                                handleSettingsOutcome(SystemNavigationHelper.openWirelessSettings(context))
                            },
                            onOpenMobileNetworkSettings = {
                                handleSettingsOutcome(SystemNavigationHelper.openMobileNetworkSettings(context))
                            },
                            onOpenDeviceInfoSettings = {
                                handleSettingsOutcome(SystemNavigationHelper.openDeviceInfoSettings(context))
                            },
                            onDialImei = {
                                if (!SystemNavigationHelper.openImeiDialer(context)) {
                                    showMessage("Dialer not available on this device")
                                }
                            },
                            onOpenCricketByod = {
                                if (!SystemNavigationHelper.openWebUrl(context, CricketS25FeSpecs.CRICKET_BYOD_URL)) {
                                    showMessage("Browser not available on this device")
                                }
                            }
                        )

                        AppTab.CRICKET_APN -> ApnSetupScreen(
                            selectedDeviceFamily = uiState.selectedDeviceFamily,
                            completedGuideStepsCount = uiState.completedManualApnSteps.size,
                            totalGuideStepsCount = CricketS25FeSpecs.manualApnGuideSteps.size,
                            currentGuideStepNumber = uiState.currentApnGuideStep,
                            onOpenApnSettings = {
                                handleSettingsOutcome(SystemNavigationHelper.openApnSettings(context))
                            },
                            onCopyField = { label, value ->
                                copyAndNotify(context, label, value)
                            },
                            onCopyAllApn = {
                                copyAndNotify(
                                    context,
                                    "Cricket APN profile",
                                    CricketS25FeSpecs.formatAllApnAsText(uiState.selectedDeviceFamily.displayTitle)
                                )
                            },
                            onOpenManualGuide = {
                                viewModel.selectTab(AppTab.APN_GUIDE)
                            }
                        )

                        AppTab.APN_GUIDE -> ManualApnGuideScreen(
                            diagnostics = uiState.diagnostics,
                            liveSnapshot = liveSnapshot,
                            selectedDeviceFamily = uiState.selectedDeviceFamily,
                            completedSteps = uiState.completedManualApnSteps,
                            currentStepNumber = uiState.currentApnGuideStep,
                            enteredApnFieldKeys = uiState.enteredApnFieldKeys,
                            isAddApnLockedByCarrier = uiState.isAddApnLockedByCarrier,
                            isRefreshing = uiState.isRefreshing,
                            onSelectStep = viewModel::selectApnGuideStep,
                            onToggleStep = viewModel::toggleManualApnStep,
                            onCompleteStepAndAdvance = viewModel::completeApnStepAndAdvance,
                            onToggleEnteredField = viewModel::toggleEnteredApnField,
                            onSetAddApnLocked = viewModel::setAddApnLockedByCarrier,
                            onResetWizard = {
                                viewModel.resetApnWizard()
                                showMessage("APN walkthrough progress reset")
                            },
                            onRefreshDiagnostics = {
                                viewModel.refreshDiagnostics()
                                showMessage("SIM & link diagnostics refreshed")
                            },
                            onOpenWirelessSettings = {
                                handleSettingsOutcome(SystemNavigationHelper.openWirelessSettings(context))
                            },
                            onOpenMobileNetworkSettings = {
                                handleSettingsOutcome(SystemNavigationHelper.openMobileNetworkSettings(context))
                            },
                            onOpenApnSettings = {
                                handleSettingsOutcome(SystemNavigationHelper.openApnSettings(context))
                            },
                            onCopyField = { label, value ->
                                copyAndNotify(context, label, value)
                            },
                            onCopyAllApn = {
                                copyAndNotify(
                                    context,
                                    "Cricket APN profile",
                                    CricketS25FeSpecs.formatAllApnAsText(uiState.selectedDeviceFamily.displayTitle)
                                )
                            },
                            onNavigateToApnValues = {
                                viewModel.selectTab(AppTab.CRICKET_APN)
                            },
                            onNavigateToLiveTelephony = {
                                viewModel.selectTab(AppTab.LIVE_TELEPHONY)
                            }
                        )

                        AppTab.AI_AND_CLOUD -> AiAndCloudScreen(
                            diagnostics = uiState.diagnostics,
                            liveSnapshot = liveSnapshot,
                            aiState = aiState,
                            cloudSnapshotsState = cloudSnapshotsState,
                            isSavingToCloud = uiState.isSavingToCloud,
                            cloudSyncError = uiState.cloudSyncError,
                            onAskGemini = viewModel::askGemini,
                            onCancelGemini = viewModel::cancelGemini,
                            onClearAi = viewModel::clearAiState,
                            onSaveSnapshot = { note ->
                                viewModel.saveCurrentSnapshotToCloud(note) { result ->
                                    showMessage(
                                        if (result.isSuccess) "Saved diagnostic snapshot to cloud"
                                        else "Cloud save failed: ${result.exceptionOrNull()?.localizedMessage ?: "Unknown error"}"
                                    )
                                }
                            },
                            onUpdateNote = { snapshotId, note ->
                                viewModel.updateSnapshotNote(snapshotId, note) { result ->
                                    showMessage(
                                        if (result.isSuccess) "Updated cloud snapshot note"
                                        else "Could not update note"
                                    )
                                }
                            },
                            onDeleteSnapshot = { snapshotId ->
                                viewModel.deleteSnapshot(snapshotId) { result ->
                                    showMessage(
                                        if (result.isSuccess) "Deleted snapshot from cloud"
                                        else "Could not delete snapshot"
                                    )
                                }
                            },
                            onCopyText = { label, text ->
                                copyAndNotify(context, label, text)
                            },
                            onBundleSaved = { savedZipName ->
                                showMessage(
                                    if (savedZipName != null) "Downloaded .zip bundle: $savedZipName"
                                    else "Could not save .zip setup bundle"
                                )
                            },
                            onShowMessage = ::showMessage
                        )
                    }
                }
            }
        }
    }
}
