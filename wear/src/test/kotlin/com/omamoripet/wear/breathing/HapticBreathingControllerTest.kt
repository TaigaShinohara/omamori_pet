package com.omamoripet.wear.breathing

import android.app.Application
import android.os.Looper
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class HapticBreathingControllerTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val active = mutableListOf<Boolean>()
    private val saveAllowed = CompletableDeferred<Unit>()
    private val recorded = mutableListOf<String>()
    private val controller by lazy {
        HapticBreathingController(
            context = RuntimeEnvironment.getApplication(),
            scope = scope,
            readCurrentBpm = { 62 },
            isSimulatedMode = { false },
            isHapticsEnabled = { false },
            onActiveChanged = { active.add(it) },
            onSessionCompleted = { record ->
                scope.launch {
                    saveAllowed.await()
                    recorded.add(record.id)
                }
            }
        )
    }

    @After
    fun close() = scope.cancel()

    @Test
    fun repeatRequestsDoNotRestartTheClockOrCancelSaving() {
        val clock = shadowOf(Looper.getMainLooper())
        controller.start(false, 1)
        controller.start(true, 1)
        clock.idleFor(7, TimeUnit.SECONDS)
        assertEquals(BreathPhase.EXHALE, controller.state.value.phase)
        controller.start(true, 1)
        assertEquals(BreathPhase.EXHALE, controller.state.value.phase)
        assertEquals(listOf(true), active)
        clock.idleFor(5, TimeUnit.SECONDS)
        val record = checkNotNull(controller.state.value.completedRecord)
        assertFalse(record.triggeredByAlert)
        assertEquals(listOf(true, false), active)
        controller.start(false, 1)
        assertTrue(controller.state.value.isRunning)
        controller.stop()
        saveAllowed.complete(Unit)
        clock.idleFor(13, TimeUnit.SECONDS)
        assertEquals(listOf(record.id), recorded)
        assertEquals(listOf(true, false, true, false), active)
        assertFalse(controller.state.value.isRunning)
    }
}
