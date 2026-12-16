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
    jarFileName.set("QavlenUpdaterJava.jar")
    shadow {
        relocate("de.quadrixyt.qavlen", "example.updater.libs.qavlen")
    }
}
