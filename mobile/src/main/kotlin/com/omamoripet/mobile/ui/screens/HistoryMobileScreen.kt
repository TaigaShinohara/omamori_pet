package com.omamoripet.mobile.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.omamoripet.mobile.R
import com.omamoripet.mobile.data.FeelingRecord
import com.omamoripet.mobile.data.MobileUiState
import com.omamoripet.mobile.ui.theme.LocalAnimationsEnabled
import com.omamoripet.shared.model.BreathingSessionRecord
import com.omamoripet.shared.model.CalmEventAction
import com.omamoripet.shared.model.CalmEventRecord
import com.omamoripet.shared.model.Feeling
import java.text.DateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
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

/** 「この 7 日」の 1 日分。気持ちは記録順（古い→新しい）。 */
internal data class WeekGlanceDay(
    val date: LocalDate,
    val isToday: Boolean,
    val feelings: List<Feeling>,
    val breathCount: Int,
    val elevatedCount: Int
)

internal data class WeekGlance(
    val days: List<WeekGlanceDay>,
    val breathTotal: Int,
    val breathToday: Int,
    val elevatedTotal: Int
) {
    val hasAnyRecord: Boolean get() = days.any { it.feelings.isNotEmpty() || it.breathCount > 0 || it.elevatedCount > 0 }
}

private data class PreparedHistory(
    val todayItems: List<PreparedHistoryItem>,
    val earlierItems: List<PreparedHistoryItem>,
    val demoTodayBreaths: Int,
    val week: WeekGlance,
    val isEmpty: Boolean
)

/**
 * 直近 7 日（今日を含む）の俯瞰を組み立てる。点数や判定は出さず、記録した気持ち・深呼吸・心拍上昇の
 * 回数だけを数える。デモ記録は数えない。
 */
internal fun buildWeekGlance(
    feelings: List<FeelingRecord>,
    breaths: List<BreathingSessionRecord>,
    events: List<CalmEventRecord>,
    today: LocalDate,
    zone: ZoneId
): WeekGlance {
    fun Long.toDate(): LocalDate = Instant.ofEpochMilli(this).atZone(zone).toLocalDate()
    val firstDay = today.minusDays(6)
    val realBreaths = breaths.filter { !it.isSimulated }
    val elevatedEvents = events.filter { !it.isSimulated && it.actionTaken != CalmEventAction.SNOOZED }
    val days = (0..6).map { offset ->
        val date = firstDay.plusDays(offset.toLong())
        WeekGlanceDay(
            date = date,
            isToday = date == today,
            feelings = feelings
                .filter { it.recordedAtEpochMs.toDate() == date }
                .sortedBy { it.recordedAtEpochMs }
                .map { it.feeling },
            breathCount = realBreaths.count { it.startedAtEpochMs.toDate() == date },
            elevatedCount = elevatedEvents.count { it.timestampEpochMs.toDate() == date }
        )
    }
    return WeekGlance(
        days = days,
        breathTotal = days.sumOf { it.breathCount },
        breathToday = days.last().breathCount,
        elevatedTotal = days.sumOf { it.elevatedCount }
    )
}

