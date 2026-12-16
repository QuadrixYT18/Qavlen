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

tasks.processResources {
    from(rootProject.file("gradle/library-modules.txt")) { into("qavlen") }
    val platformVersions = mapOf(
        "paper" to libs.versions.paper.get(),
        "velocity" to libs.versions.velocity.get(),
        "jda" to libs.versions.jda.get(),
    )
    inputs.properties(platformVersions)
    filesMatching("qavlen/platform-apis.properties") { expand(platformVersions) }
    inputs.property("kspVersion", libs.versions.ksp.get())
    filesMatching("qavlen/build.properties") { expand("kspVersion" to libs.versions.ksp.get()) }
    val drivers = mapOf(
        "mariadb" to libs.mariadb.get().version,
        "postgresql" to libs.postgresql.get().version,
        "h2" to libs.h2.get().version,
    )
    inputs.properties(drivers)
    filesMatching("qavlen/jdbc-drivers.properties") { expand(drivers) }
}

tasks.jar {
    manifest.attributes["Implementation-Version"] = project.version
}

dependencies {
    implementation(libs.shadow.gradle.plugin)
    compileOnly(localGroovy())
    testImplementation(localGroovy())
    testImplementation(gradleTestKit())
}

val gradlePluginTestRepository = rootProject.layout.buildDirectory.dir("testkit-maven-repository")

@Suppress("UNCHECKED_CAST")
val qavlenLibraryModules = rootProject.extra["qavlenLibraryModules"] as Map<String, String>
val gradlePluginTestPublicationTasks = (qavlenLibraryModules.keys + ":bom").map { path ->
    rootProject.project(path).tasks.matching { it.name == "publishMavenPublicationToTestKitRepository" }
}

val publishGradlePluginTestFixtures = tasks.register("publishGradlePluginTestFixtures") {
    group = "verification"
    description = "Publishes Qavlen modules used by Gradle plugin TestKit projects to an isolated local Maven repository."
    dependsOn(gradlePluginTestPublicationTasks)
}

publishGradlePluginTestFixtures.configure { dependsOn(rootProject.tasks.named("cleanGradlePluginTestRepository")) }

tasks.test {
    dependsOn(publishGradlePluginTestFixtures)
    systemProperty("qavlen.test.cache", layout.buildDirectory.dir("testkit-project-cache").get().asFile.absolutePath)
    systemProperty("qavlen.test.version", project.version.toString())
    systemProperty("qavlen.test.repository", gradlePluginTestRepository.get().asFile.absolutePath)
}
