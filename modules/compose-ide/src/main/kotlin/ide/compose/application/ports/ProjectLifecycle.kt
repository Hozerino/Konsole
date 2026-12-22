package ide.compose.application.ports

/**
 * Composite project lifecycle port. Clients that only inspect compatibility
 * or open/create projects should depend on the corresponding narrow role.
 */
interface ProjectLifecycle : ProjectCompatibility, ProjectOpener, ProjectCreator
