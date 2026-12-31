package com.omamoripet.mobile.data

import com.omamoripet.shared.model.OmamoriState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** 時計の起動確認は画面の再生成をまたぐ。結果を待つ画面の寿命とは分ける。 */
internal class WatchBreathingRequest(
    private val scope: CoroutineScope,
    private val state: StateFlow<MobileUiState>,
    private val send: suspend () -> Boolean
) {
    private val pending = MutableStateFlow(false)
    val sending = pending.asStateFlow()

    fun start(): Deferred<Boolean>? {
        if (state.value.omamoriState == OmamoriState.BREATHING || !pending.compareAndSet(false, true)) return null
        return scope.async {
            if (!send()) return@async false
            // 起動の応答と状態の同期は別経路。同期が遅れても成功を失敗に変えない。
            withTimeoutOrNull(2_000L) {
                state.first { !it.isSimulated && it.omamoriState == OmamoriState.BREATHING }
            }
            true
        }.also { it.invokeOnCompletion { pending.value = false } }
    }
}
