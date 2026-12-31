package com.omamoripet.mobile.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.omamoripet.mobile.ai.AdvisorInput
import com.omamoripet.mobile.ai.AiBackendStatus
import com.omamoripet.mobile.ai.CalmAdvisorEngine
import com.omamoripet.mobile.ai.GeminiNanoAdvisorEngine
import com.omamoripet.mobile.health.HealthConnectAvailability
import com.omamoripet.mobile.health.HealthConnectManager
import com.omamoripet.mobile.health.backfillSignHistory
import com.omamoripet.mobile.health.backfillSleepScores
import com.omamoripet.mobile.health.readFeelingPressure
import com.omamoripet.mobile.health.resolveHealthConnectRefresh
import com.omamoripet.mobile.sync.PhoneWearSyncClient
import com.omamoripet.shared.domain.DayReserve
import com.omamoripet.shared.domain.ReserveSignal
import com.omamoripet.shared.domain.SignalReview
import com.omamoripet.shared.domain.SleepScoreCalculator
import com.omamoripet.shared.domain.SleepScoreSummary
import com.omamoripet.shared.model.ActivityLevel
import com.omamoripet.shared.model.ReserveLevel
import com.omamoripet.shared.domain.CalmStateEvaluator
import com.omamoripet.shared.domain.MeasurementFreshness
import com.omamoripet.shared.model.AlertPreferences
import com.omamoripet.shared.model.BaselineSource
import com.omamoripet.shared.model.BreathingSessionRecord
import com.omamoripet.shared.model.FeelingContext
import com.omamoripet.shared.model.CURRENT_ONBOARDING_VERSION
import com.omamoripet.shared.model.CalmEventRecord
import com.omamoripet.shared.model.Feeling
import com.omamoripet.shared.model.MonitoringPause
import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.OmamoriState
import com.omamoripet.shared.model.PetHeartRateColor
import com.omamoripet.shared.model.PetVisualState
import com.omamoripet.shared.model.OnboardingAnalyticsTracker
import com.omamoripet.shared.model.OnboardingAnswers
import com.omamoripet.shared.model.OnboardingDeviceStyle
import com.omamoripet.shared.model.resolvePetVisualState
import com.omamoripet.shared.model.visibleForRemainingTime
import com.omamoripet.shared.sync.OmamoriJson
import com.omamoripet.shared.sync.PhoneBaselinePayload
import com.omamoripet.shared.sync.PreferenceSync
import com.omamoripet.shared.sync.PreferencesSyncPayload
import com.omamoripet.shared.sync.WatchLivePayload
import com.omamoripet.shared.sync.initialPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID

private val Context.mobileDataStore: DataStore<Preferences> by preferencesDataStore(name = "omamori_mobile_prefs")

enum class MobileDemoMode {
    LIVE_WATCH,
    DEMO_CALM,
    DEMO_ELEVATED_AT_REST,
    DEMO_MOVING
}

