package de.quadrixyt.qavlen.updater.standalone

import de.quadrixyt.qavlen.updater.SemanticVersion
import de.quadrixyt.qavlen.updater.UpdateChecker
import de.quadrixyt.qavlen.updater.UpdateEventListener
import de.quadrixyt.qavlen.updater.UpdateOptions
import de.quadrixyt.qavlen.updater.UpdateReleaseValidator
import de.quadrixyt.qavlen.updater.UpdateWorkflow
import de.quadrixyt.qavlen.updater.UpdateWorkflowOptions
import java.nio.file.Files
import java.nio.file.Path
import java.util.function.Consumer
import java.util.jar.JarFile

/**
 * Updates for an application that runs from its own JAR, such as a Minestom server, a JDA bot or any other plain JVM
 * application.
 *
 * The workflow downloads a newer release of the running JAR into an `updates` folder next to it and writes a stage
 * manifest. A running JVM cannot replace its own JAR, so the [de.quadrixyt.qavlen.updater.launcher.UpdateLauncher]
 * installs the staged file between two runs. Start the application through it and exit with
 * [de.quadrixyt.qavlen.updater.launcher.UpdateLauncher.RESTART_EXIT_CODE] when you want to apply an update.
 *
 * The layout beside `app.jar` is fixed so that the launcher finds everything again:
 * - `updates/` holds the staged release
 * - `.qavlen-updates/pending.properties` is the stage manifest, `.qavlen-updates/backups/` keeps replaced JARs
 */
public object StandaloneUpdates {
    /** Name of the folder, next to the JAR, that holds the manifest, downloads and backups. */
    public const val STATE_DIRECTORY: String = ".qavlen-updates"

    /** Name of the folder, next to the JAR, that holds the staged release. */
    public const val STAGING_DIRECTORY: String = "updates"

    /** Location of the stage manifest for the application JAR [jar]. */
    @JvmStatic
    public fun manifestOf(jar: Path): Path = stateOf(jar).resolve("pending.properties")

    /**
     * The JAR [application] was loaded from.
     *
     * @throws IllegalStateException when the class does not come from a JAR file, for example in an IDE run
     */
    @JvmStatic
    public fun runningJar(application: Class<*>): Path {
        val location = application.protectionDomain?.codeSource?.location?.takeIf { it.protocol == "file" }
            ?: throw IllegalStateException("${application.name} was not loaded from a file, so it cannot be updated")
        val path = Path.of(location.toURI()).toAbsolutePath().normalize()
        check(Files.isRegularFile(path) && path.fileName.toString().endsWith(".jar", ignoreCase = true)) {
            "${application.name} does not run from a JAR (found $path). Updates only work for a packaged application."
        }
        return path
    }

    /** Creates a workflow that checks GitHub Releases of [repository] for a newer version than [currentVersion]. */
    @JvmStatic
    @JvmOverloads
    public fun github(
        application: Class<*>,
        repository: String,
        currentVersion: String,
        options: UpdateOptions = UpdateOptions.defaults(),
        onEvent: UpdateEventListener = UpdateEventListener {},
        configure: Consumer<UpdateWorkflowOptions.Builder> = Consumer {},
    ): UpdateWorkflow {
        val checker = UpdateChecker.github(repository, currentVersion, options)
        try {
            return workflow(application, checker, onEvent, configure)
        } catch (failure: Exception) {
            checker.close()
            throw failure
        }
    }

    /**
     * Creates a workflow for any [checker] (Modrinth, Hangar, HTTP feed or your own provider). The checker's current
     * version is the installed version. Close the workflow when the application stops.
     */
    @JvmStatic
    @JvmOverloads
    public fun workflow(
        application: Class<*>,
        checker: UpdateChecker,
        onEvent: UpdateEventListener = UpdateEventListener {},
        configure: Consumer<UpdateWorkflowOptions.Builder> = Consumer {},
    ): UpdateWorkflow {
        val jar = runningJar(application)
        val entryPoint = mainClassOf(jar)
        val state = stateOf(jar)
        val builder = UpdateWorkflowOptions.builder().temporaryDirectory(state.resolve("downloads"))
        configure.accept(builder)
        val options = builder
            .installDirectory(jar.resolveSibling(STAGING_DIRECTORY))
            .installedArtifact(jar)
            .manifestPath(manifestOf(jar))
            .backupDirectory(state.resolve("backups"))
            .artifactName(jar.fileName.toString())
            .releaseValidator(
                UpdateReleaseValidator { candidate, version ->
                    validate(candidate, version, checker.currentVersion, entryPoint)
                },
            )
            .build()
        val workflow = UpdateWorkflow(checker, options, onEvent)
        try {
            workflow.verifyInstallation(checker.currentVersion)
            return workflow
        } catch (failure: Exception) {
            workflow.close()
            throw failure
        }
    }

    private fun stateOf(jar: Path): Path = jar.resolveSibling(STATE_DIRECTORY)

    private fun mainClassOf(jar: Path): String = JarFile(jar.toFile()).use { archive ->
        checkNotNull(archive.manifest?.mainAttributes?.getValue("Main-Class")) {
            "$jar has no Main-Class manifest attribute, so it is not an executable application JAR"
        }
    }

    internal fun validate(candidate: Path, expectedVersion: String, installedVersion: String, entryPoint: String) {
        require(SemanticVersion.compare(expectedVersion, installedVersion).let { it != null && it > 0 }) {
            "Update $expectedVersion is not newer than the installed $installedVersion"
        }
        val candidateEntry = JarFile(candidate.toFile()).use { it.manifest?.mainAttributes?.getValue("Main-Class") }
        require(candidateEntry == entryPoint) {
            "Update JAR belongs to a different application (Main-Class ${candidateEntry ?: "missing"}, expected $entryPoint)"
        }
    }
}
