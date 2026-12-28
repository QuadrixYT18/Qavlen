package de.quadrixyt.qavlen.gradle

import org.gradle.api.Action
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.DuplicatesStrategy
import org.gradle.api.file.FileCopyDetails
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.initialization.Settings
import org.gradle.api.plugins.JavaApplication
import org.gradle.api.plugins.UnknownPluginException
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.JavaExec
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.SourceSetContainer
import org.gradle.api.tasks.Sync
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.TaskProvider
import org.gradle.api.tasks.bundling.Jar
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JavaToolchainService
import org.gradle.language.jvm.tasks.ProcessResources
import org.gradle.process.ExecOperations
import org.gradle.work.DisableCachingByDefault
import java.nio.file.Files
import java.util.Locale
import java.util.zip.ZipFile
import javax.inject.Inject

/** Adds opt-in Qavlen dependencies to a JVM project. */
public class QavlenPlugin : Plugin<Any> {
    override fun apply(target: Any) {
        when (target) {
            is Settings -> configureQavlenSettings(target)
            is Project -> configureProject(target)
            else -> error("Apply the Qavlen plugin to Gradle settings or a JVM project.")
        }
    }

    private fun configureProject(project: Project) {
        val extension = project.extensions.create("qavlen", QavlenExtension::class.java, project)
        project.pluginManager.withPlugin("com.google.devtools.ksp") { extension.kspPluginApplied.set(true) }
        project.pluginManager.withPlugin("java") { extension.javaPluginApplied.set(true) }
        registerDiagnosticTasks(project, extension)
        registerMetadataTasks(project, extension)
        configureDevelopmentTasks(project, extension)
        configureShadow(project, extension)
        registerLauncherTask(project, extension)
        configureQavlenProjectRepositories(project, extension)
        configureTranslationScanning(project)
    }

    private fun configureTranslationScanning(project: Project) {
        project.pluginManager.withPlugin("java") {
            val scan = project.tasks.register("qavlenScanTranslations", QavlenScanTranslationsTask::class.java)
            project.tasks.named("processResources", ProcessResources::class.java).configure { it.dependsOn(scan) }
        }
    }

    private fun configureDevelopmentTasks(project: Project, extension: QavlenExtension) {
        project.pluginManager.withPlugin("java") {
            val javaLauncher = project.extensions.getByType(JavaToolchainService::class.java)
                .launcherFor { spec ->
                    spec.languageVersion.set(extension.developmentJavaVersion.map { version -> JavaLanguageVersion.of(version) })
                }
            project.tasks.register("qavlenPaperRun", QavlenPaperRunTask::class.java) { task ->
                task.serverJar.set(extension.paperServerJar)
                task.workingDirectory.set(extension.paperServerDirectory)
                task.arguments.set(extension.paperServerArguments)
                task.javaExecutable.set(javaLauncher.map { it.executablePath })
            }
            val jarTask = project.tasks.named("jar", Jar::class.java)
            project.tasks.named("qavlenVerifyJar", QavlenVerifyJarTask::class.java).configure { task ->
                task.jarFile.set(jarTask.flatMap { it.archiveFile })
                task.dependsOn(jarTask)
            }
            val metadataTask = project.tasks.named("qavlenGenerateMetadata", QavlenGenerateMetadataTask::class.java)
            project.tasks.named("processResources", ProcessResources::class.java).configure { resources ->
                resources.from(metadataTask.flatMap { it.outputFile })
                val velocityMetadata =
                    project.tasks.named("qavlenGenerateVelocityMetadata", QavlenGenerateVelocityMetadataTask::class.java)
                resources.from(velocityMetadata.flatMap { it.outputFile })
            }
            project.pluginManager.withPlugin("application") {
                val sourceSets = project.extensions.getByType(SourceSetContainer::class.java)
                project.tasks.register("qavlenMinestomRun", JavaExec::class.java) { task ->
                    task.group = "qavlen development"
                    task.description = "Runs the configured standalone Minestom application."
                    task.classpath = sourceSets.named("main").get().runtimeClasspath
                    task.mainClass.set(extension.minestomMainClass)
                    task.args(extension.minestomArguments.get())
                    task.javaLauncher.set(javaLauncher)
                }
            }
        }
    }

    private fun registerDiagnosticTasks(project: Project, extension: QavlenExtension) {
        project.tasks.register("qavlenInfo", QavlenInfoTask::class.java) { task ->
            task.version.set(extension.version)
            task.modules.set(extension.selectedModules)
            task.platform.set(extension.selectedPlatform)
        }
        project.tasks.register("qavlenCheck", QavlenCheckTask::class.java) { task ->
            task.version.set(extension.version)
            task.modules.set(extension.selectedModules)
            task.scopes.set(extension.selectedDependencyScopes)
            task.platform.set(extension.selectedPlatform)
            task.processors.set(extension.selectedProcessors)
            task.kspPluginApplied.set(extension.kspPluginApplied)
            task.javaPluginApplied.set(extension.javaPluginApplied)
        }
        project.tasks.register("qavlenDoctor", QavlenDoctorTask::class.java) { task ->
            task.version.set(extension.version)
            task.modules.set(extension.selectedModules)
            task.scopes.set(extension.selectedDependencyScopes)
            task.platform.set(extension.selectedPlatform)
            task.developmentJavaVersion.set(extension.developmentJavaVersion)
            task.processors.set(extension.selectedProcessors)
            task.kspPluginApplied.set(extension.kspPluginApplied)
            task.javaPluginApplied.set(extension.javaPluginApplied)
        }
        project.tasks.register("qavlenDependencies", QavlenDependenciesTask::class.java) { task ->
            task.modules.set(extension.selectedModules)
            task.scopes.set(extension.selectedDependencyScopes)
            task.platform.set(extension.selectedPlatform)
        }
    }

    private fun registerMetadataTasks(project: Project, extension: QavlenExtension) {
        project.tasks.register("qavlenGenerateMetadata", QavlenGenerateMetadataTask::class.java) { task ->
            task.pluginName.set(extension.paper.name)
            task.pluginDescription.set(extension.paper.description)
            task.authors.set(extension.paper.authors)
            task.website.set(extension.paper.website)
            task.prefix.set(extension.paper.prefix)
            task.load.set(extension.paper.load)
            task.dependencies.set(extension.paper.dependencies)
            task.softDependencies.set(extension.paper.softDependencies)
            task.loadBefore.set(extension.paper.loadBefore)
            task.provides.set(extension.paper.provides)
            task.libraries.set(extension.paper.libraries)
            task.mainClass.set(extension.paper.mainClass)
            task.apiVersion.set(extension.paper.apiVersion)
            task.foliaSupported.set(extension.paper.foliaSupported)
            task.enabledByConfiguration.set(
                extension.paper.generateMetadata.zip(extension.selectedPlatform) { requested, platform ->
                    requested && platform == "paper"
                },
            )
            task.version.set(extension.projectVersion)
            task.outputFile.set(project.layout.buildDirectory.file("generated/qavlen/plugin.yml"))
        }
        project.tasks.register("qavlenVerifyJar", QavlenVerifyJarTask::class.java) { task ->
            task.jarFile.set(project.layout.buildDirectory.file("libs/${project.name}-${project.version}.jar"))
            task.platform.set(extension.selectedPlatform)
        }
        project.tasks.register("qavlenGenerateVelocityMetadata", QavlenGenerateVelocityMetadataTask::class.java) { task ->
            task.id.set(extension.velocity.id)
            task.pluginName.set(extension.velocity.name)
            task.pluginDescription.set(extension.velocity.description)
            task.url.set(extension.velocity.url)
            task.authors.set(extension.velocity.authors)
            task.version.set(extension.projectVersion)
            task.mainClass.set(extension.velocity.mainClass)
            task.dependencies.set(extension.velocity.dependencies)
            task.optionalDependencies.set(extension.velocity.optionalDependencies)
            task.provides.set(extension.velocity.provides)
            task.enabledByConfiguration.set(
                extension.velocity.generateMetadata.zip(extension.selectedPlatform) { requested, platform ->
                    requested && platform == "velocity"
                },
            )
            task.outputFile.set(project.layout.buildDirectory.file("generated/qavlen/velocity-plugin.json"))
        }
    }

