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
    jarFileName.set("QavlenUpdaterKotlin.jar")
    shadow {
        relocate("de.quadrixyt.qavlen", "example.updater.libs.qavlen")
    }
}
