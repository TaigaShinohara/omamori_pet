package com.omamoripet.mobile.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.omamoripet.shared.model.Feeling
import com.omamoripet.shared.model.FEELING_MINUTE_COUNT
import com.omamoripet.shared.model.FeelingContext
import com.omamoripet.shared.model.FeelingMinute
import com.omamoripet.shared.sync.OmamoriJson
import java.io.File
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FeelingHistoryStoreTest {
    @get:Rule val temporaryFolder = TemporaryFolder()
    private val job = SupervisorJob()
    private val dataStore by lazy {
        PreferenceDataStoreFactory.create(scope = CoroutineScope(job + Dispatchers.IO)) {
            File(temporaryFolder.root, "feelings.preferences_pb")
        }
    }

    @After fun closeStore() = runBlocking { job.cancelAndJoin() }

    @Test
    fun deletingARecordRemovesAllObservationsAndLateArrivalsCannotRestoreIt() = runBlocking {
        val store = FeelingHistoryStore(dataStore)
        val first = FeelingRecord("one", Feeling.ANXIOUS, 1_000L, health = FeelingHealth(periodDay = 3))
        val other = FeelingRecord("two", Feeling.LOW, 2_000L)
        store.record(first)
        store.record(other)
        store.delete(first.id)
        store.updateHealth(first.id, FeelingHealth(periodDay = 4))
        assertEquals(listOf(other), FeelingHistoryStore(dataStore).records.first())
    }

    @Test
    fun `records are durably saved in time order without losing concurrent entries`() = runBlocking {
        val store = FeelingHistoryStore(dataStore)
        assertEquals(emptyList<FeelingRecord>(), store.records.first())
        val entries = Feeling.entries.mapIndexed { index, feeling ->
            FeelingRecord("$index", feeling, 1000L + index)
        }
        entries.map { entry -> launch(Dispatchers.Default) { store.record(entry) } }.forEach { it.join() }
        store.record(entries.last())
        assertEquals(entries.reversed(), FeelingHistoryStore(dataStore).records.first())
    }

    @Test
    fun `existing records still decode when the feeling type is shared with Wear OS`() {
        val old = """{"id":"one","feeling":"ANXIOUS","recordedAtEpochMs":1000}"""
        val entry = FeelingRecord("one", Feeling.ANXIOUS, 1_000L)
        assertEquals(entry, OmamoriJson.decodeOrNull<FeelingRecord>(old))
        assertEquals(old, OmamoriJson.encode(entry))
    }

    @Test
    fun `watch data attaches only to its matching record and can be removed separately`() = runBlocking {
        val store = FeelingHistoryStore(dataStore)
        val first = FeelingRecord("one", Feeling.ANXIOUS, 1_000L)
        val second = FeelingRecord("two", Feeling.LOW, 2_000L)
        val context = FeelingContext(
            first.recordedAtEpochMs, null, null,
            List(FEELING_MINUTE_COUNT) { index ->
                if (index == 0) FeelingMinute(medianBpm = 78, sampleCount = 2) else FeelingMinute()
            }
        )
        store.record(first)
        store.record(second)
        // A record that was undone or deleted on the phone is not brought back.
        store.attachContext(context.copy(recordedAtEpochMs = 3_000L))
        assertEquals(listOf(second, first), store.records.first())

        store.attachContext(context)
        store.attachContext(context)
        assertEquals(listOf(second, first.copy(context = context)), FeelingHistoryStore(dataStore).records.first())

        store.removeContext(first.id)
        assertEquals(listOf(second, first), store.records.first())
    }

    @Test
    fun `late health and pressure observations merge into the right record independently`() = runBlocking {
        val store = FeelingHistoryStore(dataStore)
        val older = FeelingRecord("older", Feeling.LOW, 1_000)
        val newer = FeelingRecord("newer", Feeling.ANXIOUS, 2_000, recordedZoneId = "Asia/Tokyo")
        store.record(older)
        store.record(newer)
        val sleep = FeelingSleep(FeelingComparison(360, 420, 8), 1_500)
        val pulse = FeelingComparison(74, 69, 4, 8)
        val pressure = FeelingPressure(1008.1, 2_001)
        store.updateHealth(newer.id, FeelingHealth(sleep = sleep))
        val pressureUpdate = launch { store.updatePressure(newer.id, pressure) }
        val pulseUpdate = launch { store.updateHealth(newer.id, FeelingHealth(heart5 = pulse)) }
        pressureUpdate.join()
        pulseUpdate.join()
        val updated = newer.copy(health = FeelingHealth(sleep = sleep, heart5 = pulse), pressure = pressure)
        assertEquals(listOf(updated, older), FeelingHistoryStore(dataStore).records.first())
    }

    @Test
    fun `waiting applies only to missing permitted five minute observations within the refresh window`() {
        val now = Instant.parse("2026-11-22T03:30:00Z")
        val record = FeelingRecord("one", Feeling.ANXIOUS, now.minusSeconds(60).toEpochMilli())
        val steps = FeelingComparison(0, 35, 6)
        val stepsArrived = record.copy(health = FeelingHealth(steps5 = steps))
        val permissions = MobileUiState(hasFeelingStepsPermission = true, hasFeelingHeartPermission = true)

        assertEquals(PendingFeelingActivity(), MobileUiState().pendingFeelingActivity(record, now))
        assertEquals(PendingFeelingActivity(steps = true, heart = true), permissions.pendingFeelingActivity(record, now))
        assertEquals(PendingFeelingActivity(heart = true), permissions.pendingFeelingActivity(stepsArrived, now))
        assertEquals(PendingFeelingActivity(), permissions.copy(hasFeelingHeartPermission = false)
            .pendingFeelingActivity(stepsArrived, now))
        assertEquals(PendingFeelingActivity(), permissions.pendingFeelingActivity(record, now.plus(14, ChronoUnit.DAYS)))
    }

    @Test
    fun `records are capped at MAX_RECORDS keeping the newest entries`() = runBlocking {
        val store = FeelingHistoryStore(dataStore)
        val total = FeelingHistoryStore.MAX_RECORDS + 5
        for (index in 1..total) {
            store.record(FeelingRecord("rec-$index", Feeling.ANXIOUS, index * 1_000L))
        }
        val saved = FeelingHistoryStore(dataStore).records.first()
        assertEquals(FeelingHistoryStore.MAX_RECORDS, saved.size)
        assertEquals("rec-$total", saved.first().id)
        assertEquals("rec-6", saved.last().id)
    }
}
