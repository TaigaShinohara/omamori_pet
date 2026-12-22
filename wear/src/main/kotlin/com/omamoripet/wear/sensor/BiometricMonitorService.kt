package com.omamoripet.wear.sensor

import android.Manifest
import android.app.ForegroundServiceStartNotAllowedException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.health.services.client.data.DataPointContainer
import androidx.health.services.client.data.DataType
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.omamoripet.shared.domain.ActivityLevelTracker
import com.omamoripet.shared.domain.BaselineLearningHours
import com.omamoripet.shared.domain.CalmStateEvaluator
import com.omamoripet.shared.domain.MotionStillnessTracker
import com.omamoripet.shared.domain.FreshHeartRateTracker
import com.omamoripet.shared.domain.RestingBaselineLearner
import com.omamoripet.shared.domain.SustainedElevationTracker
import com.omamoripet.shared.model.ActivityLevel
import com.omamoripet.shared.model.BiometricSnapshot
import com.omamoripet.shared.model.CalmEventAction
import com.omamoripet.shared.model.CalmEventRecord
import com.omamoripet.shared.model.CalmEvaluation
import com.omamoripet.shared.model.MonitoringPause
import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.OmamoriState
import com.omamoripet.shared.model.PetHeartRateColor
import com.omamoripet.shared.sync.toWatchLivePayload
import com.omamoripet.wear.OmamoriWearApplication
import com.omamoripet.wear.R
import com.omamoripet.wear.alert.CalmAlertNotifier
import com.omamoripet.wear.data.SimulationScenario
import com.omamoripet.wear.data.WatchStateRepository
import com.omamoripet.wear.data.effectivePreferences
import com.omamoripet.wear.data.CalibrationResult
import com.omamoripet.wear.data.WatchUiState
import com.omamoripet.wear.sync.WatchSyncClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalTime
import java.util.UUID
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Wear Health Services の心拍計測と加速度センサーの静止判定を統合し、
 * 「平常時なのに心拍が高い」状態を検知して通知・Data Layer同期を行うフォアグラウンドサービス。
 */
class BiometricMonitorService : LifecycleService(), SensorEventListener {

    companion object {
        /**
         * 静止判定のサンプリング周期（5Hz。SENSOR_DELAY_NORMAL と同じ値）。腕振りや歩行は 0.5〜3Hz のため、
         * 1秒周期まで下げると周期が重なって分散がほぼ 0 になり、動いていても静止と判定し得る。画面オフでも変えない。
         */
        private const val ACCEL_SAMPLING_PERIOD_US = 200_000
        /** 分散の計算に使う最新サンプル数（5Hz で約6秒分）。 */
        private const val ACCEL_VARIANCE_SAMPLES = 30
        const val ACTION_START_CALIBRATION = "com.omamoripet.wear.ACTION_START_CALIBRATION"
        const val PERMISSION_READ_HEART_RATE = "android.permission.health.READ_HEART_RATE"
        private const val ACCEL_BATCH_LATENCY_INTERACTIVE_US = 4_000_000
        private const val ACCEL_BATCH_LATENCY_IDLE_US = 12_000_000
        private const val EVAL_TICK_INTERACTIVE_MS = 5_000L
        private const val EVAL_TICK_OFF_BODY_MS = 60_000L
        private const val EVAL_TICK_PAUSED_MS = 60_000L
        /** 静止時心拍の学習は1分に1件まで（短い時間の値が1日分の中で偏って多くならないようにする）。 */
        private const val BASELINE_LEARNING_INTERVAL_MS = 60_000L
        private const val SYNC_MIN_BPM_DELTA_INTERACTIVE_MS = 15_000L
        private const val SYNC_MIN_BPM_DELTA_SCREEN_OFF_MS = 45_000L
        private const val SYNC_BPM_DELTA_INTERACTIVE = 2
        private const val SYNC_BPM_DELTA_SCREEN_OFF = 4
        private const val SYNC_HEARTBEAT_INTERVAL_MS = 60_000L
        /** 画面オフ中の間隔。スマホ側の MeasurementFreshness.WATCH_STATE_MAX_AGE_MS より十分短くする。 */
        private const val SYNC_HEARTBEAT_SCREEN_OFF_INTERVAL_MS = 180_000L

        fun heartRatePermission(): String =
            if (Build.VERSION.SDK_INT >= 36) PERMISSION_READ_HEART_RATE else Manifest.permission.BODY_SENSORS

        fun backgroundHeartRatePermission(): String = if (Build.VERSION.SDK_INT >= 36) {
            "android.permission.health.READ_HEALTH_DATA_IN_BACKGROUND"
        } else Manifest.permission.BODY_SENSORS_BACKGROUND

        fun hasBackgroundHeartRatePermission(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, backgroundHeartRatePermission()) == PackageManager.PERMISSION_GRANTED

        fun hasHeartRatePermission(context: Context): Boolean =
            ActivityCompat.checkSelfPermission(context, heartRatePermission()) == PackageManager.PERMISSION_GRANTED

        fun canStartHealthForegroundService(context: Context): Boolean {
            val hasActivity = ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.ACTIVITY_RECOGNITION
            ) == PackageManager.PERMISSION_GRANTED
            return hasActivity && hasHeartRatePermission(context)
        }

