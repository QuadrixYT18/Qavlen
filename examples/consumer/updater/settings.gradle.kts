pluginManagement {
    plugins {
        id("io.github.quadrixyt18.qavlen") version providers.gradleProperty("qavlenVerificationVersion").getOrElse("0.6.0")
    }
    repositories {
        providers.gradleProperty("qavlenVerificationRepository").orNull?.let { maven(uri(it)) }
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins { id("io.github.quadrixyt18.qavlen") }

dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS) }

qavlenRepositories {
    providers.gradleProperty("qavlenVerificationRepository").orNull?.let { libraryRepository.set(uri(it).toString()) }
}

rootProject.name = "qavlen-updater-consumer"
include("paper-kotlin", "paper-java")
