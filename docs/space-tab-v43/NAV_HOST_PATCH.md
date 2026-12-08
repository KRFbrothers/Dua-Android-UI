# Nav host patch — routing the Space tab

The app's real nav host (`app/src/main/java/ai/duagenai/design/nav/DuaGenAINavHost.kt`)
is not part of this design kit: it pulls in view models and screens that live in
the app module, so it cannot be compiled here. What CAN be compiled is in
`nav/SpaceRoute.kt` — the route constant, the destination composable, and the
tab mapping. This file is the three edits that connect them to the real host.

Everything below is additive. No existing route, screen or tab changes.

---

## 1. Add the route constant

In `object DuaGenAIRoutes`, next to `ARTIFACTS`:

```kotlin
const val ARTIFACTS = "artifacts"
/** The Space surface: Artifacts | Memory behind one segmented control. */
const val SPACE = "space"
```

**Why a new constant and not `ARTIFACTS`:** the `artifacts` route must keep
rendering the standalone `ArtifactsScreen` (the dock's current behaviour, and
what the existing nav tests assert). Space renders the shell. Reusing the
constant would silently change what `artifacts` shows.

## 2. Map the route to the Space tab

In `homeTabFor(route)`:

```kotlin
internal fun homeTabFor(route: String?): HomeTab? = when (route) {
    DuaGenAIRoutes.HOME -> HomeTab.Chats
    DuaGenAIRoutes.AGENTS -> HomeTab.Managed
    DuaGenAIRoutes.DISCOVER -> HomeTab.Discover
    DuaGenAIRoutes.ARTIFACTS -> HomeTab.Space
    DuaGenAIRoutes.SPACE -> HomeTab.Space      // <-- add this line
    DuaGenAIRoutes.ME -> HomeTab.Me
    else -> null
}
```

And in `NavController.navigateToTab(tab)`:

```kotlin
HomeTab.Space -> DuaGenAIRoutes.SPACE           // was: DuaGenAIRoutes.ARTIFACTS
```

**Why the tab now points at SPACE:** the dock's Space item should open the shell
(Artifacts | Memory), which is the whole point of this change. The `artifacts`
route still exists and still works — it is simply no longer what the dock's
Space item navigates to.

## 3. Register the destination

In the `NavHost`, next to the `ARTIFACTS` composable:

```kotlin
composable(DuaGenAIRoutes.SPACE) {
    SpaceDestination(
        // The SAME repositories the ARTIFACTS and MEMORY routes use — the shell
        // must not construct its own, or the two surfaces would show different
        // data.
        artifactsRepository = artifactsRepository,
        memoryRepository = memoryRepository,
        bottomBar = tabDock,
        onOpenInNewTab = { url -> /* the host's existing opener */ },
    )
}
```

`SpaceDestination` is in `nav/SpaceRoute.kt`. It renders the existing
`SpaceTabShell`; it does not re-implement it.

---

## What this does NOT change

- The `artifacts` and `memory` routes, and their screens, are untouched.
- The other four dock tabs (Chats / Agents / Discover / Me) are untouched.
- The selected-state logic is untouched: `homeTabFor` already derives the
  highlighted tab from the back stack, so adding `SPACE -> HomeTab.Space` is all
  the Space item needs to light up correctly.

## Verification status

The route constant, the destination composable and the tab mapping are in
`nav/SpaceRoute.kt` and are covered by `tests/SpaceNavTest.kt` (pure JVM). The
three edits above are **not applied to the real host** — that file is not in this
kit — so the dock-to-shell navigation is **not verified end to end**. It is
verified as far as this kit allows: the mapping function and the destination
composable.
