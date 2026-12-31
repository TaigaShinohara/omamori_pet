package com.omamoripet.mobile.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.omamoripet.mobile.R
import com.omamoripet.mobile.ai.AiBackendStatus
import com.omamoripet.mobile.data.HealthDataAccess
import com.omamoripet.mobile.data.MobileUiState
import com.omamoripet.mobile.health.HealthConnectAvailability
import com.omamoripet.shared.domain.ReserveReviewRules
import com.omamoripet.shared.domain.ReserveSignal
import com.omamoripet.shared.domain.SignalReview
import com.omamoripet.shared.domain.SignalVerdict

/** 設定の「健康データ」から開く画面。読み取りの許可と、端末AIの準備をまとめる。 */
@Composable
fun SettingsHealthScreen(
    uiState: MobileUiState,
    onBack: () -> Unit,
    onRequestHealthData: () -> Unit,
    onRequestFeelingPeriod: () -> Unit,
    onOpenHealthConnectSettings: () -> Unit,
    onUpdateHealthConnect: () -> Unit,
    onPrepareGeminiNano: () -> Unit
) {
    SettingsSubScreen(title = stringResource(R.string.settings_integrations_section), onBack = onBack) {
        HealthDataItem(
            uiState = uiState,
            onRequest = onRequestHealthData,
            onOpenSettings = onOpenHealthConnectSettings,
            onUpdate = onUpdateHealthConnect
        )

        if (uiState.healthConnectAvailability == HealthConnectAvailability.AVAILABLE) {
            if (uiState.signalReviews.isNotEmpty()) {
                SignalReviewItem(uiState.signalReviews)
            }
            // 月経記録はとくに個人的なため、ほかの健康データとまとめず個別に許可してもらう
            val openPeriodSettings = uiState.shouldOpenPeriodSettings
            ActionListItem(
                icon = R.drawable.ic_water_drop_rounded,
                headline = stringResource(R.string.feeling_period_settings_title),
                supporting = {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(stringResource(R.string.feeling_period_settings_summary))
                        if (uiState.hasPeriodPermission) {
                            Text(stringResource(R.string.settings_health_data_all))
                        }
                    }
                },
                action = {
                    FilledTonalButton(
                        onClick = if (openPeriodSettings) {
                            onOpenHealthConnectSettings
                        } else {
                            onRequestFeelingPeriod
                        }
                    ) {
                        Text(
                            stringResource(
                                if (openPeriodSettings) {
                                    R.string.hc_open_settings_btn
                                } else {
                                    R.string.hc_grant_btn
                                }
                            )
                        )
                    }
                }
            )
        }

        AiNotesItem(uiState = uiState, onPrepare = onPrepareGeminiNano)
    }
}

/**
 * 端末AIのひとことの準備。使えない端末では、できることがないので行ごと出さない。
 * 準備できるときだけボタンを出し、使えるときは状態の文だけにする。
 */
@Composable
private fun AiNotesItem(uiState: MobileUiState, onPrepare: () -> Unit) {
    val status = uiState.aiBackendStatus
    val preparing = uiState.isAiPreparing
    if (status == AiBackendStatus.FALLBACK_ONLY && !preparing && !uiState.aiPrepareFailed) return

    ActionListItem(
        icon = R.drawable.ic_auto_awesome_rounded,
        headline = stringResource(R.string.ai_nano_title),
        supporting = {
            Text(
                stringResource(
                    when {
                        preparing -> R.string.ai_preparing
                        uiState.aiPrepareFailed -> R.string.ai_prepare_failed
                        status == AiBackendStatus.GEMINI_NANO_AVAILABLE -> R.string.ai_nano_ready
                        else -> R.string.ai_nano_downloadable
                    }
                )
            )
        },
        action = when {
            preparing -> {
                { CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp) }
            }
            status == AiBackendStatus.GEMINI_NANO_DOWNLOADABLE -> {
                { FilledTonalButton(onClick = onPrepare) { Text(stringResource(R.string.ai_download_btn)) } }
            }
            else -> null
        }
    )
}

/**
 * 安静時心拍・気持ちの記録・今日の余裕に使う読み取りを、まとめて許可する行。
 * どのデータを読むかは Health Connect の許可画面で一つずつ選べる。
 */
