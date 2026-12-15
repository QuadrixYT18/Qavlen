pluginManagement {
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
        maven("https://repo.papermc.io/repository/maven-public/")
    }
}

rootProject.name = "qavlen"

val libraryProjects = file("gradle/library-modules.txt").readLines().map { it.substringBefore(' ') }
include(*libraryProjects.toTypedArray())

include(
    "gradle-plugin",
    "bom",
    "tests:java-api",
    "examples:jvm-kotlin",
    "examples:jvm-java",
    "examples:paper-kotlin",
    "examples:paper-java",
    "examples:minestom-kotlin",
    "examples:minestom-java",
    "examples:velocity-kotlin",
    "examples:velocity-java",
    "examples:jda-kotlin",
    "examples:jda-java",
    "examples:storage-sqlite-kotlin",
    "examples:storage-sqlite-java",
    "examples:storage-mongodb-kotlin",
    "examples:storage-mongodb-java",
)
