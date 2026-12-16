package ide.compose.domain

/** One entry in the IDE's local recent-project cache. */
data class RecentProject(
    val name: String,
    val version: String,
    val path: String,
)
