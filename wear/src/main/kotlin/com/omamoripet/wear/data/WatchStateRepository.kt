package com.omamoripet.wear.data

import android.content.ComponentName
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import com.omamoripet.shared.domain.forReserve
import com.omamoripet.shared.model.ActivityLevel
import com.omamoripet.shared.model.ReserveLevel
import com.omamoripet.shared.domain.MeasurementFreshness
import com.omamoripet.shared.domain.CalmStateEvaluator
import com.omamoripet.shared.domain.ResolvedBaseline
import com.omamoripet.shared.domain.LearnedBaseline
import com.omamoripet.shared.domain.LightActivityBaselineLearner
import com.omamoripet.shared.domain.RestingBaselineLearner
import com.omamoripet.shared.model.AlertPreferences
import com.omamoripet.shared.model.BaselineSource
import com.omamoripet.shared.model.BiometricSnapshot
import com.omamoripet.shared.model.CalmEvaluation
import com.omamoripet.shared.model.MonitoringPause
import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.OmamoriState
import com.omamoripet.shared.model.PetHeartRateColor
import com.omamoripet.shared.model.PetVisualState
import com.omamoripet.shared.model.FeelingFace
import com.omamoripet.shared.model.resolvePetVisualState
import com.omamoripet.shared.sync.OmamoriJson
import com.omamoripet.shared.sync.PhoneBaselinePayload
import com.omamoripet.shared.sync.PreferenceSync
import com.omamoripet.shared.sync.PreferencesSyncPayload
import com.omamoripet.shared.sync.initialPreferences
import com.omamoripet.shared.sync.toWatchLivePayload
import com.omamoripet.wear.complication.HeartRateComplicationService
import com.omamoripet.wear.complication.PetStateComplicationService
import com.omamoripet.wear.complication.SleepScoreComplicationService
import com.omamoripet.wear.complication.WatchFaceHeartRateComplicationService
import com.omamoripet.wear.sensor.BiometricMonitorService
import com.omamoripet.wear.sensor.EvaluationSchedule
import com.omamoripet.wear.sync.WatchSyncClient
import com.omamoripet.wear.tile.OmamoriTileService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.LocalTime

private val Context.watchDataStore: DataStore<Preferences> by preferencesDataStore(name = "omamori_watch_prefs")
internal const val PHONE_FEELING_CLOCK_TOLERANCE_MS = 5_000L

enum class SimulationScenario {
    LIVE_SENSORS,
    CALM_AT_REST,
    ELEVATED_AT_REST,
    POST_WALK_MOVEMENT
}

enum class CalibrationResult {
    NONE,
    SUCCESS,
    NO_SIGNAL,
    SAVE_FAILED
}

/** 心拍から判断した状態。 */
data class JudgedState(val state: OmamoriState, val petHeartRateColor: PetHeartRateColor? = null)

data class WatchUiState(
    val snapshot: BiometricSnapshot = BiometricSnapshot(
        currentHeartRateBpm = null,
        restingBaselineBpm = 65,
        baselineSource = BaselineSource.DEFAULT_FALLBACK,
        motionState = MotionState.RECENT_MOVEMENT,
        isWatchOnBody = true,
        sustainedElevationSeconds = 0,
        sampledAtEpochMs = System.currentTimeMillis(),
        isSimulated = false
    ),
    val evaluation: CalmEvaluation = CalmEvaluation(
        state = OmamoriState.RESTING,
        calmScore = 0,
        deltaFromRestingBpm = null,
        shouldTriggerAlert = false,
        suppressionReason = com.omamoripet.shared.model.AlertSuppressionReason.NOT_ON_BODY
    ),
    val preferences: AlertPreferences = AlertPreferences(),
    val latestAiAdvice: String? = null,
    val aiAdviceSource: String? = null,
    val isBreathingActive: Boolean = false,
    val simulationScenario: SimulationScenario = SimulationScenario.LIVE_SENSORS,
    val lastAlertEpochMs: Long = 0L,
    val isCalibrating: Boolean = false,
    val calibrationRemainingSeconds: Int = 0,
    val calibrationSampleCount: Int = 0,
    val calibrationResult: CalibrationResult = CalibrationResult.NONE,
    val phoneFeelingFace: FeelingFace? = null,
    /** 装着中に最後に測れた実測。文字盤とタイルは、値が途切れてもしばらくこれを出す（[forGlance]）。 */
    val lastReading: BiometricSnapshot? = null,
    /** 最後に判断できた状態。歩行・運動とその直後は判断できないので、文字盤はこれを出す（[glanceJudgement]）。 */
    val lastJudged: JudgedState? = null,
    /** アプリを閉じている間の計測を休んでいる理由。計測サービスが決める。 */
    val monitoringPause: MonitoringPause = MonitoringPause.NONE,
    /** phone が出した今日の余裕の段階と、その有効期限。 */
    val reserveLevel: ReserveLevel = ReserveLevel.NORMAL,
    val reserveValidUntilEpochMs: Long = 0L,
    /** phone が出した前夜の睡眠スコアと、その有効期限。 */
    val sleepScore: Int? = null,
    val sleepScoreValidUntilEpochMs: Long = 0L,
    /** 前夜の睡眠が目標の時間より短い。スコアを出している間だけ使う。 */
    val sleepShort: Boolean = false,
    /** 通知した日（epoch day）と、その日の回数。 */
    val alertDay: Long = 0L,
    val alertsOnAlertDay: Int = 0
) {
    val petVisualState: PetVisualState
        get() = resolvePetVisualState(
            state = evaluation.state,
            petHeartRateColor = evaluation.petHeartRateColor,
            isBreathingActive = isBreathingActive
        )
}

/** 本人の設定はそのままに、今日の余裕が少ない間だけ気づく目安を下げる。 */
internal fun WatchUiState.effectivePreferences(now: Long = System.currentTimeMillis()): AlertPreferences =
    preferences.forReserve(if (now < reserveValidUntilEpochMs) reserveLevel else ReserveLevel.NORMAL)

/** 文字盤に出す前夜の睡眠スコア。日付が変わったら出さない。 */
internal fun WatchUiState.currentSleepScore(now: Long = System.currentTimeMillis()): Int? =
    sleepScore?.takeIf { now < sleepScoreValidUntilEpochMs }?.coerceIn(0, 100)

internal fun WatchUiState.alertsSentOn(day: Long): Int = if (alertDay == day) alertsOnAlertDay else 0

