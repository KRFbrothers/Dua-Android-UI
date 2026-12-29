package ai.duagenai.design.nav

import ai.duagenai.design.core.data.ChatChannel
import ai.duagenai.design.core.data.ChatChannelsRepository
import ai.duagenai.design.core.data.InMemoryChatChannelsDataSource
import ai.duagenai.design.core.data.NewChatChannel
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.feature.home.ui.MainChatLoad
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppShellViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        store.clear()
        Dispatchers.resetMain()
    }

    private fun createViewModel(
        sessionExpiredEvents: MutableSharedFlow<Unit> = MutableSharedFlow(extraBufferCapacity = 4),
        tasksAttention: MutableStateFlow<Boolean> = MutableStateFlow(false),
        fetchTasks: suspend () -> List<DuaTask> = { emptyList() },
        updateTaskAttention: (List<DuaTask>) -> Unit = {},
        clearTaskAttention: () -> Unit = {},
    ): AppShellViewModel {
        val factory =
            viewModelFactory {
                initializer {
                    AppShellViewModel(
                        sessionExpiredEvents = sessionExpiredEvents,
                        tasksAttention = tasksAttention,
                        fetchTasks = fetchTasks,
                        updateTaskAttention = updateTaskAttention,
                        clearTaskAttention = clearTaskAttention,
                    )
                }
            }
        return ViewModelProvider(store, factory)[AppShellViewModel::class.java]
    }

    @Test
    fun onSessionChangedDoesNotWipeOnInitialSessionButWipesOnSignOutAndAccountSwitch() =
        runTest(dispatcher) {
            val wipedTokens = mutableListOf<Boolean>()
            var localClears = 0
            val vm = createViewModel()

            // Initial signed-in session should not trigger a wipe.
            vm.onSessionChanged(
                sessionKey = "user-a",
                clearLocalUiState = { localClears += 1 },
                wipeLocalAccountData = { wipedTokens += it },
            )
            assertEquals(0, localClears)
            assertTrue(wipedTokens.isEmpty())

            // Account switch: wipes local data but keeps the new session token (clearToken = false).
            vm.onSessionChanged(
                sessionKey = "user-b",
                clearLocalUiState = { localClears += 1 },
                wipeLocalAccountData = { wipedTokens += it },
            )
            assertEquals(1, localClears)
            assertEquals(listOf(false), wipedTokens)

            // Sign-out: wipes local data and clears the token (clearToken = true).
            vm.onSessionChanged(
                sessionKey = null,
                clearLocalUiState = { localClears += 1 },
                wipeLocalAccountData = { wipedTokens += it },
            )
            assertEquals(2, localClears)
            assertEquals(listOf(false, true), wipedTokens)
        }

    @Test
    fun clearAccountSessionRunsLocalUiClearBeforeWipe() =
        runTest(dispatcher) {
            val order = mutableListOf<String>()
            val vm = createViewModel()

            vm.clearAccountSession(
                clearToken = true,
                clearLocalUiState = { order += "ui" },
                wipeLocalAccountData = { clearToken -> order += "wipe:$clearToken" },
            )

            assertEquals(listOf("ui", "wipe:true"), order)
        }

    @Test
    fun sessionExpiredEmitsShowEventAndSignInDismissesIt() =
        runTest(dispatcher) {
            val expiredFlow = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
            val vm = createViewModel(sessionExpiredEvents = expiredFlow)
            val received = mutableListOf<AppShellEvent>()
            val job = launch { vm.events.collect { received += it } }
            advanceUntilIdle()

            expiredFlow.emit(Unit)
            advanceUntilIdle()
            assertTrue(vm.uiState.value.sessionExpiredVisible)
            assertEquals(listOf(AppShellEvent.ShowSessionExpired), received)

            vm.onSessionChanged(
                sessionKey = "user-a",
                clearLocalUiState = {},
                wipeLocalAccountData = {},
            )
            advanceUntilIdle()
            assertFalse(vm.uiState.value.sessionExpiredVisible)
            assertEquals(
                listOf(AppShellEvent.ShowSessionExpired, AppShellEvent.DismissSessionExpired),
                received,
            )

            job.cancel()
        }

    @Test
    fun refreshTaskAttentionUpdatesWhenSignedInClearsWhenSignedOutAndIgnoresNonFatalErrors() =
        runTest(dispatcher) {
            val sampleTask =
                DuaTask(
                    id = "t1",
                    title = "Review spec",
                    state = DuaTaskState.Queued,
                    createdAtMs = 1_000L,
                )
            var cleared = 0
            val updated = mutableListOf<List<DuaTask>>()
            var shouldFail = false
            val vm =
                createViewModel(
                    fetchTasks = {
                        if (shouldFail) throw IllegalStateException("offline")
                        listOf(sampleTask)
                    },
                    updateTaskAttention = { updated += it },
                    clearTaskAttention = { cleared += 1 },
                )

            vm.refreshTaskAttention(sessionKey = null)
            assertEquals(1, cleared)
            assertTrue(updated.isEmpty())

            vm.refreshTaskAttention(sessionKey = "user-a")
            assertEquals(1, updated.size)
            assertEquals(listOf(sampleTask), updated.single())

            shouldFail = true
            vm.refreshTaskAttention(sessionKey = "user-a")
            assertEquals(1, updated.size)
        }

    @Test(expected = CancellationException::class)
    fun refreshTaskAttentionRethrowsCancellationException() =
        runTest(dispatcher) {
            val vm =
                createViewModel(
                    fetchTasks = { throw CancellationException("cancelled") },
                )
            vm.refreshTaskAttention(sessionKey = "user-a")
        }

    @Test
    fun resolveMainChatKeyAndLoadFollowEverythingChannelAndPersistedFallback() {
        val vm = createViewModel()
        val everything = ChatChannel(id = "ev-1", title = "Everything", everything = true)
        val blankTitleEverything = ChatChannel(id = "ev-2", title = "   ", everything = true)

        assertEquals(
            DuaNavKey.Chat(chatId = "dua-ev-1", title = "Everything"),
            vm.resolveMainChatKey(
                channels = listOf(everything),
                savedMainChannelId = "old",
                sessionKey = "user-a",
                defaultTitle = "Fallback",
            ),
        )
        assertEquals(
            DuaNavKey.Chat(chatId = "dua-ev-2", title = "Fallback"),
            vm.resolveMainChatKey(
                channels = listOf(blankTitleEverything),
                savedMainChannelId = "",
                sessionKey = "user-a",
                defaultTitle = "Fallback",
            ),
        )
        assertEquals(
            DuaNavKey.Chat(chatId = "dua-cached", title = "Fallback"),
            vm.resolveMainChatKey(
                channels = emptyList(),
                savedMainChannelId = "cached",
                sessionKey = "user-a",
                defaultTitle = "Fallback",
            ),
        )
        assertNull(
            vm.resolveMainChatKey(
                channels = emptyList(),
                savedMainChannelId = "cached",
                sessionKey = null,
                defaultTitle = "Fallback",
            ),
        )

        assertEquals(MainChatLoad.SignedOut, vm.resolveMainChatLoad(sessionKey = null, channelsLoadEnded = false))
        assertEquals(MainChatLoad.Loading, vm.resolveMainChatLoad(sessionKey = "user-a", channelsLoadEnded = false))
        assertEquals(MainChatLoad.Failed, vm.resolveMainChatLoad(sessionKey = "user-a", channelsLoadEnded = true))
    }

    @Test
    fun createChannelEmitsOpenChannelOnSuccessAndSetsFailedOnNull() =
        runTest(dispatcher) {
            val vm = createViewModel()
            val received = mutableListOf<AppShellEvent>()
            val job = launch { vm.events.collect { received += it } }

            vm.openNewChannelDialog()
            assertTrue(vm.uiState.value.newChannelOpen)
            assertFalse(vm.uiState.value.newChannelFailed)

            val failingRepo = ChatChannelsRepository(dataSource = null)
            vm.createChannel(failingRepo, NewChatChannel(title = "Design"))
            advanceUntilIdle()
            assertTrue(vm.uiState.value.newChannelOpen)
            assertFalse(vm.uiState.value.newChannelSaving)
            assertTrue(vm.uiState.value.newChannelFailed)
            assertTrue(received.isEmpty())

            val succeedingRepo = ChatChannelsRepository(InMemoryChatChannelsDataSource())
            vm.createChannel(succeedingRepo, NewChatChannel(title = "Design"))
            advanceUntilIdle()
            assertFalse(vm.uiState.value.newChannelOpen)
            assertFalse(vm.uiState.value.newChannelSaving)
            assertFalse(vm.uiState.value.newChannelFailed)
            val openEvent = received.single() as AppShellEvent.OpenChannel
            assertEquals("Design", openEvent.channel.title)

            job.cancel()
        }

    @Test
    fun onConnectivityChangedTriggersResumeOnlyOnOfflineToOnlineWhileSignedIn() {
        val vm = createViewModel()
        var resumes = 0

        // Staying online never triggers resume.
        vm.onConnectivityChanged(isOnline = true, sessionKey = "user-a") { resumes += 1 }
        assertEquals(0, resumes)

        // Going offline then back online while signed out does not trigger resume.
        vm.onConnectivityChanged(isOnline = false, sessionKey = null) { resumes += 1 }
        vm.onConnectivityChanged(isOnline = true, sessionKey = null) { resumes += 1 }
        assertEquals(0, resumes)

        // Going offline then back online while signed in triggers resume once.
        vm.onConnectivityChanged(isOnline = false, sessionKey = "user-a") { resumes += 1 }
        vm.onConnectivityChanged(isOnline = true, sessionKey = "user-a") { resumes += 1 }
        vm.onConnectivityChanged(isOnline = true, sessionKey = "user-a") { resumes += 1 }
        assertEquals(1, resumes)
    }
}