    /**
     * `qavlenLauncherJars` copies the updater and its libraries into a folder for `UpdateLauncher`. The launcher must
     * not run from the application JAR, because a JVM that holds the JAR open blocks replacing it on Windows.
     */
    private fun registerLauncherTask(project: Project, extension: QavlenExtension) {
        val launcher = project.configurations.create("qavlenLauncher") { configuration ->
            configuration.isCanBeConsumed = false
            configuration.isCanBeResolved = true
            configuration.description = "Libraries of the Qavlen UpdateLauncher."
        }
        project.dependencies.addProvider(
            launcher.name,
            project.providers.provider { extension.launcherDependency() },
        )
        project.tasks.register("qavlenLauncherJars", Sync::class.java) { task ->
            task.group = "qavlen development"
            task.description = "Copies the UpdateLauncher and its libraries to qavlen.launcherDirectory."
            task.from(launcher)
            task.into(extension.launcherDirectory)
        }
    }

    /**
     * The updater and `UpdateLauncher` run the application as `java -jar`, so the JAR of a Minestom application must
     * declare its main class. Manifest attributes are not resolved lazily by Gradle, so the value is read once the
     * build script is evaluated. A missing main class fails when the JAR is built, not for other tasks.
     */
    private fun configureMinestomJar(project: Project, extension: QavlenExtension, shadowJar: TaskProvider<Jar>) {
        val configure = {
            if (extension.selectedPlatform.orNull == "minestom") {
                val main = project.extensions.findByType(JavaApplication::class.java)?.mainClass?.orNull
                    ?: extension.minestomMainClass.orNull
                shadowJar.configure { task ->
                    if (main != null) {
                        task.manifest.attributes(mapOf("Main-Class" to main))
                    } else {
                        task.doFirst {
                            throw GradleException(
                                "A Minestom application JAR needs a main class. " +
                                    "Set application { mainClass.set(...) } or qavlen { minestomMainClass.set(...) }.",
                            )
                        }
                    }
                }
            }
        }
        if (project.state.executed) configure() else project.afterEvaluate { configure() }
    }

    private fun configureShadow(project: Project, extension: QavlenExtension) {
        project.pluginManager.withPlugin("com.gradleup.shadow") {
            val shadowJar = project.tasks.named("shadowJar", Jar::class.java)
            shadowJar.configure { task ->
                if (extension.jarFileName.isPresent) task.archiveFileName.set(extension.jarFileName)
                task.eachFile(
                    Action<FileCopyDetails> { details ->
                        if (
                            details.path.startsWith("META-INF/services/") ||
                            details.path == "META-INF/qavlen/components" ||
                            details.path.endsWith(".kotlin_module")
                        ) {
                            details.duplicatesStrategy = DuplicatesStrategy.INCLUDE
                        }
                    },
                )
                val transformersMethod = task.javaClass.methods.firstOrNull { method ->
                    method.name == "getTransformers" && method.parameterCount == 0
                }
                val transformers = transformersMethod?.invoke(task)
                val transformerValues = transformers?.javaClass?.methods
                    ?.firstOrNull { method -> method.name == "get" && method.parameterCount == 0 }
                    ?.invoke(transformers) as? Iterable<*>
                val serviceTransformerRegistered = transformerValues
                    ?.any { transformer -> transformer?.javaClass?.simpleName?.startsWith("ServiceFileTransformer") == true }
                    ?: false
                if (!serviceTransformerRegistered) {
                    val mergeServices = task.javaClass.methods.firstOrNull { method ->
                        method.name == "mergeServiceFiles" && method.parameterCount == 0
                    } ?: error("The applied Shadow plugin does not support mergeServiceFiles().")
                    mergeServices.invoke(task)
                }
                val append = task.javaClass.methods.firstOrNull { method ->
                    method.name == "append" && method.parameterTypes.contentEquals(arrayOf(String::class.java))
                } ?: error("The applied Shadow plugin does not support append().")
                append.invoke(task, "META-INF/qavlen/components")
                configureRelocations(task, extension)
            }
            project.tasks.named("qavlenVerifyJar", QavlenVerifyJarTask::class.java).configure { verify ->
                verify.jarFile.set(shadowJar.flatMap { it.archiveFile })
                verify.dependsOn(shadowJar)
            }
            configureMinestomJar(project, extension, shadowJar)
        }
    }

    private fun configureRelocations(task: Jar, extension: QavlenExtension) {
        extension.relocations.get().forEach { (source, target) ->
            val methods = task.javaClass.methods.filter { method ->
                method.name == "relocate" &&
                    method.parameterTypes.take(2).all { it == String::class.java }
            }
            val simpleRelocation = methods.firstOrNull { it.parameterTypes.size == 2 }
            if (simpleRelocation != null) {
                simpleRelocation.invoke(task, source, target)
            } else {
                val actionRelocation = methods.firstOrNull { method ->
                    method.parameterTypes.size == 3 &&
                        method.parameterTypes[2].isAssignableFrom(Action::class.java)
                } ?: error("Applied Shadow plugin does not expose a compatible relocate method.")
                actionRelocation.invoke(task, source, target, Action<Any> {})
            }
        }
    }
}

/** Configuration for Qavlen coordinates and optional modules. */
public open class QavlenExtension internal constructor(private val project: Project) {
    private val selectedJdbcDrivers = mutableSetOf<String>()

    internal fun addStorage(driver: String) {
        val name = driver.lowercase(Locale.ROOT)
        when (name) {
            "sqlite" -> addModule("storage-sqlite")
            "mongodb" -> addModule("storage-mongodb")
            "none" -> addModule("storage")
            "mariadb", "postgresql", "h2" -> {
                addModule("storage")
                if (selectedJdbcDrivers.add(name)) {
                    val runtime = project.configurations.findByName("runtimeOnly") ?: project.configurations.create("runtimeOnly")
                    runtime.dependencies.addLater(project.provider { project.dependencies.create(jdbcDriver(name)) })
                }
            }
            else -> error("Unknown storage driver '$driver'. Use mariadb, postgresql, h2, sqlite, mongodb or none.")
        }
    }

