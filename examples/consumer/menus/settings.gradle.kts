pluginManagement {
    plugins {
        id("io.github.quadrixyt18.qavlen") version providers.gradleProperty("qavlenVerificationVersion").getOrElse("0.6.3")
    }
    repositories {
        providers.gradleProperty("qavlenVerificationRepository").orNull?.let { maven(uri(it)) }
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins { id("io.github.quadrixyt18.qavlen") }

dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS) }

qavlenRepositories {
    providers.gradleProperty("qavlenVerificationRepository").orNull?.let { libraryRepository.set(uri(it).toString()) }
}

rootProject.name = "qavlen-menu-consumers"
include("paper-kotlin", "paper-java", "minestom-kotlin", "minestom-java")
