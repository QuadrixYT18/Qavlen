plugins {
    kotlin("jvm")
}

kotlin { jvmToolchain(25) }

qavlen {
    platform("paper")
    modules {
        config()
        updater()
    }
    shadow {
        relocate("de.quadrixyt.qavlen", "example.updater.libs.qavlen")
    }
}


tasks.shadowJar {
    archiveBaseName.set("QavlenUpdaterKotlin")
    archiveClassifier.set("")
}

tasks.jar {
    archiveClassifier.set("unshaded")
}
