pluginManagement {
    plugins {
        val qavlenVersion = providers.gradleProperty("qavlenVerificationVersion").getOrElse("0.5.9")
        id("io.github.quadrixyt18.qavlen") version qavlenVersion
    }
    repositories {
        providers.gradleProperty("qavlenVerificationRepository").orNull?.let { maven(uri(it)) }
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        providers.gradleProperty("qavlenVerificationRepository").orNull?.let { maven(uri(it)) }
        mavenCentral()
        maven("https://jitpack.io")
        maven("https://repo.papermc.io/repository/maven-public/")
    }
}

rootProject.name = "qavlen-updater-consumer"
include("paper-kotlin", "paper-java")
