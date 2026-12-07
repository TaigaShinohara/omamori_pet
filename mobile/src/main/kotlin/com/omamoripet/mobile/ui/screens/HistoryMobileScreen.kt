package com.omamoripet.mobile.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.omamoripet.mobile.R
import com.omamoripet.mobile.data.MobileUiState
import com.omamoripet.mobile.data.FeelingRecord
import com.omamoripet.mobile.ui.theme.LocalAnimationsEnabled
import com.omamoripet.shared.model.BreathingSessionRecord
import com.omamoripet.shared.model.CalmEventAction
import com.omamoripet.shared.model.CalmEventRecord
import java.text.DateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

private sealed interface HistoryTimelineItem {
    val key: String
    val timestampEpochMs: Long
    val isSimulated: Boolean

    data class Breath(val record: BreathingSessionRecord) : HistoryTimelineItem {
        override val key: String = "b_${record.id}"
        override val timestampEpochMs: Long = record.startedAtEpochMs
        override val isSimulated: Boolean = record.isSimulated
    }

    data class Event(val record: CalmEventRecord) : HistoryTimelineItem {
        override val key: String = "e_${record.id}"
        override val timestampEpochMs: Long = record.timestampEpochMs
        override val isSimulated: Boolean = record.isSimulated
    }

    data class FeelingEntry(val record: FeelingRecord) : HistoryTimelineItem {
        override val key: String = "f_${record.id}"
        override val timestampEpochMs: Long = record.recordedAtEpochMs
        override val isSimulated: Boolean = false
    }
}

private data class PreparedHistoryItem(
    val item: HistoryTimelineItem,
    val formattedTime: String
)

private data class PreparedHistory(
    val todayItems: List<PreparedHistoryItem>,
    val earlierItems: List<PreparedHistoryItem>,
    val todayBreaths: Int,
    val demoTodayBreaths: Int,
    val isEmpty: Boolean
)

