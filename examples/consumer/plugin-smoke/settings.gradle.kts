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

rootProject.name = "qavlen-plugin-consumer"
