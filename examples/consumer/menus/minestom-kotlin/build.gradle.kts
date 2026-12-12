plugins {
    kotlin("jvm")
    application
    id("io.github.quadrixyt18.qavlen")
}

kotlin { jvmToolchain(25) }
application { mainClass.set("example.MainKt") }

qavlen {
    version.set("0.5.6")
    platform("minestom")
    modules { menu() }
}

dependencies { implementation("net.minestom:minestom:2026.12.07b-26.3") }
