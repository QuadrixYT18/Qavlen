package de.quadrixyt.qavlen.gradle

import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path

class QavlenPluginTest {
    @Test
    fun `managed run tasks follow platform and can be disabled`() {
        for ((platform, taskName) in mapOf("paper" to "runServer", "folia" to "runFolia", "velocity" to "runVelocity")) {
            val project = projectDir.resolve(platform).toFile().apply { mkdirs() }
            project.resolve("settings.gradle.kts").writeText("rootProject.name = \"run-test\"")
            val selection = if (platform == "velocity") """platform("velocity")""" else """platform("$platform", "26.3")"""
            project.resolve("build.gradle.kts").writeText(
                """
                plugins { java; id("io.github.quadrixyt18.qavlen") }
                qavlen {
                    $selection
                    check(autoRun.get())
                    autoRun.set(false)
                    runVersion.set("test-version")
                }
                gradle.projectsEvaluated {
                    check(!tasks.named("$taskName").get().enabled)
                    check(!tasks.named("qavlenDownloadServer").get().enabled)
                    println("RUN_TASK_DISABLED")
                }
                """.trimIndent(),
            )
            val result = GradleRunner.create().withProjectDir(project).withPluginClasspath()
                .withQavlenArguments("help").build()
            assertTrue(result.output.contains("RUN_TASK_DISABLED"), result.output)
        }
    }

    @Test
    fun `platform adds native API to compileOnly`() {
        File(projectDir.toFile(), "settings.gradle.kts").writeText("rootProject.name = \"native-api\"")
        File(projectDir.toFile(), "build.gradle.kts").writeText(
            """
            plugins { id("java"); id("io.github.quadrixyt18.qavlen") }
            qavlen {
                managePlatformApi.set(true)
                platform("paper", "26.3")
            }
            tasks.register("nativeApi") {
                doLast {
                    println("NATIVE_API=" + configurations.compileOnly.get().dependencies.joinToString { "${'$'}{it.group}:${'$'}{it.name}:${'$'}{it.version}" })
                }
            }
            """.trimIndent(),
        )
        val result = GradleRunner.create()
            .withProjectDir(projectDir.toFile())
            .withPluginClasspath()
            .withQavlenArguments("nativeApi")
            .build()
        assertTrue(result.output.contains("NATIVE_API=io.papermc.paper:paper-api:26.3."), result.output)
    }

    @TempDir
    lateinit var projectDir: Path

    private val qavlenVersion: String
        get() = System.getProperty("qavlen.test.version")

    private val testRepositoryUrl: String
        get() = File(System.getProperty("qavlen.test.repository")).toURI().toString()

    private fun writeSettings(projectName: String) {
        File(projectDir.toFile(), "gradle.properties").writeText("qavlen.manageRepositories=false\n")
        File(projectDir.toFile(), "settings.gradle.kts").writeText(
            """
            dependencyResolutionManagement {
                repositories {
                    maven { url = uri("$testRepositoryUrl") }
                    mavenCentral()
                    maven("https://repo.papermc.io/repository/maven-public/")
                }
            }
            rootProject.name = "$projectName"
            """.trimIndent(),
        )
    }

    @Test
    fun `selected game adapter follows platform`() {
        File(projectDir.toFile(), "settings.gradle.kts").writeText("rootProject.name = \"sample\"")
        File(projectDir.toFile(), "build.gradle.kts").writeText(
            """
            plugins {
                id("java")
                id("application")
                id("io.github.quadrixyt18.qavlen")
            }

            qavlen {
                version.set("$qavlenVersion")
                platform("minestom")
                modules { game() }
            }

            """.trimIndent(),
        )

        val runner = GradleRunner.create()
            .withProjectDir(projectDir.toFile())
            .withPluginClasspath()
            .withQavlenArguments("tasks", "--all", "qavlenCheck", "dependencies", "--configuration", "implementation", "--configuration-cache")
        val result = runner.build()

        assertTrue(result.output.contains("qavlen-game-api"), result.output)
        assertTrue(result.output.contains("qavlen-game-minestom"), result.output)
        assertTrue(result.output.contains("qavlen-minestom"), result.output)
        assertTrue(result.output.contains("qavlen-commands"), result.output)
        assertTrue(result.output.contains("qavlenMinestomRun"), result.output)
        assertTrue(result.output.contains("qavlenPaperRun"), result.output)
        val cachedResult = runner.build()
        assertTrue(cachedResult.output.contains("Reusing configuration cache"), cachedResult.output)
    }

