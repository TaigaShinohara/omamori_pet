package com.omamoripet.mobile.ui

import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import com.omamoripet.mobile.ui.components.LivePaperScene
import com.omamoripet.mobile.ui.components.LocalPaperScene
import com.omamoripet.mobile.ui.components.PaperScene
import com.omamoripet.mobile.ui.components.Season
import com.omamoripet.mobile.ui.components.Sky
import com.omamoripet.mobile.ui.components.paperTilt
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.SensorEventBuilder
import org.robolectric.shadows.ShadowSensor
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PaperLifecycleTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun refreshesOnClockChangeAndResume() {
        var now = LocalDateTime.of(2028, 2, 29, 23, 59)
        var shown: PaperScene? = null
        compose.setContent {
            LivePaperScene(now = { now }) {
                shown = LocalPaperScene.current
            }
        }
        fun expect(season: Season, sky: Sky) {
            compose.runOnIdle { assertEquals(PaperScene(sky, season), shown) }
        }
        expect(Season.WINTER, Sky.MIDNIGHT)
        now = now.plusMinutes(1)
        compose.activity.sendBroadcast(Intent(Intent.ACTION_DATE_CHANGED))
        expect(Season.SPRING, Sky.MIDNIGHT)
        now = now.withHour(6)
        compose.activity.sendBroadcast(Intent(Intent.ACTION_TIME_TICK))
        expect(Season.SPRING, Sky.MORNING)
        now = now.withHour(20)
        compose.activity.sendBroadcast(Intent(Intent.ACTION_TIMEZONE_CHANGED))
        expect(Season.SPRING, Sky.NIGHT)
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        now = now.withMonth(8).withHour(12)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        expect(Season.SUMMER, Sky.DAY)
    }

    @Test fun tiltIsRelativeBoundedAndReleased() {
        val gravity = ShadowSensor.newInstance(Sensor.TYPE_GRAVITY)
        val service = compose.activity.getSystemService(SensorManager::class.java)!!
        val manager = shadowOf(service)
        manager.addSensor(gravity)
        assertEquals(gravity, service.getDefaultSensor(Sensor.TYPE_GRAVITY))
        val tap = mutableIntStateOf(0)
        val enabled = mutableStateOf(true)
        lateinit var tilt: State<Float>
        compose.mainClock.autoAdvance = false
        compose.setContent {
            tilt = paperTilt(tap.intValue, enabled.value)
            androidx.compose.material3.Text(tilt.value.toString())
        }
        fun advance(ms: Long = 100) {
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
            compose.mainClock.advanceTimeBy(ms)
            compose.waitForIdle()
        }
        fun listeners() = manager.listeners.count { manager.hasListener(it, gravity) }
        fun send(x: Float) {
            compose.runOnUiThread {
                manager.sendSensorEventToListeners(
                    SensorEventBuilder.newBuilder().setSensor(gravity).setValues(floatArrayOf(x, 0f, 9f)).build(), gravity
                )
            }
            advance(300)
        }
        advance()
        assertEquals(0, listeners())
        compose.runOnIdle { tap.intValue++ }
        advance()
        assertEquals(1, listeners())
        send(2f)
        assertEquals(0f, tilt.value, 0.01f)
        send(9f)
        assertEquals(1f, tilt.value, 0.01f)
        send(-9f)
        assertEquals(-1f, tilt.value, 0.01f)
        repeat(4) {
            compose.runOnIdle { tap.intValue++ }
            advance()
        }
        assertEquals(1, listeners())
        advance(4_500)
        assertEquals(1, listeners())
        advance(900)
        assertEquals(0, listeners())
        assertEquals(0f, tilt.value, 0.01f)
        compose.runOnIdle { tap.intValue++ }
        advance()
        compose.runOnIdle { enabled.value = false }
        advance()
        assertEquals(0, listeners())
        compose.runOnIdle { tap.intValue++ }
        advance()
        compose.runOnIdle { enabled.value = true }
        advance()
        assertEquals(0, listeners())
    }
}
