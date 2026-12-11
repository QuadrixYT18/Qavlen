plugins {
    alias(libs.plugins.kotlin.jvm) apply false
}

val releaseVersion = providers.gradleProperty("qavlenVersion").get()
val requestedVersion = providers.environmentVariable("VERSION")
    .orElse(releaseVersion)
    .get()

val libraryVersion =
    if (requestedVersion.matches(Regex("\\d+\\.\\d+\\.\\d+"))) {
        "v$requestedVersion"
    } else {
        requestedVersion
    }

allprojects {
    group = "com.github.QuadrixYT18.Qavlen"
    version = if (path == ":gradle-plugin") releaseVersion else libraryVersion
}

val gradlePluginTestRepository = layout.buildDirectory.dir("testkit-maven-repository")
val gradlePluginTestPublicationProjects = setOf(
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
    ":language",
    ":network",
    ":platform:paper",
    ":platform:velocity",
    ":platform:jda",
    ":scheduler",
    ":serialization",
    ":storage",
    ":updater",
)

val cleanGradlePluginTestRepository = tasks.register<Delete>("cleanGradlePluginTestRepository") {
    delete(gradlePluginTestRepository)
}

subprojects {
    if (path in gradlePluginTestPublicationProjects) {
        plugins.withId("maven-publish") {
            extensions.configure<org.gradle.api.publish.PublishingExtension> {
                repositories.maven {
                    name = "testKit"
                    url = gradlePluginTestRepository.get().asFile.toURI()
                }
            }
            tasks.withType<org.gradle.api.publish.maven.tasks.PublishToMavenRepository>().configureEach {
                if (name.endsWith("ToTestKitRepository")) dependsOn(cleanGradlePluginTestRepository)
            }
        }
    }
}
