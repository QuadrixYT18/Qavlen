package de.quadrixyt.qavlen.gradle

import groovy.json.JsonSlurper
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.bundling.Jar
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JavaToolchainService
import org.gradle.process.ExecOperations
import org.gradle.work.DisableCachingByDefault
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.DigestInputStream
import java.security.MessageDigest
import java.time.Duration
import javax.inject.Inject

@Suppress("LongMethod")
internal fun configureRunTasks(project: Project, extension: QavlenExtension, platform: String) {
    val server = platform
    extension.runVersion.convention(
        project.provider {
            val apiVersion = extension.platformApi.get().substringAfterLast(':')
            if (server == "paper" || server == "folia") {
                Regex("""^\d+(?:\.\d+){1,2}""").find(apiVersion)?.value
                    ?: error("Set qavlen.runVersion to a valid Minecraft version.")
            } else {
                apiVersion
            }
        },
    )
    extension.runDirectory.convention(project.layout.projectDirectory.dir("run/$server"))
    project.pluginManager.withPlugin("java") {
        val toolchains = project.extensions.getByType(JavaToolchainService::class.java)
        val launcher = toolchains.launcherFor {
            it.languageVersion.set(extension.developmentJavaVersion.map(JavaLanguageVersion::of))
        }
        val download = project.tasks.register("qavlenDownloadServer", QavlenDownloadServerTask::class.java) {
            it.platform.set(server)
            it.version.set(extension.runVersion)
            it.allowUnstable.set(extension.runAllowUnstable)
            it.offline.set(project.gradle.startParameter.isOffline)
            it.serverJar.set(
                project.layout.buildDirectory.file(
                    extension.runVersion.map { version ->
                        require(version.matches(Regex("[A-Za-z0-9][A-Za-z0-9._+-]*"))) { "Invalid server version." }
                        "qavlen/servers/$server-$version.jar"
                    },
                ),
            )
        }
        val taskName = if (server == "velocity") {
            "runVelocity"
        } else if (server == "folia") {
            "runFolia"
        } else {
            "runServer"
        }
        val run = project.tasks.register(taskName, QavlenRunServerTask::class.java) {
            it.group = "qavlen development"
            it.description = "Builds the plugin and runs a $server server."
            it.serverJar.set(download.flatMap { task -> task.serverJar })
            it.pluginJar.set(project.tasks.named("jar", Jar::class.java).flatMap { task -> task.archiveFile })
            it.javaExecutable.set(launcher.map { tool -> tool.executablePath })
            it.runDirectory.set(extension.runDirectory)
            it.jvmArgs.set(extension.runJvmArgs)
            it.arguments.convention(if (server == "velocity") emptyList() else listOf("--nogui"))
        }
        project.afterEvaluate {
            val jarTask = if ("shadowJar" in project.tasks.names) "shadowJar" else "jar"
            run.configure {
                it.pluginJar.set(project.tasks.named(jarTask, Jar::class.java).flatMap { jar -> jar.archiveFile })
                it.enabled = extension.autoRun.get()
            }
            download.configure { it.enabled = extension.autoRun.get() }
            if (server != "velocity") {
                project.tasks.named("qavlenPaperRun").configure { it.enabled = extension.autoRun.get() }
            }
        }
    }
}

@DisableCachingByDefault(because = "Downloads a server build into the local project cache")
internal abstract class QavlenDownloadServerTask : DefaultTask() {
    @get:Input abstract val platform: Property<String>

    @get:Input abstract val version: Property<String>

    @get:Input abstract val allowUnstable: Property<Boolean>

    @get:Input abstract val offline: Property<Boolean>

    @get:Input abstract val apiBase: Property<String>

    @get:Input abstract val refresh: Property<Boolean>

    @get:OutputFile abstract val serverJar: RegularFileProperty

    init {
        group = "qavlen development"
        description = "Downloads the selected server build. Use --refresh to fetch the latest build."
        apiBase.convention("https://fill.papermc.io/v3")
        refresh.convention(false)
        outputs.upToDateWhen { false }
    }

    @org.gradle.api.tasks.options.Option(option = "refresh", description = "Download the latest build again")
    fun refresh() {
        refresh.set(true)
    }

    @TaskAction
    fun download() {
        val target = serverJar.get().asFile.toPath()
        if (Files.isRegularFile(target) && !refresh.get()) return
        if (offline.get()) throw GradleException("The server JAR is unavailable in offline mode: $target")
        ServerDownloads.download(platform.get(), version.get(), apiBase.get(), allowUnstable.get(), target)
    }
}

