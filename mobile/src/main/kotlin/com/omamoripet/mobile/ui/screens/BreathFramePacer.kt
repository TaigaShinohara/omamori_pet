package com.omamoripet.mobile.ui.screens

private const val SMOOTH_NS = 25_000_000L

/** Only pace the animated pose. Cues and completion always use elapsed real time. */
internal class BreathFramePacer {
    private var cycle = 0
    private var previous = -1L
    private var lastDraw = -1L
    private var intervals = 0
    private var late = 0
    private var limited = false
    private var smoothNs = 0L

    fun shouldDraw(frameNs: Long, currentCycle: Int, phaseChanged: Boolean): Boolean {
        if (cycle != currentCycle) {
            cycle = currentCycle
            limited = false
            smoothNs = 0L
            intervals = 0
            late = 0
        }
        // Don't count a pause during the hold or a resumed screen as rendering load.
        val gap = frameNs - previous
        if (limited) {
            // Observe every callback, including skipped poses. A hold cannot prove recovery.
            smoothNs = if (!phaseChanged && gap in 1L..SMOOTH_NS) smoothNs + gap else 0L
            if (smoothNs >= 750_000_000L) {
                limited = false
                smoothNs = 0L
            }
        } else if (!phaseChanged && previous >= 0 && gap in 1L..200_000_000L) {
            if (gap > SMOOTH_NS) late++
            if (++intervals == 24) {
                limited = late >= 4
                intervals = 0
                late = 0
            }
        }
        previous = frameNs
        // Accept two slightly early 60 Hz ticks instead of waiting a third (~50 ms).
        // At 90/120 Hz the usual cadence is still every third/fourth tick.
        // A single late callback already reduced the rate. Skipping it again
        // turns e.g. 27 + 27 ms into a visible 54 ms gap. Test the callback
        // gap separately so three normal 120 Hz ticks still don't trigger a draw.
        if (!phaseChanged && limited && gap <= SMOOTH_NS && frameNs - lastDraw < 29_000_000L) {
            return false
        }
        lastDraw = frameNs
        return true
    }
}