    @Test
    fun `plugin does not override the consuming projects java toolchain`() {
        File(projectDir.toFile(), "settings.gradle.kts").writeText("rootProject.name = \"toolchain-sample\"")
        File(projectDir.toFile(), "build.gradle.kts").writeText(
            """
            plugins { id("java"); id("io.github.quadrixyt18.qavlen") }
            java { toolchain.languageVersion.set(org.gradle.jvm.toolchain.JavaLanguageVersion.of(21)) }
            qavlen {
                version.set("$qavlenVersion")
                developmentJavaVersion.set(25)
                modules { core() }
            }
            tasks.register("printJavaToolchain") {
                doLast {
                    val java = project.extensions.getByType(org.gradle.api.plugins.JavaPluginExtension::class.java)
                    println("CONSUMER_JAVA=" + java.toolchain.languageVersion.get())
                }
            }
            """.trimIndent(),
        )

        val result = GradleRunner.create()
            .withProjectDir(projectDir.toFile())
            .withPluginClasspath()
            .withQavlenArguments("printJavaToolchain", "qavlenCheck")
            .build()

        assertTrue(result.output.contains("CONSUMER_JAVA=21"), result.output)
    }

    @Test
    fun `platform selected after game modules adds matching adapter`() {
        writeSettings("late-platform")
        File(projectDir.toFile(), "build.gradle.kts").writeText(
            """
            plugins { id("java"); id("io.github.quadrixyt18.qavlen") }
            qavlen {
                version.set("$qavlenVersion")
                modules { game() }
                platform("paper")
            }
            """.trimIndent(),
        )

        val result = GradleRunner.create()
            .withProjectDir(projectDir.toFile())
            .withPluginClasspath()
            .withQavlenArguments("qavlenCheck", "qavlenDependencies")
            .build()

        assertTrue(result.output.contains("Qavlen module: game-api"), result.output)
        assertTrue(result.output.contains("Qavlen module: game-paper"), result.output)
        assertTrue(result.output.contains("Qavlen dependency: implementation:game-api"), result.output)
        assertTrue(result.output.contains("Qavlen dependency: implementation:game-paper"), result.output)
    }

    @Test
    fun `menu selection adds the adapter when platform is selected after modules`() {
        writeSettings("menu-adapters")
        File(projectDir.toFile(), "build.gradle.kts").writeText(
            """
            plugins { id("java"); id("io.github.quadrixyt18.qavlen") }
            qavlen {
                version.set("$qavlenVersion")
                modules { menu() }
                platform("paper")
            }
            """.trimIndent(),
        )

        val result = GradleRunner.create()
            .withProjectDir(projectDir.toFile())
            .withPluginClasspath()
            .withQavlenArguments("qavlenCheck", "qavlenDependencies", "--configuration-cache")
            .build()

        assertTrue(result.output.contains("Qavlen module: menu"), result.output)
        assertTrue(result.output.contains("Qavlen module: menu-paper"), result.output)
        assertTrue(result.output.contains("Qavlen dependency: implementation:menu-paper"), result.output)
    }

    @Test
    fun `menu selection adds the adapter when platform is selected before modules`() {
        writeSettings("menu-adapters-platform-first")
        File(projectDir.toFile(), "build.gradle.kts").writeText(
            """
            plugins { id("java"); id("io.github.quadrixyt18.qavlen") }
            qavlen {
                version.set("$qavlenVersion")
                platform("paper")
                modules { menu() }
            }
            """.trimIndent(),
        )

        val result = GradleRunner.create()
            .withProjectDir(projectDir.toFile())
            .withPluginClasspath()
            .withQavlenArguments("qavlenCheck", "qavlenDependencies", "--configuration-cache")
            .build()

        assertTrue(result.output.contains("Qavlen module: menu"), result.output)
        assertTrue(result.output.contains("Qavlen module: menu-paper"), result.output)
        assertTrue(result.output.contains("Qavlen dependency: implementation:menu-paper"), result.output)
    }

