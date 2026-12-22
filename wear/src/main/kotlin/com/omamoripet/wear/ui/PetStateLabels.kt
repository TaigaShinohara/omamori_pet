package com.omamoripet.wear.ui

import androidx.annotation.StringRes
import com.omamoripet.shared.model.ActivityLevel
import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.OmamoriState
import com.omamoripet.shared.model.PetHeartRateColor
import com.omamoripet.wear.R

@StringRes
internal fun resolvePetStateLabelRes(
    state: OmamoriState,
    petHeartRateColor: PetHeartRateColor? = null
): Int = when (state) {
    OmamoriState.CALM -> R.string.pet_state_calm
    OmamoriState.ELEVATED_AT_REST -> when (petHeartRateColor) {
        null -> R.string.pet_state_slightly_high
        PetHeartRateColor.YELLOW -> R.string.pet_state_high
        PetHeartRateColor.RED -> R.string.pet_state_very_high
        PetHeartRateColor.PURPLE -> R.string.pet_state_extremely_high
    }
    OmamoriState.BREATHING -> R.string.pet_state_breathing
    OmamoriState.RESTING -> R.string.pet_state_resting
}

/** 心拍の数値に添える、いまの動きの言葉。 */
internal fun resolveMotionLabelRes(motion: MotionState, activity: ActivityLevel?): Int = when {
    motion == MotionState.OFF_BODY -> R.string.off_body
    motion == MotionState.STILL_CONFIRMED -> R.string.still_confirmed
    activity == ActivityLevel.LIGHT -> R.string.motion_light
    activity == ActivityLevel.RECOVERING -> R.string.motion_recovering
    else -> R.string.motion_active
}
