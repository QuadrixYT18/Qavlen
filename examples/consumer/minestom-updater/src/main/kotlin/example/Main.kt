package example

import de.quadrixyt.qavlen.commands.CommandDispatcher
import de.quadrixyt.qavlen.commands.command
import de.quadrixyt.qavlen.minestom.MinestomCommands
import de.quadrixyt.qavlen.updater.UpdateOptions
import de.quadrixyt.qavlen.updater.UpdateResult
import de.quadrixyt.qavlen.updater.UpdateState
import de.quadrixyt.qavlen.updater.UpdateWorkflow
import de.quadrixyt.qavlen.updater.launcher.UpdateLauncher
import de.quadrixyt.qavlen.updater.standalone.StandaloneUpdates
import net.minestom.server.MinecraftServer
import java.time.Duration
import java.util.Properties
import kotlin.system.exitProcess

/** Change this to the GitHub repository that publishes your server's releases, as `owner/name`. */
private const val REPOSITORY = "your-name/your-server"

/** Any class of the application will do: Qavlen finds the running jar from it. */
private object App

private fun currentVersion(): String = Properties().apply {
    App::class.java.getResourceAsStream("/version.properties")?.use(::load)
}.getProperty("version", "0.0.0")

/** `null` when the server does not run from a jar, for example from the IDE. The server then simply runs without updates. */
private fun createUpdates(version: String): UpdateWorkflow? = try {
    StandaloneUpdates.github(
        App::class.java,
        REPOSITORY,
        version,
        UpdateOptions.defaults(),
        onEvent = { event ->
            if (event.state == UpdateState.READY_TO_INSTALL) println("Update ${event.detail} is staged. Run /update restart to install it.")
        },
    ) { options ->
        // Download new releases and stage them. Nothing is installed while the server runs.
        options.autoDownload(true).installOnRestart(true).checkInterval(Duration.ofHours(1))
    }
} catch (reason: IllegalStateException) {
    println("Updates are disabled: ${reason.message}")
    null
}

fun main() {
    val version = currentVersion()
    val server = MinecraftServer.init()
    val updates = createUpdates(version)

    // Only the console holds permissions by default, so /update cannot be used by players.
    val commands = MinestomCommands(MinecraftServer.getCommandManager(), MinecraftServer.getConnectionManager(), CommandDispatcher())
    commands.register(command("version") { root -> root.executes { it.reply("Running version $version") } })
    commands.register(
        command("update") { root ->
            root.description("Checks for and installs server updates")
            root.permission("example.update")
            root.subcommand("check") { check ->
                check.executes { context ->
                    val workflow = updates ?: return@executes context.reply("Updates are disabled.")
                    workflow.check().thenAccept { result ->
                        when (result) {
                            is UpdateResult.Available -> context.reply("Version ${result.latestVersion} is available and will be staged.")
                            is UpdateResult.UpToDate -> context.reply("You are on the latest version.")
                            is UpdateResult.Failed -> context.reply("The check failed: ${result.reason}")
                        }
                    }
                }
            }
            root.subcommand("restart") { restart ->
                restart.executes { context ->
                    val staged = updates?.pendingUpdate() ?: return@executes context.reply("No update is staged.")
                    context.reply("Restarting to install ${staged.version}...")
                    // Stop cleanly, then ask the UpdateLauncher to install the staged update and start again.
                    MinecraftServer.stopCleanly()
                    exitProcess(UpdateLauncher.RESTART_EXIT_CODE)
                }
            }
        },
    )

    Runtime.getRuntime().addShutdownHook(Thread { updates?.close() })
    updates?.start()
    println("Starting version $version")
    server.start("0.0.0.0", 25565)
}