@Composable
fun HistoryMobileScreen(
    uiState: MobileUiState,
    onTryBreathing: () -> Unit,
    onOpenFeeling: (FeelingRecord) -> Unit,
    modifier: Modifier = Modifier,
    initialToday: LocalDate = LocalDate.now(),
    zoneId: ZoneId = ZoneId.systemDefault(),
    /** 画面に戻ったときの「今日」。テストでは固定日付を返して決定的にする。 */
    todayProvider: () -> LocalDate = { LocalDate.now(zoneId) }
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var today by remember { mutableStateOf(initialToday) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                today = todayProvider()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val formatter = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
    val timeOnlyFormatter = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }
    val prepared = remember(uiState.breathingSessions, uiState.calmEvents, uiState.feelingRecords, today, zoneId, formatter, timeOnlyFormatter) {
        val todayCutoff = today
            .atStartOfDay(zoneId)
            .toInstant()
            .toEpochMilli()
        val timeline = (uiState.breathingSessions.map { HistoryTimelineItem.Breath(it) } +
            uiState.calmEvents.map { HistoryTimelineItem.Event(it) } +
            uiState.feelingRecords.map { HistoryTimelineItem.FeelingEntry(it) })
            .sortedByDescending { it.timestampEpochMs }
        val todayList = ArrayList<PreparedHistoryItem>(timeline.size)
        val earlier = ArrayList<PreparedHistoryItem>(timeline.size)
        for (entry in timeline) {
            if (entry.timestampEpochMs >= todayCutoff) {
                todayList.add(PreparedHistoryItem(entry, timeOnlyFormatter.format(Date(entry.timestampEpochMs))))
            } else {
                earlier.add(PreparedHistoryItem(entry, formatter.format(Date(entry.timestampEpochMs))))
            }
        }
        val demoTodayBreaths = uiState.breathingSessions.count { it.isSimulated && it.startedAtEpochMs >= todayCutoff }
        PreparedHistory(
            todayItems = todayList,
            earlierItems = earlier,
            demoTodayBreaths = demoTodayBreaths,
            week = buildWeekGlance(uiState.feelingRecords, uiState.breathingSessions, uiState.calmEvents, today, zoneId),
            isEmpty = timeline.isEmpty()
        )
    }
    val animationsEnabled = LocalAnimationsEnabled.current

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
            Box(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(key = "week_glance") {
                        WeekGlanceCard(
                            week = prepared.week,
                            demoTodayBreaths = prepared.demoTodayBreaths,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        )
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

/**
 * 「この 7 日」の俯瞰。曜日ごとに記録した気持ちの顔（最新 1 つ）と深呼吸の印を並べ、
 * 下に深呼吸と心拍上昇の回数だけを添える。点数・判定・色の優劣は出さない。
 */
@Composable
private fun WeekGlanceCard(
    week: WeekGlance,
    demoTodayBreaths: Int,
    modifier: Modifier = Modifier
) {
    val locale = LocalLocale.current.platformLocale
    val dayFormatter = remember(locale) { DateTimeFormatter.ofPattern("E", locale) }
    val noneLabel = stringResource(R.string.history_week_none)
    val listSeparator = stringResource(R.string.history_week_list_separator)
    val stripDescription = buildString {
        week.days.forEachIndexed { index, day ->
            if (index > 0) append(" / ")
            val parts = ArrayList<String>(3)
            day.feelings.forEach { parts.add(stringResource(it.labelRes)) }
            if (day.breathCount > 0) parts.add(stringResource(R.string.history_week_breaths, day.breathCount))
            if (day.elevatedCount > 0) parts.add(stringResource(R.string.history_week_elevated, day.elevatedCount))
            append(
                stringResource(
                    R.string.history_week_day_a11y,
                    dayFormatter.format(day.date),
                    if (parts.isEmpty()) noneLabel else parts.joinToString(listSeparator)
                )
            )
        }
    }
    // 深呼吸は常に出し、心拍上昇は 1 回以上あるときだけ添える（Watch を使わない人に「0 回」を見せない）
    val breathsText = if (week.breathToday > 0) {
        stringResource(R.string.history_week_breaths_today, week.breathTotal, week.breathToday)
    } else {
        stringResource(R.string.history_week_breaths, week.breathTotal)
    }
    val countsText = if (week.elevatedTotal > 0) {
        stringResource(
            R.string.history_week_counts,
            breathsText,
            stringResource(R.string.history_week_elevated, week.elevatedTotal)
        )
    } else {
        breathsText
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            Text(
                text = stringResource(R.string.history_week_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() }
            )
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) { contentDescription = stripDescription }
            ) {
                week.days.forEach { day ->
                    WeekGlanceDayColumn(
                        day = day,
                        dayLabel = dayFormatter.format(day.date),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            if (week.hasAnyRecord) {
                Text(
                    text = countsText,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = stringResource(R.string.history_week_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (demoTodayBreaths > 0) {
                Text(
                    text = stringResource(R.string.history_demo_summary, demoTodayBreaths),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun WeekGlanceDayColumn(
    day: WeekGlanceDay,
    dayLabel: String,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
    ) {
        Text(
            text = dayLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal
            ),
            color = if (day.isToday) cs.primary else cs.onSurfaceVariant,
            maxLines = 1
        )
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(28.dp)) {
            val latest = day.feelings.lastOrNull()
            if (latest != null) {
                Image(
                    painter = painterResource(latest.faceRes),
                    contentDescription = null,
                    modifier = Modifier.size(26.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(cs.outlineVariant)
                )
            }
        }
        // 「+n」の枠は常に同じ高さで確保し、下の葉の印が曜日ごとにずれないようにする
        Box(contentAlignment = Alignment.Center, modifier = Modifier.height(16.dp)) {
            if (day.feelings.size > 1) {
                Text(
                    text = "+${day.feelings.size - 1}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
        if (day.breathCount > 0) {
            Icon(
                painter = painterResource(R.drawable.ic_spa_rounded),
                contentDescription = null,
                tint = cs.primary,
                modifier = Modifier.size(14.dp)
            )
        } else {
            Spacer(Modifier.height(14.dp))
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
