plugins {
    java
    id("io.github.quadrixyt18.qavlen")
}

java { toolchain.languageVersion.set(JavaLanguageVersion.of(25)) }

qavlen {
    version.set("0.5.7")
    platform("paper")
    modules { menu() }
}

dependencies { compileOnly("io.papermc.paper:paper-api:26.3.build.256-stable") }
