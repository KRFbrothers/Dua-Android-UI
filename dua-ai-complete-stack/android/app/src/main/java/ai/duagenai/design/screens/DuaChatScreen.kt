package ai.duagenai.design.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ai.duagenai.design.components.DuaChatBar
import ai.duagenai.design.components.DuaStreamErrorBanner
import ai.duagenai.design.model.ThinkingLevel
import ai.duagenai.design.viewmodel.DuaChatViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuaChatScreen(
    viewModel: DuaChatViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var draftPrompt by rememberSaveable { mutableStateOf("") }
    var thinkingLevel by rememberSaveable { mutableStateOf(ThinkingLevel.MEDIUM) }

    LaunchedEffect(uiState.messages.size, uiState.messages.lastOrNull()?.answer?.length) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    DuaChatWithHistoryDrawer(
        drawerState = drawerState,
        conversations = uiState.conversations,
        activeConversationId = uiState.activeConversationId,
        isHistoryLoading = uiState.isHistoryLoading,
        onDrawerOpened = { viewModel.refreshConversations() },
        onNewChatClick = {
            viewModel.startNewChat()
            scope.launch { drawerState.close() }
        },
        onSelectConversation = { id ->
            viewModel.loadConversation(id)
            scope.launch { drawerState.close() }
        },
        onDeleteConversation = { id ->
            viewModel.deleteConversation(id)
        }
    ) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "Dua AI",
                            style = MaterialTheme.typography.titleMedium
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(
                                imageVector = Icons.Outlined.Menu,
                                contentDescription = "Open chat history"
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.startNewChat() }) {
                            Icon(
                                imageVector = Icons.Outlined.AddComment,
                                contentDescription = "New chat"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    DuaStreamErrorBanner(
                        errorMessage = uiState.errorMessage,
                        isRetryable = uiState.isRetryable,
                        onRetryClick = { viewModel.retryLastPrompt() },
                        onDismissClick = { viewModel.dismissError() }
                    )

                    DuaChatBar(
                        inputText = draftPrompt,
                        onInputChange = { draftPrompt = it },
                        selectedThinkingLevel = thinkingLevel,
                        onThinkingLevelChange = { thinkingLevel = it },
                        isStreaming = uiState.isStreaming,
                        onSendClick = {
                            val promptToSend = draftPrompt.trim()
                            if (promptToSend.isNotEmpty()) {
                                draftPrompt = ""
                                viewModel.sendPrompt(
                                    prompt = promptToSend,
                                    thinkingLevel = thinkingLevel.apiValue
                                )
                            }
                        },
                        onStopClick = { viewModel.stopGeneration() }
                    )
                }
            }
        ) { innerPadding ->
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(
                    items = uiState.messages,
                    key = { it.id }
                ) { message ->
                    DuaChatMessageItem(message = message)
                }
            }
        }
    }
}
