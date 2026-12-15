package com.omamoripet.wear.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TimeText
import com.omamoripet.wear.R
import com.omamoripet.wear.data.WatchFeelingContext
import java.io.IOException
import kotlinx.coroutines.launch

/**
 * 「振り返り用の計測」の入り切り。オンにすると、記録の前後の心拍と動きがスマホへ自動で届く
 * （締め切りと送信は Application が受け持つ）。何が起きるかは、オンにする前から読めるようにする。
 */
@Composable
internal fun FeelingContextWatchScreen(
    settings: WatchFeelingContext.Settings,
    onSetEnabled: suspend (Boolean) -> Unit
) {
    var updateFailed by remember { mutableStateOf(false) }
    var changing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val listState = rememberTransformingLazyColumnState()

    ScreenScaffold(scrollState = listState, timeText = { TimeText() }) { padding ->
        TransformingLazyColumn(state = listState, contentPadding = padding, modifier = Modifier.fillMaxSize()) {
            item {
                SwitchButton(
                    checked = settings.enabledSince != null,
                    enabled = !changing,
                    onCheckedChange = { enabled ->
                        changing = true
                        updateFailed = false
                        scope.launch {
                            try {
                                onSetEnabled(enabled)
                            } catch (_: IOException) {
                                updateFailed = true
                            } finally {
                                changing = false
                            }
                        }
                    },
                    label = { Text(stringResource(R.string.feeling_context_title)) },
                    secondaryLabel = { Text(stringResource(R.string.feeling_context_setting), maxLines = Int.MAX_VALUE) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (updateFailed) item { Text(stringResource(R.string.feeling_context_save_failed)) }
            item {
                Text(
                    stringResource(R.string.feeling_context_instructions),
                    modifier = Modifier.padding(horizontal = 8.dp),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
