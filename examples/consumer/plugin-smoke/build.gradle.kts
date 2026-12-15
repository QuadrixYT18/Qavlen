plugins {
    kotlin("jvm") version "2.4.21"
    application
    id("io.github.quadrixyt18.qavlen") version "0.5.9"
}

group = "example"
version = "1.0.0"

kotlin {
    jvmToolchain(25)
}

qavlen {
    platform("standalone")
    modules { config() }
}

application {
    mainClass.set("example.MainKt")
}
