package com.omamoripet.mobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.omamoripet.mobile.R
import com.omamoripet.mobile.data.MobileDemoMode
import com.omamoripet.mobile.data.MobileUiState
import com.omamoripet.mobile.ui.components.OmamoriPetMobileAvatar
import com.omamoripet.shared.model.PetBodyTone
import com.omamoripet.shared.model.PetExpressionMode
import com.omamoripet.shared.model.PetVisualState

/** 設定の「見本の画面を試す」から開く画面。本当の心拍ではないことを先に伝える。 */
@Composable
fun SettingsSampleScreen(
    uiState: MobileUiState,
    onBack: () -> Unit,
    onSelectDemoMode: (MobileDemoMode) -> Unit,
    onShowOnNow: () -> Unit,
    onClearDemoHistory: () -> Unit
) {
    val hasDemoRecords = uiState.breathingSessions.any { it.isSimulated } || uiState.calmEvents.any { it.isSimulated }

    SettingsSubScreen(title = stringResource(R.string.settings_samples_title), onBack = onBack) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_samples_notice),
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = stringResource(R.string.settings_demo_state_label),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .semantics { heading() }
            )
            DemoModeSelector(
                current = uiState.demoMode,
                onSelect = onSelectDemoMode
            )
            // 選んだ結果は「いま」に出るので、見に行くボタンを添える
            if (uiState.demoMode != MobileDemoMode.LIVE_WATCH) {
                Button(
                    onClick = onShowOnNow,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(stringResource(R.string.settings_samples_show_now))
                }
            }
            PetExpressionPreview()
            if (hasDemoRecords) {
                FilledTonalButton(
                    onClick = onClearDemoHistory,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(painterResource(R.drawable.ic_delete_outline_rounded), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.settings_clear_demo))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DemoModeSelector(
    current: MobileDemoMode,
    onSelect: (MobileDemoMode) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        MobileDemoMode.entries.forEach { mode ->
            val selected = current == mode
            FilterChip(
                selected = selected,
                onClick = { onSelect(mode) },
                label = { Text(demoModeLabel(mode)) },
                leadingIcon = if (selected) {
                    {
                        Icon(
                            painter = painterResource(R.drawable.ic_check_rounded),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    null
                }
            )
        }
    }
}

/**
 * 表情プレビュー。静止画ではなく実際のアバターを 4 状態で並べ、ホームと同じ動き・タップ反応で見比べられるようにする。
 * ペットの横に状態名を置いた 2 列にする。文字が大きく状態名が語の途中で割れる幅では 1 列にする。
 */
@Composable
private fun PetExpressionPreview() {
    val expressions = listOf(
        PetVisualState(PetBodyTone.GREEN, PetExpressionMode.CALM) to R.string.pet_state_calm,
        PetVisualState(PetBodyTone.YELLOW, PetExpressionMode.ELEVATED) to R.string.pet_state_high,
        PetVisualState(PetBodyTone.RED, PetExpressionMode.ELEVATED) to R.string.pet_state_very_high,
        PetVisualState(PetBodyTone.PURPLE, PetExpressionMode.ELEVATED) to R.string.pet_state_extremely_high
    )

    Text(
        text = stringResource(R.string.pet_expression_preview),
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier
            .padding(top = 8.dp)
            .semantics { heading() }
    )
    BoxWithConstraints(
        modifier = Modifier
            .widthIn(max = 440.dp)
            .fillMaxWidth()
    ) {
        val labelWidth = (maxWidth - 8.dp) / 2 - PREVIEW_AVATAR_SIZE - 8.dp
        val columns = if (labelWidth >= PREVIEW_LABEL_WIDTH * LocalDensity.current.fontScale) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            expressions.chunked(columns).forEach { rowExpressions ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowExpressions.forEach { (visualState, label) ->
                        val labelText = stringResource(label)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            // 読み上げはアバター側（状態名＋「ペットとふれあう」）に一本化し、ラベルは視覚専用にする
                            OmamoriPetMobileAvatar(
                                visualState = visualState,
                                description = labelText,
                                size = PREVIEW_AVATAR_SIZE
                            )
                            Text(
                                text = labelText,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier
                                    .weight(1f)
                                    .clearAndSetSemantics {}
                            )
                        }
                    }
                }
            }
        }
    }
}

private val PREVIEW_AVATAR_SIZE = 48.dp

// 表情プレビューの状態名に要る幅（文字 1 倍で「かなり高め」の 5 文字）
private val PREVIEW_LABEL_WIDTH = 62.dp
