plugins {
    alias(libs.plugins.kotlin.jvm) apply false
}

val qavlenGroup = "com.github.QuadrixYT18.Qavlen"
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
    // Projects that share a name across areas (menu:minestom, platform:minestom, game:minestom) need distinct groups.
    group = when {
        path.startsWith(":menu:") -> "$qavlenGroup.menu"
        path.startsWith(":platform:") -> "$qavlenGroup.platform"
        else -> qavlenGroup
    }
    version = if (path == ":gradle-plugin") releaseVersion else libraryVersion
}

subprojects {
    if (path.startsWith(":menu:") || path.startsWith(":platform:")) {
        plugins.withId("base") {
            extensions.configure<org.gradle.api.plugins.BasePluginExtension> {
                archivesName.set(if (path.startsWith(":menu:")) "qavlen-menu-$name" else "qavlen-$name")
            }
        }
        plugins.withId("maven-publish") {
            extensions.configure<org.gradle.api.publish.PublishingExtension> {
                publications.withType<org.gradle.api.publish.maven.MavenPublication>().configureEach {
                    groupId = qavlenGroup
                }
            }
        }
    }
}

val gradlePluginTestRepository = layout.buildDirectory.dir("testkit-maven-repository")
val libraryModules = file("gradle/library-modules.txt").readLines().associate { line ->
    ":${line.substringBefore(' ')}" to line.split(' ')[1]
}
extra["qavlenLibraryModules"] = libraryModules
val gradlePluginTestPublicationProjects = libraryModules.keys + ":bom"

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
