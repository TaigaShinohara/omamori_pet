package com.omamoripet.mobile.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.omamoripet.mobile.R
import com.omamoripet.mobile.ui.theme.LocalAnimationsEnabled
import com.omamoripet.shared.model.ONBOARDING_TOTAL_PAGES
import com.omamoripet.shared.model.OnboardingAnalyticsEvent
import com.omamoripet.shared.model.OnboardingAnalyticsTracker
import com.omamoripet.shared.model.OnboardingAnswers
import com.omamoripet.shared.model.OnboardingDeviceStyle
import com.omamoripet.shared.model.OnboardingHapticChoice
import com.omamoripet.shared.model.OnboardingPageRole
import com.omamoripet.shared.model.PraiseSelector
import com.omamoripet.shared.model.PraiseTier
import com.omamoripet.shared.sync.OmamoriJson
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 初回案内の上部。「もどる・窓ドット・スキップ」の 3 つを両端と中央に並べる。
 * 大きな文字の狭い画面で横に入らないときは、ドットを次の段に回す（ボタンの語を欠けさせない）。
 */
@Composable
private fun OnboardingHeader(modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val (back, dots, skip) = measurables.map { it.measure(loose) }
        val width = constraints.maxWidth
        val rest = width - back.width - dots.width - skip.width
        val buttonsHeight = maxOf(back.height, skip.height)
        val oneRow = rest >= 0
        val height = if (oneRow) maxOf(buttonsHeight, dots.height) else buttonsHeight + dots.height
        val rowHeight = if (oneRow) height else buttonsHeight
        layout(width, height) {
            back.placeRelative(0, Alignment.CenterVertically.align(back.height, rowHeight))
            skip.placeRelative(width - skip.width, Alignment.CenterVertically.align(skip.height, rowHeight))
            if (oneRow) {
                val x = (back.width + rest / 2f).roundToInt()
                dots.placeRelative(x, Alignment.CenterVertically.align(dots.height, height))
            } else {
                dots.placeRelative((width - dots.width) / 2, buttonsHeight)
            }
        }
    }
}

