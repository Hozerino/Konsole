package ide.compose.application.ports

/**
 * Composite view of a project workspace. Clients should depend on the narrow
 * role interfaces ([ProjectIdentity], [ProjectLayout], [ProjectSources],
 * [ProjectAssets], or [ProjectConfiguration]) when they need only part of it.
 */
interface ProjectWorkspace :
    ProjectIdentity,
    ProjectLayout,
    ProjectSources,
    ProjectAssets,
    ProjectConfiguration
