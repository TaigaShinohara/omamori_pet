package com.omamoripet.mobile.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import java.time.LocalDateTime

internal enum class Sky { DAWN, MORNING, DAY, DUSK, NIGHT, MIDNIGHT }
internal enum class Season { SPRING, SUMMER, AUTUMN, WINTER }
internal data class PaperScene(val sky: Sky, val season: Season)

internal fun sceneAt(time: LocalDateTime) = PaperScene(
    when (time.hour) {
        in 4..5 -> Sky.DAWN
        in 6..10 -> Sky.MORNING
        in 11..15 -> Sky.DAY
        in 16..17 -> Sky.DUSK
        in 18..22 -> Sky.NIGHT
        else -> Sky.MIDNIGHT
    },
    when (time.monthValue) {
        in 3..5 -> Season.SPRING
        in 6..8 -> Season.SUMMER
        in 9..11 -> Season.AUTUMN
        else -> Season.WINTER
    }
)

// Static previews can supply an explicit scene. Only the live activity reads the clock.
internal val LocalPaperScene = compositionLocalOf<PaperScene?> { null }

@Composable
internal fun LivePaperScene(
    now: () -> LocalDateTime = { LocalDateTime.now() },
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    var scene by remember { mutableStateOf(sceneAt(now())) }
    LifecycleResumeEffect(context) {
        fun refresh() { scene = sceneAt(now()) }
        val clock = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = refresh()
        }
        context.registerReceiver(clock, IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
        })
        refresh()
        onPauseOrDispose { context.unregisterReceiver(clock) }
    }
    CompositionLocalProvider(LocalPaperScene provides scene, content = content)
}

// A short, relative tilt after a tap. Never register while idle or replay on resume.
@Composable
internal fun paperTilt(tap: Int, enabled: Boolean): State<Float> {
    val context = LocalContext.current
    val view = LocalView.current
    var active by remember { mutableStateOf(false) }
    var target by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(tap) {
        active = enabled && tap > 0
        if (active) {
            delay(5_000)
            active = false
        }
    }
    if (active && enabled) {
        LifecycleResumeEffect(context) {
            val manager = context.getSystemService(SensorManager::class.java)
            val sensor = manager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            var origin: Float? = null
            val listener = object : SensorEventListener {
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                override fun onSensorChanged(event: SensorEvent) {
                    val x = when (view.display?.rotation) {
                        Surface.ROTATION_90 -> event.values[1]
                        Surface.ROTATION_180 -> -event.values[0]
                        Surface.ROTATION_270 -> -event.values[1]
                        else -> event.values[0]
                    }
                    val start = origin ?: x.also { origin = it }
                    target = ((x - start) / 3f).coerceIn(-1f, 1f)
                }
            }
            if (sensor != null) manager.registerListener(listener, sensor, 100_000)
            onPauseOrDispose {
                manager?.unregisterListener(listener)
                target = 0f
                active = false
            }
        }
    }
    return animateFloatAsState(target, tween(180), label = "paperTilt")
}