data class MobileUiState(
    val omamoriState: OmamoriState = OmamoriState.RESTING,
    val currentHeartRateBpm: Int? = null,
    val restingBaselineBpm: Int = 65,
    val baselineSource: BaselineSource = BaselineSource.DEFAULT_FALLBACK,
    val motionState: MotionState = MotionState.OFF_BODY,
    /** 動きの強さ。古いウォッチは送らない。 */
    val activityLevel: ActivityLevel? = null,
    val calmScore: Int = 0,
    val isSimulated: Boolean = false,
    val demoMode: MobileDemoMode = MobileDemoMode.LIVE_WATCH,
    val healthConnectAvailability: HealthConnectAvailability = HealthConnectAvailability.UNAVAILABLE,
    val hasHealthConnectPermission: Boolean = false,
    val feelingHealthPermissionsGranted: Int = 0,
    val hasFeelingStepsPermission: Boolean = false,
    val hasFeelingHeartPermission: Boolean = false,
    /** 睡眠の読み取り。睡眠スコアに使う。 */
    val hasSleepPermission: Boolean = false,
    val hasPeriodPermission: Boolean = false,
    val hcPermissionAttempted: Boolean = false,
    val feelingHealthPermissionAttempted: Boolean = false,
    val periodPermissionAttempted: Boolean = false,
    val reservePermissionsGranted: Int = 0,
    val reservePermissionsTotal: Int = 0,
    val reserveSkinTemperatureSupported: Boolean = false,
    val reservePermissionAttempted: Boolean = false,
    val hcDismissedOnHome: Boolean = false,
    val healthConnectRestingBpm: Int? = null,
    val healthConnectMeasuredAtMs: Long? = null,
    val aiAdviceText: String = "",
    val usedGeminiNano: Boolean = false,
    val aiBackendStatus: AiBackendStatus = AiBackendStatus.FALLBACK_ONLY,
    val isAiRefreshing: Boolean = false,
    val isAiPreparing: Boolean = false,
    val aiPrepareFailed: Boolean = false,
    val preferences: AlertPreferences = AlertPreferences(),
    val calmEvents: List<CalmEventRecord> = emptyList(),
    val breathingSessions: List<BreathingSessionRecord> = emptyList(),
    val lastWatchSyncMs: Long? = null,
    val watchHeartRateMeasuredAtMs: Long? = null,
    val isWatchConnected: Boolean = false,
    /**
     * ウォッチが最後に知らせた、アプリを閉じている間の計測を休む理由。
     * 休んでいる間は知らせが届かなくなるので、次の知らせが来るまで覚えておく。
     */
    val watchMonitoringPause: MonitoringPause = MonitoringPause.NONE,
    /** スマホにつながっているウォッチがあるか（ウォッチ版の有無は問わない）。確かめる前は null。 */
    val isWatchPaired: Boolean? = null,
    /** 実測の心拍がいま届いているか。体験デモの表示中でも、ウォッチからの受信で変わる。 */
    val hasLiveWatchHeartRate: Boolean = false,
    /** ウォッチから実測の心拍が一度でも届いたか（端末に保存する）。 */
    val watchSetupCompleted: Boolean = false,
    val completedOnboardingVersion: Int = 0,
    val onboardingAnswers: OnboardingAnswers = OnboardingAnswers(),
    val hasCompletedFirstBreathing: Boolean = false,
    val watchGuideDismissedOnHome: Boolean = false,
    val petHeartRateColor: PetHeartRateColor? = null,
    val feelingRecords: List<FeelingRecord> = emptyList(),
    val dayReserve: DayReserve = DayReserve(),
    /** 体のサインと気持ちの記録の答え合わせ。 */
    val signalReviews: List<SignalReview> = emptyList(),
    /** 前夜の睡眠スコア（当日の睡眠データがあるときのみ）。 */
    val todaySleepScore: SleepScoreSummary? = null,
    /** 直近 7 日間（今日を含む）の日ごとの睡眠スコア。 */
    val recentSleepScores: Map<LocalDate, Int> = emptyMap(),
    /** 本人が決めた睡眠時間の目標（分）。これより短い日は文字盤の睡眠ゲージが赤みを帯びる。 */
    val sleepGoalMinutes: Int = SleepScoreCalculator.DEFAULT_GOAL_MINUTES
) {
    /** ウォッチから一度も受け取らず、接続もない（体験デモでもない）。スマホだけで使っている状態。 */
    val isWithoutWatch: Boolean
        get() = !isSimulated && lastWatchSyncMs == null && !isWatchConnected

    val petVisualState: PetVisualState
        get() = if (isWithoutWatch) {
            // 測るものがないので眠らせない。灰色の寝顔は電源切れや故障に見える。
            // 灰色の「待機中」は、接続後の受信待ちと手首から外したときだけにする
            resolvePetVisualState(state = OmamoriState.CALM)
        } else {
            resolvePetVisualState(
                state = omamoriState,
                petHeartRateColor = petHeartRateColor,
                isDataMissing = (!isSimulated && lastWatchSyncMs == null) || omamoriState == OmamoriState.RESTING
            )
        }

    /**
     * 心拍の通知は手首で出る。ウォッチが一度も見つからず、初回に「ある」とも答えていなければ、
     * 設定に通知の操作を出さない（オンのまま効かないスイッチを見せない）。
     */
    val hasWatchForAlerts: Boolean
        get() = isWatchConnected || lastWatchSyncMs != null || watchSetupCompleted ||
            onboardingAnswers.deviceStyle == OnboardingDeviceStyle.HAS_WATCH

    /** ウォッチの準備がいまどこまで進んだか。 */
    val watchSetupStep: WatchSetupStep
        get() = resolveWatchSetupStep(isWatchPaired, isWatchConnected, hasLiveWatchHeartRate)

    /** ウォッチで心拍の許可が足りず、アプリを閉じると測れない。ホームと設定に注意を出す。 */
    val needsWatchBackgroundPermission: Boolean
        get() = watchMonitoringPause == MonitoringPause.NO_BACKGROUND_PERMISSION

    /** 心拍が一度も届いていない。ホームと設定に、つなぎ方の入口を出す。 */
    val needsWatchSetup: Boolean
        get() = !watchSetupCompleted && watchSetupStep != WatchSetupStep.CONNECTED

    val shouldOpenFeelingHealthSettings: Boolean
        get() = feelingHealthPermissionsGranted >= 3 || feelingHealthPermissionAttempted

    val shouldOpenPeriodSettings: Boolean
        get() = hasPeriodPermission || periodPermissionAttempted

    val shouldOpenReserveSettings: Boolean
        get() = reservePermissionAttempted ||
            (reservePermissionsTotal > 0 && reservePermissionsGranted >= reservePermissionsTotal)

    /** 健康データ（安静時心拍・気持ちの記録・今日の余裕）の読み取りの許可状況。月経記録は含めない。 */
    val healthDataAccess: HealthDataAccess
        get() = when {
            hasHealthConnectPermission && feelingHealthPermissionsGranted >= 3 &&
                reservePermissionsTotal > 0 && reservePermissionsGranted >= reservePermissionsTotal ->
                HealthDataAccess.ALL
            hasHealthConnectPermission || feelingHealthPermissionsGranted > 0 || reservePermissionsGranted > 0 ->
                HealthDataAccess.PARTIAL
            else -> HealthDataAccess.NONE
        }

    /** 足りない許可がどれも一度尋ねたもの（または全部そろっている）なら、Health Connect の設定から変えてもらう。 */
    val shouldOpenHealthDataSettings: Boolean
        get() = (hasHealthConnectPermission || hcPermissionAttempted) &&
            shouldOpenFeelingHealthSettings &&
            shouldOpenReserveSettings

    /** 旧版で一部だけ許可を求めていても、断られた項目を別のグループから再要求しない。 */
    internal fun unaskedHealthPermissions(
        resting: Set<String>, feeling: Set<String>, reserve: Set<String>
    ): Set<String> {
        val handled = buildSet {
            if (hasHealthConnectPermission || hcPermissionAttempted) addAll(resting)
            if (shouldOpenFeelingHealthSettings) addAll(feeling)
            if (shouldOpenReserveSettings) addAll(reserve)
        }
        // 睡眠は「気持ち」「今日の余裕」の両方に含まれる。
        return (resting + feeling + reserve) - handled
    }

    /** ホームで読み取りの許可を案内するか。安静時心拍だけ許可していて、睡眠をまだ尋ねていない人にも出す。 */
    val needsHealthDataGuide: Boolean
        get() = !hasHealthConnectPermission || (!hasSleepPermission && !feelingHealthPermissionAttempted)
}

internal enum class StartupState { LOADING, READ_FAILED, READY }

enum class HealthDataAccess { NONE, PARTIAL, ALL }

internal data class HealthConnectPermissionAttempts(
    val restingHeartRate: Boolean = false,
    val feelingHealth: Boolean = false,
    val period: Boolean = false,
    val reserve: Boolean = false
)

