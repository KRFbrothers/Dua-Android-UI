# Feature template

Copy this when you build a **new** feature, or when the owner approves bringing an old screen fully onto the standard. Read `docs/ARCHITECTURE.md` first. `AGENTS.md` still wins on every rule.

Replace `Example` / `example` with the feature name (for example `Reminders` / `reminders`). All paths are under `app/src/main/java/ai/duagenai/design/`.

> Today, only part of the app looks like this. The newer features (Home, Agents, Memory, Space, Settings, Chat, Voice) already use Route + ViewModel + StateFlow, but their load states are named `Loading / Loaded / Error`, not `Success`, and several smaller screens still load data inside the screen. This template is the **target**, not a description of every screen today.

## 1. Files

```
feature/example/
├── data/
│   └── ExampleRepository.kt        ExampleItem, ExampleDataSource, RemoteExampleDataSource, ExampleRepository
├── ui/
│   ├── ExampleUiState.kt           Loading / Success / Error
│   ├── ExampleViewModel.kt         owns the state, calls the repository
│   ├── ExampleRoute.kt             connects ViewModel and Screen
│   └── ExampleScreen.kt            draws the UI, no data loading
└── navigation/
    └── ExampleEntries.kt           entry<DuaNavKey.Example> { ExampleRoute(...) }

Also edit (do not copy):
nav/DuaNavKeys.kt                    add the key
nav/DuaGenAINavHost.kt               create the ViewModel, call exampleEntries(...)
DuaGenAIApplication.kt               add initializer { ExampleViewModel.create(this) } to appViewModelFactory
app/src/main/res/values/strings.xml  every text the screen shows
app/src/test/java/ai/duagenai/design/feature/example/   tests
```

If the data is used by two or more features, put the data source and model in `core/data/` and `core/model/` instead of `feature/example/data/`.

## 2. Skeleton

### 2.1 `data/ExampleRepository.kt`

```kotlin
package ai.duagenai.design.feature.example.data

import ai.duagenai.design.data.ApiConfig            // core/network/ApiConfig after the move
import ai.duagenai.design.data.HttpClientProvider   // core/network after the move
import ai.duagenai.design.data.JsonHttpClient
import ai.duagenai.design.data.unwrapList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One row the Example screen shows. */
data class ExampleItem(
    val id: String,
    val title: String,
)

/** Where Example rows come from. An interface so tests can pass a fake. */
interface ExampleDataSource {
    suspend fun fetch(): List<ExampleItem>
}

/** Reads `GET /api/example`. The path must already exist in the backend contract. */
class RemoteExampleDataSource(
    private val client: JsonHttpClient = HttpClientProvider.client,
) : ExampleDataSource {
    override suspend fun fetch(): List<ExampleItem> = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow(
            method = "GET",
            url = ApiConfig.url("/api/example"),
            label = "Example",
        )
        val array = unwrapList(body, key = "items", label = "Example")
        (0 until array.length()).mapNotNull { i ->
            val o = array.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id", "").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            ExampleItem(id = id, title = o.optString("title", ""))
        }
    }
}

/** The only thing the ViewModel talks to. */
class ExampleRepository(
    private val source: ExampleDataSource = RemoteExampleDataSource(),
) {
    suspend fun load(): List<ExampleItem> = source.fetch()
}
```

A list with add / edit / delete and optimistic updates should extend `BaseRemoteRepository` instead, like `MemoryRepository` (`data/MemoryRepository.kt`).

### 2.2 `ui/ExampleUiState.kt`

```kotlin
package ai.duagenai.design.feature.example.ui

import ai.duagenai.design.feature.example.data.ExampleItem
import androidx.compose.runtime.Immutable

/** Everything the Example screen can be. Produced only by [ExampleViewModel]. */
@Immutable
sealed interface ExampleUiState {
    data object Loading : ExampleUiState
    data class Success(val items: List<ExampleItem>) : ExampleUiState
    /** [message] is the server's safe message, or null; the screen falls back to a string resource. */
    data class Error(val message: String?) : ExampleUiState
}
```

An empty list is `Success(emptyList())`, not an error. The screen shows the empty text for it.

### 2.3 `ui/ExampleViewModel.kt`

