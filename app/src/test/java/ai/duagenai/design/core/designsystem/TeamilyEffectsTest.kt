package ai.duagenai.design.core.designsystem

import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class TeamilyEffectsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun rememberReduceMotion_reactsLiveToSettingChangesAndUnregistersOnDispose() {
        val resolver = compose.activity.contentResolver
        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)

        var mounted by mutableStateOf(true)
        var latestValue: Boolean? = null

        compose.setContent {
            if (mounted) {
                val reduceMotion = rememberReduceMotion()
                latestValue = reduceMotion
                Text(if (reduceMotion) "REDUCED" else "NORMAL")
            }
        }
        compose.waitForIdle()

        assertEquals(false, latestValue)
        compose.onNodeWithText("NORMAL").assertExists()
        assertEquals(1, Shadows.shadowOf(resolver).getContentObservers(uri).size)

        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        resolver.notifyChange(uri, null)
        ShadowLooper.idleMainLooper()
        compose.waitForIdle()

        assertEquals(true, latestValue)
        compose.onNodeWithText("REDUCED").assertExists()

        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        resolver.notifyChange(uri, null)
        ShadowLooper.idleMainLooper()
        compose.waitForIdle()

        assertEquals(false, latestValue)
        compose.onNodeWithText("NORMAL").assertExists()

        mounted = false
        compose.waitForIdle()

        assertTrue(
            "ContentObserver must unregister when leaving composition",
            Shadows.shadowOf(resolver).getContentObservers(uri).isEmpty(),
        )
    }

    @Test
    fun teamilyPressScale_defaultsToRememberReduceMotionAndStaysAtFullScaleWhenEnabled() {
        val resolver = compose.activity.contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)

        val interactionSource = MutableInteractionSource()
        lateinit var scope: CoroutineScope
        var widthPx = 0f

        compose.setContent {
            scope = rememberCoroutineScope()
            Box(
                modifier =
                    Modifier
                        .size(100.dp)
                        .teamilyPressScale(interactionSource = interactionSource)
                        .onGloballyPositioned { coords -> widthPx = coords.boundsInRoot().width },
            )
        }
        compose.waitForIdle()
        val unpressedWidth = widthPx
        assertTrue(unpressedWidth > 0f)

        val press = PressInteraction.Press(Offset.Zero)
        scope.launch { interactionSource.emit(press) }
        compose.waitForIdle()

        assertEquals(unpressedWidth, widthPx, 0.01f)
    }

    @Test
    fun duaAnimatedVisibility_skipsTransitionsWhenAnimatorDurationScaleIsZero() {
        val resolver = compose.activity.contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)

        var visible by mutableStateOf(true)

        compose.setContent {
            Column {
                DuaAnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(500)),
                    exit = fadeOut(tween(500)),
                ) {
                    Text("COLUMN_ITEM")
                }
                Row {
                    DuaAnimatedVisibility(
                        visible = visible,
                        enter = fadeIn(tween(500)),
                        exit = fadeOut(tween(500)),
                    ) {
                        Text("ROW_ITEM")
                    }
                }
                Box {
                    ai.duagenai.design.core.designsystem.DuaAnimatedVisibility(
                        visible = visible,
                        enter = fadeIn(tween(500)),
                        exit = fadeOut(tween(500)),
                    ) {
                        Text("BOX_ITEM")
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("COLUMN_ITEM").assertExists()
        compose.onNodeWithText("ROW_ITEM").assertExists()
        compose.onNodeWithText("BOX_ITEM").assertExists()

        compose.mainClock.autoAdvance = false
        Snapshot.withMutableSnapshot { visible = false }
        compose.mainClock.advanceTimeBy(100L)

        // With reduced motion on, the 500ms exit transition is skipped so nodes are removed immediately.
        compose.onNodeWithText("COLUMN_ITEM").assertDoesNotExist()
        compose.onNodeWithText("ROW_ITEM").assertDoesNotExist()
        compose.onNodeWithText("BOX_ITEM").assertDoesNotExist()

        Snapshot.withMutableSnapshot { visible = true }
        compose.mainClock.advanceTimeBy(100L)

        compose.onNodeWithText("COLUMN_ITEM").assertExists()
        compose.onNodeWithText("ROW_ITEM").assertExists()
        compose.onNodeWithText("BOX_ITEM").assertExists()
    }

    @Test
    fun duaAnimatedVisibility_preservesTransitionsWhenAnimatorDurationScaleIsOne() {
        val resolver = compose.activity.contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)

        var visible by mutableStateOf(true)

        compose.setContent {
            Column {
                DuaAnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(500)),
                    exit = fadeOut(tween(500)),
                ) {
                    Text("COLUMN_ITEM")
                }
                Row {
                    DuaAnimatedVisibility(
                        visible = visible,
                        enter = fadeIn(tween(500)),
                        exit = fadeOut(tween(500)),
                    ) {
                        Text("ROW_ITEM")
                    }
                }
                Box {
                    ai.duagenai.design.core.designsystem.DuaAnimatedVisibility(
                        visible = visible,
                        enter = fadeIn(tween(500)),
                        exit = fadeOut(tween(500)),
                    ) {
                        Text("BOX_ITEM")
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("COLUMN_ITEM").assertExists()
        compose.onNodeWithText("ROW_ITEM").assertExists()
        compose.onNodeWithText("BOX_ITEM").assertExists()

        compose.mainClock.autoAdvance = false
        Snapshot.withMutableSnapshot { visible = false }
        compose.mainClock.advanceTimeBy(100L)

        // Still animating out after 100ms of a 500ms exit transition.
        compose.onNodeWithText("COLUMN_ITEM").assertExists()
        compose.onNodeWithText("ROW_ITEM").assertExists()
        compose.onNodeWithText("BOX_ITEM").assertExists()

        compose.mainClock.advanceTimeBy(600L)

        compose.onNodeWithText("COLUMN_ITEM").assertDoesNotExist()
        compose.onNodeWithText("ROW_ITEM").assertDoesNotExist()
        compose.onNodeWithText("BOX_ITEM").assertDoesNotExist()
    }

    @Test
    fun frostedGlass_skipsHazeEffectWhenOpaqueOrWithoutSource_andAttachesByDefault() {
        val resolver = compose.activity.contentResolver
        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        Settings.Secure.putInt(resolver, "high_text_contrast_enabled", 0)

        var provideSource by mutableStateOf(true)
        var capturedModifier: Modifier = Modifier
        val hazeState = HazeState(initialBlurEnabled = false)

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CompositionLocalProvider(LocalGlassSource provides if (provideSource) hazeState else null) {
                    capturedModifier = Modifier.frostedGlass(CircleShape)
                    Box(modifier = capturedModifier.size(48.dp))
                }
            }
        }
        compose.waitForIdle()

        fun hasHazeElement(modifier: Modifier): Boolean =
            modifier.any { it.javaClass.name.startsWith("dev.chrisbanes.haze.") }

        assertTrue(
            "Default translucent frostedGlass with a source should attach Haze",
            hasHazeElement(capturedModifier),
        )

        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        resolver.notifyChange(uri, null)
        ShadowLooper.idleMainLooper()
        compose.waitForIdle()

        assertFalse(
            "Opaque accessibility glass must skip Haze blur pass",
            hasHazeElement(capturedModifier),
        )

        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        resolver.notifyChange(uri, null)
        ShadowLooper.idleMainLooper()
        provideSource = false
        compose.waitForIdle()

        assertFalse(
            "frostedGlass without a LocalGlassSource must skip Haze",
            hasHazeElement(capturedModifier),
        )
    }
}
