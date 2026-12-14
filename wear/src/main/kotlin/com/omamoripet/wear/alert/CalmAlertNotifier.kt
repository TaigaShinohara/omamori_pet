package com.omamoripet.wear.alert

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.omamoripet.wear.MainActivity
import com.omamoripet.wear.OmamoriWearApplication
import com.omamoripet.wear.R
import kotlinx.coroutines.launch

object CalmAlertNotifier {
    const val CHANNEL_MONITOR = "omamori_monitor"
    const val CHANNEL_ALERT = "omamori_calm_alert"
    const val NOTIF_ID_MONITOR = 1001
    const val NOTIF_ID_ALERT = 1002

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val monitorChannel = NotificationChannel(
            CHANNEL_MONITOR,
            context.getString(R.string.notif_monitor_channel),
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            setShowBadge(false)
        }
        val alertChannel = NotificationChannel(
            CHANNEL_ALERT,
            context.getString(R.string.notif_alert_channel),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            enableVibration(false) // 驚かせない専用ソフト振動を自前制御する
        }
        manager.createNotificationChannel(monitorChannel)
        manager.createNotificationChannel(alertChannel)
    }

    // NEW_TASK は通知の PendingIntent からの起動に必須。Manifest の taskAffinity="" と launchMode=singleTop で Recents の重複は防いでいる。
    @SuppressLint("WearRecents")
    fun notifyGentleElevation(context: Context, currentBpm: Int, deltaBpm: Int): Boolean {
        ensureChannels(context)

        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            // 通知権限がないまま振動だけ鳴ると利用者が理由不明で不安になるため、振動も抑止する
            return false
        }
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        if (!manager.areNotificationsEnabled() ||
            manager.getNotificationChannel(CHANNEL_ALERT)?.importance == NotificationManager.IMPORTANCE_NONE
        ) return false

        val breatheIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN_BREATHING, true)
            putExtra(MainActivity.EXTRA_TRIGGERED_BY_ALERT, true)
        }
        val breathePending = PendingIntent.getActivity(
            context,
            201,
            breatheIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, AlertActionReceiver::class.java).apply {
            action = AlertActionReceiver.ACTION_SNOOZE_1H
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            202,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ALERT)
            .setSmallIcon(R.drawable.pet_elevated_mono)
            .setContentTitle(context.getString(R.string.notif_alert_title))
            .setContentText(context.getString(R.string.notif_alert_body, currentBpm, deltaBpm))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(breathePending)
            .setAutoCancel(true)
            .addAction(
                R.drawable.ic_spa_rounded,
                context.getString(R.string.action_breathe_1m),
                breathePending
            )
            .addAction(
                R.drawable.ic_notifications_paused_rounded,
                context.getString(R.string.action_snooze_1h),
                snoozePending
            )
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_ALERT, notification)
        } catch (_: SecurityException) {
            return false
        }
        vibrateSoftTwoBeats(context)
        return true
    }

    /**
     * 不安な時に驚かせないよう、緩やかな 60bpm テンポで 2 回だけ控えめに振動する。
     */
    private fun vibrateSoftTwoBeats(context: Context) {
        val vibrator = context.getSystemService(Vibrator::class.java) ?: return
        if (!vibrator.hasVibrator()) return
        val timings = longArrayOf(0L, 140L, 860L, 180L)
        val amplitudes = intArrayOf(0, 75, 0, 95)
        vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
    }
}

class AlertActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_SNOOZE_1H = "com.omamoripet.wear.ACTION_SNOOZE_1H"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_SNOOZE_1H) {
            val app = context.applicationContext as? OmamoriWearApplication ?: return
            NotificationManagerCompat.from(context).cancel(CalmAlertNotifier.NOTIF_ID_ALERT)
            val pendingResult = goAsync()
            app.applicationScope.launch {
                try {
                    app.repository.snoozeAlertsForMinutesAndAwait(60)
                    val snap = app.repository.uiState.value.snapshot
                    if (!snap.isSimulated) {
                        app.syncClient.sendCalmEvent(
                            com.omamoripet.shared.model.CalmEventRecord(
                                id = java.util.UUID.randomUUID().toString(),
                                timestampEpochMs = System.currentTimeMillis(),
                                peakBpm = snap.currentHeartRateBpm ?: snap.restingBaselineBpm,
                                restingBaselineBpm = snap.restingBaselineBpm,
                                sustainedSeconds = snap.sustainedElevationSeconds,
                                actionTaken = com.omamoripet.shared.model.CalmEventAction.SNOOZED
                            )
                        )
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
