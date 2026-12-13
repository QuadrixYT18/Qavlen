import org.gradle.plugin.compatibility.compatibility

plugins {
    id("qavlen.library")
    `java-gradle-plugin`
    alias(libs.plugins.gradle.plugin.publish)
}

val pluginPortalGroup = "io.github.quadrixyt18.qavlen"
group = pluginPortalGroup

publishing {
    publications.withType<org.gradle.api.publish.maven.MavenPublication>().configureEach {
        groupId = pluginPortalGroup
    }
}

gradlePlugin {
    website.set("https://github.com/QuadrixYT18/Qavlen")
    vcsUrl.set("https://github.com/QuadrixYT18/Qavlen")
    plugins {
        create("qavlen") {
            id = "io.github.quadrixyt18.qavlen"
            implementationClass = "de.quadrixyt.qavlen.gradle.QavlenPlugin"
            displayName = "Qavlen Gradle Plugin"
            description = "Configures Qavlen modules and platform integrations."
            tags.set(listOf("qavlen", "minecraft", "paper", "velocity", "minestom"))
            compatibility {
                features {
                    configurationCache = true
                }
            }
        }
    }
}

tasks.jar {
    manifest.attributes["Implementation-Version"] = project.version
}

dependencies {
    testImplementation(gradleTestKit())
}

val gradlePluginTestRepository = rootProject.layout.buildDirectory.dir("testkit-maven-repository")
val gradlePluginTestPublicationTasks = listOf(
    ":bom",
    ":brigadier",
    ":cache",
    ":cache-redis",
    ":commands",
    ":commands-processor",
    ":config",
    ":core",
    ":game:api",
    ":game:minestom",
    ":game:paper",
    ":menu:api",
    ":menu:core",
    ":menu:paper",
    ":menu:minestom",
    ":language",
    ":network",
    ":platform:paper",
    ":platform:velocity",
    ":platform:jda",
    ":scheduler",
    ":serialization",
    ":storage",
    ":storage-sqlite",
    ":storage-mongodb",
    ":updater",
    ":updater-paper",
).map { path -> rootProject.project(path).tasks.matching { it.name == "publishMavenPublicationToTestKitRepository" } }

val publishGradlePluginTestFixtures = tasks.register("publishGradlePluginTestFixtures") {
    group = "verification"
    description = "Publishes Qavlen modules used by Gradle plugin TestKit projects to an isolated local Maven repository."
    dependsOn(gradlePluginTestPublicationTasks)
}

publishGradlePluginTestFixtures.configure { dependsOn(rootProject.tasks.named("cleanGradlePluginTestRepository")) }

tasks.test {
    dependsOn(publishGradlePluginTestFixtures)
    systemProperty("qavlen.test.version", project.version.toString())
    systemProperty("qavlen.test.repository", gradlePluginTestRepository.get().asFile.absolutePath)
}
