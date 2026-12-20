package com.omamoripet.mobile.ui.screens

import com.omamoripet.mobile.ui.components.PaperHills
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import com.omamoripet.mobile.R
import com.omamoripet.mobile.data.WatchSetupStep
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 手順の 1 つ分の言葉。 */
private data class SetupStepText(
    val step: WatchSetupStep,
    @StringRes val title: Int,
    @StringRes val body: Int,
    @StringRes val notYet: Int
)

private val SETUP_STEPS = listOf(
    SetupStepText(
        WatchSetupStep.PAIR_WATCH,
        R.string.watch_setup_pair_title,
        R.string.watch_setup_pair_body,
        R.string.watch_setup_pair_not_yet
    ),
    SetupStepText(
        WatchSetupStep.INSTALL_APP,
        R.string.watch_setup_install_title,
        R.string.watch_setup_install_body,
        R.string.watch_setup_install_not_yet
    ),
    SetupStepText(
        WatchSetupStep.ALLOW_ON_WATCH,
        R.string.watch_setup_allow_title,
        R.string.watch_setup_allow_body,
        R.string.watch_setup_allow_not_yet
    )
)

/** 押しても何も起きていないように見えないための、確かめている表示の最短時間。 */
private const val MIN_CHECKING_MS = 600L

/**
 * ウォッチのつなぎ方。状況を見分けて、次の一手だけに説明とボタンを出す。
 * 状況は呼び出し側が確かめ続けるので、ウォッチ側の操作が済めば画面はひとりでに進む。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WatchSetupScreen(
    step: WatchSetupStep,
    onBack: () -> Unit,
    onOpenPixelWatchApp: () -> Unit,
    onCheckAgain: suspend () -> Unit
) {
    // 状態バーなどの分は MainActivity の Scaffold が空けているので、ここでは足さない
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = { Text(stringResource(R.string.watch_setup_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painterResource(R.drawable.ic_arrow_back_rounded),
                            contentDescription = stringResource(R.string.watch_setup_back)
                        )
                    }
                }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                PaperHills(watch = true)
                when (step) {
                    WatchSetupStep.CHECKING -> Checking()
                    WatchSetupStep.CONNECTED -> Connected(onDone = onBack)
                    else -> {
                        SETUP_STEPS.forEachIndexed { index, text ->
                            key(text.step) {
                                SetupStep(
                                    number = index + 1,
                                    text = text,
                                    current = step,
                                    onOpenPixelWatchApp = onOpenPixelWatchApp,
                                    onCheckAgain = onCheckAgain
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.watch_setup_auto),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Checking() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
        Text(stringResource(R.string.watch_setup_checking), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun SetupStep(
    number: Int,
    text: SetupStepText,
    current: WatchSetupStep,
    onOpenPixelWatchApp: () -> Unit,
    onCheckAgain: suspend () -> Unit
) {
    val isDone = text.step.ordinal < current.ordinal
    val isCurrent = text.step == current
    val cs = MaterialTheme.colorScheme
    val state = stringResource(
        when {
            isDone -> R.string.watch_setup_state_done
            isCurrent -> R.string.watch_setup_state_current
            else -> R.string.watch_setup_state_upcoming
        }
    )
    // 数字の丸は、文字を大きくした画面では文字と一緒に大きくする
    val badgeSize = with(LocalDensity.current) { 28.sp.toDp() }.coerceAtLeast(32.dp)

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(badgeSize)
                .clip(CircleShape)
                .background(if (isCurrent) cs.primaryContainer else cs.surfaceContainerHigh)
        ) {
            if (isDone) {
                Icon(
                    painter = painterResource(R.drawable.ic_check_rounded),
                    contentDescription = null,
                    tint = cs.primary
                )
            } else {
                Text(
                    text = number.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isCurrent) cs.onPrimaryContainer else cs.onSurfaceVariant
                )
            }
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = stringResource(text.title),
                style = MaterialTheme.typography.titleMedium,
                color = if (isCurrent) cs.onSurface else cs.onSurfaceVariant,
                modifier = Modifier
                    .defaultMinSize(minHeight = badgeSize)
                    .padding(top = 4.dp)
                    .semantics {
                        heading()
                        stateDescription = state
                    }
            )
            if (isCurrent) {
                Text(
                    text = stringResource(text.body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant
                )
                if (text.step == WatchSetupStep.PAIR_WATCH) {
                    Button(
                        onClick = onOpenPixelWatchApp,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(stringResource(R.string.watch_setup_pair_open), textAlign = TextAlign.Center)
                    }
                }
                // ウォッチ版を Google Play で公開したら、INSTALL_APP にはウォッチのストアを開くボタンを足す
                CheckAgain(notYet = text.notYet, onCheckAgain = onCheckAgain)
            }
        }
    }
}

@Composable
private fun CheckAgain(@StringRes notYet: Int, onCheckAgain: suspend () -> Unit) {
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var checked by remember { mutableStateOf(false) }

    OutlinedButton(
        enabled = !checking,
        onClick = {
            checking = true
            checked = false
            scope.launch {
                try {
                    onCheckAgain()
                    delay(MIN_CHECKING_MS)
                    checked = true
                } finally {
                    checking = false
                }
            }
        },
        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
    ) {
        Text(
            stringResource(if (checking) R.string.watch_setup_checking_short else R.string.watch_setup_check_again),
            textAlign = TextAlign.Center
        )
    }
    // 次に進めたときはこの部品ごと消えるので、残っていれば「まだ」と返す
    if (checked) {
        Text(
            text = stringResource(notYet),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
        )
    }
}

@Composable
private fun Connected(onDone: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_check_rounded),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(32.dp)
            )
        }
        Text(
            text = stringResource(R.string.watch_setup_done_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics {
                heading()
                liveRegion = LiveRegionMode.Polite
            }
        )
        Text(
            text = stringResource(R.string.watch_setup_done_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Button(onClick = onDone, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
            Text(stringResource(R.string.watch_setup_done))
        }
    }
}
