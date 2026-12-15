plugins {
    `java-platform`
    `maven-publish`
}

javaPlatform {
    allowDependencies()
}

@Suppress("UNCHECKED_CAST")
val qavlenLibraryModules = rootProject.extra["qavlenLibraryModules"] as Map<String, String>

dependencies {
    constraints {
        qavlenLibraryModules.values.forEach { artifact ->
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
