package de.quadrixyt.qavlen.gradle

import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.io.File

class RepositoryConfigurationTest {
    @TempDir
    lateinit var dir: File

    @ParameterizedTest
    @ValueSource(strings = ["PREFER_PROJECT", "PREFER_SETTINGS", "FAIL_ON_PROJECT_REPOS"])
    fun `settings plugin adds repositories without changing existing definitions`(mode: String) {
        val repo = File(System.getProperty("qavlen.test.repository")).toURI()
        val version = System.getProperty("qavlen.test.version")
        dir.resolve("settings.gradle.kts").writeText(
            """
            plugins { id("io.github.quadrixyt18.qavlen") }
            rootProject.name = "central-repositories"
            dependencyResolutionManagement {
                repositoriesMode.set(RepositoriesMode.$mode)
                repositories {
                    maven {
                        name = "existing"
                        url = uri("https://example.invalid/internal")
                        content { includeGroup("example.internal") }
                    }
                }
            }
            qavlenRepositories { libraryRepository.set("$repo") }
            gradle.settingsEvaluated {
                val central = dependencyResolutionManagement.repositories
                check(central.first().name == "existing")
                check((central.first() as MavenArtifactRepository).url == uri("https://example.invalid/internal"))
                check(central.filterIsInstance<MavenArtifactRepository>().count { it.url == uri("$repo") } == 1)
            }
            """.trimIndent(),
        )
        dir.resolve("build.gradle.kts").writeText(
            """
            plugins { java; id("io.github.quadrixyt18.qavlen") }
            qavlen { version.set("$version"); modules { config() } }
            tasks.register("resolveQavlen") {
                val classpath = configurations.runtimeClasspath
                inputs.files(classpath)
                doLast { println(classpath.get().files.joinToString { it.name }) }
            }
            check(repositories.isEmpty())
            """.trimIndent(),
        )
        val result = run("resolveQavlen")
        val artifactVersion = if (version.endsWith("-SNAPSHOT")) version else "v$version"
        assertTrue("qavlen-config-$artifactVersion.jar" in result, result)
    }

    @Test
    fun `repository automation can be disabled for the whole build`() {
        val version = System.getProperty("qavlen.test.version")
        dir.resolve("gradle.properties").writeText("qavlen.manageRepositories=false\n")
        dir.resolve("settings.gradle.kts").writeText(
            """
            plugins { id("io.github.quadrixyt18.qavlen") }
            rootProject.name = "manual-repositories"
            dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS) }
            gradle.settingsEvaluated { check(dependencyResolutionManagement.repositories.isEmpty()) }
            """.trimIndent(),
        )
        dir.resolve("build.gradle.kts").writeText(
            """
            plugins { java; id("io.github.quadrixyt18.qavlen") }
            qavlen { version.set("$version"); modules { config() } }
            check(repositories.isEmpty())
            """.trimIndent(),
        )
        assertTrue("BUILD SUCCESSFUL" in run("qavlenCheck"))
    }

    @Test
    fun `project plugin respects an already configured strict settings repository`() {
        val repo = File(System.getProperty("qavlen.test.repository")).toURI()
        val version = System.getProperty("qavlen.test.version")
        dir.resolve("settings.gradle.kts").writeText(
            """
            rootProject.name = "strict-project"
            dependencyResolutionManagement {
                repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
                repositories { maven { url = uri("$repo") } }
            }
            """.trimIndent(),
        )
        dir.resolve("build.gradle.kts").writeText(
            """
            plugins { java; id("io.github.quadrixyt18.qavlen") }
            qavlen {
                version.set("$version")
                libraryRepository.set("$repo")
                modules { config() }
            }
            """.trimIndent(),
        )
        assertTrue("BUILD SUCCESSFUL" in run("qavlenCheck"))
    }

    private fun run(task: String): String = GradleRunner.create()
        .withProjectDir(dir)
        .withPluginClasspath()
        // These tests cover dependency repositories, not Kotlin compiler integration.
        .withQavlenArguments(task, "-Pqavlen.manageKspClasspath=false")
        .build().output
}
