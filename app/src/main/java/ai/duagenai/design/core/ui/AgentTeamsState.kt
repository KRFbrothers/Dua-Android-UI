package ai.duagenai.design.core.ui

import ai.duagenai.design.core.model.CreatedTeam
import ai.duagenai.design.core.model.TeamTemplate
import androidx.compose.runtime.Immutable

/** The Agent Teams sub-tab. [templates] is null until the first load ends. */
@Immutable
data class AgentTeamsState(
    val templates: List<TeamTemplate>? = null,
    val error: UiText? = null,
    /** True while a team is being made, so a second tap does nothing. */
    val creating: Boolean = false,
    /** Why the last Create failed, until the screen has shown it. */
    val createError: UiText? = null,
    /** The team that was just made, until the screen has taken it. */
    val created: CreatedTeam? = null,
)
