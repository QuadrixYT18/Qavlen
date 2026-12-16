plugins {
    java
}

java { toolchain.languageVersion.set(JavaLanguageVersion.of(25)) }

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
    archiveBaseName.set("QavlenUpdaterJava")
    archiveClassifier.set("")
}

tasks.jar {
    archiveClassifier.set("unshaded")
}