    /** Adds the native platform API to compileOnly when selecting a supported platform. */
    public val managePlatformApi: Property<Boolean> = project.objects.property(Boolean::class.java)
        .convention(project.providers.gradleProperty("qavlen.managePlatformApi").map(String::toBooleanStrict).orElse(true))

    /** Override the native API dependency notation, for example to use a custom Paper build. */
    public val platformApi: Property<String> = project.objects.property(String::class.java)

    /** Adds Qavlen's dependency repositories unless settings manages them. */
    public val manageRepositories: Property<Boolean> = project.objects.property(Boolean::class.javaObjectType)
        .convention(repositoryManagement(project.providers))

    /** Location of the Qavlen BOM and library artifacts. Defaults to JitPack. */
    public val libraryRepository: Property<String> = project.objects.property(String::class.java)
        .convention(libraryRepository(project.providers))

    private val implementationVersion = QavlenPlugin::class.java.`package`.implementationVersion

    /** Qavlen library and BOM version. Defaults to the version of the applied plugin. */
    public val version: Property<String> = project.objects.property(String::class.java)
        .convention(implementationVersion?.takeIf(String::isNotBlank) ?: project.version.toString())

    /** Version written to generated platform metadata. Defaults to the consuming project's `version`. */
    public val projectVersion: Property<String> = project.objects.property(String::class.java)
        .convention(project.provider { project.version.toString() })

    /** Names of the Qavlen modules selected by this extension. */
    public val selectedModules: SetProperty<String> = project.objects.setProperty(String::class.java).convention(emptySet())

    /** Dependency scopes and module keys selected by this extension. */
    public val selectedDependencyScopes: SetProperty<String> = project.objects.setProperty(String::class.java).convention(emptySet())

    /** Enables compile-time discovery of services, commands and native listeners for supported platforms. */
    public val automaticDiscovery: Property<Boolean> = project.objects.property(Boolean::class.java).convention(true)

    /** Applies Shadow automatically when Paper is selected; disable when the project owns its packaging setup. */
    public val autoShadow: Property<Boolean> = project.objects.property(Boolean::class.java)
        .convention(project.providers.gradleProperty("qavlen.autoShadow").map(String::toBooleanStrict).orElse(true))

    /** Optional complete file name for the Shadow JAR, including the .jar extension. */
    public val jarFileName: Property<String> = project.objects.property(String::class.java)

    /** Compiler configurations selected for command annotation processing. */
    public val selectedProcessors: SetProperty<String> = project.objects.setProperty(String::class.java).convention(emptySet())
    internal val kspPluginApplied: Property<Boolean> = project.objects.property(Boolean::class.java).convention(false)
    internal val javaPluginApplied: Property<Boolean> = project.objects.property(Boolean::class.java).convention(false)

    /** Platform selected for this project; defaults to `standalone`. */
    public val selectedPlatform: Property<String> = project.objects.property(String::class.java).convention("standalone")

    /** Java version used only by Qavlen's local server launch tasks. */
    public val developmentJavaVersion: Property<Int> = project.objects.property(Int::class.java).convention(25)

    /** Enables the managed Paper or Velocity run task. */
    public val autoRun: Property<Boolean> = project.objects.property(Boolean::class.java).convention(true)

    /** Overrides the server or proxy version downloaded by the managed run task. */
    public val runVersion: Property<String> = project.objects.property(String::class.java)

    /** Allows prerelease server builds when no stable build is available. */
    public val runAllowUnstable: Property<Boolean> = project.objects.property(Boolean::class.java).convention(false)

    /** Working directory for the managed server or proxy. */
    public val runDirectory: DirectoryProperty = project.objects.directoryProperty()

    /** JVM arguments for the managed server or proxy process. */
    public val runJvmArgs: ListProperty<String> = project.objects.listProperty(String::class.java).convention(emptyList())

    /** Package relocations to apply to the Shadow `shadowJar` task when Shadow is applied. */
    public val relocations: MapProperty<String, String> = project.objects.mapProperty(
        String::class.java,
        String::class.java,
    ).convention(
        mapOf(
            "de.quadrixyt.qavlen" to "qavlen.internal.project_" + project.name.lowercase(Locale.ROOT)
                .replace(Regex("[^a-z0-9_]"), "_"),
        ),
    )

    /** Paper server JAR used by `qavlenPaperRun`. */
    public val paperServerJar: RegularFileProperty = project.objects.fileProperty()
        .convention(project.layout.projectDirectory.file("run/paper/server.jar"))

    /** Working directory used by `qavlenPaperRun`. */
    public val paperServerDirectory: DirectoryProperty = project.objects.directoryProperty()
        .convention(project.layout.projectDirectory.dir("run/paper"))

    /** Arguments passed to the Paper server process. */
    public val paperServerArguments: ListProperty<String> = project.objects.listProperty(String::class.java)
        .convention(listOf("nogui"))

    /** Arguments passed to the Minestom application launch task. */
    public val minestomArguments: ListProperty<String> = project.objects.listProperty(String::class.java).convention(emptyList())

    /** Where `qavlenLauncherJars` copies the UpdateLauncher libraries. Defaults to `build/qavlen/launcher`. */
    public val launcherDirectory: DirectoryProperty = project.objects.directoryProperty()
        .convention(project.layout.buildDirectory.dir("qavlen/launcher"))

    /**
     * Main class of a Minestom application: the `Main-Class` of the generated JAR and the class run by
     * `qavlenMinestomRun`. Not needed for the JAR when the Application plugin's `mainClass` is set.
     */
    public val minestomMainClass: Property<String> = project.objects.property(String::class.java)

    /** Paper metadata settings used by `qavlenGenerateMetadata`. */
    public val paper: QavlenPaperConfiguration = QavlenPaperConfiguration(project)

    /** Velocity metadata settings used by `qavlenGenerateVelocityMetadata`. */
    public val velocity: QavlenVelocityConfiguration = QavlenVelocityConfiguration(project)
    private val bomConfigurations: MutableSet<String> = linkedSetOf()
    private val managedModuleConfigurations: MutableSet<Pair<String, String>> = linkedSetOf()
    private val gameConfigurations = linkedSetOf<String>()
    private val menuConfigurations = linkedSetOf<String>()
    private var explicitlySelectedPlatform: String? = null

    /** Configures Qavlen modules using the Kotlin DSL. */
    public fun modules(action: QavlenModules.() -> Unit): Unit = QavlenModules(this).action()

    /** Configures Qavlen modules using a Gradle [Action], including from Groovy DSL. */
    public fun modules(action: Action<QavlenModules>): Unit = action.execute(QavlenModules(this))

    /** Configures the command annotation processor used by Kotlin or Java sources. */
    public fun processors(action: QavlenProcessors.() -> Unit): Unit = QavlenProcessors(this).action()

    /** Configures the command annotation processor using a Gradle [Action]. */
    public fun processors(action: Action<QavlenProcessors>): Unit = action.execute(QavlenProcessors(this))

    /** Configures Shadow relocations when the Shadow plugin is applied. */
    public fun shadow(action: QavlenShadow.() -> Unit): Unit = QavlenShadow(this).action()

