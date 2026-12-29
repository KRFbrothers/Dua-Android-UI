package ai.duagenai.design

import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.SharedPreferencesChatDraftPersistence
import ai.duagenai.design.core.di.AppContainer
import ai.duagenai.design.core.di.DefaultAppContainer
import ai.duagenai.design.core.network.HttpClientProvider
import ai.duagenai.design.core.notifications.DuaNotificationManager
import ai.duagenai.design.feature.agents.ui.AgentsViewModel
import ai.duagenai.design.feature.artifacts.ui.ArtifactsViewModel
import ai.duagenai.design.feature.chat.ui.ChatViewModel
import ai.duagenai.design.feature.computers.ui.ComputersViewModel
import ai.duagenai.design.feature.create.ui.CreateStudioViewModel
import ai.duagenai.design.feature.home.ui.HomeViewModel
import ai.duagenai.design.feature.memory.ui.MemoryViewModel
import ai.duagenai.design.feature.settings.ui.SettingsViewModel
import ai.duagenai.design.nav.AppShellViewModel
import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.res.Resources
import android.os.Bundle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import java.util.concurrent.atomic.AtomicInteger

/**
 * The process-wide [Application], registered in `AndroidManifest.xml`.
 *
 * It only owns the [AppContainer], notification channel registration, and a
 * lightweight started-activity counter. Construction is cheap (every
 * dependency in [DefaultAppContainer] is lazy, nothing touches disk or the
 * network here), so `onCreate` is safe under Robolectric, which instantiates
 * this class for every test because the manifest names it. Session restore
 * and WorkManager scheduling stay in `MainActivity`.
 */
class DuaGenAIApplication : Application() {
    lateinit var container: AppContainer

    private val startedActivities = AtomicInteger(0)

    /** True when no Activity in this process is currently started. */
    val isInBackground: Boolean
        get() = startedActivities.get() <= 0

    /**
     * [container], or null before [onCreate] has run. Lets a caller fall back
     * instead of throwing `UninitializedPropertyAccessException`.
     */
    val containerOrNull: AppContainer?
        get() = if (::container.isInitialized) container else null

    override fun onCreate() {
        super.onCreate()
        appResources = resources
        container = DefaultAppContainer(this)
        HttpClientProvider.bindConnectivity { container.networkMonitor.isOnline.value }
        DuaNotificationManager.ensureChannels(this)
        registerActivityLifecycleCallbacks(
            object : ActivityLifecycleCallbacks {
                override fun onActivityCreated(
                    activity: Activity,
                    savedInstanceState: Bundle?,
                ) = Unit

                override fun onActivityStarted(activity: Activity) {
                    startedActivities.incrementAndGet()
                }

                override fun onActivityResumed(activity: Activity) = Unit

                override fun onActivityPaused(activity: Activity) = Unit

                override fun onActivityStopped(activity: Activity) {
                    startedActivities.updateAndGet { count -> (count - 1).coerceAtLeast(0) }
                }

                override fun onActivitySaveInstanceState(
                    activity: Activity,
                    outState: Bundle,
                ) = Unit

                override fun onActivityDestroyed(activity: Activity) = Unit
            },
        )
    }

    companion object {
        @Volatile
        internal var appResources: Resources? = null
            private set
    }
}

/**
 * The app's one ViewModel factory, with one `initializer` per ViewModel that
 * [ai.duagenai.design.core.di.AppContainer.viewModelFactory] hands out. It lives in the root package,
 * next to [DuaGenAIApplication], because the root and `nav/` are the composition root:
 * `core/` must not import `feature/` (see `PackageBoundaryTest`).
 *
 * ChatTranscriptStore gets app-private SharedPreferences draft persistence; ChatViewModel reads its
 * thread (and any test seam) from CreationExtras, see ChatViewModel.create.
 */
internal fun appViewModelFactory(appContext: Context): ViewModelProvider.Factory =
    viewModelFactory {
        // One initializer per ViewModel. ChatTranscriptStore gets app-private
        // SharedPreferences draft persistence; ChatViewModel reads its thread
        // (and any test seam) from CreationExtras, see ChatViewModel.create.
        initializer {
            ChatTranscriptStore(
                draftPersistence = SharedPreferencesChatDraftPersistence(appContext),
            )
        }
        initializer { ChatViewModel.create(this) }
        initializer { HomeViewModel.create(this) }
        initializer { AgentsViewModel.create(this) }
        initializer { MemoryViewModel.create(this) }
        initializer { ArtifactsViewModel.create(this) }
        initializer { SettingsViewModel.create(this) }
        initializer { ComputersViewModel.create(this) }
        initializer { CreateStudioViewModel.create(this) }
        initializer { AppShellViewModel.create() }
    }
