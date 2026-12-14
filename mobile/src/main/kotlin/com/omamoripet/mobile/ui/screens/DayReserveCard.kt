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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.omamoripet.mobile.R
import com.omamoripet.mobile.ui.theme.LocalAnimationsEnabled
import com.omamoripet.shared.domain.DayReserve
import com.omamoripet.shared.domain.ReserveSignal
import com.omamoripet.shared.model.ReserveLevel

/**
 * 今日の余裕が少ない日や、体調の変化かもしれない日だけ出す控えめな 1 枚。
 * 不調とは言わず、理由は開いたときだけ見せる。
 * [watchAlerts] は時計の通知が届く状態のときだけ true。
 */
@Composable
internal fun DayReserveCard(reserve: DayReserve, watchAlerts: Boolean) {
    val animationsEnabled = LocalAnimationsEnabled.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = if (animationsEnabled) tween(180) else snap(),
        label = "dayReserveArrowRotation"
    )
    val expandedLabel = stringResource(R.string.section_expanded)
    val collapsedLabel = stringResource(R.string.section_collapsed)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .semantics { stateDescription = if (expanded) expandedLabel else collapsedLabel }
                    .clickable(role = Role.Button) { expanded = !expanded }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_waves_rounded),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            if (reserve.bodyChange) R.string.reserve_body_title else R.string.reserve_title
                        ),
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (watchAlerts) {
                        Text(
                            text = stringResource(
                                if (reserve.level == ReserveLevel.NORMAL) {
                                    R.string.reserve_alerts_unchanged
                                } else {
                                    R.string.reserve_alerts_earlier
                                }
                            ),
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
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                ) {
                    if (reserve.bodyChange) {
                        reserve.skinTempAboveC?.let {
                            Text(
                                text = stringResource(R.string.reserve_reason_skin, it),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        reserve.respiratoryAbove?.let {
                            Text(
                                text = stringResource(R.string.reserve_reason_breathing, it),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    reserve.sleepShortMinutes?.takeIf { reserve.counts(ReserveSignal.SLEEP) }?.let { minutes ->
                        val amount = if (minutes < 60) {
                            stringResource(R.string.feeling_health_minutes, minutes)
                        } else {
                            stringResource(R.string.feeling_health_sleep_duration, minutes / 60, minutes % 60)
                        }
                        Text(
                            text = stringResource(R.string.reserve_reason_sleep, amount),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    reserve.restingAboveBpm?.takeIf { reserve.counts(ReserveSignal.RESTING) }?.let {
                        Text(
                            text = stringResource(R.string.reserve_reason_resting, it),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    reserve.hrvLowPercent?.takeIf { reserve.counts(ReserveSignal.HRV) }?.let {
                        Text(
                            text = stringResource(R.string.reserve_reason_hrv, it),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    if (reserve.hardFeeling) {
                        Text(
                            text = stringResource(R.string.reserve_reason_feeling),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Text(
                        text = stringResource(R.string.reserve_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
