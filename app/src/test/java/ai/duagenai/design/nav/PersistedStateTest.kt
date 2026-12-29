package ai.duagenai.design.nav

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** Unit and regression tests for off-main-thread [rememberPersistedString] hydration and persistence. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class PersistedStateTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `initial composition performs zero main thread reads and zero startup writes when unchanged`() {
        val prefs = RecordingSharedPreferences()
        val spyContext = SpyPrefsContext(compose.activity, prefs)
        val scheduler = TestCoroutineScheduler()
        val ioDispatcher = StandardTestDispatcher(scheduler)
        lateinit var state: MutableState<String>

        compose.setContent {
            CompositionLocalProvider(LocalContext provides spyContext) {
                state =
                    rememberPersistedString(
                        key = "main_channel",
                        default = "",
                        ioDispatcher = ioDispatcher,
                    )
            }
        }

        // Before ioDispatcher runs, initial composition must not touch SharedPreferences at all.
        assertEquals("", state.value)
        assertEquals(0, spyContext.getPrefsCalls.get())
        assertEquals(0, spyContext.mainThreadGetPrefsCalls.get())
        assertEquals(0, prefs.getStringCalls)
        assertEquals(0, prefs.editCalls)

        // Advance IO hydration; unchanged default value must not trigger any write.
        scheduler.advanceUntilIdle()
        compose.waitForIdle()

        assertEquals("", state.value)
        assertEquals(1, spyContext.getPrefsCalls.get())
        assertEquals(1, prefs.getStringCalls)
        assertEquals(0, prefs.editCalls)
        assertEquals(0, prefs.applyCalls)
    }

    @Test
    fun `hydration and persistence execute off the main thread on background dispatcher`() {
        val prefs = RecordingSharedPreferences(initial = mapOf("main_channel" to "ch-bg"))
        val spyContext = SpyPrefsContext(compose.activity, prefs)
        val executor = Executors.newSingleThreadExecutor()
        val bgDispatcher = executor.asCoroutineDispatcher()
        lateinit var state: MutableState<String>

        try {
            compose.setContent {
                CompositionLocalProvider(LocalContext provides spyContext) {
                    state =
                        rememberPersistedString(
                            key = "main_channel",
                            default = "",
                            ioDispatcher = bgDispatcher,
                        )
                }
            }

            compose.waitForIdle()
            executor.submit {}.get(5, TimeUnit.SECONDS)
            compose.waitForIdle()

            assertEquals("ch-bg", state.value)
            assertEquals(0, spyContext.mainThreadGetPrefsCalls.get())
            assertEquals(1, spyContext.getPrefsCalls.get())
            assertEquals(0, prefs.editCalls)

            compose.runOnUiThread { state.value = "ch-next" }
            compose.waitForIdle()
            executor.submit {}.get(5, TimeUnit.SECONDS)
            compose.waitForIdle()

            assertEquals("ch-next", prefs.backing["main_channel"])
            assertEquals(0, spyContext.mainThreadGetPrefsCalls.get())
            assertEquals(1, prefs.editCalls)
        } finally {
            bgDispatcher.close()
            executor.shutdownNow()
        }
    }

    @Test
    fun `async hydration restores saved value without rewriting it back to disk`() {
        val prefs = RecordingSharedPreferences(initial = mapOf("main_channel" to "ch-42"))
        val spyContext = SpyPrefsContext(compose.activity, prefs)
        val scheduler = TestCoroutineScheduler()
        val ioDispatcher = StandardTestDispatcher(scheduler)
        lateinit var state: MutableState<String>

        compose.setContent {
            CompositionLocalProvider(LocalContext provides spyContext) {
                state =
                    rememberPersistedString(
                        key = "main_channel",
                        default = "",
                        ioDispatcher = ioDispatcher,
                    )
            }
        }

        assertEquals("", state.value)
        assertEquals(0, spyContext.getPrefsCalls.get())
        assertEquals(0, prefs.getStringCalls)

        scheduler.advanceUntilIdle()
        compose.waitForIdle()

        assertEquals("ch-42", state.value)
        assertEquals(1, spyContext.getPrefsCalls.get())
        assertEquals(1, prefs.getStringCalls)
        assertEquals(0, prefs.editCalls)
        assertEquals(0, prefs.applyCalls)
    }

    @Test
    fun `caller edit before hydration wins over stale disk value and persists once`() {
        val prefs = RecordingSharedPreferences(initial = mapOf("main_channel" to "stale-ch"))
        val spyContext = SpyPrefsContext(compose.activity, prefs)
        val scheduler = TestCoroutineScheduler()
        val ioDispatcher = StandardTestDispatcher(scheduler)
        lateinit var state: MutableState<String>

        compose.setContent {
            CompositionLocalProvider(LocalContext provides spyContext) {
                state =
                    rememberPersistedString(
                        key = "main_channel",
                        default = "",
                        ioDispatcher = ioDispatcher,
                    )
            }
        }

        compose.runOnUiThread { state.value = "fresh-ch" }
        compose.waitForIdle()

        assertEquals("fresh-ch", state.value)
        assertEquals(0, prefs.editCalls)

        scheduler.advanceUntilIdle()
        compose.waitForIdle()
        scheduler.advanceUntilIdle()
        compose.waitForIdle()

        assertEquals("fresh-ch", state.value)
        assertEquals("fresh-ch", prefs.backing["main_channel"])
        assertEquals(1, prefs.editCalls)
        assertEquals(1, prefs.putStringCalls)
        assertEquals(1, prefs.applyCalls)
    }

    @Test
    fun `clearing to default before hydration wins over stale disk value and removes key`() {
        val prefs = RecordingSharedPreferences(initial = mapOf("main_channel" to "stale-ch"))
        val spyContext = SpyPrefsContext(compose.activity, prefs)
        val scheduler = TestCoroutineScheduler()
        val ioDispatcher = StandardTestDispatcher(scheduler)
        lateinit var state: MutableState<String>

        compose.setContent {
            CompositionLocalProvider(LocalContext provides spyContext) {
                state =
                    rememberPersistedString(
                        key = "main_channel",
                        default = "",
                        ioDispatcher = ioDispatcher,
                    )
            }
        }

        // Mirrors sign-out clearing savedMainChannel.value = "" before disk hydration finishes.
        compose.runOnUiThread { state.value = "" }
        compose.waitForIdle()

        scheduler.advanceUntilIdle()
        compose.waitForIdle()
        scheduler.advanceUntilIdle()
        compose.waitForIdle()

        assertEquals("", state.value)
        assertFalse(prefs.backing.containsKey("main_channel"))
        assertEquals(1, prefs.editCalls)
        assertEquals(1, prefs.removeCalls)
        assertEquals(1, prefs.applyCalls)
    }

    @Test
    fun `updates after hydration persist once per distinct value and remove key on default`() {
        val prefs = RecordingSharedPreferences()
        val spyContext = SpyPrefsContext(compose.activity, prefs)
        val scheduler = TestCoroutineScheduler()
        val ioDispatcher = StandardTestDispatcher(scheduler)
        lateinit var state: MutableState<String>

        compose.setContent {
            CompositionLocalProvider(LocalContext provides spyContext) {
                state =
                    rememberPersistedString(
                        key = "enabled_skills",
                        default = "",
                        ioDispatcher = ioDispatcher,
                    )
            }
        }

        scheduler.advanceUntilIdle()
        compose.waitForIdle()
        assertEquals(0, prefs.editCalls)

        compose.runOnUiThread { state.value = "skill-a,skill-b" }
        compose.waitForIdle()
        scheduler.advanceUntilIdle()
        compose.waitForIdle()

        assertEquals("skill-a,skill-b", prefs.backing["enabled_skills"])
        assertEquals(1, prefs.editCalls)
        assertEquals(1, prefs.putStringCalls)

        // Assigning the same value again must not trigger another write.
        compose.runOnUiThread { state.value = "skill-a,skill-b" }
        compose.waitForIdle()
        scheduler.advanceUntilIdle()
        compose.waitForIdle()

        assertEquals(1, prefs.editCalls)

        // Resetting back to default removes the key once.
        compose.runOnUiThread { state.value = "" }
        compose.waitForIdle()
        scheduler.advanceUntilIdle()
        compose.waitForIdle()

        assertNull(prefs.backing["enabled_skills"])
        assertEquals(2, prefs.editCalls)
        assertEquals(1, prefs.removeCalls)
    }

    @Test
    fun `configuration change preserves hydrated state without rereading disk`() {
        val prefs = RecordingSharedPreferences(initial = mapOf("main_channel" to "ch-initial"))
        val spyContext = SpyPrefsContext(compose.activity, prefs)
        val scheduler = TestCoroutineScheduler()
        val ioDispatcher = StandardTestDispatcher(scheduler)
        val restorationTester = StateRestorationTester(compose)
        lateinit var state: MutableState<String>

        restorationTester.setContent {
            CompositionLocalProvider(LocalContext provides spyContext) {
                state =
                    rememberPersistedString(
                        key = "main_channel",
                        default = "",
                        ioDispatcher = ioDispatcher,
                    )
            }
        }

        scheduler.advanceUntilIdle()
        compose.waitForIdle()
        assertEquals("ch-initial", state.value)
        assertEquals(1, prefs.getStringCalls)

        // Simulate external disk mutation; restoration must keep hydrated in-memory state and skip re-read.
        prefs.backing["main_channel"] = "disk-changed-externally"
        restorationTester.emulateSavedInstanceStateRestore()
        scheduler.advanceUntilIdle()
        compose.waitForIdle()

        assertEquals("ch-initial", state.value)
        assertEquals(1, prefs.getStringCalls)
        assertEquals(0, prefs.editCalls)
    }

    @Test
    fun `broken preferences falls back to default without crashing`() {
        val spyContext = ThrowingPrefsContext(compose.activity)
        val scheduler = TestCoroutineScheduler()
        val ioDispatcher = StandardTestDispatcher(scheduler)
        lateinit var state: MutableState<String>

        compose.setContent {
            CompositionLocalProvider(LocalContext provides spyContext) {
                state =
                    rememberPersistedString(
                        key = "main_channel",
                        default = "fallback",
                        ioDispatcher = ioDispatcher,
                    )
            }
        }

        scheduler.advanceUntilIdle()
        compose.waitForIdle()

        assertEquals("fallback", state.value)
    }

    private class SpyPrefsContext(
        base: Context,
        private val prefs: SharedPreferences,
    ) : ContextWrapper(base) {
        val getPrefsCalls = AtomicInteger(0)
        val mainThreadGetPrefsCalls = AtomicInteger(0)

        override fun getApplicationContext(): Context = this

        override fun getSharedPreferences(
            name: String?,
            mode: Int,
        ): SharedPreferences {
            if (name == LOCAL_UI_STATE_FILE) {
                getPrefsCalls.incrementAndGet()
                if (Looper.myLooper() == Looper.getMainLooper()) {
                    mainThreadGetPrefsCalls.incrementAndGet()
                }
                return prefs
            }
            return super.getSharedPreferences(name, mode)
        }
    }

    private class ThrowingPrefsContext(
        base: Context,
    ) : ContextWrapper(base) {
        override fun getApplicationContext(): Context = this

        override fun getSharedPreferences(
            name: String?,
            mode: Int,
        ): SharedPreferences {
            if (name == LOCAL_UI_STATE_FILE) error("corrupted prefs")
            return super.getSharedPreferences(name, mode)
        }
    }

    private class RecordingSharedPreferences(
        initial: Map<String, String> = emptyMap(),
    ) : SharedPreferences {
        val backing: MutableMap<String, Any?> = java.util.Collections.synchronizedMap(HashMap<String, Any?>(initial))
        var getStringCalls = 0
            private set
        var editCalls = 0
            private set
        var putStringCalls = 0
            private set
        var removeCalls = 0
            private set
        var applyCalls = 0
            private set

        override fun getAll(): MutableMap<String, *> = backing.toMutableMap()

        override fun getString(
            key: String?,
            defValue: String?,
        ): String? {
            getStringCalls++
            return (backing[key] as? String) ?: defValue
        }

        override fun getStringSet(
            key: String?,
            defValues: MutableSet<String>?,
        ): MutableSet<String>? = defValues

        override fun getInt(
            key: String?,
            defValue: Int,
        ): Int = defValue

        override fun getLong(
            key: String?,
            defValue: Long,
        ): Long = defValue

        override fun getFloat(
            key: String?,
            defValue: Float,
        ): Float = defValue

        override fun getBoolean(
            key: String?,
            defValue: Boolean,
        ): Boolean = defValue

        override fun contains(key: String?): Boolean = backing.containsKey(key)

        override fun edit(): SharedPreferences.Editor {
            editCalls++
            return object : SharedPreferences.Editor {
                private val pendingPuts = mutableMapOf<String, String?>()
                private val pendingRemovals = mutableSetOf<String>()

                override fun putString(
                    key: String?,
                    value: String?,
                ): SharedPreferences.Editor {
                    putStringCalls++
                    if (key != null) {
                        pendingRemovals.remove(key)
                        pendingPuts[key] = value
                    }
                    return this
                }

                override fun putStringSet(
                    key: String?,
                    values: MutableSet<String>?,
                ): SharedPreferences.Editor = this

                override fun putInt(
                    key: String?,
                    value: Int,
                ): SharedPreferences.Editor = this

                override fun putLong(
                    key: String?,
                    value: Long,
                ): SharedPreferences.Editor = this

                override fun putFloat(
                    key: String?,
                    value: Float,
                ): SharedPreferences.Editor = this

                override fun putBoolean(
                    key: String?,
                    value: Boolean,
                ): SharedPreferences.Editor = this

                override fun remove(key: String?): SharedPreferences.Editor {
                    removeCalls++
                    if (key != null) {
                        pendingPuts.remove(key)
                        pendingRemovals.add(key)
                    }
                    return this
                }

                override fun clear(): SharedPreferences.Editor {
                    pendingPuts.clear()
                    backing.clear()
                    return this
                }

                override fun commit(): Boolean {
                    flush()
                    return true
                }

                override fun apply() {
                    applyCalls++
                    flush()
                }

                private fun flush() {
                    pendingRemovals.forEach { backing.remove(it) }
                    pendingPuts.forEach { (k, v) -> backing[k] = v }
                }
            }
        }

        override fun registerOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener?,
        ) = Unit

        override fun unregisterOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener?,
        ) = Unit
    }
}
