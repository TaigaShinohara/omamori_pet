package com.omamoripet.mobile

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeIn
import com.omamoripet.mobile.ui.components.LivePaperScene
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.omamoripet.mobile.data.MobileDemoMode
import com.omamoripet.mobile.data.PendingFeelingActivity
import com.omamoripet.mobile.data.WatchSetupStep
import com.omamoripet.mobile.data.pendingFeelingActivity
import com.omamoripet.mobile.sync.runWatchConnectionRefresh
import com.omamoripet.mobile.ui.screens.BreathingMobileScreen
import com.omamoripet.mobile.ui.screens.HistoryMobileScreen
import com.omamoripet.mobile.ui.screens.FeelingDetailScreen
import com.omamoripet.mobile.ui.screens.ExpandedHomeWidth
import com.omamoripet.mobile.ui.screens.HomeMobileScreen
import com.omamoripet.mobile.ui.screens.OnboardingScreen
import com.omamoripet.mobile.ui.screens.SettingsHealthScreen
import com.omamoripet.mobile.ui.screens.SettingsMobileScreen
import com.omamoripet.mobile.ui.screens.SettingsSampleScreen
import com.omamoripet.mobile.ui.screens.WatchSetupScreen
import com.omamoripet.mobile.ui.theme.LocalAnimationsEnabled
import com.omamoripet.mobile.ui.theme.OmamoriM3Theme
import com.omamoripet.shared.model.CURRENT_ONBOARDING_VERSION
import com.omamoripet.shared.model.OnboardingAnswers
import com.omamoripet.shared.model.PetVisualState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private const val SETTINGS_HEALTH_ROUTE = "settings/health"
private const val SETTINGS_SAMPLES_ROUTE = "settings/samples"
private const val WATCH_SETUP_ROUTE = "watch_setup"
private val TOP_LEVEL_HIDDEN_ROUTES =
    setOf("breathing", "feeling/{id}", SETTINGS_HEALTH_ROUTE, SETTINGS_SAMPLES_ROUTE, WATCH_SETUP_ROUTE)

/** 「ウォッチをつなぐ」画面を開いている間の確かめ直し。ウォッチ側の操作が済めば画面が進む。 */
private const val WATCH_SETUP_CHECK_INTERVAL_MS = 5_000L
private const val PIXEL_WATCH_APP = "com.google.android.apps.wear.companion"

private data class OnboardingGateState(
    val isOnboardingLoaded: Boolean,
    val completedOnboardingVersion: Int,
    val onboardingAnswers: OnboardingAnswers,
    val breathingHapticsEnabled: Boolean
)

private data class BreathingRouteState(
    val hapticsEnabled: Boolean,
    val isFirstBreathing: Boolean,
    val simulated: Boolean,
    val visualState: PetVisualState
)

