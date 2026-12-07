package ai.duagenai.design.model

data class ChatUiMessage(
    val id: String,
    val isUser: Boolean,
    val thought: String = "",
    val answer: String = "",
    val isStreaming: Boolean = false
)

enum class ThinkingLevel(val apiValue: String, val label: String) {
    LOW("low", "Low"),
    MEDIUM("medium", "Medium"),
    HIGH("high", "High");

    fun next(): ThinkingLevel = when (this) {
        LOW -> MEDIUM
        MEDIUM -> HIGH
        HIGH -> LOW
    }
}
