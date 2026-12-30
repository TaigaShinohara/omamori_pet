package com.omamoripet.mobile.data

import com.omamoripet.shared.model.BreathingSessionRecord
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 画面を離れても保存する。失敗した回だけ、同じセッション ID で再試行できる。 */
internal class LocalBreathingWriter(
    private val scope: CoroutineScope,
    private val save: suspend (BreathingSessionRecord) -> Unit
) {
    enum class Status { NOTIFY, DEFERRED, RETRYING }
    // 同じ記録でも試行ごとにインスタンスを替え、古いボタンの操作を無効にする。
    class Failure(val record: BreathingSessionRecord, val status: Status = Status.NOTIFY)

    private val pending = MutableStateFlow<List<Failure>>(emptyList())
    val failures = pending.asStateFlow()

    fun submit(record: BreathingSessionRecord) {
        scope.launch {
            try {
                save(record)
            } catch (_: IOException) {
                pending.update { it + Failure(record) }
            }
        }
    }

    fun resolve(failure: Failure, retry: Boolean) {
        if (failure.status == Status.RETRYING) return
        val next = Failure(failure.record, if (retry) Status.RETRYING else Status.DEFERRED)
        if (!replace(failure, next) || !retry) return
        scope.launch {
            try {
                save(next.record)
                pending.update { it - next }
            } catch (_: IOException) {
                replace(next, Failure(next.record))
            }
        }
    }

    private fun replace(old: Failure, new: Failure): Boolean {
        while (true) {
            val current = pending.value
            if (old !in current) return false
            if (pending.compareAndSet(current, current.map { if (it === old) new else it })) return true
        }
    }
}