private enum class TopDestination(
    val route: String,
    val labelRes: Int,
    val titleRes: Int,
    @param:DrawableRes val selectedIconRes: Int,
    @param:DrawableRes val unselectedIconRes: Int
) {
    NOW(
        route = "now",
        labelRes = R.string.nav_now,
        titleRes = R.string.app_name,
        selectedIconRes = R.drawable.ic_home_rounded,
        unselectedIconRes = R.drawable.ic_home_outlined
    ),
    HISTORY(
        route = "history",
        labelRes = R.string.nav_history,
        titleRes = R.string.history_title,
        selectedIconRes = R.drawable.ic_history_rounded,
        unselectedIconRes = R.drawable.ic_history_outlined
    ),
    SETTINGS(
        route = "settings",
        labelRes = R.string.nav_settings,
        titleRes = R.string.nav_settings,
        selectedIconRes = R.drawable.ic_settings_rounded,
        unselectedIconRes = R.drawable.ic_settings_outlined
    )
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = (application as OmamoriMobileApplication).repository

        setContent {
            OmamoriM3Theme {
                LivePaperScene { OmamoriMobileRoot(repository = repository) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OmamoriMobileRoot(repository: com.omamoripet.mobile.data.MobileRepository) {
    val initialGate = remember(repository) {
        val s = repository.uiState.value
        OnboardingGateState(
            isOnboardingLoaded = s.isOnboardingLoaded,
            completedOnboardingVersion = s.completedOnboardingVersion,
            onboardingAnswers = s.onboardingAnswers,
            breathingHapticsEnabled = s.preferences.breathingHapticsEnabled
        )
    }
    val gateFlow = remember(repository) {
        repository.uiState
            .map { s ->
                OnboardingGateState(
                    isOnboardingLoaded = s.isOnboardingLoaded,
                    completedOnboardingVersion = s.completedOnboardingVersion,
                    onboardingAnswers = s.onboardingAnswers,
                    breathingHapticsEnabled = s.preferences.breathingHapticsEnabled
                )
            }
            .distinctUntilChanged()
    }
    val gateState by gateFlow.collectAsStateWithLifecycle(initialValue = initialGate)
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val animationsEnabled = LocalAnimationsEnabled.current
    var forceShowOnboarding by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var pendingOpenBreathing by remember { mutableStateOf(false) }
    var pendingTryLaterMessage by remember { mutableStateOf(false) }

    LaunchedEffect(lifecycleOwner, repository) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            // ON_START で 1 回＋時計の接続・切断の通知＋90 秒の保険（15 秒ポーリングから変更）。
            runWatchConnectionRefresh(
                changes = repository.watchCapabilityChanges()
            ) { repository.refreshWatchConnection() }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                repository.refreshRecentFeelingHealth()
                scope.launch {
                    repository.refreshHealthConnect()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val hcLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) {
        repository.markHealthConnectPermissionAttempted()
        scope.launch { repository.refreshHealthConnect() }
    }
    // 設定画面の「読み取り」はまとめて尋ねる。どの分も一度尋ねた扱いにする
    val healthDataLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) {
        repository.markHealthConnectPermissionAttempted()
        repository.markFeelingHealthPermissionAttempted()
        repository.markReservePermissionAttempted()
        // 睡眠・歩数・心拍は気持ちの記録にも使うので、直近の記録も読み直す
        repository.refreshRecentFeelingHealth(force = true)
        scope.launch { repository.refreshHealthConnect() }
    }
    val feelingPeriodLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) {
        repository.markPeriodPermissionAttempted()
        repository.refreshRecentFeelingHealth(force = true)
        scope.launch { repository.refreshHealthConnect() }
    }
    if (!gateState.isOnboardingLoaded) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize()
        ) {}
        return
    }

    val showOnboarding = forceShowOnboarding || gateState.completedOnboardingVersion < CURRENT_ONBOARDING_VERSION
    if (showOnboarding) {
        val initialOnboardingAnswers = remember(forceShowOnboarding, gateState.onboardingAnswers, gateState.breathingHapticsEnabled) {
            gateState.onboardingAnswers.copy(
                hapticChoice = if (gateState.breathingHapticsEnabled) {
                    com.omamoripet.shared.model.OnboardingHapticChoice.WITH_HAPTICS
                } else {
                    com.omamoripet.shared.model.OnboardingHapticChoice.VISUAL_ONLY
                }
            )
        }
        OnboardingScreen(
            analyticsTracker = repository.onboardingAnalytics,
            initialAnswers = initialOnboardingAnswers,
            onFinishToBreathing = { answers ->
                repository.completeOnboarding(answers, CURRENT_ONBOARDING_VERSION)
                pendingOpenBreathing = true
                forceShowOnboarding = false
            },
            onFinishToHome = { answers ->
                repository.completeOnboarding(answers, CURRENT_ONBOARDING_VERSION)
                forceShowOnboarding = false
            },
            onSkip = { answers ->
                if (!forceShowOnboarding) {
                    repository.completeOnboarding(answers, CURRENT_ONBOARDING_VERSION)
                }
                forceShowOnboarding = false
            },
            onTryLater = { answers ->
                if (!forceShowOnboarding) {
                    repository.completeOnboarding(answers, CURRENT_ONBOARDING_VERSION)
                }
                pendingTryLaterMessage = true
                forceShowOnboarding = false
            }
        )
        return
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val showTopLevelNav = currentDestination?.route !in TOP_LEVEL_HIDDEN_ROUTES

    LaunchedEffect(pendingOpenBreathing) {
        if (pendingOpenBreathing) {
            pendingOpenBreathing = false
            navController.navigate("breathing") {
                launchSingleTop = true
            }
        }
    }
    val tryLaterSnackbarText = stringResource(R.string.ob_try_later_snackbar)
    LaunchedEffect(pendingTryLaterMessage) {
        if (pendingTryLaterMessage) {
            pendingTryLaterMessage = false
            snackbarHostState.showSnackbar(tryLaterSnackbarText)
        }
    }
    val currentTopDest = TopDestination.entries.firstOrNull { dest ->
        currentDestination?.hierarchy?.any { it.route == dest.route } == true
    } ?: TopDestination.NOW

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val isExpanded = maxWidth >= ExpandedHomeWidth

        Scaffold(
            modifier = if (showTopLevelNav) {
                Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
            } else {
                Modifier
            },
            topBar = {
                if (showTopLevelNav) {
                    CenterAlignedTopAppBar(
                        title = {
                            AnimatedContent(
                                targetState = currentTopDest.titleRes,
                                transitionSpec = {
                                    if (animationsEnabled) {
                                        fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                                    } else {
                                        EnterTransition.None togetherWith ExitTransition.None
                                    }
                                },
                                label = "topBarTitle"
                            ) { titleRes ->
                                Text(stringResource(titleRes))
                            }
                        },
                        scrollBehavior = scrollBehavior
                    )
                }
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showTopLevelNav && !useRail) {
                    NavigationBar {
                        TopDestination.entries.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            NavigationBarItem(
                                colors = NavigationBarItemDefaults.colors(
                                    indicatorColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    selectedIconColor = MaterialTheme.colorScheme.onTertiaryContainer
                                ),
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(TopDestination.NOW.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        painter = painterResource(if (selected) dest.selectedIconRes else dest.unselectedIconRes),
                                        contentDescription = null
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes), maxLines = 1) }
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
                if (showTopLevelNav && useRail) {
                    NavigationRail {
                        Spacer(Modifier.height(12.dp))
                        TopDestination.entries.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            NavigationRailItem(
                                colors = NavigationRailItemDefaults.colors(
                                    indicatorColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    selectedIconColor = MaterialTheme.colorScheme.onTertiaryContainer
                                ),
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(TopDestination.NOW.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        painter = painterResource(if (selected) dest.selectedIconRes else dest.unselectedIconRes),
                                        contentDescription = null
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes), maxLines = 1) }
                            )
                        }
                    }
                }

                val topEnter = if (animationsEnabled) {
                    fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 40 } +
                        scaleIn(tween(220), initialScale = 0.986f)
                } else EnterTransition.None
                val topExit = if (animationsEnabled) fadeOut(tween(140)) else ExitTransition.None
                val modalEnter = if (animationsEnabled) {
                    fadeIn(tween(240)) + slideInVertically(tween(240)) { it / 12 }
                } else {
                    EnterTransition.None
                }
                val modalExit = if (animationsEnabled) {
                    fadeOut(tween(180)) + slideOutVertically(tween(180)) { it / 12 }
                } else {
                    ExitTransition.None
                }

                val settingsFlow = remember(repository) {
                    repository.uiState.distinctUntilChanged { old, new ->
                        old.preferences == new.preferences &&
                            old.healthConnectAvailability == new.healthConnectAvailability &&
                            old.hasHealthConnectPermission == new.hasHealthConnectPermission &&
                            old.feelingHealthPermissionsGranted == new.feelingHealthPermissionsGranted &&
                            old.hasPeriodPermission == new.hasPeriodPermission &&
                            old.hcPermissionAttempted == new.hcPermissionAttempted &&
                            old.feelingHealthPermissionAttempted == new.feelingHealthPermissionAttempted &&
                            old.periodPermissionAttempted == new.periodPermissionAttempted &&
                            old.reservePermissionsGranted == new.reservePermissionsGranted &&
                            old.reservePermissionsTotal == new.reservePermissionsTotal &&
                            old.reservePermissionAttempted == new.reservePermissionAttempted &&
                            old.signalReviews == new.signalReviews &&
                            old.healthConnectRestingBpm == new.healthConnectRestingBpm &&
                            old.aiBackendStatus == new.aiBackendStatus &&
                            old.isAiPreparing == new.isAiPreparing &&
                            old.aiPrepareFailed == new.aiPrepareFailed &&
                            old.demoMode == new.demoMode &&
                            old.isSimulated == new.isSimulated &&
                            old.hasWatchForAlerts == new.hasWatchForAlerts &&
                            old.needsWatchSetup == new.needsWatchSetup &&
                            old.breathingSessions == new.breathingSessions &&
                            old.calmEvents == new.calmEvents
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = TopDestination.NOW.route,
                    enterTransition = { topEnter },
                    exitTransition = { topExit },
                    popEnterTransition = { topEnter },
                    popExitTransition = { topExit },
                    modifier = Modifier.weight(1f)
                ) {
                    composable(TopDestination.NOW.route) {
                        val uiState by repository.uiState.collectAsStateWithLifecycle()
                        val notConnectedMsg = stringResource(R.string.snackbar_watch_not_connected)
                        val openPhoneAction = stringResource(R.string.snackbar_watch_open_phone)
                        HomeMobileScreen(
                            uiState = uiState,
                            isExpanded = isExpanded,
                            onOpenBreathing = { navController.navigate("breathing") },
                            onTriggerWatchBreathing = {
                                scope.launch {
                                    val sent = repository.triggerWatchBreathing()
                                    if (!sent) {
                                        val result = snackbarHostState.showSnackbar(
                                            message = notConnectedMsg,
                                            actionLabel = openPhoneAction
                                        )
                                        if (result == SnackbarResult.ActionPerformed) {
                                            navController.navigate("breathing")
                                        }
                                    }
                                }
                            },
                            onRefreshAi = { scope.launch { repository.refreshAiAdvice(keepPreviousIfEmpty = true) } },
                            onRequestHealthConnect = {
                                hcLauncher.launch(repository.healthConnectManager.requiredPermissions)
                            },
                            onOpenHealthConnectSettings = { openHealthConnectSettings(context) },
                            onUpdateHealthConnect = { openHealthConnectUpdate(context) },
                            onDismissHealthConnect = { repository.dismissHealthConnectOnHome() },
                            onDismissWatchGuide = { repository.dismissWatchGuideOnHome() },
                            onOpenWatchSetup = { navController.navigate(WATCH_SETUP_ROUTE) },
                            onExitDemo = { repository.setDemoMode(MobileDemoMode.LIVE_WATCH) },
                            onRecordFeeling = repository::recordFeeling,
                            onUndoFeeling = repository::deleteFeeling
                        )
                    }
                    composable(TopDestination.HISTORY.route) {
                        val historyFlow = remember(repository) {
                            repository.uiState.distinctUntilChanged { old, new ->
                                old.breathingSessions == new.breathingSessions &&
                                    old.calmEvents == new.calmEvents &&
                                    old.feelingRecords == new.feelingRecords
                            }
                        }
                        val uiState by historyFlow.collectAsStateWithLifecycle(
                            initialValue = remember(repository) { repository.uiState.value }
                        )
                        HistoryMobileScreen(
                            uiState = uiState,
                            onTryBreathing = { navController.navigate("breathing") },
                            onOpenFeeling = { navController.navigate("feeling/${it.id}") }
                        )
                    }
                    composable("feeling/{id}") { entry ->
                        val recordId = entry.arguments?.getString("id")
                        val detailFlow = remember(repository) {
                            repository.uiState.distinctUntilChanged { old, new ->
                                old.feelingRecords == new.feelingRecords &&
                                    old.breathingSessions == new.breathingSessions &&
                                    old.hasFeelingStepsPermission == new.hasFeelingStepsPermission &&
                                    old.hasFeelingHeartPermission == new.hasFeelingHeartPermission
                            }
                        }
                        val uiState by detailFlow.collectAsStateWithLifecycle(
                            initialValue = remember(repository) { repository.uiState.value }
                        )
                        val record = uiState.feelingRecords.firstOrNull { it.id == recordId }
                        LaunchedEffect(entry, uiState.hasFeelingStepsPermission, uiState.hasFeelingHeartPermission) {
                            if (recordId != null) {
                                entry.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                                    repository.watchFeelingHealth(recordId)
                                }
                            }
                        }
                        FeelingDetailScreen(
                            record = record,
                            pendingActivity = record?.let { uiState.pendingFeelingActivity(it) } ?: PendingFeelingActivity(),
                            breathingSessions = uiState.breathingSessions,
                            onBack = { navController.popBackStack() },
                            showWatchHint = uiState.hasWatchForAlerts,
                            onRemoveContext = repository::removeFeelingContext,
                            onDeleteRecord = { id ->
                                repository.deleteFeeling(id)
                                navController.popBackStack()
                            }
                        )
                    }
                    composable(TopDestination.SETTINGS.route) {
                        val uiState by settingsFlow.collectAsStateWithLifecycle(
                            initialValue = remember(repository) { repository.uiState.value }
                        )
                        SettingsMobileScreen(
                            uiState = uiState,
                            onUpdatePreferences = { repository.updatePreferences(uiState.preferences, it) },
                            onOpenHealthData = {
                                navController.navigate(SETTINGS_HEALTH_ROUTE) { launchSingleTop = true }
                            },
                            onOpenSamples = {
                                navController.navigate(SETTINGS_SAMPLES_ROUTE) { launchSingleTop = true }
                            },
                            onOpenPrivacyRationale = {
                                context.startActivity(Intent(context, PrivacyRationaleActivity::class.java))
                            },
                            onReplayOnboarding = { forceShowOnboarding = true },
                            onOpenWatchSetup = { navController.navigate(WATCH_SETUP_ROUTE) }
                        )
                    }
                    composable(SETTINGS_HEALTH_ROUTE) {
                        val uiState by settingsFlow.collectAsStateWithLifecycle(
                            initialValue = remember(repository) { repository.uiState.value }
                        )
                        SettingsHealthScreen(
                            uiState = uiState,
                            onBack = { navController.popBackStack() },
                            onRequestHealthData = {
                                healthDataLauncher.launch(repository.healthConnectManager.healthDataPermissions())
                            },
                            onRequestFeelingPeriod = {
                                feelingPeriodLauncher.launch(repository.healthConnectManager.periodPermissions)
                            },
                            onOpenHealthConnectSettings = { openHealthConnectSettings(context) },
                            onUpdateHealthConnect = { openHealthConnectUpdate(context) },
                            onPrepareGeminiNano = { scope.launch { repository.prepareGeminiNano() } }
                        )
                    }
                    composable(SETTINGS_SAMPLES_ROUTE) {
                        val uiState by settingsFlow.collectAsStateWithLifecycle(
                            initialValue = remember(repository) { repository.uiState.value }
                        )
                        SettingsSampleScreen(
                            uiState = uiState,
                            onBack = { navController.popBackStack() },
                            onSelectDemoMode = { repository.setDemoMode(it) },
                            onShowOnNow = {
                                navController.popBackStack(TopDestination.NOW.route, inclusive = false)
                            },
                            onClearDemoHistory = { repository.clearSimulatedHistory() }
                        )
                    }
                    composable(WATCH_SETUP_ROUTE) { entry ->
                        val setupFlow = remember(repository) {
                            repository.uiState
                                // 一度心拍が届けば、手首から外してもこの画面は「つながりました」のままにする
                                .map { if (it.watchSetupCompleted) WatchSetupStep.CONNECTED else it.watchSetupStep }
                                .distinctUntilChanged()
                        }
                        val step by setupFlow.collectAsStateWithLifecycle(
                            initialValue = remember(repository) {
                                val s = repository.uiState.value
                                if (s.watchSetupCompleted) WatchSetupStep.CONNECTED else s.watchSetupStep
                            }
                        )
                        LaunchedEffect(entry) {
                            entry.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                                while (true) {
                                    repository.refreshWatchConnection()
                                    delay(WATCH_SETUP_CHECK_INTERVAL_MS)
                                }
                            }
                        }
                        WatchSetupScreen(
                            step = step,
                            onBack = { navController.popBackStack() },
                            onOpenPixelWatchApp = { openPixelWatchApp(context) },
                            onCheckAgain = { repository.refreshWatchConnection() }
                        )
                    }
                    composable(
                        route = "breathing",
                        enterTransition = { modalEnter },
                        exitTransition = { modalExit },
                        popEnterTransition = { topEnter },
                        popExitTransition = { modalExit }
                    ) {
                        val initialBreathing = remember(repository) {
                            val s = repository.uiState.value
                            BreathingRouteState(
                                hapticsEnabled = s.preferences.breathingHapticsEnabled,
                                isFirstBreathing = !s.hasCompletedFirstBreathing,
                                simulated = s.isSimulated,
                                visualState = s.petVisualState
                            )
                        }
                        val breathingFlow = remember(repository) {
                            repository.uiState
                                .map { s ->
                                    BreathingRouteState(
                                        hapticsEnabled = s.preferences.breathingHapticsEnabled,
                                        isFirstBreathing = !s.hasCompletedFirstBreathing,
                                        simulated = s.isSimulated,
                                        visualState = s.petVisualState
                                    )
                                }
                                .distinctUntilChanged()
                        }
                        val breathingState by breathingFlow.collectAsStateWithLifecycle(
                            initialValue = initialBreathing
                        )
                        BreathingMobileScreen(
                            hapticsEnabled = breathingState.hapticsEnabled,
                            isFirstBreathing = breathingState.isFirstBreathing,
                            onBack = { navController.popBackStack() },
                            onCompleted = repository::addLocalBreathingCompletion,
                            readBpmAt = repository::liveBpmAt,
                            simulated = breathingState.simulated,
                            visualState = breathingState.visualState
                        )
                    }
                }
            }
        }
    }
}

