package com.omamoripet.mobile.data

import com.omamoripet.shared.model.OmamoriState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchBreathingRequestTest {
    @Test
    fun losingTheScreenDoesNotReleaseTheRequestBeforeLiveState() = runBlocking {
        val state = MutableStateFlow(MobileUiState())
        val response = CompletableDeferred<Boolean>()
        var sends = 0
        val request = WatchBreathingRequest(this, state) {
            sends++
            response.await()
        }
        val first = checkNotNull(request.start())
        assertNull(request.start())
        val screen = launch { first.await() }
        yield()
        screen.cancel()
        response.complete(true)
        yield()
        assertTrue(request.sending.value)
        assertNull(request.start())
        state.value = state.value.copy(omamoriState = OmamoriState.BREATHING)
        assertTrue(first.await())
        assertFalse(request.sending.value)
        assertNull(request.start())
        assertEquals(1, sends)
    }

    @Test
    fun failureAllowsImmediateRetryAndLateLiveStateDoesNotTurnSuccessIntoFailure() = runBlocking {
        var attempts = 0
        val request = WatchBreathingRequest(this, MutableStateFlow(MobileUiState())) { ++attempts > 1 }
        assertFalse(checkNotNull(request.start()).await())
        assertFalse(request.sending.value)
        assertTrue(checkNotNull(request.start()).await())
        assertFalse(request.sending.value)
        assertEquals(2, attempts)
    }
}