    @Test
    fun `game adapter inherits the api scope of game api`() {
        File(projectDir.toFile(), "settings.gradle.kts").writeText("rootProject.name = \"api-game\"")
        File(projectDir.toFile(), "build.gradle.kts").writeText(
            """
            plugins { id("java-library"); id("io.github.quadrixyt18.qavlen") }
            qavlen {
                version.set("$qavlenVersion")
                modules { module("game-api", "api") }
                platform("paper")
            }
            """.trimIndent(),
        )

        val result = GradleRunner.create()
            .withProjectDir(projectDir.toFile())
            .withPluginClasspath()
            .withQavlenArguments("qavlenCheck", "qavlenDependencies", "dependencies", "--configuration", "api")
            .build()

        assertTrue(result.output.contains("Qavlen dependency: api:game-api"), result.output)
        assertTrue(result.output.contains("Qavlen dependency: api:game-paper"), result.output)
        assertTrue(result.output.contains("qavlen-game-paper"), result.output)
    }

    @Test
    fun `optional storage and Paper updater support scoped Kotlin DSL dependencies`() {
        writeSettings("optional-kotlin-modules")
        File(projectDir.toFile(), "build.gradle.kts").writeText(
            """
            plugins { id("java-library"); id("io.github.quadrixyt18.qavlen") }
            qavlen {
                version.set("$qavlenVersion")
                modules {
                    storageSqlite()
                    runtimeOnly("storage-mongodb")
                    updater("api")
                }
                platform("paper")
            }
            """.trimIndent(),
        )

        val result = GradleRunner.create()
            .withProjectDir(projectDir.toFile())
            .withPluginClasspath()
            .withQavlenArguments("qavlenDependencies")
            .build()

        assertTrue(result.output.contains("Qavlen dependency: implementation:storage-sqlite"), result.output)
        assertTrue(result.output.contains("Qavlen dependency: runtimeOnly:storage-mongodb"), result.output)
        assertTrue(result.output.contains("Qavlen dependency: api:updater"), result.output)
        assertFalse(result.output.contains("updater-paper"), result.output)
    }

    @Test
    fun `plain JDBC and updater in Groovy keep optional adapters out of runtime`() {
        writeSettings("optional-groovy-modules")
        File(projectDir.toFile(), "build.gradle").writeText(
            """
            plugins { id 'java'; id 'io.github.quadrixyt18.qavlen' }
            qavlen {
                version.set('$qavlenVersion')
                modules { storage(); updater() }
            }
            """.trimIndent(),
        )

        val result = GradleRunner.create()
            .withProjectDir(projectDir.toFile())
            .withPluginClasspath()
            .withQavlenArguments("qavlenDependencies", "dependencies", "--configuration", "runtimeClasspath")
            .build()

        assertTrue(result.output.contains("Qavlen dependency: implementation:storage"), result.output)
        assertTrue(result.output.contains("Qavlen dependency: implementation:updater"), result.output)
        assertFalse(result.output.contains("qavlen-updater-paper"), result.output)
        assertFalse(result.output.contains("sqlite-jdbc"), result.output)
        assertFalse(result.output.contains("mongodb-driver-sync"), result.output)
    }

    @Test
    fun `api dependency scope requires java library`() {
        File(projectDir.toFile(), "settings.gradle.kts").writeText("rootProject.name = \"invalid-api-scope\"")
        File(projectDir.toFile(), "build.gradle.kts").writeText(
            """
            plugins { id("java"); id("io.github.quadrixyt18.qavlen") }
            qavlen {
                version.set("$qavlenVersion")
                modules { api("core") }
            }
            """.trimIndent(),
        )

        val result = GradleRunner.create()
            .withProjectDir(projectDir.toFile())
            .withPluginClasspath()
            .withQavlenArguments("qavlenCheck")
            .buildAndFail()

        assertTrue(result.output.contains("requires the Gradle 'java-library' plugin"), result.output)
    }

    @Test
    fun `only one distinct platform can be selected`() {
        File(projectDir.toFile(), "settings.gradle.kts").writeText("rootProject.name = \"multiple-platforms\"")
        File(projectDir.toFile(), "build.gradle.kts").writeText(
            """
            plugins { id("java"); id("io.github.quadrixyt18.qavlen") }
            qavlen {
                version.set("$qavlenVersion")
                platform("paper")
                platform("velocity")
                modules { core() }
            }
            """.trimIndent(),
        )

        val result = GradleRunner.create()
            .withProjectDir(projectDir.toFile())
            .withPluginClasspath()
            .withQavlenArguments("qavlenCheck")
            .buildAndFail()

        assertTrue(result.output.contains("Only one Qavlen platform can be selected"), result.output)
    }

