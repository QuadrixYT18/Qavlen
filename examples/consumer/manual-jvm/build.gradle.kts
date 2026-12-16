plugins {
    kotlin("jvm") version "2.4.21"
    application
}

group = "example"
version = "1.0.0"

kotlin {
    jvmToolchain(25)
}

val release = providers.gradleProperty("qavlenVerificationVersion").getOrElse("0.6.5")
val bomVersion = if (release.endsWith("-SNAPSHOT")) release else "v$release"

dependencies {
    implementation(platform("com.github.QuadrixYT18.Qavlen:qavlen-bom:$bomVersion"))
    implementation("com.github.QuadrixYT18.Qavlen:qavlen-config")
}

application {
    mainClass.set("example.MainKt")
}
