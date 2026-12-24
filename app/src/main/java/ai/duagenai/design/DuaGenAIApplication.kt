package ai.duagenai.design

import ai.duagenai.design.core.di.AppContainer
import ai.duagenai.design.core.di.DefaultAppContainer
import ai.duagenai.design.core.network.HttpClientProvider
import ai.duagenai.design.core.notifications.DuaNotificationManager
import android.app.Activity
import android.app.Application
import android.content.res.Resources
import android.os.Bundle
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
                override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

                override fun onActivityStarted(activity: Activity) {
                    startedActivities.incrementAndGet()
                }

                override fun onActivityResumed(activity: Activity) = Unit

                override fun onActivityPaused(activity: Activity) = Unit

                override fun onActivityStopped(activity: Activity) {
                    startedActivities.updateAndGet { count -> (count - 1).coerceAtLeast(0) }
                }

                override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

                override fun onActivityDestroyed(activity: Activity) = Unit
            }
        )
    }

    companion object {
        @Volatile
        internal var appResources: Resources? = null
            private set
    }
}