    @Test
    fun `runtime dependency scope is exposed in the module DSL`() {
        File(projectDir.toFile(), "settings.gradle.kts").writeText("rootProject.name = \"runtime-scope\"")
        File(projectDir.toFile(), "build.gradle.kts").writeText(
            """
            plugins { id("java"); id("io.github.quadrixyt18.qavlen") }
            qavlen {
                version.set("$qavlenVersion")
                modules { runtimeOnly("config") }
            }
            """.trimIndent(),
        )

        val result = GradleRunner.create()
            .withProjectDir(projectDir.toFile())
            .withPluginClasspath()
            .withQavlenArguments("qavlenDependencies", "dependencies", "--configuration", "runtimeOnly")
            .build()

        assertTrue(result.output.contains("Qavlen dependency: runtimeOnly:config"), result.output)
        assertTrue(result.output.contains("qavlen-config"), result.output)
    }

    @Test
    fun `shadow relocation validates Java package names`() {
        File(projectDir.toFile(), "settings.gradle.kts").writeText("rootProject.name = \"invalid-relocation\"")
        File(projectDir.toFile(), "build.gradle.kts").writeText(
            """
            plugins { id("java"); id("io.github.quadrixyt18.qavlen") }
            qavlen {
                version.set("$qavlenVersion")
                modules { core() }
                shadow { relocate("not a package", "example.libs.qavlen") }
            }
            """.trimIndent(),
        )

        val result = GradleRunner.create()
            .withProjectDir(projectDir.toFile())
            .withPluginClasspath()
            .withQavlenArguments("qavlenCheck")
            .buildAndFail()

        assertTrue(result.output.contains("valid Java package names"), result.output)
    }

    @Test
    fun `groovy dsl selects paper and game dependencies`() {
        File(projectDir.toFile(), "settings.gradle").writeText("rootProject.name = 'sample'")
        File(projectDir.toFile(), "build.gradle").writeText(
            """
            plugins {
                id 'java'
                id 'io.github.quadrixyt18.qavlen'
            }

            qavlen {
                version.set('$qavlenVersion')
                platform 'paper'
                modules {
                    config()
                    game()
                }
            }

            """.trimIndent(),
        )

        val result = GradleRunner.create()
            .withProjectDir(projectDir.toFile())
            .withPluginClasspath()
            .withQavlenArguments("qavlenCheck", "dependencies", "--configuration", "implementation", "--configuration-cache")
            .build()

        assertTrue(result.output.contains("qavlen-config"), result.output)
        assertTrue(result.output.contains("qavlen-paper"), result.output)
        assertTrue(result.output.contains("qavlen-game-paper"), result.output)
    }

    @Test
    fun `javac processor is routed through BOM managed annotation processor path`() {
        writeSettings("processor-sample")
        File(projectDir.toFile(), "build.gradle.kts").writeText(
            """
            plugins { id("java"); id("io.github.quadrixyt18.qavlen") }
            qavlen {
                version.set("$qavlenVersion")
                processors { commands() }
            }
            """.trimIndent(),
        )

        val result = GradleRunner.create()
            .withProjectDir(projectDir.toFile())
            .withPluginClasspath()
            .withQavlenArguments("qavlenCheck", "dependencies", "--configuration", "annotationProcessor", "--configuration-cache")
            .build()

        assertTrue(result.output.contains("qavlen-bom"), result.output)
        assertTrue(result.output.contains("qavlen-commands-processor"), result.output)
        assertFalse("FAILED" in result.output, result.output)
    }

