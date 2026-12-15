plugins {
    java
    application
    id("io.github.quadrixyt18.qavlen")
}

java { toolchain.languageVersion.set(JavaLanguageVersion.of(25)) }
application { mainClass.set("example.Main") }

qavlen {
    platform("minestom")
    modules { menu() }
}

dependencies { implementation("net.minestom:minestom:2026.12.07b-26.3") }
