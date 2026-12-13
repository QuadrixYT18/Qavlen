plugins {
    `java-platform`
    `maven-publish`
}

javaPlatform {
    allowDependencies()
}

dependencies {
    constraints {
        listOf(
            "qavlen-core",
            "qavlen-config",
            "qavlen-language",
            "qavlen-commands",
            "qavlen-serialization",
            "qavlen-network",
            "qavlen-storage",
            "qavlen-storage-sqlite",
            "qavlen-storage-mongodb",
            "qavlen-cache",
            "qavlen-cache-redis",
            "qavlen-scheduler",
            "qavlen-updater",
            "qavlen-updater-paper",
            "qavlen-commands-processor",
            "qavlen-brigadier",
            "qavlen-paper",
            "qavlen-velocity",
            "qavlen-jda",
            "qavlen-game-api",
            "qavlen-game-paper",
            "qavlen-game-minestom",
            "qavlen-menu-api",
            "qavlen-menu-core",
            "qavlen-menu-paper",
            "qavlen-menu-minestom",
        ).forEach { artifact ->
            api("com.github.QuadrixYT18.Qavlen:$artifact:${project.version}")
        }
    }
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["javaPlatform"])
            artifactId = "qavlen-bom"
            pom {
                name.set("Qavlen BOM")
                url.set("https://github.com/QuadrixYT18/Qavlen")
                licenses {
                    license {
                        name.set("Apache-2.0")
                        url.set("https://www.apache.org/licenses/LICENSE-2.0")
                    }
                }
            }
        }
    }
}