    @Test
    fun `ksp processor is routed through a dedicated managed configuration`() {
        writeSettings("processor-sample")
        File(projectDir.toFile(), "build.gradle").writeText(
            """
            plugins { id 'java'; id 'io.github.quadrixyt18.qavlen' }
            qavlen {
                version.set('$qavlenVersion')
                processors { commandsKsp() }
            }
            """.trimIndent(),
        )

        val result = GradleRunner.create()
            .withProjectDir(projectDir.toFile())
            .withPluginClasspath()
            .withQavlenArguments("qavlenDependencies", "dependencies", "--configuration", "ksp", "--configuration-cache")
            .build()

        assertTrue(result.output.contains("qavlen-bom"), result.output)
        assertTrue(result.output.contains("qavlen-commands-processor"), result.output)
        assertFalse("FAILED" in result.output, result.output)
    }

    @Test
    fun `check reports when the selected ksp processor cannot run`() {
        File(projectDir.toFile(), "settings.gradle.kts").writeText("rootProject.name = \"missing-ksp\"")
        File(projectDir.toFile(), "build.gradle.kts").writeText(
            """
            plugins { id("java"); id("io.github.quadrixyt18.qavlen") }
            qavlen {
                version.set("$qavlenVersion")
                modules { commands() }
                processors { commandsKsp() }
            }
            """.trimIndent(),
        )

        val result = GradleRunner.create()
            .withProjectDir(projectDir.toFile())
            .withPluginClasspath()
            .withQavlenArguments("qavlenCheck")
            .buildAndFail()

        assertTrue(result.output.contains("com.google.devtools.ksp"), result.output)
    }

    @Test
    fun `doctor dependencies and paper metadata tasks perform their work`() {
        File(projectDir.toFile(), "settings.gradle.kts").writeText("rootProject.name = \"paper-sample\"")
        File(projectDir.toFile(), "build.gradle.kts").writeText(
            """
            plugins { id("java"); id("io.github.quadrixyt18.qavlen") }
            qavlen {
                version.set("$qavlenVersion")
                projectVersion.set("1.0.0")
                platform("paper")
                developmentJavaVersion.set(21)
                modules { game() }
                paper {
                    mainClass.set("sample.Main")
                    apiVersion.set("26.3")
                    foliaSupported.set(true)
                    generateMetadata.set(true)
                }
            }
            """.trimIndent(),
        )

        val runner = GradleRunner.create()
            .withProjectDir(projectDir.toFile())
            .withPluginClasspath()
            .withQavlenArguments("qavlenDoctor", "qavlenDependencies", "qavlenGenerateMetadata", "--configuration-cache")
        val result = runner.build()
        assertTrue(result.output.contains("Qavlen Doctor: configuration is valid"), result.output)
        assertTrue(result.output.contains("Local run tasks use Java 21"), result.output)
        assertTrue(result.output.contains("Qavlen module: game-paper"), result.output)
        val metadata = File(projectDir.toFile(), "build/generated/qavlen/plugin.yml").readText().replace("\r\n", "\n")
        assertTrue(metadata.contains("version: \"1.0.0\""), metadata)
        assertTrue(metadata.contains("main: \"sample.Main\""), metadata)
        assertTrue(metadata.contains("api-version: \"26.3\""), metadata)
        assertTrue(metadata.contains("folia-supported: true"), metadata)

        val cachedResult = runner.build()
        assertTrue(cachedResult.output.contains("Reusing configuration cache"), cachedResult.output)
    }

    @Test
    fun `paper metadata is packaged and verified in the built jar`() {
        writeSettings("paper-plugin")
        File(projectDir.toFile(), "build.gradle.kts").writeText(
            """
            plugins { id("java"); id("io.github.quadrixyt18.qavlen") }
            version = "1.2.3"
            qavlen {
                version.set("$qavlenVersion")
                platform("paper")
                modules { core() }
                jarFileName.set("CustomPaper.jar")
                paper {
                    mainClass.set("sample.Plugin")
                    apiVersion.set("26.3")
                    description.set("A plugin for tests")
                    authors.add("Andre")
                    dependencies.add("LuckPerms")
                    softDependencies.add("PlaceholderAPI")
                    libraries.add("org.example:library:1.2.3")
                    load.set("STARTUP")
                    generateMetadata.set(true)
                }
            }
            """.trimIndent(),
        )

        val result = GradleRunner.create()
            .withProjectDir(projectDir.toFile())
            .withPluginClasspath()
            .withQavlenArguments("qavlenVerifyJar", "--configuration-cache")
            .build()

        assertTrue(result.output.contains("Qavlen JAR verification passed for paper"), result.output)
        val metadata = File(projectDir.toFile(), "build/generated/qavlen/plugin.yml").readText().replace("\r\n", "\n")
        assertTrue(metadata.contains("version: \"1.2.3\""), metadata)
        assertTrue(metadata.contains("description: \"A plugin for tests\""), metadata)
        assertTrue(metadata.contains("authors:\n  - \"Andre\""), metadata)
        assertTrue(metadata.contains("depend:\n  - \"LuckPerms\""), metadata)
        assertTrue(metadata.contains("softdepend:\n  - \"PlaceholderAPI\""), metadata)
        assertTrue(metadata.contains("libraries:\n  - \"org.example:library:1.2.3\""), metadata)
        assertTrue(metadata.contains("load: STARTUP"), metadata)
        val jar = File(projectDir.toFile(), "build/libs/CustomPaper.jar")
        assertTrue(jar.isFile, "Expected generated jar at ${jar.absolutePath}")
    }

