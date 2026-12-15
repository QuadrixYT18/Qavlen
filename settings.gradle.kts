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

// Each row contains the Gradle project path, artifact ID and physical directory under modules/.
val libraryModules = file("gradle/library-modules.txt").readLines().map { line ->
    val (projectPath, _, directory) = line.split(' ')
    projectPath to directory
}
check(libraryModules.map { it.first }.distinct().size == libraryModules.size)
check(libraryModules.map { it.second }.distinct().size == libraryModules.size)
include(*libraryModules.map { it.first }.toTypedArray())
project(":game").projectDir = file("modules/game")
project(":platform").projectDir = file("modules/platform")
libraryModules.forEach { (projectPath, directory) ->
    val moduleDir = file("modules/$directory")
    check(moduleDir.resolve("build.gradle.kts").isFile) { "Missing build script for $projectPath in $moduleDir" }
    project(":$projectPath").projectDir = moduleDir
}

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
