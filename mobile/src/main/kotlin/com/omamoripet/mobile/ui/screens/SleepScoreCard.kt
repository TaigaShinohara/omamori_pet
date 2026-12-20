package com.omamoripet.mobile.ui.screens

import com.omamoripet.mobile.ui.components.PaperHills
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.omamoripet.mobile.R
import com.omamoripet.mobile.ui.theme.LocalAnimationsEnabled
import com.omamoripet.shared.domain.SleepScoreSummary

/**
 * 前夜の睡眠スコアと睡眠時間を静かに見せる折りたたみカード。
 * 評価ラベルや警告色は付けず、タップしたときだけステージ内訳と注記を開く。
 */
@Composable
internal fun SleepScoreCard(summary: SleepScoreSummary) {
    val animationsEnabled = LocalAnimationsEnabled.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = if (animationsEnabled) tween(180) else snap(),
        label = "sleepScoreArrowRotation"
    )
    val expandedLabel = stringResource(R.string.section_expanded)
    val collapsedLabel = stringResource(R.string.section_collapsed)
    val durationText = formatSleepDuration(summary.totalMinutes)
    val a11ySummary = stringResource(R.string.sleep_score_a11y, summary.score, durationText)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (expanded) PaperHills(compact = true, moon = true)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = a11ySummary
                        stateDescription = if (expanded) expandedLabel else collapsedLabel
                    }
                    .clickable(role = Role.Button) { expanded = !expanded }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_bedtime_rounded),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.sleep_score_card_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = stringResource(R.string.sleep_score_headline_value, summary.score, durationText),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                    val stages = summary.stages?.takeIf { it.hasStages }
                    if (stages != null) {
                        val stageStyle = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
                        if (stages.deepMinutes > 0) {
                            Text(
                                text = stringResource(R.string.sleep_score_stage_deep, formatSleepDuration(stages.deepMinutes)),
                                style = stageStyle
                            )
                        }
                        if (stages.lightMinutes > 0) {
                            Text(
                                text = stringResource(R.string.sleep_score_stage_light, formatSleepDuration(stages.lightMinutes)),
                                style = stageStyle
                            )
                        }
                        if (stages.remMinutes > 0) {
                            Text(
                                text = stringResource(R.string.sleep_score_stage_rem, formatSleepDuration(stages.remMinutes)),
                                style = stageStyle
                            )
                        }
                        if (stages.awakeMinutes > 0) {
                            Text(
                                text = stringResource(R.string.sleep_score_stage_awake, formatSleepDuration(stages.awakeMinutes)),
                                style = stageStyle
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.sleep_score_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
internal fun formatSleepDuration(minutes: Int): String = when {
    minutes < 60 -> stringResource(R.string.feeling_health_minutes, minutes)
    minutes % 60 == 0 -> stringResource(R.string.sleep_score_hours_only, minutes / 60)
    else -> stringResource(R.string.feeling_health_sleep_duration, minutes / 60, minutes % 60)
}
