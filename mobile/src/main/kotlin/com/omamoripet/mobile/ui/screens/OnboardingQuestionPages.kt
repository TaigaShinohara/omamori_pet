package com.omamoripet.mobile.ui.screens

import com.omamoripet.mobile.ui.components.PaperHills
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.omamoripet.mobile.R
import com.omamoripet.shared.model.PraiseTier
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

/** 選んでから次へ進むまで、選ばなかった側を薄める濃さ。薄い間も文字が 4.5:1 を保つ値（アート方針 §3）。 */
private const val UNSELECTED_DIM_ALPHA = 0.65f

/**
 * 質問のページ。載せるのは質問の見出しと選択肢だけ（補足や価値の説明は置かない）。
 * 選ぶと、その場で選択と触覚を返し、自動で次へ進む。
 */
@Composable
internal fun ChoiceQuestionPage(
    title: String,
    options: List<String>,
    selectedIndex: Int?,
    animationsEnabled: Boolean,
    onLockChange: (Boolean) -> Unit,
    onAnswered: (Int) -> Unit,
    onAdvance: () -> Unit
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var localSelected by remember(selectedIndex) { mutableStateOf(selectedIndex) }
    var isTransitioning by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            if (isTransitioning) onLockChange(false)
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .semantics {
                isTraversalGroup = true
                paneTitle = title
            }
    ) {
        PaperHills(compact = true)
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .semantics {
                    heading()
                    traversalIndex = 0f
                }
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
                .semantics { traversalIndex = 2f }
        ) {
            options.forEachIndexed { index, optionText ->
                val isSelected = localSelected == index
                OnboardingChoiceCard(
                    text = optionText,
                    selected = isSelected,
                    enabled = true,
                    animationsEnabled = animationsEnabled,
                    modifier = Modifier.alpha(if (isTransitioning && !isSelected) UNSELECTED_DIM_ALPHA else 1f),
                    onClick = {
                        if (isTransitioning) return@OnboardingChoiceCard
                        isTransitioning = true
                        onLockChange(true)
                        localSelected = index
                        onAnswered(index)
                        performStandardHaptic(view, PraiseTier.MEDIUM)
                        scope.launch {
                            if (animationsEnabled) delay(200L)
                            isTransitioning = false
                            onLockChange(false)
                            onAdvance()
                        }
                    }
                )
            }
        }

        Text(
            text = stringResource(R.string.ob_select_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { traversalIndex = 3f }
        )
    }
}
