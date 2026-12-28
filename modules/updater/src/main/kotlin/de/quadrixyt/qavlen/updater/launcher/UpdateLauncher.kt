package de.quadrixyt.qavlen.updater.launcher

import de.quadrixyt.qavlen.updater.ExternalUpdateInstaller
import de.quadrixyt.qavlen.updater.InstallerResult
import de.quadrixyt.qavlen.updater.standalone.StandaloneUpdates
import java.nio.file.Files
import java.nio.file.Path
import kotlin.system.exitProcess

/**
 * Starts an application JAR and installs updates staged by [StandaloneUpdates] between two runs.
 *
 * ```text
 * java -cp launcher/qavlen-updater.jar:launcher/kotlin-stdlib.jar \
 *   de.quadrixyt.qavlen.updater.launcher.UpdateLauncher --app server.jar --jvm -Xmx2G -- --port 25565
 * ```
 *
 * Before every start the launcher applies a pending update. The application is a child process. When it exits with
 * [RESTART_EXIT_CODE] the launcher starts it again, which installs a staged update on the way. Any other exit code ends
 * the launcher with the same code. If an update cannot be installed the previous version is started and the reason is
 * printed, so a broken update never keeps the server offline. The replaced JAR stays in `.qavlen-updates/backups` next to
 * the application.
 *
 * Keep the launcher classpath in its own folder, separate from the application JAR: a JVM that has the application
 * JAR open blocks replacing it on Windows.
 */
public object UpdateLauncher {
    /** Exit code of an application that wants to be started again, `75` (`EX_TEMPFAIL`). */
    public const val RESTART_EXIT_CODE: Int = 75

    private const val RAPID_RESTART_LIMIT = 5
    private const val RAPID_RESTART_WINDOW_MILLIS = 10_000L

    /** What the launcher runs. */
    public class Launch @JvmOverloads constructor(
        public val application: Path,
        public val javaCommand: String = Path.of(System.getProperty("java.home"), "bin", "java").toString(),
        public val jvmOptions: List<String> = emptyList(),
        public val arguments: List<String> = emptyList(),
    ) {
        init {
            require(application.fileName.toString().endsWith(".jar", ignoreCase = true)) { "The application must be a .jar file" }
        }
    }

    /** Runs until the application exits with something other than [RESTART_EXIT_CODE]. Returns its exit code. */
    @JvmStatic
    public fun run(launch: Launch): Int {
        val jar = launch.application.toAbsolutePath().normalize()
        require(Files.isRegularFile(jar)) { "Application JAR not found: $jar" }
        var rapid = 0
        while (true) {
            installPending(jar)
            val startedAt = System.currentTimeMillis()
            val code = startAndWait(launch, jar)
            if (code != RESTART_EXIT_CODE) return code
            rapid = if (System.currentTimeMillis() - startedAt < RAPID_RESTART_WINDOW_MILLIS) rapid + 1 else 0
            if (rapid >= RAPID_RESTART_LIMIT) {
                log("The application asked for a restart $RAPID_RESTART_LIMIT times within seconds. Giving up.")
                return RESTART_EXIT_CODE
            }
            log("Restarting the application")
        }
    }

    private fun installPending(jar: Path) {
        val manifest = StandaloneUpdates.manifestOf(jar)
        if (!Files.exists(manifest)) return
        val result = ExternalUpdateInstaller.install(manifest, jar.parent, jar)
        when (result) {
            InstallerResult.INSTALLED -> log("Installed the staged update into ${jar.fileName}")
            InstallerResult.NO_UPDATE -> Unit
            else -> log("The staged update was not installed ($result). Starting the current version.")
        }
    }

    private fun startAndWait(launch: Launch, jar: Path): Int {
        val command = buildList {
            add(launch.javaCommand)
            addAll(launch.jvmOptions)
            add("-jar")
            add(jar.toString())
            addAll(launch.arguments)
        }
        val process = ProcessBuilder(command).directory(jar.parent.toFile()).inheritIO().start()
        // Stopping the launcher (Ctrl+C, SIGTERM) stops the application too, so no orphaned server stays behind.
        val stopper = Thread { process.destroy() }
        Runtime.getRuntime().addShutdownHook(stopper)
        try {
            return process.waitFor()
        } finally {
            runCatching { Runtime.getRuntime().removeShutdownHook(stopper) }
        }
    }

    private fun log(message: String) {
        System.err.println("[qavlen-launcher] $message")
    }

    /** Parses `--app <jar> [--java <command>] [--jvm <option>]... [--] [application arguments]`. */
    @JvmStatic
    public fun parse(arguments: Array<String>): Launch {
        var application: Path? = null
        var java: String? = null
        val options = mutableListOf<String>()
        var index = 0
        while (index < arguments.size) {
            when (val argument = arguments[index]) {
                "--" -> return build(application, java, options, arguments.drop(index + 1))
                "--app" -> application = Path.of(arguments.valueAfter(index++))
                "--java" -> java = arguments.valueAfter(index++)
                "--jvm" -> options += arguments.valueAfter(index++)
                else -> throw IllegalArgumentException("Unknown argument '$argument'. $USAGE")
            }
            index++
        }
        return build(application, java, options, emptyList())
    }

    private fun build(application: Path?, java: String?, options: List<String>, rest: List<String>): Launch {
        val jar = requireNotNull(application) { "Missing --app. $USAGE" }
        return if (java == null) Launch(jar, jvmOptions = options, arguments = rest) else Launch(jar, java, options, rest)
    }

    private fun Array<String>.valueAfter(index: Int): String =
        getOrNull(index + 1) ?: throw IllegalArgumentException("${this[index]} needs a value. $USAGE")

    private const val USAGE = "Usage: --app <jar> [--java <command>] [--jvm <option>]... [-- <application arguments>]"

    /** Entry point: see the class documentation. */
    @JvmStatic
    public fun main(arguments: Array<String>) {
        val launch = try {
            parse(arguments)
        } catch (failure: IllegalArgumentException) {
            System.err.println(failure.message)
            exitProcess(2)
        }
        exitProcess(run(launch))
    }
}
