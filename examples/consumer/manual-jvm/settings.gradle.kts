pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        providers.gradleProperty("qavlenVerificationRepository").orNull?.let { maven(uri(it)) }
        mavenCentral()
        maven("https://jitpack.io")
    }
}

rootProject.name = "qavlen-manual-consumer"
