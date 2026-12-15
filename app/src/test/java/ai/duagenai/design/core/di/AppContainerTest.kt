package ai.duagenai.design.core.di

import ai.duagenai.design.DuaGenAIApplication
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.auth.TokenStore
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The Phase 1 manual DI container ([DefaultAppContainer]) and the
 * [DuaGenAIApplication] that owns it.
 *
 * Pins: the manifest's Application boots under Robolectric with a ready
 * container, every getter is a stable app-scoped instance, the session-scoped
 * repositories are rebuilt only when the token changes (the contract
 * `DuaGenAINavHost` had with `remember(sessionToken)`), and the
 * ViewModel factory is usable.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AppContainerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    @After
    fun signOut() {
        TokenStore.token = null
    }

    @Test
    fun `manifest application boots with a default container`() {
        val app = context as DuaGenAIApplication
        assertTrue(app.container is DefaultAppContainer)
        assertSame(app.container, app.containerOrNull)
    }

    @Test
    fun `container initializes cleanly`() {
        val container = DefaultAppContainer(context)
        assertNotNull(container.settingsStore)
        assertNotNull(container.accountDataSource)
        assertNotNull(container.conversationsRepository)
        assertNotNull(container.agentsRepository)
        assertNotNull(container.skillsRepository)
        assertNotNull(container.memoryRepository)
        assertNotNull(container.artifactsRepository)
        assertNotNull(container.viewModelFactory)
    }

    @Test
    fun `every getter returns the same instance on repeated access`() {
        val container = DefaultAppContainer(context)
        assertSame(container.settingsStore, container.settingsStore)
        assertSame(container.accountDataSource, container.accountDataSource)
        assertSame(container.conversationsRepository, container.conversationsRepository)
        assertSame(container.agentsRepository, container.agentsRepository)
        assertSame(container.skillsRepository, container.skillsRepository)
        assertSame(container.memoryRepository, container.memoryRepository)
        assertSame(container.artifactsRepository, container.artifactsRepository)
        assertSame(container.viewModelFactory, container.viewModelFactory)
    }

    @Test
    fun `session repositories are stable per token and rebuilt when it changes`() {
        val container = DefaultAppContainer(context)
        val signedOut = container.conversationsRepository
        val signedOutAgents = container.agentsRepository

        TokenStore.token = "tok-a"
        val signedIn = container.conversationsRepository
        assertNotSame(signedOut, signedIn)
        assertNotSame(signedOutAgents, container.agentsRepository)
        assertSame(signedIn, container.conversationsRepository)

        // App-scoped dependencies do not follow the session.
        val settings = container.settingsStore
        TokenStore.token = null
        assertSame(settings, container.settingsStore)
        assertNotSame(signedIn, container.conversationsRepository)
    }

    @Test
    fun `view model factory creates the chat transcript store`() {
        val container = DefaultAppContainer(context)
        val vm: ViewModel = container.viewModelFactory.create(ChatTranscriptStore::class.java, CreationExtras.Empty)
        assertTrue(vm is ChatTranscriptStore)
    }
}
