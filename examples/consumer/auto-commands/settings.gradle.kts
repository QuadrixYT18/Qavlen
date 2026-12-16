pluginManagement {
    plugins {
        id("io.github.quadrixyt18.qavlen") version providers.gradleProperty("qavlenVerificationVersion").getOrElse("0.6.3-SNAPSHOT")
    }
    repositories {
        providers.gradleProperty("qavlenVerificationRepository").orNull?.let { maven(uri(it)) }
        gradlePluginPortal()
        mavenCentral()
    }
}
plugins { id("io.github.quadrixyt18.qavlen") }
qavlenRepositories {
    providers.gradleProperty("qavlenVerificationRepository").orNull?.let { libraryRepository.set(uri(it).toString()) }
}
rootProject.name = "qavlen-auto-commands"
include("kotlin", "java")
