plugins {
    alias(libs.plugins.kotlin.jvm) apply false
}

allprojects {
    group = "com.github.QuadrixYT18.Qavlen"
    version = providers.gradleProperty("qavlenVersion").get()
}

val gradlePluginTestRepository = layout.buildDirectory.dir("testkit-maven-repository")
val gradlePluginTestPublicationProjects = setOf(
    ":bom",
    ":brigadier",
    ":commands",
    ":config",
    ":core",
    ":language",
    ":platform:paper",
    ":platform:velocity",
)

subprojects {
    if (path in gradlePluginTestPublicationProjects) {
        plugins.withId("maven-publish") {
            extensions.configure<org.gradle.api.publish.PublishingExtension> {
                repositories.maven {
                    name = "testKit"
                    url = gradlePluginTestRepository.get().asFile.toURI()
                }
            }
        }
    }
}
