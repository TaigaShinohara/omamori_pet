package com.omamoripet.shared.model

import kotlinx.serialization.Serializable

const val CURRENT_ONBOARDING_VERSION = 1
const val ONBOARDING_TOTAL_PAGES = 15

@Serializable
enum class OnboardingConcern {
    CALM_DOWN,
    LEARN_BASELINE,
    UNDECIDED
}

@Serializable
enum class OnboardingDeviceStyle {
    HAS_WATCH,
    PHONE_ONLY,
    UNDECIDED
}

@Serializable
enum class OnboardingHapticChoice {
    WITH_HAPTICS,
    VISUAL_ONLY,
    UNDECIDED
}

@Serializable
data class OnboardingAnswers(
    val concern: OnboardingConcern = OnboardingConcern.UNDECIDED,
    val deviceStyle: OnboardingDeviceStyle = OnboardingDeviceStyle.UNDECIDED,
    val hapticChoice: OnboardingHapticChoice = OnboardingHapticChoice.UNDECIDED
)

enum class OnboardingValuePriority {
    WATCH_FILTER_FIRST,
    PHONE_BREATH_FIRST,
    FEELING_WEEK_FIRST
}

/**
 * 価値のページに出す 1 枚を、まず悩み（1 問目）で選び、悩みが端末に左右される場合だけ端末（2 問目）で分ける。
 * 「いつもの落ち着きを知りたい」人には、気持ちを残して 7 日分を見渡せる価値を見せる。
 */
fun resolveValuePriority(answers: OnboardingAnswers): OnboardingValuePriority =
    when {
        answers.concern == OnboardingConcern.LEARN_BASELINE -> OnboardingValuePriority.FEELING_WEEK_FIRST
        answers.deviceStyle == OnboardingDeviceStyle.HAS_WATCH -> OnboardingValuePriority.WATCH_FILTER_FIRST
        else -> OnboardingValuePriority.PHONE_BREATH_FIRST
    }

data class WindowDotsState(
    val windowStart: Int,
    val windowCount: Int,
    val activeOffsetInWindow: Int,
    val hasMoreBefore: Boolean,
    val hasMoreAfter: Boolean,
    val isCompletedPage: Boolean
)

/**
 * 窓ドット進捗の状態を計算する（最大5ドット表示、総ページ数を直接数えさせない）。
 */
fun computeWindowDotsState(
    currentPage: Int,
    totalPages: Int = ONBOARDING_TOTAL_PAGES,
    maxVisibleDots: Int = 5
): WindowDotsState {
    require(totalPages >= 1) { "totalPages must be >= 1" }
    require(maxVisibleDots >= 1) { "maxVisibleDots must be >= 1" }
    val clampedPage = currentPage.coerceIn(0, totalPages - 1)
    val windowCount = minOf(maxVisibleDots, totalPages)
    val maxStart = (totalPages - windowCount).coerceAtLeast(0)
    val windowStart = (clampedPage - 2).coerceIn(0, maxStart)
    return WindowDotsState(
        windowStart = windowStart,
        windowCount = windowCount,
        activeOffsetInWindow = clampedPage - windowStart,
        hasMoreBefore = windowStart > 0,
        hasMoreAfter = (windowStart + windowCount) < totalPages,
        isCompletedPage = clampedPage == totalPages - 1
    )
}

/** 窓ドット 1 つ分の描画位置と大きさ（単位は dp）。 */
data class WindowDotSpec(
    val page: Int,
    val xDp: Float,
    val widthDp: Float,
    val heightDp: Float,
    val visible: Boolean,
    val active: Boolean
)

const val WINDOW_DOT_GAP_DP = 6f
const val WINDOW_DOT_SIZE_DP = 8f
const val WINDOW_DOT_ACTIVE_WIDTH_DP = 22f
const val WINDOW_DOT_EDGE_SIZE_DP = 5f
const val WINDOW_DOT_COMPLETED_WIDTH_DP = 10f

/** 窓ドットを並べる帯の幅。窓の中身はこの幅の中央に寄せる。 */
const val WINDOW_DOTS_TRACK_WIDTH_DP =
    WINDOW_DOT_ACTIVE_WIDTH_DP + 4 * WINDOW_DOT_SIZE_DP + 4 * WINDOW_DOT_GAP_DP

/**
 * 全ページ分のドットの位置を返す。窓の外のドットも窓のすぐ外側に並べて透明にしておくので、
 * 窓がずれるページでは帯全体が横へ流れ、どのページ送りでもドットが動いて見える。
 */
