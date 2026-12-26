# Screens and wiring

What each screen of the app shows today and how the code is wired. `AGENTS.md` is the rulebook and wins where the two disagree; read the part below for a screen before you change it, and update it in the same PR. `scripts/check-agents-md.mjs` checks this file too. "Duet" is `Dua-Duet`, the reference for which parts a screen has; a part listed as not ported is left out on purpose, so do not add it without the owner.

## Where things are

214 Kotlin files sit under `app/src/main/java`, in the package folder `ai/duagenai/design/`. 0 in `screens/` and 0 in `data/`: those packages are gone, do not bring them back.

Shared code:
- 2 in `core/auth/`: the session token and its encrypted store.
- 11 in `core/common/`: helpers without UI, `DuaFeatures.kt` and `TabViewModelSupport.kt`.
- 15 in `core/data/`: repositories and API clients.
- 7 in `core/designsystem/`: colours, type, shapes. The only place for a colour value (6.12).
- 1 in `core/di/`: `AppContainer.kt`, dependencies wired by hand, no Hilt or Koin.
- 16 in `core/model/`: data classes.
- 4 in `core/network/`: HTTP, connectivity monitoring (`NetworkMonitor.kt`), and the voice socket.
- 2 in `core/notifications/`: `DuaNotificationManager.kt` and `NotificationSyncWorker.kt`.
- 34 in `core/ui/`: composables that more than one feature uses.
- 5 in `nav/`: `DuaNavKeys.kt`, `DuaGenAINavHost.kt` and the entries they share.

Features, 116 in `feature/` (each has `ui/`, and `navigation/` or `data/` when it needs them):
- 9 in `feature/home/`: Dua home, Agents chats, the Everything Hub and the dock.
- 15 in `feature/chat/`: the chat thread.
- 4 in `feature/tasks/`: All tasks and the task detail sheet.
- 10 in `feature/artifacts/`: Space, Canvases.
- 11 in `feature/memory/`: Space, Memory.
- 3 in `feature/nextactions/`: Next Actions.
- 7 in `feature/agents/`: the Agents list and its Ready-made list.
- 2 in `feature/agentcatalog/`: the Agent Teams templates.
- 9 in `feature/agentprofile/`: an agent's profile, workspace and Edit agent.
- 3 in `feature/create/`: Create Agent.
- 2 in `feature/schedule/`: Schedule.
- 2 in `feature/search/`: Global search.
- 3 in `feature/notifications/`: the notifications inbox.
- 6 in `feature/computers/`: Computers.
- 3 in `feature/make/`: Make.
- 6 in `feature/voice/`: Live Voice (Gemini Live).
- 3 in `feature/me/`: Me.
- 11 in `feature/settings/`: Settings, Profile, Appearance, Notifications.
- 3 in `feature/login/`: sign-in.
- 1 in `feature/onboarding/`: onboarding.
- Stubs that go straight back: 1 in `feature/code/`, 1 in `feature/avatar/`, 1 in `feature/skills/`.

## Dock and tabs

`FACT:` `HomeTab` in `HomeScreen.kt` has five entries: Dua (labelled Chats), Hub (labelled Everything Hub, `DuaNavKey.Hub`), Space (`DuaNavKey.Artifacts`), Chats (labelled Agents chats) and Agents (`Managed`).

`HomeBottomNav` draws four of them in the Dua-Duet `DuaBottomNavigation` shape (owner decision 22 Dec 2026): a capsule with Chats, Everything Hub (`HubOrbGlyph`, where the Tasks tab was) and Space, and Agents chats as its own circle beside it, each an icon with no text (owner decision 22 Dec 2026) and, when selected, a filled glyph on a quiet ringed pill (`dockActive`, owner decision 24 Dec 2026); Agents is the robot button in the Agents chats top bar, where the "+" menu was (owner decision 23 Dec 2026); each tab keeps its name for TalkBack and a `homeDockTag` test tag.

The Everything Hub shows the red dot while `TaskAttention` (`core/data/TaskDataSources.kt`) holds a Queued, Failed or Timed out task.

Dua and Chats are both `DuaNavKey.Home`; `DuaGenAINavHost` sets `HomeMode` (Dua or Agent) before it navigates, and `DuaNavigator.selectedTab(mode)` picks the lit tab.

## Dua home

The app opens on the Everything chat (owner decision 24 Dec 2026): `DuaNavKey.Home` in Dua mode draws `ChatThread` (`feature/chat/navigation/ChatEntries.kt`) for `dua-<id of the Everything channel>`, with the Sidebar menu in place of Back and the dock under the composer (`LocalMainChatChrome` in `core/ui/AgentProfileShared.kt`). The dock's Chats tab, a tap on that chat's floating card and a channel link to Everything all return to it. `DuaGenAINavHost` keeps the channel's id on the phone (`main_channel`), so the chat opens at once and offline, and forgets it when the account changes or signs out. The greeting home, with its Plugins and profile buttons, is removed: connected servers are in the chat's Connectors and Settings is in the Sidebar's footer.

The main chat counts as left while another screen covers it (`LeftWhenHidden` in `feature/home/navigation/HomeEntries.kt`), so a reply that is still running there gets its floating card like any other chat.

Until that chat can open, `HomeScreen` draws a stand-in (`MainChatStatus`): opening, failed with Retry, or Sign in (`MainChatLoad`), with the menu circle, `DuaHomeComposer` (the shared `ChatBar` with the "Message Dua" hint, whose Send opens a new Dua thread with the text through `onSendDuaMessage`) and the dock. The Everything Hub is `EverythingHubScreen` in `EverythingHubScreen.kt`, its own dock tab with its entry in `feature/home/navigation/HomeEntries.kt`.

