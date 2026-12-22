package ide.compose.application.ports

import ide.compose.domain.RecentProject


interface RecentProjectStore {
    fun load(): List<RecentProject>
    fun record(project: RecentProject): List<RecentProject>
}
