package com.omamoripet.mobile

import android.content.ActivityNotFoundException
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
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeIn
import com.omamoripet.mobile.ui.components.LivePaperScene
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalResources
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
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
import com.omamoripet.mobile.data.LocalBreathingWriter
import com.omamoripet.mobile.data.MobileDemoMode
import com.omamoripet.mobile.data.PendingFeelingActivity
import com.omamoripet.mobile.data.StartupState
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
import com.omamoripet.shared.model.OmamoriState
import com.omamoripet.shared.model.OnboardingHapticChoice
import com.omamoripet.shared.model.PetVisualState
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private const val GUIDE_ROUTE = "settings/guide"
private const val SETTINGS_HEALTH_ROUTE = "settings/health"
private const val SETTINGS_SAMPLES_ROUTE = "settings/samples"
private const val WATCH_SETUP_ROUTE = "watch_setup"
private val TOP_LEVEL_HIDDEN_ROUTES =
    setOf("breathing", "feeling/{id}", GUIDE_ROUTE, SETTINGS_HEALTH_ROUTE, SETTINGS_SAMPLES_ROUTE, WATCH_SETUP_ROUTE)

/** 「ウォッチをつなぐ」画面を開いている間の確かめ直し。ウォッチ側の操作が済めば画面が進む。 */
private const val WATCH_SETUP_CHECK_INTERVAL_MS = 5_000L
private const val PIXEL_WATCH_APP = "com.google.android.apps.wear.companion"

private data class BreathingRouteState(
    val hapticsEnabled: Boolean,
    val isFirstBreathing: Boolean,
    val simulated: Boolean,
    val visualState: PetVisualState
)

