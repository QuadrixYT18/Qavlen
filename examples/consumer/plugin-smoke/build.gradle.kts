plugins {
    kotlin("jvm") version "2.4.21"
    application
    id("io.github.quadrixyt18.qavlen")
}

group = "example"
version = "1.0.0"

kotlin {
    jvmToolchain(25)
}

qavlen {
    providers.gradleProperty("qavlenVerificationRepository").orNull?.let { libraryRepository.set(uri(it).toString()) }
    platform("standalone")
    modules { config() }
}

application {
    mainClass.set("example.MainKt")
}
