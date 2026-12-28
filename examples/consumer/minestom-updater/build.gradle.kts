import java.util.jar.JarFile

plugins {
    kotlin("jvm") version "2.4.21"
    application
}

group = "example"
version = "1.0.0"

kotlin {
    jvmToolchain(25)
}

qavlen {
    providers.gradleProperty("qavlenVerificationRepository").orNull?.let { libraryRepository.set(uri(it).toString()) }
    platform("minestom")
    // Commands are registered by hand in Main.kt, so no annotation processing is needed.
    automaticDiscovery.set(false)
    modules { commands(); updater() }
}

dependencies {
    // Minestom is a standalone server library, so the application declares it itself.
    implementation("net.minestom:minestom:2026.12.07b-26.3")
}

application {
    // The Qavlen plugin uses this as the Main-Class of the shadow jar.
    mainClass.set("example.MainKt")
}

// The application reads its own version from this file, which Gradle fills in from `version` above.
tasks.processResources {
    filesMatching("version.properties") { expand("version" to project.version) }
}

// `./gradlew shadowJar qavlenLauncherJars` builds the two parts you deploy:
//   build/libs/minestom-updater-1.0.0-all.jar   the server as one executable jar
//   build/qavlen/launcher/                      the UpdateLauncher and its libraries
// Check that both are usable.
tasks.register("verifyBundle") {
    dependsOn("shadowJar", "qavlenLauncherJars")
    doLast {
        val jar = layout.buildDirectory.file("libs/minestom-updater-${project.version}-all.jar").get().asFile
        check(jar.isFile) { "Missing $jar" }
        val mainClass = JarFile(jar).use { it.manifest.mainAttributes.getValue("Main-Class") }
        check(mainClass == "example.MainKt") { "The jar must declare example.MainKt as Main-Class, found $mainClass" }
        val launcher = layout.buildDirectory.dir("qavlen/launcher").get().asFile.list().orEmpty().toList()
        check(launcher.any { it.startsWith("qavlen-updater-") }) { "The launcher folder has no qavlen-updater jar: $launcher" }
        check(launcher.any { it.startsWith("kotlin-stdlib") }) { "The launcher folder has no kotlin-stdlib jar: $launcher" }
        println("Bundle verified: ${jar.name} and ${launcher.size} launcher libraries")
    }
}