internal class HealthConnectPermissionAttemptStore(
    private val dataStore: DataStore<Preferences>
) {
    companion object {
        val HC_ATTEMPTED = booleanPreferencesKey("hc_permission_attempted")
        val FEELING_HEALTH_ATTEMPTED = booleanPreferencesKey("feeling_health_permission_attempted")
        val PERIOD_ATTEMPTED = booleanPreferencesKey("period_permission_attempted")
        val RESERVE_ATTEMPTED = booleanPreferencesKey("reserve_permission_attempted")

        fun read(prefs: Preferences): HealthConnectPermissionAttempts = HealthConnectPermissionAttempts(
            restingHeartRate = prefs[HC_ATTEMPTED] ?: false,
            feelingHealth = prefs[FEELING_HEALTH_ATTEMPTED] ?: false,
            period = prefs[PERIOD_ATTEMPTED] ?: false,
            reserve = prefs[RESERVE_ATTEMPTED] ?: false
        )
    }

    suspend fun markRestingHeartRateAttempted() {
        dataStore.edit { it[HC_ATTEMPTED] = true }
    }

    suspend fun markFeelingHealthAttempted() {
        dataStore.edit { it[FEELING_HEALTH_ATTEMPTED] = true }
    }

    suspend fun markPeriodAttempted() {
        dataStore.edit { it[PERIOD_ATTEMPTED] = true }
    }

    suspend fun markReserveAttempted() {
        dataStore.edit { it[RESERVE_ATTEMPTED] = true }
    }
}