private fun openHealthConnectSettings(context: Context) {
    val hcIntent = Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)
    val launched = runCatching {
        context.startActivity(hcIntent)
        true
    }.getOrDefault(false)
    if (!launched) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
            )
        }
    }
}

/** ウォッチとのペア設定をする公式アプリを開く。入っていなければ Play の掲載ページを開く。 */
private fun openPixelWatchApp(context: Context) {
    listOfNotNull(
        context.packageManager.getLaunchIntentForPackage(PIXEL_WATCH_APP),
        Intent(Intent.ACTION_VIEW, "market://details?id=$PIXEL_WATCH_APP".toUri()),
        Intent(Intent.ACTION_VIEW, "https://play.google.com/store/apps/details?id=$PIXEL_WATCH_APP".toUri())
    ).firstOrNull { runCatching { context.startActivity(it) }.isSuccess }
}

private fun openHealthConnectUpdate(context: Context) {
    val marketIntent = Intent(
        Intent.ACTION_VIEW,
        "market://details?id=com.google.android.apps.healthdata".toUri()
    )
    val launched = runCatching {
        context.startActivity(marketIntent)
        true
    }.getOrDefault(false)
    if (!launched) {
        runCatching {
            context.startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    "https://play.google.com/store/apps/details?id=com.google.android.apps.healthdata".toUri()
                )
            )
        }
    }
}
