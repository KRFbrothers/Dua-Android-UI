package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.AgentActionResult
import ai.duagenai.design.core.data.ChatDataSource
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.DuaTasksClient
import ai.duagenai.design.core.data.PendingAgentApproval
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.HttpStatusException
import ai.duagenai.design.core.ui.FailureCategory
import ai.duagenai.design.core.ui.FailureRecoveryAction
import ai.duagenai.design.core.ui.failureCauseFor
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Verifies [ChatTaskPlans] task history & plan failure recovery and [ChatPromptTools] connector &
 * approval failure cause preservation with secret/stack-trace redaction.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ChatTasksPlansFailureRecoveryTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val politeLiveRegion =
        SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)

    private val testStrings =
        ChatStrings(
            timeout = "Request timed out.",
            emptyReply = "Empty reply.",
            interrupted = "Interrupted.",
            replyFailed = "Reply failed.",
            defaultConversationTitle = "Dua",
            actionFailed = "Could not complete action.",
            taskCreated = "Task queued",
            taskFailed = "Could not update task.",
            signInRequired = "Sign in to continue.",
        )

    private class FakeTasksClient(
        var fetchAllHandler: suspend () -> List<DuaTask> = { emptyList() },
        var createHandler: suspend (String) -> DuaTask = { prompt ->
            DuaTask(id = "task-1", title = prompt, state = DuaTaskState.Queued, createdAtMs = 1L)
        },
        var startHandler: suspend (String) -> DuaTask = { id ->
            DuaTask(id = id, title = "Task", state = DuaTaskState.Running, createdAtMs = 1L)
        },
        var cancelHandler: suspend (String) -> DuaTask = { id ->
            DuaTask(id = id, title = "Task", state = DuaTaskState.Stopped, createdAtMs = 1L)
        },
    ) : DuaTasksClient {
        var fetchCalls = 0
        var createCalls = 0

        override suspend fun fetchAll(): List<DuaTask> {
            fetchCalls++
            return fetchAllHandler()
        }

        override suspend fun fetchOne(taskId: String): DuaTask =
            DuaTask(id = taskId, title = "Task", state = DuaTaskState.Queued, createdAtMs = 1L)

        override suspend fun create(
            prompt: String,
            requestId: String,
            conversationId: String?,
        ): DuaTask {
            createCalls++
            return createHandler(prompt)
        }

        override suspend fun start(taskId: String): DuaTask = startHandler(taskId)

        override suspend fun continueTask(taskId: String): DuaTask = startHandler(taskId)

        override suspend fun cancel(taskId: String): DuaTask = cancelHandler(taskId)

        override suspend fun retry(taskId: String): DuaTask = startHandler(taskId)
    }

    private class FakeApprovalSource(
        var submitHandler: suspend (String, Boolean) -> AgentActionResult,
    ) : ChatDataSource {
        override suspend fun sendMessage(
            chatId: String,
            text: String,
            skills: Set<String>,
            history: List<SavedMessage>,
        ): String = ""

        override suspend fun submitAgentAction(
            approvalId: String,
            approve: Boolean,
        ): AgentActionResult = submitHandler(approvalId, approve)
    }

    @Test
    fun loadTaskHistorySurfacesOfflineCauseInsteadOfSilentEmptySheetAndRecoversOnRetry() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val state = MutableStateFlow(ChatUiState(chatId = "dua-ai", chatTitle = "Dua", isOfficialAgent = true))
            val tasksClient =
                FakeTasksClient(
                    fetchAllHandler = {
                        if (fetchCalls == 1) {
                            throw UnknownHostException("api.internal.local")
                        }
                        listOf(
                            DuaTask(id = "t1", title = "Daily digest", state = DuaTaskState.Queued, createdAtMs = 1L),
                        )
                    },
                )
            val plans =
                ChatTaskPlans(
                    scope = backgroundScope,
                    ioDispatcher = dispatcher,
                    chatId = "dua-ai",
                    isOfficialAgent = true,
                    tasksDataSource = tasksClient,
                    transcriptStore = ChatTranscriptStore(),
                    saved = SavedValues(null),
                    strings = testStrings,
                    sessionToken = { "token" },
                    currentPlanCards = { state.value.planCards },
                    updateState = { transform -> state.update(transform) },
                    showSnackbar = {},
                )

            plans.loadTaskHistory()
            advanceUntilIdle()

            assertFalse(state.value.taskHistoryLoading)
            assertTrue(state.value.taskHistory.isEmpty())
            val error = plans.taskHistoryError.value
            assertNotNull(error)
            assertEquals(FailureCategory.Offline, error?.category)
            assertEquals(R.string.failure_cause_offline, error?.messageRes)
            assertNull(error?.detail)
            assertEquals(1, tasksClient.fetchCalls)

            // Explicit retry succeeds and clears the inline error state.
            plans.loadTaskHistory()
            advanceUntilIdle()

            assertNull(plans.taskHistoryError.value)
            assertEquals(1, state.value.taskHistory.size)
            assertEquals(
                "Daily digest",
                state.value.taskHistory
                    .single()
                    .title,
            )
            assertEquals(2, tasksClient.fetchCalls)
        }

    @Test
    fun createTaskPlanKeepsFailedCardVisibleWithInlineCauseAndRecoversOnExplicitRetry() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val state = MutableStateFlow(ChatUiState(chatId = "dua-ai", chatTitle = "Dua", isOfficialAgent = true))
            val snackbars = mutableListOf<String>()
            val tasksClient =
                FakeTasksClient(
                    createHandler = { prompt ->
                        if (createCalls == 1) {
                            throw SocketTimeoutException("read timed out")
                        }
                        DuaTask(
                            id = "task-99",
                            title = prompt,
                            state = DuaTaskState.Queued,
                            createdAtMs = 1L,
                            steps = listOf("Check inbox"),
                        )
                    },
                )
            val plans =
                ChatTaskPlans(
                    scope = backgroundScope,
                    ioDispatcher = dispatcher,
                    chatId = "dua-ai",
                    isOfficialAgent = true,
                    tasksDataSource = tasksClient,
                    transcriptStore = ChatTranscriptStore(),
                    saved = SavedValues(null),
                    strings = testStrings,
                    sessionToken = { "token" },
                    currentPlanCards = { state.value.planCards },
                    updateState = { transform -> state.update(transform) },
                    showSnackbar = { snackbars += it },
                )

            plans.createTaskPlan("Summarize my inbox")
            advanceUntilIdle()

            // Failed plan card stays visible instead of vanishing into a snackbar-only error.
            val failedCard = state.value.planCards.single()
            assertEquals(PlanCardPhase.Failed, failedCard.phase)
            assertNull(failedCard.taskId)
            val failure = plans.planFailures.value[failedCard.key]
            assertNotNull(failure)
            assertEquals(FailureCategory.Timeout, failure?.cause?.category)
            assertEquals(PlanFailureOperation.Create, failure?.operation)
            assertEquals(1, tasksClient.createCalls)
            assertTrue(snackbars.isEmpty())

            // Explicit user-initiated retry creates the plan and clears the failure.
            plans.retryFailedPlan(failedCard.key)
            advanceUntilIdle()

            assertTrue(plans.planFailures.value.isEmpty())
            val readyCard = state.value.planCards.single()
            assertEquals(PlanCardPhase.Ready, readyCard.phase)
            assertEquals("task-99", readyCard.taskId)
            assertEquals(2, tasksClient.createCalls)
        }

    @Test
    fun taskHistoryErrorStateRendersGlyphCauseAndRetryButtonWith48dpTouchTarget() {
        var retried = 0
        val cause = failureCauseFor(FailureCategory.Server)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                TaskHistoryErrorState(
                    cause = cause,
                    onRetry = { retried++ },
                )
            }
        }
        compose.onNodeWithTag("task_history_error").assertIsDisplayed().assert(politeLiveRegion)
        compose.onNodeWithTag("task_history_error_glyph").assertExists()
        compose
            .onNodeWithText(compose.activity.getString(R.string.failure_cause_server))
            .assertIsDisplayed()
        compose
            .onNodeWithTag("task_history_retry")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals(1, retried)
    }

    @Test
    fun failedPlanInlineRecoveryRendersGlyphCauseAndRecoveryButtons() {
        var retried = 0
        var edited = 0
        val failure =
            PlanFailureState(
                key = "k1",
                taskId = null,
                prompt = "Summarize my inbox",
                operation = PlanFailureOperation.Create,
                cause = failureCauseFor(FailureCategory.Offline),
            )
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                FailedPlanInlineRecovery(
                    failure = failure,
                    onRetry = { retried++ },
                    onEditPrompt = { edited++ },
                )
            }
        }
        compose.onNodeWithTag("plan_card_error_k1").assertIsDisplayed().assert(politeLiveRegion)
        compose.onNodeWithTag("plan_card_error_glyph").assertExists()
        compose
            .onNodeWithText(compose.activity.getString(R.string.failure_cause_offline))
            .assertIsDisplayed()
        compose
            .onNodeWithTag("plan_card_retry")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        compose
            .onNodeWithTag("plan_card_edit_retry")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals(1, retried)
        assertEquals(1, edited)
    }

    @Test
    fun chatPromptToolsPreservesConnectorAndApprovalFailureCausesAndRedactsSecrets() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val approval =
                PendingAgentApproval(
                    id = "ap-1",
                    tool = "gmail_send",
                    title = "Send email",
                )
            val state =
                MutableStateFlow(
                    ChatUiState(
                        chatId = "dua-ai",
                        chatTitle = "Dua",
                        isOfficialAgent = true,
                        pendingApprovals = listOf(approval),
                    ),
                )
            var connectorError: Throwable = HttpStatusException(401)
            var approvalError: Throwable =
                ApiError(
                    status = 500,
                    userMessage = "Authorization: Bearer sk-live-secret-token-12345",
                    retryable = true,
                )
            val source = FakeApprovalSource { _, _ -> throw approvalError }
            val tools =
                ChatPromptTools(
                    scope = backgroundScope,
                    ioDispatcher = dispatcher,
                    strings = testStrings,
                    chatDataSource = source,
                    remoteChat = { source },
                    sessionToken = { "token" },
                    fetchConnectors = { throw connectorError },
                    memoryRepository = null,
                    enhancePromptFn = null,
                    currentState = { state.value },
                    updateState = { transform -> state.update(transform) },
                    sendEvent = {},
                )

            // Connector 401 -> Auth failure cause preserved.
            tools.loadConnectors()
            advanceUntilIdle()
            assertEquals(ConnectorsLoadState.Failed, state.value.connectorsLoadState)
            assertEquals(FailureCategory.Auth, tools.connectorsFailureCause.value?.category)
            assertEquals(FailureRecoveryAction.SignIn, tools.connectorsFailureCause.value?.recoveryAction)

            // Connector secret in ApiError -> Server category preserved, secret redacted from detail.
            connectorError =
                ApiError(
                    status = 503,
                    userMessage = "Bearer super-secret-connector-key-999",
                    retryable = true,
                )
            tools.loadConnectors()
            advanceUntilIdle()
            assertEquals(FailureCategory.Server, tools.connectorsFailureCause.value?.category)
            assertNull(tools.connectorsFailureCause.value?.detail)

            // Approval secret in ApiError -> Server category preserved, secret never leaked to errorMessage.
            tools.reviewApproval(approvalId = "ap-1", approve = true)
            advanceUntilIdle()
            val secretCause = tools.approvalFailureCauses.value["ap-1"]
            assertEquals(FailureCategory.Server, secretCause?.category)
            assertNull(secretCause?.detail)
            val renderedError =
                state.value.pendingApprovals
                    .single()
                    .errorMessage
                    .orEmpty()
            assertFalse(renderedError.contains("sk-live-secret"))
            assertFalse(renderedError.contains("Bearer"))

            // Approval stack trace in generic exception -> classified without leaking stack trace.
            approvalError =
                IllegalStateException(
                    "java.lang.IllegalStateException: boom\n\tat ai.duagenai.Engine.run(Engine.kt:42)",
                )
            tools.reviewApproval(approvalId = "ap-1", approve = true)
            advanceUntilIdle()
            val traceCause = tools.approvalFailureCauses.value["ap-1"]
            assertEquals(FailureCategory.Unknown, traceCause?.category)
            assertNull(traceCause?.detail)
            val traceError =
                state.value.pendingApprovals
                    .single()
                    .errorMessage
                    .orEmpty()
            assertFalse(traceError.contains("Engine.kt"))
            assertFalse(traceError.contains("IllegalStateException"))

            // Approval SocketTimeoutException -> Timeout category preserved and timeout copy shown.
            approvalError = SocketTimeoutException("read timed out")
            tools.reviewApproval(approvalId = "ap-1", approve = true)
            advanceUntilIdle()
            assertEquals(FailureCategory.Timeout, tools.approvalFailureCauses.value["ap-1"]?.category)
            assertEquals(
                "Request timed out.",
                state.value.pendingApprovals
                    .single()
                    .errorMessage,
            )
        }
}
