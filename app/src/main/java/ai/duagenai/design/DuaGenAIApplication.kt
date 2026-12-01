package ai.duagenai.design

import ai.duagenai.design.core.di.AppContainer
import ai.duagenai.design.core.di.DefaultAppContainer
import android.app.Application

/**
 * The process-wide [Application], registered in `AndroidManifest.xml`.
 *
 * It only owns the [AppContainer]. Construction is cheap (every dependency in
 * [DefaultAppContainer] is lazy, nothing touches disk or the network here), so
 * `onCreate` is safe under Robolectric, which instantiates this class for every
 * test because the manifest names it. Session restore stays in `MainActivity`.
 */
class DuaGenAIApplication : Application() {

    lateinit var container: AppContainer

    /**
     * [container], or null before [onCreate] has run. Lets a caller fall back
     * instead of throwing `UninitializedPropertyAccessException`.
     */
    val containerOrNull: AppContainer?
        get() = if (::container.isInitialized) container else null

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)
    }
}