fun computeWindowDotLayout(
    currentPage: Int,
    totalPages: Int = ONBOARDING_TOTAL_PAGES,
    maxVisibleDots: Int = 5
): List<WindowDotSpec> {
    val state = computeWindowDotsState(currentPage, totalPages, maxVisibleDots)
    val activePage = state.windowStart + state.activeOffsetInWindow
    val windowEnd = state.windowStart + state.windowCount

    fun sizeInWindow(page: Int): Pair<Float, Float> {
        val offset = page - state.windowStart
        val isActive = page == activePage
        val isEdgeReduced = (offset == 0 && state.hasMoreBefore && !isActive) ||
            (offset == state.windowCount - 1 && state.hasMoreAfter && !isActive)
        return when {
            state.isCompletedPage -> WINDOW_DOT_COMPLETED_WIDTH_DP to WINDOW_DOT_SIZE_DP
            isActive -> WINDOW_DOT_ACTIVE_WIDTH_DP to WINDOW_DOT_SIZE_DP
            isEdgeReduced -> WINDOW_DOT_EDGE_SIZE_DP to WINDOW_DOT_EDGE_SIZE_DP
            else -> WINDOW_DOT_SIZE_DP to WINDOW_DOT_SIZE_DP
        }
    }

    val windowSizes = (state.windowStart until windowEnd).map(::sizeInWindow)
    val windowWidth = windowSizes.sumOf { it.first.toDouble() }.toFloat() +
        WINDOW_DOT_GAP_DP * (state.windowCount - 1)
    val startX = ((WINDOW_DOTS_TRACK_WIDTH_DP - windowWidth) / 2f).coerceAtLeast(0f)
    val outsidePitch = WINDOW_DOT_EDGE_SIZE_DP + WINDOW_DOT_GAP_DP

    val xs = FloatArray(totalPages)
    var cursor = startX
    for ((index, page) in (state.windowStart until windowEnd).withIndex()) {
        xs[page] = cursor
        cursor += windowSizes[index].first + WINDOW_DOT_GAP_DP
    }
    for (page in 0 until state.windowStart) {
        xs[page] = startX - (state.windowStart - page) * outsidePitch
    }
    for (page in windowEnd until totalPages) {
        xs[page] = cursor + (page - windowEnd) * outsidePitch
    }

    return (0 until totalPages).map { page ->
        val inWindow = page in state.windowStart until windowEnd
        val (width, height) = if (inWindow) {
            sizeInWindow(page)
        } else {
            WINDOW_DOT_EDGE_SIZE_DP to WINDOW_DOT_EDGE_SIZE_DP
        }
        WindowDotSpec(
            page = page,
            xDp = xs[page],
            widthDp = width,
            heightDp = height,
            visible = inWindow,
            active = page == activePage
        )
    }
}

enum class PraiseTier {
    SMALL,
    MEDIUM,
    LARGE
}

/**
 * 段階別に称賛文を選択し、同じ文の連続表示を防ぐ。
 */
class PraiseSelector {
    private val lastIndexByTier = mutableMapOf<PraiseTier, Int>()

    fun nextIndex(tier: PraiseTier, poolSize: Int): Int {
        require(poolSize >= 1) { "poolSize must be >= 1" }
        if (poolSize == 1) return 0
        val prev = lastIndexByTier[tier]
        val next = if (prev == null) 0 else (prev + 1) % poolSize
        lastIndexByTier[tier] = next
        return next
    }
}

enum class OnboardingPageRole {
    HOOK,
    CHOICE_CONCERN,
    CHOICE_DEVICE,
    MATCH_DECLARATION,
    IDENTITY,
    VALUE,
    CHOICE_HAPTICS,
    HAPTICS_RESULT,
    STEP_1,
    STEP_2,
    STEP_3,
    TRY_IT,
    TRY_RESULT,
    EXPECTATION,
    CONNECT
}

sealed interface OnboardingAnalyticsEvent {
    val pageIndex: Int
    val role: OnboardingPageRole

    data class PageViewed(
        override val pageIndex: Int,
        override val role: OnboardingPageRole
    ) : OnboardingAnalyticsEvent

    data class QuestionAnswered(
        override val pageIndex: Int,
        override val role: OnboardingPageRole
    ) : OnboardingAnalyticsEvent

    data class Skipped(
        override val pageIndex: Int,
        override val role: OnboardingPageRole
    ) : OnboardingAnalyticsEvent

    data class Abandoned(
        override val pageIndex: Int,
        override val role: OnboardingPageRole
    ) : OnboardingAnalyticsEvent

    data class TryLaterSelected(
        override val pageIndex: Int,
        override val role: OnboardingPageRole
    ) : OnboardingAnalyticsEvent

    data class Completed(
        override val pageIndex: Int,
        override val role: OnboardingPageRole,
        val startedBreathingDirectly: Boolean
    ) : OnboardingAnalyticsEvent
}

/**
 * 非 PII のオンボーディング計測トラッカー。
 * 悩みや健康状態を表す回答テキストや端末識別子は記録しない。
 */
class OnboardingAnalyticsTracker(
    private val sink: (OnboardingAnalyticsEvent) -> Unit = {}
) {
    private val _events = mutableListOf<OnboardingAnalyticsEvent>()
    val events: List<OnboardingAnalyticsEvent> get() = _events

    fun track(event: OnboardingAnalyticsEvent) {
        _events += event
        sink(event)
    }
}
