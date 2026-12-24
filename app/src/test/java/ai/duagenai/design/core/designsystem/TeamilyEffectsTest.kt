package ai.duagenai.design.core.designsystem

import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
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
                modifier = Modifier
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
    fun quietLuxuryAmbientGlow_composesInBothThemesAndRespectsReduceMotion() {
        val resolver = compose.activity.contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)

        var reducedGlowModifier: Modifier? = null
        var normalGlowModifier: Modifier? = null

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                normalGlowModifier = Modifier.quietLuxuryAmbientGlow(reduceMotion = false)
                reducedGlowModifier = Modifier.quietLuxuryAmbientGlow(reduceMotion = true)
                Box(modifier = Modifier.size(100.dp).then(normalGlowModifier!!))
            }
            DuaGenAITheme(darkTheme = true) {
                Box(modifier = Modifier.size(100.dp).quietLuxuryAmbientGlow())
            }
        }
        compose.waitForIdle()

        assertEquals(Modifier, reducedGlowModifier)
        assertTrue(normalGlowModifier !== Modifier)
    }
}
