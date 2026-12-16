plugins {
    kotlin("jvm")
    application
}

kotlin { jvmToolchain(25) }
application { mainClass.set("example.MainKt") }

qavlen {
    platform("minestom")
    modules { menu() }
}

dependencies { implementation("net.minestom:minestom:2026.12.07b-26.3") }