    /** Configures Shadow relocations using a Gradle [Action]. */
    public fun shadow(action: Action<QavlenShadow>): Unit = action.execute(QavlenShadow(this))

    /** Configures generated Paper metadata. */
    public fun paper(action: QavlenPaperConfiguration.() -> Unit): Unit = paper.action()

    /** Configures generated Paper metadata using a Gradle [Action]. */
    public fun paper(action: Action<QavlenPaperConfiguration>): Unit = action.execute(paper)

    /** Configures generated Velocity metadata. */
    public fun velocity(action: QavlenVelocityConfiguration.() -> Unit): Unit = velocity.action()

    /** Configures generated Velocity metadata using a Gradle [Action]. */
    public fun velocity(action: Action<QavlenVelocityConfiguration>): Unit = action.execute(velocity)

    /** Selects one supported platform and its Qavlen adapter, if it has one. */
    public fun platform(name: String) {
        val platform = name.lowercase(Locale.ROOT).let { if (it == "folia") "paper" else it }
        require(platform in platforms) { "Unsupported Qavlen platform '$name'." }
        val previous = explicitlySelectedPlatform
        require(previous == null || previous == platform) {
            "Only one Qavlen platform can be selected per project; '$previous' is already selected, cannot also select '$name'."
        }
        explicitlySelectedPlatform = platform
        selectedPlatform.set(platform)
        if (name.equals("folia", ignoreCase = true)) paper.foliaSupported.convention(true)
        platforms[platform]?.let(::addModule)
        if (previous == null && platform in setOf("paper", "velocity", "jda")) {
            platformApi.convention(project.provider { defaultPlatformApi(platform, paper.apiVersion.get()) })
            project.pluginManager.withPlugin("java") {
                if (managePlatformApi.get()) project.dependencies.addProvider("compileOnly", platformApi)
            }
        }
        if (previous == null && platform in setOf("paper", "velocity", "minestom") && autoShadow.get()) {
            project.pluginManager.apply("com.gradleup.shadow")
            project.tasks.matching { it.name == "assemble" }.configureEach { assemble ->
                assemble.dependsOn(project.tasks.named("shadowJar"))
            }
        }
        if (previous == null && platform in setOf("paper", "velocity")) {
            configureRunTasks(project, this, if (name.equals("folia", ignoreCase = true)) "folia" else platform)
        }
        if (automaticDiscovery.get() && platform in setOf("paper", "velocity", "minestom", "jda")) addDefaultProcessor()
        // A platform may be selected after modules { game() } in either DSL.
        gameConfigurations.forEach(::addGameAdapter)
        menuConfigurations.forEach(::addMenuAdapter)
    }

    /** Selects a platform and, for Paper/Folia, its Minecraft API version. */
    public fun platform(name: String, apiVersion: String) {
        require(name.equals("paper", true) || name.equals("folia", true)) {
            "The API version overload is supported for Paper and Folia."
        }
        platform(name)
        paper.apiVersion.convention(apiVersion)
        paper.generateMetadata.convention(true)
    }

    internal fun addModule(name: String, configurationName: String = "implementation") {
        require(configurationName in supportedConfigurations) {
            "Unsupported dependency configuration '$configurationName'. Supported: ${supportedConfigurations.sorted().joinToString()}"
        }
        require(configurationName !in apiConfigurations || project.pluginManager.hasPlugin("java-library")) {
            "Qavlen dependency scope '$configurationName' requires the Gradle 'java-library' plugin."
        }
        require(configurationName != "annotationProcessor" || project.pluginManager.hasPlugin("java")) {
            "Qavlen dependency scope 'annotationProcessor' requires the Gradle 'java' plugin."
        }
        val module = aliases[name] ?: name
        require(module in artifacts) { "Unknown Qavlen module '$name'. Available: ${artifacts.keys.sorted().joinToString()}" }
        if (configurationName in processorConfigurations) selectedProcessors.add(configurationName)
        selectedModules.add(module)
        selectedDependencyScopes.add("$configurationName:$module")
        if (!managedModuleConfigurations.add(module to configurationName)) return
        addManagedDependency(configurationName, artifacts.getValue(module))
    }

    internal fun addProcessor(configuration: String) {
        selectedProcessors.add(configuration)
        addModule("commands")
        addModule("commands-processor", configuration)
    }

    internal fun addRelocation(source: String, target: String) {
        require(source.matches(packageNamePattern) && target.matches(packageNamePattern)) {
            "Shadow relocation values must be valid Java package names."
        }
        require(source != target) { "A package cannot be relocated to itself" }
        relocations.put(source, target)
    }

    private fun addManagedDependency(configurationName: String, artifact: String) {
        val configuration = project.configurations.findByName(configurationName)
            ?: project.configurations.create(configurationName)
        if (bomConfigurations.add(configurationName)) {
            val bom = project.providers.provider { "$GROUP_ID:qavlen-bom:${jitPackVersion(version.get())}" }
                .map { notation -> project.dependencies.platform(notation) }
            project.dependencies.addProvider(configuration.name, bom)
        }
        project.dependencies.addProvider(
            configuration.name,
            project.providers.provider { "$GROUP_ID:$artifact" },
        )
    }

    /** Maven notation of the updater, which contains the UpdateLauncher, at the selected Qavlen version. */
    internal fun launcherDependency(): String = "$GROUP_ID:qavlen-updater:${jitPackVersion(version.get())}"

    internal fun addGameModule(configuration: String = "implementation") {
        addModule("game-api", configuration)
        gameConfigurations.add(configuration)
        addGameAdapter(configuration)
    }

    internal fun addMenuModule(configuration: String = "implementation") {
        addModule("menu", configuration)
        menuConfigurations.add(configuration)
        addMenuAdapter(configuration)
    }

    internal fun addDefaultProcessor() {
        val kotlin = project.pluginManager.hasPlugin("org.jetbrains.kotlin.jvm")
        if (kotlin && !project.pluginManager.hasPlugin("com.google.devtools.ksp")) {
            try {
                project.pluginManager.apply("com.google.devtools.ksp")
            } catch (missing: UnknownPluginException) {
                throw IllegalStateException(
                    "Apply Qavlen in settings to manage KSP automatically, or apply the KSP plugin to this project.",
                    missing,
                )
            }
        }
        addProcessor(if (kotlin) "ksp" else "annotationProcessor")
    }

    private fun addMenuAdapter(configuration: String) {
        menuAdapters[selectedPlatform.get()]?.let { addModule(it, configuration) }
    }

    /** Adds a module using the plugin's managed dependency version. */
    public fun module(name: String): Unit = module(name, "implementation")

    /** Adds a selected Qavlen artifact through another standard JVM dependency scope. */
    public fun module(name: String, configuration: String) {
        when (name) {
            "game-api" -> addGameModule(configuration)
            "menu" -> addMenuModule(configuration)
            else -> addModule(name, configuration)
        }
    }

    private fun addGameAdapter(configuration: String) {
        gameAdapters[selectedPlatform.get()]?.let { addModule(it, configuration) }
    }

