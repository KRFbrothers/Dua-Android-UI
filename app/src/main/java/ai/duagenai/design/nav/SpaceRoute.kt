package ai.duagenai.design.nav

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ai.duagenai.design.data.ArtifactsRepository
import ai.duagenai.design.data.MemoryRepository
import ai.duagenai.design.screens.SpaceTab
import ai.duagenai.design.screens.SpaceTabShell

/* ============================================================================
 *  The Space route
 *
 *  WHY THIS FILE EXISTS
 *  --------------------
 *  v38 built [SpaceTabShell] — the Artifacts | Memory surface — but nothing
 *  routed to it: it was reachable only from a preview. This file gives it a
 *  route and a bottom-nav destination, so the Space tab in the dock opens the
 *  shell.
 *
 *  IT DOES NOT RE-IMPLEMENT THE SHELL
 *  ----------------------------------
 *  [SpaceDestination] renders the EXISTING [SpaceTabShell] with the SAME
 *  repositories the Artifacts and Memory routes already use. There is no second
 *  shell, no second Artifacts list, no second Memory list.
 *
 *  HOW THIS RELATES TO THE REAL NAV HOST
 *  -------------------------------------
 *  The app's real `DuaGenAINavHost.kt` lives in the app module and pulls in
 *  view models and screens that are not part of this design kit, so it cannot be
 *  compiled here. This file is the part that CAN be: the route constant, the
 *  tab mapping, and the destination composable. `NAV_HOST_PATCH.md` (next to
 *  this file) lists the three edits to apply to the real host, with the exact
 *  context lines — that is the honest form of "route it in the nav host" when
 *  the host itself is not in this kit.
 * ==========================================================================*/

/**
 * The Space destination.
 *
 * @param artifactsRepository the SAME repository the Artifacts route uses.
 * @param memoryRepository the SAME repository the Memory route uses.
 * @param onOpenInNewTab forwarded to both screens, so the shared "open in new
 *   tab" behaviour is identical whether a screen is reached through Space or
 *   through its own route.
 */
@Composable
fun SpaceDestination(
    artifactsRepository: ArtifactsRepository,
    memoryRepository: MemoryRepository,
    modifier: Modifier = Modifier,
    initialTab: SpaceTab = SpaceTab.Artifacts,
    onOpenInNewTab: ((String) -> Unit)? = null,
    onSignIn: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    onNew: () -> Unit = {},
) {
    SpaceTabShell(
        artifactsRepository = artifactsRepository,
        memoryRepository = memoryRepository,
        modifier = modifier,
        initialTab = initialTab,
        onOpenInNewTab = onOpenInNewTab,
        onSignIn = onSignIn,
        bottomBar = bottomBar,
        onNew = onNew,
    )
}
