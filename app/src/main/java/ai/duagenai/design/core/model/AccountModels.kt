package ai.duagenai.design.core.model

data class BackendConfig(
    val realtimeEnabled: Boolean = false,
    val passwordResetEnabled: Boolean = true,
)

data class AccountProfile(
    val id: String = "",
    val email: String = "",
    val displayName: String = "",
    val avatarUrl: String = "",
    val phoneNumber: String = "",
    val about: String = "",
    val username: String = "",
    val links: String = "",
    val location: String = "",
    val gender: String = "",
    val tags: List<String> = emptyList(),
)

data class RealtimeConfig(
    val enabled: Boolean = false,
    val url: String = "",
    val anonKey: String = "",
    val tables: List<String> = emptyList(),
)

data class AccountSessionSnapshot(
    val configured: Boolean = false,
    val user: AccountProfile? = null,
    val aiAccess: Boolean = false,
    val realtime: RealtimeConfig = RealtimeConfig(),
)
