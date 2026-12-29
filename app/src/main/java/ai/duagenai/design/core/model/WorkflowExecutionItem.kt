package ai.duagenai.design.core.model

/** One workflow execution from `GET /api/workflow-executions`. */
data class WorkflowExecutionItem(
    val id: String,
    val workflowId: String,
    val title: String,
    val status: String,
    val attempt: Int = 1,
    val cancelRequested: Boolean = false,
    val createdAt: String = "",
    val updatedAt: String = "",
    val finishedAt: String? = null,
    val error: String? = null,
)