@Composable
private fun HealthDataItem(
    uiState: MobileUiState,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit,
    onUpdate: () -> Unit
) {
    val availability = uiState.healthConnectAvailability
    ActionListItem(
        icon = R.drawable.ic_health_and_safety_rounded,
        headline = stringResource(R.string.settings_health_data_title),
        supporting = {
            when (availability) {
                HealthConnectAvailability.UPDATE_REQUIRED -> Text(stringResource(R.string.hc_update_required))
                HealthConnectAvailability.UNAVAILABLE -> Text(stringResource(R.string.hc_unavailable))
                HealthConnectAvailability.AVAILABLE ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(stringResource(R.string.settings_health_data_purpose))
                        Text(healthDataStatus(uiState))
                    }
            }
        },
        action = if (availability == HealthConnectAvailability.UNAVAILABLE) {
            null
        } else {
            {
                val updateRequired = availability == HealthConnectAvailability.UPDATE_REQUIRED
                val openSettings = uiState.shouldOpenHealthDataSettings
                FilledTonalButton(
                    onClick = when {
                        updateRequired -> onUpdate
                        openSettings -> onOpenSettings
                        else -> onRequest
                    }
                ) {
                    Text(
                        stringResource(
                            when {
                                updateRequired -> R.string.hc_update_btn
                                openSettings -> R.string.hc_open_settings_btn
                                else -> R.string.hc_grant_btn
                            }
                        )
                    )
                }
            }
        }
    )
}

/**
 * 右端に操作ボタンを持つ行。文字を大きくした狭い画面では、ボタンが本文を細い列に押し込んで
 * 1 文字ずつ折り返すので、本文の下（右寄せ）に移す。
 */
@Composable
private fun ActionListItem(
    @DrawableRes icon: Int,
    headline: String,
    supporting: @Composable () -> Unit,
    action: (@Composable () -> Unit)?
) {
    BoxWithConstraints {
        val stacked = action != null && maxWidth < STACKED_ACTION_WIDTH * LocalDensity.current.fontScale
        ListItem(
            leadingContent = { Icon(painterResource(icon), contentDescription = null) },
            headlineContent = { Text(headline) },
            supportingContent = if (stacked) {
                {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        supporting()
                        Box(modifier = Modifier.align(Alignment.End)) { action?.invoke() }
                    }
                }
            } else {
                supporting
            },
            trailingContent = if (stacked) null else action
        )
    }
}

/** 文字の拡大率を掛けたこの幅より狭いと、操作ボタンを本文の下に置く（411dp・文字1.3倍でも本文を優先）。 */
private val STACKED_ACTION_WIDTH = 360.dp

/** 許可の状況を、件数の記号ではなく文で伝える。 */
@Composable
private fun healthDataStatus(uiState: MobileUiState): String {
    val restingBpm = uiState.healthConnectRestingBpm
    return when (uiState.healthDataAccess) {
        HealthDataAccess.ALL -> if (restingBpm != null) {
            stringResource(R.string.settings_health_data_all_with_baseline, restingBpm)
        } else {
            stringResource(R.string.settings_health_data_all)
        }
        HealthDataAccess.PARTIAL -> stringResource(R.string.settings_health_data_partial)
        HealthDataAccess.NONE -> stringResource(
            if (uiState.shouldOpenHealthDataSettings) {
                R.string.hc_denied_recovery
            } else {
                R.string.settings_health_data_none
            }
        )
    }
}

/** 体のサインが本人の気持ちの記録と合っているか。外したサインがあることも隠さない。 */
@Composable
private fun SignalReviewItem(reviews: List<SignalReview>) {
    ListItem(
        leadingContent = { Icon(painterResource(R.drawable.ic_fact_check_rounded), contentDescription = null) },
        headlineContent = { Text(stringResource(R.string.review_title)) },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (reviews.all { it.comparedDays == 0 && it.verdict == SignalVerdict.NOT_ENOUGH }) {
                    val minimum = ReserveReviewRules.MIN_DAYS
                    Text(pluralStringResource(R.plurals.review_no_pairs, minimum, minimum))
                    return@Column
                }
                Text(stringResource(R.string.review_summary))
                reviews.forEach { review ->
                    val name = stringResource(
                        when (review.signal) {
                            ReserveSignal.SLEEP -> R.string.review_signal_sleep
                            ReserveSignal.RESTING -> R.string.review_signal_resting
                            ReserveSignal.HRV -> R.string.review_signal_hrv
                        }
                    )
                    val status = when (review.verdict) {
                        SignalVerdict.NOT_ENOUGH -> if (review.comparedDays < ReserveReviewRules.MIN_DAYS) {
                            stringResource(R.string.review_waiting, review.comparedDays, ReserveReviewRules.MIN_DAYS)
                        } else {
                            stringResource(R.string.review_few_contrast)
                        }
                        SignalVerdict.ONE_SIDED_FEELINGS -> stringResource(R.string.review_one_sided)
                        SignalVerdict.MATCHES -> stringResource(R.string.review_matches)
                        SignalVerdict.UNCLEAR -> stringResource(R.string.review_unclear)
                        SignalVerdict.NOT_MATCHING -> stringResource(R.string.review_not_matching)
                    }
                    Text(stringResource(R.string.review_line, name, status))
                }
            }
        }
    )
}