```kotlin
package ai.duagenai.design.feature.example.ui

import ai.duagenai.design.feature.example.data.ExampleRepository
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ExampleViewModel(
    private val repository: ExampleRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<ExampleUiState>(ExampleUiState.Loading)
    val uiState: StateFlow<ExampleUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    /** Called by [ExampleRoute] and by Retry. */
    fun load() {
        loadJob?.cancel()
        _uiState.value = ExampleUiState.Loading
        loadJob = viewModelScope.launch {
            _uiState.value = try {
                ExampleUiState.Success(repository.load())
            } catch (e: CancellationException) {
                throw e // never swallow cancellation
            } catch (e: Exception) {
                ExampleUiState.Error(e.message?.takeIf { it.isNotBlank() })
            }
        }
    }

    companion object {
        val REPOSITORY_KEY = object : CreationExtras.Key<ExampleRepository> {}

        fun create(extras: CreationExtras): ExampleViewModel = ExampleViewModel(
            repository = extras[REPOSITORY_KEY] ?: ExampleRepository(),
        )

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { create(this) }
        }
    }
}
```

Need one-time messages (snackbar, "saved")? Add `sealed interface ExampleUiEvent` and a `Channel(Channel.BUFFERED)` exposed with `receiveAsFlow()`, like `SettingsUiEvent` (`feature/settings/SettingsUiState.kt`). Need to survive process death? Store small values through `Handle` (`feature/TabViewModelSupport.kt`), like `HomeViewModel`.

### 2.4 `ui/ExampleRoute.kt`

```kotlin
package ai.duagenai.design.feature.example.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Collects [ExampleViewModel.uiState] and renders the stateless [ExampleScreen]. */
@Composable
fun ExampleRoute(
    viewModel: ExampleViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Load from a LaunchedEffect (not init) so Compose tests control timing, like the tab Routes.
    LaunchedEffect(viewModel) { viewModel.load() }
    ExampleScreen(
        uiState = uiState,
        onRetry = viewModel::load,
        onBack = onBack,
        modifier = modifier,
    )
}
```

### 2.5 `ui/ExampleScreen.kt`

```kotlin
package ai.duagenai.design.feature.example.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/** Draws [uiState]. Loads nothing, owns no data. */
@Composable
fun ExampleScreen(
    uiState: ExampleUiState,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme          // never Color(0xFF...)
    val space = LocalDuaGenAISpacing.current        // never raw padding numbers for layout
    Column(
        modifier
            .fillMaxSize()
            .background(scheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("example_screen"),
    ) {
        Row(Modifier.padding(horizontal = space.lg), verticalAlignment = Alignment.CenterVertically) {
            DuaIconButton(onClick = onBack, contentDescription = stringResource(R.string.back)) {
                Icon(DuaIcons.ArrowLeft, contentDescription = null)
            }
            Text(stringResource(R.string.example_title), style = MaterialTheme.typography.titleLarge)
        }
        when (uiState) {
            ExampleUiState.Loading -> Box(Modifier.fillMaxWidth().padding(space.lg), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            is ExampleUiState.Error -> Column(Modifier.padding(space.lg)) {
                Text(uiState.message ?: stringResource(R.string.example_load_error), color = scheme.error)
                TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.example_retry))
                }
            }
            is ExampleUiState.Success -> if (uiState.items.isEmpty()) {
                Text(stringResource(R.string.example_empty), modifier = Modifier.padding(space.lg))
            } else {
                LazyColumn(contentPadding = PaddingValues(space.lg)) {
                    items(uiState.items, key = { it.id }) { item ->
                        Text(item.title, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
            }
        }
    }
}
```

Add a `@Preview` wrapped in `DuaGenAITheme` for each state.

### 2.6 `navigation/ExampleEntries.kt`

```kotlin
package ai.duagenai.design.feature.example.navigation

import ai.duagenai.design.feature.example.ui.ExampleRoute
import ai.duagenai.design.feature.example.ui.ExampleViewModel
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

internal fun EntryProviderScope<NavKey>.exampleEntries(
    viewModel: ExampleViewModel,
    navigator: DuaNavigator,
) {
    entry<DuaNavKey.Example> {
        ExampleRoute(viewModel = viewModel, onBack = navigator::popBack)
    }
}
```

### 2.7 Wiring (edits, not new files)

