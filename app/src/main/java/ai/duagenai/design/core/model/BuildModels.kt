package ai.duagenai.design.core.model

/** One file in a proposal. [content] is absent for a delete; [baseSha] for a create. */
data class BuildFileChange(
    val path: String,
    val action: String,
    val content: String?,
    val baseSha: String?,
    val additions: Int,
    val deletions: Int,
)

/** The `proposal` SSE event. Nothing in it has been written anywhere yet. */
data class BuildProposal(
    val id: String,
    val repository: String,
    val baseBranch: String,
    val branch: String,
    val title: String,
    val summary: String,
    val files: List<BuildFileChange>,
)

/** `POST /api/build/pr` result. */
data class BuildPullRequest(
    val url: String,
    val number: Int,
    val existing: Boolean,
)

/** What one Build chat turn produced. */
data class BuildReply(
    val text: String,
    val proposal: BuildProposal?,
)
