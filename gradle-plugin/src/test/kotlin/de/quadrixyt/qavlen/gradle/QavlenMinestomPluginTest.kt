package de.quadrixyt.qavlen.gradle

import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path

class QavlenMinestomPluginTest {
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
    fun `minestom applications get an executable shadow jar`() {
        writeSettings("minestom-app")
        File(projectDir.toFile(), "build.gradle.kts").writeText(
            """
            import org.gradle.api.tasks.bundling.Jar

            plugins {
                id("java")
                id("application")
                id("io.github.quadrixyt18.qavlen")
            }

            qavlen {
                version.set("${'$'}qavlenVersion")
                platform("minestom")
            }
            application { mainClass.set("com.example.Main") }

            tasks.register("printMainClass") {
                doLast {
                    println("MAIN_CLASS=" + tasks.named<Jar>("shadowJar").get().manifest.effectiveManifest.attributes["Main-Class"])
                }
            }
            """.trimIndent().replace("${'$'}qavlenVersion", qavlenVersion),
        )
        val result = GradleRunner.create().withProjectDir(projectDir.toFile()).withPluginClasspath()
            .withQavlenArguments("printMainClass").build()
        assertTrue(result.output.contains("MAIN_CLASS=com.example.Main"), result.output)
    }

    @Test
    fun `minestom jar without a main class fails with a clear message`() {
        writeSettings("minestom-no-main")
        File(projectDir.toFile(), "build.gradle.kts").writeText(
            """
            plugins { id("java"); id("io.github.quadrixyt18.qavlen") }
            qavlen { version.set("$qavlenVersion"); platform("minestom") }
            """.trimIndent(),
        )
        val result = GradleRunner.create().withProjectDir(projectDir.toFile()).withPluginClasspath()
            .withQavlenArguments("shadowJar").buildAndFail()
        assertTrue(result.output.contains("needs a main class"), result.output)
    }

    @Test
    fun `launcher jars task copies the updater and its libraries`() {
        writeSettings("launcher")
        File(projectDir.toFile(), "build.gradle.kts").writeText(
            """
            plugins { id("java"); id("io.github.quadrixyt18.qavlen") }
            qavlen { version.set("$qavlenVersion"); platform("standalone") }
            """.trimIndent(),
        )
        GradleRunner.create().withProjectDir(projectDir.toFile()).withPluginClasspath()
            .withQavlenArguments("qavlenLauncherJars").build()
        val names = File(projectDir.toFile(), "build/qavlen/launcher").list().orEmpty().toList()
        assertTrue(names.any { it.startsWith("qavlen-updater-") }, names.toString())
        assertTrue(names.any { it.startsWith("kotlin-stdlib") }, names.toString())
    }
}