The full composer, with its chips, is for chat threads only, the main screen included. Its stand-in and the Everything Hub have one quick composer, `DuaHomeComposer` in `HomeScreen.kt` (owner decision 19 Dec 2026, Dua-Duet `HomeScreen`): the same `ChatBar`, whose Send starts a new Dua thread; `+` opens Dua AI and the empty-field Voice opens Voice Live.

Every chat thread's composer is `ChatBar` (`core/ui/ChatBar.kt`) in the Dua-Duet `DuaComposerBar` shape (owner decision 19 Dec 2026): one 58dp frosted capsule row with `+`, the field, the enhance wand, Dictate and a green Send / ink Voice or Stop circle, with the agent-mode and Prompts chips in a row above it only while the field holds text, so an empty composer is the capsule alone (owner decision 23 Dec 2026); while a reply streams, a short green line runs centred inside the capsule's top (`chat_bar_streaming_line`), clear of its round ends; with a draft of more than one line or a context chip its corners soften to 22dp; the Emoji button is removed. An unsent draft survives Back, a thread switch and process death: `ChatTranscriptStore` keeps its text in app-private SharedPreferences (the 50 newest threads, 8,000 characters each), while attachments, their previews and context chips stay in memory only. Send, clearing the chat and the end of the session (sign-out or an expired sign-in) delete it.

The floating 3 + 1 bottom bar (Chat, Tasks, Make and the Computers circle) is retired.

The Everything Hub's task list shows loading, error with Retry, signed-out with an inline Sign in prompt (`HubTasksLoad.SignedOut`), or the tasks (`HubTasksLoad`), with Failed in red and Timed out in amber (`hubTaskStatus`); Important lists the top three tasks that need the owner and All tasks counts every open one, a tapped task or canvas opens itself, the search circle opens Global search, and its composer is the same `DuaHomeComposer` with its own hint, above the dock.

The clean home canvas (22 Dec 2026) has no Workspace Pulse and no prompt chips; their unused code is deleted (owner decision 22 Dec 2026).

## Chat thread

Every chat screen uses the same ChatTopBar (Back, name pill, Search, More), for Dua AI and every other agent; in a Dua thread More is a menu with Task history and the workspace, so the name is not cut on a narrow phone (22 Dec 2026). A short name's pill is centred between Back and Search, and the header's circles, name pill (`DuaTitlePill` with `floating`) and the composer capsule are frosted glass (`bgGlass`, rim and chrome shadow) that messages scroll behind. Each bar sits on a soft canvas fade (`chatBarScrim`, stops in `CHAT_BAR_FADE`), strongest at the screen or keyboard edge and clear just past the controls, so scrolled text is only sensed behind them; the status bar's own strip is solid (`solidTop`), so no text shows through the clock or battery, and the open search row keeps a solid band (owner decision 23 Dec 2026). On Android 12 and later the glass blurs the messages behind it, never its own text or icons (`frostedGlass` with the Haze library, the list as its `hazeSource`); older phones get the same translucent fill without the blur. `LocalGlassSource` is given to the two bars only, because glass inside the blurred list crashes. The list's end follows the composer when the keyboard or a longer draft raises it, and the reply chips rest above it.

In a chat with an agent the owner made, the name pill and the replies show that agent's own avatar and the empty composer says "Message <agent>" (`LocalThreadAgent` and `ThreadMark` in `core/ui/AgentProfileShared.kt`); Dua AI's chats keep the Dua mark and "Ask Dua...". A chat with no name of its own is saved as "Dua" (`DUA_THREAD_TITLE`, which Home uses to find unnamed chats) but every screen shows it as "Dua Gen AI" (`shownChatTitle` in `core/common/HomeSupport.kt`).

The chat thread is being moved to Dua-Duet `ChatScreen` one PR at a time (owner decision 20 Dec 2026): a user message is Duet `UserChatBubble` (the soft green fill, a capsule for one line under `USER_PILL_MAX_CHARS`, else a 20dp card, no sent tick; a failed send gets a red border and "Not sent · Tap to retry") and a reply is Duet `AssistantChatCard` (a white 20dp card with a hairline) under the agent's mark and name (`UserBubble` and `AgentBubble` in `feature/chat/ui/ChatBubbles.kt`).

While a reply streams, `TypingBubble` is Duet `StreamingAssistantCard` (a small spinner and the status in the shimmer, `DuaTextShimmer`, with no card), and `ThoughtCard` uses Duet's "Thinking steps" look (a muted 22dp card, the green sparkle and label, the thought in a white card with a hairline).

A reply's lists keep their depth (`chatTextParts`, drawn by `ChatMarkdown`): each level is 16dp further in, with `•`, then `◦`, then `▪`, wrapped lines stay under their own text, and lines are 24sp apart (`DuaGenAITextStyles.chatReply`).

A chart in a reply is a fenced `dua-chart` block of JSON (`type` bar or line, `title`, `unit`, `points`), so it stays in the saved message (owner decision 24 Dec 2026). Every Dua AI engine turn sends `replyCharts: true` (`buildChatPayload`), `parseReplyChart` in `core/common/ReplyChart.kt` reads it and `ChatFence` in `feature/chat/ui/ChatChart.kt` draws the card: 2 to 12 points, one series. A negative number or more than 12 points shows as a table, a chart still being written as "Chart not complete yet", and JSON the app cannot read as a code block. Copy gives plain lines ("Mon: ₹400") and a chat row shows only the chart's title.

