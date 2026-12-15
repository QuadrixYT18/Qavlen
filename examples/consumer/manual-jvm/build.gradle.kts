plugins {
    kotlin("jvm") version "2.4.21"
    application
}

group = "example"
version = "1.0.0"

kotlin {
    jvmToolchain(25)
}

dependencies {
    implementation(platform("com.github.QuadrixYT18.Qavlen:qavlen-bom:v0.5.9"))
    implementation("com.github.QuadrixYT18.Qavlen:qavlen-config")
}

application {
    mainClass.set("example.MainKt")
}