    private companion object {
        const val GROUP_ID = "com.github.QuadrixYT18.Qavlen"
        val releaseVersionPattern = Regex("\\d+\\.\\d+\\.\\d+")

        fun jitPackVersion(version: String): String =
            if (releaseVersionPattern.matches(version)) "v$version" else version

        val supportedConfigurations = setOf(
            "api",
            "implementation",
            "compileOnly",
            "compileOnlyApi",
            "runtimeOnly",
            "testImplementation",
            "testCompileOnly",
            "testRuntimeOnly",
            "annotationProcessor",
            "ksp",
        )
        val apiConfigurations = setOf("api", "compileOnlyApi")
        val processorConfigurations = setOf("ksp", "annotationProcessor")
        val packageNamePattern = Regex("[A-Za-z_$][A-Za-z0-9_$]*(\\.[A-Za-z_$][A-Za-z0-9_$]*)*")
        val platforms = mapOf<String, String?>(
            "paper" to "paper",
            "velocity" to "velocity",
            "minestom" to "minestom",
            "jda" to "jda",
            "standalone" to null,
        )
        val artifacts = requireNotNull(QavlenExtension::class.java.getResourceAsStream("/qavlen/library-modules.txt"))
            .bufferedReader().useLines { lines ->
                lines.map { it.split(' ')[1] }.associateBy { it.removePrefix("qavlen-") }
            }
        val aliases = mapOf(
            "scheduler" to "core",
            "serialization" to "config",
            "language" to "config",
            "brigadier" to "commands",
            "menu-api" to "menu",
            "menu-core" to "menu",
            "updater-paper" to "updater",
            "redis" to "cache-redis",
        )
        val menuAdapters = mapOf("paper" to "menu-paper", "minestom" to "menu-minestom")
        val gameAdapters = mapOf("paper" to "game-paper", "minestom" to "game-minestom")
    }
}

/** Optional Paper metadata used by the explicit qavlenGenerateMetadata task. */
public open class QavlenPaperConfiguration internal constructor(project: Project) {
    /** Plugin name written to `plugin.yml`; defaults to the Gradle project name. */
    public val name: Property<String> = project.objects.property(String::class.java).convention(project.name)

    /** Optional short description written to metadata. */
    public val description: Property<String> = project.objects.property(String::class.java).convention("")

    /** Authors written to metadata, in display order. */
    public val authors: ListProperty<String> = project.objects.listProperty(String::class.java).convention(emptyList())

    /** Optional project website URL. */
    public val website: Property<String> = project.objects.property(String::class.java).convention("")

    /** Optional log prefix. */
    public val prefix: Property<String> = project.objects.property(String::class.java).convention("")

    /** Plugin load phase; must be `STARTUP` or `POSTWORLD`. */
    public val load: Property<String> = project.objects.property(String::class.java).convention("POSTWORLD")

    /** Required plugin dependencies. */
    public val dependencies: ListProperty<String> = project.objects.listProperty(String::class.java).convention(emptyList())

    /** Optional plugin dependencies. */
    public val softDependencies: ListProperty<String> = project.objects.listProperty(String::class.java)
        .convention(listOf("PlaceholderAPI"))

    /** Plugins that should load after this plugin. */
    public val loadBefore: ListProperty<String> = project.objects.listProperty(String::class.java).convention(emptyList())

    /** Plugin names this plugin provides. */
    public val provides: ListProperty<String> = project.objects.listProperty(String::class.java).convention(emptyList())

    /** Maven coordinates of libraries Paper should load for the plugin. */
    public val libraries: ListProperty<String> = project.objects.listProperty(String::class.java).convention(emptyList())

    /** Fully qualified plugin entry-point class name. */
    public val mainClass: Property<String> = project.objects.property(String::class.java).convention("")

    /** Optional Paper API version written to metadata. */
    public val apiVersion: Property<String> = project.objects.property(String::class.java).convention("")

    /** Whether generated metadata declares Folia support. Defaults to `false`. */
    public val foliaSupported: Property<Boolean> = project.objects.property(Boolean::class.java).convention(false)

    /** Enables `plugin.yml` generation and resource processing. Defaults to `false`. */
    public val generateMetadata: Property<Boolean> = project.objects.property(Boolean::class.java).convention(false)
}

/** Optional Velocity plugin metadata for projects that do not use Velocity's annotation processor. */
public open class QavlenVelocityConfiguration internal constructor(project: Project) {
    /** Lowercase Velocity plugin identifier; defaults to a normalized project name. */
    public val id: Property<String> = project.objects.property(String::class.java).convention(
        project.name.lowercase().replace(Regex("[^a-z0-9_-]"), "-"),
    )

    /** Display name written to metadata; defaults to the Gradle project name. */
    public val name: Property<String> = project.objects.property(String::class.java).convention(project.name)

    /** Optional short description. */
    public val description: Property<String> = project.objects.property(String::class.java).convention("")

    /** Optional project URL. */
    public val url: Property<String> = project.objects.property(String::class.java).convention("")

    /** Authors written to metadata. */
    public val authors: ListProperty<String> = project.objects.listProperty(String::class.java).convention(emptyList())

    /** Fully qualified Velocity entry-point class name. */
    public val mainClass: Property<String> = project.objects.property(String::class.java).convention("")

    /** Required Velocity plugin dependencies. */
    public val dependencies: ListProperty<String> = project.objects.listProperty(String::class.java).convention(emptyList())

    /** Optional Velocity plugin dependencies. */
    public val optionalDependencies: ListProperty<String> = project.objects.listProperty(String::class.java).convention(emptyList())

    /** Plugin identifiers this plugin provides. */
    public val provides: ListProperty<String> = project.objects.listProperty(String::class.java).convention(emptyList())

    /** Enables `velocity-plugin.json` generation and resource processing. Defaults to `false`. */
    public val generateMetadata: Property<Boolean> = project.objects.property(Boolean::class.java).convention(false)
}

/** Adds the command annotation processor to either Kotlin KSP or Java's annotation processor path. */
public class QavlenProcessors internal constructor(private val extension: QavlenExtension) {
    /** Uses KSP for a Kotlin JVM project and javac for a Java project. */
    public fun commands(): Unit = extension.addDefaultProcessor()

    /** Uses KSP; apply the KSP plugin to enable Kotlin source processing. */
    public fun commandsKsp(): Unit = extension.addProcessor("ksp")

    /** Uses javac's annotation processor path for Java source processing. */
    public fun commandsJavac(): Unit = extension.addProcessor("annotationProcessor")
}

/** Shadow relocation declarations applied when the Shadow plugin is present. */
public class QavlenShadow internal constructor(private val extension: QavlenExtension) {
    public fun relocate(source: String, target: String): Unit = extension.addRelocation(source, target)
}

/** Declares Qavlen modules for the project. */
public class QavlenModules internal constructor(private val extension: QavlenExtension) {
    public fun core(): Unit = extension.addModule("core")
    public fun config(): Unit = extension.addModule("config")
    public fun language(): Unit = extension.addModule("language")
    public fun commands(): Unit = extension.addDefaultProcessor()
    public fun commandsProcessor(): Unit = extension.addDefaultProcessor()
    public fun serialization(): Unit = extension.addModule("serialization")
    public fun storage(): Unit = extension.addStorage("mariadb")

