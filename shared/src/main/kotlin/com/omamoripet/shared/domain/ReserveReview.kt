package com.omamoripet.shared.domain

import kotlinx.serialization.Serializable

/** 気持ちの記録と照らし合わせる体のサイン。 */
@Serializable
enum class ReserveSignal {
    SLEEP,
    RESTING,
    HRV
}

/** 気持ちを記録した 1 日分。 */
data class SignalDay(
    /** いつもと比べられたサイン。比べられなかった日は「なし」に数えない。 */
    val measured: Set<ReserveSignal>,
    val present: Set<ReserveSignal>,
    val hardFeeling: Boolean
)

enum class SignalVerdict {
    /** 比べる日がまだ足りない。 */
    NOT_ENOUGH,
    /** サインのある日に、よくない気持ちの記録が多い。 */
    MATCHES,
    /**
     * 記録した日の気持ちが、よくない日かそうでない日のどちらかに偏っていて比べられない。数え続ける。
     * つらいときだけ記録していると、サインのある日もない日も「よくない」ばかりになり、差が出ないため。
     */
    ONE_SIDED_FEELINGS,
    /** どちらとも言えない。数え続ける。 */
    UNCLEAR,
    /** サインのある日に、よくない気持ちの記録が多くない。数えない。 */
    NOT_MATCHING
}

data class SignalReview(
    val signal: ReserveSignal,
    val verdict: SignalVerdict,
    /** 比べられた日数。 */
    val comparedDays: Int
)

/**
 * サインが本人の記録と合っているかを、「サインのある日」と「ない日」のよくない気持ちの割合で比べる。
 * 少ない日数では偶然の偏りが大きいので、サインを外す判断は [MIN_DAYS_TO_EXCLUDE] 日から行う。
 * よくない日とそうでない日の両方が [MIN_DAYS_PER_GROUP] 日以上ないと、割合の差は記録の付け方で決まってしまうので比べない。
 * 数値は仮置きで、統計的な有意性を保証するものではない。
 */
object ReserveReviewRules {
    const val MIN_DAYS = 14
    const val MIN_DAYS_TO_EXCLUDE = 28
    const val MIN_DAYS_PER_GROUP = 5
    private const val MATCH_GAP = 0.15

    fun review(days: List<SignalDay>): List<SignalReview> = ReserveSignal.entries.map { signal ->
        val compared = days.filter { signal in it.measured }
        val (with, without) = compared.partition { signal in it.present }
        val hardDays = compared.count { it.hardFeeling }
        val verdict = if (compared.size < MIN_DAYS || minOf(with.size, without.size) < MIN_DAYS_PER_GROUP) {
            SignalVerdict.NOT_ENOUGH
        } else if (minOf(hardDays, compared.size - hardDays) < MIN_DAYS_PER_GROUP) {
            SignalVerdict.ONE_SIDED_FEELINGS
        } else {
            val gap = hardRate(with) - hardRate(without)
            when {
                gap >= MATCH_GAP -> SignalVerdict.MATCHES
                gap <= 0.0 && compared.size >= MIN_DAYS_TO_EXCLUDE -> SignalVerdict.NOT_MATCHING
                else -> SignalVerdict.UNCLEAR
            }
        }
        SignalReview(signal, verdict, compared.size)
    }

    private fun hardRate(days: List<SignalDay>): Double = days.count { it.hardFeeling }.toDouble() / days.size
}
