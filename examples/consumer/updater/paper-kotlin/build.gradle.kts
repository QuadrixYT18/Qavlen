plugins {
    kotlin("jvm")
    id("io.github.quadrixyt18.qavlen")
    id("com.gradleup.shadow")
}

kotlin { jvmToolchain(25) }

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
    archiveBaseName.set("QavlenUpdaterKotlin")
    archiveClassifier.set("")
    mergeServiceFiles()
}

tasks.jar {
    archiveClassifier.set("unshaded")
}