    /** Selects a database and adds its driver to the runtime classpath. */
    public fun storage(driver: String): Unit = extension.addStorage(driver)
    public fun storageSqlite(): Unit = extension.addModule("storage-sqlite")
    public fun storageMongodb(): Unit = extension.addModule("storage-mongodb")
    public fun cache(): Unit = extension.addModule("cache")
    public fun redis(): Unit = extension.addModule("redis")
    public fun network(): Unit = extension.addModule("network")
    public fun scheduler(): Unit = extension.addModule("scheduler")
    public fun updater(): Unit = extension.addModule("updater")
    public fun updater(configuration: String): Unit = extension.addModule("updater", configuration)
    public fun brigadier(): Unit = extension.addModule("brigadier")
    public fun game(): Unit = extension.addGameModule()
    public fun game(configuration: String): Unit = extension.addGameModule(configuration)
    public fun gameApi(): Unit = extension.addModule("game-api")
    public fun gamePaper(): Unit = extension.addModule("game-paper")
    public fun gameMinestom(): Unit = extension.addModule("game-minestom")
    public fun menu(): Unit = extension.addMenuModule()
    public fun menu(configuration: String): Unit = extension.addMenuModule(configuration)
    public fun menuApi(): Unit = extension.addModule("menu-api")
    public fun menuCore(): Unit = extension.addModule("menu-core")
    public fun menuPaper(): Unit = extension.addModule("menu-paper")
    public fun menuMinestom(): Unit = extension.addModule("menu-minestom")
    public fun paper(): Unit = extension.platform("paper")
    public fun folia(): Unit = extension.platform("folia")
    public fun velocity(): Unit = extension.platform("velocity")
    public fun jda(): Unit = extension.platform("jda")
    public fun minestom(): Unit = extension.platform("minestom")
    public fun standalone(): Unit = extension.platform("standalone")

    /** Adds a module by its published artifact short name, for modules not yet given a dedicated DSL method. */
    public fun module(name: String): Unit = extension.module(name)
    public fun module(name: String, configuration: String): Unit = extension.module(name, configuration)
    public fun api(name: String): Unit = extension.module(name, "api")
    public fun implementation(name: String): Unit = extension.module(name, "implementation")
    public fun compileOnly(name: String): Unit = extension.module(name, "compileOnly")
    public fun compileOnlyApi(name: String): Unit = extension.module(name, "compileOnlyApi")
    public fun runtimeOnly(name: String): Unit = extension.module(name, "runtimeOnly")
    public fun testImplementation(name: String): Unit = extension.module(name, "testImplementation")
    public fun testCompileOnly(name: String): Unit = extension.module(name, "testCompileOnly")
    public fun testRuntimeOnly(name: String): Unit = extension.module(name, "testRuntimeOnly")
    public fun annotationProcessor(name: String): Unit = extension.module(name, "annotationProcessor")
    public fun ksp(name: String): Unit = extension.module(name, "ksp")
}

/** Prints the selected Qavlen version, modules and platform. */
@DisableCachingByDefault(because = "The task prints the current project configuration.")
public abstract class QavlenInfoTask : DefaultTask() {
    @get:Input
    public abstract val version: Property<String>

    @get:Input
    public abstract val modules: SetProperty<String>

    @get:Input
    public abstract val platform: Property<String>

    @TaskAction
    public fun printConfiguration() {
        logger.lifecycle("Qavlen ${version.get()}")
        logger.lifecycle("Platform: ${platform.get()}")
        logger.lifecycle("Modules: ${modules.get().sorted().joinToString()}")
    }
}

/** Validates the selected version, platform, and modules without accessing the project at execution time. */
@DisableCachingByDefault(because = "The task validates the current project configuration.")
public abstract class QavlenCheckTask : DefaultTask() {
    @get:Input
    public abstract val version: Property<String>

    @get:Input
    public abstract val modules: SetProperty<String>

    @get:Input
    public abstract val scopes: SetProperty<String>

    @get:Input
    public abstract val platform: Property<String>

    @get:Input
    public abstract val processors: SetProperty<String>

    @get:Input
    public abstract val kspPluginApplied: Property<Boolean>

    @get:Input
    public abstract val javaPluginApplied: Property<Boolean>

    init {
        group = "verification"
        description = "Validates the Qavlen plugin configuration."
    }

    @TaskAction
    public fun validate() {
        val selectedVersion = version.get()
        check(selectedVersion.isNotBlank() && selectedVersion != "unspecified") {
            "Set qavlen.version to a published Qavlen version."
        }
        check(modules.get().isNotEmpty()) {
            "Select at least one Qavlen module in qavlen { modules { ... } }."
        }
        check(platform.get() in setOf("standalone", "paper", "velocity", "minestom", "jda")) {
            "Select one supported Qavlen platform."
        }
        validateProcessorPlugins(processors.get(), kspPluginApplied.get(), javaPluginApplied.get())
        val selected = modules.get()
        mapOf("paper" to "paper", "velocity" to "velocity", "minestom" to "minestom", "jda" to "jda")[platform.get()]?.let { module ->
            check(module in selected) { "Platform '${platform.get()}' requires the Qavlen '$module' module." }
        }
        check("game-paper" !in selected || "game-api" in selected) { "The game-paper adapter requires game-api." }
        check("game-minestom" !in selected || "game-api" in selected) { "The game-minestom adapter requires game-api." }
        check("game-paper" !in selected || platform.get() == "paper") { "The game-paper adapter requires platform('paper')." }
        check("game-minestom" !in selected || platform.get() == "minestom") {
            "The game-minestom adapter requires platform('minestom')."
        }
        logger.lifecycle("Qavlen configuration is valid for ${platform.get()} at version $selectedVersion.")
    }
}

/** Performs repository-independent configuration diagnostics for the selected plugin setup. */
@DisableCachingByDefault(because = "The task reports the current project configuration.")
public abstract class QavlenDoctorTask : DefaultTask() {
    @get:Input
    public abstract val version: Property<String>

    @get:Input
    public abstract val modules: SetProperty<String>

    @get:Input
    public abstract val scopes: SetProperty<String>

    @get:Input
    public abstract val platform: Property<String>

    @get:Input
    public abstract val developmentJavaVersion: Property<Int>

    @get:Input
    public abstract val processors: SetProperty<String>

    @get:Input
    public abstract val kspPluginApplied: Property<Boolean>

    @get:Input
    public abstract val javaPluginApplied: Property<Boolean>