@Composable
fun HistoryMobileScreen(
    uiState: MobileUiState,
    onTryBreathing: () -> Unit,
    onOpenFeeling: (FeelingRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var today by remember { mutableStateOf(LocalDate.now()) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                today = LocalDate.now()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val formatter = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
    val timeOnlyFormatter = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }
    val prepared = remember(uiState.breathingSessions, uiState.calmEvents, uiState.feelingRecords, today, formatter, timeOnlyFormatter) {
        val todayCutoff = today
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        val timeline = (uiState.breathingSessions.map { HistoryTimelineItem.Breath(it) } +
            uiState.calmEvents.map { HistoryTimelineItem.Event(it) } +
            uiState.feelingRecords.map { HistoryTimelineItem.FeelingEntry(it) })
            .sortedByDescending { it.timestampEpochMs }
        val today = ArrayList<PreparedHistoryItem>(timeline.size)
        val earlier = ArrayList<PreparedHistoryItem>(timeline.size)
        for (entry in timeline) {
            if (entry.timestampEpochMs >= todayCutoff) {
                today.add(PreparedHistoryItem(entry, timeOnlyFormatter.format(Date(entry.timestampEpochMs))))
            } else {
                earlier.add(PreparedHistoryItem(entry, formatter.format(Date(entry.timestampEpochMs))))
            }
        }
        val todayBreaths = uiState.breathingSessions.count { !it.isSimulated && it.startedAtEpochMs >= todayCutoff }
        val demoTodayBreaths = uiState.breathingSessions.count { it.isSimulated && it.startedAtEpochMs >= todayCutoff }
        PreparedHistory(
            todayItems = today,
            earlierItems = earlier,
            todayBreaths = todayBreaths,
            demoTodayBreaths = demoTodayBreaths,
            isEmpty = timeline.isEmpty()
        )
    }
    val animationsEnabled = LocalAnimationsEnabled.current
    var showTimeline by remember { mutableStateOf(!animationsEnabled) }
    LaunchedEffect(animationsEnabled) {
        if (animationsEnabled && !showTimeline) {
            kotlinx.coroutines.delay(60L)
        }
        showTimeline = true
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize()
    ) {
        if (prepared.isEmpty) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(32.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_spa_rounded),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.history_empty_title),
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.history_empty_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                FilledTonalButton(
                    onClick = onTryBreathing,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(stringResource(R.string.history_try_breathing))
                }
            }
        } else {
            AnimatedVisibility(
                visible = showTimeline,
                enter = if (animationsEnabled) fadeIn(tween(180)) else EnterTransition.None,
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (prepared.todayBreaths > 0 || prepared.demoTodayBreaths > 0) {
                        item(key = "summary_header") {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                ),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_spa_rounded),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = when {
                                            prepared.todayBreaths == 0 && prepared.demoTodayBreaths > 0 ->
                                                stringResource(R.string.history_demo_summary, prepared.demoTodayBreaths)
                                            prepared.todayBreaths > 0 && prepared.demoTodayBreaths > 0 ->
                                                stringResource(R.string.history_today_with_demo_summary, prepared.todayBreaths, prepared.demoTodayBreaths)
                                            else ->
                                                stringResource(R.string.history_today_summary, prepared.todayBreaths)
                                        },
                                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum")
                                    )
                                }
                            }
                        }
                    }

                    if (prepared.todayItems.isNotEmpty()) {
                        item(key = "section_today") {
                            SectionHeader(text = stringResource(R.string.history_section_today))
                        }
                        itemsIndexed(prepared.todayItems, key = { _, entry -> entry.item.key }) { index, entry ->
                            HistoryTimelineRow(
                                item = entry.item,
                                timeLabel = entry.formattedTime,
                                showDivider = index < prepared.todayItems.lastIndex,
                                onOpenFeeling = onOpenFeeling,
                                modifier = if (animationsEnabled) Modifier.animateItem() else Modifier
                            )
                        }
                    }

                    if (prepared.earlierItems.isNotEmpty()) {
                        item(key = "section_earlier") {
                            SectionHeader(text = stringResource(R.string.history_section_earlier))
                        }
                        itemsIndexed(prepared.earlierItems, key = { _, entry -> entry.item.key }) { index, entry ->
                            HistoryTimelineRow(
                                item = entry.item,
                                timeLabel = entry.formattedTime,
                                showDivider = index < prepared.earlierItems.lastIndex,
                                onOpenFeeling = onOpenFeeling,
                                modifier = if (animationsEnabled) Modifier.animateItem() else Modifier
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryTimelineRow(
    item: HistoryTimelineItem,
    timeLabel: String,
    showDivider: Boolean,
    onOpenFeeling: (FeelingRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val headlineStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum")
    val supportingStyle = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
    Column(modifier = modifier) {
        when (item) {
            is HistoryTimelineItem.Breath -> {
                val s = item.record
                val headlineText = when {
                    s.preBpm != null && s.postBpm != null -> {
                        val deltaStr = stringResource(R.string.history_breath_delta, s.preBpm!!, s.postBpm!!)
                        stringResource(R.string.history_breath_item, deltaStr)
                    }
                    s.durationSeconds == 60 -> stringResource(R.string.history_breath_item_plain)
                    else -> {
                        val secStr = stringResource(R.string.history_breath_duration, s.durationSeconds)
                        stringResource(R.string.history_breath_item, secStr)
                    }
                }
                ListItem(
                    leadingContent = {
                        Icon(
                            painter = painterResource(R.drawable.ic_spa_rounded),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    headlineContent = {
                        Text(headlineText, style = headlineStyle)
                    },
                    supportingContent = { Text(timeLabel, style = supportingStyle) },
                    trailingContent = if (item.isSimulated) {
                        { DemoTagBadge() }
                    } else {
                        null
                    }
                )
            }
            is HistoryTimelineItem.Event -> {
                val e = item.record
                val isSnoozed = e.actionTaken == CalmEventAction.SNOOZED
                ListItem(
                    leadingContent = {
                        Icon(
                            painter = painterResource(
                                if (isSnoozed) R.drawable.ic_notifications_paused_rounded else R.drawable.ic_favorite_border_rounded
                            ),
                            contentDescription = null,
                            tint = if (isSnoozed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.tertiary
                        )
                    },
                    headlineContent = {
                        Text(
                            text = if (isSnoozed) {
                                stringResource(R.string.history_event_snoozed)
                            } else {
                                stringResource(R.string.history_event_item, e.peakBpm, e.restingBaselineBpm)
                            },
                            style = headlineStyle
                        )
                    },
                    supportingContent = { Text(timeLabel, style = supportingStyle) },
                    trailingContent = if (item.isSimulated) {
                        { DemoTagBadge() }
                    } else {
                        null
                    }
                )
            }
            is HistoryTimelineItem.FeelingEntry -> {
                val feeling = item.record.feeling
                ListItem(
                    leadingContent = {
                        Image(painterResource(feeling.faceRes), contentDescription = null, modifier = Modifier.size(36.dp))
                    },
                    headlineContent = { Text(stringResource(feeling.labelRes), style = headlineStyle) },
                    supportingContent = { Text(timeLabel, style = supportingStyle) },
                    trailingContent = {
                        Icon(painterResource(R.drawable.ic_keyboard_arrow_right_rounded), contentDescription = null)
                    },
                    modifier = Modifier.clickable(role = Role.Button) { onOpenFeeling(item.record) }
                )
            }
        }
        if (showDivider) {
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}

@Composable
private fun DemoTagBadge() {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = MaterialTheme.shapes.extraSmall
    ) {
        Text(
            text = stringResource(R.string.history_demo_tag),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
