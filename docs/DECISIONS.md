# Owner decisions on screens and navigation

What the owner decided to add, move or delete, and what stays behind in the code. `AGENTS.md` is the rulebook and wins where the two disagree. A deleted screen does not come back without a new owner decision; write that decision here in the same PR. `scripts/check-agents-md.mjs` checks this file too.

## Destinations

Navigation (owner decision 10 and 11 Dec 2026, Dua Gen Ai canvas): `HomeTab` has five destinations: the dock's Chats, Everything Hub, Space and Agents chats, and Agents in the Agents chats top bar (owner decision 23 Dec 2026; it was in the Dua home top bar, and the "+" menu of Agents chats is removed).

## Decisions

- Owner decision 24 Dec 2026: the greeting home is removed and the Everything chat is the main screen. The dock stays as it is and its Chats tab opens that chat; the Everything card in the Sidebar has no chat button.
- Schedule (owner decision 14 Dec 2026): the Schedule screen is the one place a schedule is created, edited, deleted, switched or run. Agents > Automations lists that agent's schedules read-only; a row and "Open in Schedule" open the Schedule screen. Dua home no longer shows schedules (owner decision 19 Dec 2026). Automations templates and workflow run history stay. No tab or screen was added or removed.
- Owner decision 22 Dec 2026: the Tasks tab, its Sidebar row and the centre orb on Dua home are removed, the Everything Hub takes the Tasks tab's place in the dock, All tasks opens from the hub, and the Canvases tab is named Space (its panes stay Canvases and Memory).
- Owner decision 15 Dec 2026: the hidden Discover tab is permanently deleted (screen, dock tab, flag, strings, size tokens, nav key and entry).
- Owner decision 19 Dec 2026 (Dua-Duet audit): the ready-made agent catalog screen and the Agents tab's ready-made section are deleted; Create Agent and the Agent Teams sub-tab stay, `DuaNavKey.AgentCatalog` stays and goes straight back, and chat Explore more opens the Agents tab (`onOpenAgentCatalog` in `feature/chat/navigation/ChatEntries.kt`). The ready-made part is reversed on 23 Dec 2026, see the last decision. The Dua tab is the Dua AI home. Me is not in the dock; it opens from the Sidebar. Make and Computers live in the Sidebar.
- Owner decision 15 Dec 2026 deleted the hidden Computers feature; owner decision 18 Dec 2026 ("Bring it back") reverses that: the Computers screen (`feature/computers/`, entry in `feature/computers/navigation/ComputersEntries.kt`) and its Sidebar row (`DrawerDestination.Computer`, after Make, always shown, no flag) are back, wired to the owner-only `/api/computers` routes (list, pair code, remove) for PCs linked with the Dua helper (`apps/dua-helper` in Dua-Backend). The Jump back in card and `DuaFeatures.computers` stay deleted.
- Owner decision 15 Dec 2026: friend-circle features (friend groups, DMs, invites), Me Contacts/Friends shortcuts, Space group sharing/comments, and the friends picker in team creation are permanently removed from the Android app; friends have also been removed from the backend and database (backend PRs 194 and 195, migration 202701010001).
- Owner decision 19 Dec 2026 (Dua-Duet audit group A): the hidden Code screen, the Sidebar "Soon" rows (Library, Images, Videos, Meetings) and the demo Spreadsheet, Music and 3D model create tiles are deleted; `DuaNavKey.Code` and its entry in `feature/code/navigation/CodeEntries.kt` stay and go straight back.
- Owner decision 20 Dec 2026 (Dua-Duet audit group B): the Skill library screen is deleted, with its Browse all link in the composer's Quick Skills sheet; the Quick Skills sheet and Settings > Skills stay, and `DuaNavKey.SkillLibrary` and its entry in `feature/skills/navigation/SkillsEntries.kt` stay and go straight back.
- Owner decision 20 Dec 2026 (Dua-Duet audit group B): the Avatar editor is deleted for agents too (the profile one went on 19 Dec): Create Agent shows the avatar made from the agent's name, with no picker; owner decision 23 Dec 2026: the Edit agent screen (`DuaAgentSettingsScreen` in `feature/agentprofile/ui/DuaAgentSettingsScreen.kt`, opened by the pencil on an agent's profile and on its workspace) has the avatar options back in the screen itself (`AgentLookPicker` in `feature/agentprofile/ui/AgentLookPicker.kt`: Color, Face, Hat, Glasses, Item) for every agent the account may edit except Dua AI, which keeps the Dua mark (`AgentAvatar` in `core/ui/AgentProfileShared.kt`); `DuaNavKey.AvatarPicker` and its entry in `feature/avatar/navigation/AvatarEntries.kt` stay and go straight back.
- Owner decision 23 Dec 2026: the hidden demo screens are deleted (agent Mail, Agent API, Live Sites, Connect App and New Group; Settings Connectors, Add connector, Channels, Language and Storage), with the demo parts (Link Previews and Message folding, the profile plan pill, the Me follower counts and post tabs, the Runtimes sandbox rows, the engine tool switches and MCP Servers in Settings > Skills, the MCP switch in the Connectors sheet, and the agent profile's Connectors row).
- Owner decision 23 Dec 2026: ready-made agents are back as a list in the Agents tab, not as a screen: the "My agents" and "Ready-made" pills (`AgentsListPills` in `feature/agents/ui/ReadyMadeAgents.kt`), with no category strip, because most categories have one agent. My agents opens first, sorted by the newest chat. The old catalog screen stays deleted.
- Owner decision 24 Dec 2026: leaving a chat never ends its work, only Stop does. The chat goes on as a floating card inside the app (`FloatingChats` in `feature/chat/ui/FloatingChats.kt`), in the look of the owner's reference screenshots: a solid state colour, a small copy of the chat, its name in a pill, and a tab on the right edge when hidden. Approvals are answered in the full chat, not on the card. It never draws over other apps.
- Owner decision 25 Dec 2026: Me no longer lists the agents; "What you can do" takes their place and says what the app does. The agents stay in the Agents screen.

## Flags and tiles

`core/common/DuaFeatures.kt` still hides two parts, `mentionPickerEverywhere` and `agentKindBadge`.

`FACT:` `DuaFeatures.websiteTile` defaults to `true` (`core/common/DuaFeatures.kt`); the Website tile in `QuickActionSheetContent` (`core/ui/QuickActionSheetContent.kt`) uses that flag, and `createWebsite` in `ArtifactsRepository` (`core/data/ArtifactsRepository.kt`) makes one private page.

`FACT:` `DuaFeatures.slidesTile` defaults to `true` (`core/common/DuaFeatures.kt`); the Slides tile in `QuickActionSheetContent` (`core/ui/QuickActionSheetContent.kt`) uses that flag, and `createSlides` in `ArtifactsRepository` (`core/data/ArtifactsRepository.kt`) makes one private slide deck.

The Space viewer presents HTML artifacts with JavaScript, file and content access disabled through `lockDownArtifactWebView` (`feature/artifacts/ui/ArtifactsScreen.kt`).

There is no Dua | Work toggle and no swipe between screens.
