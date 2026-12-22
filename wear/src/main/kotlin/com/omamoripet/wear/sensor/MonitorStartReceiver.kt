package com.omamoripet.wear.sensor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * ウォッチの起動時とアプリの更新時に計測を始める。アプリを開くまで文字盤が待機中のままになるのを防ぐ。
 * 画面を開いていない間の計測には、バックグラウンドの心拍の許可が要る。
 */
class MonitorStartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        if (BiometricMonitorService.hasBackgroundHeartRatePermission(context)) {
            BiometricMonitorService.start(context)
        }
    }
}