```kotlin
// nav/DuaNavKeys.kt, inside sealed interface DuaNavKey (keys always stay in this file)
@Serializable data object Example : DuaNavKey

// DuaGenAIApplication.kt, inside appViewModelFactory's viewModelFactory { ... } (not core/di/AppContainer.kt: core must not import feature)
initializer { ExampleViewModel.create(this) }

// nav/DuaGenAINavHost.kt, next to the other ViewModels
val exampleViewModel: ExampleViewModel = viewModel(factory = tabFactory ?: ExampleViewModel.Factory)

// nav/DuaGenAINavHost.kt, inside entryProvider { ... } next to mainTabEntries(...)
exampleEntries(viewModel = exampleViewModel, navigator = navigator)

// anywhere that opens it
navigator.navigate(DuaNavKey.Example)
```

If the feature is not ready to show, add a flag to `DuaFeatures` (`core/ui/DuaFeatures.kt`) that hides only the way in, and list it in `showAllForTests` / `resetForTests`.

## 3. Naming rules

| Thing | Name | Example |
| --- | --- | --- |
| Package | lowercase, one word, no underscores | `feature.nextactions` |
| Screen composable and file | `<Name>Screen` | `ExampleScreen.kt` |
| Route composable and file | `<Name>Route` | `ExampleRoute.kt` |
| ViewModel | `<Name>ViewModel` | `ExampleViewModel` |
| Screen state | `<Name>UiState` with `Loading`, `Success`, `Error` | `ExampleUiState.Success` |
| One-time events | `<Name>UiEvent` | `ExampleUiEvent.ShowMessage` |
| Repository | `<Name>Repository` | `ExampleRepository` |
| Data source | `<Name>DataSource` interface, `Remote<Name>DataSource`, optional `InMemory<Name>DataSource` | `RemoteExampleDataSource` |
| Model | noun plus `Item` for a list row | `ExampleItem` |
| Nav key | `DuaNavKey.<Name>` in `nav/DuaNavKeys.kt` | `DuaNavKey.Example` |
| Entry function | `<name>Entries()` | `exampleEntries()` |
| Strings | `<feature>_<what>` in `strings.xml` | `example_load_error` |
| Test tags | `<feature>_<what>` | `example_screen` |
| Flags | `DuaFeatures.<camelCase>` | `DuaFeatures.example` |

No `V2`, `New` or `Copy` in a name (`AGENTS.md` 6.9). A Kotlin file name must be unique in the app.

## 4. Checklist a new feature must pass

Structure
- [ ] Files are in `feature/<name>/ui`, `data` and `navigation` as above. Shared code is in `core/`, not copied.
- [ ] The feature does not import another feature's `ui` or `data`.
- [ ] The nav key is in `nav/DuaNavKeys.kt`; the `entry<…>` block is in `feature/<name>/navigation/`.
- [ ] The ViewModel is registered in `appViewModelFactory` (`DuaGenAIApplication.kt`).

State and data
- [ ] `<Name>UiState` has `Loading`, `Success` and `Error`; empty data is `Success` with an empty list.
- [ ] The screen is stateless about data: it gets `uiState` and callbacks. Only small UI choices (a selected chip) use `rememberSaveable`.
- [ ] Every `catch` re-throws `CancellationException`.
- [ ] HTTP goes through `HttpClientProvider.client` and `ApiConfig.url(...)`. No URL, host or token in the feature.
- [ ] Any new backend path or field is already in the backend's `API_CONTRACT.md` (`AGENTS.md` section 7).

UI (Botanical Glass)
- [ ] No hardcoded colour; only `MaterialTheme.colorScheme` and `core/designsystem` tokens (6.12).
- [ ] Every tap target is at least 48dp (6.13).
- [ ] Every visible text and `contentDescription` is in `strings.xml` (6.14).
- [ ] Compose only, no XML layout (6.11). Shared pieces come from `core/ui`.
- [ ] Owner approved the design on the Botanical Glass canvas first (6.19).

Flags
- [ ] If the feature is hidden, a `DuaFeatures` flag hides the way in; the screen and entry stay.

Tests and PR
- [ ] ViewModel test for Loading → Success, Loading → Error, and Retry, with a fake `ExampleDataSource`.
- [ ] Compose UI test for each state (`@Config(sdk = [34])` like the other tests).
- [ ] `docs/SCREENS.md` counts and paths updated if files were added or moved (CI checks them).
- [ ] PR is a draft against `main`, carries the short Hinglish summary (6.5), and `PR checks` and `AGENTS.md claims` are green on the head commit. Tests, lint and R8 run on GitHub Actions only (6.18).