class MobileRepository(
    private val context: Context,
    val healthConnectManager: HealthConnectManager = HealthConnectManager(context),
    private val advisorEngine: CalmAdvisorEngine = GeminiNanoAdvisorEngine(),
    private val wearSyncClient: PhoneWearSyncClient = PhoneWearSyncClient(context)
) {
    private object Keys {
        val PREFERENCE_SYNC = stringPreferencesKey("alert_preferences_sync_v2")
        val ALERT_PREFS = stringPreferencesKey("mobile_alert_prefs")
        val HC_RESTING_BPM = stringPreferencesKey("hc_resting_bpm")
        val HC_MEASURED_AT = stringPreferencesKey("hc_measured_at")
        val HC_DISMISSED_HOME = booleanPreferencesKey("hc_dismissed_home")
        val WATCH_GUIDE_DISMISSED = booleanPreferencesKey("watch_guide_dismissed")
        val WATCH_SETUP_COMPLETED = booleanPreferencesKey("watch_setup_completed")
        val ONBOARDING_VERSION = intPreferencesKey("completed_onboarding_version")
        val ONBOARDING_ANSWERS = stringPreferencesKey("onboarding_answers_json")
        val BODY_SIGNS = stringPreferencesKey("reserve_body_signs")
        val SIGN_HISTORY = stringPreferencesKey("reserve_sign_history")
        val SLEEP_SCORE_HISTORY = stringPreferencesKey("sleep_score_history")
        val SLEEP_GOAL_MINUTES = intPreferencesKey("sleep_goal_minutes")
    }

    private data class BaselinePushSignature(
        val healthConnectRestingBpm: Int?,
        val restingMeasuredAtEpochMs: Long?,
        val latestAiAdviceText: String?,
        val aiSourceLabel: String?,
        val reserveLevel: ReserveLevel,
        val reserveValidUntilEpochMs: Long,
        val sleepScore: Int?,
        val sleepShort: Boolean
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _uiState = MutableStateFlow(MobileUiState())
    val uiState: StateFlow<MobileUiState> = _uiState.asStateFlow()

    val onboardingAnalytics = OnboardingAnalyticsTracker()

    private var aiRefreshJob: Job? = null
    private var lastPushedSignature: BaselinePushSignature? = null
    @Volatile private var lastRealWatchPayload: WatchLivePayload? = null
    @Volatile private var bodySigns: BodySigns? = null
    @Volatile private var signHistory: List<BodySigns> = emptyList()
    @Volatile private var sleepScoreHistory: List<DailySleepScore> = emptyList()
    private var hasConnectedWearNode: Boolean = false
    private val historyStore = MobileHistoryStore(context.mobileDataStore)
    private val permissionAttemptStore = HealthConnectPermissionAttemptStore(context.mobileDataStore)
    private val feelingHistory = FeelingHistoryStore(
        PreferenceDataStoreFactory.create(scope = scope) {
            File(context.noBackupFilesDir, "feelings.preferences_pb")
        }
    )
    private val historyMutex = Mutex()
    private val feelingHistoryMutex = Mutex()
    private val feelingHealthMutex = Mutex()
    private val feelingHealthAttempts = linkedMapOf<String, Long>()
    private val healthConnectMutex = Mutex()
    private val baselineSyncMutex = Mutex()
    private val watchRefreshMutex = Mutex()
    private val preferenceSync = PreferenceSync(
        writer = "phone",
        read = {
            val stored = context.mobileDataStore.data.first()
            OmamoriJson.decodeOrNull<PreferencesSyncPayload>(stored[Keys.PREFERENCE_SYNC])
                ?: initialPreferences(OmamoriJson.decodeOrNull<AlertPreferences>(stored[Keys.ALERT_PREFS]) ?: AlertPreferences(), "phone")
        },
        save = { savePreferences(it) },
        applied = { updated -> _uiState.update { it.copy(preferences = updated) } },
        publish = wearSyncClient::pushPreferences
    )

    private suspend fun savePreferences(snapshot: PreferencesSyncPayload) {
        context.mobileDataStore.edit { prefs ->
            prefs[Keys.PREFERENCE_SYNC] = OmamoriJson.encode(snapshot)
            prefs[Keys.ALERT_PREFS] = OmamoriJson.encode(snapshot.preferences)
        }
    }

    suspend fun receivePreferences(snapshot: PreferencesSyncPayload) {
        awaitInitialized()
        preferenceSync.receive(snapshot)
    }

    fun updatePreferences(before: AlertPreferences, after: AlertPreferences) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            awaitInitialized()
            preferenceSync.edit(before, after)
        }
    }

    private val _startup = MutableStateFlow(StartupState.LOADING)
    internal val startup = _startup.asStateFlow()

    // 読み取れなかった設定を初期値で上書きしない。再試行を重ねても読込処理はこの 1 本だけ。
    private val initialLoadJob = scope.launch {
        while (true) {
            try {
                restoreFromDisk()
                _startup.value = StartupState.READY
                break
            } catch (_: IOException) {
                _startup.value = StartupState.READ_FAILED
                _startup.first { it == StartupState.LOADING }
            }
        }
    }

    internal fun retryStartup() {
        _startup.compareAndSet(StartupState.READ_FAILED, StartupState.LOADING)
    }

    // Wear の受信サービスでは、人が再試行を押すまで runBlocking を保留しない。
    internal suspend fun readyForWearDelivery() =
        startup.first { it != StartupState.LOADING } == StartupState.READY

    private val feelingLoadJob = scope.launch {
        val records = try {
            feelingHistory.records.first()
        } catch (_: IOException) {
            emptyList()
        }
        _uiState.update { it.copy(feelingRecords = records) }
        updateDayReserve()
    }

    private suspend fun awaitInitialized() = initialLoadJob.join()

    init {
        scope.launch { syncCurrentFeelingFace() }
        scope.launch {
            awaitInitialized()
            coroutineScope {
                launch { preferenceSync.republish() }
                launch { refreshWatchConnection() }
                launch { refreshHealthConnect() }
            }
            refreshAiAdvice()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun syncCurrentFeelingFace() {
        feelingLoadJob.join()
        uiState.map { it.feelingRecords.firstOrNull()?.face }
            .distinctUntilChanged()
            .flatMapLatest { it.visibleForRemainingTime() }
            .conflate()
            .collect { face ->
                wearSyncClient.setPhoneFeelingFace(face?.takeIf { it.remainingMs(System.currentTimeMillis()) > 0 })
            }
    }

    private suspend fun restoreFromDisk() {
        val prefs = context.mobileDataStore.data.first()
        val alertPrefs = OmamoriJson.decodeOrNull<AlertPreferences>(prefs[Keys.ALERT_PREFS]) ?: AlertPreferences()
        val history = MobileHistoryStore.read(prefs)
        val savedHcTime = prefs[Keys.HC_MEASURED_AT]?.toLongOrNull()
        val hcBpm = prefs[Keys.HC_RESTING_BPM]?.toIntOrNull()?.takeIf {
            MeasurementFreshness.isFresh(savedHcTime, System.currentTimeMillis(), MeasurementFreshness.HEALTH_CONNECT_MAX_AGE_MS)
        }
        val hcTime = savedHcTime.takeIf { hcBpm != null }
        val permissionAttempts = HealthConnectPermissionAttemptStore.read(prefs)
        val hcDismissed = prefs[Keys.HC_DISMISSED_HOME] ?: false
        val watchGuideDismissed = prefs[Keys.WATCH_GUIDE_DISMISSED] ?: false
        val watchSetupCompleted = prefs[Keys.WATCH_SETUP_COMPLETED] ?: false
        val onboardingVersion = prefs[Keys.ONBOARDING_VERSION] ?: 0
        val onboardingAnswers = OmamoriJson.decodeOrNull<OnboardingAnswers>(prefs[Keys.ONBOARDING_ANSWERS])
            ?: OnboardingAnswers()
        bodySigns = OmamoriJson.decodeOrNull<BodySigns>(prefs[Keys.BODY_SIGNS])
        signHistory = OmamoriJson.decodeOrNull<List<BodySigns>>(prefs[Keys.SIGN_HISTORY]).orEmpty()
        sleepScoreHistory = OmamoriJson.decodeOrNull<List<DailySleepScore>>(prefs[Keys.SLEEP_SCORE_HISTORY]).orEmpty()

        _uiState.update { state ->
            state.copy(
                preferences = alertPrefs,
                calmEvents = history.events,
                breathingSessions = history.sessions,
                healthConnectRestingBpm = hcBpm,
                healthConnectMeasuredAtMs = hcTime,
                restingBaselineBpm = hcBpm ?: state.restingBaselineBpm,
                baselineSource = if (hcBpm != null) BaselineSource.HEALTH_CONNECT else state.baselineSource,
                hcPermissionAttempted = permissionAttempts.restingHeartRate,
                feelingHealthPermissionAttempted = permissionAttempts.feelingHealth,
                periodPermissionAttempted = permissionAttempts.period,
                reservePermissionAttempted = permissionAttempts.reserve,
                hcDismissedOnHome = hcDismissed,
                watchGuideDismissedOnHome = watchGuideDismissed,
                sleepGoalMinutes = prefs[Keys.SLEEP_GOAL_MINUTES] ?: SleepScoreCalculator.DEFAULT_GOAL_MINUTES,
                // 読み込みより先にウォッチから届いていたら、そちらを残す
                watchSetupCompleted = state.watchSetupCompleted || watchSetupCompleted,
                completedOnboardingVersion = onboardingVersion,
                onboardingAnswers = onboardingAnswers,
                hasCompletedFirstBreathing = history.firstBreathingDone
            )
        }
        updateDayReserve()
    }

    /** 体のサインと今日の気持ちの記録から、今日の余裕と睡眠スコアを組み立て直す。 */
    private fun updateDayReserve() {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        _uiState.update {
            val reviews = reviewReserveSignals(signHistory, it.feelingRecords, today, zone)
            it.copy(
                signalReviews = reviews,
                dayReserve = resolveDayReserve(bodySigns, it.feelingRecords, today, zone, reviews),
                todaySleepScore = resolveTodaySleepScore(sleepScoreHistory, today),
                recentSleepScores = resolveRecentSleepScores(sleepScoreHistory, today)
            )
        }
    }

    private suspend fun syncDayReserve() {
        awaitInitialized()
        updateDayReserve()
        pushBaselineToWatch()
    }

    fun watchCapabilityChanges() = wearSyncClient.watchCapabilityChanges()

    /** 定期の確認と「ウォッチをつなぐ」画面の確認が重なっても、遅い確認が新しい結果を上書きしないようにする。 */
    suspend fun refreshWatchConnection() = watchRefreshMutex.withLock {
        awaitInitialized()
        val latestWatchPayload = wearSyncClient.syncExistingData(
            onPreferences = ::receivePreferences,
            onSession = ::recordBreathingSession,
            onEvent = ::recordCalmEvent,
            onFeelingContext = ::receiveFeelingContext
        )
        val hasFreshData = isFreshWatchPayload(latestWatchPayload) || isFreshWatchPayload(lastRealWatchPayload)
        hasConnectedWearNode = wearSyncClient.hasConnectedWatch(hasFreshData)
        val currentSyncMs = _uiState.value.lastWatchSyncMs
        latestWatchPayload?.let(::noteWatchMonitoringPause)
        if (hasConnectedWearNode && latestWatchPayload != null &&
            (currentSyncMs == null || latestWatchPayload.liveAtEpochMs >= currentSyncMs)
        ) {
            applyWatchLivePayload(latestWatchPayload)
        }
        val now = System.currentTimeMillis()
        if (!hasConnectedWearNode || (!_uiState.value.isSimulated && !isFreshWatchPayload(lastRealWatchPayload, now))) {
            invalidateWatchData()
        }
        val paired = hasConnectedWearNode || wearSyncClient.hasPairedWatch()
        _uiState.update {
            it.copy(
                isWatchConnected = hasConnectedWearNode,
                isWatchPaired = paired,
                hasLiveWatchHeartRate = it.hasLiveWatchHeartRate && hasConnectedWearNode &&
                    isFreshWatchPayload(lastRealWatchPayload, now)
            )
        }
    }

    private fun isFreshWatchPayload(payload: WatchLivePayload?, nowMs: Long = System.currentTimeMillis()): Boolean =
        payload != null && MeasurementFreshness.isFreshAcrossDevices(
            payload.liveAtEpochMs, nowMs, MeasurementFreshness.WATCH_STATE_MAX_AGE_MS
        )

    private fun invalidateWatchData() {
        lastRealWatchPayload = null
        val wasLive = _uiState.value.demoMode == MobileDemoMode.LIVE_WATCH
        val hadData = _uiState.value.lastWatchSyncMs != null
        if (wasLive) {
            _uiState.update { it.withoutWatchMeasurements() }
            if (hadData) scheduleAiAdviceRefresh(debounceMs = 0L)
        }
    }

    suspend fun refreshHealthConnect() {
        awaitInitialized()
        healthConnectMutex.withLock {
            val availability = healthConnectManager.checkAvailability()
            // 問い合わせ自体が失敗したら（Watch に起こされたバックグラウンド起動など）何も変えない
            val granted = healthConnectManager.grantedPermissionsOrNull()
            // 日付が変わっていれば、読み直せなくても前日の段階は下ろす
            updateDayReserve()
            if (granted == null) return@withLock
            val required = healthConnectManager.requiredPermissions
            val result = if (granted.containsAll(required)) {
                healthConnectManager.readRestingHeartRate()
            } else {
                Result.success(null)
            }
            val cached = _uiState.value
            val outcome = resolveHealthConnectRefresh(
                grantedPermissions = granted,
                requiredPermissions = required,
                readResult = result,
                cachedBpm = cached.healthConnectRestingBpm,
                cachedMeasuredAtMs = cached.healthConnectMeasuredAtMs,
                nowMs = System.currentTimeMillis()
            )
            val hasPerm = outcome.hasPermission
            val baseline = outcome.baseline
            val reservePermissions = healthConnectManager.reservePermissions()
            val skinTemperatureSupported = healthConnectManager.isSkinTemperatureSupported()
            val watch = lastRealWatchPayload?.takeIf { isFreshWatchPayload(it) }
            _uiState.update { state ->
                state.withHealthConnectSnapshot(
                    availability = availability,
                    hasHealthConnectPermission = hasPerm,
                    feelingHealthPermissionsGranted = healthConnectManager.feelingPermissions.count { it in granted },
                    hasFeelingStepsPermission = healthConnectManager.feelingStepsPermission in granted,
                    hasFeelingHeartPermission = healthConnectManager.feelingHeartPermission in granted,
                    hasSleepPermission = healthConnectManager.sleepPermission in granted,
                    hasPeriodPermission = granted.containsAll(healthConnectManager.periodPermissions),
                    reservePermissionsGranted = reservePermissions.count { it in granted },
                    reservePermissionsTotal = reservePermissions.size,
                    reserveSkinTemperatureSupported = skinTemperatureSupported,
                    baseline = baseline,
                    watchPayload = watch
                )
            }
            // 体のサインは読めたものだけを差し替え、読めなかったものは今日の値を残す
            val today = LocalDate.now().toEpochDay()
            val previousSigns = bodySigns?.takeIf { it.epochDay == today } ?: BodySigns(today)
            val restingSigns = if (outcome.shouldPersist) {
                previousSigns.copy(
                    restingAboveBpm = baseline?.aboveTypicalBpm,
                    measured = if (outcome.hasPermission && baseline?.comparable == true) {
                        previousSigns.measured + ReserveSignal.RESTING
                    } else {
                        previousSigns.measured - ReserveSignal.RESTING
                    }
                )
            } else {
                previousSigns
            }
            val read = healthConnectManager.readNightSigns(granted, restingSigns)
            val signs = read.today
            val nowZoned = ZonedDateTime.now()
            bodySigns = signs
            val (updatedSigns, updatedSleepScores) = withContext(Dispatchers.Default) {
                updateSignHistory(backfillSignHistory(signHistory, read.samples, nowZoned), signs) to
                    backfillSleepScores(sleepScoreHistory, read.samples, nowZoned)
            }
            signHistory = updatedSigns
            sleepScoreHistory = updatedSleepScores
            context.mobileDataStore.edit {
                it[Keys.BODY_SIGNS] = OmamoriJson.encode(signs)
                it[Keys.SIGN_HISTORY] = OmamoriJson.encode(signHistory)
                it[Keys.SLEEP_SCORE_HISTORY] = OmamoriJson.encode(sleepScoreHistory)
            }
            updateDayReserve()
            // 読み取りに失敗しただけなら、保存済みの基準値を消さず Watch にも送らない
            if (!outcome.shouldPersist) return@withLock
            context.mobileDataStore.edit { prefs ->
                if (baseline != null) {
                    prefs[Keys.HC_RESTING_BPM] = baseline.bpm.toString()
                    prefs[Keys.HC_MEASURED_AT] = baseline.measuredAtEpochMs.toString()
                } else {
                    prefs.remove(Keys.HC_RESTING_BPM)
                    prefs.remove(Keys.HC_MEASURED_AT)
                }
            }
            pushBaselineToWatch()
        }
    }

    fun markHealthConnectPermissionAttempted() {
        _uiState.update { it.copy(hcPermissionAttempted = true) }
        scope.launch {
            permissionAttemptStore.markRestingHeartRateAttempted()
        }
    }

    fun markFeelingHealthPermissionAttempted() {
        _uiState.update { it.copy(feelingHealthPermissionAttempted = true) }
        scope.launch {
            permissionAttemptStore.markFeelingHealthAttempted()
        }
    }

    fun markPeriodPermissionAttempted() {
        _uiState.update { it.copy(periodPermissionAttempted = true) }
        scope.launch {
            permissionAttemptStore.markPeriodAttempted()
        }
    }

    fun markReservePermissionAttempted() {
        _uiState.update { it.copy(reservePermissionAttempted = true) }
        scope.launch {
            permissionAttemptStore.markReserveAttempted()
        }
    }

    fun dismissHealthConnectOnHome() {
        _uiState.update { it.copy(hcDismissedOnHome = true) }
        scope.launch {
            context.mobileDataStore.edit { it[Keys.HC_DISMISSED_HOME] = true }
        }
    }

    /** 睡眠時間の目標を変える。前夜の分も、すぐ文字盤に反映する。 */
    fun updateSleepGoal(minutes: Int) {
        scope.launch {
            awaitInitialized()
            _uiState.update { it.copy(sleepGoalMinutes = minutes) }
            context.mobileDataStore.edit { it[Keys.SLEEP_GOAL_MINUTES] = minutes }
            pushBaselineToWatch()
        }
    }

    fun dismissWatchGuideOnHome() {
        _uiState.update { it.copy(watchGuideDismissedOnHome = true) }
        scope.launch {
            context.mobileDataStore.edit { it[Keys.WATCH_GUIDE_DISMISSED] = true }
        }
    }

    /** 実測の心拍が届いたかを反映する。初めて届いたことは端末に残し、つなぎ方の案内を繰り返さない。 */
    private fun noteLiveWatchHeartRate(arrived: Boolean) {
        val firstArrival = arrived && !_uiState.value.watchSetupCompleted
        _uiState.update {
            it.copy(
                isWatchPaired = true,
                hasLiveWatchHeartRate = arrived,
                watchSetupCompleted = it.watchSetupCompleted || arrived
            )
        }
        if (firstArrival) {
            scope.launch {
                context.mobileDataStore.edit { it[Keys.WATCH_SETUP_COMPLETED] = true }
            }
        }
    }

    /** 見本の値には休む理由がないので、実測の知らせだけを見る。古い知らせでも、それが最後に分かっている状態。 */
    private fun noteWatchMonitoringPause(payload: WatchLivePayload) {
        if (payload.isSimulated) return
        _uiState.update {
            if (it.watchMonitoringPause == payload.monitoringPause) it
            else it.copy(watchMonitoringPause = payload.monitoringPause)
        }
    }

    fun applyWatchLivePayload(payload: WatchLivePayload) {
        noteWatchMonitoringPause(payload)
        if (!isFreshWatchPayload(payload)) return
        hasConnectedWearNode = true
        if (!payload.isSimulated) {
            lastRealWatchPayload = payload
            noteLiveWatchHeartRate(payload.hasCurrentHeartRate)
        }
        val wasConnected = _uiState.value.isWatchConnected
        if (_uiState.value.demoMode != MobileDemoMode.LIVE_WATCH) {
            if (!wasConnected) {
                _uiState.update { it.copy(isWatchConnected = true) }
            }
            return
        }
        val previous = _uiState.value
        val stateChanged = previous.omamoriState != payload.omamoriState ||
            previous.motionState != payload.motionState ||
            !previous.isWatchConnected
        _uiState.update { it.withWatchMeasurements(payload) }
        if (stateChanged) {
            scheduleAiAdviceRefresh(debounceMs = 300L)
        }
    }

    fun setDemoMode(mode: MobileDemoMode) {
        val base = _uiState.value.healthConnectRestingBpm ?: lastRealWatchPayload?.restingBaselineBpm ?: 64
        _uiState.update { state ->
            when (mode) {
                MobileDemoMode.LIVE_WATCH -> {
                    val real = lastRealWatchPayload?.takeIf { hasConnectedWearNode && isFreshWatchPayload(it) }
                    if (real != null) {
                        state.withWatchMeasurements(real).copy(demoMode = mode)
                    } else {
                        state.copy(
                            demoMode = mode,
                            omamoriState = OmamoriState.RESTING,
                            petHeartRateColor = null,
                            currentHeartRateBpm = null,
                            restingBaselineBpm = state.healthConnectRestingBpm ?: 65,
                            baselineSource = if (state.healthConnectRestingBpm != null) BaselineSource.HEALTH_CONNECT else BaselineSource.DEFAULT_FALLBACK,
                            motionState = MotionState.OFF_BODY,
                            calmScore = 0,
                            isSimulated = false,
                            lastWatchSyncMs = null,
                            watchHeartRateMeasuredAtMs = null,
                            isWatchConnected = hasConnectedWearNode
                        )
                    }
                }
                MobileDemoMode.DEMO_CALM -> state.copy(
                    demoMode = mode,
                    omamoriState = OmamoriState.CALM,
                    petHeartRateColor = null,
                    currentHeartRateBpm = base + 2,
                    restingBaselineBpm = base,
                    motionState = MotionState.STILL_CONFIRMED,
                    calmScore = 94,
                    isSimulated = true
                )
                MobileDemoMode.DEMO_ELEVATED_AT_REST -> {
                    val demoDelta = state.preferences.elevationThresholdBpm + 15
                    state.copy(
                        demoMode = mode,
                        omamoriState = OmamoriState.ELEVATED_AT_REST,
                        petHeartRateColor = CalmStateEvaluator.resolvePetHeartRateColor(
                            delta = demoDelta,
                            alertElevationReached = true,
                            petElevationReached = true,
                            elevationThresholdBpm = state.preferences.elevationThresholdBpm
                        ),
                        currentHeartRateBpm = base + demoDelta,
                        restingBaselineBpm = base,
                        motionState = MotionState.STILL_CONFIRMED,
                        calmScore = 60,
                        isSimulated = true
                    )
                }
                MobileDemoMode.DEMO_MOVING -> state.copy(
                    demoMode = mode,
                    omamoriState = OmamoriState.CALM,
                    petHeartRateColor = null,
                    currentHeartRateBpm = base + 24,
                    restingBaselineBpm = base,
                    motionState = MotionState.RECENT_MOVEMENT,
                    activityLevel = ActivityLevel.RECOVERING,
                    calmScore = 84,
                    isSimulated = true
                )
            }
        }
        if (mode == MobileDemoMode.LIVE_WATCH) {
            scope.launch { wearSyncClient.sendExitDemoToWatch() }
        }
        scheduleAiAdviceRefresh(debounceMs = 150L)
    }

    private fun scheduleAiAdviceRefresh(debounceMs: Long) {
        aiRefreshJob?.cancel()
        aiRefreshJob = scope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            refreshAiAdviceInternal()
        }
    }

    /** [keepPreviousIfEmpty]：利用者が更新を押して新しい言葉を作れなかったときは、出ている言葉を残す。 */
    suspend fun refreshAiAdvice(keepPreviousIfEmpty: Boolean = false) {
        aiRefreshJob?.cancel()
        refreshAiAdviceInternal(keepPreviousIfEmpty)
    }

    private suspend fun refreshAiAdviceInternal(keepPreviousIfEmpty: Boolean = false) {
        _uiState.update { it.copy(isAiRefreshing = true) }
        val state = _uiState.value
        val todayStart = LocalDate.now()
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        val todayBreaths = state.breathingSessions.filter { !it.isSimulated && it.startedAtEpochMs >= todayStart }
        val lastDelta = todayBreaths.firstOrNull()?.let { s ->
            if (s.preBpm != null && s.postBpm != null) s.postBpm!! - s.preBpm!! else null
        }
        val output = advisorEngine.generateReflection(
            AdvisorInput(
                omamoriState = state.omamoriState,
                motionState = state.motionState,
                todayBreathingCount = todayBreaths.size,
                lastBreathingDeltaBpm = lastDelta
            )
        )
        _uiState.update { it.withAdvice(output, keepPreviousIfEmpty) }
        pushBaselineToWatch()
    }

    suspend fun prepareGeminiNano() {
        _uiState.update { it.copy(isAiPreparing = true, isAiRefreshing = true, aiPrepareFailed = false) }
        val success = advisorEngine.prepareGeminiNano()
        _uiState.update { it.copy(isAiPreparing = false, aiPrepareFailed = !success) }
        refreshAiAdvice()
    }

    fun completeOnboarding(answers: OnboardingAnswers, version: Int = CURRENT_ONBOARDING_VERSION) {
        // 案内では触覚を選ばない。案内を開いた後に変わった振動設定は上書きしない。
        _uiState.update { state ->
            state.copy(
                completedOnboardingVersion = version,
                onboardingAnswers = answers,
                watchGuideDismissedOnHome = false
            )
        }
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            context.mobileDataStore.edit { prefs ->
                prefs[Keys.ONBOARDING_VERSION] = version
                prefs[Keys.ONBOARDING_ANSWERS] = OmamoriJson.encode(answers)
                prefs[Keys.WATCH_GUIDE_DISMISSED] = false
            }
        }
    }

    suspend fun recordBreathingSession(record: BreathingSessionRecord) {
        awaitInitialized()
        historyMutex.withLock { applyHistory(historyStore.recordSession(record)) }
        scheduleAiAdviceRefresh(debounceMs = 0L)
    }

    suspend fun recordFeeling(feeling: Feeling) {
        feelingLoadJob.join()
        val entry = FeelingRecord(
            id = UUID.randomUUID().toString(),
            feeling = feeling,
            recordedAtEpochMs = System.currentTimeMillis(),
            recordedZoneId = ZoneId.systemDefault().id
        )
        feelingHistoryMutex.withLock {
            val records = feelingHistory.record(entry)
            _uiState.update { it.copy(feelingRecords = records) }
        }
        scope.launch { syncDayReserve() }
        scope.launch { refreshFeelingHealth(entry.id) }
        scope.launch {
            try {
                val pressure = context.readFeelingPressure() ?: return@launch
                feelingHistoryMutex.withLock {
                    val records = feelingHistory.updatePressure(entry.id, pressure)
                    _uiState.update { it.copy(feelingRecords = records) }
                }
            } catch (_: IOException) {
                // The feeling remains saved if the supplementary observation cannot be stored.
            }
        }
    }

    fun refreshRecentFeelingHealth(force: Boolean = false) {
        scope.launch {
            feelingLoadJob.join()
            uiState.value.feelingRecords.firstOrNull()?.let { refreshFeelingHealth(it.id, force) }
        }
    }

    internal suspend fun watchFeelingHealth(id: String) {
        refreshFeelingHealth(id)
        while (true) {
            val state = uiState.value
            val entry = state.feelingRecords.firstOrNull { it.id == id } ?: return
            if (!state.pendingFeelingActivity(entry).any) return
            delay(30_000L)
            refreshFeelingHealth(id, checkPendingActivity = true)
        }
    }

    private suspend fun refreshFeelingHealth(
        id: String,
        force: Boolean = false,
        checkPendingActivity: Boolean = false
    ) {
        feelingLoadJob.join()
        feelingHealthMutex.withLock {
            val state = uiState.value
            val entry = state.feelingRecords.firstOrNull { it.id == id } ?: return@withLock
            val now = Instant.now()
            val recorded = Instant.ofEpochMilli(entry.recordedAtEpochMs)
            if (!recorded.canRefreshFeelingHealth(now)) return@withLock
            val lastAttempt = feelingHealthAttempts[id]
            val pending = if (checkPendingActivity) {
                state.pendingFeelingActivity(entry, now).takeIf { it.any } ?: return@withLock
            } else {
                if (!force && lastAttempt != null && now.toEpochMilli() - lastAttempt < 120_000L) return@withLock
                null
            }
            val zone = entry.recordedZoneId?.let { runCatching { ZoneId.of(it) }.getOrNull() }
                ?: ZoneId.systemDefault()
            try {
                val health = healthConnectManager.readFeelingHealth(recorded, zone, pending)
                if (pending == null || health != null) {
                    feelingHealthAttempts.remove(id)
                    feelingHealthAttempts[id] = now.toEpochMilli()
                    if (feelingHealthAttempts.size > 32) feelingHealthAttempts.remove(feelingHealthAttempts.keys.first())
                }
                if (health == null) return@withLock
                feelingHistoryMutex.withLock {
                    val records = feelingHistory.updateHealth(id, health)
                    _uiState.update { it.copy(feelingRecords = records) }
                }
            } catch (_: IOException) {
                // Later attempts can retry while the Health Connect data is recent.
            }
        }
    }

    suspend fun deleteFeeling(id: String) {
        feelingLoadJob.join()
        feelingHistoryMutex.withLock {
            val records = feelingHistory.delete(id)
            _uiState.update { it.copy(feelingRecords = records) }
        }
        scope.launch { syncDayReserve() }
    }

    /** ウォッチから届いた前後の記録を保存する。保存に失敗したら例外を返し、受け取り側は次に読み直す。 */
    suspend fun receiveFeelingContext(context: FeelingContext) {
        awaitInitialized()
        feelingLoadJob.join()
        feelingHistoryMutex.withLock {
            val records = feelingHistory.attachContext(context)
            _uiState.update { it.copy(feelingRecords = records) }
        }
    }

    suspend fun removeFeelingContext(id: String) {
        feelingLoadJob.join()
        feelingHistoryMutex.withLock {
            val records = feelingHistory.removeContext(id)
            _uiState.update { it.copy(feelingRecords = records) }
        }
    }

    suspend fun recordCalmEvent(record: CalmEventRecord) {
        awaitInitialized()
        historyMutex.withLock { applyHistory(historyStore.recordEvent(record)) }
        scheduleAiAdviceRefresh(debounceMs = 0L)
    }

    private fun applyHistory(history: MobileHistory) {
        _uiState.update {
            it.copy(
                calmEvents = history.events,
                breathingSessions = history.sessions,
                hasCompletedFirstBreathing = history.firstBreathingDone
            )
        }
    }

    fun liveBpmAt(endpointMs: Long): Int? {
        val state = uiState.value
        val measuredAt = state.watchHeartRateMeasuredAtMs ?: return null
        return state.currentHeartRateBpm?.takeIf {
            !state.isSimulated && state.isWatchConnected &&
                MeasurementFreshness.isFreshAcrossDevices(
                    measuredAt, endpointMs, MeasurementFreshness.HEART_RATE_MAX_AGE_MS, toleranceMs = 5_000L
                )
        }
    }

    internal val localBreaths = LocalBreathingWriter(scope, ::recordBreathingSession)

    fun clearSimulatedHistory() {
        scope.launch {
            awaitInitialized()
            historyMutex.withLock { applyHistory(historyStore.clearSimulated()) }
        }
    }

    internal val watchBreathing = WatchBreathingRequest(scope, uiState, wearSyncClient::sendStartBreathingToWatch)

    private suspend fun pushBaselineToWatch() = baselineSyncMutex.withLock {
        // 起動直後に、気持ちの記録を含まない段階を送らない
        feelingLoadJob.join()
        updateDayReserve()
        val s = _uiState.value
        val adviceText = s.aiAdviceText.ifBlank { null }
        val sourceLabel = if (s.usedGeminiNano) "Gemini Nano" else "Local"
        val zone = ZoneId.systemDefault()
        val signature = BaselinePushSignature(
            reserveLevel = s.dayReserve.level,
            reserveValidUntilEpochMs = reserveValidUntil(LocalDate.now(zone), zone),
            healthConnectRestingBpm = s.healthConnectRestingBpm,
            restingMeasuredAtEpochMs = s.healthConnectMeasuredAtMs,
            latestAiAdviceText = adviceText,
            aiSourceLabel = sourceLabel,
            sleepScore = s.todaySleepScore?.score,
            sleepShort = s.todaySleepScore?.isShorterThan(s.sleepGoalMinutes) == true
        )
        if (signature == lastPushedSignature) return@withLock
        if (wearSyncClient.pushBaselineAndAdvice(
            PhoneBaselinePayload(
                healthConnectRestingBpm = s.healthConnectRestingBpm,
                restingMeasuredAtEpochMs = s.healthConnectMeasuredAtMs,
                latestAiAdviceText = adviceText,
                aiSourceLabel = sourceLabel,
                updatedAtEpochMs = System.currentTimeMillis(),
                reserveLevel = signature.reserveLevel,
                reserveValidUntilEpochMs = signature.reserveValidUntilEpochMs,
                sleepScore = signature.sleepScore,
                // 今日の余裕と同じく、次の 0 時に下ろす
                sleepScoreValidUntilEpochMs = signature.sleepScore?.let { signature.reserveValidUntilEpochMs },
                sleepShort = signature.sleepShort
            )
        )) lastPushedSignature = signature
    }
}
