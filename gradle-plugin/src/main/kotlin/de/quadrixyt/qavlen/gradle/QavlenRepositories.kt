package de.quadrixyt.qavlen.gradle

import org.gradle.api.Project
import org.gradle.api.artifacts.dsl.RepositoryHandler
import org.gradle.api.artifacts.repositories.MavenArtifactRepository
import org.gradle.api.initialization.Settings
import org.gradle.api.initialization.resolve.RepositoriesMode
import org.gradle.api.internal.GradleInternal
import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.provider.ProviderFactory
import java.net.URI
import java.util.Properties
import javax.inject.Inject

private const val SETTINGS_REPOSITORY_MODE = "de.quadrixyt.qavlen.SETTINGS_REPOSITORY_MODE"
private const val MAVEN_CENTRAL_URL = "https://repo.maven.apache.org/maven2"
private const val PAPER_REPOSITORY_URL = "https://repo.papermc.io/repository/maven-public/"

/** Controls dependency repositories when the Qavlen plugin is applied in settings. */
public open class QavlenRepositorySettings @Inject constructor(objects: ObjectFactory) {
    /** Whether Qavlen may add missing repositories. Existing repository definitions take precedence. */
    public val enabled: Property<Boolean> = objects.property(Boolean::class.javaObjectType)

    /** Maven repository containing the Qavlen libraries and BOM. */
    public val libraryRepository: Property<String> = objects.property(String::class.java)
}

internal fun repositoryManagement(providers: ProviderFactory): Provider<Boolean> =
    providers.gradleProperty("qavlen.manageRepositories").map(String::toBooleanStrict).orElse(true)

internal fun libraryRepository(providers: ProviderFactory): Provider<String> =
    providers.gradleProperty("qavlen.repository").orElse("https://jitpack.io")

internal fun configureQavlenSettings(settings: Settings) {
    val options = settings.extensions.create("qavlenRepositories", QavlenRepositorySettings::class.java)
    options.enabled.convention(repositoryManagement(settings.providers))
    options.libraryRepository.convention(libraryRepository(settings.providers))
    settings.gradle.settingsEvaluated {
        val resolution = settings.dependencyResolutionManagement
        val mode = resolution.repositoriesMode.get()
        val enabled = options.enabled.get()
        val url = options.libraryRepository.get()
        val manageKspClasspath = settings.providers.gradleProperty("qavlen.manageKspClasspath")
            .map(String::toBooleanStrict).orNull
        if (enabled) resolution.repositories.addQavlenRepositories(URI.create(url), includePaper = true)
        settings.gradle.lifecycle.beforeProject { project ->
            project.extensions.extraProperties[SETTINGS_REPOSITORY_MODE] = mode
            project.extensions.extraProperties["$SETTINGS_REPOSITORY_MODE.enabled"] = enabled
            project.extensions.extraProperties["$SETTINGS_REPOSITORY_MODE.url"] = url
            // Keep KSP in the project classloader alongside the project's Kotlin plugin.
            // Applying KSP from the settings classloader cannot see Kotlin's Gradle classes.
            val manageKsp = manageKspClasspath ?: hasKotlinSources(project)
            if (manageKsp) {
                configureKspClasspath(project, enabled)
            }
            // The settings plugin already has the project plugin on its classpath.
            // Applying it here lets a consumer use one Qavlen plugin declaration
            // in settings and configure the qavlen extension in project scripts.
            project.pluginManager.apply("io.github.quadrixyt18.qavlen")
        }
    }
}

private fun hasKotlinSources(project: Project): Boolean =
    project.file("src").listFiles()?.any { it.isDirectory && it.resolve("kotlin").isDirectory } == true

private val managedKspVersion: String by lazy {
    val properties = Properties()
    requireNotNull(QavlenPlugin::class.java.getResourceAsStream("/qavlen/build.properties")).use(properties::load)
    requireNotNull(properties.getProperty("kspVersion"))
}

private fun configureKspClasspath(project: Project, manageRepositories: Boolean) {
    val script = project.buildscript
    if (manageRepositories) script.repositories.gradlePluginPortal()
    script.dependencies.add("classpath", "com.google.devtools.ksp:symbol-processing-gradle-plugin:$managedKspVersion")
}

internal fun configureQavlenProjectRepositories(project: Project, extension: QavlenExtension) {
    project.afterEvaluate {
        val extras = project.extensions.extraProperties
        if (!extension.manageRepositories.get() || extension.selectedModules.get().isEmpty()) return@afterEvaluate
        val paper = extension.selectedPlatform.get() in setOf("paper", "velocity")
        if (extras.has(SETTINGS_REPOSITORY_MODE)) {
            val mode = extras[SETTINGS_REPOSITORY_MODE] as RepositoriesMode
            val enabled = extras["$SETTINGS_REPOSITORY_MODE.enabled"] as Boolean
            if (!enabled || mode != RepositoriesMode.PREFER_PROJECT || project.repositories.isEmpty()) return@afterEvaluate
            extension.libraryRepository.convention(extras["$SETTINGS_REPOSITORY_MODE.url"] as String)
        } else if (project.usesUnmanagedCentralRepositories()) {
            project.checkCentralQavlenRepository(project.uri(extension.libraryRepository.get()))
            return@afterEvaluate
        }
        project.repositories.addQavlenRepositories(project.uri(extension.libraryRepository.get()), includePaper = paper)
    }
}

// Gradle's public project API has no path back to Settings. Read the policy only in project-only setups.
private fun Project.usesUnmanagedCentralRepositories(): Boolean {
    val resolution = (gradle as? GradleInternal)?.settings?.dependencyResolutionManagement ?: return false
    return resolution.repositoriesMode.get() != RepositoriesMode.PREFER_PROJECT ||
        (repositories.isEmpty() && resolution.repositories.isNotEmpty())
}

private fun Project.checkCentralQavlenRepository(url: URI) {
    val central = (gradle as GradleInternal).settings.dependencyResolutionManagement.repositories
    require(central.hasMaven(url)) {
        "Apply io.github.quadrixyt18.qavlen in settings to add Qavlen's repositories before Gradle locks them. " +
            "For a managed mirror, configure its URL or set qavlen.manageRepositories=false."
    }
}

private fun RepositoryHandler.addQavlenRepositories(qavlen: URI, includePaper: Boolean) {
    if (!hasMaven(qavlen)) {
        maven { repository ->
            repository.url = qavlen
            repository.content { it.includeGroup("com.github.QuadrixYT18.Qavlen") }
        }
    }
    if (!hasMaven(URI.create(MAVEN_CENTRAL_URL))) mavenCentral()
    if (includePaper && !hasMaven(URI.create(PAPER_REPOSITORY_URL))) {
        maven { repository ->
            repository.url = URI.create(PAPER_REPOSITORY_URL)
            repository.content { content ->
                content.includeGroup("io.papermc.paper")
                content.includeGroup("com.velocitypowered")
                content.includeGroup("com.mojang")
                content.includeGroup("net.md-5")
            }
        }
    }
}

private fun RepositoryHandler.hasMaven(uri: URI): Boolean =
    withType(MavenArtifactRepository::class.java).any {
        it.url.normalize().toString().trimEnd('/') ==
            uri.normalize().toString().trimEnd('/')
    }
