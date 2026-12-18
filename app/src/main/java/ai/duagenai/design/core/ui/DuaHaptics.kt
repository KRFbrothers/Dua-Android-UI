package ai.duagenai.design.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * Pure Compose haptic feedback helper backed by [LocalHapticFeedback].
 */
@Immutable
class DuaHaptics(private val haptic: HapticFeedback) {
    fun confirm() = haptic.performHapticFeedback(HapticFeedbackType.Confirm)

    fun reject() = haptic.performHapticFeedback(HapticFeedbackType.Reject)

    fun toggleOn() = haptic.performHapticFeedback(HapticFeedbackType.ToggleOn)

    fun toggleOff() = haptic.performHapticFeedback(HapticFeedbackType.ToggleOff)

    fun toggle(checked: Boolean) = if (checked) toggleOn() else toggleOff()

    fun segmentTick() = haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)

    fun virtualKey() = haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)

    fun longPress() = haptic.performHapticFeedback(HapticFeedbackType.LongPress)
}

@Composable
fun rememberDuaHaptics(): DuaHaptics {
    val haptic = LocalHapticFeedback.current
    return remember(haptic) { DuaHaptics(haptic) }
}