@DisableCachingByDefault(because = "Starts an interactive, long-running server process")
internal abstract class QavlenRunServerTask @Inject constructor(private val exec: ExecOperations) : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val serverJar: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val pluginJar: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val javaExecutable: RegularFileProperty

    @get:Internal abstract val runDirectory: DirectoryProperty

    @get:Input abstract val jvmArgs: ListProperty<String>

    @get:Input abstract val arguments: ListProperty<String>

    @TaskAction
    fun runServer() {
        val directory = runDirectory.get().asFile.toPath()
        val plugins = Files.createDirectories(directory.resolve("plugins"))
        val plugin = pluginJar.get().asFile.toPath()
        Files.copy(plugin, plugins.resolve(plugin.fileName), StandardCopyOption.REPLACE_EXISTING)
        exec.exec { spec ->
            spec.workingDir(directory.toFile())
            spec.executable(javaExecutable.get().asFile.absolutePath)
            spec.args(jvmArgs.get() + listOf("-jar", serverJar.get().asFile.absolutePath) + arguments.get())
            spec.standardInput = System.`in`
        }.assertNormalExitValue()
    }
}

internal object ServerDownloads {
    private const val USER_AGENT = "Qavlen (https://github.com/QuadrixYT18/Qavlen)"

    @Suppress("ThrowsCount")
    fun download(platform: String, version: String, apiBase: String, allowUnstable: Boolean, target: Path) {
        require(platform in setOf("paper", "folia", "velocity")) { "Unsupported server platform: $platform" }
        require(version.matches(Regex("[A-Za-z0-9][A-Za-z0-9._+-]*"))) { "Invalid server version: $version" }
        val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15))
            .followRedirects(HttpClient.Redirect.NORMAL).build()
        val base = apiBase.trimEnd('/')
        val buildsUri = URI.create("$base/projects/$platform/versions/$version/builds")
        validateUri(buildsUri, buildsUri)
        val response = client.send(request(buildsUri), HttpResponse.BodyHandlers.ofString())
        if (response.statusCode() != 200) throw GradleException("Server build lookup failed with HTTP ${response.statusCode()}: $buildsUri")
        val builds = JsonSlurper().parseText(response.body()) as? List<*>
            ?: throw GradleException("Unexpected server build response: $buildsUri")
        val candidates = builds.filterIsInstance<Map<*, *>>()
        val stable = candidates.filter { it["channel"] == "STABLE" }
        val selected = (stable.ifEmpty { if (allowUnstable) candidates else emptyList() })
            .maxByOrNull { (it["id"] as? Number)?.toLong() ?: -1L }
            ?: throw GradleException("No stable $platform build for $version. Set runAllowUnstable to opt in to prereleases.")
        val downloads = selected["downloads"] as? Map<*, *>
        val artifact = downloads?.get("server:default") as? Map<*, *>
            ?: throw GradleException("The selected build has no server:default download.")
        val url = URI.create(artifact["url"] as? String ?: throw GradleException("Missing server download URL."))
        validateUri(url, buildsUri)
        val checksum = (artifact["checksums"] as? Map<*, *>)?.get("sha256") as? String
            ?: throw GradleException("Missing server download SHA-256.")
        require(checksum.matches(Regex("[a-fA-F0-9]{64}"))) { "Invalid server download SHA-256." }
        Files.createDirectories(target.toAbsolutePath().parent)
        val temporary = Files.createTempFile(target.toAbsolutePath().parent, ".qavlen-", ".part")
        try {
            val download = client.send(request(url), HttpResponse.BodyHandlers.ofInputStream())
            download.body().use { body ->
                if (download.statusCode() != 200) throw GradleException("Server download failed with HTTP ${download.statusCode()}: $url")
                val digest = MessageDigest.getInstance("SHA-256")
                DigestInputStream(body, digest).use { Files.copy(it, temporary, StandardCopyOption.REPLACE_EXISTING) }
                val actual = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actual.equals(checksum, ignoreCase = true)) throw GradleException("Server download SHA-256 mismatch.")
            }
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    private fun request(uri: URI): HttpRequest = HttpRequest.newBuilder(uri)
        .timeout(Duration.ofMinutes(5)).header("User-Agent", USER_AGENT).GET().build()

    private fun validateUri(uri: URI, api: URI) {
        val local = api.scheme == "http" && api.host in setOf("localhost", "127.0.0.1", "::1", "[::1]")
        require(uri.scheme == "https" || (local && uri.scheme == "http" && uri.host == api.host)) {
            "Server downloads require HTTPS."
        }
    }
}
