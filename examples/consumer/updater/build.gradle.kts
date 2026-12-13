plugins {
    kotlin("jvm") version "2.4.21" apply false
    id("com.gradleup.shadow") version "9.6.1" apply false
    id("io.github.quadrixyt18.qavlen") apply false
}

subprojects {
    val demoVersion = providers.gradleProperty("demoVersion").getOrElse("1.0.0")
    group = "example.qavlen"
    version = demoVersion

    plugins.withId("java") {
        tasks.named<ProcessResources>("processResources") {
            inputs.property("demoVersion", demoVersion)
            filesMatching("plugin.yml") { expand("version" to demoVersion) }
            from(rootProject.file("config.yml"))
        }
        tasks.named("assemble") { dependsOn("shadowJar") }
    }
}
