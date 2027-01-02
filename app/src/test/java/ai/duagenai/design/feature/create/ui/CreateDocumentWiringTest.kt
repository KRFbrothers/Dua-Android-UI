package ai.duagenai.design.feature.create.ui

import ai.duagenai.design.core.auth.EncryptedTokenStore
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.data.ArtifactsDataSource
import ai.duagenai.design.core.data.ArtifactsRepository
import ai.duagenai.design.core.data.ArtifactsUiState
import ai.duagenai.design.core.data.InMemoryArtifactsDataSource
import ai.duagenai.design.core.data.WriteResult
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.TeamilyLightPalette
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.ArtifactVersionItem
import ai.duagenai.design.core.network.HttpClientProvider
import ai.duagenai.design.core.ui.QuickActionSheetContent
import ai.duagenai.design.feature.login.ui.LoginRoute
import androidx.activity.ComponentActivity
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class CreateDocumentWiringTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun loginScreenStoresTokenInEncryptedPrefsForApiHeaders() {
        val context = compose.activity.applicationContext
        runBlocking { TokenStore.clearEncryptedToken(context) }
        var authenticatedCount = 0

        try {
            compose.setContent {
                DuaGenAITheme(darkTheme = false) {
                    LoginRoute(
                        onAuthenticated = { authenticatedCount++ },
                    )
                }
            }

            compose.onNodeWithTag("login_advanced_toggle").performScrollTo().performClick()
            compose.waitForIdle()
            compose
                .onNodeWithTag("login_token_input")
                .performScrollTo()
                .performTextInput("Bearer   dua_secret_token_987654321  ")
            compose.waitForIdle()
            compose
                .onNodeWithTag("login_submit_button")
                .performScrollTo()
                .performClick()
            compose.waitUntil(timeoutMillis = 5_000) {
                compose.waitForIdle()
                authenticatedCount == 1
            }
            compose.waitForIdle()

            val rootBounds =
                compose
                    .onAllNodes(
                        androidx.compose.ui.test
                            .isRoot(),
                    ).fetchSemanticsNodes()
                    .map { it.boundsInRoot }
            val inputNode = compose.onNodeWithTag("login_token_input").fetchSemanticsNode()
            val btnNode = compose.onNodeWithTag("login_submit_button").fetchSemanticsNode()
            val errNodes =
                compose
                    .onAllNodes(
                        androidx.compose.ui.test
                            .hasTestTag("login_error_text"),
                    ).fetchSemanticsNodes()
                    .size
            assertEquals(
                "token=${TokenStore.token} encrypted=${EncryptedTokenStore.readToken(context)} errNodes=$errNodes rootBounds=$rootBounds inputBounds=${inputNode.boundsInRoot} btnBounds=${btnNode.boundsInRoot} btnConfig=${btnNode.config}",
                1,
                authenticatedCount,
            )
            assertEquals("dua_secret_token_987654321", TokenStore.token)
            assertEquals("dua_secret_token_987654321", EncryptedTokenStore.readToken(context))
            assertEquals("dua_secret_token_987654321", HttpClientProvider.client.authToken())

            compose
                .onNodeWithTag("login_clear_token_button")
                .performScrollTo()
                .performClick()
            compose.waitUntil(timeoutMillis = 5_000) {
                compose.waitForIdle()
                TokenStore.token == null && EncryptedTokenStore.readToken(context) == null
            }
            compose.waitForIdle()

            assertNull(TokenStore.token)
            assertNull(EncryptedTokenStore.readToken(context))
            assertNull(HttpClientProvider.client.authToken())
        } finally {
            runBlocking { TokenStore.clearEncryptedToken(context) }
        }
    }

    @Test
    fun loginScreenMasksTokenByDefaultAndTogglesPlaintext() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                LoginRoute()
            }
        }

        compose.onNodeWithTag("login_advanced_toggle").performScrollTo().performClick()
        compose.waitForIdle()
        compose
            .onNodeWithTag("login_token_input")
            .performScrollTo()
            .performTextInput("secret")
        compose.waitForIdle()
        val maskedConfig = compose.onNodeWithTag("login_token_input").fetchSemanticsNode().config
        assertTrue(SemanticsProperties.Password in maskedConfig)
        assertEquals("\u2022".repeat(6), maskedConfig[SemanticsProperties.EditableText].text)

        compose.onNodeWithTag("login_token_visibility_toggle").performScrollTo().performClick()
        compose.waitForIdle()
        val plainConfig = compose.onNodeWithTag("login_token_input").fetchSemanticsNode().config
        assertEquals("secret", plainConfig[SemanticsProperties.EditableText].text)

        compose.onNodeWithTag("login_token_visibility_toggle").performScrollTo().performClick()
        compose.waitForIdle()
        val remaskedConfig = compose.onNodeWithTag("login_token_input").fetchSemanticsNode().config
        assertEquals("\u2022".repeat(6), remaskedConfig[SemanticsProperties.EditableText].text)
    }

    @Test
    fun createDocumentSavesADocumentCardAndVersionOne() {
        val repository =
            ArtifactsRepository(
                dataSource = InMemoryArtifactsDataSource(loadDelayMs = 0),
            )

        val result = runBlocking { repository.createDocument("mera school project") }

        assertTrue(result is WriteResult.Success)
        val loaded = repository.state.value as ArtifactsUiState.Loaded
        val card = loaded.artifacts.single()
        assertEquals("Document", card.type)
        assertEquals("mera school project", card.title)
        val versions = runBlocking { repository.fetchVersions(card.id) }
        assertTrue(versions.single().content.contains("mera school project"))
    }

    @Test
    fun createDocumentRejectsAnEmptyTopic() {
        val repository =
            ArtifactsRepository(
                dataSource = InMemoryArtifactsDataSource(loadDelayMs = 0),
            )

        val result = runBlocking { repository.createDocument("   ") }

        assertEquals("Enter a topic.", (result as WriteResult.Failure).message)
        assertTrue(repository.state.value is ArtifactsUiState.Loading)
    }

    @Test
    fun createDocumentRemovesTheCardWhenThePageIsNotWritten() {
        val source = BlankReviseSource()
        val repository = ArtifactsRepository(dataSource = source)

        val result = runBlocking { repository.createDocument("ek page") }

        assertEquals("Could not write the document.", (result as WriteResult.Failure).message)
        assertTrue(source.items.isEmpty())
    }

    @Test
    fun documentScreenBanaoSendsTheTopic() {
        var sent: String? = null
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CreateKindScreen(
                    kind = "document",
                    onBack = {},
                    signedIn = true,
                    onBanao = { topic ->
                        sent = topic
                        WriteResult.Success
                    },
                )
            }
        }

        compose.onNodeWithText("Create").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Write a document prompt").performTextInput("school project")
        compose.onNodeWithText("Create").assertIsEnabled().performClick()
        compose.waitForIdle()
        assertEquals("school project", sent)
    }

    @Test
    fun documentScreenAsksToSignInWhenSignedOut() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CreateKindScreen(
                    kind = "document",
                    onBack = {},
                    signedIn = false,
                    onBanao = { WriteResult.Success },
                )
            }
        }

        compose.onNodeWithText("Sign in").assertIsEnabled()
        assertEquals(0, compose.onAllNodesWithText("Create").fetchSemanticsNodes().size)
    }

    @Test
    fun createWebsiteSavesAWebsiteCardAndVersionOne() {
        val repository =
            ArtifactsRepository(
                dataSource = InMemoryArtifactsDataSource(loadDelayMs = 0),
            )

        val result =
            runBlocking { repository.createWebsite("mera cafe page", "Could not create the page. Nothing was saved.") }

        assertTrue(result is WriteResult.Success)
        val loaded = repository.state.value as ArtifactsUiState.Loaded
        val card = loaded.artifacts.single()
        assertEquals("Website", card.type)
        assertEquals("website", card.kind)
        assertEquals("mera cafe page", card.title)
        assertEquals(card.id, repository.pendingOpenId.value)
        val versions = runBlocking { repository.fetchVersions(card.id) }
        assertTrue(versions.single().content.contains("mera cafe page"))
    }

    @Test
    fun createWebsiteRejectsAnEmptyTopic() {
        val repository =
            ArtifactsRepository(
                dataSource = InMemoryArtifactsDataSource(loadDelayMs = 0),
            )

        val result = runBlocking { repository.createWebsite("   ", "Could not create the page. Nothing was saved.") }

        assertEquals("Enter a topic.", (result as WriteResult.Failure).message)
        assertTrue(repository.state.value is ArtifactsUiState.Loading)
        assertNull(repository.pendingOpenId.value)
    }

    @Test
    fun createWebsiteRemovesTheCardWhenThePageIsNotWritten() {
        val source = BlankReviseSource()
        val repository = ArtifactsRepository(dataSource = source)

        val result =
            runBlocking { repository.createWebsite("ek page", "Could not create the page. Nothing was saved.") }

        assertEquals("Could not create the page. Nothing was saved.", (result as WriteResult.Failure).message)
        assertTrue(source.items.isEmpty())
        assertNull(repository.pendingOpenId.value)
    }

    @Test
    fun websiteScreenBanaoSendsTheTopic() {
        var sent: String? = null
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CreateKindScreen(
                    kind = "website",
                    onBack = {},
                    signedIn = true,
                    onBanao = { topic ->
                        sent = topic
                        WriteResult.Success
                    },
                )
            }
        }

        compose.onNodeWithText("Create").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Create a website prompt").performTextInput("cafe page")
        compose.onNodeWithText("Create").assertIsEnabled().performClick()
        compose.waitForIdle()
        assertEquals("cafe page", sent)
        compose.onNodeWithText("Publish karke live URL lo", substring = true).assertDoesNotExist()
        compose.onNodeWithText("The page opens in Space", substring = true).assertExists()
    }

    @Test
    fun websiteScreenShowsTheFailureMessage() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CreateKindScreen(
                    kind = "website",
                    onBack = {},
                    signedIn = true,
                    onBanao = { WriteResult.Failure("Could not create the page. Nothing was saved.") },
                )
            }
        }

        compose.onNodeWithContentDescription("Create a website prompt").performTextInput("cafe")
        compose.onNodeWithText("Create").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Could not create the page. Nothing was saved.").assertExists()
    }

    @Test
    fun websiteAndSlidesTilesShowAndDemoTilesStayHidden() {
        DuaFeatures.resetForTests()
        try {
            var opened: String? = null
            compose.setContent {
                DuaGenAITheme(darkTheme = false) {
                    QuickActionSheetContent(
                        onOpenSkills = {},
                        onOpenMcp = {},
                        onDismiss = {},
                        onOpenCreate = { opened = it },
                    )
                }
            }

            compose.onNodeWithContentDescription("Create").performScrollTo().performClick()
            compose.onNodeWithContentDescription("Website").performScrollTo().assertExists()
            compose.onNodeWithText("Document").assertExists()
            compose.onNodeWithContentDescription("Slides").assertExists()
            compose.onNodeWithText("Spreadsheet").assertDoesNotExist()
            compose.onNodeWithText("Music").assertDoesNotExist()
            compose.onNodeWithText("3D model").assertDoesNotExist()
            compose.onNodeWithContentDescription("Website").performClick()
            assertEquals("website", opened)
        } finally {
            DuaFeatures.resetForTests()
        }
    }

    @Test
    fun slidesTileShowsOnlyWhenTheFlagIsOn() {
        DuaFeatures.resetForTests()
        try {
            var opened: String? = null
            compose.setContent {
                DuaGenAITheme(darkTheme = false) {
                    QuickActionSheetContent(
                        onOpenSkills = {},
                        onOpenMcp = {},
                        onDismiss = {},
                        onOpenCreate = { opened = it },
                    )
                }
            }

            compose.onNodeWithContentDescription("Create").performScrollTo().performClick()
            compose.onNodeWithContentDescription("Slides").performScrollTo().assertExists()
            compose.onNodeWithContentDescription("Slides").performClick()
            assertEquals("slides", opened)
        } finally {
            DuaFeatures.resetForTests()
        }
    }

    @Test
    fun slidesTileIsHiddenWhenTheFlagIsOff() {
        DuaFeatures.resetForTests()
        DuaFeatures.setSlidesTileForTests(false)
        try {
            compose.setContent {
                DuaGenAITheme(darkTheme = false) {
                    QuickActionSheetContent(
                        onOpenSkills = {},
                        onOpenMcp = {},
                        onDismiss = {},
                        onOpenCreate = {},
                    )
                }
            }

            compose.onNodeWithContentDescription("Create").performScrollTo().performClick()
            compose.onNodeWithContentDescription("Website").performScrollTo().assertExists()
            compose.onNodeWithContentDescription("Slides").assertDoesNotExist()
            compose.onNodeWithText("Slides").assertDoesNotExist()
        } finally {
            DuaFeatures.resetForTests()
        }
    }

    @Test
    fun createSlidesSavesASlidesCardAndVersionOne() {
        val repository =
            ArtifactsRepository(
                dataSource = InMemoryArtifactsDataSource(loadDelayMs = 0),
            )

        val result =
            runBlocking {
                repository.createSlides("pitch deck for my cafe", "Could not create the deck. Nothing was saved.")
            }

        assertTrue(result is WriteResult.Success)
        val loaded = repository.state.value as ArtifactsUiState.Loaded
        val card = loaded.artifacts.single()
        assertEquals("Slides", card.type)
        assertEquals("slides", card.kind)
        assertEquals("pitch deck for my cafe", card.title)
        assertTrue(card.id.startsWith("sld"))
        assertEquals(card.id, repository.pendingOpenId.value)
        val versions = runBlocking { repository.fetchVersions(card.id) }
        assertTrue(versions.single().content.contains("pitch deck for my cafe"))
    }

    @Test
    fun createSlidesRejectsAnEmptyOrTooLongTopic() {
        val repository =
            ArtifactsRepository(
                dataSource = InMemoryArtifactsDataSource(loadDelayMs = 0),
            )

        val empty = runBlocking { repository.createSlides("   ", "Could not create the deck. Nothing was saved.") }
        val long =
            runBlocking { repository.createSlides("a".repeat(5001), "Could not create the deck. Nothing was saved.") }

        assertEquals("Enter a topic.", (empty as WriteResult.Failure).message)
        assertEquals("Keep the topic under 5000 characters.", (long as WriteResult.Failure).message)
        assertTrue(repository.state.value is ArtifactsUiState.Loading)
        assertNull(repository.pendingOpenId.value)
    }

    @Test
    fun createSlidesRemovesTheCardWhenTheDeckIsNotWritten() {
        val source = BlankReviseSource()
        val repository = ArtifactsRepository(dataSource = source)

        val result = runBlocking { repository.createSlides("ek deck", "Could not create the deck. Nothing was saved.") }

        assertEquals("Could not create the deck. Nothing was saved.", (result as WriteResult.Failure).message)
        assertTrue(source.items.isEmpty())
        assertNull(repository.pendingOpenId.value)
    }

    @Test
    fun slidesScreenBanaoSendsTheTopic() {
        var sent: String? = null
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CreateKindScreen(
                    kind = "slides",
                    onBack = {},
                    signedIn = true,
                    onBanao = { topic ->
                        sent = topic
                        WriteResult.Success
                    },
                )
            }
        }

        compose.onNodeWithText("Create").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Create slides prompt").performTextInput("cafe pitch")
        compose.onNodeWithText("Create").assertIsEnabled().performClick()
        compose.waitForIdle()
        assertEquals("cafe pitch", sent)
        compose.onNodeWithText("The deck opens in Space", substring = true).assertExists()
    }

    @Test
    fun quickActionSheetHidesTheMemoryTileWhenContextAndAttachMemoryAreNull() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                QuickActionSheetContent(
                    onOpenSkills = {},
                    onOpenMcp = {},
                    onDismiss = {},
                    onContext = null,
                    onAttachMemory = null,
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText("Voice note").assertExists()
        compose.onNodeWithText("Memory").assertDoesNotExist()
        compose.onNodeWithText("Recall").assertDoesNotExist()
        compose.onNodeWithText("Attach memory").assertDoesNotExist()
    }

    @Test
    fun quickActionSheetShowsAttachMemoryWithoutMemoryAndRecallWhenOnContextIsNull() {
        var attached = false
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                QuickActionSheetContent(
                    onOpenSkills = {},
                    onOpenMcp = {},
                    onDismiss = {},
                    onContext = null,
                    onAttachMemory = { attached = true },
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithContentDescription("Memory").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Memory").assertDoesNotExist()
        compose.onNodeWithText("Recall").assertDoesNotExist()
        compose
            .onNodeWithText("Attach memory")
            .performScrollTo()
            .assertExists()
            .performClick()
        assertTrue(attached)
    }

    @Test
    fun quickActionSheetOmitsProBadgeOnVideoTile() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                QuickActionSheetContent(
                    onOpenSkills = {},
                    onOpenMcp = {},
                    onDismiss = {},
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithContentDescription("Create").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Video").performScrollTo().assertExists()
        compose.onNodeWithText("Pro").assertDoesNotExist()
    }

    @Test
    fun createKindSubtitleUsesPrimaryInkAndPassesContrastInLightTheme() =
        assertCreateKindSubtitleContrast(darkTheme = false)

    @Test
    fun createKindSubtitleUsesPrimaryInkAndPassesContrastInDarkTheme() =
        assertCreateKindSubtitleContrast(darkTheme = true)

    private fun assertCreateKindSubtitleContrast(darkTheme: Boolean) {
        var currentKind by mutableStateOf(CREATE_TILES.first().key)
        var capturedScheme: ColorScheme? = null
        compose.setContent {
            DuaGenAITheme(darkTheme = darkTheme) {
                capturedScheme = MaterialTheme.colorScheme
                CreateKindScreen(kind = currentKind, onBack = {})
            }
        }
        compose.waitForIdle()
        val colorScheme = requireNotNull(capturedScheme)
        val subtitleColor = createKindSubtitleColor(colorScheme)
        assertEquals("darkTheme=$darkTheme", colorScheme.onSurface, subtitleColor)

        val (low, high) = listOf(subtitleColor.luminance(), colorScheme.background.luminance()).sorted()
        val ratio = (high + 0.05f) / (low + 0.05f)
        assertTrue(
            "darkTheme=$darkTheme subtitle contrast=$ratio below WCAG AA 4.5:1",
            ratio >= 4.5f,
        )

        for (tile in CREATE_TILES) {
            compose.runOnIdle { currentKind = tile.key }
            compose.waitForIdle()
            compose
                .onNodeWithTag("create_kind_subtitle")
                .assertTextEquals(compose.activity.getString(tile.subtitleRes))

            val iconTint = createKindIconTint(tile, colorScheme)
            val expectedTint =
                when {
                    tile.key == "slides" && !darkTheme -> TeamilyLightPalette.warning
                    tile.color != null -> tile.color
                    else -> colorScheme.onSurface
                }
            assertEquals("darkTheme=$darkTheme kind=${tile.key} icon tint", expectedTint, iconTint)
            if (tile.color != null) {
                assertNotEquals("kind=${tile.key} does not tint subtitle text", iconTint, subtitleColor)
            }
            val (iconLow, iconHigh) = listOf(iconTint.luminance(), colorScheme.background.luminance()).sorted()
            val iconRatio = (iconHigh + 0.05f) / (iconLow + 0.05f)
            assertTrue(
                "darkTheme=$darkTheme kind=${tile.key} icon contrast=$iconRatio below WCAG AA 3.0:1",
                iconRatio >= 3.0f,
            )
        }
    }
}

private class BlankReviseSource : ArtifactsDataSource {
    val items = mutableListOf<ArtifactItem>()

    override suspend fun fetch(): List<ArtifactItem> = items.toList()

    override suspend fun add(item: ArtifactItem): ArtifactItem {
        items.add(0, item)
        return item
    }

    override suspend fun delete(id: String) {
        items.removeAll { it.id == id }
    }

    override suspend fun reviseArtifact(
        artifactId: String,
        instruction: String,
    ): Pair<ArtifactItem, ArtifactVersionItem>? = null
}