/** この状態の設定・今日の余裕・通知回数で [snapshot] を評価する。 */
internal fun WatchUiState.evaluate(
    snapshot: BiometricSnapshot = this.snapshot,
    isBreathingActive: Boolean = this.isBreathingActive
): CalmEvaluation = CalmStateEvaluator.evaluate(
    snapshot = snapshot,
    isBreathingActive = isBreathingActive,
    lastAlertEpochMs = lastAlertEpochMs,
    currentHourOfDay = LocalTime.now().hour,
    preferences = effectivePreferences(),
    alertsSentToday = alertsSentOn(LocalDate.now().toEpochDay())
)

internal fun WatchUiState.forDisplay(now: Long = System.currentTimeMillis()): WatchUiState {
    if (snapshot.isSimulated || snapshot.currentHeartRateBpm == null ||
        MeasurementFreshness.isFresh(snapshot.sampledAtEpochMs, now, MeasurementFreshness.HEART_RATE_MAX_AGE_MS)
    ) return this
    return withoutReading()
}

internal fun WatchUiState.withoutReading(): WatchUiState {
    val missing = snapshot.copy(currentHeartRateBpm = null, sustainedElevationSeconds = 0,
        sustainedPetElevationSeconds = 0, sustainedLightElevationSeconds = 0)
    return copy(snapshot = missing, evaluation = evaluate(missing))
}

/** [next] を受け取ったあとに保つ「最後の実測」。外したときと見本のときは持ち越さない。 */
internal fun WatchUiState.lastReadingAfter(next: BiometricSnapshot): BiometricSnapshot? = when {
    next.isSimulated || !next.isWatchOnBody || next.motionState == MotionState.OFF_BODY -> null
    next.currentHeartRateBpm != null -> next
    else -> lastReading
}

/** じっとしているか軽く動いているだけで、心拍から状態を判断できるか。 */
private val BiometricSnapshot.isJudgeable: Boolean
    get() = motionState == MotionState.STILL_CONFIRMED ||
        (motionState == MotionState.RECENT_MOVEMENT && activityLevel == ActivityLevel.LIGHT)

/**
 * [next] を受け取ったあとに保つ「最後に判断できた状態」。外したとき、計測を休んだとき、
 * 見本と実測が入れ替わったときは持ち越さない。
 */
internal fun WatchUiState.lastJudgedAfter(next: BiometricSnapshot, evaluation: CalmEvaluation): JudgedState? {
    val hasReading = next.currentHeartRateBpm != null
    return when {
        !next.isWatchOnBody || next.motionState == MotionState.OFF_BODY -> null
        !hasReading && monitoringPause != MonitoringPause.NONE -> null
        hasReading && next.isJudgeable &&
            (evaluation.state == OmamoriState.CALM || evaluation.state == OmamoriState.ELEVATED_AT_REST) ->
            JudgedState(evaluation.state, evaluation.petHeartRateColor)
        next.isSimulated != snapshot.isSimulated -> null
        else -> lastJudged
    }
}

/** 文字盤の言葉とペットに出す状態。歩行・運動とその直後は、動き出す前の状態を保つ。 */
internal fun WatchUiState.glanceJudgement(): JudgedState {
    val current = JudgedState(evaluation.state, evaluation.petHeartRateColor)
    // 動いている間の CALM は「判断していない」の意味。呼吸中と待機中は、いまの状態をそのまま出す
    return if (evaluation.state == OmamoriState.CALM && !snapshot.isJudgeable) lastJudged ?: current else current
}

/**
 * 文字盤・コンプリケーション・タイルに出す状態。装着中は、値が途切れても最後の実測を
 * [MeasurementFreshness.GLANCE_HOLD_MS] の間だけ出す。通知の判定と画面内の表示は [forDisplay] のまま。
 */
internal fun WatchUiState.forGlance(now: Long = System.currentTimeMillis()): WatchUiState {
    val fresh = forDisplay(now)
    if (snapshot.isSimulated || fresh.snapshot.currentHeartRateBpm != null) return fresh
    val held = lastReading ?: return fresh
    if (!snapshot.isWatchOnBody || snapshot.motionState == MotionState.OFF_BODY ||
        !MeasurementFreshness.isFresh(held.sampledAtEpochMs, now, MeasurementFreshness.GLANCE_HOLD_MS)
    ) return fresh
    val shown = held.copy(restingBaselineBpm = snapshot.restingBaselineBpm, baselineSource = snapshot.baselineSource)
    return copy(snapshot = shown, evaluation = evaluate(shown))
}

/** [forGlance] の状態を出してよい期限。 */
internal val WatchUiState.glanceExpiresAt: Long?
    get() = if (snapshot.isSimulated || snapshot.currentHeartRateBpm == null) null
    else snapshot.sampledAtEpochMs + MeasurementFreshness.GLANCE_HOLD_MS

internal fun WatchUiState.withPhoneFeelingFace(face: FeelingFace, nowEpochMs: Long): WatchUiState {
    val current = phoneFeelingFace
    if (face.remainingMs(nowEpochMs, PHONE_FEELING_CLOCK_TOLERANCE_MS) == 0L) return this
    if (current != null && current.remainingMs(nowEpochMs, PHONE_FEELING_CLOCK_TOLERANCE_MS) > 0L &&
        current.recordedAtEpochMs > face.recordedAtEpochMs) return this
    return copy(phoneFeelingFace = face)
}

