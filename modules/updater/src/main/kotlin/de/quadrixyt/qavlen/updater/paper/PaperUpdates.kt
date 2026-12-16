package de.quadrixyt.qavlen.updater.paper

import de.quadrixyt.qavlen.updater.DownloadedUpdate
import de.quadrixyt.qavlen.updater.StagedUpdate
import de.quadrixyt.qavlen.updater.UpdateChecker
import de.quadrixyt.qavlen.updater.UpdateOptions
import de.quadrixyt.qavlen.updater.UpdateReleaseValidator
import de.quadrixyt.qavlen.updater.UpdateStageFileName
import de.quadrixyt.qavlen.updater.UpdateStaging
import de.quadrixyt.qavlen.updater.UpdateState
import de.quadrixyt.qavlen.updater.UpdateWorkflow
import de.quadrixyt.qavlen.updater.UpdateWorkflowOptions
import de.quadrixyt.qavlen.updater.isSafeUpdateFile
import de.quadrixyt.qavlen.updater.updateSha256
import io.papermc.paper.ServerBuildInfo
import net.kyori.adventure.key.Key
import org.bukkit.plugin.Plugin
import java.nio.file.Files
import java.nio.file.Path
import java.util.function.Consumer

/** Creates updaters that stage validated JARs for Paper or Folia's normal next-start mechanism. */
public object PaperUpdates {
    /**
     * Validates a locally supplied JAR and stages it in Paper's configured update folder.
     * Paper installs it on the next regular restart. This performs disk I/O synchronously.
     * The caller must trust the source of the JAR.
     */
    @JvmStatic
    public fun stageLocal(plugin: Plugin, jar: Path): StagedUpdate {
        val source = jar.toAbsolutePath().normalize()
        require(isSafeUpdateFile(source)) { "The local update must be a regular file without symbolic links" }
        val meta = plugin.pluginMeta
        val identity = PaperPluginIdentity(meta.name, meta.mainClass, meta.version)
        val candidate = requireNotNull(readPluginIdentity(source)) { "The local JAR has no valid plugin descriptor" }
        val server = plugin.server
        val plugins = server.pluginsFolder.toPath().toAbsolutePath().normalize()
        val installed = findInstalledPluginJar(plugins, codeSource(plugin), identity)
        val directory = checkNotNull(paperUpdateDirectory(plugins, server.updateFolder)) {
            "Paper updates are disabled by settings.update-folder"
        }
        val name = installed.fileName.toString()
        validatePaperStageTarget(directory, installed, identity.name, name)
        val folia = ServerBuildInfo.buildInfo().isBrandCompatible(Key.key("papermc", "folia"))
        val state = plugin.dataPath.toAbsolutePath().normalize().resolve(".qavlen-updates")
        val options = UpdateWorkflowOptions.builder()
            .installDirectory(directory)
            .installedArtifact(installed)
            .manifestPath(state.resolve("pending.properties"))
            .backupDirectory(state.resolve("backups"))
            .artifactName(name)
            .releaseValidator { file, version ->
                validatePaperJar(file, identity, version, server.minecraftVersion, folia)
            }
            .build()
        val staging = UpdateStaging(options)
        staging.verifyInstallation(identity.version, installed)
        val update = DownloadedUpdate(
            candidate.version,
            source,
            Files.size(source),
            updateSha256(source),
            source.toUri(),
            name,
        )
        return staging.stage(update)
    }

    /** Uses the plugin metadata version as the installed version and creates a GitHub release checker. */
    @JvmStatic
    @JvmOverloads
    public fun github(
        plugin: Plugin,
        repository: String,
        options: UpdateOptions = UpdateOptions.defaults(),
        configure: Consumer<UpdateWorkflowOptions.Builder> = Consumer {},
    ): UpdateWorkflow {
        val checker = UpdateChecker.github(repository, plugin.pluginMeta.version, options)
        try {
            return createWorkflow(plugin, checker, configure)
        } catch (failure: Exception) {
            checker.close()
            throw failure
        }
    }

    /** Kotlin convenience API. Close the returned workflow from the plugin's disable lifecycle. */
    @JvmSynthetic
    public fun workflow(
        plugin: Plugin,
        checker: UpdateChecker,
        configure: UpdateWorkflowOptions.Builder.() -> Unit = {},
    ): UpdateWorkflow = createWorkflow(plugin, checker) { options -> options.configure() }

    /** Java-friendly builder API. Close the returned workflow from the plugin's disable lifecycle. */
    @JvmStatic
    public fun workflow(
        plugin: Plugin,
        checker: UpdateChecker,
        configure: Consumer<UpdateWorkflowOptions.Builder>,
    ): UpdateWorkflow = createWorkflow(plugin, checker, configure)

    private fun createWorkflow(
        plugin: Plugin,
        checker: UpdateChecker,
        configure: Consumer<UpdateWorkflowOptions.Builder>,
    ): UpdateWorkflow {
        val meta = plugin.pluginMeta
        val identity = PaperPluginIdentity(meta.name, meta.mainClass, meta.version)
        require(releaseVersion(checker.currentVersion) == releaseVersion(identity.version)) {
            "The update checker version must match the installed plugin version"
        }
        val server = plugin.server
        val plugins = server.pluginsFolder.toPath().toAbsolutePath().normalize()
        val installed = findInstalledPluginJar(plugins, codeSource(plugin), identity)
        val updateDirectory = paperUpdateDirectory(plugins, server.updateFolder)
        val minecraftVersion = server.minecraftVersion
        val folia = ServerBuildInfo.buildInfo().isBrandCompatible(Key.key("papermc", "folia"))
        val state = plugin.dataPath.toAbsolutePath().normalize().resolve(".qavlen-updates")
        val builder = UpdateWorkflowOptions.builder().temporaryDirectory(state.resolve("downloads"))
        configure.accept(builder)
        if (updateDirectory != null) builder.installDirectory(updateDirectory)
        val options = builder
            .installedArtifact(installed)
            .manifestPath(state.resolve("pending.properties"))
            .releaseValidator(
                UpdateReleaseValidator { candidate, version ->
                    validatePaperJar(candidate, identity, version, minecraftVersion, folia)
                },
            )
            .stageFileName(
                UpdateStageFileName { downloaded ->
                    checkNotNull(updateDirectory) { "Paper updates are disabled by settings.update-folder" }
                    val name = downloaded.artifactName ?: installed.fileName.toString()
                    validatePaperStageTarget(updateDirectory, installed, identity.name, name)
                    name
                },
            )
            .build()
        val workflow = UpdateWorkflow(
            checker,
            options,
            onEvent = { event ->
                if (event.state == UpdateState.READY_TO_INSTALL) {
                    plugin.logger.info("Staged an update for the next regular server start")
                }
            },
        )
        try {
            if (workflow.verifyInstallation(identity.version)) {
                plugin.logger.info("Verified installed update ${identity.version} in ${installed.fileName}")
            }
            return workflow
        } catch (failure: Exception) {
            workflow.close()
            throw failure
        }
    }

    private fun codeSource(plugin: Plugin): Path? =
        plugin.javaClass.protectionDomain.codeSource?.location?.toURI()?.takeIf { it.scheme == "file" }?.let(Path::of)
}
