plugins {
    id("qavlen.library")
    `java-gradle-plugin`
    alias(libs.plugins.gradle.plugin.publish)
}

gradlePlugin {
    website.set("https://github.com/QuadrixYT18/Qavlen")
    vcsUrl.set("https://github.com/QuadrixYT18/Qavlen")
    plugins {
        create("qavlen") {
            id = "de.quadrixyt.qavlen"
            implementationClass = "de.quadrixyt.qavlen.gradle.QavlenPlugin"
            displayName = "Qavlen Gradle Plugin"
            description = "Configures Qavlen modules and platform integrations."
            tags.set(listOf("qavlen", "minecraft", "paper", "velocity", "minestom"))
        }
    }
}

dependencies {
    testImplementation(gradleTestKit())
}