    @Test
    fun `translation scan adds missing keys and preserves existing values`() {
        writeSettings("translation-scan")
        File(projectDir.toFile(), "build.gradle.kts").writeText(
            """plugins { id("java"); id("io.github.quadrixyt18.qavlen") }""",
        )
        val sources = File(projectDir.toFile(), "src/main/kotlin").apply { mkdirs() }
        sources.resolve("Shop.kt").writeText(
            """fun example() { messages.send(player, "shop.balance"); menus.menu("shop", "shop.title") {} }""",
        )
        val language = File(projectDir.toFile(), "src/main/resources/lang").apply { mkdirs() }.resolve("de.yml")
        language.writeText("shop:\n  balance: Guthaben\n")

        GradleRunner.create().withProjectDir(projectDir.toFile()).withPluginClasspath()
            .withQavlenArguments("qavlenScanTranslations").build()

        val content = language.readText()
        assertTrue(content.contains("balance: Guthaben"), content)
        assertTrue(content.contains("title: \"\""), content)
    }

    @Test
    fun `velocity metadata is packaged and verified in the built jar`() {
        writeSettings("velocity-plugin")
        File(projectDir.toFile(), "build.gradle.kts").writeText(
            """
            plugins { id("java"); id("io.github.quadrixyt18.qavlen") }
            version = "2.0.0"
            qavlen {
                version.set("$qavlenVersion")
                platform("velocity")
                modules { core() }
                velocity {
                    id.set("velocity-sample")
                    name.set("Velocity Sample")
                    description.set("A Velocity plugin for tests")
                    url.set("https://example.test/velocity")
                    authors.add("Andre")
                    mainClass.set("sample.Plugin")
                    dependencies.add("luckperms")
                    optionalDependencies.add("placeholderapi")
                    provides.add("example-alias")
                    generateMetadata.set(true)
                }
            }
            """.trimIndent(),
        )

        val result = GradleRunner.create()
            .withProjectDir(projectDir.toFile())
            .withPluginClasspath()
            .withQavlenArguments("qavlenVerifyJar", "--configuration-cache")
            .build()

        assertTrue(result.output.contains("Qavlen JAR verification passed for velocity"), result.output)
        val metadata = File(projectDir.toFile(), "build/generated/qavlen/velocity-plugin.json").readText()
        assertTrue(metadata.contains("\"id\": \"velocity-sample\""), metadata)
        assertTrue(metadata.contains("\"main\": \"sample.Plugin\""), metadata)
        assertTrue(metadata.contains("\"description\": \"A Velocity plugin for tests\""), metadata)
        assertTrue(metadata.contains("\"url\": \"https://example.test/velocity\""), metadata)
        assertTrue(metadata.contains("\"authors\": [\"Andre\"]"), metadata)
        assertTrue(
            metadata.contains(
                "\"dependencies\": [{\"id\": \"luckperms\", \"optional\": false}, " +
                    "{\"id\": \"placeholderapi\", \"optional\": true}]",
            ),
            metadata,
        )
        assertTrue(metadata.contains("\"provides\": [\"example-alias\"]"), metadata)
        val jar = File(projectDir.toFile(), "build/libs/velocity-plugin-2.0.0.jar")
        assertTrue(jar.isFile, "Expected generated jar at ${jar.absolutePath}")
    }
}