    @TaskAction
    public fun diagnose() {
        check(version.get().isNotBlank() && version.get() != "unspecified") { "ERROR: Set qavlen.version." }
        check(modules.get().isNotEmpty()) { "ERROR: Select at least one Qavlen module." }
        check(platform.get() in setOf("standalone", "paper", "velocity", "minestom", "jda")) {
            "ERROR: Unsupported Qavlen platform '${platform.get()}'."
        }
        validateProcessorPlugins(processors.get(), kspPluginApplied.get(), javaPluginApplied.get())
        val selected = modules.get()
        check("game-paper" !in selected || "game-api" in selected) { "ERROR: game-paper requires game-api." }
        check("game-minestom" !in selected || "game-api" in selected) { "ERROR: game-minestom requires game-api." }
        check("game-paper" !in selected || platform.get() == "paper") { "ERROR: game-paper requires platform('paper')." }
        check("game-minestom" !in selected || platform.get() == "minestom") {
            "ERROR: game-minestom requires platform('minestom')."
        }
        mapOf("paper" to "paper", "velocity" to "velocity", "minestom" to "minestom", "jda" to "jda")[platform.get()]?.let { module ->
            check(module in selected) { "ERROR: Platform '${platform.get()}' requires module '$module'." }
        }
        logger.lifecycle("Qavlen Doctor: configuration is valid.")
        logger.lifecycle("Platform: ${platform.get()}; modules: ${modules.get().sorted().joinToString()}.")
        logger.lifecycle(
            "Qavlen does not change the project's Java toolchain. Local run tasks use " +
                "Java ${developmentJavaVersion.get()} from developmentJavaVersion. Apply KSP for Kotlin commands; " +
                "javac uses annotationProcessor.",
        )
    }
}

private fun validateProcessorPlugins(processors: Set<String>, kspPluginApplied: Boolean, javaPluginApplied: Boolean) {
    check("ksp" !in processors || kspPluginApplied) {
        "The Qavlen KSP processor is selected, but the 'com.google.devtools.ksp' plugin is not applied."
    }
    check("annotationProcessor" !in processors || javaPluginApplied) {
        "The Qavlen javac processor is selected, but the Gradle 'java' plugin is not applied."
    }
}

/** Lists the configured Qavlen modules and selected platform. */
@DisableCachingByDefault(because = "The task prints the current dependency selection.")
public abstract class QavlenDependenciesTask : DefaultTask() {
    @get:Input
    public abstract val modules: SetProperty<String>

    @get:Input
    public abstract val scopes: SetProperty<String>

    @get:Input
    public abstract val platform: Property<String>

    @TaskAction
    public fun printDependencies() {
        logger.lifecycle("Qavlen platform: ${platform.get()}")
        modules.get().sorted().forEach { logger.lifecycle("Qavlen module: $it") }
        scopes.get().sorted().forEach { logger.lifecycle("Qavlen dependency: $it") }
    }
}

/** Generates a Paper plugin.yml only when explicitly requested. */
@DisableCachingByDefault(because = "The task writes optional project-specific metadata.")
public abstract class QavlenGenerateMetadataTask : DefaultTask() {
    @get:Input
    public abstract val pluginName: Property<String>

    @get:Input
    public abstract val pluginDescription: Property<String>

    @get:Input
    public abstract val authors: ListProperty<String>

    @get:Input
    public abstract val website: Property<String>

    @get:Input
    public abstract val prefix: Property<String>

    @get:Input
    public abstract val load: Property<String>

    @get:Input
    public abstract val dependencies: ListProperty<String>

    @get:Input
    public abstract val softDependencies: ListProperty<String>

    @get:Input
    public abstract val loadBefore: ListProperty<String>

    @get:Input
    public abstract val provides: ListProperty<String>

    @get:Input
    public abstract val libraries: ListProperty<String>

    @get:Input
    public abstract val mainClass: Property<String>

    @get:Input
    public abstract val version: Property<String>

    @get:Input
    public abstract val apiVersion: Property<String>

    @get:Input
    public abstract val foliaSupported: Property<Boolean>

    @get:Input
    public abstract val enabledByConfiguration: Property<Boolean>

    @get:OutputFile
    public abstract val outputFile: RegularFileProperty

    init {
        onlyIf("Paper metadata generation is enabled in qavlen.paper.generateMetadata") { enabledByConfiguration.get() }
    }

    @TaskAction
    public fun generate() {
        val configuredName = pluginName.get()
        require(version.get().isNotBlank() && version.get() != "unspecified") {
            "Set project.version or qavlen.projectVersion before generating Paper metadata."
        }
        check(configuredName.matches(Regex("[A-Za-z0-9._-]+"))) {
            "Paper plugin name must use letters, numbers, '.', '_' or '-'."
        }
        val entryPoint = mainClass.orNull
        check(!entryPoint.isNullOrBlank() && entryPoint.matches(Regex("[A-Za-z_$][A-Za-z0-9_$]*(\\.[A-Za-z_$][A-Za-z0-9_$]*)+"))) {
            "Set qavlen.paper.mainClass to a fully qualified class name."
        }
        val api = apiVersion.orNull
        check(api.isNullOrBlank() || api.matches(Regex("[0-9]+\\.[0-9]+(?:\\.[0-9]+)?"))) {
            "Paper apiVersion must use a numeric version such as 26.3."
        }
        require(load.get() in setOf("STARTUP", "POSTWORLD")) { "Paper load must be STARTUP or POSTWORLD." }
        require((dependencies.get() + softDependencies.get() + loadBefore.get() + provides.get()).all(::validPluginId)) {
            "Paper plugin ids must use letters, numbers, '.', '_' or '-'."
        }
        require(libraries.get().all { it.matches(Regex("[^:\\s]+:[^:\\s]+:[^:\\s]+")) }) {
            "Paper libraries must use Maven coordinates in group:artifact:version form."
        }
        require(authors.get().all(String::isNotBlank)) { "Paper author names must not be blank." }
        val output = outputFile.get().asFile
        Files.createDirectories(output.toPath().parent)
        val lines = buildList {
            add("name: ${yaml(configuredName)}")
            add("version: ${yaml(version.get())}")
            add("main: ${yaml(entryPoint)}")
            pluginDescription.orNull?.takeIf(String::isNotBlank)?.let { add("description: ${yaml(it)}") }
            if (authors.get().isNotEmpty()) {
                add("authors:")
                authors.get().forEach { add("  - ${yaml(it)}") }
            }
            website.orNull?.takeIf(String::isNotBlank)?.let { add("website: ${yaml(it)}") }
            prefix.orNull?.takeIf(String::isNotBlank)?.let { add("prefix: ${yaml(it)}") }
            if (!api.isNullOrBlank()) add("api-version: ${yaml(api)}")
            add("load: ${load.get()}")
            add("folia-supported: ${foliaSupported.get()}")
            addList("depend", dependencies.get())
            addList("softdepend", softDependencies.get())
            addList("loadbefore", loadBefore.get())
            addList("provides", provides.get())
            addList("libraries", libraries.get())
        }
        output.writeText(lines.joinToString(System.lineSeparator()) + System.lineSeparator())
        logger.lifecycle("Generated Paper metadata at ${output.absolutePath}.")
    }

    private fun yaml(value: String): String {
        require(value.none { (it.code < 0x20 && it !in setOf('\n', '\r', '\t')) || it.code == 0x7f }) {
            "Paper metadata values must not contain unsupported control characters."
        }
        return "\"${value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t")}\""
    }

    private fun MutableList<String>.addList(key: String, values: List<String>) {
        if (values.isNotEmpty()) {
            add("$key:")
            values.forEach { add("  - ${yaml(it)}") }
        }
    }

    private fun validPluginId(value: String): Boolean = value.isNotBlank() && value.matches(Regex("[A-Za-z0-9._-]+"))
}

