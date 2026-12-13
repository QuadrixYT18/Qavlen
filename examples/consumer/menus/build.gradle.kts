plugins {
    kotlin("jvm") version "2.4.21" apply false
    id("com.gradleup.shadow") version "9.6.1" apply false
    id("io.github.quadrixyt18.qavlen") version "0.5.8" apply false
}

subprojects {
    group = "example.qavlen"
    version = "1.0.0"
}
