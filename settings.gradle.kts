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

include(
    "core",
    "config",
    "language",
    "commands",
    "serialization",
    "network",
    "storage",
    "storage-sqlite",
    "storage-mongodb",
    "cache",
    "cache-redis",
    "scheduler",
    "updater",
    "updater-paper",
    "commands-processor",
    "brigadier",
    "platform:paper",
    "platform:velocity",
    "platform:jda",
    "game:api",
    "game:paper",
    "game:minestom",
    "menu:api",
    "menu:core",
    "menu:paper",
    "menu:minestom",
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
