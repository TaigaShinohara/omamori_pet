package com.omamoripet.mobile.sync

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Watch 接続確認（`MobileRepository.refreshWatchConnection`）を呼ぶ契機をまとめる。
 *
 * 呼ぶのは次の 3 つだけ（従来は 15 秒ごとのポーリング）。
 * 1. 呼び出し時（画面が STARTED になった直後）に 1 回。
 * 2. [changes]（Data Layer の Capability 変化＝時計の接続・切断）が流れたとき。
 * 3. 保険として [safetyIntervalMs] ごと。時計からの最後の受信が [com.omamoripet.shared.domain.MeasurementFreshness.WATCH_STATE_MAX_AGE_MS]
 *    （240 秒）を過ぎると「未接続」に落とす判定が時間経過だけで変わるため、イベントが来なくても定期確認は残す。
 *    Data Layer の受信そのものは `PhoneWearSyncListenerService` が即時に状態へ反映するので、ここでは待たない。
 *
 * 呼び出し側は repeatOnLifecycle(STARTED) の中で呼ぶ（画面が見えている間だけ動く）。
 */
suspend fun runWatchConnectionRefresh(
    changes: Flow<Unit>,
    safetyIntervalMs: Long = WATCH_CONNECTION_SAFETY_INTERVAL_MS,
    wait: suspend (Long) -> Unit = { delay(it) },
    refresh: suspend () -> Unit
) = coroutineScope {
    // 通知側と保険側が同時に走ると、遅い確認が新しい結果を上書きしうるため 1 本に直列化する。
    val mutex = Mutex()
    val serialized: suspend () -> Unit = { mutex.withLock { refresh() } }
    launch { changes.collect { serialized() } }
    pollLoop(safetyIntervalMs, wait, serialized)
}

private suspend fun CoroutineScope.pollLoop(
    intervalMs: Long,
    wait: suspend (Long) -> Unit,
    refresh: suspend () -> Unit
) {
    while (isActive) {
        refresh()
        wait(intervalMs)
    }
}

/** 鮮度の上限（240 秒）より十分短く、従来の 15 秒の 6 倍。 */
const val WATCH_CONNECTION_SAFETY_INTERVAL_MS: Long = 90_000L
