package com.omamoripet.mobile.sync

import com.omamoripet.shared.domain.MeasurementFreshness
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchConnectionRefresherTest {
    /** 仮想時計で [totalMs] だけ画面表示中だったときの refresh 回数（通知なし）。 */
    private fun countOver(totalMs: Long, intervalMs: Long): Int = runBlocking {
        var elapsed = 0L
        var calls = 0
        try {
            runWatchConnectionRefresh(
                changes = emptyFlow(),
                safetyIntervalMs = intervalMs,
                wait = { ms ->
                    elapsed += ms
                    if (elapsed > totalMs) throw CancellationException("stop")
                }
            ) { calls++ }
        } catch (_: CancellationException) {
        }
        calls
    }

    @Test
    fun noEvents_refreshesOnStartThenOncePerSafetyInterval() {
        // 開始時 1 回＋90 秒ごと。10 分で 7 回（15 秒ポーリングなら 41 回）。
        assertEquals(7, countOver(600_000L, WATCH_CONNECTION_SAFETY_INTERVAL_MS))
    }

    @Test
    fun safetyInterval_staysWellUnderFreshnessLimit() {
        assertTrue(WATCH_CONNECTION_SAFETY_INTERVAL_MS < MeasurementFreshness.WATCH_STATE_MAX_AGE_MS / 2)
    }

    @Test
    fun capabilityChanges_refreshImmediately_withoutWaitingForSafetyInterval() = runBlocking {
        val changes = Channel<Unit>(Channel.UNLIMITED).also { it.trySend(Unit); it.trySend(Unit) }
        val calls = AtomicInteger()
        val gate = CompletableDeferred<Unit>()
        val job = launch {
            runWatchConnectionRefresh(changes.receiveAsFlow(), wait = { awaitCancellation() }) {
                if (calls.incrementAndGet() >= 3) gate.complete(Unit)
            }
        }
        withTimeout(5_000) { gate.await() } // 開始時 1 回＋通知 2 回
        job.cancel()
        job.join()
        assertEquals(3, calls.get())
    }

    @Test
    fun refreshesNeverOverlap() = runBlocking {
        val changes = Channel<Unit>(Channel.UNLIMITED).also { repeat(3) { _ -> it.trySend(Unit) } }
        val running = AtomicInteger()
        var maxRunning = 0
        val calls = AtomicInteger()
        val gate = CompletableDeferred<Unit>()
        val job = launch {
            runWatchConnectionRefresh(changes.receiveAsFlow(), wait = { awaitCancellation() }) {
                maxRunning = maxOf(maxRunning, running.incrementAndGet())
                delay(20)
                running.decrementAndGet()
                if (calls.incrementAndGet() >= 4) gate.complete(Unit)
            }
        }
        withTimeout(5_000) { gate.await() }
        job.cancel()
        job.join()
        assertEquals(1, maxRunning)
    }
}
