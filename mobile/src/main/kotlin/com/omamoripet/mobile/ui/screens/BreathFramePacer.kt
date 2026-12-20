package com.omamoripet.mobile.ui.screens

/** Only pace the animated pose. Cues and completion always use elapsed real time. */
internal class BreathFramePacer {
    private var cycle = 0
    private var previous = -1L
    private var lastDraw = -1L
    private var intervals = 0
    private var late = 0
    private var limited = false

    fun shouldDraw(frameNs: Long, currentCycle: Int, phaseChanged: Boolean): Boolean {
        if (cycle != currentCycle) {
            cycle = currentCycle
            limited = false
            intervals = 0
            late = 0
        }
        // Don't count a pause during the hold or a resumed screen as rendering load.
        val gap = frameNs - previous
        if (!phaseChanged && previous >= 0 && !limited && gap in 1L..200_000_000L) {
            if (gap > 25_000_000L) late++
            if (++intervals == 24) {
                limited = late >= 4
                intervals = 0
                late = 0
            }
        }
        previous = frameNs
        // Allow a little vsync jitter at 30 Hz. Retry full speed on the next inhale.
        if (!phaseChanged && limited && frameNs - lastDraw < 32_000_000L) return false
        lastDraw = frameNs
        return true
    }
}
