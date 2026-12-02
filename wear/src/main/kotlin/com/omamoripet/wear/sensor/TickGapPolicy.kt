package com.omamoripet.wear.sensor

internal data class TickGapDecision(
    val resetStillness: Boolean,
    val resetElevation: Boolean,
    val isDozeDelayedTick: Boolean
)

/**
 * Decides whether a gap between evaluation ticks is normal Wear OS Doze/CPU-suspend jitter
 * or a genuinely stale unobserved period requiring tracker resets.
 */
internal object TickGapPolicy {
    const val DOZE_DELAY_THRESHOLD_MS = 30_000L
    const val MAX_ELEVATION_GAP_MS = 180_000L
    const val MAX_STILLNESS_GAP_MS = 300_000L

    fun evaluate(lastEvaluationElapsedMs: Long, nowElapsedMs: Long): TickGapDecision {
        if (lastEvaluationElapsedMs <= 0L) {
            return TickGapDecision(
                resetStillness = false,
                resetElevation = false,
                isDozeDelayedTick = false
            )
        }
        val gapMs = nowElapsedMs - lastEvaluationElapsedMs
        if (gapMs < 0L) {
            return TickGapDecision(
                resetStillness = true,
                resetElevation = true,
                isDozeDelayedTick = false
            )
        }
        val resetStillness = gapMs > MAX_STILLNESS_GAP_MS
        val resetElevation = gapMs > MAX_ELEVATION_GAP_MS
        val isDozeDelayedTick = gapMs in (DOZE_DELAY_THRESHOLD_MS + 1L)..MAX_STILLNESS_GAP_MS
        return TickGapDecision(
            resetStillness = resetStillness,
            resetElevation = resetElevation,
            isDozeDelayedTick = isDozeDelayedTick
        )
    }
}