class WatchStateRepository(
    private val context: Context,
    private val syncClient: WatchSyncClient = WatchSyncClient(context)
) {

    private object Keys {
        /** 以前の形式（直近の静止時心拍の並び）。読み込んだら [LEARNED_BASELINE] に移して消す。 */
        val LEARNED_SAMPLES = stringPreferencesKey("learned_hr_samples")
        val LEARNED_BASELINE = stringPreferencesKey("learned_baseline_days")
        val HC_BASELINE_BPM = stringPreferencesKey("hc_baseline_bpm")
        val HC_MEASURED_AT = longPreferencesKey("hc_measured_at")
        val PREFERENCE_SYNC = stringPreferencesKey("alert_preferences_sync_v2")
        val ALERT_PREFS = stringPreferencesKey("alert_prefs_json")
        val LAST_ALERT_MS = longPreferencesKey("last_alert_epoch_ms")
        val LATEST_AI_ADVICE = stringPreferencesKey("latest_ai_advice")
        val AI_SOURCE_LABEL = stringPreferencesKey("ai_source_label")
        val RESERVE_LEVEL = stringPreferencesKey("reserve_level")
        val RESERVE_VALID_UNTIL = longPreferencesKey("reserve_valid_until_ms")
        val SLEEP_SCORE = intPreferencesKey("sleep_score")
        val SLEEP_SCORE_VALID_UNTIL = longPreferencesKey("sleep_score_valid_until_ms")
        val SLEEP_SHORT = booleanPreferencesKey("sleep_short")
        val ALERT_DAY = longPreferencesKey("alert_day")
        val ALERT_COUNT = intPreferencesKey("alert_count")
        val LAST_LIVE_BPM = intPreferencesKey("last_live_bpm")
        val LAST_MOTION_STATE = stringPreferencesKey("last_motion_state")
        val LAST_ACTIVITY_LEVEL = stringPreferencesKey("last_activity_level")
        val LAST_JUDGED_STATE = stringPreferencesKey("last_judged_state")
        val LAST_JUDGED_COLOR = stringPreferencesKey("last_judged_color")
        val LAST_ON_BODY = booleanPreferencesKey("last_on_body")
        val LAST_SAMPLE_EPOCH_MS = longPreferencesKey("last_sample_epoch_ms")
        val LAST_SIM_SCENARIO = stringPreferencesKey("last_sim_scenario")
        val LAST_SUSTAINED_ELEVATION_SEC = intPreferencesKey("last_sustained_elevation_sec")
        val LAST_SUSTAINED_PET_ELEVATION_SEC = intPreferencesKey("last_sustained_pet_elevation_sec")
    }

    private companion object {
        const val MIN_SAMPLE_PERSIST_INTERVAL_MS = 300_000L
        const val MIN_SNAPSHOT_PERSIST_INTERVAL_MS = 120_000L
        const val UNCHANGED_SNAPSHOT_PERSIST_INTERVAL_MS = 300_000L
        const val SNAPSHOT_RESTORE_TTL_MS = MeasurementFreshness.HEART_RATE_MAX_AGE_MS
        const val RESYNC_COOLDOWN_MS = 3_000L
        /** 実測が続く間に、文字盤とタイルの表示期限を延ばす間隔。 */
        const val GLANCE_RENEWAL_INTERVAL_MS = 60_000L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    internal val feelingContext = WatchFeelingContext(context, scope)
    private val baselineLock = Any()
    private val baselineLearner = RestingBaselineLearner()
    private val lightLearner = LightActivityBaselineLearner()

    private val petStateRequester by lazy {
        ComplicationDataSourceUpdateRequester.create(
            context,
            ComponentName(context, PetStateComplicationService::class.java)
        )
    }
    private val heartRateRequester by lazy {
        ComplicationDataSourceUpdateRequester.create(
            context,
            ComponentName(context, HeartRateComplicationService::class.java)
        )
    }
    private val watchFaceHeartRateRequester by lazy {
        ComplicationDataSourceUpdateRequester.create(
            context,
            ComponentName(context, WatchFaceHeartRateComplicationService::class.java)
        )
    }
    private val sleepScoreRequester by lazy {
        ComplicationDataSourceUpdateRequester.create(
            context,
            ComponentName(context, SleepScoreComplicationService::class.java)
        )
    }
    private val tileUpdater by lazy { TileService.getUpdater(context) }

    private val _uiState = MutableStateFlow(WatchUiState())
    val uiState: StateFlow<WatchUiState> = _uiState.asStateFlow()

    private val sampleWriteMutex = Mutex()
    private val snapshotWriteMutex = Mutex()
    private val faceRefreshMutex = Mutex()
    private val baselineApplyMutex = Mutex()
    private val resyncMutex = Mutex()
    private var lastResyncCompletedMs = 0L
    private var appliedPhoneBaseline: PhoneBaselinePayload? = null
    @Volatile
    private var samplesDirty = false
    @Volatile
    private var lastSamplesPersistMs = 0L
    @Volatile
    private var lastSnapshotPersistMs = 0L
    @Volatile
    private var lastPersistedState: OmamoriState? = null
    @Volatile
    private var lastPersistedPetHeartRateColor: PetHeartRateColor? = null
    @Volatile
    private var lastPersistedMotion: MotionState? = null
    @Volatile
    private var lastPersistedBpm: Int? = null
    @Volatile
    private var lastPersistedOnBody: Boolean? = null
    @Volatile
    private var lastPersistedScenario: SimulationScenario? = null
    @Volatile
    private var lastPersistedSustainedSec: Int = 0
    @Volatile
    private var lastPersistedSustainedPetSec: Int = 0

    private var lastDisplayRenewalMs = 0L
    private var updateTracker = ComplicationUpdateTracker()

    private val preferenceSync = PreferenceSync(
        writer = "watch",
        read = {
            val stored = context.watchDataStore.data.first()
            OmamoriJson.decodeOrNull<PreferencesSyncPayload>(stored[Keys.PREFERENCE_SYNC])
                ?: initialPreferences(OmamoriJson.decodeOrNull<AlertPreferences>(stored[Keys.ALERT_PREFS]) ?: AlertPreferences(), "watch")
        },
        save = { savePreferences(it) },
        applied = ::applyAlertPreferences,
        publish = syncClient::pushPreferences
    )

    private suspend fun savePreferences(
        snapshot: PreferencesSyncPayload,
        extra: (MutablePreferences) -> Unit = {}
    ) {
        context.watchDataStore.edit { prefs ->
            prefs[Keys.PREFERENCE_SYNC] = OmamoriJson.encode(snapshot)
            prefs[Keys.ALERT_PREFS] = OmamoriJson.encode(snapshot.preferences)
            extra(prefs)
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

    private val initialLoadJob: Job = scope.launch {
        restorePersistedState()
    }

    init {
        scope.launch {
            awaitInitialized()
            resyncFromPhone()
            preferenceSync.republish()
        }
    }

    suspend fun awaitInitialized() {
        initialLoadJob.join()
    }

    suspend fun resyncFromPhone() {
        awaitInitialized()
        resyncMutex.withLock {
            val now = System.currentTimeMillis()
            if (now - lastResyncCompletedMs in 0L until RESYNC_COOLDOWN_MS) return
            var succeeded = true
            try {
                syncClient.readPreferenceSnapshots().forEach { preferenceSync.receive(it) }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                succeeded = false
                // 次の起動か画面表示で読み直す。
            }
            try {
                // 読み取りと反映を同じロックで行い、変更通知で届いた新しい値を古い値で戻さない
                baselineApplyMutex.withLock {
                    syncClient.readPhoneBaseline()?.let { applyBaselineLocked(it) }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                succeeded = false
                // 同上。
            }
            if (succeeded) {
                lastResyncCompletedMs = System.currentTimeMillis()
            }
        }
    }

    suspend fun refreshPhoneFeelingFace() = faceRefreshMutex.withLock {
        val face = try {
            syncClient.readPhoneFeelingFace()
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return@withLock
        }
        _uiState.update { it.copy(phoneFeelingFace = face) }
        if (face != null) captureFeelingContext(face)
    }

    suspend fun applyPhoneFeelingFace(face: FeelingFace) {
        val current = _uiState.value.phoneFeelingFace
        if (current != null && current.recordedAtEpochMs > face.recordedAtEpochMs) {
            refreshPhoneFeelingFace()
            return
        }
        faceRefreshMutex.withLock {
            _uiState.update { it.withPhoneFeelingFace(face, System.currentTimeMillis()) }
        }
        captureFeelingContext(face)
    }

    private fun captureFeelingContext(face: FeelingFace) {
        if (_uiState.value.simulationScenario == SimulationScenario.LIVE_SENSORS) {
            val baseline = resolveCurrentBaseline()
            feelingContext.capture(face.recordedAtEpochMs, baseline.bpm, baseline.source)
        }
    }

    private suspend fun restorePersistedState() {
        val prefs = context.watchDataStore.data.first()
        val learned = OmamoriJson.decodeOrNull<LearnedBaseline>(prefs[Keys.LEARNED_BASELINE])
        val legacySamples = if (learned == null) {
            OmamoriJson.decodeOrNull<List<Int>>(prefs[Keys.LEARNED_SAMPLES]).orEmpty()
        } else {
            emptyList()
        }
        val hcBaseline = prefs[Keys.HC_BASELINE_BPM]?.toIntOrNull()
        val resolved = synchronized(baselineLock) {
            baselineLearner.loadInitial(learned ?: LearnedBaseline(), hcBaseline, prefs[Keys.HC_MEASURED_AT])
            lightLearner.load(learned?.lightDays.orEmpty())
            if (legacySamples.isNotEmpty()) {
                baselineLearner.loadLegacySamples(legacySamples)
                samplesDirty = true
            }
            baselineLearner.resolveBaseline()
        }

        val alertPrefs = OmamoriJson.decodeOrNull<AlertPreferences>(prefs[Keys.ALERT_PREFS]) ?: AlertPreferences()
        val lastAlert = prefs[Keys.LAST_ALERT_MS] ?: 0L
        val advice = prefs[Keys.LATEST_AI_ADVICE]
        val reserveLevel = ReserveLevel.entries.firstOrNull { it.name == prefs[Keys.RESERVE_LEVEL] }
            ?: ReserveLevel.NORMAL
        val reserveValidUntil = prefs[Keys.RESERVE_VALID_UNTIL] ?: 0L
        val aiSource = prefs[Keys.AI_SOURCE_LABEL]

        val savedScenario = prefs[Keys.LAST_SIM_SCENARIO]?.let { name ->
            runCatching { SimulationScenario.valueOf(name) }.getOrNull()
        } ?: SimulationScenario.LIVE_SENSORS
        val savedSampleMs = prefs[Keys.LAST_SAMPLE_EPOCH_MS] ?: 0L
        val nowMs = System.currentTimeMillis()
        val isFreshSnapshot = savedSampleMs > 0L && MeasurementFreshness.isFresh(savedSampleMs, nowMs, SNAPSHOT_RESTORE_TTL_MS)

        val effectiveScenario = if (isFreshSnapshot) savedScenario else SimulationScenario.LIVE_SENSORS
        val restoredBpm = if (isFreshSnapshot) prefs[Keys.LAST_LIVE_BPM] else null
        val restoredMotion = if (isFreshSnapshot) {
            prefs[Keys.LAST_MOTION_STATE]?.let { name ->
                runCatching { MotionState.valueOf(name) }.getOrNull()
            } ?: MotionState.RECENT_MOVEMENT
        } else {
            MotionState.RECENT_MOVEMENT
        }
        val restoredActivity = if (isFreshSnapshot) {
            ActivityLevel.entries.firstOrNull { it.name == prefs[Keys.LAST_ACTIVITY_LEVEL] }
        } else {
            null
        }
        val restoredJudged = if (isFreshSnapshot) {
            OmamoriState.entries.firstOrNull { it.name == prefs[Keys.LAST_JUDGED_STATE] }?.let { state ->
                JudgedState(state, PetHeartRateColor.entries.firstOrNull { it.name == prefs[Keys.LAST_JUDGED_COLOR] })
            }
        } else {
            null
        }
        val restoredOnBody = if (isFreshSnapshot) (prefs[Keys.LAST_ON_BODY] ?: true) else true
        val restoredSustainedSec = if (isFreshSnapshot) (prefs[Keys.LAST_SUSTAINED_ELEVATION_SEC] ?: 0) else 0
        val restoredSustainedPetSec = if (isFreshSnapshot) (prefs[Keys.LAST_SUSTAINED_PET_ELEVATION_SEC] ?: 0) else 0

        _uiState.update { current ->
            val updatedSnap = current.snapshot.copy(
                currentHeartRateBpm = restoredBpm,
                restingBaselineBpm = resolved.bpm,
                baselineSource = resolved.source,
                motionState = restoredMotion,
                activityLevel = restoredActivity,
                lightBaselineBpm = resolveLightBaseline(resolved.bpm),
                isWatchOnBody = restoredOnBody,
                sustainedElevationSeconds = restoredSustainedSec,
                sustainedPetElevationSeconds = restoredSustainedPetSec,
                sampledAtEpochMs = if (isFreshSnapshot) savedSampleMs else current.snapshot.sampledAtEpochMs,
                isSimulated = effectiveScenario != SimulationScenario.LIVE_SENSORS
            )
            val restored = current.copy(
                snapshot = updatedSnap,
                lastJudged = restoredJudged,
                preferences = alertPrefs,
                simulationScenario = effectiveScenario,
                lastAlertEpochMs = lastAlert,
                latestAiAdvice = advice,
                aiAdviceSource = aiSource,
                reserveLevel = reserveLevel,
                reserveValidUntilEpochMs = reserveValidUntil,
                sleepScore = prefs[Keys.SLEEP_SCORE],
                sleepScoreValidUntilEpochMs = prefs[Keys.SLEEP_SCORE_VALID_UNTIL] ?: 0L,
                sleepShort = prefs[Keys.SLEEP_SHORT] ?: false,
                alertDay = prefs[Keys.ALERT_DAY] ?: 0L,
                alertsOnAlertDay = prefs[Keys.ALERT_COUNT] ?: 0
            )
            restored.copy(evaluation = restored.evaluate())
        }
    }

    fun resolveCurrentBaseline(): ResolvedBaseline = synchronized(baselineLock) {
        baselineLearner.resolveBaseline()
    }

    /** 軽く動いているときのいつもの心拍。測れた分だけ仮の値から本人の値へ近づく。 */
    fun resolveLightBaseline(restingBpm: Int): Int = synchronized(baselineLock) {
        lightLearner.resolve(restingBpm)
    }

    fun recordStillHeartRateSample(bpm: Int, measuredAtEpochMs: Long = System.currentTimeMillis()) =
        learn { baselineLearner.recordStillSample(bpm, measuredAtEpochMs) }

    fun recordLightHeartRateSample(bpm: Int, measuredAtEpochMs: Long = System.currentTimeMillis()) =
        learn { lightLearner.record(bpm, measuredAtEpochMs) }

    /** 保存する学習の中身。[baselineLock] を持って呼ぶ。 */
    private fun learnedSnapshot(): LearnedBaseline =
        baselineLearner.snapshot().copy(lightDays = lightLearner.snapshot())

    private inline fun learn(record: () -> Unit) {
        val now = System.currentTimeMillis()
        val shouldFlush = synchronized(baselineLock) {
            record()
            samplesDirty = true
            (now - lastSamplesPersistMs >= MIN_SAMPLE_PERSIST_INTERVAL_MS).also {
                if (it) lastSamplesPersistMs = now
            }
        }
        if (shouldFlush) scope.launch { flushLearnedSamples() }
    }

    suspend fun recordCalibration(samples: List<Int>): Boolean {
        synchronized(baselineLock) {
            samples.forEach { baselineLearner.recordStillSample(it) }
            samplesDirty = true
        }
        return flushLearnedSamples()
    }

    suspend fun flushLearnedSamples(): Boolean = sampleWriteMutex.withLock {
        if (!samplesDirty) return@withLock true
        try {
            context.watchDataStore.edit { prefs ->
                synchronized(baselineLock) {
                    if (samplesDirty) {
                        prefs[Keys.LEARNED_BASELINE] = OmamoriJson.encode(learnedSnapshot())
                        prefs.remove(Keys.LEARNED_SAMPLES)
                        samplesDirty = false
                        lastSamplesPersistMs = System.currentTimeMillis()
                    }
                }
            }
            true
        } catch (_: java.io.IOException) {
            samplesDirty = true
            false
        }
    }

    fun updateSensorSnapshot(snapshot: BiometricSnapshot): CalmEvaluation {
        var evaluated: CalmEvaluation? = null
        var scenario = SimulationScenario.LIVE_SENSORS
        val updated = _uiState.updateAndGet { current ->
            scenario = current.simulationScenario
            val eval = current.evaluate(snapshot)
            evaluated = eval
            val held = current.lastReadingAfter(snapshot)
            val judged = current.lastJudgedAfter(snapshot, eval)
            if (current.snapshot == snapshot && current.evaluation == eval && current.lastReading == held &&
                current.lastJudged == judged
            ) {
                current
            } else {
                current.copy(snapshot = snapshot, evaluation = eval, lastReading = held, lastJudged = judged)
            }
        }
        val eval = evaluated!!
        persistSnapshotIfNeeded(
            snapshot = snapshot,
            state = eval.state,
            petHeartRateColor = eval.petHeartRateColor,
            lastJudged = updated.lastJudged,
            scenario = scenario
        )
        maybeRefreshComplicationsAndTile(updated, hasNewReading = snapshot.currentHeartRateBpm != null)
        return eval
    }

    fun setBreathingActive(active: Boolean) {
        var changed = false
        var updatedSnapshot: BiometricSnapshot? = null
        var updatedEval: CalmEvaluation? = null
        val updated = _uiState.updateAndGet { state ->
            if (state.isBreathingActive == active) return@updateAndGet state
            changed = true
            val eval = state.evaluate(isBreathingActive = active)
            updatedSnapshot = state.snapshot
            updatedEval = eval
            state.copy(isBreathingActive = active, evaluation = eval)
        }
        if (!changed) return
        val snap = updatedSnapshot
        val eval = updatedEval
        if (snap != null && eval != null) {
            val now = System.currentTimeMillis()
            maybeRefreshComplicationsAndTile(updated, nowMs = now)
            scope.launch {
                syncClient.pushLiveState(
                    payload = snap.toWatchLivePayload(
                        state = eval.state,
                        calmScore = eval.calmScore,
                        publishedAtEpochMs = now,
                        petHeartRateColor = eval.petHeartRateColor,
                        monitoringPause = updated.monitoringPause
                    ),
                    urgent = true
                )
            }
        }
    }

    /**
     * いま、アプリを閉じている間の計測を休む理由。
     * 計測サービスが動いていないとき（許可がないまま再起動した直後など）も、文字盤とタイルが自分で確かめられる。
     */
    fun currentMonitoringPause(nowHour: Int = LocalTime.now().hour): MonitoringPause {
        val prefs = _uiState.value.preferences
        return EvaluationSchedule.monitoringPause(
            hasBackgroundPermission = BiometricMonitorService.hasBackgroundHeartRatePermission(context),
            isQuietHours = prefs.quietHoursEnabled && CalmStateEvaluator.isWithinQuietHours(
                nowHour, prefs.quietHoursStartHour, prefs.quietHoursEndHour
            ),
            keepsFeelingContext = feelingContext.state.value.enabledSince != null
        )
    }

    /** 文字盤とタイルに出す状態。最後の実測を保ち、休む理由はいま確かめたものにする。 */
    fun glanceState(nowMs: Long = System.currentTimeMillis()): WatchUiState =
        _uiState.value.forGlance(nowMs).copy(monitoringPause = currentMonitoringPause())

    /** 休む理由が変わったら、文字盤とタイルの言葉をすぐ替える。 */
    fun setMonitoringPause(pause: MonitoringPause) {
        val before = _uiState.getAndUpdate { if (it.monitoringPause == pause) it else it.copy(monitoringPause = pause) }
        if (before.monitoringPause != pause) forceRefreshComplicationsAndTile()
    }

    fun markAlertSent(epochMs: Long) {
        val day = LocalDate.now().toEpochDay()
        _uiState.update {
            it.copy(lastAlertEpochMs = epochMs, alertDay = day, alertsOnAlertDay = it.alertsSentOn(day) + 1)
        }
        scope.launch {
            context.watchDataStore.edit {
                val state = _uiState.value
                it[Keys.LAST_ALERT_MS] = epochMs
                it[Keys.ALERT_DAY] = state.alertDay
                it[Keys.ALERT_COUNT] = state.alertsOnAlertDay
            }
        }
    }

    fun snoozeAlertsForMinutes(minutes: Int, nowEpochMs: Long = System.currentTimeMillis()) {
        val before = _uiState.value.preferences
        updatePreferences(before, before.copy(snoozedUntilEpochMs = nowEpochMs + minutes * 60_000L))
    }

    suspend fun snoozeAlertsForMinutesAndAwait(minutes: Int, nowEpochMs: Long = System.currentTimeMillis()) {
        awaitInitialized()
        val before = _uiState.value.preferences
        preferenceSync.edit(before, before.copy(snoozedUntilEpochMs = nowEpochMs + minutes * 60_000L))
    }

    private fun applyAlertPreferences(preferences: AlertPreferences) {
        val applied = _uiState.updateAndGet { state ->
            val updated = state.copy(preferences = preferences)
            updated.copy(evaluation = updated.evaluate())
        }
        maybeRefreshComplicationsAndTile(applied)
    }

    fun setSimulationScenario(scenario: SimulationScenario) {
        val now = System.currentTimeMillis()
        val baseline = resolveCurrentBaseline()
        val current = _uiState.value
        val simulatedSnap = when (scenario) {
            SimulationScenario.LIVE_SENSORS -> current.snapshot.copy(
                currentHeartRateBpm = null,
                restingBaselineBpm = baseline.bpm,
                baselineSource = baseline.source,
                motionState = MotionState.RECENT_MOVEMENT,
                activityLevel = null,
                sustainedElevationSeconds = 0,
                sustainedPetElevationSeconds = 0,
                sustainedLightElevationSeconds = 0,
                sampledAtEpochMs = now,
                isSimulated = false
            )
            SimulationScenario.CALM_AT_REST -> BiometricSnapshot(
                currentHeartRateBpm = baseline.bpm + 2,
                restingBaselineBpm = baseline.bpm,
                baselineSource = baseline.source,
                motionState = MotionState.STILL_CONFIRMED,
                isWatchOnBody = true,
                sustainedElevationSeconds = 0,
                sampledAtEpochMs = now,
                isSimulated = true
            )
            SimulationScenario.ELEVATED_AT_REST -> BiometricSnapshot(
                currentHeartRateBpm = baseline.bpm + current.preferences.elevationThresholdBpm + 3,
                restingBaselineBpm = baseline.bpm,
                baselineSource = baseline.source,
                motionState = MotionState.STILL_CONFIRMED,
                isWatchOnBody = true,
                sustainedElevationSeconds = current.preferences.requiredSustainedSeconds + 15,
                sampledAtEpochMs = now,
                isSimulated = true
            )
            SimulationScenario.POST_WALK_MOVEMENT -> BiometricSnapshot(
                currentHeartRateBpm = baseline.bpm + 26,
                restingBaselineBpm = baseline.bpm,
                baselineSource = baseline.source,
                motionState = MotionState.RECENT_MOVEMENT,
                isWatchOnBody = true,
                sustainedElevationSeconds = 120,
                sampledAtEpochMs = now,
                isSimulated = true,
                activityLevel = ActivityLevel.RECOVERING
            )
        }
        _uiState.update { it.copy(simulationScenario = scenario) }
        updateSensorSnapshot(simulatedSnap)
    }

    fun setCalibrationProgress(
        active: Boolean,
        remainingSeconds: Int,
        result: CalibrationResult = CalibrationResult.NONE,
        sampleCount: Int = 0
    ) {
        val baseline = if (result == CalibrationResult.SUCCESS) resolveCurrentBaseline() else null
        _uiState.update {
            it.copy(
                snapshot = baseline?.let { value ->
                    it.snapshot.copy(restingBaselineBpm = value.bpm, baselineSource = value.source)
                } ?: it.snapshot,
                isCalibrating = active,
                calibrationRemainingSeconds = remainingSeconds,
                calibrationSampleCount = sampleCount,
                calibrationResult = result
            )
        }
    }

    fun clearCalibrationResult() {
        _uiState.update { it.copy(calibrationResult = CalibrationResult.NONE) }
    }

    suspend fun applyPhoneBaselineAndAdvice(payload: PhoneBaselinePayload) {
        awaitInitialized()
        baselineApplyMutex.withLock { applyBaselineLocked(payload) }
    }

    private suspend fun applyBaselineLocked(payload: PhoneBaselinePayload) {
        if (payload == appliedPhoneBaseline) return
        val (resolved, healthConnect) = synchronized(baselineLock) {
            baselineLearner.updateHealthConnectBaseline(payload.healthConnectRestingBpm, payload.restingMeasuredAtEpochMs)
            baselineLearner.resolveBaseline() to baselineLearner.healthConnectBaseline()
        }
        val reserveLevel = payload.reserveLevel ?: ReserveLevel.NORMAL
        val reserveValidUntil = payload.reserveValidUntilEpochMs ?: 0L
        val sleepScore = payload.sleepScore
        val sleepScoreValidUntil = payload.sleepScoreValidUntilEpochMs ?: 0L
        val applied = _uiState.updateAndGet { state ->
            val newSnap = state.snapshot.copy(
                restingBaselineBpm = resolved.bpm,
                baselineSource = resolved.source
            )
            val updated = state.copy(
                snapshot = newSnap,
                latestAiAdvice = payload.latestAiAdviceText ?: state.latestAiAdvice,
                aiAdviceSource = payload.aiSourceLabel ?: state.aiAdviceSource,
                reserveLevel = reserveLevel,
                reserveValidUntilEpochMs = reserveValidUntil,
                sleepScore = sleepScore,
                sleepScoreValidUntilEpochMs = sleepScoreValidUntil,
                sleepShort = payload.sleepShort
            )
            updated.copy(evaluation = updated.evaluate())
        }
        context.watchDataStore.edit { prefs ->
            // ウォッチで学習した基準を使っている間も、学習が途切れたときの仮の基準として残す
            if (healthConnect != null) {
                prefs[Keys.HC_BASELINE_BPM] = healthConnect.first.toString()
                prefs[Keys.HC_MEASURED_AT] = healthConnect.second
            } else {
                prefs.remove(Keys.HC_BASELINE_BPM)
                prefs.remove(Keys.HC_MEASURED_AT)
            }
            prefs[Keys.RESERVE_LEVEL] = reserveLevel.name
            prefs[Keys.RESERVE_VALID_UNTIL] = reserveValidUntil
            if (sleepScore != null) prefs[Keys.SLEEP_SCORE] = sleepScore else prefs.remove(Keys.SLEEP_SCORE)
            prefs[Keys.SLEEP_SCORE_VALID_UNTIL] = sleepScoreValidUntil
            prefs[Keys.SLEEP_SHORT] = payload.sleepShort
            val adviceText = payload.latestAiAdviceText
            if (!adviceText.isNullOrBlank()) prefs[Keys.LATEST_AI_ADVICE] = adviceText
            val sourceLabel = payload.aiSourceLabel
            if (!sourceLabel.isNullOrBlank()) prefs[Keys.AI_SOURCE_LABEL] = sourceLabel
        }
        appliedPhoneBaseline = payload
        // スコアは phone から届いたときにしか変わらないので、心拍の更新には相乗りさせない
        scope.launch { runCatching { sleepScoreRequester.requestUpdateAll() } }
        val now = System.currentTimeMillis()
        val shown = applied.forGlance(now)
        updateTracker.recordForcedPush(
            state = shown.evaluation.state,
            petHeartRateColor = shown.evaluation.petHeartRateColor,
            motionState = shown.snapshot.motionState,
            bpm = shown.snapshot.currentHeartRateBpm,
            calmScore = shown.evaluation.calmScore,
            nowMs = now
        )
        forceRefreshComplicationsAndTile()
    }

    private fun persistSnapshotIfNeeded(
        snapshot: BiometricSnapshot,
        state: OmamoriState,
        petHeartRateColor: PetHeartRateColor?,
        lastJudged: JudgedState?,
        scenario: SimulationScenario
    ) {
        val now = System.currentTimeMillis()
        val changedSignificantly = lastPersistedState != state ||
            lastPersistedPetHeartRateColor != petHeartRateColor ||
            lastPersistedMotion != snapshot.motionState ||
            lastPersistedOnBody != snapshot.isWatchOnBody ||
            lastPersistedScenario != scenario
        val anyFieldChanged = changedSignificantly ||
            lastPersistedBpm != snapshot.currentHeartRateBpm ||
            lastPersistedSustainedSec != snapshot.sustainedElevationSeconds ||
            lastPersistedSustainedPetSec != snapshot.sustainedPetElevationSeconds
        val elapsed = now - lastSnapshotPersistMs
        if (!changedSignificantly) {
            if (!anyFieldChanged && elapsed < UNCHANGED_SNAPSHOT_PERSIST_INTERVAL_MS) {
                return
            }
            if (anyFieldChanged && elapsed < MIN_SNAPSHOT_PERSIST_INTERVAL_MS) {
                return
            }
        }
        lastPersistedState = state
        lastPersistedPetHeartRateColor = petHeartRateColor
        lastPersistedMotion = snapshot.motionState
        lastPersistedBpm = snapshot.currentHeartRateBpm
        lastPersistedOnBody = snapshot.isWatchOnBody
        lastPersistedScenario = scenario
        lastPersistedSustainedSec = snapshot.sustainedElevationSeconds
        lastPersistedSustainedPetSec = snapshot.sustainedPetElevationSeconds
        lastSnapshotPersistMs = now

        val coalescedSamples: LearnedBaseline? = synchronized(baselineLock) {
            if (samplesDirty) {
                samplesDirty = false
                lastSamplesPersistMs = now
                learnedSnapshot()
            } else {
                null
            }
        }

        scope.launch {
            snapshotWriteMutex.withLock {
                context.watchDataStore.edit { prefs ->
                    val bpm = snapshot.currentHeartRateBpm
                    if (bpm != null) {
                        prefs[Keys.LAST_LIVE_BPM] = bpm
                    } else {
                        prefs.remove(Keys.LAST_LIVE_BPM)
                    }
                    prefs[Keys.LAST_MOTION_STATE] = snapshot.motionState.name
                    val activity = snapshot.activityLevel
                    if (activity != null) {
                        prefs[Keys.LAST_ACTIVITY_LEVEL] = activity.name
                    } else {
                        prefs.remove(Keys.LAST_ACTIVITY_LEVEL)
                    }
                    if (lastJudged != null) {
                        prefs[Keys.LAST_JUDGED_STATE] = lastJudged.state.name
                    } else {
                        prefs.remove(Keys.LAST_JUDGED_STATE)
                    }
                    val judgedColor = lastJudged?.petHeartRateColor
                    if (judgedColor != null) {
                        prefs[Keys.LAST_JUDGED_COLOR] = judgedColor.name
                    } else {
                        prefs.remove(Keys.LAST_JUDGED_COLOR)
                    }
                    prefs[Keys.LAST_ON_BODY] = snapshot.isWatchOnBody
                    prefs[Keys.LAST_SAMPLE_EPOCH_MS] = snapshot.sampledAtEpochMs
                    prefs[Keys.LAST_SIM_SCENARIO] = scenario.name
                    prefs[Keys.LAST_SUSTAINED_ELEVATION_SEC] = snapshot.sustainedElevationSeconds
                    prefs[Keys.LAST_SUSTAINED_PET_ELEVATION_SEC] = snapshot.sustainedPetElevationSeconds
                    if (coalescedSamples != null) {
                        prefs[Keys.LEARNED_BASELINE] = OmamoriJson.encode(coalescedSamples)
                        prefs.remove(Keys.LEARNED_SAMPLES)
                    }
                }
            }
        }
    }

    /**
     * 毎秒のコンプリケーション更新は Wear OS のスロットリング対象になるため、
     * 状態・移動文脈・計測有無の切り替わりは即時プッシュし、心拍・落ち着きスコア変化は 30 秒以上間隔を空けて
     * 影響するコンプリケーションとタイルのみをバックグラウンドでプッシュする。
     */
    private fun maybeRefreshComplicationsAndTile(
        uiState: WatchUiState,
        hasNewReading: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ) {
        // 文字盤とタイルに実際に出る状態（最後の実測を保った状態）が変わったときだけ更新する
        val shown = uiState.forGlance(nowMs)
        val targets = updateTracker.evaluateTargetsAndMark(
            state = shown.evaluation.state,
            motionState = shown.snapshot.motionState,
            bpm = shown.snapshot.currentHeartRateBpm,
            calmScore = shown.evaluation.calmScore,
            nowMs = nowMs,
            petHeartRateColor = shown.evaluation.petHeartRateColor,
            activityLevel = shown.snapshot.activityLevel
        )
        // Renew the display deadline while fresh, unchanged samples continue arriving.
        val allTargeted = targets.petState && targets.heartRate && targets.tile
        val renew = !allTargeted && hasNewReading && nowMs - lastDisplayRenewalMs >= GLANCE_RENEWAL_INTERVAL_MS
        if (allTargeted || renew) lastDisplayRenewalMs = nowMs
        if (targets.any || renew) {
            refreshTargetsAsync(if (renew) ComplicationRefreshTargets(true, true, true) else targets)
        }
    }

    private fun refreshTargetsAsync(targets: ComplicationRefreshTargets) {
        scope.launch {
            runCatching {
                if (targets.petState) {
                    petStateRequester.requestUpdateAll()
                }
                if (targets.heartRate) {
                    heartRateRequester.requestUpdateAll()
                    watchFaceHeartRateRequester.requestUpdateAll()
                }
                if (targets.tile) {
                    tileUpdater.requestUpdate(OmamoriTileService::class.java)
                }
            }
        }
    }

    /** 計測を止めている間も、保っていた表示の期限切れを文字盤とタイルへ伝える。 */
    fun refreshGlanceIfChanged() = maybeRefreshComplicationsAndTile(_uiState.value)

    fun forceRefreshComplicationsAndTile() {
        lastDisplayRenewalMs = System.currentTimeMillis()
        refreshTargetsAsync(ComplicationRefreshTargets(petState = true, heartRate = true, tile = true))
    }
}

internal data class ComplicationRefreshTargets(
    val petState: Boolean,
    val heartRate: Boolean,
    val tile: Boolean
) {
    val any: Boolean get() = petState || heartRate || tile
}

/**
 * コンプリケーション＆タイルの更新スロットリング判定をカプセル化するヘルパー。
 */
internal class ComplicationUpdateTracker {
    private var lastPushedMs: Long = 0L
    private var lastTilePushedMs: Long = 0L
    private var lastState: OmamoriState? = null
    private var lastPetHeartRateColor: PetHeartRateColor? = null
    private var lastMotionState: MotionState? = null
    private var lastActivityLevel: ActivityLevel? = null
    private var lastHasBpm: Boolean? = null
    private var lastBpmBucket: Int? = null
    private var lastCalmBucket: Int? = null
    private var lastTileBpmBucket: Int? = null
    private var lastTileCalmBucket: Int? = null

    @Synchronized
    fun shouldPushAndMark(
        state: OmamoriState,
        motionState: MotionState,
        bpm: Int?,
        calmScore: Int,
        nowMs: Long,
        petHeartRateColor: PetHeartRateColor? = null
    ): Boolean {
        val hasBpm = bpm != null
        val bpmBucket = bpm?.let { it / 3 }
        val calmBucket = calmScore / 5

        val urgentTransition = lastState != state ||
            lastPetHeartRateColor != petHeartRateColor ||
            lastMotionState != motionState ||
            lastHasBpm != hasBpm
        val elapsed = nowMs - lastPushedMs
        val throttledMetricChange = elapsed >= 30_000L && (
            (bpmBucket != null && bpmBucket != lastBpmBucket) ||
                calmBucket != lastCalmBucket
            )
        val heartbeatElapsed = elapsed >= 300_000L

        if (!urgentTransition && !throttledMetricChange && !heartbeatElapsed) {
            return false
        }

        lastState = state
        lastPetHeartRateColor = petHeartRateColor
        lastMotionState = motionState
        lastHasBpm = hasBpm
        lastBpmBucket = bpmBucket
        lastCalmBucket = calmBucket
        lastPushedMs = nowMs
        lastTileBpmBucket = bpmBucket
        lastTileCalmBucket = calmBucket
        lastTilePushedMs = nowMs
        return true
    }

    @Synchronized
    fun evaluateTargetsAndMark(
        state: OmamoriState,
        motionState: MotionState,
        bpm: Int?,
        calmScore: Int,
        nowMs: Long,
        petHeartRateColor: PetHeartRateColor? = null,
        activityLevel: ActivityLevel? = null
    ): ComplicationRefreshTargets {
        val hasBpm = bpm != null
        val bpmBucket = bpm?.let { it / 3 }
        val calmBucket = calmScore / 5

        val urgentTransition = lastState != state ||
            lastPetHeartRateColor != petHeartRateColor ||
            lastMotionState != motionState ||
            lastHasBpm != hasBpm
        val elapsed = nowMs - lastPushedMs
        val tileElapsed = nowMs - lastTilePushedMs
        val bpmChanged = bpmBucket != null && bpmBucket != lastBpmBucket
        val calmChanged = calmBucket != lastCalmBucket
        val heartbeatElapsed = elapsed >= 300_000L

        val pushPetState = urgentTransition || (elapsed >= 30_000L && calmChanged) || heartbeatElapsed
        // 立ち止まりながら歩くと細かく入れ替わるので、動きの強さだけの変化は間隔を空ける
        val activityChanged = elapsed >= 30_000L && lastActivityLevel != activityLevel
        val pushHeartRate = urgentTransition || activityChanged || (elapsed >= 30_000L && bpmChanged) || heartbeatElapsed
        val pushTile = urgentTransition || activityChanged ||
            (tileElapsed >= 90_000L && ((bpmBucket != null && bpmBucket != lastTileBpmBucket) || calmBucket != lastTileCalmBucket)) ||
            tileElapsed >= 300_000L

        if (pushPetState || pushHeartRate) {
            lastState = state
            lastPetHeartRateColor = petHeartRateColor
            lastMotionState = motionState
            lastHasBpm = hasBpm
            if (pushHeartRate) lastBpmBucket = bpmBucket
            if (pushHeartRate) lastActivityLevel = activityLevel
            if (pushPetState) lastCalmBucket = calmBucket
            lastPushedMs = nowMs
        }
        if (pushTile) {
            lastTileBpmBucket = bpmBucket
            lastTileCalmBucket = calmBucket
            lastTilePushedMs = nowMs
        }
        return ComplicationRefreshTargets(
            petState = pushPetState,
            heartRate = pushHeartRate,
            tile = pushTile
        )
    }

    @Synchronized
    fun recordForcedPush(
        state: OmamoriState,
        motionState: MotionState,
        bpm: Int?,
        calmScore: Int,
        nowMs: Long,
        petHeartRateColor: PetHeartRateColor?
    ) {
        lastState = state
        lastPetHeartRateColor = petHeartRateColor
        lastMotionState = motionState
        lastHasBpm = bpm != null
        lastBpmBucket = bpm?.let { it / 3 }
        lastCalmBucket = calmScore / 5
        lastPushedMs = nowMs
        lastTileBpmBucket = lastBpmBucket
        lastTileCalmBucket = lastCalmBucket
        lastTilePushedMs = nowMs
    }
}
