package com.omamoripet.mobile.ui.screens

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.omamoripet.mobile.R
import com.omamoripet.mobile.data.FeelingRecord
import com.omamoripet.shared.model.Feeling
import com.omamoripet.shared.model.visibleForRemainingTime
import java.io.IOException
import kotlinx.coroutines.launch

@get:StringRes
internal val Feeling.labelRes: Int get() = when (this) {
    Feeling.GOOD -> R.string.feeling_good
    Feeling.ANXIOUS -> R.string.feeling_anxious
    Feeling.LOW -> R.string.feeling_low
    Feeling.IRRITATED -> R.string.feeling_irritated
}

@get:DrawableRes
internal val Feeling.faceRes: Int get() = when (this) {
    Feeling.GOOD -> R.drawable.pet_feeling_good
    Feeling.ANXIOUS -> R.drawable.pet_feeling_anxious
    Feeling.LOW -> R.drawable.pet_feeling_low
    Feeling.IRRITATED -> R.drawable.pet_feeling_irritated
}

@Composable
internal fun activeFeelingFace(latest: FeelingRecord?): Feeling? {
    val visibleFace = remember(latest?.face) { latest?.face.visibleForRemainingTime() }
    val active by visibleFace.collectAsStateWithLifecycle(initialValue = null, minActiveState = Lifecycle.State.RESUMED)
    return active?.feeling
}

/**
 * 「いま」の主役カードのすぐ下に常設する、気持ちを 1 タップで記録する顔の列。
 * ダイアログを開かずにその場で選べる。直近 3 分以内に記録した気持ちは、淡い丸とチェックで示し、
 * 下に「「不安」を記録しました［取り消す］」を出す。名前はこの 1 行に出すので、顔の下には繰り返さない（読み上げには残す）。
 * チェックのある顔を続けて押しても記録は増やさない（二度押しで 2 件になると、取り消しが効いていないように見える）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FeelingQuickRecordRow(
    activeFeeling: Feeling?,
    contentColor: Color,
    onRecord: suspend (Feeling) -> Unit,
    onUndo: suspend () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var saving by remember { mutableStateOf(false) }
    var failedMessage by remember { mutableStateOf<Int?>(null) }
    val recordedLabel = stringResource(R.string.feeling_recorded_state)
    val clickLabel = stringResource(R.string.feeling_record_click_label)
    // 名前の代わりに出すチェックは名前の行と同じ高さにして、列の高さを変えない（文字拡大にも追従）
    val labelLineHeight = with(LocalDensity.current) {
        MaterialTheme.typography.labelMedium.lineHeight.toDp()
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = stringResource(R.string.feeling_record_action),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        // 4 つの名前が横に入りきらない大きな文字では 2 列に折り返す（1 文字ずつ縦に割れるのを防ぐ）
        val textMeasurer = rememberTextMeasurer()
        val labelStyle = MaterialTheme.typography.labelMedium
        val labels = Feeling.entries.map { stringResource(it.labelRes) }
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val itemWidth = with(LocalDensity.current) {
                val widest = labels.maxOf {
                    textMeasurer.measure(it, labelStyle, softWrap = false, maxLines = 1).size.width
                }
                maxOf(64.dp, widest.toDp() + 12.dp)
            }
            val columns = if (itemWidth * Feeling.entries.size <= maxWidth) Feeling.entries.size else 2
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (rowFeelings in Feeling.entries.chunked(columns)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        for (feeling in rowFeelings) {
                            val label = stringResource(feeling.labelRes)
                            val isActive = feeling == activeFeeling
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable(enabled = !saving && !isActive, role = Role.Button, onClickLabel = clickLabel) {
                                        if (saving || isActive) return@clickable
                                        saving = true
                                        failedMessage = null
                                        scope.launch {
                                            try {
                                                onRecord(feeling)
                                                // 保存できてから「受け取った」手応えを返す（失敗時は鳴らさない）
                                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            } catch (_: IOException) {
                                                failedMessage = R.string.feeling_save_failed
                                            } finally {
                                                saving = false
                                            }
                                        }
                                    }
                                    .semantics {
                                        if (isActive) {
                                            contentDescription = label
                                            stateDescription = recordedLabel
                                        }
                                    }
                                    .defaultMinSize(minWidth = 64.dp, minHeight = 64.dp)
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .then(
                                            if (isActive) {
                                                Modifier.background(contentColor.copy(alpha = 0.14f), CircleShape)
                                            } else {
                                                Modifier
                                            }
                                        )
                                ) {
                                    Image(
                                        painter = painterResource(feeling.faceRes),
                                        contentDescription = null,
                                        modifier = Modifier.size(40.dp)
                                    )
                                }
                                if (isActive) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_check_rounded),
                                        contentDescription = null,
                                        tint = contentColor,
                                        modifier = Modifier.size(labelLineHeight)
                                    )
                                } else {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = contentColor,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (activeFeeling != null) {
            // 大きな文字では「取り消す」が次の行に回る
            FlowRow(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.feeling_recorded_message, stringResource(activeFeeling.labelRes)),
                    style = MaterialTheme.typography.bodyLarge,
                    color = contentColor,
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                )
                TextButton(
                    enabled = !saving,
                    onClick = {
                        if (saving) return@TextButton
                        saving = true
                        failedMessage = null
                        scope.launch {
                            try {
                                onUndo()
                            } catch (_: IOException) {
                                failedMessage = R.string.feeling_undo_failed
                            } finally {
                                saving = false
                            }
                        }
                    }
                ) {
                    Text(stringResource(R.string.feeling_undo))
                }
            }
        }
        failedMessage?.let { message ->
            Text(
                text = stringResource(message),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}
