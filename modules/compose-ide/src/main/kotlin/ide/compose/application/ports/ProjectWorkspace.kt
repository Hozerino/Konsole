package ide.compose.application.ports


interface ProjectWorkspace :
    ProjectIdentity,
    ProjectLayout,
    ProjectSources,
    ProjectAssets,
    ProjectConfiguration
