package ide.compose.application.ports

import ide.compose.domain.RecentProject

/** Local client cache of recently opened projects. */
interface RecentProjectStore {
    fun load(): List<RecentProject>
    fun record(project: RecentProject): List<RecentProject>
}
