package com.omamoripet.mobile.data

/** スマホから見た、ウォッチの準備がいまどこまで進んだか。「ウォッチをつなぐ」画面は、この次の一手だけを出す。 */
enum class WatchSetupStep {
    /** まだ確かめていない。 */
    CHECKING,

    /** スマホにつながっているウォッチがない。 */
    PAIR_WATCH,

    /** ウォッチはつながっているが、ウォッチ版が見つからない。 */
    INSTALL_APP,

    /** ウォッチ版はあるが、心拍がまだ届かない（許可していない・手首につけていない）。 */
    ALLOW_ON_WATCH,

    /** ウォッチから実測の心拍が届いている。 */
    CONNECTED
}

/**
 * @param isWatchPaired スマホにつながっているウォッチがあるか。確かめる前は null。
 * @param isAppReachable ウォッチ版に届くか。
 * @param hasLiveHeartRate 実測の心拍がいま届いているか。
 */
fun resolveWatchSetupStep(
    isWatchPaired: Boolean?,
    isAppReachable: Boolean,
    hasLiveHeartRate: Boolean
): WatchSetupStep = when {
    hasLiveHeartRate -> WatchSetupStep.CONNECTED
    isAppReachable -> WatchSetupStep.ALLOW_ON_WATCH
    isWatchPaired == null -> WatchSetupStep.CHECKING
    isWatchPaired -> WatchSetupStep.INSTALL_APP
    else -> WatchSetupStep.PAIR_WATCH
}
