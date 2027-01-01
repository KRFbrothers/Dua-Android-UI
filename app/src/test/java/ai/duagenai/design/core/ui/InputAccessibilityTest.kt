package ai.duagenai.design.core.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.ArtifactVersionItem
import ai.duagenai.design.feature.agentcatalog.ui.CreateAgentScreen
import ai.duagenai.design.feature.agentprofile.ui.DuaAgentSettingsScreen
import ai.duagenai.design.feature.artifacts.ui.ArtifactViewer
import ai.duagenai.design.feature.create.ui.CreateKindScreen
import ai.duagenai.design.feature.login.ui.LoginRoute
import ai.duagenai.design.feature.login.ui.SignInDialogFields
import ai.duagenai.design.feature.settings.ui.ProfileFieldInput
import ai.duagenai.design.feature.tasks.ui.DuaTasksScreen
import ai.duagenai.design.feature.tasks.ui.TasksLoad
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.AnnotatedString
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Accessibility semantics tests for shared input controls and all audited forms:
 * persistent programmatic labels (empty and populated), required state announcements,
 * and semantic error linkage via [SemanticsProperties.Error].
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h1400dp")
class InputAccessibilityTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun SemanticsNodeInteraction.assertHasLabelText(expected: String) {
        val node = fetchSemanticsNode()
        val texts =
            node.config
                .getOrNull(SemanticsProperties.Text)
                .orEmpty()
                .map { it.text }
        assertTrue(
            "Expected label '$expected' in SemanticsProperties.Text=$texts",
            texts.any { it.contains(expected) },
        )
    }

    private fun SemanticsNodeInteraction.assertHasContentDescription(expected: String) {
        val node = fetchSemanticsNode()
        val descriptions = node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
        assertTrue(
            "Expected '$expected' in ContentDescription=$descriptions",
            descriptions.contains(expected),
        )
    }

    private fun SemanticsNodeInteraction.assertRequiredState() {
        val state = fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)
        assertEquals("Required", state)
    }

    private fun SemanticsNodeInteraction.assertErrorSemantics(expected: String) {
        val error = fetchSemanticsNode().config.getOrNull(SemanticsProperties.Error)
        assertEquals(expected, error)
    }

    @Test
    fun duaTextField_exposesLabelRequiredStateAndErrorSemantics() {
        var value by mutableStateOf("")
        var error by mutableStateOf<String?>("Invalid value")

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text("Project name") },
                    isRequired = true,
                    errorText = error,
                    errorTestTag = "project_error",
                    modifier = Modifier.testTag("project_input"),
                )
            }
        }
        compose.waitForIdle()

        val field = compose.onNodeWithTag("project_input")
        field.assertHasLabelText("Project name")
        field.assertRequiredState()
        field.assertErrorSemantics("Invalid value")
        compose.onNodeWithTag("project_error").assertExists()

        // Populate text and clear error: label and required state persist, error clears.
        field.performTextInput("Alpha")
        error = null
        compose.waitForIdle()

        field.assertHasLabelText("Project name")
        field.assertRequiredState()
        assertNull(field.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Error))
    }

    @Test
    fun newChannelDialog_exposesLabelsRequiredAndErrorOnNameInput() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                NewChannelDialog(onDismiss = {}, onCreate = {}, failed = true)
            }
        }
        compose.waitForIdle()

        val nameField = compose.onNodeWithTag("new_channel_name_input")
        val groupField = compose.onNodeWithTag("new_channel_group_input")
        val purposeField = compose.onNodeWithTag("new_channel_purpose_input")

        nameField.assertHasLabelText("Name")
        nameField.assertRequiredState()
        nameField.assertErrorSemantics("The channel could not be created. Try again.")
        compose.onNodeWithTag("new_channel_error").assertExists()

        groupField.assertHasLabelText("Group (optional)")
        purposeField.assertHasLabelText("Purpose")

        // Labels persist after populating all three fields.
        nameField.performTextInput("Release ops")
        groupField.performTextInput("Engineering")
        purposeField.performTextInput("Coordinate releases")
        compose.waitForIdle()

        nameField.assertHasLabelText("Name")
        groupField.assertHasLabelText("Group (optional)")
        purposeField.assertHasLabelText("Purpose")
    }

    @Test
    fun chatBar_exposesPersistentContentDescriptionWhenEmptyAndPopulated() {
        compose.setContent {
            val state = rememberTextFieldState("")
            DuaGenAITheme(darkTheme = false) {
                ChatBar(state = state, onSend = {})
            }
        }
        compose.waitForIdle()

        val field = compose.onNode(hasSetTextAction())
        field.assertHasContentDescription("Message")

        field.performTextInput("Hello Dua")
        compose.waitForIdle()

        field.assertHasContentDescription("Message")
    }

    @Test
    fun tasksQuickAdd_exposesPersistentContentDescriptionWhenEmptyAndPopulated() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaTasksScreen(
                    load = TasksLoad.Loaded(emptyList()),
                    onRetry = {},
                    onAdd = {},
                )
            }
        }
        compose.waitForIdle()

        val field = compose.onNodeWithTag("tasks_add_field")
        field.assertHasContentDescription("New task")

        field.performTextInput("Draft quarterly roadmap")
        compose.waitForIdle()

        field.assertHasContentDescription("New task")
    }

    @Test
    fun loginTokenForm_exposesRequiredAndErrorSemanticsOnSubmitFailure() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                LoginRoute()
            }
        }
        compose.onNodeWithTag("login_advanced_toggle").performScrollTo().performClick()
        compose.waitForIdle()

        val tokenField = compose.onNodeWithTag("login_token_input")
        tokenField.assertHasLabelText("User Token")
        tokenField.assertRequiredState()

        compose.onNodeWithTag("login_submit_button").performScrollTo().performClick()
        compose.waitForIdle()

        tokenField.assertErrorSemantics("Please enter a valid non-empty user token.")
        compose.onNodeWithTag("login_error_text").assertExists()
    }

    @Test
    fun emailSignInDialog_exposesRequiredAndErrorSemanticsOnFailure() {
        var email by mutableStateOf("")
        var password by mutableStateOf("")
        var error by mutableStateOf<String?>(null)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                SignInDialogFields(
                    email = email,
                    onEmailChange = {
                        email = it
                        error = null
                    },
                    password = password,
                    onPasswordChange = {
                        password = it
                        error = null
                    },
                    error = error,
                    infoMessage = null,
                    busy = false,
                )
            }
        }
        compose.waitForIdle()

        val emailField = compose.onNodeWithTag("sign_in_email_input")
        val passwordField = compose.onNodeWithTag("sign_in_password_input")
        emailField.assertHasLabelText("Email")
        emailField.assertRequiredState()
        passwordField.assertHasLabelText("Password")
        passwordField.assertRequiredState()

        emailField.performTextInput("user@example.com")
        passwordField.performTextInput("wrong-pass")
        error = "Invalid email or password."
        compose.waitForIdle()

        passwordField.assertErrorSemantics("Invalid email or password.")
        emailField.assertHasLabelText("Email")
        passwordField.assertHasLabelText("Password")
    }

    @Test
    fun createAgentScreen_exposesLabelsAndLinksGenerationErrorToDescribeInput() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CreateAgentScreen(onGeneratePrompt = { _, _ -> error("offline") })
            }
        }
        compose.waitForIdle()

        val nameField = compose.onNodeWithTag("create_agent_name")
        val describeField = compose.onNodeWithTag("create_agent_describe")

        nameField.assertHasLabelText("Name your Agent")
        nameField.assertRequiredState()
        describeField.assertHasLabelText("What should the agent do? (one line)")

        nameField.performTextReplacement("Scout")
        describeField.performTextReplacement("Find cheap flights")
        compose.waitForIdle()

        nameField.assertHasLabelText("Name your Agent")
        describeField.assertHasLabelText("What should the agent do? (one line)")

        compose.onNodeWithTag("create_agent_generate").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("create_agent_generate_failed")).fetchSemanticsNodes().isNotEmpty()
        }

        describeField.assertErrorSemantics("Could not write the prompt. Try again.")
    }

    @Test
    fun agentSettingsScreen_exposesPersistentLabelsWhenEmptyAndPopulated() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaAgentSettingsScreen(
                    agentId = "agent-1",
                    agentName = "",
                    description = "",
                    avatar = null,
                )
            }
        }
        compose.waitForIdle()

        val nameField = compose.onNodeWithTag("agent_settings_name")
        val descField = compose.onNodeWithTag("agent_settings_description")
        val instructionsField = compose.onNodeWithTag("agent_settings_instructions")

        nameField.assertHasLabelText("Nickname")
        nameField.assertRequiredState()
        descField.assertHasLabelText("Description")
        instructionsField.assertHasLabelText("Instructions")

        nameField.performScrollTo().performTextInput("Planner")
        descField.performScrollTo().performTextInput("Organizes daily tasks")
        instructionsField.performScrollTo().performTextInput("Reply in short checklists.")
        compose.waitForIdle()

        nameField.assertHasLabelText("Nickname")
        descField.assertHasLabelText("Description")
        instructionsField.assertHasLabelText("Instructions")
    }

    @Test
    fun profileFieldDialog_exposesPersistentLabelWhenEmptyAndPopulated() {
        var value by mutableStateOf("")
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ProfileFieldInput(
                    label = "Name",
                    value = value,
                    onValueChange = { value = it },
                )
            }
        }
        compose.waitForIdle()

        val field = compose.onNodeWithTag("profile_field_input")
        field.assertHasLabelText("Name")

        field.performTextInput("Aarav")
        compose.waitForIdle()

        field.assertHasLabelText("Name")
    }

    @Test
    fun artifactViewer_exposesLabelsForEditAndReviseInputs() {
        val artifact =
            ArtifactItem(
                id = "art-1",
                title = "Landing Page",
                type = "Website",
                timestamp = "Just now",
                sizeBytes = 64,
                kind = "website",
                source = "chat",
            )
        val version =
            ArtifactVersionItem(
                id = "v1",
                artifactId = "art-1",
                versionNum = 1,
                content = "<h1>Hello</h1>",
                promptNote = "Initial",
            )
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ArtifactViewer(
                    artifact = artifact,
                    onDismiss = {},
                    onFetchVersions = { listOf(version) },
                    onRevise = { null },
                )
            }
        }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("artifact_versions_button")).fetchSemanticsNodes().isNotEmpty()
        }

        val reviseField = compose.onNodeWithTag("artifact_revise_field")
        reviseField.assertHasContentDescription("Ask for a change")
        reviseField.performTextInput("Make the heading shorter")
        compose.waitForIdle()
        reviseField.assertHasContentDescription("Ask for a change")

        compose.onNodeWithTag("artifact_viewer_menu").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("artifact_edit").performClick()
        compose.waitForIdle()

        val editField = compose.onNodeWithTag("artifact_edit_field")
        editField.assertHasLabelText("Artifact content")
        editField.performTextReplacement("<h1>Updated</h1>")
        compose.waitForIdle()
        editField.assertHasLabelText("Artifact content")
    }

    @Test
    fun createKindScreen_exposesPersistentLabelWhenEmptyAndPopulated() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CreateKindScreen(kind = "document", onBack = {})
            }
        }
        compose.waitForIdle()

        val promptField = compose.onNodeWithTag("create_kind_prompt")
        promptField.assertHasLabelText("Write a document prompt")

        promptField.performTextInput("Write a project brief")
        compose.waitForIdle()

        promptField.assertHasLabelText("Write a document prompt")
    }
}
