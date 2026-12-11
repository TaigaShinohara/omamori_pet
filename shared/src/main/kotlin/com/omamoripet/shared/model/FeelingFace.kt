package com.omamoripet.shared.model

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.Serializable

private const val FACE_DURATION_MS = 3 * 60_000L

/**
 * 本人が選ぶいまの気持ち。保存・同期は名前で行うため、追加は末尾でなくてもよいが名前は変えない。
 * [GOOD] は 2026-12-11 に追加（良い日も残せるようにし、記録を「悪いときだけの記録」にしない）。
 */
@Serializable
enum class Feeling {
    GOOD,
    ANXIOUS,
    LOW,
    IRRITATED
}

@Serializable
data class FeelingFace(val feeling: Feeling, val recordedAtEpochMs: Long) {
    fun remainingMs(nowEpochMs: Long, futureToleranceMs: Long = 0L): Long {
        val ageMs = nowEpochMs - recordedAtEpochMs
        return if (ageMs in -futureToleranceMs until FACE_DURATION_MS) {
            FACE_DURATION_MS - ageMs.coerceAtLeast(0L)
        } else {
            0L
        }
    }
}

/** Collecting again after resume recomputes the remaining time from the original recording. */
fun FeelingFace?.visibleForRemainingTime(futureToleranceMs: Long = 0L): Flow<FeelingFace?> = flow {
    val face = this@visibleForRemainingTime
    val remaining = face?.remainingMs(System.currentTimeMillis(), futureToleranceMs) ?: 0L
    emit(face.takeIf { remaining > 0 })
    if (remaining > 0) {
        delay(remaining)
        emit(null)
    }
}