/** Generates the Velocity metadata file for an explicitly configured Kotlin or Java entry point. */

@DisableCachingByDefault(because = "The task writes optional project-specific metadata.")
public abstract class QavlenGenerateVelocityMetadataTask : DefaultTask() {
    @get:Input
    public abstract val id: Property<String>

    @get:Input
    public abstract val pluginName: Property<String>

    @get:Input
    public abstract val pluginDescription: Property<String>

    @get:Input
    public abstract val url: Property<String>

    @get:Input
    public abstract val authors: ListProperty<String>

    @get:Input
    public abstract val version: Property<String>

    @get:Input
    public abstract val mainClass: Property<String>

    @get:Input
    public abstract val dependencies: ListProperty<String>

    @get:Input
    public abstract val optionalDependencies: ListProperty<String>

    @get:Input
    public abstract val provides: ListProperty<String>

    @get:Input
    public abstract val enabledByConfiguration: Property<Boolean>

    @get:OutputFile
    public abstract val outputFile: RegularFileProperty

    init {
        onlyIf("Velocity metadata generation is enabled in qavlen.velocity.generateMetadata") {
            enabledByConfiguration.get()
        }
    }

    @TaskAction
    public fun generate() {
        val pluginId = id.get()
        val entryPoint = mainClass.get()
        require(version.get().isNotBlank() && version.get() != "unspecified") {
            "Set project.version or qavlen.projectVersion before generating Velocity metadata."
        }
        require(validVelocityPluginId(pluginId)) {
            "Velocity plugin id must start with a lowercase letter and use only lowercase letters, numbers, '_' or '-'. " +
                "It must be at most 64 characters."
        }
        require(pluginName.get().isNotBlank()) { "Velocity plugin name must not be blank." }
        require(authors.get().all(String::isNotBlank)) { "Velocity author names must not be blank." }
        require(entryPoint.matches(Regex("[A-Za-z_$][A-Za-z0-9_$]*(\\.[A-Za-z_$][A-Za-z0-9_$]*)+"))) {
            "Set qavlen.velocity.mainClass to a fully qualified class name."
        }
        require((dependencies.get() + optionalDependencies.get() + provides.get()).all(::validVelocityPluginId)) {
            "Velocity dependency and provided ids must use valid lowercase plugin IDs of at most 64 characters."
        }
        require(listOf(dependencies.get(), optionalDependencies.get(), provides.get()).all { it.size == it.toSet().size }) {
            "Velocity dependency and provided ID lists must not contain duplicates."
        }
        require(dependencies.get().toSet().intersect(optionalDependencies.get().toSet()).isEmpty()) {
            "A Velocity dependency cannot be both required and optional."
        }
        val output = outputFile.get().asFile
        Files.createDirectories(output.toPath().parent)
        val requiredDependencies = dependencies.get()
        val optionalDependencies = optionalDependencies.get()
        val providedPluginIds = provides.get()
        val json = buildString {
            appendLine("{")
            appendLine("  \"id\": ${json(id.get())},")
            appendLine("  \"name\": ${json(pluginName.get())},")
            appendLine("  \"version\": ${json(version.get())},")
            val optionalFields = buildList {
                pluginDescription.orNull?.takeIf(String::isNotBlank)?.let { add("\"description\": ${json(it)}") }
                url.orNull?.takeIf(String::isNotBlank)?.let { add("\"url\": ${json(it)}") }
                authors.get().takeIf { it.isNotEmpty() }?.let { values ->
                    add("\"authors\": [${values.joinToString(", ", transform = ::json)}]")
                }
            }
            optionalFields.forEach { appendLine("  $it,") }
            appendLine("  \"main\": ${json(entryPoint)},")
            val dependencyObjects = buildList {
                requiredDependencies.forEach { add("{\"id\": ${json(it)}, \"optional\": false}") }
                optionalDependencies.forEach { add("{\"id\": ${json(it)}, \"optional\": true}") }
            }
            append("  \"dependencies\": [")
            append(dependencyObjects.joinToString(", "))
            append(']')
            if (providedPluginIds.isNotEmpty()) append(',')
            appendLine()
            if (providedPluginIds.isNotEmpty()) {
                appendLine("  \"provides\": [${providedPluginIds.joinToString(", ", transform = ::json)}]")
            }
            appendLine("}")
        }
        output.writeText(json)
        logger.lifecycle("Generated Velocity metadata at ${output.absolutePath}.")
    }

    private fun json(value: String): String = buildString {
        append('"')
        value.forEach { char ->
            when (char) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (char.code < 0x20) append("\\u%04x".format(char.code)) else append(char)
            }
        }
        append('"')
    }

    private fun validVelocityPluginId(value: String): Boolean =
        value.length <= 64 && value.matches(Regex("[a-z][a-z0-9_-]*"))
}

/** Checks a built JAR for bundled server APIs and requested Paper metadata. */
@DisableCachingByDefault(because = "The task inspects the current project JAR.")
public abstract class QavlenVerifyJarTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val jarFile: RegularFileProperty

    @get:Input
    public abstract val platform: Property<String>

    @TaskAction
    public fun verify() {
        ZipFile(jarFile.get().asFile).use { jar ->
            val entries = jar.entries().asSequence().map { it.name }.toList()
            val forbiddenPackages = listOf(
                "org/bukkit/",
                "io/papermc/paper/",
                "net/minestom/",
                "com/velocitypowered/api/",
                "net/dv8tion/jda/",
            )
            check(entries.none { entry -> forbiddenPackages.any(entry::startsWith) }) {
                "The application JAR bundles a platform API; declare server APIs as compileOnly."
            }
            if (platform.get() == "paper") {
                check(entries.contains("plugin.yml") || entries.contains("paper-plugin.yml")) {
                    "Paper JAR is missing plugin.yml or paper-plugin.yml."
                }
            }
            if (platform.get() == "velocity") {
                check(entries.contains("velocity-plugin.json")) { "Velocity JAR is missing velocity-plugin.json metadata." }
            }
        }
        logger.lifecycle("Qavlen JAR verification passed for ${platform.get()}.")
    }
}

/** Starts a user-provided Paper server JAR using the configured development Java toolchain. */
@DisableCachingByDefault(because = "The task runs a long-lived local development server.")
public abstract class QavlenPaperRunTask @Inject constructor(private val execOperations: ExecOperations) : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val serverJar: RegularFileProperty

    @get:Internal
    public abstract val workingDirectory: DirectoryProperty

    @get:Input
    public abstract val arguments: ListProperty<String>

    @get:Internal
    public abstract val javaExecutable: RegularFileProperty

    init {
        group = "qavlen development"
        description = "Runs a local Paper server from qavlen.paperServerJar."
    }

    @TaskAction
    public fun runServer() {
        val directory = workingDirectory.get().asFile
        Files.createDirectories(directory.toPath())
        execOperations.exec { spec ->
            spec.executable(javaExecutable.get().asFile.absolutePath)
            spec.workingDir(directory)
            spec.args("-jar", serverJar.get().asFile.absolutePath)
            spec.args(arguments.get())
        }
    }
}
