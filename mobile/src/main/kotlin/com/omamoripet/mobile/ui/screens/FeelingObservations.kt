package com.omamoripet.mobile.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.omamoripet.mobile.R
import com.omamoripet.mobile.data.FeelingComparison
import com.omamoripet.mobile.data.FeelingRecord
import com.omamoripet.mobile.data.PendingFeelingActivity
import com.omamoripet.mobile.ui.theme.LocalAnimationsEnabled
import java.text.DateFormat
import java.util.Date
import java.util.TimeZone

/**
 * 記録に添えた Health Connect の観測（前夜の睡眠・直前の心拍と歩数・月経日数・気圧）。
 * 「参考にする」画面では気持ちと前後 45 分の流れが主役なので、観測は 1 枚の折りたたみカードに
 * まとめ、既定では見出しだけを出す。月齢は根拠の薄い相関を誘うため 2026-12-11 に廃止。
 */
@Composable
internal fun FeelingObservations(record: FeelingRecord, pendingActivity: PendingFeelingActivity) {
    val health = record.health
    val timeFormatter = remember(record.recordedZoneId) {
        DateFormat.getTimeInstance(DateFormat.SHORT).apply {
            record.recordedZoneId?.let { timeZone = TimeZone.getTimeZone(it) }
        }
    }
    val animationsEnabled = LocalAnimationsEnabled.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = if (animationsEnabled) tween(180) else snap(),
        label = "observationsArrowRotation"
    )
    val expandedLabel = stringResource(R.string.section_expanded)
    val collapsedLabel = stringResource(R.string.section_collapsed)

    val hasAnyHealthConnect = pendingActivity.any ||
        health?.sleep != null ||
        health?.steps5 != null ||
        health?.steps30 != null ||
        health?.heart5 != null ||
        health?.heart30 != null
    val anyMissingTypical = listOfNotNull(
        health?.sleep?.duration,
        health?.heart5,
        health?.steps5,
        health?.heart30,
        health?.steps30
    ).any { it.typical == null }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .semantics {
                        stateDescription = if (expanded) expandedLabel else collapsedLabel
                    }
                    .clickable(role = Role.Button) { expanded = !expanded }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.feeling_health_detail_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    // 開く前に中身の有無が分かるよう、何もないときはその旨を見出しの下に出す
                    if (!hasAnyHealthConnect && health?.periodDay == null && record.pressure == null) {
                        Text(
                            text = stringResource(R.string.feeling_health_detail_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    painter = painterResource(R.drawable.ic_keyboard_arrow_right_rounded),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.rotate(arrowRotation)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = if (animationsEnabled) fadeIn() + expandVertically() else EnterTransition.None,
                exit = if (animationsEnabled) fadeOut() + shrinkVertically() else ExitTransition.None
            ) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    health?.sleep?.let { sleep ->
                        val wakeText = stringResource(
                            R.string.feeling_health_wake,
                            timeFormatter.formatUnbroken(Date(sleep.wokeAtEpochMs))
                        )
                        ComparisonRow(
                            label = R.string.feeling_health_sleep,
                            metric = sleep.duration,
                            trailingNote = wakeText
                        ) { duration ->
                            val durationText = if (duration < 60) {
                                stringResource(R.string.feeling_health_minutes, duration)
                            } else {
                                stringResource(R.string.feeling_health_sleep_duration, duration / 60, duration % 60)
                            }
                            if (sleep.score != null && duration == sleep.duration.value) {
                                stringResource(R.string.feeling_health_sleep_with_score, durationText, sleep.score)
                            } else {
                                durationText
                            }
                        }
                    }
                    if (pendingActivity.heart || health?.heart5 != null) {
                        ComparisonRow(R.string.feeling_health_heart_5, health?.heart5) { value ->
                            stringResource(R.string.feeling_detail_bpm, value)
                        }
                    }
                    if (pendingActivity.steps || health?.steps5 != null) {
                        ComparisonRow(R.string.feeling_health_steps_5, health?.steps5) { value ->
                            stringResource(R.string.feeling_health_steps, value)
                        }
                    }
                    health?.heart30?.let {
                        ComparisonRow(R.string.feeling_health_heart_30, it) { value ->
                            stringResource(R.string.feeling_detail_bpm, value)
                        }
                    }
                    health?.steps30?.let {
                        ComparisonRow(R.string.feeling_health_steps_30, it) { value ->
                            stringResource(R.string.feeling_health_steps, value)
                        }
                    }
                    if (anyMissingTypical) {
                        Text(
                            text = stringResource(R.string.feeling_health_comparison_missing),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    health?.periodDay?.let {
                        Text(
                            text = stringResource(R.string.feeling_health_period_day, it),
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
                        )
                    }
                    record.pressure?.let {
                        Text(
                            text = stringResource(
                                R.string.feeling_health_pressure,
                                it.hPa,
                                timeFormatter.formatUnbroken(Date(it.observedAtEpochMs))
                            ),
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ComparisonRow(
    label: Int,
    metric: FeelingComparison?,
    trailingNote: String? = null,
    format: @Composable (Int) -> String
) {
    Column(
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        val baseLine = if (metric == null) {
            stringResource(label)
        } else {
            stringResource(R.string.feeling_health_measurement, stringResource(label), format(metric.value))
        }
        val headline = if (trailingNote != null) "$baseLine · $trailingNote" else baseLine
        Text(
            text = headline,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
        )
        val typical = metric?.typical
        val detail = when {
            metric == null -> stringResource(R.string.feeling_health_sync_pending)
            typical != null -> {
                val difference = metric.value - typical
                val differenceText = when {
                    difference > 0 -> stringResource(R.string.feeling_health_more, format(difference))
                    difference < 0 -> stringResource(R.string.feeling_health_less, format(-difference))
                    else -> stringResource(R.string.feeling_health_same)
                }
                stringResource(R.string.feeling_health_typical, format(typical), differenceText)
            }
            else -> null
        }
        detail?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