Under a reply, `MessageFeedbackBar` is Duet's action row: plain muted icons in 48dp targets (`ChatActionPill`, no circle and no text, so the reply stays the focus; owner decision 23 Dec 2026). The latest reply has Copy (a tick once copied), Helpful, Not helpful, Regenerate and More; an older one only More (`ChatMoreAction`), at the end of the agent's name row or under the reply when it has no name row, which shows the pin on a pinned reply and whose menu (`MessageActionsSheet`) also has Copy, Helpful, Not helpful, Save to Memory (a long or formatted reply is kept as written on the memory's page, and the Memory list reloads) and (in Dua Gen AI threads) Create task (up to 4,000 characters, one plan at a time; a refusal says why; the thread scrolls to the new plan card); neither shows for a reply still being written. Regenerate keeps the old reply until the new text starts, then the new one takes its place; the server keeps both rows, so a chat loaded again from the server shows both.

An empty thread shows `ChatEmptyCard` (Duet `EmptyChannelCard`): a muted 22dp card with the green sparkle and "No messages yet" (the thread's name stays in the top bar), a hint, and outlined prompt pills ("Ask for next steps →" and three starters) that send on a tap; Duet's Thinking High / Low pill is not ported. In a Dua AI chat, with `DuaFeatures.ruleSuggestions` on (off by default), up to three rule-based pills from the owner's tasks and today's Next Actions take the place of those four (see `docs/DECISIONS.md`, Flags and tiles). While a saved thread's messages load, `ListLoadingState` shows instead, and if they cannot load `ListErrorState` offers Retry (`reloadHistory`); a thread the app just made (`DuaNavKey.Chat.isNew`) shows the empty card at once, and one the server does not know (404) ends on it.

## All tasks

There is no Tasks tab and no Sidebar row for tasks (owner decision 22 Dec 2026): All tasks (`DuaTasksScreen` in `feature/tasks/ui/DuaTasksScreen.kt`, `DuaNavKey.Tasks`) opens on top of the hub, keeps the dock with the hub lit, and Back returns to the hub; its top bar is `TasksTopBar` (Back, the "All tasks" title, and a capsule with Global search and the profile, which opens Settings).

Under it `TasksFilterHeader` (`feature/tasks/ui/TaskFilters.kt`) has Active / Done (`TasksView`), the Today chip and the search toggle; `filterTasks` puts Queued, Running, Failed and Timed out under Active and Completed and Stopped under Done. The status chips, the sort menu and the scope menu are removed (owner decision 22 Dec 2026).

The list follows Dua-Duet `buildTaskSections` and `TaskRowItem`: one folding group per state ("Queued · 3", `TaskGroupHeader`); each `TaskRow` has the state glyph, the title (struck through when done) and age, the state with the error or summary, and `TaskRunCircle` (Start, Stop or Retry).

A tap on a row opens `TaskDetailSheet` (`feature/tasks/ui/TaskDetailSheet.kt`, Dua-Duet `TaskDetailViewSheet`): Back, the state pill and More (Copy summary), the title and prompt, Start / Stop run / Retry / Continue / Open Studio, a working shimmer while it runs, the error, "What Dua wrote" (the finished document, `DuaTask.result`, or the step summary until there is one) and the steps; Duet's status menu, Approve, Save to Space, Edit, Delete and "Reply to task" bar are not ported, as the tasks client has no call for them; Duet's status cycling, swipe to complete, priority and agent badges are not ported, as the app's tasks client (`DuaTasksClient`) has no call that sets a task's state.

The quick-add bar's "+" opens Dua-Duet `CreateTaskBottomSheet` (`NewTaskSheetContent` in `feature/tasks/ui/DuaTasksScreen.kt`, owner decision 20 Dec 2026): "New task" with a Close circle, the title and optional details, and a green Create task pill that creates one task from `newTaskPrompt`; Duet's priority, status, assignee, channel and attachment sections are not ported. When signed out, `TasksLoad.SignedOut` renders an inline sign-in prompt with a Sign in button that routes to `DuaNavKey.Login`.

## Global search

Global search (`SearchScreen` in `feature/search/ui/SearchScreen.kt`, `DuaNavKey.Search`, opened by the search circles on the Everything Hub, All tasks and Agents) is being moved to Dua-Duet `GlobalSearchSheet` one PR at a time (owner decision 20 Dec 2026): `SearchSheetHeader` ("Search & Commands", "Jump anywhere across your workspace" or the match count once a word is typed, and a Close circle that leaves search, with no Back circle), the search field, and `SearchScopePills` (one pill per scope, the picked one in the action ink, each with its match count while typing) in place of the underlined tabs.

The results follow Dua-Duet `GlobalSearchSectionHeader` and `GlobalSearchRow`: `SearchSectionHeader` ("QUICK ACTIONS (3)", "CHATS (2)", with "View all" on the All tab) over `SearchRowShell` rows (a 16dp row with a hairline, the 34dp icon circle or avatar, the title and grey line, a chevron), no cards or dividers; Space artifacts are rows too, not tiles; no match shows `SearchEmpty` ("No matches for …", Show all, Clear search).

As in Duet, search also covers the owner's tasks (`TaskAttention.tasks`, newest first, each row led by its state glyph, with the state and its error or summary) and memories (`MemoryUiState.memories`), with their own Tasks and Memory pills and sections (`searchEntries` in `feature/search/navigation/SearchEntries.kt`); on the All tab a canvas shows once, under Canvases, and the Files, Docs, Media and Links pills only filter (`allOrder` in `feature/search/ui/SearchScreen.kt`); tasks and memories stay out of the idle Recent list, a task opens All tasks with its detail sheet open (`TaskOpenRequest` in `core/data/TaskDataSources.kt`, which `DuaTasksScreen` consumes once the task is loaded) and a memory opens its page in Space > Memory (`openPage`); an artifact with no link opens its viewer in Space (`requestOpenArtifact`). A chat row's grey line is plain text, cleaned by `chatPreviewText` as in the chat list (`chatResults` in `SearchEntries.kt`); a message row opens its chat with the search box on a plain stretch of that message (`textToFind`).

Recent shows at most 8 chats, agents and artifacts (`RECENT_ROWS`), never single messages. Duet's Channels, Docs (embeddings) and Workflows sections are not ported.

## Agents

The Agents screen (`AgentsScreen` in `feature/agents/ui/AgentsScreen.kt`) follows the Dua-Duet `AgentsScreen` header (owner decision 19 Dec 2026): `AgentsTopBar` (a Back circle to the screen it was opened from, as this screen has no dock (owner decision 23 Dec 2026), the tab's title, the search circle that opens Global search and the green "+"), `AgentsUnderlineTabs` and the "Search agents" field with the filter circle, on the flat canvas; the layered sheet and the collapsing title are gone.

Each agent is a Dua-Duet `AgentCard` (muted 22dp card, avatar, name, two lines of description, a Manage circle that opens the agent's workspace hub through `onManageAgent`, and a Chat pill). The hub and its Overview list only that agent's own chats (23 Dec 2026).

The Agents sub-tab has two pills under the search field (owner decision 23 Dec 2026): "My agents", first and selected by default, and "Ready-made" (`ReadyMadeAgentsPane` in `feature/agents/ui/ReadyMadeAgents.kt`), the catalog of `GET /api/agents/catalog` in one list with no categories. My agents puts the agents chatted with last first (`AgentsSort.Recent`, from the chats `bindConversations` follows); the filter circle, shown only there, also has Newest first and Name A to Z. A ready-made card opens a sheet with the description and the agent's instructions, and Add copies it into My agents (`addReadyMade` in `AgentsViewModel`). An agent that is already in My agents shows Chat and is never installed again, because the server would overwrite the owner's edits. The search field filters both lists.

The Agent Teams sub-tab lists team templates as Dua-Duet `MultiAgentTeamCard` cards (`TeamTemplateCard` in `feature/agentcatalog/ui/AgentCatalogScreen.kt`, owner decision 20 Dec 2026): a muted 22dp card with the category in accent small capitals, the name, an outlined "Use template" pill, two lines of description, the avatar stack and an "N agents" pill that shows the team's agents in order, and outlined tag pills. Above them `TeamCategoryStrip` (Dua-Duet `DepartmentFilterStrip`) has "All teams" and one pill per template category, which filters the cards. Duet's "Room live" badge, Manage circle and dashboard header are not ported. The templates and Create run in `AgentsViewModel` (`AgentTeamsState` in `feature/agents/ui/AgentsUiState.kt`), so a team that is being made is finished when the phone is turned or Create is closed; its chat opens only while Create is open. In the Automations sub-tab (`AutomationsTabContent` in `feature/agents/ui/AgentAutomationsScreen.kt`), non-retryable auth errors in My Automations and Runs wire `ListErrorState` to `onSignIn` (`DuaNavKey.Login`), while Work and Life starter templates stay accessible when signed out.

## Space

Space (Artifacts and Memory) shares `SpaceShell` in `core/ui/SpaceShared.kt`, whose header follows the Dua-Duet `SpaceScreen` header (owner decision 19 Dec 2026): the menu circle, the "Space" title and a "+" that opens `SpaceNewItemSheet` (upload, new memory page, Make with Dua), with no search circle and no collapsing title (Dua app design, 22 Dec 2026).

Artifact rows and grid cards follow Dua-Duet `ArtifactListRow` (a plain row with a hairline under it) and `ArtifactGridCard` (a muted 22dp card with a 120dp top, the type tile and a bookmark circle). Every canvas row shows when it was made (`artifactTime` in `core/common/HomeSupport.kt`, from `createdAt`), never the stored "Just now" label.

Memory rows are Dua-Duet `MemorySpaceItemCard` cards (a card with a hairline, a letter tile, the title and a More button whose menu holds Forget, then the summary and meta line), in one flat list under `MemoryTopicStrip` and two shortcut cards (My Profile, Next Actions); Duet's Pin, Copy and Use in chat actions are not ported.

A new memory page opens in a bottom sheet, Dua-Duet `MemoryEditorBottomSheet` (`MemoryCreateSheetContent` in `feature/memory/ui/MemorySheets.kt`, owner decision 20 Dec 2026): Title, Notes, Work / Personal / Ideas topic pills over the Topic field, a green Create pill and an outlined Cancel; Duet's memory type chips, Gemini organizer, tags and pinned context are not ported.

The Canvases filter sheet (`FilterSheetContent` in `feature/artifacts/ui/ArtifactFilterSheet.kt`) uses the same Duet sheet look (owner decision 20 Dec 2026): a large title, type and source pills (`ArtifactFilterPill`, the picked one in the ink fill), then an outlined Clear and a green Done pill.

## Memory pages and Next Actions

A memory page (`MemoryPageScreen` in `feature/memory/ui/MemoryPageScreen.kt`) is being moved to Dua-Duet `MemoryDetailScreens` one PR at a time (owner decision 20 Dec 2026): `MemoryDetailHeader` (the Back circle, the title beside it and the page actions), `MemoryUpdatedSubbar` ("Updated 5 min ago" and History on a muted strip) and the summary in a muted card; Duet's Dream button is not ported, the app has no Dream call.

My Profile and Next Actions, the pages Dua writes, follow Dua-Duet `MyProfileDetailScreen` (`MemoryReadOnlyBody`): the title large, then each `## ` part of the body (`memoryPageSections`) as a heading over a muted block with a bar on its left, or Duet's empty card when the page is blank; Duet's "At a glance" list is not ported.

Next Actions (`NextActionsScreen` in `feature/nextactions/ui/NextActionsScreen.kt`) follows Dua-Duet `NextActionsDetailScreen` (owner decision 20 Dec 2026): the same Back circle and title, the filter chips and TODAY / UPCOMING labels, one muted card per action (a circle, or a tick when done, the title struck through when done, and its source), and Duet's "All caught up" card when nothing matches; Duet's Dream button is not ported. A tick is saved as `[x]` on that action's line of the `mem_next_actions` page (`nextActionBodyWithDone`, `editPageBody` in `MemoryViewModel`), and the server's next Reorganize writes the page afresh.

Next Actions, Make, Search and Settings > Skills show loading, an error with Retry, or Sign in through `ListLoadStatus` (`ListLoad` in `core/ui/HomeShared.kt`) before they may say a list is empty; `nextActionsLoad` reads the memory state, so Next Actions needs the `memoryViewModel` that `DuaGenAINavHost` passes it.

## Sidebar and channels

Me (`DuaNavKey.Me`) is not a tab: it has a Back button and no dock, and opens from the Sidebar (`DrawerDestination.Me`; the Sidebar rows are Make and Computers). Under the name it says what the app can do, "What you can do" (`aboutItems` in `feature/me/ui/ProfileListScreen.kt`): six lines to read, not to tap, and no agents list.

The Sidebar lies behind the app (owner decision 23 Dec 2026, Claude Duet): `SidebarHost` in `core/ui/SidebarDrawer.kt` slides the whole screen aside with the finger as a dimmed, slightly smaller card, from a swipe on either home or from a menu circle, and the visible strip of the screen, a swipe back or system Back closes it.

The Sidebar follows Dua-Duet `ChannelsDrawerSheet` (owner decision 19 Dec 2026): the Everything card on top (tap folds the channels away; it has no chat button, owner decision 24 Dec 2026), the owner's other chat channels on a branch line, ungrouped first and then each group (`ChatChannelsRepository` in `core/data/ChatChannelsRepository.kt`, Dua-Backend `GET /api/chat-channels`, read on sign-in and on every open), then Make and Computers, and a footer with Me, a green "Chat" pill for a new chat and Settings; a channel opens as the Dua thread `dua-<conversation id>`.

The tree ends with "New channel", which opens `NewChannelDialog` (`core/ui/NewChannelDialog.kt`, Dua-Duet `NewChannelDialog`: icon and colour picker, Name, an optional Group, Purpose as the subtitle; `POST /api/chat-channels`) and then the new channel's chat.

In a channel's chat the name pill opens `ChannelInfoSheet` (`core/ui/ChannelInfoSheet.kt`): the channel and the rules Dua saved for it (`GET /api/chat-channels/:id/rules`), each with Delete (`DELETE /api/chat-channels/:id/rules/:ruleId`); there is no system-prompt box, a rule is saved by asking Dua in the chat (owner decision 19 Dec 2026).

Channel info takes the Dua-Duet `ChannelHubScreen` hero (owner decision 20 Dec 2026): the channel's icon in a 76dp tinted circle, its name large and centred, its group and purpose, then "Saved rules · n" and "Schedules · n" (`ChannelInfoSectionTitle`) over white 22dp cards (`ChannelInfoCard`) whose rows are split by hairlines; Duet's tasks, Made here, plugins and edit pencil are not ported.

Channel info lists only the canvases made in that channel (`channelArtifacts` in `core/ui/ChannelInfoSheet.kt`) and no task list, because `/api/tasks` does not say which chat a task came from; Everything's lists all tasks and canvases, and a task there opens itself.

A Notifications inbox row that names a chat opens it (`notificationChat` in `feature/notifications/navigation/NotificationsEntries.kt`).

Channel info also lists the channel's schedules, and its "Add or manage schedules" opens the Schedule screen for that channel (`openScheduleForChannel` in `AgentsViewModel`, owner decision 20 Dec 2026): a schedule made there is Dua AI's trigger with the channel's `conversationId`, so dua-api posts the run's result in the channel's chat, and a tap on its notification opens that chat (`notificationNavTarget` in `core/notifications/NotificationSyncWorker.kt`).

Every Dua AI engine turn sends `channelRules: true` and `channelLinks: true` (`buildChatPayload` in `ChatTranscriptStore.kt`): a `channel_rule_saved` event shows "Rule saved" through `ChannelRuleSink`, and an "Open in <channel>" link (`dua://channel/<id>`, `channelIdOf` in `core/common/ChatSupport.kt`) opens that channel's chat only when the id is one of the owner's channels.

## Computers

The Computers screen (`ComputersScreen` in `feature/computers/ui/ComputersScreen.kt`) follows Dua-Duet `ComputerScreen` (owner decision 20 Dec 2026): the Close button, the "Computers" title and Refresh on top, then one muted 22dp `ComputerCard` per linked computer (icon with an on/off dot, name, folder count), "Checked at … · Check again", the "Add a computer" card and "Missing something?", which explains how to link one; Duet's AI runs card and "In the cloud" group are not ported, the app has no list of runs or cloud machines.

## Settings

Settings (`SettingsScreen` in `feature/settings/ui/SettingsScreen.kt`) is being moved to Dua-Duet `SettingsScreen` one PR at a time (owner decision 20 Dec 2026): its top row is the Back circle, the large "Settings" title and the search circle (`SettingsHeaderCircle`), and the profile card, the Account rows, the About card and Replay onboarding sit in muted 22dp cards (`SettingsDuetCard`), the Account rows split by hairlines. When signed out, the Account card shows one Sign in row (`settings_sign_in_row`) that opens `LoginScreen`, keeping the Token login management row (`settings_token_login_row`) only when signed in.

Below them `SettingsDirectory` (`feature/settings/ui/SettingsSections.kt`) has the shared `DuaSearchField` pill ("Search settings") and the AI & Agent Setup, Preferences & Security and Profile & Device groups, each a grey label over one `SettingsDuetCard`; Duet's accent dot on the Appearance row and its Data & Export group are not ported. "Choose agents automatically" in AI & Agent Setup (`SettingsStore.autoAgent`, on by default) lets Dua AI hand a message to one of the owner's agents (owner decision 23 Dec 2026).

## Sign-in

The sign-in screen (`LoginScreen` in `feature/login/ui/LoginScreen.kt`) follows the Dua app design (22 Dec 2026): the Dua mark, "Sign in to Dua" and its subtitle, a "Continue with Google" pill, a "Continue with Email" pill that opens `AccountSignInDialog`, and an "Advanced" row (`login_advanced_toggle`) that opens the developer token form. `LoginRoute` feeds it from `LoginViewModel` (`feature/login/ui/LoginViewModel.kt`), which calls the server and saves the session through `TokenStore`; its `LoginUiState` holds no password and only a masked token. The typed password and token live in `remember`, not in the saved state, so a rotation or a restart of the app clears them; the email stays. Google's account sheet needs the Activity, so the route opens it and hands over only the result. All sign-in callbacks across `DuaGenAINavHost` (`HomeEntries`, `AgentsEntries`, `ArtifactsEntries`, `MemoryEntries`, `ComputersEntries`, `CreateEntries`, and `TasksEntries`) route directly to `DuaNavKey.Login` with `singleTop = true`, and `LoginEntries` pops the back stack after authentication so the user returns to the calling screen. On the final step of `OnboardingScreen` (`feature/onboarding/ui/OnboardingScreen.kt`), a signed-out user sees a primary "Sign in" button (which sets `pendingNavTarget = DuaNavKey.Login` in `MainActivity` and marks onboarding done) and a secondary "Explore first" action, while an already signed-in user replaying onboarding sees the single "Get started" button.

## How it is wired

`FACT:` Live Voice is Gemini Live: `VoiceLiveViewModel` (`feature/voice/ui/VoiceLiveViewModel.kt`) asks dua-api for a session (`RemoteVoiceLiveSessionApi` in `feature/voice/data/VoiceLiveClient.kt`, `POST /api/voice/session` with `mode` `audio` or `vision`, released with `POST /api/voice/session-end`), opens the Gemini socket through `RfcLiveSocket` (`core/network/LiveWebSocket.kt`, a dependency-free RFC 6455 client), requests input and output audio transcription in `GeminiLiveProtocol.setupFrame`, and streams the mic and, in vision mode, 1 fps JPEG camera frames from `feature/voice/ui/VoiceLiveMedia.kt`; `VoiceLiveRoute` feeds the stateless `VoiceLiveScreen` in `VoiceLiveScreen.kt` (top-bar speaker and live captions toggles, scrollable frosted captions panel when enabled, and a 3-control dock with Video, Mute/Unmute and End). On teardown with spoken turns, `VoiceLiveViewModel` emits each connection's turns once and `VoiceLiveRoute` appends them as `SavedMessage` entries into `ChatTranscriptStore`, opening that Dua chat thread on hangup. The ephemeral `token` is never logged, persisted to chat, or shown: `VoiceLiveSession.toString` redacts it.

`FACT:` dependencies are wired by hand, no Hilt or Koin: `DuaGenAIApplication` (the `android:name` of `<application>` in `AndroidManifest.xml`) builds one `DefaultAppContainer` from `core/di/AppContainer.kt`, and `DuaGenAINavHost` reads its repositories from that container, falling back to building them itself under `@Preview`.

`FACT:` the chat thread is MVVM with unidirectional data flow: `ChatViewModel` (`feature/chat/ui/ChatViewModel.kt`) owns send, stream, Stop, Retry, history loading and context chips and exposes one `StateFlow<ChatUiState>` plus a `Channel`-backed `ChatUiEvent` flow; `ChatRoute` collects them with `collectAsStateWithLifecycle` and renders the stateless `ChatScreen(uiState = …)` overload in `ChatScreen.kt`. The `ChatScreen(chatId = …)` overload stays as the backward-compatible entry and delegates to `ChatRoute`. `ChatTranscriptStore` remains the single writer of every transcript. A thread that is opened again adds the server messages that came after its last one (`addMissedMessages`), so a reply that finished after the chat was left is shown. `ChatSessions` (`feature/chat/ui/ChatSessions.kt`, one for the activity) owns every `ChatViewModel`: leaving a chat does not end its reply, voice note or unanswered approval (owner decision 24 Dec 2026), and opening it again shows the same running reply. Stop ends it, and so do clearing or deleting the chat and signing out. Stop also ends the reply on the server: every signed-in reply in a saved conversation carries a `ReplyRun` id (`runId` in the body), and `ChatViewModel.onStop` posts that id to `/api/conversations/:id/stop` (Dua-Backend "Stopping a reply"), because closing the connection does not reach the engine. It is memory only: when Android ends the app, the reply ends in the app too. A chat that was left this way shows as a card over every screen (`FloatingChats` in `feature/chat/ui/FloatingChats.kt`, drawn by `DuaGenAINavHost`): its state (Working, Needs you, Answer ready, Reply failed), a small copy of the chat, the step it is on while no word of the answer is there, and its name (a chat still saved as "Dua" goes by its last question). A tap opens the chat, Stop ends the work, X hides a running chat behind a tab on the right edge and closes a finished one. The card hides while the keyboard is open. The Quick Skills sheet has its own `QuickSkillsViewModel` (`feature/chat/ui/QuickSkillsViewModel.kt`): `ChatScreen` gets the sheet as a slot and never sees the repository, the search stays when the phone is turned, and an Add goes on after the sheet is closed.

`FACT:` with that setting on, a Dua AI send carries `AutoAgentTurn` (`core/data/ChatTranscriptStore.kt`) in its coroutine context, which adds `agentAuto` and `previousAgentId` to the engine body; the engine's `agent_selected` event then names the agent whose reply follows, and `ChatViewModel` puts that agent's id and name on the bubble. No event means Dua AI answered. A reopened chat takes the name from the owner's agent list, because the server keeps only the id. It needs the Dua-Backend "Auto agent" contract; an older engine ignores both fields and still sends `agent_suggestion`, so `AgentSuggestionCard` stays.

`FACT:` four tab ViewModels follow the same pattern: `HomeViewModel`, `AgentsViewModel`, `MemoryViewModel` and `ArtifactsViewModel` own list, filter, refresh and mutation state as a `StateFlow`, with `Channel`-backed snackbar events on Memory and Artifacts for delete/undo; each `*Route` collects with `collectAsStateWithLifecycle` and feeds the existing `HomeScreen`, `AgentsScreen`, `MemoryScreen` and `ArtifactsScreen`. ViewModels `bind()` the current `AppContainer` repository so they do not keep a stale repo across sign-in or sign-out; `repository.load()` still runs from a `LaunchedEffect` so Compose tests advance the in-memory delay. The `MemoryScreen(repository = …)` and `ArtifactsScreen(repository = …)` overloads stay as backward-compatible entries and delegate to their routes.

`FACT:` Settings, Profile, Appearance and Notifications follow the same pattern: `SettingsViewModel` (`feature/settings/ui/SettingsViewModel.kt`) owns theme, notifications, profile fields and sign-out / password-reset actions as a `StateFlow<SettingsUiState>` plus a `Channel`-backed `SettingsUiEvent` flow, always re-throwing `CancellationException`; `SettingsRoute`, `ProfileRoute`, `AppearanceRoute` and `NotificationsRoute` collect with `collectAsStateWithLifecycle` and feed the existing screens in `SettingsScreen.kt`, `ProfileScreen.kt`, `AppearanceScreen.kt` and `NotificationsScreen.kt`.

`FACT:` shared UI used across features lives in `core/ui/` (`ChatBar.kt`, `ComposerSheets.kt`, `DuaControls.kt` for the shared search field (Dua-Duet `DuaSearchField` look since 19 Dec 2026), switch, segmented control and `DuaTextButton` (every text-only button; its label is the accent text colour, never the accent fill, which is too dark to read in the dark theme), `DuaHaptics.kt` for Compose native haptics, `DuaIcons.kt` for the Lucide icons (`object DuaIcons`, ISC, license text in `app/src/main/assets/licenses/lucide-ISC.txt`), the only icon library in the app, and the Dua Warm drawables, `DuaWaveFoldOrb.kt` for the orb drawing, `DuaTextShimmer.kt` for the Thinking label shimmer (ported from Dua-Duet), `DuaTopBar.kt` for the shared top-bar circle and name pill, and the dock tabs' menu circle, capsule and profile initial (`DuaMenuCircle`, `DuaTopBarCapsule`, `DuaTopBarCapsuleButton`, `DuaProfileMonogram`), `SidebarDrawer.kt`, `TouchTargets.kt`, `UrlOpener.kt`) and design tokens live in `core/designsystem/` (moved from `theme/`).

`FACT:` navigation uses Jetpack Navigation 3 (`NavDisplay`, `DuaNavKey` `@Serializable` keys and `DuaNavigator` in `nav/DuaNavKeys.kt`) with entries split across `feature/home/navigation/HomeEntries.kt`, `nav/AgentEntries.kt` and `feature/settings/navigation/SettingsScreenEntries.kt`, plus `feature/notifications/navigation/NotificationsEntries.kt` for the notifications inbox and `feature/nextactions/navigation/NextActionsEntries.kt` for Next actions and `feature/code/navigation/CodeEntries.kt` for the deleted Code screen's stub and `feature/make/navigation/MakeEntries.kt` for Make; `DuaGenAINavHost` is a thin router over `*Route` composables and activity-scoped ViewModels, still building repositories itself when `AppContainer` is missing (`@Preview`) or when a test passes signed-out seeds / repository overrides, and collecting `TokenStore.session` so a sign-in rebuilds those fallbacks.

## Session token

The session token is stored through `EncryptedTokenStore`, encrypted with an AES-256-GCM key in the AndroidKeyStore; `SessionPersistence` keeps a plain-text copy in `noBackupFilesDir` only when the keystore is unavailable. An expired access token is renewed after a `401` by `TokenStore.refreshSession` (`POST /api/account/refresh`), with the refresh token stored encrypted next to it; a refused refresh (`401`/`403` on the active generation) signs the user out and emits `TokenStore.sessionExpired`, which `DuaGenAINavHost` collects to show a session-expired snackbar with a "Sign in" action opening `DuaNavKey.Login`. `androidx.security:security-crypto` (deprecated upstream) remains only so `readLegacyToken` can migrate a token saved by an older build.

## Permissions

`POST_NOTIFICATIONS` is declared in `AndroidManifest.xml` and requested at runtime by `MainActivity` only after `onboardingDone` is `true` through `rememberNotificationPermission` and `RequestNotificationPermissionOnOpen` in `NotificationPermission.kt`, which delegates to `rememberRuntimePermission` when guarded by `Build.VERSION_CODES.TIRAMISU` (so API 24 to 32 return a pre-granted no-op and never prompt). Deferring past `OnboardingScreen` avoids popping a system dialog over the splash screen or first-run tour, while still prompting on fresh post-onboarding launches because `defaultNotificationState` has Push and TaskUpdates true. `NotificationsScreen` (`feature/settings/ui/NotificationsScreen.kt`) also reads `rememberNotificationPermission` (with `ON_RESUME` sync), shows a `DuaCard` recovery banner when ungranted that calls `request` before denial or `openSettings` after denial, requests permission when a switch is turned on while ungranted, and attaches an Open settings action to the test-notification snackbar. `RECORD_AUDIO` is declared in `AndroidManifest.xml` and requested at runtime by `VoiceLiveScreen` in `VoiceLiveScreen.kt` through `rememberAudioPermission` and `RequestAudioPermissionOnOpen` in `NotificationPermission.kt`, with a fallback UI to retry or open system settings when denied. `ACCESS_NETWORK_STATE` is declared in `AndroidManifest.xml` (install-time, no runtime prompt) so `NetworkMonitor` in `NetworkMonitor.kt` can observe connectivity via `ConnectivityManager.registerDefaultNetworkCallback` to drive `LocalIsOnline`, the offline banner (`OfflineStatusBanner` in `DuaFeedbackControls.kt`), fast-fail offline requests in `JsonHttpClient.kt`, and automatic recovery in `ListErrorState` (`HomeShared.kt`) and `DuaGenAINavHost.kt`.

## The official agent

Its shown name is `Dua Gen AI` (owner decision 23 Dec 2026, `DUA_AI_TITLE` in `core/common/HomeSupport.kt` and `dua_ai_title` in `strings.xml`); the id stays `dua-ai`, and this file and code comments still say Dua AI. The server still names it `Dua AI`, so `agentFromJson` in `core/data/AgentsRepository.kt` shows the new name for that one and keeps a name the owner gave it. Never re-add it, never call it official, never add a second pinned agent without an owner decision recorded in the backend repo, and do not invent a skill list. `FACT:` `AgentHomeList.kt` renders `DuaAiHeroCard` for `Dua AI` using `strings.xml` (`dua_ai_title`) and does not repeat Dua AI as a pinned row. `FACT:` `BaseRemoteRepository.kt` maps `isOfficialAgentId` (`dua-ai` only, no legacy alias) to `DUA_AI_TITLE` while blocking delete via `isOfficialAgentId`. `FACT:` 0 hardcoded skills in `app/src/main` (`DuaAgentSkills` is removed from `core/ui/ComposerSheets.kt`), and `InMemorySkillsDataSource` (`core/data/BaseRemoteRepository.kt`) defaults to an empty seed without starter delete blocks. 0 matches for the literal `personal-agent` id across `app/src`, and 0 for the display-name forms (`Personal Agent`, `PERSONAL_AGENT`). 0 matches for the retired official-agent and task names (`dua-work`, `dua-agent`, `Dua Work`, `/api/orhan`) across `app/src`.

## Backend calls

`API_CONTRACT.md` lives in `KRFbrothers/Dua-Backend` and the app never names it. What the app does cite is the backend's SSE wire format, in comments in `ChatTranscriptStore.kt` and `ChatTranscriptStoreTest.kt` pointing at `sse.mjs`. Treat `API_CONTRACT.md` as the contract of record by convention and update it in the same coordinated change as any shape you touch.

Do not change these without a matching backend change: the `X-Dua-Native: 1` header sent on every call including anonymous ones, the no-redirect policy on authenticated requests (`instanceFollowRedirects` false, there to keep the bearer token from following a 3xx to another host), the auth header handling, the SSE `delta` field name, or `POST /api/chat` on either process. Personal chat goes to the Node API at `/api/chat`; agent chat also goes to the Node API, at `AGENT_GATEWAY_PATH` (`/api/agent/chat`) in `ChatTranscriptStore.kt`, which forwards it to the Python engine; only agent action approvals (`ApiConfig.engineUrl(AGENT_ACTION_PATH)`) call the engine directly. All of these are cross-repo surfaces.