        fun start(context: Context, startCalibration: Boolean = false) {
            if (!canStartHealthForegroundService(context)) return
            val intent = Intent(context, BiometricMonitorService::class.java).apply {
                if (startCalibration) action = ACTION_START_CALIBRATION
            }
            runCatching {
                context.startForegroundService(intent)
            }
        }
    }

    private lateinit var repository: WatchStateRepository
    private lateinit var syncClient: WatchSyncClient
    private var sensorManager: SensorManager? = null
    private var foregroundStarted = false
    private var sensorThread: HandlerThread? = null
    private var sensorHandler: Handler? = null

    private val stillnessTracker = MotionStillnessTracker(requiredStillMs = 180_000L, accelVarianceThreshold = 0.35)
    private val motionWindow = MotionSampleWindow()
    private val stepWindow = StepWindow()
    private val activityTracker = ActivityLevelTracker()
    private val bodyStateTracker = WatchBodyStateTracker()

    private val sensorStateLock = Any()
    private val heartRates = FreshHeartRateTracker()
    private val bootClock = BootClockOffset(System::currentTimeMillis, SystemClock::elapsedRealtime)
    @Volatile
    private var isWatchOnBody: Boolean = true
    @Volatile
    private var isExplicitlyOffBody: Boolean = false
    @Volatile
    private var isScreenInteractive: Boolean = true
    /** 画面が点いた時刻。文字盤に出す実測を取り終えたら null に戻す。 */
    @Volatile
    private var screenOnElapsedMs: Long? = null
    private var lastEvaluationElapsedMs = 0L
    private var latestMotionState: MotionState = MotionState.RECENT_MOVEMENT
    private var latestActivityLevel: ActivityLevel? = null
    private val alertElevationTracker = SustainedElevationTracker()
    private val petElevationTracker = SustainedElevationTracker()
    /** じっとしている間と軽く動いている間を通して数える。手首を動かすたびに数え直さない。 */
    private val lightElevationTracker = SustainedElevationTracker()
    @Volatile
    private var stepDetectorRegistered = false
    private var accelRegistered = false
    private var offBodySensorRegistered = false
    private var currentAccelBatchLatencyUs = ACCEL_BATCH_LATENCY_INTERACTIVE_US
    private val heartMode = MutableStateFlow(HeartRateMode.STOPPED)
    private fun changeHeartRateMode(mode: HeartRateMode) {
        if (mode != heartMode.value) {
            heartRates.clear()
            if (heartMode.value == HeartRateMode.SPOT && mode != HeartRateMode.SPOT) {
                val prevOnBody = isWatchOnBody
                applyBodyState(bodyStateTracker.clearMeasureAvailability(), prevOnBody)
            }
            heartMode.value = mode
        }
    }
    private var calibrationJob: Job? = null
    private var screenReceiverRegistered = false

    private val evalWakeup = Channel<Unit>(Channel.CONFLATED)

    private var lastSyncPushMs = 0L
    private var lastUrgentPushMs = 0L
    private var lastSyncedState: OmamoriState? = null
    private var lastSyncedPetHeartRateColor: PetHeartRateColor? = null
    private var lastSyncedBaselineBpm: Int? = null
    private var lastSyncedMotion: MotionState? = null
    private var lastSyncedActivity: ActivityLevel? = null
    private var lastSyncedOnBody: Boolean? = null
    private var lastSyncedPause: MonitoringPause? = null
    private var lastSyncedBpm: Int? = null

    private val monitor by lazy { HeartRateMonitor(this) }

    private val offBodySensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (event.sensor.type != Sensor.TYPE_LOW_LATENCY_OFFBODY_DETECT) return
            val rawValue = event.values.firstOrNull() ?: return
            val onBody = rawValue != 0.0f
            val eventElapsedMs = if (event.timestamp > 0L) {
                event.timestamp / 1_000_000L
            } else {
                SystemClock.elapsedRealtime()
            }
            val prevOnBody = isWatchOnBody
            val state = bodyStateTracker.onOffBodySensorChanged(onBody, eventElapsedMs)
            applyBodyState(state, prevOnBody)
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private fun applyBodyState(state: WatchBodyState, prevOnBody: Boolean) {
        isWatchOnBody = state.isOnBody
        isExplicitlyOffBody = state.isExplicitlyOffBody
        if (!state.isOnBody) {
            heartRates.clear()
        }
        if (prevOnBody != state.isOnBody) {
            evalWakeup.trySend(Unit)
        }
    }

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON -> {
                    isScreenInteractive = true
                    screenOnElapsedMs = SystemClock.elapsedRealtime()
                    evalWakeup.trySend(Unit)
                }
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenInteractive = false
                    evalWakeup.trySend(Unit)
                }
            }
        }
    }

    private fun onHeartUpdate(update: HeartUpdate) {
        when (update) {
            is HeartUpdate.Samples -> onHeartSamples(update.data)
            is HeartUpdate.Status -> {
                val prevOnBody = isWatchOnBody
                val state = bodyStateTracker.onMeasureAvailabilityChanged(update.availability)
                applyBodyState(state, prevOnBody)
            }
        }
    }

    private fun onHeartSamples(data: DataPointContainer) {
        val points = data.getData(DataType.HEART_RATE_BPM)
        val point = points.maxByOrNull { it.timeDurationFromBoot } ?: return
        if (repository.uiState.value.simulationScenario == SimulationScenario.LIVE_SENSORS &&
            repository.feelingContext.state.value.enabledSince != null
        ) {
            val wallNow = System.currentTimeMillis()
            for (sample in points) {
                val observedBpm = sample.value.toInt()
                if (observedBpm in 35..220) {
                    repository.feelingContext.heartRate(
                        bootClock.toEpochMs(sample.timeDurationFromBoot.toMillis()), observedBpm, wallNow
                    )
                }
            }
        }
        val bpm = point.value.toInt()
        if (bpm in 35..220) {
            val sampleElapsedMs = point.timeDurationFromBoot.toMillis()
            val nowElapsedMs = SystemClock.elapsedRealtime()
            val prevOnBody = isWatchOnBody
            val hadReading = heartRates.current(nowElapsedMs) != null
            val state = bodyStateTracker.onHeartRateSample(sampleElapsedMs, nowElapsedMs)
            if (state.isOnBody) {
                // passive ではまとめて届くため、最新の1件だけでなく全サンプルを古い順に残す
                var alreadyOrdered = true
                for (i in 1 until points.size) {
                    if (points[i].timeDurationFromBoot < points[i - 1].timeDurationFromBoot) {
                        alreadyOrdered = false
                        break
                    }
                }
                val ordered = if (alreadyOrdered) points else points.sortedBy { it.timeDurationFromBoot }
                for (sample in ordered) {
                    heartRates.record(sample.value.toInt(), sample.timeDurationFromBoot.toMillis())
                }
            }
            applyBodyState(state, prevOnBody)
            // 値がなかったところへ届いた1件目は、次の tick を待たずに文字盤へ出す
            val firstReading = !hadReading && heartRates.current(nowElapsedMs) != null
            if (firstReading || EvaluationSchedule.shouldWakeForSamples(heartMode.value, isScreenInteractive, state.isOnBody)) {
                evalWakeup.trySend(Unit)
            }
        }
    }

    private fun tryStartForeground(): Boolean {
        CalmAlertNotifier.ensureChannels(this)
        val ongoingNotification = NotificationCompat.Builder(this, CalmAlertNotifier.CHANNEL_MONITOR)
            .setSmallIcon(R.drawable.pet_calm_mono)
            .setContentTitle(getString(R.string.notif_monitor_title))
            .setContentText(getString(R.string.notif_monitor_body))
            .setOngoing(true)
            .setSilent(true)
            .build()
        return try {
            ServiceCompat.startForeground(
                this,
                CalmAlertNotifier.NOTIF_ID_MONITOR,
                ongoingNotification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
            )
            true
        } catch (_: SecurityException) {
            false
        } catch (_: ForegroundServiceStartNotAllowedException) {
            false
        }
    }

    override fun onCreate() {
        super.onCreate()
        val app = application as OmamoriWearApplication
        repository = app.repository
        syncClient = app.syncClient
        sensorManager = getSystemService(SensorManager::class.java)
        isScreenInteractive = getSystemService(PowerManager::class.java)?.isInteractive ?: true
        if (isScreenInteractive) screenOnElapsedMs = SystemClock.elapsedRealtime()

        if (!canStartHealthForegroundService(this) || !tryStartForeground()) {
            stopSelf()
            return
        }
        foregroundStarted = true

        sensorThread = HandlerThread("OmamoriAccel", Process.THREAD_PRIORITY_BACKGROUND).apply { start() }
        sensorHandler = Handler(sensorThread!!.looper)

        val screenFilter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        ContextCompat.registerReceiver(this, screenStateReceiver, screenFilter, ContextCompat.RECEIVER_NOT_EXPORTED)
        screenReceiverRegistered = true

        lifecycleScope.launch {
            heartMode.collectLatest { mode ->
                if (mode != HeartRateMode.STOPPED) monitor.updates(mode).collect { update ->
                    if (heartMode.value == mode) onHeartUpdate(update)
                }
            }
        }
        lifecycleScope.launch {
            app.uiVisible.collect { evalWakeup.trySend(Unit) }
        }
        startEvaluationLoop()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (!foregroundStarted || !canStartHealthForegroundService(this)) {
            if (foregroundStarted) {
                runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
                foregroundStarted = false
            }
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_START_CALIBRATION) {
            startOneMinuteCalibration()
            evalWakeup.trySend(Unit)
        }
        if (::repository.isInitialized && repository.uiState.value.simulationScenario == SimulationScenario.LIVE_SENSORS) {
            evalWakeup.trySend(Unit)
        }
        return START_STICKY
    }

    private fun registerOffBodySensor() {
        val manager = sensorManager ?: return
        val offBodySensor = manager.getDefaultSensor(Sensor.TYPE_LOW_LATENCY_OFFBODY_DETECT) ?: return
        val handler = sensorHandler ?: return
        synchronized(sensorStateLock) {
            if (offBodySensorRegistered) return
            offBodySensorRegistered = manager.registerListener(
                offBodySensorListener,
                offBodySensor,
                SensorManager.SENSOR_DELAY_NORMAL,
                handler
            )
        }
    }

    private fun unregisterOffBodySensor() {
        val manager = sensorManager ?: return
        synchronized(sensorStateLock) {
            if (offBodySensorRegistered) {
                manager.unregisterListener(offBodySensorListener)
                offBodySensorRegistered = false
            }
        }
    }

    private fun registerAccelerometer(batchLatencyUs: Int) {
        val manager = sensorManager ?: return
        val accel = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        val handler = sensorHandler ?: return
        synchronized(sensorStateLock) {
            if (accelRegistered && currentAccelBatchLatencyUs == batchLatencyUs) return
            if (accelRegistered) {
                manager.unregisterListener(this)
                accelRegistered = false
            }
            accelRegistered = manager.registerListener(
                this,
                accel,
                ACCEL_SAMPLING_PERIOD_US,
                batchLatencyUs,
                handler
            )
            if (accelRegistered) {
                currentAccelBatchLatencyUs = batchLatencyUs
            }
            // 歩行の見分けに使う。ない端末では加速度だけで見分ける
            stepDetectorRegistered = manager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)?.let {
                manager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL, batchLatencyUs, handler)
            } ?: false
        }
    }

    private fun unregisterAccelerometer() {
        val manager = sensorManager
        synchronized(sensorStateLock) {
            if (accelRegistered) {
                manager?.unregisterListener(this)
                accelRegistered = false
                stepDetectorRegistered = false
            }
        }
        motionWindow.clear()
        stepWindow.clear()
    }

    private fun unregisterSensors() {
        changeHeartRateMode(HeartRateMode.STOPPED)
        stillnessTracker.reset()
        activityTracker.reset()
        alertElevationTracker.reset()
        petElevationTracker.reset()
        lightElevationTracker.reset()
        unregisterAccelerometer()
        unregisterOffBodySensor()
        val resetState = bodyStateTracker.reset()
        isWatchOnBody = resetState.isOnBody
        isExplicitlyOffBody = resetState.isExplicitlyOffBody
        lastEvaluationElapsedMs = 0L
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type == Sensor.TYPE_STEP_DETECTOR) {
            stepWindow.record(event.timestamp / 1_000_000L)
            return
        }
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
        val x = event.values[0].toDouble()
        val y = event.values[1].toDouble()
        val z = event.values[2].toDouble()
        val mag = sqrt(x * x + y * y + z * z)
        motionWindow.record(event.timestamp / 1_000_000L, mag)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun recordActivity(atElapsed: Long, variance: Double?, lightBaselineBpm: Int): ActivityLevel? =
        activityTracker.record(
            atMs = atElapsed,
            accelVariance = variance,
            recentSteps = if (stepDetectorRegistered) {
                stepWindow.stepsWithin(atElapsed, ActivityLevelTracker.STEP_WINDOW_MS)
            } else {
                null
            },
            isStillConfirmed = latestMotionState == MotionState.STILL_CONFIRMED,
            bpm = heartRates.current(atElapsed)?.bpm,
            lightBaselineBpm = lightBaselineBpm
        )

    private fun computeAccelVariance(nowElapsed: Long): Double? =
        motionWindow.variance(nowElapsed, currentAccelBatchLatencyUs / 1_000L + 6_000L, ACCEL_VARIANCE_SAMPLES)

    private data class EvalPolicyKey(
        val quietHoursEnabled: Boolean,
        val quietHoursStartHour: Int,
        val quietHoursEndHour: Int,
        val isBreathingActive: Boolean,
        val isCalibrating: Boolean
    )

    private fun heartRateMode(state: WatchUiState, pause: MonitoringPause): HeartRateMode {
        val visible = (application as OmamoriWearApplication).uiVisible.value
        if ((visible && isScreenInteractive) || state.isBreathingActive || state.isCalibrating) return HeartRateMode.SPOT
        if (pause != MonitoringPause.NONE) return HeartRateMode.STOPPED
        // 画面が点いた直後だけ1秒ごとの計測にして、文字盤をいまの状態にする
        return if (screenOnSpotActive()) HeartRateMode.SPOT else HeartRateMode.PASSIVE
    }

    private fun screenOnSpotActive(): Boolean {
        val nowElapsed = SystemClock.elapsedRealtime()
        if (EvaluationSchedule.screenOnSpotFinished(isScreenInteractive, heartRates.current(nowElapsed) != null)) {
            screenOnElapsedMs = null
        }
        return EvaluationSchedule.screenOnSpotActive(nowElapsed, screenOnElapsedMs)
    }

    private fun startEvaluationLoop() {
        lifecycleScope.launch(Dispatchers.Default) {
            repository.awaitInitialized()
            launch {
                repository.uiState
                    .map {
                        EvalPolicyKey(
                            quietHoursEnabled = it.preferences.quietHoursEnabled,
                            quietHoursStartHour = it.preferences.quietHoursStartHour,
                            quietHoursEndHour = it.preferences.quietHoursEndHour,
                            isBreathingActive = it.isBreathingActive,
                            isCalibrating = it.isCalibrating
                        )
                    }
                    .distinctUntilChanged()
                    .collectLatest {
                        evalWakeup.trySend(Unit)
                    }
            }
            launch {
                repository.feelingContext.state
                    .map { it.enabledSince != null }
                    .distinctUntilChanged()
                    .collectLatest {
                        evalWakeup.trySend(Unit)
                    }
            }
            repository.uiState
                .map { it.simulationScenario }
                .distinctUntilChanged()
                .collectLatest { scenario ->
                    if (scenario == SimulationScenario.LIVE_SENSORS) {
                        while (isActive) {
                            val nextDelayMs = evaluateLiveTick()
                            withTimeoutOrNull(nextDelayMs) {
                                evalWakeup.receive()
                            }
                        }
                    } else {
                        // デモ中は実センサー・ティックを止めてバッテリーと CPU を節約し、切替時のみ通知・同期
                        // （呼吸開始・終了時は WatchStateRepository.setBreathingActive が即時同期するため重複送信しない）
                        unregisterSensors()
                        pushCurrentDemoSnapshotOnce()
                    }
                }
        }
    }

    private suspend fun pushCurrentDemoSnapshotOnce() {
        val currentState = repository.uiState.value
        val snapshot = currentState.snapshot
        val evaluation = currentState.evaluation
        // デモの通知は記録しない（本物の通知をクールダウンで止めないため）
        postAlertIfEligible(snapshot, evaluation)
        pushLiveStateIfNeeded(
            snapshot = snapshot,
            evaluation = evaluation,
            forceUrgent = true,
            now = System.currentTimeMillis()
        )
    }

    private fun postAlertIfEligible(snapshot: BiometricSnapshot, evaluation: CalmEvaluation): Boolean {
        val bpm = snapshot.currentHeartRateBpm ?: return false
        val delta = evaluation.deltaFromRestingBpm ?: return false
        return evaluation.shouldTriggerAlert && CalmAlertNotifier.notifyGentleElevation(this, bpm, delta)
    }

    private suspend fun evaluateLiveTick(): Long {
        if (!canStartHealthForegroundService(this)) {
            unregisterSensors()
            if (foregroundStarted) {
                runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
                foregroundStarted = false
            }
            stopSelf()
            return EVAL_TICK_PAUSED_MS
        }

        val currentState = repository.uiState.value

        val pause = repository.currentMonitoringPause()
        repository.setMonitoringPause(pause)
        val mode = heartRateMode(currentState, pause)
        if (mode == HeartRateMode.STOPPED) {
            unregisterSensors()
            val old = currentState.snapshot
            if (old.currentHeartRateBpm != null || currentState.evaluation.state != OmamoriState.RESTING ||
                lastSyncedBpm != null
            ) {
                val now = System.currentTimeMillis()
                val empty = old.copy(currentHeartRateBpm = null, motionState = MotionState.RECENT_MOVEMENT,
                    sampledAtEpochMs = now, sustainedElevationSeconds = 0, sustainedPetElevationSeconds = 0,
                    activityLevel = null, sustainedLightElevationSeconds = 0)
                val evaluation = repository.updateSensorSnapshot(empty)
                pushLiveStateIfNeeded(empty, evaluation, forceUrgent = true, now = now)
            } else {
                repository.refreshGlanceIfChanged()
                // 値はもう空でも、休んでいる理由が変わったらスマホへ知らせる
                if (lastSyncedPause != pause) {
                    pushLiveStateIfNeeded(old, currentState.evaluation, forceUrgent = true, now = System.currentTimeMillis())
                }
            }
            return EVAL_TICK_PAUSED_MS
        }

        changeHeartRateMode(mode)
        registerOffBodySensor()

        val now = System.currentTimeMillis()
        val baseline = repository.resolveCurrentBaseline()
        val nowElapsed = SystemClock.elapsedRealtime()

        val previousEvaluationElapsedMs = lastEvaluationElapsedMs
        val gapDecision = TickGapPolicy.evaluate(previousEvaluationElapsedMs, nowElapsed)
        val lightBaselineBpm = repository.resolveLightBaseline(baseline.bpm)
        if (gapDecision.resetStillness) {
            stillnessTracker.reset()
            activityTracker.reset()
        }
        if (gapDecision.resetElevation) {
            alertElevationTracker.reset()
            petElevationTracker.reset()
            lightElevationTracker.reset()
        }
        lastEvaluationElapsedMs = nowElapsed

        if (!isWatchOnBody) {
            heartRates.drainNew()
            unregisterAccelerometer()
            stillnessTracker.reset()
            activityTracker.reset()
            alertElevationTracker.reset()
            petElevationTracker.reset()
            lightElevationTracker.reset()
            lastEvaluationElapsedMs = 0L
            if (isExplicitlyOffBody) {
                repository.feelingContext.movement(now, MotionState.OFF_BODY)
            }
            val prevSnap = currentState.snapshot
            val unchangedOffBody = prevSnap.currentHeartRateBpm == null &&
                prevSnap.restingBaselineBpm == baseline.bpm &&
                prevSnap.baselineSource == baseline.source &&
                prevSnap.motionState == MotionState.OFF_BODY &&
                !prevSnap.isWatchOnBody &&
                prevSnap.sustainedElevationSeconds == 0 &&
                prevSnap.sustainedPetElevationSeconds == 0 &&
                !prevSnap.isSimulated
            val snapshot = BiometricSnapshot(
                currentHeartRateBpm = null,
                restingBaselineBpm = baseline.bpm,
                baselineSource = baseline.source,
                motionState = MotionState.OFF_BODY,
                isWatchOnBody = false,
                sustainedElevationSeconds = 0,
                sustainedPetElevationSeconds = 0,
                sampledAtEpochMs = if (unchangedOffBody) prevSnap.sampledAtEpochMs else now,
                isSimulated = false
            )
            val evaluation = repository.updateSensorSnapshot(snapshot)
            pushLiveStateIfNeeded(
                snapshot = snapshot,
                evaluation = evaluation,
                forceUrgent = false,
                now = now
            )
            return EVAL_TICK_OFF_BODY_MS
        }

        // 未登録のときだけ初期登録し、バッチ間隔の切り替えは評価結果が確定した末尾で 1 回だけ行う
        if (!accelRegistered) {
            val initialActiveTracking = isScreenInteractive ||
                currentState.isBreathingActive ||
                currentState.isCalibrating ||
                currentState.evaluation.state == OmamoriState.ELEVATED_AT_REST
            registerAccelerometer(
                if (initialActiveTracking) ACCEL_BATCH_LATENCY_INTERACTIVE_US else ACCEL_BATCH_LATENCY_IDLE_US
            )
        }

        // 画面オフで tick を間引いた分は、15秒ごとの静止判定を遡って行い、その間の動きを見落とさない
        EvaluationSchedule.motionCatchUpPoints(previousEvaluationElapsedMs, nowElapsed).forEach { atElapsed ->
            val pastVariance = computeAccelVariance(atElapsed) ?: return@forEach
            latestMotionState = stillnessTracker.recordSample(atElapsed, pastVariance)
            recordActivity(atElapsed, pastVariance, lightBaselineBpm)
            repository.feelingContext.movement(now - (nowElapsed - atElapsed), latestMotionState)
        }

        val variance = computeAccelVariance(nowElapsed)
        val awaitingAccelFlush = variance == null && gapDecision.isDozeDelayedTick && accelRegistered
        if (awaitingAccelFlush) {
            sensorManager?.flush(this)
        } else {
            latestMotionState = stillnessTracker.recordSample(nowElapsed, variance)
            latestActivityLevel = recordActivity(nowElapsed, variance, lightBaselineBpm)
        }
        when {
            isExplicitlyOffBody -> repository.feelingContext.movement(now, MotionState.OFF_BODY)
            variance != null && isWatchOnBody ->
                repository.feelingContext.movement(now, latestMotionState)
        }
        val newReadings = heartRates.drainNew()
        val reading = heartRates.current(nowElapsed)
        val bpm = reading?.bpm
        val isStillOnBody = isWatchOnBody && latestMotionState == MotionState.STILL_CONFIRMED
        // 値の大きさでは学習を拒まない（いまの基準が低すぎると、拒んだ分だけ二度と直らなくなる）。
        // 高い値は学習側の日ごとの 30 パーセンタイルと日をまたいだ中央値で抑え、夜は睡眠中の心拍を混ぜない
        val isLightOnBody = isWatchOnBody && !isStillOnBody && latestActivityLevel == ActivityLevel.LIGHT
        if (!currentState.isCalibrating && bpm != null && (isStillOnBody || isLightOnBody) &&
            BaselineLearningHours.isLearningHour(LocalTime.now().hour, currentState.preferences)
        ) {
            heartRates.takeForLearning(nowElapsed, BASELINE_LEARNING_INTERVAL_MS)?.let {
                val measuredAtMs = bootClock.toEpochMs(it.measuredAtElapsedMs)
                if (isStillOnBody) {
                    repository.recordStillHeartRateSample(it.bpm, measuredAtMs)
                } else {
                    repository.recordLightHeartRateSample(it.bpm, measuredAtMs)
                }
            }
        }
        val sustainedSec = alertElevationTracker.recordReadings(
            newReadings, isStillOnBody, baseline.bpm, currentState.effectivePreferences().elevationThresholdBpm, nowElapsed
        )
        val sustainedPetSec = petElevationTracker.recordReadings(
            newReadings, isStillOnBody, baseline.bpm, CalmStateEvaluator.PET_ELEVATION_THRESHOLD_BPM, nowElapsed
        )
        // まとめて遅れて届いた、歩いている間の心拍は数えない
        val judgeableSince = activityTracker.judgeableSinceMs
        val sustainedLightSec = lightElevationTracker.recordReadings(
            newReadings.filter { judgeableSince != null && it.measuredAtElapsedMs >= judgeableSince },
            isStillOnBody || isLightOnBody,
            lightBaselineBpm,
            CalmStateEvaluator.LIGHT_ELEVATION_THRESHOLD_BPM,
            nowElapsed
        )

        val effectiveMotion = if (isWatchOnBody) latestMotionState else MotionState.OFF_BODY
        val prevSnap = currentState.snapshot
        val sampledAtMs = if (reading != null) {
            bootClock.toEpochMs(reading.measuredAtElapsedMs)
        } else {
            val unchangedNoReading = prevSnap.currentHeartRateBpm == null &&
                prevSnap.restingBaselineBpm == baseline.bpm &&
                prevSnap.baselineSource == baseline.source &&
                prevSnap.motionState == effectiveMotion &&
                prevSnap.isWatchOnBody == isWatchOnBody &&
                prevSnap.sustainedElevationSeconds == sustainedSec &&
                prevSnap.sustainedPetElevationSeconds == sustainedPetSec &&
                prevSnap.sustainedLightElevationSeconds == sustainedLightSec &&
                prevSnap.activityLevel == latestActivityLevel &&
                !prevSnap.isSimulated
            if (unchangedNoReading) prevSnap.sampledAtEpochMs else now
        }

        val snapshot = BiometricSnapshot(
            currentHeartRateBpm = bpm,
            restingBaselineBpm = baseline.bpm,
            baselineSource = baseline.source,
            motionState = effectiveMotion,
            isWatchOnBody = isWatchOnBody,
            sustainedElevationSeconds = sustainedSec,
            sustainedPetElevationSeconds = sustainedPetSec,
            sampledAtEpochMs = sampledAtMs,
            isSimulated = false,
            activityLevel = latestActivityLevel,
            lightBaselineBpm = lightBaselineBpm,
            sustainedLightElevationSeconds = sustainedLightSec
        )

        val evaluation = repository.updateSensorSnapshot(snapshot)

        if (postAlertIfEligible(snapshot, evaluation)) {
            repository.markAlertSent(now)
            syncClient.sendCalmEvent(
                CalmEventRecord(
                    id = UUID.randomUUID().toString(),
                    timestampEpochMs = now,
                    peakBpm = snapshot.currentHeartRateBpm!!,
                    restingBaselineBpm = snapshot.restingBaselineBpm,
                    sustainedSeconds = snapshot.sustainedElevationSeconds,
                    actionTaken = CalmEventAction.ALERT_SENT,
                    isSimulated = false
                )
            )
        }

        pushLiveStateIfNeeded(
            snapshot = snapshot,
            evaluation = evaluation,
            forceUrgent = false,
            now = now
        )

        val stayActive = isScreenInteractive ||
            mode == HeartRateMode.SPOT ||
            currentState.isBreathingActive ||
            currentState.isCalibrating ||
            sustainedSec > 0 ||
            sustainedPetSec > 0 ||
            sustainedLightSec > 0 ||
            evaluation.state == OmamoriState.ELEVATED_AT_REST
        registerAccelerometer(
            if (stayActive) ACCEL_BATCH_LATENCY_INTERACTIVE_US else ACCEL_BATCH_LATENCY_IDLE_US
        )
        return when {
            stayActive -> EVAL_TICK_INTERACTIVE_MS
            // flush した加速度はすぐ届くので、従来どおりの間隔で取り込み直す
            awaitingAccelFlush -> EvaluationSchedule.MOTION_STEP_MS
            else -> EvaluationSchedule.idleDelayMs(
                SystemClock.elapsedRealtime(),
                reading?.measuredAtElapsedMs,
                lastUrgentPushMs + SYNC_HEARTBEAT_SCREEN_OFF_INTERVAL_MS - System.currentTimeMillis()
            )
        }
    }

    private suspend fun pushLiveStateIfNeeded(
        snapshot: BiometricSnapshot,
        evaluation: CalmEvaluation,
        forceUrgent: Boolean,
        now: Long
    ) {
        val pause = repository.uiState.value.monitoringPause
        val stateChanged = lastSyncedState != evaluation.state ||
            lastSyncedPetHeartRateColor != evaluation.petHeartRateColor ||
            ((evaluation.state == OmamoriState.ELEVATED_AT_REST || evaluation.state == OmamoriState.BREATHING) &&
                lastSyncedBaselineBpm != snapshot.restingBaselineBpm) ||
            lastSyncedMotion != snapshot.motionState ||
            lastSyncedOnBody != snapshot.isWatchOnBody ||
            lastSyncedPause != pause
        // 動きの強さだけの変化は急がずに送る（通知や接続の判断には使わない）
        val activityChanged = lastSyncedActivity != snapshot.activityLevel
        val bpmDelta = abs((snapshot.currentHeartRateBpm ?: -1) - (lastSyncedBpm ?: -1))
        val elapsed = now - lastSyncPushMs
        val minBpmInterval = if (isScreenInteractive) SYNC_MIN_BPM_DELTA_INTERACTIVE_MS else SYNC_MIN_BPM_DELTA_SCREEN_OFF_MS
        val minBpmDelta = if (isScreenInteractive) SYNC_BPM_DELTA_INTERACTIVE else SYNC_BPM_DELTA_SCREEN_OFF
        val significantBpmChange = bpmDelta >= minBpmDelta && elapsed >= minBpmInterval
        val heartbeatInterval = if (isScreenInteractive) SYNC_HEARTBEAT_INTERVAL_MS else SYNC_HEARTBEAT_SCREEN_OFF_INTERVAL_MS
        val heartbeatDue = snapshot.isWatchOnBody && now - lastUrgentPushMs >= heartbeatInterval

        if (forceUrgent || stateChanged || activityChanged || significantBpmChange || heartbeatDue) {
            val urgent = forceUrgent || stateChanged || heartbeatDue
            val sent = syncClient.pushLiveState(
                payload = snapshot.toWatchLivePayload(
                    state = evaluation.state,
                    calmScore = evaluation.calmScore,
                    publishedAtEpochMs = now,
                    petHeartRateColor = evaluation.petHeartRateColor,
                    monitoringPause = pause
                ),
                urgent = urgent
            )
            if (sent) {
                lastSyncPushMs = now
                if (urgent) lastUrgentPushMs = now
                lastSyncedState = evaluation.state
                lastSyncedPetHeartRateColor = evaluation.petHeartRateColor
                lastSyncedBaselineBpm = snapshot.restingBaselineBpm
                lastSyncedMotion = snapshot.motionState
                lastSyncedActivity = snapshot.activityLevel
                lastSyncedOnBody = snapshot.isWatchOnBody
                lastSyncedPause = pause
                lastSyncedBpm = snapshot.currentHeartRateBpm
            }
        }
    }

    private fun startOneMinuteCalibration() {
        calibrationJob?.cancel()
        calibrationJob = lifecycleScope.launch(Dispatchers.Default) {
            val samples = mutableListOf<Int>()
            var result = CalibrationResult.NONE
            try {
                for (remaining in 60 downTo 1) {
                    repository.setCalibrationProgress(active = true, remainingSeconds = remaining)
                    val elapsed = SystemClock.elapsedRealtime()
                    val variance = computeAccelVariance(elapsed)
                    if (isWatchOnBody && variance != null && variance <= 0.35) {
                        heartRates.takeForLearning(elapsed)?.bpm?.takeIf { it in 38..140 }?.let(samples::add)
                    }
                    delay(1_000L)
                }
                result = when {
                    samples.size < RestingBaselineLearner.MIN_LEARNED_SAMPLES -> CalibrationResult.NO_SIGNAL
                    repository.recordCalibration(samples) -> CalibrationResult.SUCCESS
                    else -> CalibrationResult.SAVE_FAILED
                }
            } finally {
                repository.setCalibrationProgress(active = false, remainingSeconds = 0, result = result, sampleCount = samples.size)
                repository.forceRefreshComplicationsAndTile()
            }
        }
    }

    override fun onDestroy() {
        calibrationJob?.cancel()
        foregroundStarted = false
        if (screenReceiverRegistered) {
            runCatching { unregisterReceiver(screenStateReceiver) }
            screenReceiverRegistered = false
        }
        unregisterSensors()
        sensorThread?.quitSafely()
        sensorThread = null
        sensorHandler = null
        if (::repository.isInitialized) {
            (application as? OmamoriWearApplication)?.applicationScope?.launch {
                repository.flushLearnedSamples()
            }
        }
        super.onDestroy()
    }
}