private enum class TopDestination(
    val route: String,
    val labelRes: Int,
    @param:DrawableRes val selectedIconRes: Int,
    @param:DrawableRes val unselectedIconRes: Int
) {
    NOW(
        route = "now",
        labelRes = R.string.nav_now,
        selectedIconRes = R.drawable.ic_home_rounded,
        unselectedIconRes = R.drawable.ic_home_outlined
    ),
    HISTORY(
        route = "history",
        labelRes = R.string.nav_history,
        selectedIconRes = R.drawable.ic_history_rounded,
        unselectedIconRes = R.drawable.ic_history_outlined
    ),
    SETTINGS(
        route = "settings",
        labelRes = R.string.nav_settings,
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

@Composable
private fun OmamoriMobileRoot(repository: com.omamoripet.mobile.data.MobileRepository) {
    val startup by repository.startup.collectAsStateWithLifecycle()
    if (startup != StartupState.READY) {
        // 通常の短い読み込みではインジケータを点滅させない。
        val slow by produceState(false, startup) {
            value = false
            delay(450)
            value = true
        }
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                modifier = Modifier.padding(24.dp)
            ) {
                if (startup == StartupState.READ_FAILED) {
                    Text(stringResource(R.string.startup_read_failed))
                    Button(onClick = repository::retryStartup) { Text(stringResource(R.string.action_retry)) }
                } else if (slow) {
                    CircularProgressIndicator()
                }
            }
        }
        return
    }
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val animationsEnabled = LocalAnimationsEnabled.current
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

    // 一度も尋ねていないグループをまとめて開く。月経記録の許可は別に扱う。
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
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val showTopLevelNav = currentDestination?.route !in TOP_LEVEL_HIDDEN_ROUTES

    val resources = LocalResources.current
    val inHistory = currentDestination?.route == TopDestination.HISTORY.route
    val failedSaves by repository.localBreaths.failures.collectAsStateWithLifecycle()
    val failure = failedSaves.firstOrNull { it.status == LocalBreathingWriter.Status.NOTIFY }
    LaunchedEffect(failure, lifecycleOwner, inHistory) {
        if (inHistory || failure == null) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val result = snackbarHostState.showSnackbar(
                message = resources.getString(R.string.breathing_save_failed),
                actionLabel = resources.getString(R.string.action_retry),
                withDismissAction = true,
                duration = SnackbarDuration.Indefinite
            )
            repository.localBreaths.resolve(failure, retry = result == SnackbarResult.ActionPerformed)
        }
    }

    // 外部アプリの未導入・無効化・権限の変更で、押したまま反応がなくならないようにする。
    fun openExternal(error: Int, action: () -> Unit) {
        if (!launchExternal(action)) {
            scope.launch { snackbarHostState.showSnackbar(resources.getString(error)) }
        }
    }

    fun requestHealthData() {
        val manager = repository.healthConnectManager
        val requested = repository.uiState.value.unaskedHealthPermissions(
            manager.requiredPermissions, manager.feelingPermissions, manager.reservePermissions()
        )
        openExternal(R.string.open_health_failed) {
            if (requested.isEmpty()) openHealthConnectSettings(context)
            else healthDataLauncher.launch(requested)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val isExpanded = maxWidth >= ExpandedHomeWidth

        Scaffold(
            // 選択中のタブが現在地。画面上部は内容に使い、システムバーの余白は Scaffold に任せる。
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
                            old.sleepGoalMinutes == new.sleepGoalMinutes &&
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
                            old.needsWatchBackgroundPermission == new.needsWatchBackgroundPermission &&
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
                    composable(TopDestination.NOW.route) { home ->
                        val uiState by repository.uiState.collectAsStateWithLifecycle()
                        val sending by repository.watchBreathing.sending.collectAsStateWithLifecycle()
                        HomeMobileScreen(
                            uiState = uiState,
                            isExpanded = isExpanded,
                            onOpenBreathing = { navController.navigate("breathing") { launchSingleTop = true } },
                            sendingToWatch = sending,
                            onTriggerWatchBreathing = rememberWatchBreathingAction(
                                start = repository.watchBreathing::start,
                                canOfferPhone = navBackStackEntry === home && uiState.omamoriState != OmamoriState.BREATHING,
                                snackbar = snackbarHostState
                            ) {
                                if (navController.currentBackStackEntry === home) {
                                    navController.navigate("breathing") { launchSingleTop = true }
                                }
                            },
                            onRefreshAi = { scope.launch { repository.refreshAiAdvice(keepPreviousIfEmpty = true) } },
                            onRequestHealthConnect = ::requestHealthData,
                            onOpenHealthConnectSettings = {
                                openExternal(R.string.open_health_failed) { openHealthConnectSettings(context) }
                            },
                            onUpdateHealthConnect = {
                                openExternal(R.string.open_health_failed) { openHealthConnectUpdate(context) }
                            },
                            onDismissHealthConnect = { repository.dismissHealthConnectOnHome() },
                            onDismissWatchGuide = { repository.dismissWatchGuideOnHome() },
                            onOpenWatchSetup = { navController.navigate(WATCH_SETUP_ROUTE) { launchSingleTop = true } },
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
                        val pending = failedSaves.firstOrNull()
                        HistoryMobileScreen(
                            uiState = uiState,
                            unsavedAt = pending?.record?.startedAtEpochMs,
                            saving = pending?.status == LocalBreathingWriter.Status.RETRYING,
                            onRetry = { pending?.let { repository.localBreaths.resolve(it, retry = true) } },
                            onTryBreathing = { navController.navigate("breathing") { launchSingleTop = true } },
                            onOpenFeeling = { navController.navigate("feeling/${it.id}") { launchSingleTop = true } }
                        )
                    }
                    composable("feeling/{id}") { entry ->
                        val recordId = entry.arguments?.getString("id")
                        val detailFlow = remember(repository) {
                            repository.uiState.distinctUntilChanged { old, new ->
                                old.feelingRecords == new.feelingRecords &&
                                    old.hasWatchForAlerts == new.hasWatchForAlerts &&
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
                            onReplayOnboarding = { navController.navigate(GUIDE_ROUTE) { launchSingleTop = true } },
                            onOpenWatchSetup = { navController.navigate(WATCH_SETUP_ROUTE) { launchSingleTop = true } },
                            onUpdateSleepGoal = repository::updateSleepGoal
                        )
                    }
                    // 初回も通常のホーム。案内を開いたときだけ回答を扱う。
                    composable(GUIDE_ROUTE) {
                        val initialAnswers = remember(repository) {
                            val state = repository.uiState.value
                            state.onboardingAnswers.copy(
                                hapticChoice = if (state.preferences.breathingHapticsEnabled) {
                                    OnboardingHapticChoice.WITH_HAPTICS
                                } else OnboardingHapticChoice.VISUAL_ONLY
                            )
                        }
                        OnboardingScreen(
                            analyticsTracker = repository.onboardingAnalytics,
                            initialAnswers = initialAnswers,
                            onFinishToBreathing = { answers ->
                                repository.completeOnboarding(answers, CURRENT_ONBOARDING_VERSION)
                                navController.navigate("breathing") {
                                    popUpTo(TopDestination.NOW.route)
                                    launchSingleTop = true
                                }
                            },
                            onFinishToHome = { answers ->
                                repository.completeOnboarding(answers, CURRENT_ONBOARDING_VERSION)
                                navController.popBackStack(TopDestination.NOW.route, inclusive = false)
                            },
                            onSkip = { navController.popBackStack() },
                            onTryLater = { navController.popBackStack() }
                        )
                    }
                    composable(SETTINGS_HEALTH_ROUTE) {
                        val uiState by settingsFlow.collectAsStateWithLifecycle(
                            initialValue = remember(repository) { repository.uiState.value }
                        )
                        SettingsHealthScreen(
                            uiState = uiState,
                            onBack = { navController.popBackStack() },
                            onRequestHealthData = ::requestHealthData,
                            onRequestFeelingPeriod = {
                                openExternal(R.string.open_health_failed) { feelingPeriodLauncher.launch(repository.healthConnectManager.periodPermissions) }
                            },
                            onOpenHealthConnectSettings = {
                                openExternal(R.string.open_health_failed) { openHealthConnectSettings(context) }
                            },
                            onUpdateHealthConnect = {
                                openExternal(R.string.open_health_failed) { openHealthConnectUpdate(context) }
                            },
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
                            onOpenPixelWatchApp = {
                                openExternal(R.string.open_watch_failed) { openPixelWatchApp(context) }
                            },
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
                            onCompleted = repository.localBreaths::submit,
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

private fun launchExternal(action: () -> Unit): Boolean = try {
    action()
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}

private fun openHealthConnectSettings(context: Context) {
    if (!launchExternal { context.startActivity(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)) }) {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        )
    }
}

private fun openPixelWatchApp(context: Context) {
    val intent = context.packageManager.getLaunchIntentForPackage(PIXEL_WATCH_APP)
    if (intent != null && launchExternal { context.startActivity(intent) }) return
    openStore(context, PIXEL_WATCH_APP)
}

private fun openHealthConnectUpdate(context: Context) = openStore(context, "com.google.android.apps.healthdata")

private fun openStore(context: Context, appId: String) {
    val market = Intent(Intent.ACTION_VIEW, "market://details?id=$appId".toUri())
    if (!launchExternal { context.startActivity(market) }) {
        context.startActivity(Intent(Intent.ACTION_VIEW, "https://play.google.com/store/apps/details?id=$appId".toUri()))
    }
}

/** 再試行・時計での開始・ホームからの移動で、表示待ちを含む古い失敗通知を取り消す。 */
@Composable
internal fun rememberWatchBreathingAction(
    start: () -> Deferred<Boolean>?,
    canOfferPhone: Boolean,
    snackbar: SnackbarHostState,
    openPhone: () -> Unit
): () -> Unit {
    var request by remember { mutableStateOf<Deferred<Boolean>?>(null) }
    val message = stringResource(R.string.snackbar_watch_not_connected)
    val action = stringResource(R.string.snackbar_watch_open_phone)
    LaunchedEffect(request, canOfferPhone) {
        val current = request ?: return@LaunchedEffect
        if (canOfferPhone && !current.await()) {
            val result = snackbar.showSnackbar(message = message, actionLabel = action)
            if (result == SnackbarResult.ActionPerformed && request === current) openPhone()
        }
        if (request === current) request = null
    }
    return { start()?.let { request = it } }
}
