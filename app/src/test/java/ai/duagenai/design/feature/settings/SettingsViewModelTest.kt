package ai.duagenai.design.feature.settings

import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.HttpTransport
import ai.duagenai.design.core.network.JsonHttpClient
import ai.duagenai.design.core.data.RemoteAccountDataSource
import ai.duagenai.design.core.data.SettingsRepository
import ai.duagenai.design.core.data.SettingsStore
import ai.duagenai.design.core.model.NotificationSetting
import ai.duagenai.design.core.model.ThemeMode
import ai.duagenai.design.core.model.defaultNotificationState
import android.graphics.Bitmap
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException as CE
import ai.duagenai.design.feature.settings.ui.SettingsUiEvent
import ai.duagenai.design.feature.settings.ui.SettingsViewModel

/**
 * Theme update, notification toggles, and safe error handling for
 * [SettingsViewModel], against an in-memory [SettingsRepository].
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setMain() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun reset() {
        Dispatchers.resetMain()
    }

    @Test
    fun setThemeModeUpdatesUiState() = runTest(dispatcher) {
        val repo = FakeSettingsRepository()
        val vm = SettingsViewModel(initialSettings = repo)
        advanceUntilIdle()
        assertEquals(ThemeMode.System, vm.uiState.value.themeMode)
        assertEquals("System default", vm.uiState.value.themeModeLabel)

        vm.setThemeMode(ThemeMode.Dark)
        advanceUntilIdle()
        assertEquals(ThemeMode.Dark, vm.uiState.value.themeMode)
        assertEquals("Dark", vm.uiState.value.themeModeLabel)
        assertEquals(ThemeMode.Dark, repo.themeMode.value)
    }

    @Test
    fun setNotificationTogglesTheMapAndSummary() = runTest(dispatcher) {
        val repo = FakeSettingsRepository()
        val vm = SettingsViewModel(initialSettings = repo)
        advanceUntilIdle()
        assertEquals("2 of 3 on", vm.uiState.value.notificationsLabel)
        assertEquals(true, vm.uiState.value.notifications[NotificationSetting.Push])

        vm.setNotification(NotificationSetting.Push, false)
        advanceUntilIdle()
        assertEquals(false, vm.uiState.value.notifications[NotificationSetting.Push])
        assertEquals("1 of 3 on", vm.uiState.value.notificationsLabel)

        vm.setNotification(NotificationSetting.WeeklySummary, true)
        advanceUntilIdle()
        assertEquals("2 of 3 on", vm.uiState.value.notificationsLabel)
    }

    @Test
    fun writeErrorEmitsShowMessageAndRethrowsCancellation() = runTest(dispatcher) {
        val repo = FakeSettingsRepository()
        repo.failNextWrite = IllegalStateException("theme write failed")
        val vm = SettingsViewModel(initialSettings = repo)
        advanceUntilIdle()

        val received = mutableListOf<SettingsUiEvent>()
        val collector = backgroundScope.launch { vm.events.collect { received.add(it) } }
        advanceUntilIdle()

        vm.setThemeMode(ThemeMode.Light)
        advanceUntilIdle()
        assertEquals(listOf(SettingsUiEvent.ShowMessage("theme write failed")), received)
        assertEquals(ThemeMode.System, vm.uiState.value.themeMode)

        // saveProfilePhotoFromUri rethrows CancellationException instead of
        // swallowing it or mapping it to a message.
        repo.failPhoto = CE("cancelled photo")
        var thrown: Throwable? = null
        try {
            vm.saveProfilePhotoFromUri(Uri.parse("content://test/photo"))
        } catch (e: CE) {
            thrown = e
        }
        assertTrue("CancellationException must be rethrown", thrown is CE)
        collector.cancel()
    }

    @Test
    fun clearCacheWritesThePostClearValue() = runTest(dispatcher) {
        val repo = FakeSettingsRepository(used = 3.2)
        val vm = SettingsViewModel(initialSettings = repo)
        advanceUntilIdle()
        assertEquals("3.2 GB of 15 GB", vm.uiState.value.storageLabel)
        vm.clearCache()
        advanceUntilIdle()
        assertEquals(SettingsStore.CLEARED_STORAGE_USED_GB, vm.uiState.value.storageUsedGb, 0.0)
        assertEquals("0.4 GB of 15 GB", vm.uiState.value.storageLabel)
    }

    @Test
    fun profileFieldsHydrateFromRemoteAndSyncOnEdit() = runTest(dispatcher) {
        ApiConfig.overrideBaseUrl = "https://api.example"
        val requests = mutableListOf<Triple<String, String, String?>>()
        val transport = object : HttpTransport {
            override fun execute(method: String, url: String, body: String?, token: String?): String {
                requests += Triple(method, url, body)
                return when {
                    url.endsWith("/api/account/session") -> """
                        {
                          "user": {
                            "id": "u-1",
                            "displayName": "Dua Friend",
                            "about": "Remote bio",
                            "username": "duafriend",
                            "location": "Mumbai",
                            "gender": "Female",
                            "tags": ["android", "ai"]
                          }
                        }
                    """.trimIndent()
                    url.endsWith("/api/account/profile") -> """{"user":{"id":"u-1","location":"Pune","tags":["kotlin","ui"]}}"""
                    else -> """{"ok":true}"""
                }
            }
        }
        val remoteAccount = RemoteAccountDataSource(
            client = JsonHttpClient(transport = transport, tokenProvider = { "tok" }),
            ioDispatcher = dispatcher,
        )
        val repo = FakeSettingsRepository()
        val vm = SettingsViewModel(
            initialSettings = repo,
            initialAccount = remoteAccount,
            initialIsSignedIn = { true },
        )
        advanceUntilIdle()

        vm.hydrateRemoteProfile()
        advanceUntilIdle()

        assertEquals("Mumbai", vm.uiState.value.profileLocation)
        assertEquals("Female", vm.uiState.value.profileGender)
        assertEquals("android, ai", vm.uiState.value.profileTags)

        vm.setProfileLocation("Pune", "sync failed")
        vm.setProfileTags("kotlin, ui", "sync failed")
        advanceUntilIdle()

        assertEquals("Pune", repo.profileLocation.value)
        assertEquals("kotlin, ui", repo.profileTags.value)
        assertTrue(requests.any { it.first == "PUT" && it.second.endsWith("/api/account/profile") })
    }
}

private class FakeSettingsRepository(
    used: Double = SettingsStore.DEFAULT_STORAGE_USED_GB,
    total: Double = SettingsStore.DEFAULT_STORAGE_TOTAL_GB,
) : SettingsRepository {
    var failNextWrite: Throwable? = null
    var failPhoto: Throwable? = null
    val writes = AtomicInteger(0)

    override val themeMode = MutableStateFlow(ThemeMode.System)
    override val storageUsedGb = MutableStateFlow(used)
    override val storageTotalGb = MutableStateFlow(total)
    override val notifications = MutableStateFlow(defaultNotificationState)
    override val profilePhotoPath = MutableStateFlow<String?>(null)
    override val profilePhotoVersion = MutableStateFlow(0L)
    override val profileName = MutableStateFlow("")
    override val profileAbout = MutableStateFlow("")
    override val profileUsername = MutableStateFlow("")
    override val profilePhone = MutableStateFlow("")
    override val profileLinks = MutableStateFlow("")
    override val profileLocation = MutableStateFlow("")
    override val profileGender = MutableStateFlow("")
    override val profileTags = MutableStateFlow("")
    override val mutedAgents = MutableStateFlow<Set<String>>(emptySet())
    override val pinnedAgents = MutableStateFlow<Set<String>>(emptySet())

    private fun throwIfNeeded() {
        val next = failNextWrite
        failNextWrite = null
        if (next != null) throw next
        writes.incrementAndGet()
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        throwIfNeeded()
        themeMode.value = mode
    }
    override suspend fun setStorageUsedGb(value: Double) {
        throwIfNeeded()
        storageUsedGb.value = value
    }
    override suspend fun setNotification(setting: NotificationSetting, enabled: Boolean) {
        throwIfNeeded()
        notifications.value = notifications.value + (setting to enabled)
    }
    override suspend fun setProfileName(value: String) { throwIfNeeded(); profileName.value = value }
    override suspend fun setProfileAbout(value: String) { throwIfNeeded(); profileAbout.value = value }
    override suspend fun setProfileUsername(value: String) { throwIfNeeded(); profileUsername.value = value }
    override suspend fun setProfilePhone(value: String) { throwIfNeeded(); profilePhone.value = value }
    override suspend fun setProfileLinks(value: String) { throwIfNeeded(); profileLinks.value = value }
    override suspend fun setProfileLocation(value: String) { throwIfNeeded(); profileLocation.value = value }
    override suspend fun setProfileGender(value: String) { throwIfNeeded(); profileGender.value = value }
    override suspend fun setProfileTags(value: String) { throwIfNeeded(); profileTags.value = value }
    override suspend fun saveProfilePhoto(bitmap: Bitmap): String { throwIfNeeded(); return "/tmp/photo" }
    override suspend fun saveProfilePhotoFromUri(uri: Uri): String? {
        failPhoto?.let { failPhoto = null; throw it }
        throwIfNeeded()
        return "/tmp/photo"
    }
    override suspend fun clearProfilePhoto() { throwIfNeeded(); profilePhotoPath.value = null }
    override suspend fun setAgentMuted(agentId: String, on: Boolean) {
        throwIfNeeded()
        mutedAgents.value = if (on) mutedAgents.value + agentId else mutedAgents.value - agentId
    }
    override suspend fun setAgentPinned(agentId: String, on: Boolean) {
        throwIfNeeded()
        pinnedAgents.value = if (on) pinnedAgents.value + agentId else pinnedAgents.value - agentId
    }
    override suspend fun forgetAgent(agentId: String) {
        throwIfNeeded()
        mutedAgents.value = mutedAgents.value - agentId
        pinnedAgents.value = pinnedAgents.value - agentId
    }
}
