package example.updater

import de.quadrixyt.qavlen.commands.CommandDefinition
import de.quadrixyt.qavlen.commands.CommandDispatcher
import de.quadrixyt.qavlen.config.YamlConfig
import de.quadrixyt.qavlen.paper.PaperCommands
import de.quadrixyt.qavlen.updater.UpdateChannel
import de.quadrixyt.qavlen.updater.UpdateOptions
import de.quadrixyt.qavlen.updater.UpdateWorkflow
import de.quadrixyt.qavlen.updater.paper.PaperUpdates
import org.bukkit.plugin.java.JavaPlugin
import java.time.Duration

class DemoPlugin : JavaPlugin() {
    private var workflow: UpdateWorkflow? = null

    override fun onEnable() {
        saveDefaultConfig()
        val config = YamlConfig.load(dataPath.resolve("config.yml"))
        val repository = config.getString("github.repository", "").trim()
        val commands = PaperCommands(this, CommandDispatcher())
        commands.register(
            CommandDefinition.builder("qupdatestatus")
                .permission("qavlen.updater.demo.status")
                .description("Show the plugin's current update state")
                .executes { context ->
                    val state = workflow?.state?.name ?: "DISABLED"
                    context.source.sendMessage("$name ${pluginMeta.version} · $state")
                }
                .build(),
        )
        if (repository.isEmpty()) return

        val assetPattern = config.getString("github.asset-pattern", "").ifBlank {
            Regex.escape(name) + """-.+\.jar"""
        }
        val channel = if (config.getBoolean("github.allow-prereleases", false)) UpdateChannel.BETA else UpdateChannel.STABLE
        val checkerOptions = UpdateOptions.builder()
            .assetPattern(assetPattern)
            .channel(channel)
            .githubToken { System.getenv("QAVLEN_GITHUB_TOKEN")?.takeIf(String::isNotBlank) }
            .build()

        workflow = PaperUpdates.github(this, repository, checkerOptions) { options ->
            options.autoDownload(config.getBoolean("auto-download", false))
                .installOnRestart(config.getBoolean("install-on-restart", false))
                .checkInterval(Duration.ofMinutes(config.getLong("check-interval-minutes", 30)))
            val backups = config.getInt("keep-backups", 3)
            if (backups > 0) options.backupDirectory(dataPath.resolve("update-backups"), backups)
        }.also(UpdateWorkflow::start)
    }

    override fun onDisable() {
        workflow?.close()
        workflow = null
    }
}
