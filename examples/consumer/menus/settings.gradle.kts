pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        maven("https://jitpack.io")
        maven("https://repo.papermc.io/repository/maven-public/")
    }
}

rootProject.name = "qavlen-menu-consumers"
include("paper-kotlin", "paper-java", "minestom-kotlin", "minestom-java")
