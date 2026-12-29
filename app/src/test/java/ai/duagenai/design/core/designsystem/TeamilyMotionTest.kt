package ai.duagenai.design.core.designsystem

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.TweenSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [TeamilyMotion.tweenOrSnap] is the shared reduce-motion helper used by
 * the Home section-header chevron (and available to other tweens). When
 * reduce-motion is on it must be a snap, not a shortened tween.
 */
class TeamilyMotionTest {
    @Test
    fun tweenOrSnap_isSnap_whenReduceMotionIsOn() {
        val spec =
            TeamilyMotion.tweenOrSnap<Float>(
                reduceMotion = true,
                durationMillis = 250,
            )
        assertTrue(
            "reduce-motion must skip the tween entirely, not shorten it",
            spec is SnapSpec,
        )
        assertEquals(0, (spec as SnapSpec).delay)
    }

    @Test
    fun tweenOrSnap_keepsTheGivenDuration_whenMotionIsAllowed() {
        val spec =
            TeamilyMotion.tweenOrSnap<Float>(
                reduceMotion = false,
                durationMillis = TeamilyMotion.DURATION_SMALL,
            )
        assertTrue(spec is TweenSpec)
        assertEquals(TeamilyMotion.DURATION_SMALL, (spec as TweenSpec).durationMillis)
    }
}