@Composable
fun OnboardingScreen(
    analyticsTracker: OnboardingAnalyticsTracker,
    modifier: Modifier = Modifier,
    initialAnswers: OnboardingAnswers = OnboardingAnswers(),
    onFinishToBreathing: (OnboardingAnswers) -> Unit,
    onFinishToHome: (OnboardingAnswers) -> Unit,
    onSkip: (OnboardingAnswers) -> Unit,
    onTryLater: (OnboardingAnswers) -> Unit
) {
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { ONBOARDING_TOTAL_PAGES })
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val animationsEnabled = LocalAnimationsEnabled.current

    var answers by rememberSaveable(stateSaver = Saver<OnboardingAnswers, String>(
        save = { OmamoriJson.encode(it) }, restore = { OmamoriJson.decodeOrNull<OnboardingAnswers>(it) }
    )) { mutableStateOf(initialAnswers) }
    var deviceAnswered by rememberSaveable { mutableStateOf(false) }
    var tryItCompleted by rememberSaveable { mutableStateOf(false) }
    var isAutoTransitioning by remember { mutableStateOf(false) }
    var finishedCleanly by remember { mutableStateOf(false) }
    val praiseSelector = remember { PraiseSelector() }

    val choicePraisePool = listOf(
        stringResource(R.string.ob_praise_choice_1),
        stringResource(R.string.ob_praise_choice_2),
        stringResource(R.string.ob_praise_choice_3)
    )
    val tryPraisePool = listOf(
        stringResource(R.string.ob_praise_try_1),
        stringResource(R.string.ob_praise_try_2),
        stringResource(R.string.ob_praise_try_3)
    )

    val roles = remember { OnboardingPageRole.entries }

    LaunchedEffect(pagerState.currentPage) {
        val idx = pagerState.currentPage
        analyticsTracker.track(
            OnboardingAnalyticsEvent.PageViewed(pageIndex = idx, role = roles[idx])
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            if (!finishedCleanly) {
                val idx = pagerState.currentPage.coerceIn(0, roles.lastIndex)
                analyticsTracker.track(
                    OnboardingAnalyticsEvent.Abandoned(pageIndex = idx, role = roles[idx])
                )
            }
        }
    }

    val currentPage = pagerState.currentPage
    // 質問のページは、答えるまで横に払って先へ進めない
    val isCurrentChoiceBlocked = currentPage == OnboardingPageRole.CHOICE_DEVICE.ordinal && !deviceAnswered

    suspend fun goToPage(target: Int) {
        val clamped = target.coerceIn(0, ONBOARDING_TOTAL_PAGES - 1)
        if (animationsEnabled) {
            pagerState.animateScrollToPage(clamped)
        } else {
            pagerState.scrollToPage(clamped)
        }
    }

    BackHandler(enabled = currentPage > 0) {
        if (!isAutoTransitioning) {
            scope.launch { goToPage(currentPage - 1) }
        }
    }

    fun performSmallAdvance(targetPage: Int) {
        if (isAutoTransitioning) return
        performStandardHaptic(view, PraiseTier.SMALL)
        scope.launch { goToPage(targetPage) }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize()
        ) {
            // 固定ヘッダー：もどる（左） / 窓ドット（中央） / スキップ（右）
            OnboardingHeader(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                Box(modifier = Modifier.widthIn(min = 88.dp), contentAlignment = Alignment.CenterStart) {
                    if (currentPage > 0) {
                        TextButton(
                            onClick = {
                                scope.launch { goToPage(currentPage - 1) }
                            },
                            enabled = !isAutoTransitioning,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(stringResource(R.string.back), maxLines = 1)
                        }
                    }
                }

                OnboardingWindowDots(
                    currentPage = currentPage,
                    totalPages = ONBOARDING_TOTAL_PAGES
                )

                Box(modifier = Modifier.widthIn(min = 88.dp), contentAlignment = Alignment.CenterEnd) {
                    if (currentPage < ONBOARDING_TOTAL_PAGES - 1) {
                        TextButton(
                            onClick = {
                                isAutoTransitioning = false
                                finishedCleanly = true
                                analyticsTracker.track(
                                    OnboardingAnalyticsEvent.Skipped(
                                        pageIndex = currentPage,
                                        role = roles[currentPage]
                                    )
                                )
                                onSkip(answers)
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(stringResource(R.string.ob_skip), maxLines = 1)
                        }
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !isCurrentChoiceBlocked && !isAutoTransitioning,
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
            ) { page ->
                val isCurrent = currentPage == page
                when (page) {
                    0 -> HookPage(
                        isCurrentPage = isCurrent,
                        animationsEnabled = animationsEnabled,
                        onNext = { performSmallAdvance(1) }
                    )
                    1 -> ChoiceQuestionPage(
                        title = stringResource(R.string.ob_p3_title),
                        options = listOf(
                            stringResource(R.string.ob_p3_opt1),
                            stringResource(R.string.ob_p3_opt2),
                            stringResource(R.string.ob_p3_opt3)
                        ),
                        selectedIndex = if (deviceAnswered) answers.deviceStyle.ordinal else null,
                        praisePool = choicePraisePool,
                        praiseSelector = praiseSelector,
                        animationsEnabled = animationsEnabled,
                        onLockChange = { isAutoTransitioning = it },
                        onAnswered = { idx ->
                            answers = answers.copy(deviceStyle = OnboardingDeviceStyle.entries[idx])
                            deviceAnswered = true
                            analyticsTracker.track(
                                OnboardingAnalyticsEvent.QuestionAnswered(1, OnboardingPageRole.CHOICE_DEVICE)
                            )
                        },
                        onAdvance = { scope.launch { goToPage(2) } }
                    )
                    2 -> StepsPage(
                        animationsEnabled = animationsEnabled,
                        onNext = { performSmallAdvance(3) }
                    )
                    3 -> TryItBreathingPage(
                        completed = tryItCompleted,
                        hapticsEnabled = answers.hapticChoice != OnboardingHapticChoice.VISUAL_ONLY,
                        praisePool = tryPraisePool,
                        praiseSelector = praiseSelector,
                        animationsEnabled = animationsEnabled,
                        onLockChange = { isAutoTransitioning = it },
                        onCompletedTry = { tryItCompleted = true },
                        onStartBreathing = {
                            finishedCleanly = true
                            performStandardHaptic(view, PraiseTier.LARGE)
                            analyticsTracker.track(
                                OnboardingAnalyticsEvent.Completed(
                                    pageIndex = 3,
                                    role = OnboardingPageRole.TRY_IT,
                                    startedBreathingDirectly = true
                                )
                            )
                            onFinishToBreathing(answers)
                        },
                        onGoHome = {
                            finishedCleanly = true
                            performStandardHaptic(view, PraiseTier.SMALL)
                            analyticsTracker.track(
                                OnboardingAnalyticsEvent.Completed(
                                    pageIndex = 3,
                                    role = OnboardingPageRole.TRY_IT,
                                    startedBreathingDirectly = false
                                )
                            )
                            onFinishToHome(answers)
                        },
                        onTryLater = {
                            finishedCleanly = true
                            analyticsTracker.track(
                                OnboardingAnalyticsEvent.TryLaterSelected(3, OnboardingPageRole.TRY_IT)
                            )
                            onTryLater(answers)
                        }
                    )
                }
            }
        }
    }
}
