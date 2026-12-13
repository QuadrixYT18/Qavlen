plugins {
    java
    id("io.github.quadrixyt18.qavlen")
    id("com.gradleup.shadow")
}

java { toolchain.languageVersion.set(JavaLanguageVersion.of(25)) }

qavlen {
    version.set(providers.gradleProperty("qavlenVerificationVersion").getOrElse("0.5.9"))
    platform("paper")
    modules {
        config()
        updater()
    }
    shadow {
        relocate("de.quadrixyt.qavlen", "example.updater.libs.qavlen")
    }
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.3.build.256-stable")
}

tasks.shadowJar {
    archiveBaseName.set("QavlenUpdaterJava")
    archiveClassifier.set("")
    mergeServiceFiles()
}

tasks.jar {
    archiveClassifier.set("unshaded")
}
